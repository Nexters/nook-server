package org.every.nook.api.logging

import jakarta.servlet.http.HttpServletRequest
import org.every.nook.api.presentation.post.request.CreatePostRequest
import org.every.nook.api.presentation.response.ApiResponse
import org.springframework.core.MethodParameter
import org.springframework.http.HttpInputMessage
import org.springframework.http.MediaType
import org.springframework.http.converter.HttpMessageConverter
import org.springframework.http.server.ServerHttpRequest
import org.springframework.http.server.ServerHttpResponse
import org.springframework.http.server.ServletServerHttpRequest
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice
import java.lang.reflect.Type
import java.net.URI

@RestControllerAdvice
class PostSaveLoggingAdvice :
    RequestBodyAdviceAdapter(),
    ResponseBodyAdvice<Any> {
    override fun supports(
        methodParameter: MethodParameter,
        targetType: Type,
        converterType: Class<out HttpMessageConverter<*>>,
    ): Boolean = methodParameter.parameterType == CreatePostRequest::class.java

    override fun afterBodyRead(
        body: Any,
        inputMessage: HttpInputMessage,
        parameter: MethodParameter,
        targetType: Type,
        converterType: Class<out HttpMessageConverter<*>>,
    ): Any {
        val request = (RequestContextHolder.getRequestAttributes() as? ServletRequestAttributes)?.request
        if (request != null && request.isPostSaveRequest() && body is CreatePostRequest) {
            // Capture only a fixed category before Bean Validation; never retain the supplied URL for logging.
            request.setAttribute(RequestLoggingFields.POST_URL_TYPE, postUrlType(body.url))
        }
        return body
    }

    override fun supports(returnType: MethodParameter, converterType: Class<out HttpMessageConverter<*>>): Boolean =
        true

    override fun beforeBodyWrite(
        body: Any?,
        returnType: MethodParameter,
        selectedContentType: MediaType,
        selectedConverterType: Class<out HttpMessageConverter<*>>,
        request: ServerHttpRequest,
        response: ServerHttpResponse,
    ): Any? {
        val servletRequest = (request as? ServletServerHttpRequest)?.servletRequest
        val error = (body as? ApiResponse<*>)?.error
        if (servletRequest != null && servletRequest.isPostSaveRequest() && error != null) {
            servletRequest.setAttribute(RequestLoggingFields.RESPONSE_ERROR_CODE, error.errorCode)
        }
        return body
    }

    private fun postUrlType(value: String): String = runCatching {
        val uri = URI(value.trim())
        if (uri.scheme.isNullOrBlank() || uri.host.isNullOrBlank()) {
            "unknown"
        } else if (uri.host.lowercase() !in INSTAGRAM_HOSTS) {
            "other"
        } else {
            uri.path.orEmpty().split('/').firstOrNull(String::isNotBlank)
                ?.takeIf { it in URL_TYPES } ?: "other"
        }
    }.getOrDefault("unknown")

    private companion object {
        val INSTAGRAM_HOSTS = setOf("instagram.com", "www.instagram.com")
        val URL_TYPES = setOf("share", "p", "reel")
    }
}

internal fun HttpServletRequest.isPostSaveRequest(): Boolean =
    method == "POST" && requestURI == "$contextPath/api/v1/posts"
