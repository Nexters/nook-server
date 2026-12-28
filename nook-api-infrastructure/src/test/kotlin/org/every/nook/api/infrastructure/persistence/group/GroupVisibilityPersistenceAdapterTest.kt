package org.every.nook.api.infrastructure.persistence.group

import org.every.nook.api.application.group.GroupVisibility
import org.every.nook.api.domain.group.GroupColor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GroupVisibilityPersistenceAdapterTest {
    @Test
    fun `reopening restores only subscriptions to links suspended by the private transition`() {
        val db = EmbeddedDatabaseBuilder().generateUniqueName(true).setType(EmbeddedDatabaseType.H2).build()
        try {
            val jdbc = JdbcTemplate(db)
            createSchema(jdbc)
            val groups = mock(GroupJpaRepository::class.java)
            val links = mock(GroupShareLinkJpaRepository::class.java)
            val group = GroupEntity(7, "archive", GroupColor.YELLOW)
            `when`(groups.findByIdAndUserIdForUpdate(1, 7)).thenReturn(group)
            val fresh = mock(GroupShareLinkEntity::class.java)
            `when`(fresh.id).thenReturn(103)
            `when`(links.saveAndFlush(any(GroupShareLinkEntity::class.java))).thenReturn(fresh)
            val now = Instant.parse("2026-12-25T12:00:00Z")
            val adapter = GroupVisibilityPersistenceAdapter(groups, links, jdbc, Clock.fixed(now, ZoneOffset.UTC))

            assertNull(adapter.change(8, 1, GroupVisibility.PRIVATE))
            assertEquals(GroupVisibility.PRIVATE, adapter.change(7, 1, GroupVisibility.PRIVATE))
            val suspended = jdbc.queryForList(
                "SELECT id FROM group_share_links WHERE suspended_by_visibility = TRUE",
                Long::class.java,
            )
            assertEquals(listOf(101L), suspended)
            assertEquals(GroupVisibility.PUBLIC, adapter.change(7, 1, GroupVisibility.PUBLIC))
            val restored = jdbc.queryForList(
                "SELECT member_id FROM shared_group_subscriptions WHERE share_link_id = 103",
                Long::class.java,
            )
            assertEquals(listOf(9L), restored)
            val oldActive = jdbc.queryForObject(
                "SELECT COUNT(*) FROM group_share_links WHERE revoked_at IS NULL",
                Long::class.java,
            )
            assertEquals(0L, oldActive)
        } finally {
            db.shutdown()
        }
    }

    private fun createSchema(jdbc: JdbcTemplate) {
        listOf(
            """CREATE TABLE group_share_links (
                id BIGINT PRIMARY KEY, group_id BIGINT, revoked_at TIMESTAMP, expires_at TIMESTAMP,
                updated_at TIMESTAMP, suspended_by_visibility BOOLEAN DEFAULT FALSE
            )""",
            """CREATE TABLE shared_group_subscriptions (
                member_id BIGINT, share_link_id BIGINT, created_at TIMESTAMP, updated_at TIMESTAMP,
                UNIQUE (member_id, share_link_id)
            )""",
            """INSERT INTO group_share_links (id, group_id, revoked_at) VALUES
                (101, 1, NULL), (102, 1, TIMESTAMP '2026-01-01 00:00:00')""",
            """INSERT INTO shared_group_subscriptions VALUES
                (9, 101, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP), (10, 102, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)""",
        ).forEach(jdbc::execute)
    }
}
