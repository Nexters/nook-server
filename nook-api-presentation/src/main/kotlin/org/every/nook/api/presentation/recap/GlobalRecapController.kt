package org.every.nook.api.presentation.recap

import org.every.nook.api.application.recap.GetGlobalRecap
import org.every.nook.api.application.recap.GlobalRecap
import org.every.nook.api.presentation.response.ApiResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class GlobalRecapController(private val getGlobal: GetGlobalRecap) {
    @GetMapping("/api/v1/recaps/2026/global")
    fun global(): ApiResponse<GlobalRecap> = ApiResponse.success(getGlobal())
}
