package org.every.nook.api.infrastructure.persistence.place

import org.every.nook.api.application.place.SharedPlaceOwnerProfileView
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component

@Component
class SharedPlaceOwnerProfiles(private val jdbc: NamedParameterJdbcTemplate) {
    fun find(userId: Long, placeIds: List<Long>, groupIds: List<Long>?): Map<Long, List<SharedPlaceOwnerProfileView>> {
        if (placeIds.isEmpty() || groupIds?.isEmpty() == true) return emptyMap()
        return jdbc.query(
            QUERY,
            mapOf(
                "userId" to userId,
                "placeIds" to placeIds,
                "filterByGroups" to (groupIds != null),
                "groupIds" to (groupIds ?: listOf(0L)),
            ),
        ) { row, _ ->
            row.getLong("place_id") to SharedPlaceOwnerProfileView(row.getString("profile_image_url"))
        }.groupBy({ it.first }, { it.second })
    }

    private companion object {
        const val QUERY = """
            WITH owners AS (
                SELECT pp.place_id, g.user_id AS owner_id, MAX(s.created_at) AS subscribed_at
                FROM shared_group_subscriptions s
                JOIN group_share_links l ON l.id = s.share_link_id
                JOIN user_groups g ON g.id = l.group_id
                JOIN group_posts gp ON gp.group_id = g.id
                JOIN user_saved_posts sp ON sp.id = gp.user_saved_post_id AND sp.user_id = g.user_id
                JOIN user_saved_post_places pp ON pp.user_saved_post_id = sp.id
                WHERE s.member_id = :userId AND g.user_id <> :userId
                  AND pp.place_id IN (:placeIds)
                  AND (:filterByGroups = FALSE OR g.id IN (:groupIds))
                  AND l.revoked_at IS NULL
                  AND (l.expires_at IS NULL OR l.expires_at > CURRENT_TIMESTAMP(6))
                  AND g.deleted_at IS NULL AND gp.deleted_at IS NULL AND sp.deleted_at IS NULL
                GROUP BY pp.place_id, g.user_id
            ), ranked AS (
                SELECT owners.place_id, member.profile_image_url,
                       ROW_NUMBER() OVER (
                           PARTITION BY owners.place_id ORDER BY owners.subscribed_at DESC, owners.owner_id DESC
                       ) AS owner_rank
                FROM owners
                JOIN members member ON member.id = owners.owner_id
            )
            SELECT place_id, profile_image_url FROM ranked
            WHERE owner_rank <= 3
            ORDER BY place_id, owner_rank
        """
    }
}
