package org.every.nook.api.infrastructure.persistence.place

import org.every.nook.api.application.place.SavedPlaceSearchAreaReferencePort
import org.every.nook.api.application.place.SavedPlaceSearchAreaReferencePort.AdministrativeArea
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component

@Component
class SavedPlaceSearchAreaPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate) :
    SavedPlaceSearchAreaReferencePort {
    override fun findStations(names: Set<String>): List<SavedPlaceSearchAreaReferencePort.Station> = jdbc.query(
        """
        SELECT latitude, longitude FROM geodata_railway_stations
        WHERE source_dataset = 'KR_RAIL_STANDARD' AND search_name IN (:names)
          AND source_snapshot = (SELECT MAX(source_snapshot) FROM geodata_railway_stations
              WHERE source_dataset = 'KR_RAIL_STANDARD')
        """.trimIndent(),
        mapOf("names" to names),
    ) { row, _ -> SavedPlaceSearchAreaReferencePort.Station(row.getDouble("latitude"), row.getDouble("longitude")) }

    override fun findAdministrativeAreas(names: Set<String>): List<AdministrativeArea> = jdbc.query(
        """
        SELECT id FROM geodata_administrative_areas
        WHERE source_dataset = 'SGIS_CENSUS' AND (name IN (:names) OR REPLACE(full_name, ' ', '') IN (:names))
          AND source_snapshot = (SELECT MAX(source_snapshot) FROM geodata_administrative_areas
              WHERE source_dataset = 'SGIS_CENSUS'
                AND JSON_EXTRACT(source_properties, '$.snapshot_ready') = TRUE)
          AND JSON_EXTRACT(source_properties, '$.import_complete') = TRUE
          AND JSON_EXTRACT(source_properties, '$.snapshot_ready') = TRUE
        """.trimIndent(),
        mapOf("names" to names),
    ) { row, _ -> AdministrativeArea(row.getLong("id")) }
}
