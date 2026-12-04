package org.every.nook.api.infrastructure.persistence.place

import org.every.nook.api.application.place.ResolveSavedPlaceSearchAreaUseCase
import org.every.nook.api.application.place.SavedPlaceSearchAreaReferencePort
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.sql.Connection
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SavedPlaceSearchAreaPersistenceAdapterH2Test {
    private lateinit var connection: Connection
    private lateinit var jdbc: JdbcTemplate
    private lateinit var namedJdbc: NamedParameterJdbcTemplate
    private lateinit var adapter: SavedPlaceSearchAreaPersistenceAdapter

    @BeforeTest
    fun setUp() {
        val dataSource = DriverManagerDataSource("jdbc:h2:mem:${UUID.randomUUID()};MODE=MySQL")
        connection = dataSource.connection
        jdbc = JdbcTemplate(dataSource)
        namedJdbc = NamedParameterJdbcTemplate(dataSource)
        adapter = SavedPlaceSearchAreaPersistenceAdapter(namedJdbc)
        val aliasClass = "org.every.nook.api.infrastructure.persistence.place." +
            "SavedPlaceSearchAreaPersistenceAdapterH2Test"
        jdbc.execute("CREATE ALIAS JSON_EXTRACT FOR '$aliasClass.jsonExtract'")
        jdbc.execute(
            """CREATE TABLE geodata_administrative_areas (id BIGINT, name VARCHAR(100), full_name VARCHAR(255),
                source_dataset VARCHAR(64), source_snapshot DATE, source_properties VARCHAR(255))""",
        )
        jdbc.execute(
            """CREATE TABLE geodata_railway_stations (search_name VARCHAR(100), source_dataset VARCHAR(64),
                source_snapshot DATE, latitude DOUBLE, longitude DOUBLE)""",
        )
    }

    @AfterTest
    fun tearDown() = connection.close()

    @Test
    fun `unfinished newer snapshot does not replace the latest complete administrative snapshot`() {
        area(1, "서울특별시 서대문구 연희동", "2025-06-30", true)
        area(2, "인천광역시 서구 연희동", "2026-06-30", false)
        assertEquals(listOf(1L), adapter.findAdministrativeAreas(setOf("연희동")).map { it.id })
        jdbc.update("UPDATE geodata_administrative_areas SET source_properties=?", """{"snapshot_ready":false}""")
        assertEquals(emptyList(), adapter.findAdministrativeAreas(setOf("연희동")))
    }

    @Test
    fun `same named areas remain ambiguous while qualified full name selects one area`() {
        area(1, "서울특별시 서대문구 연희동", "2025-06-30", true)
        area(2, "인천광역시 서구 연희동", "2025-06-30", true)
        assertNull(ResolveSavedPlaceSearchAreaUseCase(adapter)("연희"))
        val found = adapter.findAdministrativeAreas(setOf("서울특별시서대문구연희동"))
        assertEquals(listOf(1L), found.map { it.id })
    }

    @Test
    fun `station lookup uses exact names from the latest snapshot of the intended dataset`() {
        jdbc.execute(
            """INSERT INTO geodata_railway_stations VALUES
                ('군자','KR_RAIL_STANDARD','2025-01-01',36,128),
                ('군자','KR_RAIL_STANDARD','2026-06-30',37.5,127),
                ('군자','OTHER','2027-01-01',35,129),
                ('신군자','KR_RAIL_STANDARD','2026-06-30',36,128)""",
        )
        assertEquals(
            listOf(SavedPlaceSearchAreaReferencePort.Station(37.5, 127.0)),
            adapter.findStations(setOf("군자")),
        )
    }

    @Test
    fun `disabled feature never queries reference or business tables`() {
        jdbc.execute("DROP ALL OBJECTS")
        assertNull(SavedPlaceGeographicSearch(namedJdbc, adapter).findPlaceIds(1, "군자"))
    }

    private fun area(id: Long, fullName: String, snapshot: String, ready: Boolean) {
        jdbc.update(
            "INSERT INTO geodata_administrative_areas VALUES (?,'연희동',?,'SGIS_CENSUS',?,?)",
            id,
            fullName,
            snapshot,
            """{"snapshot_ready":$ready,"import_complete":true}""",
        )
    }

    companion object {
        @JvmStatic
        fun jsonExtract(document: String, path: String): Boolean? =
            jacksonObjectMapper().readTree(document).get(path.removePrefix("$."))?.asBoolean()
    }
}
