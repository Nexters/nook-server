package org.every.nook.api.infrastructure.recap

import org.every.nook.api.application.push.PushNotificationSender
import org.every.nook.api.application.push.PushTokenPort
import org.every.nook.api.application.recap.RecapPeriod
import org.every.nook.api.application.recap.RecapPushPort
import org.every.nook.api.application.recap.RecapTarget
import org.every.nook.api.application.recap.SendRecapPush
import org.springframework.context.annotation.Bean
import org.springframework.dao.DuplicateKeyException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component

@Component
class RecapPushAdapter(private val jdbc: JdbcTemplate, private val tokens: PushTokenPort) : RecapPushPort {
    @Bean
    fun sendRecapPush(port: RecapPushPort, sender: PushNotificationSender) = SendRecapPush(port, sender)

    override fun eligible(): List<RecapTarget> = jdbc.query(
        """
        SELECT m.id, m.nickname, t.token, r.payload->>'$.totals.places' AS places,
                   r.payload->>'$.totals.posts' AS posts, r.payload->>'$.totals.archives' AS archives
        FROM annual_recaps r
        JOIN annual_recaps global_row ON global_row.user_id = 0 AND global_row.recap_year = r.recap_year
        JOIN members m ON m.id = r.user_id AND m.status = 'ACTIVE'
        JOIN user_push_tokens t ON t.user_id = m.id AND t.enabled = 1
        LEFT JOIN user_push_preferences pref ON pref.user_id = m.id
        LEFT JOIN recap_notifications n ON n.user_id = m.id AND n.recap_year = r.recap_year
        WHERE r.recap_year = ? AND n.user_id IS NULL AND COALESCE(pref.post_processing_enabled, 1) = 1
          AND CAST(JSON_UNQUOTE(JSON_EXTRACT(r.payload, '$.totals.places')) AS UNSIGNED) >= 5
        ORDER BY m.id
        """.trimIndent(),
        { row, _ ->
            RecapTarget(
                row.getLong("id"),
                row.getString("nickname"),
                row.getString("token"),
                row.getString("places"),
                row.getString("posts"),
                row.getString("archives"),
            )
        },
        RecapPeriod.YEAR,
    )

    override fun claim(user: Long): Boolean = try {
        jdbc.update(
            """
            INSERT INTO recap_notifications (user_id, recap_year, status, created_at, updated_at)
            VALUES (?, ?, 'CLAIMED', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))
            """.trimIndent(),
            user,
            RecapPeriod.YEAR,
        ) == 1
    } catch (_: DuplicateKeyException) {
        false
    }

    override fun complete(user: Long, status: String, invalid: List<String>) {
        jdbc.update(
            """
            UPDATE recap_notifications SET status = ?, updated_at = UTC_TIMESTAMP(6)
            WHERE user_id = ? AND recap_year = ?
            """.trimIndent(),
            status,
            user,
            RecapPeriod.YEAR,
        )
        if (invalid.isNotEmpty()) tokens.disable(invalid, "FCM token is invalid or unregistered")
    }
}
