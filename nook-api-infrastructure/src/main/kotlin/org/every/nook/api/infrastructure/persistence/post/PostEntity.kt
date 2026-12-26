package org.every.nook.api.infrastructure.persistence.post

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import org.every.nook.api.domain.post.Post
import org.every.nook.api.domain.post.PostSource
import org.every.nook.api.infrastructure.persistence.BaseEntity
import java.time.Instant

@Entity
@Table(
    name = "posts",
    uniqueConstraints = [
        UniqueConstraint(
            name = "idx_u_source_type_external_post_id",
            columnNames = ["source_type", "external_post_id"],
        ),
    ],
)
class PostEntity(
    @Column(
        name = "source_type",
        nullable = false,
        length = PostSource.MAX_SOURCE_TYPE_LENGTH,
        columnDefinition = "VARCHAR(50) COLLATE utf8mb4_bin",
    )
    val sourceType: String,
    @Column(
        name = "external_post_id",
        nullable = false,
        length = PostSource.MAX_EXTERNAL_POST_ID_LENGTH,
        columnDefinition = "VARCHAR(255) COLLATE utf8mb4_bin",
    )
    val externalPostId: String,
    @Column(name = "canonical_url", nullable = false, length = Post.MAX_CANONICAL_URL_LENGTH)
    val canonicalUrl: String,
    @Column(name = "author_identifier", nullable = true, length = Post.MAX_AUTHOR_IDENTIFIER_LENGTH)
    var authorIdentifier: String? = null,
    @Column(name = "title", nullable = true, length = Post.MAX_TITLE_LENGTH)
    var title: String? = null,
    @Column(name = "body", nullable = true, columnDefinition = "TEXT")
    var body: String? = null,
    @Column(name = "published_at", nullable = true)
    var publishedAt: Instant? = null,
    @Column(
        name = "source_location_tag",
        nullable = true,
        length = Post.MAX_SOURCE_LOCATION_TAG_LENGTH,
    )
    var sourceLocationTag: String? = null,
    @Column(name = "content_manually_overridden", nullable = false)
    var contentManuallyOverridden: Boolean = false,
) : BaseEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    var id: Long? = null
        protected set

    @Column(
        name = "parsing_alert_fingerprint",
        nullable = true,
        length = 64,
        insertable = false,
        updatable = false,
        columnDefinition = "VARCHAR(64) COMMENT '마지막 게시물 처리 요약 알림 상태 해시'",
    )
    var parsingAlertFingerprint: String? = null
        protected set

    @Column(
        name = "processing_disposition",
        nullable = false,
        length = 20,
        insertable = false,
        updatable = false,
        columnDefinition = "VARCHAR(20) DEFAULT 'OPEN' COMMENT '운영 처리 상태 OPEN 또는 UNPROCESSABLE'",
    )
    var processingDisposition: String = "OPEN"
        protected set

    @Column(
        name = "processing_disposition_reason",
        nullable = true,
        length = 500,
        insertable = false,
        updatable = false,
        columnDefinition = "VARCHAR(500) COMMENT '운영 처리 상태 변경 사유'",
    )
    var processingDispositionReason: String? = null
        protected set

    @Column(
        name = "processing_disposition_changed_at",
        nullable = true,
        insertable = false,
        updatable = false,
        columnDefinition = "TIMESTAMP(6) COMMENT '운영 처리 상태 변경 시각'",
    )
    var processingDispositionChangedAt: Instant? = null
        protected set

    @Column(
        name = "publication_restriction",
        nullable = false,
        length = 20,
        insertable = false,
        updatable = false,
        columnDefinition = "VARCHAR(20) DEFAULT 'NONE' COMMENT '게시물 공개 제한 상태'",
    )
    var publicationRestriction: String = "NONE"
        protected set

    val publiclyVisible: Boolean
        get() = publicationRestriction == "NONE"

    val rightsBlocked: Boolean
        get() = publicationRestriction == "RIGHTS_BLOCKED"

    fun updateContent(post: Post) {
        if (contentManuallyOverridden) return
        authorIdentifier = post.authorIdentifier
        title = post.title
        body = post.body
        publishedAt = post.publishedAt
        sourceLocationTag = post.sourceLocationTag
    }

    fun updateFromAdmin(authorIdentifier: String?, title: String?, body: String?, sourceLocationTag: String?) {
        this.authorIdentifier = authorIdentifier
        this.title = title
        this.body = body
        this.sourceLocationTag = sourceLocationTag
        contentManuallyOverridden = true
    }

    fun updateTitleFromAdmin(title: String?) {
        this.title = title
        contentManuallyOverridden = true
    }

    fun updateTitleFromParsing(title: String?) {
        if (!contentManuallyOverridden) {
            this.title = title
        }
    }
}
