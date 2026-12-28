package org.every.nook.api.infrastructure.recap

import org.every.nook.api.application.recap.BuildGlobalRecap
import org.every.nook.api.application.recap.GetGlobalRecap
import org.every.nook.api.application.recap.GlobalRecap
import org.every.nook.api.application.recap.GlobalRecapPort
import org.every.nook.api.application.recap.RecapPost
import org.every.nook.api.application.recap.TopPlace
import org.springframework.context.annotation.Bean
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class GlobalRecapAdapter(private val store: RecapStore) : GlobalRecapPort {
    @Bean
    fun buildGlobalRecap(port: GlobalRecapPort) = BuildGlobalRecap(port)

    @Bean
    fun getGlobalRecap(port: GlobalRecapPort) = GetGlobalRecap(port)

    override fun load(): GlobalRecap? = store.load(0, GlobalRecap::class.java)

    override fun store(value: GlobalRecap) = store.store(0, value)

    @Transactional(readOnly = true)
    override fun aggregate(): GlobalRecap {
        val posts = store.jdbc.query(
            """
            SELECT p.title, MIN(l.address), COALESCE($IMAGE, MIN(l.thumbnail_url)) AS image_url
            $SAVES
            GROUP BY p.id ORDER BY COUNT(DISTINCT s.id) DESC, p.id LIMIT 3
            """.trimIndent(),
            { row, _ ->
                RecapPost(
                    row.getString(1).orEmpty(),
                    row.getString(2).orEmpty().split(" ").drop(1).take(2).joinToString(" "),
                    row.getString("image_url").orEmpty(),
                )
            },
            store.start,
            store.end,
        )
        val place = store.jdbc.query(
            """
            SELECT l.name, l.address, l.thumbnail_url AS image_url, COUNT(DISTINCT p.id) AS appearances
            $SAVES AND l.id IS NOT NULL
            GROUP BY l.id ORDER BY appearances DESC, l.id LIMIT 1
            """.trimIndent(),
            { row, _ ->
                TopPlace(
                    row.getString(1),
                    row.getString(2).orEmpty(),
                    row.getString("image_url").orEmpty(),
                    row.getInt("appearances"),
                )
            },
            store.start,
            store.end,
        ).firstOrNull()
        return GlobalRecap(posts, place)
    }
}
