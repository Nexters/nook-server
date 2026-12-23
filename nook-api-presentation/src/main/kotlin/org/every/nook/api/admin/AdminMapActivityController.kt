package org.every.nook.api.admin

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Schema
import org.every.nook.api.application.analytics.GetMapActivityUseCase
import org.every.nook.api.application.analytics.MapActivityName
import org.every.nook.api.presentation.response.ApiResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/admin/v1/map-activity")
class AdminMapActivityController(private val getActivity: GetMapActivityUseCase) {
    @Operation(summary = "어제까지의 지도·공유 행동 집계")
    @GetMapping
    fun activity(
        @Parameter(description = "어제까지 완료된 KST 일수. 7 또는 30")
        @RequestParam(defaultValue = "7") days: Int,
    ): ApiResponse<List<MapActivityResponse>> = ApiResponse.success(
        getActivity(days).map { MapActivityResponse(it.name, it.dimension, it.users, it.events) },
    )
}

data class MapActivityResponse(
    @field:Schema(description = "행동 유형") val name: MapActivityName,
    @field:Schema(description = "공유 대상 또는 지도 앱. 행동 전체 집계는 null", nullable = true)
    val dimension: String?,
    @field:Schema(description = "고유 이용자 수") val users: Long,
    @field:Schema(description = "총 행동 횟수") val events: Long,
)
