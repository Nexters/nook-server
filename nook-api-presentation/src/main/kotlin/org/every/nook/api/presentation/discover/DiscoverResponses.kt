package org.every.nook.api.presentation.discover

import io.swagger.v3.oas.annotations.media.Schema
import org.every.nook.api.application.discover.DiscoverCard
import org.every.nook.api.application.discover.DiscoverPlace
import org.every.nook.api.application.discover.DiscoverPost
import org.every.nook.api.application.discover.DiscoverTopic
import org.every.nook.api.application.place.PlaceCategoryGroup
import java.util.UUID

data class DiscoverCardResponse(
    @field:Schema(description = "원본 게시물의 누크 식별자") val id: Long,
    @field:Schema(description = "게시물 제목", nullable = true) val title: String?,
    @field:Schema(description = "Instagram 원작자 계정", nullable = true) val authorIdentifier: String?,
    @field:Schema(description = "대표 썸네일 주소", nullable = true) val thumbnailUrl: String?,
    @field:Schema(description = "연결된 고유 장소 수") val placeCount: Long,
) {
    companion object {
        fun from(view: DiscoverCard) =
            DiscoverCardResponse(view.id, view.title, view.authorIdentifier, view.thumbnailUrl, view.placeCount)
    }
}

data class DiscoverPlaceResponse(
    @field:Schema(description = "장소 식별자") val id: Long,
    @field:Schema(description = "장소명") val name: String,
    @field:Schema(description = "도시명", nullable = true) val city: String?,
) {
    companion object {
        fun from(view: DiscoverPlace) = DiscoverPlaceResponse(view.id, view.name, view.city)
    }
}

data class DiscoverPostResponse(
    @field:Schema(description = "게시물 요약") val post: DiscoverCardResponse,
    @field:Schema(description = "Instagram 원문 캡션", nullable = true) val caption: String?,
    @field:Schema(description = "게시물에 포함된 장소 카드 목록") val places: List<DiscoverPlaceResponse>,
    @field:Schema(description = "전체 공개 아카이브의 고유 저장자 수") val saverCount: Long,
) {
    companion object {
        fun from(view: DiscoverPost) = DiscoverPostResponse(
            DiscoverCardResponse.from(view.card),
            view.caption,
            view.places.map(DiscoverPlaceResponse::from),
            view.saverCount,
        )
    }
}

data class DiscoverPageResponse(
    @field:Schema(description = "추천 세션 식별자") val sessionId: UUID,
    @field:Schema(description = "현재 열람 가능한 게시물 카드") val items: List<DiscoverCardResponse>,
    @field:Schema(description = "다음 페이지 위치", nullable = true) val nextOffset: Int?,
)

data class DiscoverTopicResponse(
    @field:Schema(description = "큐레이션 식별자") val id: UUID,
    @field:Schema(description = "테마 제목") val title: String,
    @field:Schema(description = "장소 업종 그룹") val category: PlaceCategoryGroup,
    @field:Schema(description = "큐레이션의 고유 장소 수") val placeCount: Int,
) {
    companion object {
        fun from(view: DiscoverTopic) = DiscoverTopicResponse(view.id, view.title, view.category, view.placeCount)
    }
}

data class DiscoverCurationResponse(
    @field:Schema(description = "큐레이션 정보") val topic: DiscoverTopicResponse,
    @field:Schema(description = "게시물 페이지") val posts: List<DiscoverCardResponse>,
    @field:Schema(description = "중복을 제거한 장소 카드 페이지") val places: List<DiscoverPlaceResponse>,
    @field:Schema(description = "다음 게시물 위치", nullable = true) val nextOffset: Int?,
    @field:Schema(description = "다음 장소 위치", nullable = true) val nextPlaceOffset: Int?,
)
