package org.every.nook.api.infrastructure.persistence.discover

import org.every.nook.api.application.discover.DiscoverSessionPort
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

@Component
class DiscoverSessionPersistenceAdapter(private val jdbc: JdbcTemplate) : DiscoverSessionPort {
    @Transactional
    override fun create(id: UUID, postIds: List<Long>, now: Instant, expiresAt: Instant) {
        jdbc.update("DELETE FROM discover_feed_sessions WHERE expires_at <= ? LIMIT 100", Timestamp.from(now))
        jdbc.update(
            "INSERT INTO discover_feed_sessions (session_id, post_ids, expires_at) VALUES (?, ?, ?)",
            id.toString(),
            postIds.joinToString(","),
            Timestamp.from(expiresAt),
        )
    }

    @Transactional
    override fun resume(id: UUID, now: Instant, expiresAt: Instant): List<Long>? {
        val result = jdbc.query(
            "SELECT post_ids FROM discover_feed_sessions WHERE session_id = ? AND expires_at > ? FOR UPDATE",
            { row, _ -> row.getString("post_ids") },
            id.toString(),
            Timestamp.from(now),
        ).singleOrNull() ?: return null
        jdbc.update(
            """
            UPDATE discover_feed_sessions SET expires_at = GREATEST(expires_at, ?), updated_at = CURRENT_TIMESTAMP(6)
            WHERE session_id = ?
            """,
            Timestamp.from(expiresAt),
            id.toString(),
        )
        return result.takeIf(String::isNotEmpty)?.split(",")?.map(String::toLong).orEmpty()
    }
}
