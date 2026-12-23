package org.every.nook.api.infrastructure.persistence.analytics

import org.every.nook.api.application.analytics.GetMapActivityUseCase
import org.every.nook.api.application.analytics.MapActivity
import org.every.nook.api.application.analytics.MapActivityName
import org.every.nook.api.application.analytics.MapActivityPlatform
import org.every.nook.api.application.analytics.MapActivityShareTarget
import org.every.nook.api.application.analytics.RecordMapActivityUseCase
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MapActivityPersistenceAdapterTest {
    @Test
    fun `deduplicates retries and counts unique users per dimension before KST today`() {
        val database = EmbeddedDatabaseBuilder().generateUniqueName(true).setType(EmbeddedDatabaseType.H2).build()
        try {
            val jdbc = JdbcTemplate(database)
            jdbc.execute("SET MODE MySQL")
            jdbc.execute(SCHEMA)
            val port = MapActivityPersistenceAdapter(jdbc)
            val clock = Clock.fixed(Instant.parse("2026-12-21T18:00:00Z"), ZoneOffset.UTC)
            val record = RecordMapActivityUseCase(port, clock)
            val initial = share("2026-12-14T15:00:00Z")
            record(initial)
            record(initial)
            record(initial.copy(eventId = UUID.randomUUID()))
            record(initial.copy(memberId = 2, shareTarget = MapActivityShareTarget.ARCHIVE))
            record(share("2026-12-14T14:59:59Z"))
            record(share("2026-12-21T15:00:00Z"))
            assertFailsWith<IllegalArgumentException> { record(initial.copy(shareTarget = null)) }

            val report = GetMapActivityUseCase(port, clock)
            val shares = report(7).filter { it.name == MapActivityName.SHARE_SHEET_OPEN }
                .associate { it.dimension to (it.users to it.events) }
            assertEquals(mapOf(null to (2L to 3L), "POST" to (1L to 2L), "ARCHIVE" to (1L to 1L)), shares)
            assertEquals(4L, report(30).first { it.name == MapActivityName.SHARE_SHEET_OPEN }.events)
        } finally {
            database.shutdown()
        }
    }

    private fun share(at: String) = MapActivity(
        UUID.randomUUID(),
        1,
        MapActivityName.SHARE_SHEET_OPEN,
        Instant.parse(at),
        MapActivityPlatform.IOS,
        "post_detail",
        null,
        MapActivityShareTarget.POST,
        3,
        null,
    )

    private companion object {
        const val SCHEMA = """
            CREATE TABLE map_activity_events (
                member_id BIGINT, event_id VARCHAR(36), event_name VARCHAR(30), occurred_at TIMESTAMP(6),
                platform VARCHAR(10), entry_screen VARCHAR(40), place_id BIGINT, share_target VARCHAR(10),
                share_target_id BIGINT, external_map_app VARCHAR(10), UNIQUE (member_id, event_id)
            )
        """
    }
}
