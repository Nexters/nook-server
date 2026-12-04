SELECT DATABASE() AS database_name, VERSION() AS mysql_version;
SELECT COUNT(*) AS station_rows, COUNT(DISTINCT search_name) AS station_names FROM geodata_railway_stations;
SELECT area_level, COUNT(*) AS area_rows,
       SUM(JSON_EXTRACT(source_properties, '$.import_complete') = TRUE) AS complete_rows,
       SUM(JSON_EXTRACT(source_properties, '$.snapshot_ready') = TRUE) AS ready_rows
FROM geodata_administrative_areas GROUP BY area_level;
SELECT COUNT(*) AS boundary_parts, MIN(ST_SRID(boundary)) AS min_srid, MAX(ST_SRID(boundary)) AS max_srid,
       MAX(OCTET_LENGTH(boundary)) AS max_geometry_bytes FROM geodata_administrative_area_parts;
SELECT COUNT(*) AS orphan_parts FROM geodata_administrative_area_parts part
LEFT JOIN geodata_administrative_areas area ON area.id = part.area_id WHERE area.id IS NULL;
SELECT COUNT(*) AS mismatched_part_counts FROM geodata_administrative_areas area
WHERE (SELECT COUNT(*) FROM geodata_administrative_area_parts part WHERE part.area_id = area.id)
      <> CAST(JSON_UNQUOTE(JSON_EXTRACT(area.source_properties, '$.part_count')) AS UNSIGNED);
SELECT COUNT(*) AS corrupted_original_boundaries FROM geodata_administrative_areas
WHERE SHA2(boundary_wkb_gzip, 256) <> JSON_UNQUOTE(JSON_EXTRACT(source_properties, '$.boundary_gzip_sha256'));
SELECT COUNT(*) AS foreign_keys FROM information_schema.table_constraints
WHERE constraint_schema = DATABASE() AND constraint_type = 'FOREIGN KEY'
  AND table_name IN ('geodata_railway_stations', 'geodata_administrative_areas', 'geodata_administrative_area_parts');
