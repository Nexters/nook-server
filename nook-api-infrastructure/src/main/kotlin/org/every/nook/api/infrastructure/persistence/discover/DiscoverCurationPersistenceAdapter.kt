package org.every.nook.api.infrastructure.persistence.discover

import org.every.nook.api.application.discover.DiscoverCurationPort
import org.every.nook.api.application.discover.DiscoverTopicKey
import org.every.nook.api.application.discover.DiscoverTopicMatch
import org.every.nook.api.application.discover.DiscoverTopicSnapshot
import org.every.nook.api.application.place.PlaceCategoryGroup
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.sql.ResultSet
import java.time.LocalDate
import java.util.UUID

@Component
class DiscoverCurationPersistenceAdapter(private val jdbc: JdbcTemplate) : DiscoverCurationPort {
    override fun matches(): List<DiscoverTopicMatch> = jdbc.query(
        """
        $DISCOVER_ELIGIBILITY
        SELECT e.post_id, pl.id AS place_id, pl.provider_category, t.tag_code, t.display_name,
               MAX(e.created_at) AS latest_save
        FROM eligible e JOIN places pl ON pl.id = e.place_id
        JOIN JSON_TABLE(pl.representative_tags, '$[*]' COLUMNS (tag VARCHAR(64) PATH '$')) tags
        JOIN place_tag_catalogs t ON t.tag_code = tags.tag AND t.enabled = TRUE
        GROUP BY e.post_id, pl.id, pl.provider_category, t.tag_code, t.display_name
        """,
    ) { row, _ ->
        DiscoverTopicMatch(
            DiscoverTopicKey(row.getString("tag_code"), PlaceCategoryGroup.from(row.getString("provider_category"))),
            row.getString("display_name"),
            row.getLong("post_id"),
            row.getLong("place_id"),
            row.getTimestamp("latest_save").toInstant(),
        )
    }

    override fun latest(): List<DiscoverTopicSnapshot> = jdbc.query(
        """
        SELECT * FROM discover_curations
        WHERE week_start = (SELECT MAX(week_start) FROM discover_curations) ORDER BY slot
        """,
    ) { row, _ -> row.snapshot() }

    override fun find(id: UUID): DiscoverTopicSnapshot? = jdbc.query(
        "SELECT * FROM discover_curations WHERE id = ?",
        { row, _ -> row.snapshot() },
        id.toString(),
    ).singleOrNull()

    @Transactional
    override fun save(snapshots: List<DiscoverTopicSnapshot>) {
        snapshots.forEach { snapshot ->
            jdbc.update(
                """
                INSERT INTO discover_curations (id, week_start, slot, tag_code, category, title, post_ids)
                VALUES (?, ?, ?, ?, ?, ?, ?) AS incoming
                ON DUPLICATE KEY UPDATE post_ids = incoming.post_ids, updated_at = CURRENT_TIMESTAMP(6)
                """,
                snapshot.id.toString(),
                snapshot.week,
                snapshot.rank,
                snapshot.key.tag,
                snapshot.key.category.name,
                snapshot.title,
                snapshot.postIds.joinToString(","),
            )
        }
    }

    private fun ResultSet.snapshot() = DiscoverTopicSnapshot(
        UUID.fromString(getString("id")),
        getObject("week_start", LocalDate::class.java),
        DiscoverTopicKey(getString("tag_code"), PlaceCategoryGroup.valueOf(getString("category"))),
        getString("title"),
        getInt("slot"),
        getString("post_ids").takeIf(String::isNotEmpty)?.split(",")?.map(String::toLong).orEmpty(),
    )
}
