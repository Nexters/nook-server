package org.every.nook.api.presentation.recap

import org.every.nook.api.application.recap.GetGlobalRecap
import org.every.nook.api.application.recap.GetPersonalRecap
import org.every.nook.api.application.recap.GlobalRecap
import org.every.nook.api.application.recap.PersonalRecapPort
import org.every.nook.api.application.recap.RecapPost
import org.every.nook.api.presentation.auth.UserContextArgumentResolver
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.security.authentication.TestingAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import kotlin.test.AfterTest
import kotlin.test.Test

class RecapControllerTest {
    @AfterTest
    fun clear() = SecurityContextHolder.clearContext()

    @Test
    fun `personal recap uses only authenticated member even for empty results`() {
        SecurityContextHolder.getContext().authentication = TestingAuthenticationToken("1", "", "ROLE_USER")
        val port = mock(PersonalRecapPort::class.java)
        `when`(port.nickname(1)).thenReturn("회원")
        val mvc = MockMvcBuilders
            .standaloneSetup(PersonalRecapController(GetPersonalRecap(port)))
            .setCustomArgumentResolvers(UserContextArgumentResolver())
            .build()
        mvc.get("/api/v1/recaps/2026/me?userId=2").andExpect {
            status { isOk() }
            jsonPath("$.success.nickname") { value("회원") }
            jsonPath("$.success.totals.places") { value(0) }
            jsonPath("$.success.hours.length()") { value(HOURS) }
        }
        verify(port).load(1)
    }

    @Test
    fun `global recap omits internal save counts`() {
        val get = mock(GetGlobalRecap::class.java)
        `when`(get()).thenReturn(GlobalRecap(listOf(RecapPost("제목", "동네", "")), null))
        val mvc = MockMvcBuilders.standaloneSetup(GlobalRecapController(get)).build()
        mvc.get("/api/v1/recaps/2026/global").andExpect {
            status { isOk() }
            jsonPath("$.success.nookTopPosts[0].title") { value("제목") }
            jsonPath("$.success.nookTopPosts[0].saveCount") { doesNotExist() }
        }
    }

    private companion object {
        const val HOURS = 24
    }
}
