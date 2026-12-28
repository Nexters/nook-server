package org.every.nook.api.infrastructure.persistence.group

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PublicArchiveDirectoryPersistenceAdapterTest {
    @Test
    fun `web directory and sitemap exclude private or link only and unavailable posts`() {
        val db = EmbeddedDatabaseBuilder().generateUniqueName(true).setType(EmbeddedDatabaseType.H2).build()
        try {
            val jdbc = JdbcTemplate(db)
            createSchema(jdbc)
            val directory = PublicArchiveDirectoryPersistenceAdapter(jdbc)

            assertEquals(listOf(11L), assertNotNull(directory.findArchive(1, 0)).posts.map { it.id })
            assertEquals(listOf(21L), directory.listIds().places)
            assertEquals(listOf(1L), directory.listIds().archives)
            assertNotNull(directory.findPlace(21))
            assertNotNull(directory.findPost(1, 11))
            assertNull(directory.findPost(1, 12))
            assertNull(directory.findArchive(2, 0))
            assertNull(directory.findPlace(22))
            assertNull(directory.findPost(2, 11))

            jdbc.update("UPDATE user_groups SET visibility = 'PRIVATE' WHERE id = 1")
            assertNull(directory.findArchive(1, 0))
            assertNull(directory.findPlace(21))
            assertNull(directory.findPost(1, 11))
            assertEquals(emptyList(), directory.listIds().archives)
        } finally {
            db.shutdown()
        }
    }

    private fun createSchema(jdbc: JdbcTemplate) {
        listOf(
            """CREATE TABLE user_groups (
                id BIGINT, name VARCHAR(40), description VARCHAR(100), deleted_at TIMESTAMP,
                user_id BIGINT, visibility VARCHAR(16)
            )""",
            "CREATE TABLE group_posts (group_id BIGINT, user_saved_post_id BIGINT, deleted_at TIMESTAMP)",
            """CREATE TABLE user_saved_posts (
                id BIGINT, user_id BIGINT, post_id BIGINT, deleted_at TIMESTAMP, created_at TIMESTAMP
            )""",
            """CREATE TABLE posts (
                id BIGINT, title VARCHAR(40), body VARCHAR(200), canonical_url VARCHAR(200),
                publication_restriction VARCHAR(20) DEFAULT 'NONE', processing_disposition VARCHAR(20)
            )""",
            "CREATE TABLE user_saved_post_places (user_saved_post_id BIGINT, place_id BIGINT)",
            """CREATE TABLE places (
                id BIGINT, name VARCHAR(50), city VARCHAR(50), category VARCHAR(50), thumbnail_url VARCHAR(100)
            )""",
            "CREATE TABLE members (id BIGINT, status VARCHAR(20))",
            "INSERT INTO members VALUES (7, 'ACTIVE')",
            """INSERT INTO user_groups VALUES
                (1, 'public', NULL, NULL, 7, 'PUBLIC'), (2, 'link', NULL, NULL, 7, 'LINK_ONLY')""",
            "INSERT INTO group_posts VALUES (1, 1, NULL), (1, 2, NULL), (2, 3, NULL)",
            """INSERT INTO user_saved_posts VALUES
                (1, 7, 11, NULL, CURRENT_TIMESTAMP), (2, 7, 12, NULL, CURRENT_TIMESTAMP),
                (3, 7, 13, NULL, CURRENT_TIMESTAMP)""",
            """INSERT INTO posts (id, title, body, canonical_url, processing_disposition) VALUES
                (11, 'public', NULL, 'https://example.com', 'OPEN'),
                (12, 'blocked', NULL, 'https://example.com', 'UNPROCESSABLE'),
                (13, 'link only', NULL, 'https://example.com', 'OPEN')""",
            "INSERT INTO user_saved_post_places VALUES (1, 21), (2, 22), (3, 22)",
            "INSERT INTO places VALUES (21, 'public', '서울', '카페', NULL), (22, 'other', NULL, NULL, NULL)",
        ).forEach(jdbc::execute)
    }
}
