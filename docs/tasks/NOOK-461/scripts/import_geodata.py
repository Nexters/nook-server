"""Import the reviewed public-data snapshot into the explicitly selected Dev DB.

Dependencies: pymysql, ijson, shapely. Credentials are read from an existing env file.
DDL is applied separately with ddl/up.sql. No business tables are modified.
"""
import argparse
import csv
import gzip
import hashlib
import json
import re
from pathlib import Path
from urllib.parse import urlsplit

import ijson
import pymysql
from shapely import get_num_coordinates
from shapely.geometry import MultiPolygon, box, shape


def connect(env_file):
    values = {}
    for line in env_file.read_text().splitlines():
        if '=' in line and not line.lstrip().startswith('#'):
            key, value = line.split('=', 1)
            values[key] = value.strip().strip('"').strip("'")
    url = urlsplit(values['DB_URL'].removeprefix('jdbc:'))
    if (url.hostname, url.port, url.path) != ('1.201.120.75', 3806, '/nook'):
        raise ValueError('This importer is restricted to the confirmed Nook Dev endpoint')
    return pymysql.connect(
        host=url.hostname, port=url.port, database='nook',
        user=values['DB_USERNAME'], password=values['DB_PASSWORD'], charset='utf8mb4',
        autocommit=False, connect_timeout=10, read_timeout=180, write_timeout=180,
    )


def verify_file(data_dir, filename, manifest):
    entry = next(item for item in manifest['files'] if item['name'] == filename)
    digest = hashlib.sha256()
    with (data_dir / filename).open('rb') as source:
        for block in iter(lambda: source.read(1024 * 1024), b''):
            digest.update(block)
    if digest.hexdigest() != entry['sha256']:
        raise ValueError('Source checksum mismatch: ' + filename)


def import_stations(connection, data_dir):
    sql = '''INSERT INTO geodata_railway_stations
        (source_dataset, source_snapshot, source_row_number, station_code, name, search_name,
         line_code, line_name, operator_name, address, latitude, longitude, source_date_text, source_record)
        VALUES (%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s)
        ON DUPLICATE KEY UPDATE id=id'''
    with (data_dir / 'stations.csv').open(encoding='utf-8-sig') as source:
        rows = list(csv.DictReader(source))
    if len(rows) != 1099:
        raise ValueError('Unexpected station count')
    with connection.cursor() as cursor:
        cursor.execute("""SELECT source_row_number,source_record FROM geodata_railway_stations
            WHERE source_dataset='KR_RAIL_STANDARD' AND source_snapshot='2026-06-30'""")
        existing = {number: json.loads(record) for number, record in cursor.fetchall()}
        for row in rows:
            number = int(row['source_excel_row'])
            if number in existing and existing[number] != row:
                raise ValueError('Existing station snapshot has different source content')
        if len(existing) == len(rows):
            print('stations already loaded with identical source records', len(rows), flush=True)
            return
        for row in rows:
            name = row['역사명']
            search_name = re.sub(r'\s+', '', re.sub(r'\([^)]*\)', '', name))
            cursor.execute(sql, (
                'KR_RAIL_STANDARD', '2026-06-30', int(row['source_excel_row']), row['역번호'],
                name, search_name, row['노선번호'], row['노선명'], row['운영기관명'], row['역사도로명주소'],
                row['latitude'], row['longitude'], row['데이터기준일자'] or None,
                json.dumps(row, ensure_ascii=False),
            ))
    connection.commit()
    print('stations committed', len(rows), flush=True)


def boundary_parts(geometry, depth=0):
    if geometry.geom_type in ('MultiPolygon', 'GeometryCollection'):
        for member in geometry.geoms:
            yield from boundary_parts(member, depth)
    elif geometry.geom_type == 'Polygon' and not geometry.is_empty:
        if get_num_coordinates(geometry) <= 2000:
            yield geometry
            return
        if depth >= 40:
            raise ValueError('Boundary subdivision failed to converge')
        x1, y1, x2, y2 = geometry.bounds
        if x2 - x1 >= y2 - y1:
            midpoint = (x1 + x2) / 2
            clips = (box(x1, y1, midpoint, y2), box(midpoint, y1, x2, y2))
        else:
            midpoint = (y1 + y2) / 2
            clips = (box(x1, y1, x2, midpoint), box(x1, midpoint, x2, y2))
        for clip in clips:
            yield from boundary_parts(geometry.intersection(clip), depth + 1)


def import_areas(connection, data_dir):
    with connection.cursor() as cursor:
        cursor.execute("""SELECT COUNT(*) FROM geodata_administrative_areas
            WHERE source_dataset='SGIS_CENSUS' AND source_snapshot='2025-06-30'
              AND JSON_EXTRACT(source_properties,'$.snapshot_ready')=TRUE""")
        if cursor.fetchone()[0] == 3828:
            cursor.execute("""SELECT COUNT(*) FROM geodata_administrative_areas a
                WHERE (SELECT COUNT(*) FROM geodata_administrative_area_parts p WHERE p.area_id=a.id)
                <> CAST(JSON_UNQUOTE(JSON_EXTRACT(a.source_properties,'$.part_count')) AS UNSIGNED)
                OR SHA2(a.boundary_wkb_gzip,256) <> JSON_UNQUOTE(JSON_EXTRACT(a.source_properties,'$.boundary_gzip_sha256'))""")
            if cursor.fetchone()[0]:
                raise ValueError('Existing administrative snapshot integrity mismatch')
            print('administrative snapshot already loaded and verified', 3828, flush=True)
            return
    sql = """INSERT INTO geodata_administrative_areas
        (source_dataset, source_snapshot, area_level, area_code, parent_code, name, full_name,
         latitude, longitude, boundary_wkb_gzip, source_properties)
        VALUES (%s,%s,%s,%s,%s,%s,%s,%s,%s,@nook_boundary,%s)
        ON DUPLICATE KEY UPDATE id=LAST_INSERT_ID(id)"""
    part_sql = """INSERT INTO geodata_administrative_area_parts (area_id,part_number,boundary)
        VALUES (%s,%s,ST_GeomFromWKB(%s,4326,'axis-order=long-lat'))
        ON DUPLICATE KEY UPDATE id=id"""
    for level, expected in [('sido', 17), ('sigungu', 252), ('dong', 3559)]:
        count = 0
        with gzip.open(data_dir / f'admin-{level}.geojson.gz', 'rb') as source:
            for feature in ijson.items(source, 'features.item', use_float=True):
                props = feature['properties']
                geometry = shape(feature['geometry'])
                if geometry.geom_type == 'Polygon':
                    geometry = MultiPolygon([geometry])
                if geometry.is_empty or not geometry.is_valid:
                    raise ValueError('Invalid input geometry: ' + props['code'])
                wkb = geometry.wkb
                compressed = gzip.compress(wkb, mtime=0)
                props.update(boundary_wkb_sha256=hashlib.sha256(wkb).hexdigest(),
                             boundary_gzip_sha256=hashlib.sha256(compressed).hexdigest(),
                             import_complete=False, snapshot_ready=False)
                with connection.cursor() as cursor:
                    cursor.execute("SET @nook_boundary = UNHEX('')")
                    for offset in range(0, len(compressed), 256 * 1024):
                        cursor.execute("SET @nook_boundary=CONCAT(@nook_boundary,UNHEX(%s))",
                                       (compressed[offset:offset + 256 * 1024].hex(),))
                    cursor.execute(sql, (
                        'SGIS_CENSUS', '2025-06-30', level, props['code'], props['parent_code'] or None,
                        props['name'], props['full_name'], props['latitude'], props['longitude'],
                        json.dumps(props, ensure_ascii=False),
                    ))
                    area_id = cursor.lastrowid
                    cursor.execute('SET @nook_boundary=NULL')
                connection.commit()
                part_count = 0
                total_area = 0.0
                for part in boundary_parts(geometry):
                    with connection.cursor() as cursor:
                        cursor.execute(part_sql, (area_id, part_count, part.wkb))
                    total_area += part.area
                    part_count += 1
                    if part_count % 100 == 0:
                        connection.commit()
                if not part_count or abs(total_area - geometry.area) > max(geometry.area * 1e-9, 1e-12):
                    raise ValueError('Boundary subdivision changed area: ' + props['code'])
                with connection.cursor() as cursor:
                    cursor.execute("""UPDATE geodata_administrative_areas SET source_properties=
                        JSON_SET(source_properties,'$.import_complete',TRUE,'$.part_count',%s) WHERE id=%s""",
                                   (part_count, area_id))
                connection.commit()
                count += 1
                if count % 100 == 0 or level == 'sido':
                    print(level, 'complete', count, 'last_code', props['code'], 'parts', part_count, flush=True)
        if count != expected:
            raise ValueError('Unexpected area count: ' + level)
        print(level, 'complete', count, flush=True)
    with connection.cursor() as cursor:
        cursor.execute("""SELECT COUNT(*),SUM(JSON_EXTRACT(source_properties,'$.import_complete')=TRUE)
            FROM geodata_administrative_areas WHERE source_dataset='SGIS_CENSUS' AND source_snapshot='2025-06-30'""")
        if cursor.fetchone() != (3828, 3828):
            raise ValueError('Administrative snapshot is incomplete')
        cursor.execute("""UPDATE geodata_administrative_areas SET source_properties=
            JSON_SET(source_properties,'$.snapshot_ready',TRUE)
            WHERE source_dataset='SGIS_CENSUS' AND source_snapshot='2025-06-30'""")
    connection.commit()
    print('administrative snapshot ready', 3828, flush=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--env-file', type=Path, required=True)
    parser.add_argument('--data-dir', type=Path, required=True)
    args = parser.parse_args()
    manifest = json.loads((args.data_dir / 'manifest.json').read_text())
    reviewed = json.loads((Path(__file__).resolve().parents[1] / 'source-manifest.json').read_text())
    expected_hashes = {item['name']: item['sha256'] for item in reviewed['files']}
    for item in manifest['files']:
        if item['name'] in expected_hashes and item['sha256'] != expected_hashes[item['name']]:
            raise ValueError('Data files differ from the reviewed snapshot manifest')
    for filename in ['stations.csv', 'admin-sido.geojson.gz', 'admin-sigungu.geojson.gz', 'admin-dong.geojson.gz']:
        verify_file(args.data_dir, filename, manifest)
    connection = connect(args.env_file)
    try:
        with connection.cursor() as cursor:
            cursor.execute('SELECT DATABASE(), VERSION()')
            print('target database/version', cursor.fetchone(), flush=True)
        import_stations(connection, args.data_dir)
        import_areas(connection, args.data_dir)
    except BaseException:
        try:
            connection.rollback()
        except pymysql.Error:
            pass
        raise
    finally:
        connection.close()


if __name__ == '__main__':
    main()
