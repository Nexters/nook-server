package org.every.nook.api.infrastructure.recap

import org.every.nook.api.application.recap.BuildPersonalRecap
import org.every.nook.api.application.recap.GetPersonalRecap
import org.every.nook.api.application.recap.PersonalRecap
import org.every.nook.api.application.recap.PersonalRecapPort
import org.every.nook.api.application.recap.RecapPeriod
import org.every.nook.api.application.recap.SaveRow
import org.every.nook.api.application.recap.SavedPlace
import org.springframework.context.annotation.Bean
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.time.Instant

@Component
class PersonalRecapAdapter(private val store: RecapStore, private val mapper: ObjectMapper) : PersonalRecapPort {
    @Bean
    fun buildPersonalRecap(port: PersonalRecapPort) = BuildPersonalRecap(port)

    @Bean
    fun getPersonalRecap(port: PersonalRecapPort) = GetPersonalRecap(port)

    override fun load(user: Long) = store.load(user, PersonalRecap::class.java)

    override fun store(user: Long, value: PersonalRecap) = store.store(user, value)

    override fun pendingUsers(): List<Long> = store.jdbc.queryForList(
        """
        SELECT m.id FROM members m LEFT JOIN annual_recaps r ON r.user_id = m.id AND r.recap_year = ?
        WHERE m.status = 'ACTIVE' AND m.created_at < FROM_UNIXTIME(?) AND r.user_id IS NULL
        ORDER BY m.id
        """.trimIndent(),
        Long::class.javaObjectType,
        RecapPeriod.YEAR,
        store.end,
    ).filterNotNull()

    override fun nickname(user: Long): String = store.jdbc.queryForObject(
        "SELECT nickname FROM members WHERE id = ? AND status = 'ACTIVE'",
        String::class.java,
        user,
    ).orEmpty()

    override fun archives(user: Long): Int = store.jdbc.queryForObject(
        """
        SELECT COUNT(*) FROM user_groups WHERE user_id = ? AND deleted_at IS NULL
        AND created_at >= FROM_UNIXTIME(?) AND created_at < FROM_UNIXTIME(?)
        """.trimIndent(),
        Int::class.javaObjectType,
        user,
        store.start,
        store.end,
    ) ?: 0

    override fun saves(user: Long): List<SaveRow> = store.jdbc.query(
        """
        SELECT p.id, p.title, UNIX_TIMESTAMP(s.created_at) AS saved, $IMAGE AS image_url,
               l.id AS place_id, l.name, l.address, COALESCE(link.thumbnail_url, l.thumbnail_url) AS photo,
               l.representative_tags
        $SAVES AND s.user_id = ?
        ORDER BY s.created_at, s.id, link.display_order
        """.trimIndent(),
        { row, _ ->
            SaveRow(
                row.getLong("id"),
                row.getString("title").orEmpty(),
                row.getString("image_url").orEmpty(),
                Instant.ofEpochSecond(row.getLong("saved")).atZone(RecapPeriod.zone).toLocalDateTime(),
                row.getObject("place_id", Long::class.javaObjectType),
                SavedPlace(
                    row.getString("name").orEmpty(),
                    row.getString("address").orEmpty(),
                    row.getString("photo").orEmpty(),
                ),
                row.getString("representative_tags")?.let { mapper.readValue(it, Array<String>::class.java).toList() }
                    .orEmpty(),
            )
        },
        store.start,
        store.end,
        user,
    )
}
