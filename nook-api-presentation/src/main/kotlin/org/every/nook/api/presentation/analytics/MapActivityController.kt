package org.every.nook.api.presentation.analytics

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Schema
import org.every.nook.api.application.analytics.ExternalMapApp
import org.every.nook.api.application.analytics.MapActivity
import org.every.nook.api.application.analytics.MapActivityName
import org.every.nook.api.application.analytics.MapActivityPlatform
import org.every.nook.api.application.analytics.MapActivityShareTarget
import org.every.nook.api.application.analytics.RecordMapActivityUseCase
import org.every.nook.api.presentation.auth.UserContext
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.Instant
import java.util.UUID

@RestController
@RequestMapping("/api/v1/map-activity/events")
class MapActivityController(private val record: RecordMapActivityUseCase) {
    @Operation(summary = "지도·공유 행동 기록")
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun record(@Parameter(hidden = true) user: UserContext, @RequestBody request: MapActivityRequest) {
        with(request) {
            record(
                MapActivity(
                    eventId, user.userId, name, occurredAt, platform, entryScreen,
                    placeId, shareTarget, shareTargetId, externalMapApp,
                ),
            )
        }
    }
}

data class MapActivityRequest(
    @field:Schema(description = "행동마다 생성한 UUID. 재시도 시 같은 값 사용") val eventId: UUID,
    @field:Schema(description = "행동 유형") val name: MapActivityName,
    @field:Schema(description = "발생 시각 UTC. 미래 및 30일을 지난 이벤트 제외") val occurredAt: Instant,
    @field:Schema(description = "앱 플랫폼") val platform: MapActivityPlatform,
    @field:Schema(description = "진입 화면 식별자. 최대 40자의 소문자, 숫자, 밑줄") val entryScreen: String,
    @field:Schema(description = "장소 시트 또는 외부 지도 이동의 장소 ID") val placeId: Long? = null,
    @field:Schema(description = "공유 시트 대상 종류") val shareTarget: MapActivityShareTarget? = null,
    @field:Schema(description = "공유 시트 대상 ID") val shareTargetId: Long? = null,
    @field:Schema(description = "선택한 외부 지도 앱") val externalMapApp: ExternalMapApp? = null,
)
