package org.every.nook.api.presentation.notification

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Schema
import org.every.nook.api.application.notification.GetNotificationInboxUseCase
import org.every.nook.api.application.notification.ReadNotificationUseCase
import org.every.nook.api.application.notification.SetPlaceConnectionNotificationUseCase
import org.every.nook.api.presentation.auth.UserContext
import org.every.nook.api.presentation.response.ApiResponse
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.Instant

@RestController
@RequestMapping("/api/v1/me/notifications")
class NotificationController(
    private val inbox: GetNotificationInboxUseCase,
    private val read: ReadNotificationUseCase,
    private val setPlaceConnection: SetPlaceConnectionNotificationUseCase,
) {
    @Operation(summary = "알림 이력과 미읽음 여부 조회")
    @GetMapping
    fun list(
        @Parameter(hidden = true) user: UserContext,
        @Parameter(description = "다음 페이지에서 조회할 알림 ID 상한")
        @RequestParam(required = false) beforeId: Long?,
        @Parameter(description = "한 페이지에 표시할 알림 1~100건")
        @RequestParam(defaultValue = "20") size: Int,
    ): ApiResponse<NotificationInboxResponse> {
        val view = inbox(user.userId, beforeId, size)
        return ApiResponse.success(
            NotificationInboxResponse(
                view.items.map {
                    PlaceConnectionNotificationResponse(it.id, it.unlinkedPostCount, it.createdAt, it.readAt)
                },
                view.nextBeforeId,
                view.hasUnread,
                view.placeConnectionEnabled,
            ),
        )
    }

    @Operation(summary = "내 알림 읽음 처리")
    @PatchMapping("/{notificationId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun read(
        @Parameter(hidden = true) user: UserContext,
        @Parameter(description = "읽을 알림 식별자") @PathVariable notificationId: Long,
    ) {
        read(user.userId, notificationId)
    }

    @Operation(summary = "주간 장소 미연결 알림 설정 변경")
    @PatchMapping("/place-connection-preference")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun setPlaceConnection(
        @Parameter(hidden = true) user: UserContext,
        @RequestBody request: UpdateNotificationPreferenceRequest,
    ) {
        setPlaceConnection(user.userId, requireNotNull(request.enabled))
    }
}

data class UpdateNotificationPreferenceRequest(
    @field:Schema(description = "주간 장소 미연결 알림 생성 여부", requiredMode = Schema.RequiredMode.REQUIRED)
    val enabled: Boolean?,
)

data class NotificationInboxResponse(
    @field:Schema(description = "최근 생성순 알림 목록") val items: List<PlaceConnectionNotificationResponse>,
    @field:Schema(description = "다음 페이지 요청의 beforeId", nullable = true) val nextBeforeId: Long?,
    @field:Schema(description = "미읽음 알림이 한 건 이상 있는지") val hasUnread: Boolean,
    @field:Schema(description = "주간 장소 미연결 알림 생성 여부") val placeConnectionEnabled: Boolean,
)

data class PlaceConnectionNotificationResponse(
    @field:Schema(description = "알림 식별자") val id: Long,
    @field:Schema(description = "알림 생성 당시 장소 미연결 게시물 수") val unlinkedPostCount: Long,
    @field:Schema(description = "알림 생성 시각") val createdAt: Instant,
    @field:Schema(description = "읽음 시각. 미읽음이면 null", nullable = true) val readAt: Instant?,
)
