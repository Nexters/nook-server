package org.every.nook.api.presentation.recap

import io.swagger.v3.oas.annotations.Parameter
import org.every.nook.api.application.recap.GetPersonalRecap
import org.every.nook.api.application.recap.PersonalRecap
import org.every.nook.api.presentation.auth.UserContext
import org.every.nook.api.presentation.response.ApiResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class PersonalRecapController(private val getPersonal: GetPersonalRecap) {
    @GetMapping("/api/v1/recaps/2026/me")
    fun me(@Parameter(hidden = true) user: UserContext): ApiResponse<PersonalRecap> =
        ApiResponse.success(getPersonal(user.userId))
}
