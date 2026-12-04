package org.every.nook.api.infrastructure.persistence.place

import org.every.nook.api.application.place.ResolveSavedPlaceSearchAreaUseCase
import org.every.nook.api.application.place.SavedPlaceSearchArea
import org.every.nook.api.application.place.SavedPlaceSearchAreaReferencePort
import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component
import kotlin.math.cos

@Component
class SavedPlaceGeographicSearch(
    private val jdbc: NamedParameterJdbcTemplate,
    referencePort: SavedPlaceSearchAreaReferencePort,
    @Value("\${place.saved-search.radius-meters:1500}") radiusMeters: Int = 1500,
    @Value("\${place.saved-search.geographic-enabled:false}") private val enabled: Boolean = false,
) {
    private val resolver = ResolveSavedPlaceSearchAreaUseCase(referencePort, radiusMeters)

    // null means ordinary text search; an empty set means a known area with no matching bookmarked places.
    fun findPlaceIds(userId: Long, keyword: String): List<Long>? {
        if (!enabled) return null
        return when (val area = resolver(keyword)) {
            null -> null
            is SavedPlaceSearchArea.Circle -> circlePlaceIds(userId, area)
            is SavedPlaceSearchArea.Boundary -> boundaryPlaceIds(userId, area.areaId)
        }
    }

    private fun boundaryPlaceIds(userId: Long, areaId: Long): List<Long> = jdbc.query(
        """
        SELECT p.id FROM places p
        INNER JOIN user_place_bookmarks bookmark ON bookmark.place_id = p.id AND bookmark.user_id = :userId
        WHERE EXISTS (
            SELECT 1 FROM geodata_administrative_area_parts part WHERE part.area_id = :areaId
              AND MBRIntersects(part.boundary, ST_SRID(POINT(p.longitude, p.latitude), 4326))
              AND ST_Intersects(part.boundary, ST_SRID(POINT(p.longitude, p.latitude), 4326))
        )
        """.trimIndent(),
        mapOf("userId" to userId, "areaId" to areaId),
    ) { row, _ -> row.getLong("id") }

    private fun circlePlaceIds(userId: Long, area: SavedPlaceSearchArea.Circle): List<Long> {
        // A conservative envelope reduces candidates; spherical distance decides the actual radius.
        val latitudeDelta = area.radiusMeters / MIN_METERS_PER_DEGREE
        val longitudeDelta = latitudeDelta / cos(Math.toRadians(area.latitude + latitudeDelta))
        return jdbc.query(
            """
            SELECT p.id FROM places p
            INNER JOIN user_place_bookmarks bookmark ON bookmark.place_id = p.id AND bookmark.user_id = :userId
            WHERE p.latitude BETWEEN :south AND :north AND p.longitude BETWEEN :west AND :east
              AND ST_Distance_Sphere(POINT(p.longitude,p.latitude),POINT(:longitude,:latitude)) <= :radius
            """.trimIndent(),
            mapOf(
                "userId" to userId,
                "south" to area.latitude - latitudeDelta,
                "north" to area.latitude + latitudeDelta,
                "west" to area.longitude - longitudeDelta,
                "east" to area.longitude + longitudeDelta,
                "latitude" to area.latitude,
                "longitude" to area.longitude,
                "radius" to area.radiusMeters,
            ),
        ) { row, _ -> row.getLong("id") }
    }

    private companion object {
        const val MIN_METERS_PER_DEGREE = 110000.0
    }
}
