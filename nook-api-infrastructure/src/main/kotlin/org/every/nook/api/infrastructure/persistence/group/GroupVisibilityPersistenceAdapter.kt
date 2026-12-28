package org.every.nook.api.infrastructure.persistence.group

import org.every.nook.api.application.group.GroupVisibility
import org.every.nook.api.application.group.GroupVisibilityPort
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.sql.Timestamp
import java.time.Clock
import java.time.Instant

@Component
class GroupVisibilityPersistenceAdapter(
    private val groups: GroupJpaRepository,
    private val shareLinks: GroupShareLinkJpaRepository,
    private val jdbc: JdbcTemplate,
    private val clock: Clock,
) : GroupVisibilityPort {
    override fun find(ownerId: Long, groupId: Long): GroupVisibility? =
        groups.findByIdAndUserId(groupId, ownerId)?.visibility

    @Transactional
    override fun change(ownerId: Long, groupId: Long, visibility: GroupVisibility): GroupVisibility? {
        val group = groups.findByIdAndUserIdForUpdate(groupId, ownerId) ?: return null
        val previous = group.visibility
        if (previous == visibility) return visibility
        when {
            visibility == GroupVisibility.PRIVATE -> suspendSubscriptions(groupId, clock.instant())
            previous == GroupVisibility.PRIVATE -> restoreSubscriptions(groupId)
        }
        group.visibility = visibility
        return visibility
    }

    private fun suspendSubscriptions(groupId: Long, now: Instant) {
        jdbc.update(
            """
            UPDATE group_share_links
            SET revoked_at = ?, updated_at = ?, suspended_by_visibility = TRUE
            WHERE group_id = ? AND revoked_at IS NULL AND (expires_at IS NULL OR expires_at > ?)
            """,
            Timestamp.from(now),
            Timestamp.from(now),
            groupId,
            Timestamp.from(now),
        )
    }

    private fun restoreSubscriptions(groupId: Long) {
        val hasSuspendedSubscribers = jdbc.queryForObject(
            """
            SELECT EXISTS (
                SELECT 1 FROM shared_group_subscriptions subscription
                JOIN group_share_links link ON link.id = subscription.share_link_id
                WHERE link.group_id = ? AND link.suspended_by_visibility = TRUE
            )
            """,
            Boolean::class.java,
            groupId,
        ) == true
        if (!hasSuspendedSubscribers) return

        val token = ShareTokenCodec.generate()
        val linkId = requireNotNull(
            shareLinks.saveAndFlush(GroupShareLinkEntity(groupId, ShareTokenCodec.hash(token), token, null)).id,
        )
        jdbc.update(
            """
            INSERT INTO shared_group_subscriptions (member_id, share_link_id, created_at, updated_at)
            SELECT subscription.member_id, ?, MAX(subscription.created_at), CURRENT_TIMESTAMP(6)
            FROM shared_group_subscriptions subscription
            JOIN group_share_links link ON link.id = subscription.share_link_id
            WHERE link.group_id = ? AND link.suspended_by_visibility = TRUE
            GROUP BY subscription.member_id
            """,
            linkId,
            groupId,
        )
        jdbc.update(
            "UPDATE group_share_links SET suspended_by_visibility = FALSE WHERE group_id = ?",
            groupId,
        )
    }
}
