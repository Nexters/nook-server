package org.every.nook.api.infrastructure.persistence.discover

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DiscoverReadPersistenceAdapterTest {
    @Test
    fun `only public linked posts are recommended and private saves never inflate the public count`() {
        val db = EmbeddedDatabaseBuilder().generateUniqueName(true).setType(EmbeddedDatabaseType.H2).build()
        try {
            val jdbc = JdbcTemplate(db)
            createSchema(jdbc)
            val adapter = DiscoverReadPersistenceAdapter(NamedParameterJdbcTemplate(jdbc))

            assertEquals(listOf(11L), adapter.candidates().map { it.postId })
            assertEquals(listOf(11L), adapter.cards(listOf(11L, 12L, 13L)).map { it.id })
            assertEquals(2, assertNotNull(adapter.post(11)).saverCount)
            assertNull(adapter.post(12))
            assertNull(adapter.post(13))

            jdbc.update("UPDATE posts SET publication_restriction = 'PUBLIC_RESTRICTED' WHERE id = 11")
            assertEquals(emptyList(), adapter.candidates())
            assertNull(adapter.post(11))
            jdbc.update("UPDATE posts SET publication_restriction = 'NONE' WHERE id = 11")

            jdbc.update("UPDATE user_groups SET visibility = 'PRIVATE' WHERE id = 1")
            assertEquals(emptyList(), adapter.cards(listOf(11L)))
            assertNull(adapter.post(11))
        } finally {
            db.shutdown()
        }
    }

    private fun createSchema(jdbc: JdbcTemplate) {
        listOf(
            "CREATE TABLE discover_place_popularity (place_id BIGINT, score BIGINT)",
            "CREATE TABLE members (id BIGINT, status VARCHAR(20))",
            "CREATE TABLE user_groups (id BIGINT, user_id BIGINT, visibility VARCHAR(16), deleted_at TIMESTAMP)",
            "CREATE TABLE group_posts (group_id BIGINT, user_saved_post_id BIGINT, deleted_at TIMESTAMP)",
            """CREATE TABLE user_saved_posts (
                id BIGINT, user_id BIGINT, post_id BIGINT, deleted_at TIMESTAMP, created_at TIMESTAMP
            )""",
            """CREATE TABLE posts (
                id BIGINT, title VARCHAR(40), body VARCHAR(200), author_identifier VARCHAR(40),
                source_type VARCHAR(20), publication_restriction VARCHAR(20) DEFAULT 'NONE', processing_disposition VARCHAR(20)
            )""",
            "CREATE TABLE user_saved_post_places (user_saved_post_id BIGINT, place_id BIGINT, display_order INT)",
            "CREATE TABLE places (id BIGINT, name VARCHAR(50), city VARCHAR(50))",
            """CREATE TABLE post_media (
                id BIGINT, post_id BIGINT, media_type VARCHAR(10), media_url VARCHAR(100),
                thumbnail_url VARCHAR(100), display_order INT
            )""",
            "INSERT INTO members VALUES (7, 'ACTIVE'), (8, 'ACTIVE'), (9, 'ACTIVE')",
            """INSERT INTO user_groups VALUES
                (1, 7, 'PUBLIC', NULL), (2, 8, 'PRIVATE', NULL), (3, 9, 'PUBLIC', NULL)""",
            "INSERT INTO group_posts VALUES (1, 1, NULL), (2, 2, NULL), (3, 3, NULL), (1, 4, NULL), (2, 5, NULL)",
            """INSERT INTO user_saved_posts VALUES
                (1, 7, 11, NULL, CURRENT_TIMESTAMP), (2, 8, 11, NULL, CURRENT_TIMESTAMP),
                (3, 9, 11, NULL, CURRENT_TIMESTAMP), (4, 7, 12, NULL, CURRENT_TIMESTAMP),
                (5, 8, 13, NULL, CURRENT_TIMESTAMP)""",
            """INSERT INTO posts (id, title, body, author_identifier, source_type, processing_disposition) VALUES
                (11, 'public', NULL, 'original', 'INSTAGRAM', 'OPEN'),
                (12, 'unavailable', NULL, 'original', 'INSTAGRAM', 'UNPROCESSABLE'),
                (13, 'private', NULL, 'original', 'INSTAGRAM', 'OPEN')""",
            "INSERT INTO user_saved_post_places VALUES (1, 21, 0), (2, 21, 0), (4, 21, 0), (5, 21, 0)",
            "INSERT INTO places VALUES (21, 'public', '서울')",
        ).forEach(jdbc::execute)
    }
}
