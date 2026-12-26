package org.every.nook.api.infrastructure.persistence.processing

import org.every.nook.api.application.admin.AdminAuditLogPort
import org.every.nook.api.application.admin.AdminPostNotFoundException
import org.every.nook.api.application.admin.AdminPostPublicationPort
import org.every.nook.api.application.admin.SetPostPublicationRestriction
import org.every.nook.api.infrastructure.persistence.post.PostJpaRepository
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class AdminPostPublicationAdapter(
    private val posts: PostJpaRepository,
    private val jdbc: JdbcTemplate,
    private val audit: AdminAuditLogPort,
) : AdminPostPublicationPort {
    @Transactional
    override fun set(command: SetPostPublicationRestriction) {
        val post = posts.findBySourceForUpdate("INSTAGRAM", command.instagramPostId)
            ?: throw AdminPostNotFoundException()
        val id = requireNotNull(post.id)
        val restriction = command.restriction.name
        if (post.publicationRestriction == restriction) return
        jdbc.update("UPDATE posts SET publication_restriction = ? WHERE id = ?", restriction, id)
        audit.append(
            AdminAuditLogPort.Entry(
                actor = command.actor,
                action = "POST_PUBLICATION_RESTRICTION_CHANGED",
                targetType = "POST",
                targetId = id.toString(),
                reason = command.reason,
                beforeValue = "{\"restriction\":\"${post.publicationRestriction}\"}",
                afterValue = "{\"restriction\":\"$restriction\"}",
                requestId = null,
            ),
        )
    }
}
