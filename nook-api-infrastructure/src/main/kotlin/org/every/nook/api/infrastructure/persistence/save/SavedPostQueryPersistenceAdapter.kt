package org.every.nook.api.infrastructure.persistence.save

import org.every.nook.api.application.group.GroupPostPage
import org.every.nook.api.application.group.GroupPostSummary
import org.every.nook.api.application.group.port.GroupPostQueryPort
import org.every.nook.api.application.place.PlaceTagCatalogQueryPort
import org.every.nook.api.application.place.PlaceTagCatalogSnapshot
import org.every.nook.api.application.place.PlaceThumbnailParsingStatusView
import org.every.nook.api.application.place.snapshot
import org.every.nook.api.application.post.model.PlaceParsingFailureReasonView
import org.every.nook.api.application.post.model.PlaceParsingStatusView
import org.every.nook.api.application.post.model.PostProcessingStatusView
import org.every.nook.api.application.post.model.PostProcessingView
import org.every.nook.api.application.post.model.SavedPostDetail
import org.every.nook.api.application.post.model.SavedPostGroup
import org.every.nook.api.application.post.model.SavedPostMedia
import org.every.nook.api.application.post.model.SavedPostMediaType
import org.every.nook.api.application.post.model.SavedPostPage
import org.every.nook.api.application.post.model.SavedPostPlace
import org.every.nook.api.application.post.model.SavedPostSummary
import org.every.nook.api.application.post.port.SavedPostQueryPort
import org.every.nook.api.application.post.port.UnlinkedSavedPostQueryPort
import org.every.nook.api.domain.place.PlaceParsingStatus
import org.every.nook.api.domain.place.PlaceTag
import org.every.nook.api.domain.post.PostContentParsingStatus
import org.every.nook.api.infrastructure.persistence.group.GroupJpaRepository
import org.every.nook.api.infrastructure.persistence.group.GroupPostJpaRepository
import org.every.nook.api.infrastructure.persistence.member.MemberJpaRepository
import org.every.nook.api.infrastructure.persistence.place.PlaceEntity
import org.every.nook.api.infrastructure.persistence.place.PlaceJpaRepository
import org.every.nook.api.infrastructure.persistence.place.PlaceParsingJobEntity
import org.every.nook.api.infrastructure.persistence.place.PlaceParsingJobJpaRepository
import org.every.nook.api.infrastructure.persistence.place.UserPlaceBookmarkJpaRepository
import org.every.nook.api.infrastructure.persistence.place.effectiveThumbnailParsingStatus
import org.every.nook.api.infrastructure.persistence.post.PostContentParsingJobEntity
import org.every.nook.api.infrastructure.persistence.post.PostContentParsingJobJpaRepository
import org.every.nook.api.infrastructure.persistence.post.PostEntity
import org.every.nook.api.infrastructure.persistence.post.PostHashtagJpaRepository
import org.every.nook.api.infrastructure.persistence.post.PostJpaRepository
import org.every.nook.api.infrastructure.persistence.post.PostMediaEntity
import org.every.nook.api.infrastructure.persistence.post.PostMediaJpaRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Component
class SavedPostQueryPersistenceAdapter(
    private val savedPostRepository: UserSavedPostJpaRepository,
    private val unlinkedPostRepository: UnlinkedSavedPostJpaRepository,
    private val postRepository: PostJpaRepository,
    private val mediaRepository: PostMediaJpaRepository,
    private val hashtagRepository: PostHashtagJpaRepository,
    private val savedPostPlaceRepository: UserSavedPostPlaceJpaRepository,
    private val placeRepository: PlaceJpaRepository,
    private val bookmarkRepository: UserPlaceBookmarkJpaRepository,
    private val parsingJobRepository: PlaceParsingJobJpaRepository,
    private val contentParsingJobRepository: PostContentParsingJobJpaRepository,
    private val groupRepository: GroupJpaRepository,
    private val groupPostRepository: GroupPostJpaRepository,
    private val memberRepository: MemberJpaRepository,
    private val tagCatalogPort: PlaceTagCatalogQueryPort = PlaceTagCatalogQueryPort { PlaceTag.defaultDefinitions },
    private val clock: Clock = Clock.systemUTC(),
) : SavedPostQueryPort,
    UnlinkedSavedPostQueryPort,
    GroupPostQueryPort {
    @Transactional(readOnly = true)
    override fun countUnlinked(userId: Long): Long = unlinkedPostRepository.countUnlinked(userId)

    @Transactional(readOnly = true)
    override fun findUnlinked(userId: Long, page: Int, size: Int): SavedPostPage =
        unlinkedPostRepository.findUnlinked(userId, PageRequest.of(page, size)).toPage(usePlaceThumbnail = false)

    @Transactional(readOnly = true)
    override fun findAll(userId: Long, page: Int, size: Int): SavedPostPage {
        val pageable = PageRequest.of(
            page,
            size,
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")),
        )
        return savedPostRepository.findAllByUserId(userId, pageable).toPage(usePlaceThumbnail = true)
    }

    @Transactional(readOnly = true)
    override fun findAll(userId: Long, groupId: Long, page: Int, size: Int): GroupPostPage? =
        findGroupPosts(userId, groupId, page, size, shared = false)

    @Transactional(readOnly = true)
    override fun findShared(userId: Long, groupId: Long, page: Int, size: Int): GroupPostPage? =
        findGroupPosts(userId, groupId, page, size, shared = true)

    private fun findGroupPosts(userId: Long, groupId: Long, page: Int, size: Int, shared: Boolean): GroupPostPage? {
        val group = groupRepository.findByIdAndUserId(groupId, userId) ?: return null
        val owner = memberRepository.findById(group.userId).orElse(null) ?: return null
        val pageable = PageRequest.of(
            page,
            size,
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")),
        )
        val savedPosts = savedPostRepository.findAllByUserIdAndGroupId(userId, groupId, pageable, shared)
        val savedPostPage = savedPosts.toPage(usePlaceThumbnail = false)
        val savedPostIds = savedPosts.content.mapNotNull(UserSavedPostEntity::id)
        val placeCountsBySavedPostId = if (savedPostIds.isEmpty()) {
            emptyMap()
        } else {
            savedPostPlaceRepository
                .findAllByUserSavedPostIdInOrderByUserSavedPostIdAscSequenceAsc(savedPostIds)
                .groupingBy { it.userSavedPostId }
                .eachCount()
        }

        return GroupPostPage(
            ownerNickname = owner.nickname,
            items = savedPostPage.items.map { post ->
                GroupPostSummary(
                    post = post,
                    placeCount = placeCountsBySavedPostId.getOrDefault(post.postId, 0).toLong()
                        .takeUnless { post.unavailable } ?: 0L,
                )
            },
            page = savedPostPage.page,
            size = savedPostPage.size,
            totalElements = savedPostPage.totalElements,
            totalPages = savedPostPage.totalPages,
            hasNext = savedPostPage.hasNext,
        )
    }

    private fun Page<UserSavedPostEntity>.toPage(usePlaceThumbnail: Boolean): SavedPostPage {
        val savedPosts = this
        val sourcePostIds = savedPosts.content.map(UserSavedPostEntity::postId)
        val savedPostIds = savedPosts.content.mapNotNull(UserSavedPostEntity::id)
        val postsById = if (sourcePostIds.isEmpty()) {
            emptyMap()
        } else {
            postRepository.findAllById(sourcePostIds).associateBy { requireNotNull(it.id) }
        }
        val firstMediaByPostId = mediaRepository.findFirstMediaByPostId(sourcePostIds)
        val savedPostPlaces = savedPostPlaceRepository.findSavedPostPlaces(savedPostIds)
        val savedPostIdsWithPlaces = savedPostPlaces.mapTo(mutableSetOf()) { it.userSavedPostId }
        val firstPlaceThumbnailBySavedPostId = if (usePlaceThumbnail) {
            findFirstPlaceThumbnailBySavedPostId(savedPostPlaces)
        } else {
            emptyMap()
        }
        val contentJobByPostId = if (sourcePostIds.isEmpty()) {
            emptyMap()
        } else {
            contentParsingJobRepository.findAllByPostIdIn(sourcePostIds).associate {
                it.postId to it
            }
        }
        val placeJobByPostId = if (sourcePostIds.isEmpty()) {
            emptyMap()
        } else {
            parsingJobRepository.findAllByPostIdIn(sourcePostIds).associate {
                it.postId to it
            }
        }
        return SavedPostPage(
            items = savedPosts.content.mapNotNull { savedPost ->
                val contentJob = contentJobByPostId[savedPost.postId]
                val placeJob = placeJobByPostId[savedPost.postId]
                val processing = PostProcessingView.from(
                    contentStatus = savedPost.ownContentStatus(contentJob),
                    placeStatus = savedPost.ownPlaceStatus(placeJob?.status, savedPost.id in savedPostIdsWithPlaces),
                    contentStartedAt = contentJob?.processingStartedAt(),
                    placeStartedAt = placeJob?.processingStartedAt(),
                    now = clock.instant(),
                    contentProgress = contentJob?.progress(),
                    placeProgress = placeJob?.progress(),
                )
                postsById[savedPost.postId]?.toSummary(
                    savedPost = savedPost,
                    representativeMedia = firstPlaceThumbnailBySavedPostId[savedPost.id]
                        ?.let { SavedPostMedia(SavedPostMediaType.IMAGE, it, THUMBNAIL_SEQUENCE) }
                        ?: firstMediaByPostId[savedPost.postId],
                    processing = processing,
                )
            },
            page = savedPosts.number,
            size = savedPosts.size,
            totalElements = savedPosts.totalElements,
            totalPages = savedPosts.totalPages,
            hasNext = savedPosts.hasNext(),
        )
    }

    @Transactional(readOnly = true)
    override fun findDetail(userId: Long, postId: Long): SavedPostDetail? {
        val savedPost = savedPostRepository.findByIdAndUserId(postId, userId) ?: return null
        val sourcePost = postRepository.findById(savedPost.postId).orElse(null) ?: return null
        return if (sourcePost.rightsBlocked) {
            unavailableDetail(savedPost, findGroups(userId, listOf(postId)).getValue(postId))
        } else {
            readDetail(userId, postId, savedPost, sourcePost)
        }
    }

    private fun readDetail(
        userId: Long,
        postId: Long,
        savedPost: UserSavedPostEntity,
        sourcePost: PostEntity,
    ): SavedPostDetail {
        val media = mediaRepository
            .findAllByPostIdInOrderByPostIdAscSequenceAsc(listOf(savedPost.postId))
            .map { it.toView() }
        val hashtags = hashtagRepository
            .findAllByPostIdOrderBySequenceAsc(savedPost.postId)
            .map { it.hashtag }
        val savedPostPlaces = savedPostPlaceRepository.findAllByUserSavedPostIdOrderBySequenceAsc(postId)
        val placesById = placeRepository.findAllById(savedPostPlaces.map { it.placeId })
            .associateBy { requireNotNull(it.id) }
        val bookmarks = if (savedPostPlaces.isEmpty()) {
            emptyList()
        } else {
            bookmarkRepository.findAllByUserIdAndPlaceIdIn(userId, savedPostPlaces.map { it.placeId })
        }
        val bookmarkedPlaceIds = bookmarks.mapTo(mutableSetOf()) { it.placeId }
        val memoByPlaceId = bookmarks.mapNotNull { bookmark -> bookmark.memo?.let { bookmark.placeId to it } }.toMap()
        val parsingJob = parsingJobRepository.findByPostId(savedPost.postId)
        val contentParsingJob = contentParsingJobRepository.findByPostId(savedPost.postId)
        val placeStatus = savedPost.ownPlaceStatus(parsingJob?.status, savedPostPlaces.isNotEmpty())
        val processing = PostProcessingView.from(
            contentStatus = savedPost.ownContentStatus(contentParsingJob),
            placeStatus = placeStatus,
            contentStartedAt = contentParsingJob?.processingStartedAt(),
            placeStartedAt = parsingJob?.processingStartedAt(),
            now = clock.instant(),
            contentProgress = contentParsingJob?.progress(),
            placeProgress = parsingJob?.progress(),
        )
        val groups = findGroups(userId, listOf(postId)).getValue(postId)

        return SavedPostDetail(
            postId = postId,
            title = sourcePost.title,
            body = sourcePost.body,
            authorIdentifier = sourcePost.authorIdentifier,
            canonicalUrl = sourcePost.canonicalUrl,
            publishedAt = sourcePost.publishedAt,
            media = media,
            hashtags = hashtags,
            memo = savedPost.memo,
            savedAt = savedPost.createdAt,
            groups = groups,
            placeParsingStatus = PlaceParsingStatusView.from(placeStatus ?: PlaceParsingStatus.PENDING),
            placeParsingFailureReason = PlaceParsingFailureReasonView.from(
                placeStatus ?: PlaceParsingStatus.PENDING,
            ),
            places = savedPostPlaces.toSavedPostPlaces(
                placesById,
                bookmarkedPlaceIds,
                memoByPlaceId,
                tagCatalogPort.snapshot(),
            ),
            processingStatus = processing.status,
            processingStage = processing.stage,
            processingPercent = processing.processingPercent,
        )
    }

    private fun findGroups(userId: Long, savedPostIds: List<Long>): Map<Long, List<SavedPostGroup>> {
        if (savedPostIds.isEmpty()) {
            return emptyMap()
        }
        val groupPostsBySavedPostId = groupPostRepository
            .findAllByUserSavedPostIdIn(savedPostIds)
            .groupBy { it.userSavedPostId }
        val groupIds = groupPostsBySavedPostId.values
            .flatten()
            .mapTo(mutableSetOf()) { it.groupId }
        val groupsById = if (groupIds.isEmpty()) {
            emptyMap()
        } else {
            groupRepository.findAllByUserIdAndIdIn(userId, groupIds).associateBy { requireNotNull(it.id) }
        }

        return savedPostIds.associateWith { savedPostId ->
            groupPostsBySavedPostId[savedPostId].orEmpty().mapNotNull { groupPost ->
                groupsById[groupPost.groupId]?.let { group ->
                    SavedPostGroup(
                        id = requireNotNull(group.id),
                        name = group.name,
                        color = group.color.name,
                    )
                }
            }
        }
    }

    private fun findFirstPlaceThumbnailBySavedPostId(
        savedPostPlaces: List<UserSavedPostPlaceEntity>,
    ): Map<Long, String> {
        if (savedPostPlaces.isEmpty()) {
            return emptyMap()
        }
        val placeIds = savedPostPlaces.mapTo(mutableSetOf()) { it.placeId }
        if (placeIds.isEmpty()) {
            return emptyMap()
        }
        val thumbnailByPlaceId = placeRepository.findAllById(placeIds)
            .mapNotNull { place -> place.thumbnailUrl?.let { requireNotNull(place.id) to it } }
            .toMap()

        return savedPostPlaces
            .asSequence()
            .mapNotNull { savedPostPlace ->
                thumbnailByPlaceId[savedPostPlace.placeId]?.let { savedPostPlace.userSavedPostId to it }
            }
            .distinctBy { (savedPostId) -> savedPostId }
            .toMap()
    }

    private companion object {
        const val THUMBNAIL_SEQUENCE = 0
    }
}

private fun PostContentParsingJobEntity.processingStartedAt() =
    if (status == PostContentParsingStatus.PROCESSING) updatedAt else null

private fun PlaceParsingJobEntity.processingStartedAt() =
    if (status == PlaceParsingStatus.PROCESSING) updatedAt else null

private fun PlaceParsingStatus?.effectiveFor(hasPlaces: Boolean): PlaceParsingStatus? =
    if (hasPlaces) PlaceParsingStatus.COMPLETED else this

private fun UserSavedPostEntity.ownContentStatus(job: PostContentParsingJobEntity?) =
    if (placeLinksFrozen) PostContentParsingStatus.COMPLETED else job?.status ?: PostContentParsingStatus.COMPLETED

private fun UserSavedPostEntity.ownPlaceStatus(status: PlaceParsingStatus?, hasPlaces: Boolean) =
    status.effectiveFor(placeLinksFrozen || hasPlaces)

private fun PostMediaEntity.toView(): SavedPostMedia = SavedPostMedia(
    type = SavedPostMediaType.valueOf(mediaType.name),
    url = mediaUrl,
    sequence = sequence,
    thumbnailUrl = thumbnailUrl,
)

private fun UserSavedPostPlaceJpaRepository.findSavedPostPlaces(
    savedPostIds: List<Long>,
): List<UserSavedPostPlaceEntity> = if (savedPostIds.isEmpty()) {
    emptyList()
} else {
    findAllByUserSavedPostIdInOrderByUserSavedPostIdAscSequenceAsc(savedPostIds)
}

private const val UNAVAILABLE_TITLE = "이용할 수 없는 게시물이에요"

private fun unavailableDetail(savedPost: UserSavedPostEntity, groups: List<SavedPostGroup>) = SavedPostDetail(
    postId = requireNotNull(savedPost.id),
    title = UNAVAILABLE_TITLE,
    body = null,
    authorIdentifier = null,
    canonicalUrl = "",
    publishedAt = null,
    media = emptyList(),
    hashtags = emptyList(),
    memo = null,
    savedAt = savedPost.createdAt,
    groups = groups,
    placeParsingStatus = PlaceParsingStatusView.from(PlaceParsingStatus.COMPLETED),
    placeParsingFailureReason = null,
    places = emptyList(),
    unavailable = true,
)

private fun List<UserSavedPostPlaceEntity>.toSavedPostPlaces(
    placesById: Map<Long, PlaceEntity>,
    bookmarkedPlaceIds: Set<Long>,
    memoByPlaceId: Map<Long, String>,
    tagCatalog: PlaceTagCatalogSnapshot,
): List<SavedPostPlace> = mapNotNull { postPlace ->
    placesById[postPlace.placeId]?.let { place ->
        SavedPostPlace(
            id = requireNotNull(place.id),
            provider = place.provider,
            externalPlaceId = place.externalPlaceId,
            name = place.name,
            address = place.address,
            latitude = place.latitude,
            longitude = place.longitude,
            category = place.category,
            phoneNumber = place.phoneNumber,
            thumbnailUrl = place.thumbnailUrl,
            tags = tagCatalog.displayNames(place.representativeTags),
            bookmarked = postPlace.placeId in bookmarkedPlaceIds,
            memo = memoByPlaceId[postPlace.placeId],
            thumbnailParsingStatus = PlaceThumbnailParsingStatusView.from(
                place.effectiveThumbnailParsingStatus(),
            ),
            sequence = postPlace.sequence,
        )
    }
}

private fun PostEntity.toSummary(
    savedPost: UserSavedPostEntity,
    representativeMedia: SavedPostMedia?,
    processing: PostProcessingView,
): SavedPostSummary = SavedPostSummary(
    postId = requireNotNull(savedPost.id),
    title = if (rightsBlocked) UNAVAILABLE_TITLE else title,
    authorIdentifier = authorIdentifier.takeUnless { rightsBlocked },
    representativeMedia = representativeMedia.takeUnless { rightsBlocked },
    memo = savedPost.memo.takeUnless { rightsBlocked },
    savedAt = savedPost.createdAt,
    processingStatus = if (rightsBlocked) PostProcessingStatusView.COMPLETED else processing.status,
    processingStage = processing.stage.takeUnless { rightsBlocked },
    processingPercent = if (rightsBlocked) 100 else processing.processingPercent,
    unavailable = rightsBlocked,
)

private fun PostMediaJpaRepository.findFirstMediaByPostId(sourcePostIds: List<Long>): Map<Long, SavedPostMedia> =
    if (sourcePostIds.isEmpty()) {
        emptyMap()
    } else {
        findAllByPostIdInOrderByPostIdAscSequenceAsc(sourcePostIds)
            .groupBy(PostMediaEntity::postId)
            .mapValues { (_, media) -> media.first().toView() }
    }
