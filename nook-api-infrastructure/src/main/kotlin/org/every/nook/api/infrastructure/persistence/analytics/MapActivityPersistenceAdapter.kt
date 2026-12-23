package org.every.nook.api.infrastructure.persistence.analytics

import org.every.nook.api.application.analytics.MapActivity
import org.every.nook.api.application.analytics.MapActivityCount
import org.every.nook.api.application.analytics.MapActivityName
import org.every.nook.api.application.analytics.MapActivityPort
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import java.sql.Timestamp
import java.time.Instant

@Component
class MapActivityPersistenceAdapter(private val jdbc: JdbcTemplate) : MapActivityPort {
    override fun store(event: MapActivity) {
        jdbc.update(
            """
            INSERT INTO map_activity_events (
                member_id, event_id, event_name, occurred_at, platform, entry_screen,
                place_id, share_target, share_target_id, external_map_app
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE event_id = event_id
            """,
            event.memberId,
            event.eventId.toString(),
            event.name.name,
            Timestamp.from(event.occurredAt),
            event.platform.name,
            event.entryScreen,
            event.placeId,
            event.shareTarget?.name,
            event.shareTargetId,
            event.externalMapApp?.name,
        )
    }

    override fun count(from: Instant, until: Instant): List<MapActivityCount> = jdbc.query(
        """
        WITH events AS (
            SELECT event_name, member_id, COALESCE(share_target, external_map_app) AS dimension
            FROM map_activity_events
            WHERE occurred_at >= ? AND occurred_at < ?
        )
        SELECT event_name, NULL AS dimension, COUNT(DISTINCT member_id) AS users, COUNT(*) AS events
        FROM events GROUP BY event_name
        UNION ALL
        SELECT event_name, dimension, COUNT(DISTINCT member_id), COUNT(*)
        FROM events WHERE dimension IS NOT NULL GROUP BY event_name, dimension
        """,
        { row, _ ->
            MapActivityCount(
                MapActivityName.valueOf(row.getString("event_name")),
                row.getString("dimension"),
                row.getLong("users"),
                row.getLong("events"),
            )
        },
        Timestamp.from(from),
        Timestamp.from(until),
    )
}
