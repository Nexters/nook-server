package org.every.nook.api.infrastructure.persistence.group

import org.every.nook.api.application.group.PublicArchiveDirectoryPort
import org.every.nook.api.application.group.PublicDirectoryArchive
import org.every.nook.api.application.group.PublicDirectoryEntry
import org.every.nook.api.application.group.PublicDirectoryIds
import org.every.nook.api.application.group.PublicDirectoryPlace
import org.every.nook.api.application.group.PublicDirectoryPost
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class PublicArchiveDirectoryPersistenceAdapter(private val jdbc: JdbcTemplate) : PublicArchiveDirectoryPort {
    @Transactional(readOnly = true)
    override fun findArchive(id: Long, page: Int): PublicDirectoryArchive? {
        val archive = jdbc.query(
            """
            SELECT g.name, g.description FROM user_groups g WHERE g.id = ? AND $PUBLIC_ARCHIVE
            """,
            { row, _ -> row.getString("name") to row.getString("description") },
            id,
        ).singleOrNull() ?: return null
        val posts = jdbc.query(
            """
            SELECT p.id, COALESCE(NULLIF(p.title, ''), '게시물') AS name
            $PUBLIC_ARCHIVE_POSTS AND g.id = ?
            GROUP BY p.id, p.title
            ORDER BY MAX(sp.created_at) DESC, p.id DESC LIMIT ? OFFSET ?
            """,
            { row, _ -> PublicDirectoryEntry(row.getLong("id"), row.getString("name")) },
            id,
            MAX_PAGE_ITEMS + 1,
            page.toLong() * MAX_PAGE_ITEMS,
        )
        val places = jdbc.query(
            """
            SELECT DISTINCT place.id, place.name
            $PUBLIC_ARCHIVE_PLACES AND g.id = ?
            ORDER BY place.id LIMIT ? OFFSET ?
            """,
            { row, _ -> PublicDirectoryEntry(row.getLong("id"), row.getString("name")) },
            id,
            MAX_PAGE_ITEMS + 1,
            page.toLong() * MAX_PAGE_ITEMS,
        )
        val image = jdbc.query(
            """
            SELECT place.thumbnail_url $PUBLIC_ARCHIVE_PLACES AND g.id = ?
              AND place.thumbnail_url IS NOT NULL ORDER BY sp.created_at DESC, place.id LIMIT 1
            """,
            { row, _ -> row.getString("thumbnail_url") },
            id,
        ).firstOrNull()
        return PublicDirectoryArchive(
            archive.first,
            archive.second,
            image,
            posts.take(MAX_PAGE_ITEMS),
            places.take(MAX_PAGE_ITEMS),
            posts.size > MAX_PAGE_ITEMS || places.size > MAX_PAGE_ITEMS,
        )
    }

    override fun findPost(archiveId: Long, id: Long): PublicDirectoryPost? = jdbc.query(
        """
        SELECT p.title, p.body, p.canonical_url $PUBLIC_ARCHIVE_POSTS AND g.id = ? AND p.id = ? LIMIT 1
        """,
        { row, _ ->
            PublicDirectoryPost(row.getString("title"), row.getString("body"), row.getString("canonical_url"))
        },
        archiveId,
        id,
    ).singleOrNull()

    override fun findPlace(id: Long): PublicDirectoryPlace? = jdbc.query(
        """
        SELECT place.name, place.city, place.category, place.thumbnail_url
        $PUBLIC_ARCHIVE_PLACES AND place.id = ? LIMIT 1
        """,
        { row, _ ->
            PublicDirectoryPlace(
                row.getString("name"),
                row.getString("city"),
                row.getString("category"),
                row.getString("thumbnail_url"),
            )
        },
        id,
    ).singleOrNull()

    @Transactional(readOnly = true)
    override fun listIds(): PublicDirectoryIds {
        val archives = jdbc.queryForList(
            "SELECT g.id FROM user_groups g WHERE $PUBLIC_ARCHIVE ORDER BY g.id LIMIT ?",
            Long::class.java,
            MAX_ARCHIVE_URLS,
        )
        val places = jdbc.queryForList(
            "SELECT DISTINCT place.id $PUBLIC_ARCHIVE_PLACES ORDER BY place.id LIMIT ?",
            Long::class.java,
            MAX_PLACE_URLS,
        )
        return PublicDirectoryIds(archives.filterNotNull(), places.filterNotNull())
    }

    private companion object {
        const val MAX_PAGE_ITEMS = 100
        const val MAX_ARCHIVE_URLS = 25_000
        const val MAX_PLACE_URLS = 25_000
        const val PUBLIC_ARCHIVE = """
            g.deleted_at IS NULL AND g.visibility = 'PUBLIC'
            AND EXISTS (SELECT 1 FROM members owner WHERE owner.id = g.user_id AND owner.status = 'ACTIVE')
        """
        const val POST_JOINS = """
            FROM user_groups g
            JOIN group_posts gp ON gp.group_id = g.id AND gp.deleted_at IS NULL
            JOIN user_saved_posts sp ON sp.id = gp.user_saved_post_id AND sp.user_id = g.user_id AND sp.deleted_at IS NULL
            JOIN posts p ON p.id = sp.post_id AND p.processing_disposition = 'OPEN' AND p.publication_restriction = 'NONE'
        """
        const val PUBLIC_ARCHIVE_POSTS = "$POST_JOINS WHERE $PUBLIC_ARCHIVE"
        const val PUBLIC_ARCHIVE_PLACES = """
            $POST_JOINS
            JOIN user_saved_post_places pp ON pp.user_saved_post_id = sp.id
            JOIN places place ON place.id = pp.place_id
            WHERE $PUBLIC_ARCHIVE
        """
    }
}
