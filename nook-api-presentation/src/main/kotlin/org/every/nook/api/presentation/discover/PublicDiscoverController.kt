package org.every.nook.api.presentation.discover

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import jakarta.servlet.http.HttpServletResponse
import org.every.nook.api.application.discover.GetDiscoverCurationPostUseCase
import org.every.nook.api.application.discover.GetDiscoverCurationUseCase
import org.every.nook.api.application.discover.GetDiscoverRecommendationsUseCase
import org.every.nook.api.application.discover.ListDiscoverCurationsUseCase
import org.every.nook.api.presentation.response.ApiResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/public/v1/discover")
class PublicDiscoverController(
    private val getRecommendations: GetDiscoverRecommendationsUseCase,
    private val listCurations: ListDiscoverCurationsUseCase,
    private val getCuration: GetDiscoverCurationUseCase,
    private val getCurationPost: GetDiscoverCurationPostUseCase,
) {
    @ModelAttribute
    fun preventIndexing(response: HttpServletResponse) {
        response.setHeader("X-Robots-Tag", "noindex")
    }

    @Operation(summary = "로그인 없이 Discover 추천 목록 조회")
    @GetMapping("/recommendations")
    fun recommendations(
        @Parameter(description = "기존 추천 세션 ID. 생략하면 새 추천 세션")
        @RequestParam(required = false) sessionId: UUID?,
        @Parameter(description = "다음 페이지의 시작 위치. 첫 페이지는 0")
        @RequestParam(defaultValue = "0") offset: Int,
    ): ApiResponse<DiscoverPageResponse> {
        val page = getRecommendations(sessionId, offset)
        return ApiResponse.success(
            DiscoverPageResponse(page.session, page.items.map(DiscoverCardResponse::from), page.nextOffset),
        )
    }

    @Operation(summary = "현재 Discover 큐레이션 목록")
    @GetMapping("/curations")
    fun curations(): ApiResponse<List<DiscoverTopicResponse>> =
        ApiResponse.success(listCurations().map(DiscoverTopicResponse::from))

    @Operation(summary = "큐레이션의 게시물과 장소 카드 조회")
    @GetMapping("/curations/{id}")
    fun curation(
        @Parameter(description = "큐레이션 식별자") @PathVariable id: UUID,
        @Parameter(description = "게시물 페이지 위치") @RequestParam(defaultValue = "0") offset: Int,
        @Parameter(description = "장소 페이지 위치") @RequestParam(defaultValue = "0") placeOffset: Int,
    ): ApiResponse<DiscoverCurationResponse> {
        val view = getCuration(id, offset, placeOffset)
        return ApiResponse.success(
            DiscoverCurationResponse(
                DiscoverTopicResponse.from(view.topic),
                view.posts.map(DiscoverCardResponse::from),
                view.places.map(DiscoverPlaceResponse::from),
                view.nextOffset,
                view.nextPlaceOffset,
            ),
        )
    }

    @Operation(summary = "공유 큐레이션에 속한 게시물 상세 조회")
    @GetMapping("/curations/{id}/posts/{postId}")
    fun curationPost(
        @Parameter(description = "큐레이션 식별자") @PathVariable id: UUID,
        @Parameter(description = "게시물 식별자") @PathVariable postId: Long,
    ): ApiResponse<DiscoverPostResponse> = ApiResponse.success(DiscoverPostResponse.from(getCurationPost(id, postId)))
}
