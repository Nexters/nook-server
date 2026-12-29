package org.every.nook.api.admin

import org.every.nook.api.application.admin.AdminActor
import org.every.nook.api.application.admin.push.AdminPushPort
import org.every.nook.api.application.admin.push.InvalidPush
import org.every.nook.api.application.admin.push.PushDraft
import org.every.nook.api.application.admin.push.PushRequest
import org.every.nook.api.application.admin.push.PushTemplate
import org.every.nook.api.application.admin.push.QueuePush
import org.every.nook.api.application.admin.push.ReviewPush
import org.every.nook.api.application.admin.push.SavePushTemplate
import org.every.nook.api.presentation.response.ApiError
import org.every.nook.api.presentation.response.ApiResponse
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@Profile("dev", "live")
@RequestMapping("/api/admin/v1/push")
class AdminPushController(
    private val store: AdminPushPort,
    private val save: SavePushTemplate,
    private val review: ReviewPush,
    private val queue: QueuePush,
) {
    @GetMapping("/templates")
    fun templates() = ApiResponse.success(store.templates())

    @PostMapping("/templates")
    fun saveTemplate(@RequestBody template: PushTemplate, actor: AdminActor): ApiResponse<Boolean> {
        save(template, actor)
        return ApiResponse.success(true)
    }

    @PostMapping("/review")
    fun preview(@RequestBody draft: PushDraft, actor: AdminActor) = ApiResponse.success(review(draft, actor))

    @PostMapping("/campaigns")
    fun send(@RequestBody request: PushRequest, actor: AdminActor): ApiResponse<Boolean> {
        queue(request, actor)
        return ApiResponse.success(true)
    }

    @GetMapping("/campaigns")
    fun history() = ApiResponse.success(store.history())

    @ExceptionHandler(InvalidPush::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalid(error: InvalidPush) = ApiResponse.fail(ApiError("INVALID_PUSH", error.reason))
}
