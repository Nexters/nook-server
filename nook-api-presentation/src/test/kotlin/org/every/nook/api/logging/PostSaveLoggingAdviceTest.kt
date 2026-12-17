package org.every.nook.api.logging

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import jakarta.validation.Valid
import org.every.nook.api.application.content.PrivatePostException
import org.every.nook.api.application.content.UnsupportedPostUrlException
import org.every.nook.api.presentation.error.GlobalExceptionHandler
import org.every.nook.api.presentation.post.request.CreatePostRequest
import org.every.nook.api.presentation.response.ApiResponse
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.test.web.servlet.setup.StandaloneMockMvcBuilder
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import tools.jackson.databind.ObjectMapper
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class PostSaveLoggingAdviceTest {
    private lateinit var mockMvc: MockMvc
    private lateinit var appender: ListAppender<ILoggingEvent>
    private val logger = LoggerFactory.getLogger(RequestLoggingFilter::class.java) as Logger
    private val objectMapper = ObjectMapper()

    @BeforeTest
    fun setUp() {
        appender = object : ListAppender<ILoggingEvent>() {
            override fun append(event: ILoggingEvent) {
                event.prepareForDeferredProcessing()
                super.append(event)
            }
        }.apply { start() }
        logger.addAppender(appender)
        mockMvc = buildMockMvc(HttpLoggingProperties())
    }

    private fun buildMockMvc(properties: HttpLoggingProperties): MockMvc {
        val privacyFields = PrivacyArgumentFieldNames(emptySet())
        val filter = RequestLoggingFilter(
            properties,
            BodyLogFieldExtractor(properties, objectMapper, privacyFields),
            RequestParameterLogFieldExtractor(properties, objectMapper, privacyFields),
        )
        return MockMvcBuilders.standaloneSetup(PostSaveLogTestController())
            .setControllerAdvice(GlobalExceptionHandler(), PostSaveLoggingAdvice())
            .addFilters<StandaloneMockMvcBuilder>(filter)
            .build()
    }

    @AfterTest
    fun tearDown() {
        logger.detachAppender(appender)
        appender.stop()
        MDC.clear()
    }

    @Test
    fun `failed saves log only the URL category and actual response code with request id`() {
        mapOf(
            "https://www.instagram.com/share/secret-code?igsh=secret-query#secret-fragment" to "share",
            "https://instagram.com/p/secret-code/" to "p",
            "https://WWW.INSTAGRAM.COM/reel/secret-code/" to "reel",
            "https://www.instagram.com/stories/secret-code/" to "other",
            "https://instagram.com.evil.example/share/secret-code" to "other",
            "not a URL secret-code" to "unknown",
        ).forEach { (url, category) ->
            save(payload(url))
                .andExpect {
                    status { isBadRequest() }
                    jsonPath("$.error.errorCode") { value("UNSUPPORTED_POST_URL") }
                    header { string(RequestLoggingFields.REQUEST_ID_HEADER, "diagnostic123") }
                }
            val event = appender.list.last()
            assertEquals("UNSUPPORTED_POST_URL", event.mdcPropertyMap[RequestLoggingFields.RESPONSE_ERROR_CODE])
            assertEquals(category, event.mdcPropertyMap[RequestLoggingFields.POST_URL_TYPE])
            assertEquals("400", event.mdcPropertyMap[RequestLoggingFields.HTTP_STATUS_CODE])
            assertEquals("diagnostic123", event.mdcPropertyMap[RequestLoggingFields.REQUEST_ID])
            assertPrivateFieldsAbsent(event)
            assertNull(MDC.get(RequestLoggingFields.POST_URL_TYPE))
            assertNull(MDC.get(RequestLoggingFields.RESPONSE_ERROR_CODE))
        }
    }

    @Test
    fun `post save diagnostics do not enable body logging even when body logging is configured`() {
        mockMvc = buildMockMvc(
            HttpLoggingProperties(
                body = HttpLoggingProperties.BodyProperties(requestEnabled = true, responseEnabled = true),
            ),
        )
        save(payload("https://www.instagram.com/share/secret-code?igsh=secret-query"))
            .andExpect { status { isBadRequest() } }
        val event = appender.list.single()
        assertEquals("share", event.mdcPropertyMap[RequestLoggingFields.POST_URL_TYPE])
        assertPrivateFieldsAbsent(event)
    }

    @Test
    fun `private post errors retain their actual code`() {
        save(payload("https://www.instagram.com/p/private-post/"))
            .andExpect {
                status { isBadRequest() }
                jsonPath("$.error.errorCode") { value("PRIVATE_POST") }
            }
        assertEquals("PRIVATE_POST", appender.list.single().mdcPropertyMap[RequestLoggingFields.RESPONSE_ERROR_CODE])
        assertEquals("p", appender.list.single().mdcPropertyMap[RequestLoggingFields.POST_URL_TYPE])
    }

    @Test
    fun `validation rejection retains the category captured before validation`() {
        save(payload("https://www.instagram.com/share/secret-code", listOf(0)))
            .andExpect {
                status { isBadRequest() }
                jsonPath("$.error.errorCode") { value("INVALID_REQUEST") }
                jsonPath("$.error.data.violations") { isArray() }
            }
        val event = appender.list.single()
        assertEquals("INVALID_REQUEST", event.mdcPropertyMap[RequestLoggingFields.RESPONSE_ERROR_CODE])
        assertEquals("share", event.mdcPropertyMap[RequestLoggingFields.POST_URL_TYPE])
        assertPrivateFieldsAbsent(event)
    }

    @Test
    fun `unreadable bodies log unknown without capturing the request body`() {
        save(payload("https://www.instagram.com/share/secret-code")).andExpect { status { isBadRequest() } }
        listOf("", "{secret-code", "{}", """{"url":{},"memo":"secret-memo","groupIds":[1]}""").forEach { body ->
            save(body).andExpect {
                status { isBadRequest() }
                jsonPath("$.error.errorCode") { value("INVALID_REQUEST") }
            }
            val event = appender.list.last()
            assertEquals("INVALID_REQUEST", event.mdcPropertyMap[RequestLoggingFields.RESPONSE_ERROR_CODE])
            assertEquals("unknown", event.mdcPropertyMap[RequestLoggingFields.POST_URL_TYPE])
            assertPrivateFieldsAbsent(event)
        }
    }

    @Test
    fun `a successful save after a failure does not inherit diagnostic fields`() {
        save(payload("https://www.instagram.com/share/secret-code")).andExpect { status { isBadRequest() } }
        save(payload("https://www.instagram.com/p/success/"))
            .andExpect {
                status { isCreated() }
                jsonPath("$.resultType") { value("SUCCESS") }
                jsonPath("$.success.id") { value(1) }
                jsonPath("$.error") { doesNotExist() }
            }
        val event = appender.list.last()
        assertFalse(event.mdcPropertyMap.containsKey(RequestLoggingFields.POST_URL_TYPE))
        assertFalse(event.mdcPropertyMap.containsKey(RequestLoggingFields.RESPONSE_ERROR_CODE))
        assertPrivateFieldsAbsent(event)
    }

    @Test
    fun `other endpoints do not receive post save diagnostic fields`() {
        save(payload("https://www.instagram.com/share/secret-code")).andExpect { status { isBadRequest() } }
        mockMvc.post("/api/v1/posts/other") {
            contentType = MediaType.APPLICATION_JSON
            content = payload("https://www.instagram.com/share/secret-code")
        }.andExpect { status { isBadRequest() } }
        val event = appender.list.last()
        assertFalse(event.mdcPropertyMap.containsKey(RequestLoggingFields.POST_URL_TYPE))
        assertFalse(event.mdcPropertyMap.containsKey(RequestLoggingFields.RESPONSE_ERROR_CODE))
    }

    private fun save(body: String) = mockMvc.post("/api/v1/posts") {
        contentType = MediaType.APPLICATION_JSON
        content = body
        header(RequestLoggingFields.REQUEST_ID_HEADER, "diagnostic-123")
    }

    private fun payload(url: String, groupIds: List<Int> = listOf(1)): String = objectMapper.writeValueAsString(
        mapOf("url" to url, "memo" to "secret-memo", "groupIds" to groupIds),
    )

    private fun assertPrivateFieldsAbsent(event: ILoggingEvent) {
        val output = event.formattedMessage + event.mdcPropertyMap.toString()
        listOf("secret-code", "secret-query", "secret-fragment", "secret-memo", "instagram.com").forEach {
            assertFalse(output.contains(it))
        }
        assertFalse(event.mdcPropertyMap.keys.any { it.startsWith("request.body") || it.startsWith("response.body") })
    }
}

@RestController
private class PostSaveLogTestController {
    @PostMapping("/api/v1/posts", "/api/v1/posts/other")
    fun save(@Valid @RequestBody request: CreatePostRequest): ResponseEntity<ApiResponse<Map<String, Int>>> {
        if (request.url.endsWith("/success/")) {
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(mapOf("id" to 1)))
        }
        if (request.url.contains("private-post")) throw PrivatePostException()
        throw UnsupportedPostUrlException()
    }
}
