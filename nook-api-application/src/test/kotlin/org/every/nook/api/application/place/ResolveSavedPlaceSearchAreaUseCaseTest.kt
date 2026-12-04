package org.every.nook.api.application.place

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class ResolveSavedPlaceSearchAreaUseCaseTest {
    @Test
    fun `station name with or without suffix resolves to the same circle`() {
        val references = References(stations = listOf(station(37.5571, 127.0795), station(37.5572, 127.0796)))
        val resolve = ResolveSavedPlaceSearchAreaUseCase(references)
        assertEquals(resolve("군자"), resolve(" 군자역 "))
        assertEquals(listOf(setOf("군자", "군자역"), setOf("군자", "군자역")), references.stationRequests)
        val area = assertIs<SavedPlaceSearchArea.Circle>(resolve("군자"))
        assertEquals(1500, area.radiusMeters)
        assertEquals(37.55715, area.latitude, 0.000001)
    }

    @Test
    fun `distant same name stations fall back instead of choosing a city or averaging them`() {
        val references = References(stations = listOf(station(37.5, 127.0), station(36.5, 128.0)))
        assertNull(ResolveSavedPlaceSearchAreaUseCase(references)("양평"))
        assertEquals(emptyList(), references.administrativeRequests)
    }

    @Test
    fun `explicit administrative name takes precedence and uses boundary instead of radius`() {
        val references = References(
            stations = listOf(station(37.5, 127.0)),
            areas = listOf(SavedPlaceSearchAreaReferencePort.AdministrativeArea(17)),
        )
        assertEquals(SavedPlaceSearchArea.Boundary(17), ResolveSavedPlaceSearchAreaUseCase(references)("동대문구"))
        assertEquals(emptyList(), references.stationRequests)
    }

    @Test
    fun `ambiguous administrative names and unknown business names use existing text search`() {
        val references = References(
            areas = listOf(
                SavedPlaceSearchAreaReferencePort.AdministrativeArea(17),
                SavedPlaceSearchAreaReferencePort.AdministrativeArea(18),
            ),
        )
        assertNull(ResolveSavedPlaceSearchAreaUseCase(references)("연희"))
        assertNull(ResolveSavedPlaceSearchAreaUseCase(References())("카페"))
        assertNull(ResolveSavedPlaceSearchAreaUseCase(References())("없는역"))
    }

    @Test
    fun `unique non station area can use administrative alias and configurable radius is preserved`() {
        val references = References(areas = listOf(SavedPlaceSearchAreaReferencePort.AdministrativeArea(17)))
        assertEquals(SavedPlaceSearchArea.Boundary(17), ResolveSavedPlaceSearchAreaUseCase(references)("연남"))
        assertEquals(setOf("연남", "연남동", "연남읍", "연남면"), references.administrativeRequests.single())
        val resolve = ResolveSavedPlaceSearchAreaUseCase(References(stations = listOf(station(37.5, 127.0))), 1000)
        assertEquals(1000, assertIs<SavedPlaceSearchArea.Circle>(resolve("합정")).radiusMeters)
    }

    @Test
    fun `station names ending in dong or do still match the version with station suffix`() {
        val references = References(stations = listOf(station(37.5, 127.0)))
        val resolve = ResolveSavedPlaceSearchAreaUseCase(references)
        assertEquals(resolve("명동역"), resolve("명동"))
        assertEquals(resolve("오이도역"), resolve("오이도"))
        assertEquals(listOf(setOf("오이도")), references.administrativeRequests)
    }

    private fun station(latitude: Double, longitude: Double) =
        SavedPlaceSearchAreaReferencePort.Station(latitude, longitude)

    private class References(
        val stations: List<SavedPlaceSearchAreaReferencePort.Station> = emptyList(),
        val areas: List<SavedPlaceSearchAreaReferencePort.AdministrativeArea> = emptyList(),
    ) : SavedPlaceSearchAreaReferencePort {
        val stationRequests = mutableListOf<Set<String>>()
        val administrativeRequests = mutableListOf<Set<String>>()
        override fun findStations(names: Set<String>): List<SavedPlaceSearchAreaReferencePort.Station> {
            stationRequests += names
            return stations
        }

        override fun findAdministrativeAreas(
            names: Set<String>,
        ): List<SavedPlaceSearchAreaReferencePort.AdministrativeArea> {
            administrativeRequests += names
            return areas
        }
    }
}
