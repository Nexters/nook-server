package org.every.nook.api.admin

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Schema
import org.every.nook.api.application.admin.AdminActor
import org.every.nook.api.application.admin.PostPublicationRestriction
import org.every.nook.api.application.admin.SetPostPublicationRestriction
import org.every.nook.api.application.admin.SetPostPublicationRestrictionUseCase
import org.every.nook.api.presentation.response.ApiResponse
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/admin/v1/instagram-posts/{instagramPostId}/publication-restriction")
class AdminPostPublicationController(private val setRestriction: SetPostPublicationRestrictionUseCase) {
    @PutMapping
    @Operation(summary = "Instagram 원본의 공개 제한을 적용하고 감사 이력을 남깁니다")
    fun set(
        @PathVariable instagramPostId: String,
        @RequestBody request: RestrictionRequest,
        actor: AdminActor,
    ): ApiResponse<RestrictionResponse> {
        setRestriction(SetPostPublicationRestriction(instagramPostId, request.restriction, request.reason, actor))
        return ApiResponse.success(RestrictionResponse(request.restriction))
    }

    data class RestrictionRequest(
        @field:Schema(description = "NONE, PUBLIC_RESTRICTED 또는 RIGHTS_BLOCKED")
        val restriction: PostPublicationRestriction,
        @field:Schema(description = "운영 조치 사유")
        val reason: String,
    )

    data class RestrictionResponse(val restriction: PostPublicationRestriction)
}
