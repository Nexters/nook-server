package org.every.nook.api.presentation.group

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Schema
import org.every.nook.api.application.group.ChangeGroupVisibilityUseCase
import org.every.nook.api.application.group.GetGroupVisibilityUseCase
import org.every.nook.api.application.group.GroupVisibility
import org.every.nook.api.presentation.auth.UserContext
import org.every.nook.api.presentation.response.ApiResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/groups/{groupId}/visibility")
class GroupVisibilityController(
    private val getVisibility: GetGroupVisibilityUseCase,
    private val changeVisibility: ChangeGroupVisibilityUseCase,
) {
    @Operation(summary = "내 아카이브 공개 범위 조회")
    @GetMapping
    fun get(
        @Parameter(hidden = true) user: UserContext,
        @Parameter(description = "아카이브 식별자") @PathVariable groupId: Long,
    ): ApiResponse<GroupVisibilityResponse> =
        ApiResponse.success(GroupVisibilityResponse(getVisibility(user.userId, groupId)))

    @Operation(summary = "내 아카이브 공개 범위 변경")
    @PatchMapping
    fun change(
        @Parameter(hidden = true) user: UserContext,
        @Parameter(description = "아카이브 식별자") @PathVariable groupId: Long,
        @RequestBody request: ChangeGroupVisibilityRequest,
    ): ApiResponse<GroupVisibilityResponse> =
        ApiResponse.success(GroupVisibilityResponse(changeVisibility(user.userId, groupId, request.visibility)))
}

data class ChangeGroupVisibilityRequest(
    @field:Schema(description = "전체 공개 PUBLIC, 링크 공개 LINK_ONLY, 비공개 PRIVATE")
    val visibility: GroupVisibility,
)

data class GroupVisibilityResponse(
    @field:Schema(description = "현재 아카이브 공개 범위")
    val visibility: GroupVisibility,
)
