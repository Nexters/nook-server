package org.every.nook.api.infrastructure.persistence.notification

import org.every.nook.api.application.notification.NotificationPort
import org.every.nook.api.application.notification.PlaceConnectionNotification
import org.every.nook.api.infrastructure.persistence.save.UNLINKED_SAVED_POST_ELIGIBILITY_SQL
import org.every.nook.api.infrastructure.persistence.save.UNLINKED_SAVED_POST_FROM_SQL
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate

@Component
class NotificationPersistenceAdapter(private val jdbc: JdbcTemplate) : NotificationPort {
    override fun list(userId: Long, beforeId: Long?, limit: Int): List<PlaceConnectionNotification> = jdbc.query(
        """
        SELECT id, unlinked_post_count, created_at, read_at
        FROM weekly_place_connection_notifications
        WHERE user_id = ? AND id < ?
        ORDER BY id DESC LIMIT ?
        """,
        { row, _ ->
            PlaceConnectionNotification(
                row.getLong("id"),
                row.getLong("unlinked_post_count"),
                row.getTimestamp("created_at").toInstant(),
                row.getTimestamp("read_at")?.toInstant(),
            )
        },
        userId,
        beforeId ?: Long.MAX_VALUE,
        limit,
    )

    override fun hasUnread(userId: Long): Boolean = jdbc.queryForObject(
        """
        SELECT EXISTS (
            SELECT 1 FROM weekly_place_connection_notifications WHERE user_id = ? AND read_at IS NULL
        )
        """,
        Boolean::class.java,
        userId,
    ) == true

    override fun markRead(userId: Long, notificationId: Long, now: Instant) {
        jdbc.update(
            """
            UPDATE weekly_place_connection_notifications SET read_at = ?, updated_at = ?
            WHERE id = ? AND user_id = ? AND read_at IS NULL
            """,
            Timestamp.from(now),
            Timestamp.from(now),
            notificationId,
            userId,
        )
    }

    override fun isPlaceConnectionEnabled(userId: Long): Boolean = jdbc.queryForObject(
        "SELECT NOT EXISTS (SELECT 1 FROM disabled_weekly_place_notifications WHERE user_id = ?)",
        Boolean::class.java,
        userId,
    ) == true

    override fun setPlaceConnectionEnabled(userId: Long, enabled: Boolean) {
        if (enabled) {
            jdbc.update("DELETE FROM disabled_weekly_place_notifications WHERE user_id = ?", userId)
        } else {
            jdbc.update(
                """
                INSERT INTO disabled_weekly_place_notifications (user_id) VALUES (?)
                ON DUPLICATE KEY UPDATE user_id = user_id
                """,
                userId,
            )
        }
    }

    override fun generateWeeklyPlaceConnectionNotifications(date: LocalDate): Int = jdbc.update(
        """
        INSERT INTO weekly_place_connection_notifications (user_id, notification_date, unlinked_post_count)
        SELECT saved.user_id, ?, COUNT(*)
        $UNLINKED_SAVED_POST_FROM_SQL
        INNER JOIN members member ON member.id = saved.user_id AND member.status = 'ACTIVE'
        WHERE $UNLINKED_SAVED_POST_ELIGIBILITY_SQL
          AND NOT EXISTS (
              SELECT 1 FROM disabled_weekly_place_notifications pref WHERE pref.user_id = saved.user_id
          )
        GROUP BY saved.user_id
        ON DUPLICATE KEY UPDATE notification_date = weekly_place_connection_notifications.notification_date
        """,
        date,
    )
}
