package org.every.nook.api.infrastructure.persistence.place

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedPlaceOwnerProfilesTest {
    @Test
    fun `returns three distinct owners for active subscriptions inside the filter`() {
        val database = EmbeddedDatabaseBuilder().generateUniqueName(true).setType(EmbeddedDatabaseType.H2).build()
        try {
            val jdbc = JdbcTemplate(database)
            createSchema(jdbc)
            addSource(jdbc, 10, 2, "first.jpg")
            addSource(jdbc, 11, 2, "first.jpg")
            addSource(jdbc, 12, 3, null)
            addSource(jdbc, 13, 4, "third.jpg")
            addSource(jdbc, 14, 5, "fourth.jpg")
            val profiles = SharedPlaceOwnerProfiles(NamedParameterJdbcTemplate(jdbc))

            assertEquals(
                listOf("fourth.jpg", "third.jpg", null),
                profiles.find(1, listOf(7), null).getValue(7).map { it.profileImageUrl },
            )
            assertEquals(
                listOf(null, "first.jpg"),
                profiles.find(1, listOf(7), listOf(10, 11, 12)).getValue(7).map { it.profileImageUrl },
            )
            assertEquals(emptyMap(), profiles.find(9, listOf(7), null))
            jdbc.update("UPDATE group_share_links SET revoked_at = CURRENT_TIMESTAMP WHERE id = 14")
            assertEquals(
                listOf("third.jpg", null, "first.jpg"),
                profiles.find(1, listOf(7), null).getValue(7).map { it.profileImageUrl },
            )
        } finally {
            database.shutdown()
        }
    }

    private fun createSchema(jdbc: JdbcTemplate) {
        listOf(
            "members (id BIGINT PRIMARY KEY, profile_image_url VARCHAR(100))",
            "shared_group_subscriptions (member_id BIGINT, share_link_id BIGINT, created_at TIMESTAMP)",
            "group_share_links (id BIGINT, group_id BIGINT, revoked_at TIMESTAMP, expires_at TIMESTAMP)",
            "user_groups (id BIGINT, user_id BIGINT, deleted_at TIMESTAMP)",
            "group_posts (group_id BIGINT, user_saved_post_id BIGINT, deleted_at TIMESTAMP)",
            "user_saved_posts (id BIGINT, user_id BIGINT, deleted_at TIMESTAMP)",
            "user_saved_post_places (user_saved_post_id BIGINT, place_id BIGINT)",
        ).forEach { jdbc.execute("CREATE TABLE $it") }
    }

    private fun addSource(jdbc: JdbcTemplate, groupId: Long, ownerId: Long, image: String?) {
        jdbc.update("MERGE INTO members KEY(id) VALUES (?, ?)", ownerId, image)
        jdbc.update("INSERT INTO user_groups VALUES (?, ?, NULL)", groupId, ownerId)
        jdbc.update("INSERT INTO group_share_links VALUES (?, ?, NULL, NULL)", groupId, groupId)
        jdbc.update("INSERT INTO group_posts VALUES (?, ?, NULL)", groupId, groupId)
        jdbc.update("INSERT INTO user_saved_posts VALUES (?, ?, NULL)", groupId, ownerId)
        jdbc.update("INSERT INTO user_saved_post_places VALUES (?, 7)", groupId)
        jdbc.update(
            "INSERT INTO shared_group_subscriptions VALUES (1, ?, TIMESTAMP '2026-12-$groupId 00:00:00')",
            groupId,
        )
    }
}
