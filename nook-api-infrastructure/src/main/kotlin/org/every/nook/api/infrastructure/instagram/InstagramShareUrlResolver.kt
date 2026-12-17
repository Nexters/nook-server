package org.every.nook.api.infrastructure.instagram

import org.every.nook.api.application.content.PostContentNotFoundException
import org.every.nook.api.application.content.PostContentProviderException
import org.every.nook.api.application.content.PostContentProviderTimeoutException
import org.every.nook.api.application.content.PostUrlResolver
import org.every.nook.api.application.content.UnsupportedPostUrlException
import org.springframework.http.HttpHeaders
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.http.HttpTimeoutException

class InstagramShareUrlResolver(private val restClient: RestClient) : PostUrlResolver {
    override fun resolve(url: String): String {
        var current = shareUri(url) ?: return url
        val visited = mutableSetOf<URI>()
        repeat(MAX_REQUESTS) {
            if (!visited.add(current)) throw UnsupportedPostUrlException()
            val target = redirectTarget(current, request(current))
            if (InstagramContentUrl.supports(target.toString())) {
                return InstagramContentUrl.parse(target.toString()).canonicalUrl
            }
            // Only validated share paths can cause another HTTP request; never follow login or external URLs.
            current = nextShareUri(target)
        }
        throw UnsupportedPostUrlException()
    }

    private fun nextShareUri(target: URI): URI = shareUri(target.toString()) ?: throw UnsupportedPostUrlException()

    private fun redirectTarget(current: URI, redirect: Redirect): URI {
        val failure = when (redirect.status) {
            in REDIRECT_STATUSES -> null
            in NOT_FOUND_STATUSES -> PostContentNotFoundException()
            OK -> UnsupportedPostUrlException()
            else -> PostContentProviderException(IllegalStateException("Instagram share HTTP ${redirect.status}"))
        }
        if (failure != null) throw failure
        return runCatching {
            current.resolve(requireNotNull(redirect.location))
        }.getOrElse { throw UnsupportedPostUrlException() }
    }

    private fun request(uri: URI): Redirect = try {
        restClient.get().uri(uri).exchange { _, response ->
            Redirect(response.statusCode.value(), response.headers.getFirst(HttpHeaders.LOCATION))
        }
    } catch (exception: ResourceAccessException) {
        if (generateSequence<Throwable>(exception) { it.cause }.any {
                it is SocketTimeoutException || it is HttpTimeoutException
            }
        ) {
            throw PostContentProviderTimeoutException(exception)
        }
        throw PostContentProviderException(exception)
    } catch (exception: RestClientException) {
        throw PostContentProviderException(exception)
    }

    private fun shareUri(value: String): URI? = runCatching {
        val uri = URI(value.trim())
        require(uri.scheme.equals("https", ignoreCase = true))
        require(uri.host?.lowercase() in ALLOWED_HOSTS && uri.userInfo == null && uri.port == -1)
        val segments = uri.path.split('/').filter(String::isNotBlank)
        require(segments.size == 2 && segments[0] == "share" && SHARE_CODE.matches(segments[1]))
        // Use one fixed origin and discard tracking parameters and fragments.
        URI("https://www.instagram.com/share/${segments[1]}")
    }.getOrNull()

    private data class Redirect(val status: Int, val location: String?)

    private companion object {
        const val MAX_REQUESTS = 3
        const val OK = 200
        val REDIRECT_STATUSES = setOf(301, 302, 303, 307, 308)
        val NOT_FOUND_STATUSES = setOf(404, 410)
        val ALLOWED_HOSTS = setOf("instagram.com", "www.instagram.com")
        val SHARE_CODE = Regex("[A-Za-z0-9_-]+")
    }
}
