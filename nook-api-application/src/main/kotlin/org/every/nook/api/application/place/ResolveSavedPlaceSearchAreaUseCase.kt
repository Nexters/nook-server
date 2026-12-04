package org.every.nook.api.application.place

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

sealed interface SavedPlaceSearchArea {
    data class Circle(val latitude: Double, val longitude: Double, val radiusMeters: Int) : SavedPlaceSearchArea
    data class Boundary(val areaId: Long) : SavedPlaceSearchArea
}

interface SavedPlaceSearchAreaReferencePort {
    fun findStations(names: Set<String>): List<Station>
    fun findAdministrativeAreas(names: Set<String>): List<AdministrativeArea>

    data class Station(val latitude: Double, val longitude: Double)
    data class AdministrativeArea(val id: Long)
}

class ResolveSavedPlaceSearchAreaUseCase(
    private val referencePort: SavedPlaceSearchAreaReferencePort,
    private val radiusMeters: Int = DEFAULT_RADIUS_METERS,
) {
    init {
        require(radiusMeters in 1..MAX_RADIUS_METERS)
    }

    operator fun invoke(keyword: String): SavedPlaceSearchArea? {
        val name = keyword.replace(Regex("\\s+"), "")
        return when {
            name.isBlank() -> null

            ADMINISTRATIVE_SUFFIXES.any(name::endsWith) ->
                administrativeArea(setOf(name)) ?: stationOrAdministrativeArea(name)

            else -> stationOrAdministrativeArea(name)
        }
    }

    private fun stationOrAdministrativeArea(name: String): SavedPlaceSearchArea? {
        val stationName = name.removeSuffix("역")
        val stations = referencePort.findStations(setOf(stationName, "${stationName}역"))
        return when {
            stations.isNotEmpty() -> stationArea(stations)
            name.endsWith("역") -> null
            else -> administrativeArea(setOf(name, "${name}동", "${name}읍", "${name}면"))
        }
    }

    private fun administrativeArea(names: Set<String>): SavedPlaceSearchArea? =
        referencePort.findAdministrativeAreas(names).distinctBy { it.id }.singleOrNull()
            ?.let { SavedPlaceSearchArea.Boundary(it.id) }

    private fun stationArea(stations: List<SavedPlaceSearchAreaReferencePort.Station>): SavedPlaceSearchArea? {
        // Merge transfer-line coordinates only when every pair belongs to the same local station cluster.
        // Distant stations with the same name remain ambiguous; GPS must not silently decide their meaning.
        val ambiguous = stations.any { first ->
            stations.any { second -> distanceMeters(first, second) > MAX_TRANSFER_DISTANCE }
        }
        if (ambiguous) return null
        return SavedPlaceSearchArea.Circle(
            latitude = stations.map { it.latitude }.average(),
            longitude = stations.map { it.longitude }.average(),
            radiusMeters = radiusMeters,
        )
    }

    private fun distanceMeters(
        first: SavedPlaceSearchAreaReferencePort.Station,
        second: SavedPlaceSearchAreaReferencePort.Station,
    ): Double {
        val latitudeDelta = Math.toRadians(second.latitude - first.latitude)
        val longitudeDelta = Math.toRadians(second.longitude - first.longitude)
        val score = sin(latitudeDelta / 2).pow(2) + cos(Math.toRadians(first.latitude)) *
            cos(Math.toRadians(second.latitude)) * sin(longitudeDelta / 2).pow(2)
        return EARTH_RADIUS_METERS * 2 * asin(sqrt(score.coerceIn(0.0, 1.0)))
    }

    private companion object {
        const val DEFAULT_RADIUS_METERS = 1500
        const val MAX_RADIUS_METERS = 10000
        const val MAX_TRANSFER_DISTANCE = 500
        const val EARTH_RADIUS_METERS = 6371008.8
        val ADMINISTRATIVE_SUFFIXES = listOf("시", "군", "구", "도")
    }
}
