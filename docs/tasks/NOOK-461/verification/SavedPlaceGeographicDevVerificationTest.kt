package org.every.nook.api.infrastructure.persistence.place

import org.every.nook.api.application.place.ResolveSavedPlaceSearchAreaUseCase
import org.every.nook.api.application.place.SavedPlaceSearchArea
import org.springframework.data.jpa.repository.Query
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.jdbc.datasource.SingleConnectionDataSource
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SavedPlaceGeographicDevVerificationTest {
    @Test
    fun `actual Dev MySQL uses real geodata with connection local business fixtures`() {
        val url = requireNotNull(System.getenv("NOOK_461_DEV_URL"))
        require(url.startsWith("jdbc:mysql://1.201.120.75:3806/nook"))
        val dataSource = SingleConnectionDataSource(
            url, System.getenv("NOOK_461_DEV_USER"), System.getenv("NOOK_461_DEV_PASSWORD"), true,
        )
        try {
            val jdbc = object : JdbcTemplate(dataSource) {
                override fun execute(sql: String) {
                    super.execute(sql.replace("CREATE TABLE ", "CREATE TEMPORARY TABLE "))
                }
            }
            val named = NamedParameterJdbcTemplate(dataSource)
            val fixtures = SavedPlaceSearchMySqlTest()
            for (methodName in listOf("createSchema", "seed")) {
                fixtures.javaClass.getDeclaredMethod(methodName, JdbcTemplate::class.java).apply {
                    isAccessible = true
                }.invoke(fixtures, jdbc)
            }
            val references = SavedPlaceSearchAreaPersistenceAdapter(named)
            val resolver = ResolveSavedPlaceSearchAreaUseCase(references)
            val center = assertIs<SavedPlaceSearchArea.Circle>(resolver("군자"))
            assertEquals(center, resolver("군자역"))
            assertEquals(null, resolver("연희"))
            val geography = SavedPlaceGeographicSearch(named, references, 1000, true)
            jdbc.update("UPDATE places SET latitude=?,longitude=?", center.latitude + 0.03, center.longitude)
            jdbc.update("UPDATE places SET latitude=?,longitude=? WHERE id IN (1,5,6)",center.latitude,center.longitude)
            jdbc.update("UPDATE places SET latitude=?,longitude=? WHERE id=4",center.latitude+0.004,center.longitude)
            jdbc.update("UPDATE places SET latitude=?,longitude=? WHERE id=3",center.latitude+0.0108,center.longitude)
            jdbc.update("UPDATE user_place_bookmarks SET id=place_id,last_saved_at=TIMESTAMPADD(SECOND,place_id,'2026-01-01')")
            val candidates = requireNotNull(geography.findPlaceIds(1,"군자"))
            assertEquals(listOf(1L,4L,5L,6L), candidates.sorted())
            assertTrue(requireNotNull(SavedPlaceGeographicSearch(named,references,1500,true).findPlaceIds(1,"군자")).contains(3L))
            assertTrue(requireNotNull(SavedPlaceGeographicSearch(named,references,enabled=true).findPlaceIds(1,"군자")).contains(3L))
            val params = mutableMapOf<String,Any?>(
                "userId" to 1L,"groupId" to null,"pattern" to "%군자%","sort" to "LATEST",
                "latitude" to null,"longitude" to null,"filterByGeography" to true,
                "geographicPlaceIds" to candidates,"limit" to 20,"offset" to 0,
            )
            val search = UserPlaceBookmarkJpaRepository::class.java.methods.single { it.name=="searchSavedPlaces" }
                .getAnnotation(Query::class.java)
            val groups = UserPlaceBookmarkJpaRepository::class.java.methods.single { it.name=="findSavedPlaceSearchGroups" }
                .getAnnotation(Query::class.java)
            var copyNumber = 0
            fun fixtureQuery(sql: String): String {
                val tables = listOf("places", "user_place_bookmarks", "user_saved_posts", "user_saved_post_places",
                    "user_groups", "group_posts", "post_media", "shared_group_subscriptions", "group_share_links", "place_tag_catalogs")
                val pattern = Regex("\\b(FROM|JOIN)\\s+(" + tables.joinToString("|") + ")\\b", RegexOption.IGNORE_CASE)
                return pattern.replace(sql) { match ->
                    val copy = "verify_fixture_${copyNumber++}"
                    jdbc.execute("CREATE TEMPORARY TABLE $copy AS SELECT * FROM ${match.groupValues[2]}")
                    "${match.groupValues[1]} $copy"
                }
            }
            fun ids() = named.query(fixtureQuery(search.value+" LIMIT :limit OFFSET :offset"),params) { r,_ -> r.getLong("id") }
            assertEquals(listOf(5L,4L,1L),ids())
            assertEquals(3L,named.queryForObject(fixtureQuery(search.countQuery),params,Long::class.java))
            assertEquals(listOf(1L to 1L),named.query(fixtureQuery(groups.value),params) { r,_ -> r.getLong("id") to r.getLong("matchedPlaceCount") })
            params["limit"]=1
            assertEquals(listOf(5L),ids())
            params["offset"]=1
            assertEquals(listOf(4L),ids())
            params["offset"]=0;params["limit"]=20;params["groupId"]=1L
            assertEquals(listOf(1L),ids())
            params["groupId"]=null;params["sort"]="NEAREST"
            params["latitude"]=center.latitude+0.004;params["longitude"]=center.longitude
            assertEquals(listOf(4L,5L,1L),ids())
            params["sort"]="OLDEST"
            assertEquals(listOf(1L,4L,5L),ids())
            val district = assertIs<SavedPlaceSearchArea.Boundary>(resolver("동대문구"))
            val point = jdbc.queryForMap("SELECT latitude,longitude FROM geodata_administrative_areas WHERE id=?",district.areaId)
            jdbc.update("UPDATE places SET latitude=36,longitude=128")
            jdbc.update("UPDATE places SET latitude=?,longitude=? WHERE id IN (1,5)",point["latitude"],point["longitude"])
            assertEquals(listOf(1L,5L),requireNotNull(geography.findPlaceIds(1,"동대문구")).sorted())
            assertEquals(null,geography.findPlaceIds(1,"카페"))
            assertEquals(null,SavedPlaceGeographicSearch(named,references,1000,false).findPlaceIds(1,"군자"))
            jdbc.update("UPDATE group_share_links SET revoked_at=CURRENT_TIMESTAMP")
            params["sort"]="LATEST";params["geographicPlaceIds"]=listOf(1L,5L)
            assertEquals(listOf(1L),ids())
            Files.writeString(Path.of("/tmp/nook-461-dev-verification.txt"),
                "PASS: MySQL 8.4 actual reference data; temporary business fixtures only; station aliases, default 1.5km, 1km/1.5km boundary, text expansion, LATEST/OLDEST/GPS NEAREST, shared/revoked/private access, group filter, facets/count/pagination, administrative polygon, ambiguous fallback, feature disabled")
        } finally {
            dataSource.destroy()
        }
    }
}
