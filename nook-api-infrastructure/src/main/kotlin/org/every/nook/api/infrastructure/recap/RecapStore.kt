package org.every.nook.api.infrastructure.recap

import org.every.nook.api.application.recap.RecapPeriod
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
class RecapStore(val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    val start: Long = RecapPeriod.start.epochSecond
    val end: Long = RecapPeriod.end.epochSecond

    fun <T : Any> load(user: Long, type: Class<T>): T? = jdbc.queryForList(
        "SELECT payload FROM annual_recaps WHERE user_id = ? AND recap_year = ?",
        String::class.java,
        user,
        RecapPeriod.YEAR,
    ).firstOrNull()?.let { mapper.readValue(it, type) }

    fun store(user: Long, value: Any) {
        jdbc.update(
            """
            INSERT INTO annual_recaps (user_id, recap_year, payload, created_at, updated_at)
            VALUES (?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))
            ON DUPLICATE KEY UPDATE user_id = user_id
            """.trimIndent(),
            user,
            RecapPeriod.YEAR,
            mapper.writeValueAsString(value),
        )
    }
}

internal const val SAVES = """
    FROM user_saved_posts s
    JOIN members m ON m.id = s.user_id AND m.status = 'ACTIVE'
    JOIN posts p ON p.id = s.post_id
    LEFT JOIN user_saved_post_places link ON link.user_saved_post_id = s.id
    LEFT JOIN places l ON l.id = link.place_id
    WHERE s.created_at >= FROM_UNIXTIME(?) AND s.created_at < FROM_UNIXTIME(?) AND s.deleted_at IS NULL
      AND EXISTS (
          SELECT 1 FROM group_posts gp JOIN user_groups g ON g.id = gp.group_id
          WHERE gp.user_saved_post_id = s.id AND g.user_id = s.user_id
            AND gp.deleted_at IS NULL AND g.deleted_at IS NULL
      )
"""

internal const val IMAGE = """
    (SELECT COALESCE(pm.thumbnail_url, IF(pm.media_type = 'IMAGE', pm.media_url, NULL))
     FROM post_media pm WHERE pm.post_id = p.id ORDER BY pm.display_order LIMIT 1)
"""
