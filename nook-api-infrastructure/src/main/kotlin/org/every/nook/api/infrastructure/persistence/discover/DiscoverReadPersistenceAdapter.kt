package org.every.nook.api.infrastructure.persistence.discover

import org.every.nook.api.application.discover.DiscoverCandidate
import org.every.nook.api.application.discover.DiscoverCard
import org.every.nook.api.application.discover.DiscoverPlace
import org.every.nook.api.application.discover.DiscoverPopularityPort
import org.every.nook.api.application.discover.DiscoverPost
import org.every.nook.api.application.discover.DiscoverReadPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.sql.ResultSet
import java.time.LocalDate

@Component
class DiscoverReadPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate) :
    DiscoverReadPort,
    DiscoverPopularityPort {
    override fun candidates(): List<DiscoverCandidate> = jdbc.query(
        """
        $DISCOVER_ELIGIBILITY
        SELECT e.post_id, e.place_id, COALESCE(p.score, 1) AS score, MAX(e.created_at) AS last_saved_at
        FROM eligible e LEFT JOIN discover_place_popularity p ON p.place_id = e.place_id
        GROUP BY e.post_id, e.place_id, p.score
        """,
        emptyMap<String, Any>(),
    ) { row, _ ->
        DiscoverCandidate(
            row.getLong("post_id"),
            row.getLong("place_id"),
            row.getLong("score"),
            row.getTimestamp("last_saved_at").toInstant(),
        )
    }

    @Transactional
    override fun refresh(on: LocalDate) {
        val params = mapOf("day" to on)
        val alreadyUpdated = jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM discover_popularity_days WHERE calculated_date = :day)",
            params,
            Boolean::class.java,
        ) == true
        if (alreadyUpdated) return
        jdbc.jdbcOperations.update("DELETE FROM discover_place_popularity")
        jdbc.jdbcOperations.update(
            """
            INSERT INTO discover_place_popularity (place_id, score)
            $DISCOVER_ELIGIBILITY
            SELECT place_id, COUNT(DISTINCT user_id) FROM eligible GROUP BY place_id
            """,
        )
        jdbc.update("INSERT INTO discover_popularity_days (calculated_date) VALUES (:day)", params)
    }

    override fun cards(ids: List<Long>): List<DiscoverCard> {
        if (ids.isEmpty()) return emptyList()
        return jdbc.query(
            """
            $DISCOVER_ELIGIBILITY
            $CARD_SELECT
            WHERE p.id IN (:ids)
            """,
            mapOf("ids" to ids),
        ) { row, _ -> row.card() }
    }

    @Transactional(readOnly = true)
    override fun post(id: Long): DiscoverPost? {
        val result = jdbc.query(
            """
            $DISCOVER_ELIGIBILITY
            $CARD_SELECT
            WHERE p.id = :id
            """,
            mapOf("id" to id),
        ) { row, _ -> Triple(row.card(), row.getString("body"), row.getLong("saver_count")) }
            .singleOrNull() ?: return null
        val places = jdbc.query(
            """
            $DISCOVER_ELIGIBILITY
            SELECT place.id, place.name, place.city
            FROM places place
            JOIN user_saved_post_places linked ON linked.place_id = place.id
            WHERE linked.user_saved_post_id = (
                SELECT saved_id FROM eligible WHERE post_id = :id ORDER BY created_at, saved_id LIMIT 1
            )
            ORDER BY linked.display_order, place.id
            """,
            mapOf("id" to id),
        ) { row, _ -> DiscoverPlace(row.getLong("id"), row.getString("name"), row.getString("city")) }
        return DiscoverPost(result.first.copy(placeCount = places.size.toLong()), result.second, places, result.third)
    }

    override fun places(ids: List<Long>): List<DiscoverPlace> {
        if (ids.isEmpty()) return emptyList()
        return jdbc.query(
            "SELECT id, name, city FROM places WHERE id IN (:ids)",
            mapOf("ids" to ids),
        ) { row, _ -> DiscoverPlace(row.getLong("id"), row.getString("name"), row.getString("city")) }
    }

    private fun ResultSet.card() = DiscoverCard(
        getLong("id"),
        getString("title"),
        getString("author_identifier"),
        getString("thumbnail"),
        getLong("place_count"),
    )

    private companion object {
        const val CARD_SELECT = """
            SELECT p.id, p.title, p.author_identifier, p.body,
                   (SELECT COUNT(DISTINCT places.place_id) FROM eligible places
                    WHERE places.saved_id = (SELECT saved_id FROM eligible
                        WHERE post_id = p.id ORDER BY created_at, saved_id LIMIT 1)) AS place_count,
                   (SELECT COUNT(DISTINCT user_id) FROM public_saves WHERE post_id = p.id) AS saver_count,
                   (SELECT CASE WHEN media_type = 'IMAGE' THEN media_url ELSE thumbnail_url END
                    FROM post_media media WHERE media.post_id = p.id
                    ORDER BY media.display_order, media.id LIMIT 1) AS thumbnail
            FROM posts p
            JOIN (SELECT DISTINCT post_id FROM eligible) summary ON summary.post_id = p.id
        """
    }
}

internal const val DISCOVER_ELIGIBILITY = """
    WITH public_saves AS (
        SELECT saved.id AS saved_id, saved.user_id, saved.post_id, saved.created_at
        FROM user_saved_posts saved
        JOIN members member ON member.id = saved.user_id AND member.status = 'ACTIVE'
        JOIN posts source ON source.id = saved.post_id AND source.source_type = 'INSTAGRAM'
                         AND source.processing_disposition = 'OPEN' AND source.publication_restriction = 'NONE'
        WHERE saved.deleted_at IS NULL AND EXISTS (
            SELECT 1 FROM group_posts gp
            JOIN user_groups g ON g.id = gp.group_id AND g.user_id = saved.user_id
            WHERE gp.user_saved_post_id = saved.id AND gp.deleted_at IS NULL
              AND g.deleted_at IS NULL AND g.visibility = 'PUBLIC'
        )
    ), eligible AS (
        SELECT public_saves.*, linked.place_id
        FROM public_saves JOIN user_saved_post_places linked ON linked.user_saved_post_id = public_saves.saved_id
    )
"""
