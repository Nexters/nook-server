package org.every.nook.api.presentation.discover

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import org.every.nook.api.application.discover.GetDiscoverPostUseCase
import org.every.nook.api.presentation.response.ApiResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/discover/posts")
class DiscoverPostController(private val getPost: GetDiscoverPostUseCase) {
    @Operation(summary = "로그인 후 Discover 추천 게시물 상세 조회")
    @GetMapping("/{postId}")
    fun detail(@Parameter(description = "게시물 식별자") @PathVariable postId: Long): ApiResponse<DiscoverPostResponse> =
        ApiResponse.success(DiscoverPostResponse.from(getPost(postId)))
}
