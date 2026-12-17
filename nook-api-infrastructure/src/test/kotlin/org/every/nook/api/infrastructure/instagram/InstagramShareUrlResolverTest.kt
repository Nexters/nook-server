package org.every.nook.api.infrastructure.instagram

import org.every.nook.api.application.content.PostContentNotFoundException
import org.every.nook.api.application.content.PostContentProviderException
import org.every.nook.api.application.content.PostContentProviderTimeoutException
import org.every.nook.api.application.content.PrivatePostException
import org.every.nook.api.application.content.UnsupportedPostUrlException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withException
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.web.client.RestClient
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.http.HttpTimeoutException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class InstagramShareUrlResolverTest {
    @Test
    fun `shared reel resolves without fetching the reel and drops tracking parameters`() {
        val (resolver, server) = fixture()
        server.expect(requestTo(SHARE_URL)).andExpect(method(HttpMethod.GET))
            .andRespond(withStatus(HttpStatus.FOUND).header(HttpHeaders.LOCATION, "$REEL_URL?lqvp=tracking"))

        assertEquals(REEL_URL, resolver.resolve("https://instagram.com/share/Oxy14k5D9/?igsh=tracking#fragment"))
        server.verify()
    }

    @Test
    fun `relative content redirects resolve to a canonical post URL`() {
        val (resolver, server) = fixture()
        listOf(
            HttpStatus.MOVED_PERMANENTLY,
            HttpStatus.SEE_OTHER,
            HttpStatus.TEMPORARY_REDIRECT,
            HttpStatus.PERMANENT_REDIRECT,
        ).forEachIndexed { index, status ->
            server.expect(requestTo("$SHARE_URL$index"))
                .andRespond(withStatus(status).header(HttpHeaders.LOCATION, "/p/ABC123/?igsh=test"))
        }
        repeat(4) { assertEquals(POST_URL, resolver.resolve("$SHARE_URL$it")) }
        server.verify()
    }

    @Test
    fun `ordinary content and unsupported input do not make HTTP requests`() {
        val (resolver, server) = fixture()
        listOf(
            POST_URL, REEL_URL, "$POST_URL?igsh=test", "not a URL",
            "http://www.instagram.com/share/code", "https://instagram.com.evil.example/share/code",
            "https://user@www.instagram.com/share/code", "https://www.instagram.com:8443/share/code",
            "https://www.instagram.com/share/", "https://www.instagram.com/share/code/more",
            "https://www.instagram.com/share/%2e%2e", "https://www.instagram.com/accounts/login/",
        ).forEach { assertEquals(it, resolver.resolve(it)) }
        server.verify()
    }

    @Test
    fun `redirects cannot cause requests to external hosts credentials ports or HTTP`() {
        listOf(
            "https://example.com/p/ABC123/", "https://instagram.com.evil.example/p/ABC123/",
            "https://www.instagram.com@127.0.0.1/share/code", "http://www.instagram.com/share/code",
            "https://www.instagram.com:8443/share/code", "/accounts/login/?next=/p/ABC123/",
            "https://www.instagram.com/stories/example/123/", "https://www.instagram.com/share/code/more",
            "https://www.instagram.com/share/%2e%2e", "https://www.instagram.com/%",
        ).forEach { target ->
            val (resolver, server) = fixture()
            server.expect(requestTo(SHARE_URL))
                .andRespond(withStatus(HttpStatus.FOUND).header(HttpHeaders.LOCATION, target))
            assertFailsWith<UnsupportedPostUrlException> { resolver.resolve(SHARE_URL) }
            server.verify()
        }
    }

    @Test
    fun `share redirect chain accepts at most three requests`() {
        val (resolver, server) = fixture()
        server.expect(requestTo(SHARE_URL))
            .andRespond(withStatus(HttpStatus.FOUND).header(HttpHeaders.LOCATION, "/share/second"))
        server.expect(requestTo("https://www.instagram.com/share/second"))
            .andRespond(withStatus(HttpStatus.FOUND).header(HttpHeaders.LOCATION, "/share/third"))
        server.expect(requestTo("https://www.instagram.com/share/third"))
            .andRespond(withStatus(HttpStatus.FOUND).header(HttpHeaders.LOCATION, POST_URL))

        assertEquals(POST_URL, resolver.resolve(SHARE_URL))
        server.verify()
    }

    @Test
    fun `long redirect chains are rejected before a fourth request`() {
        val (resolver, server) = fixture()
        var current = SHARE_URL
        repeat(3) { index ->
            val next = "https://www.instagram.com/share/next$index"
            server.expect(requestTo(current))
                .andRespond(withStatus(HttpStatus.FOUND).header(HttpHeaders.LOCATION, next))
            current = next
        }
        assertFailsWith<UnsupportedPostUrlException> { resolver.resolve(SHARE_URL) }
        server.verify()
    }

    @Test
    fun `redirect loops are rejected without repeating a request`() {
        val (resolver, server) = fixture()
        server.expect(requestTo(SHARE_URL))
            .andRespond(withStatus(HttpStatus.FOUND).header(HttpHeaders.LOCATION, "$SHARE_URL?tracking=1"))
        assertFailsWith<UnsupportedPostUrlException> { resolver.resolve(SHARE_URL) }
        server.verify()
    }

    @Test
    fun `private content redirect retains the existing private post error`() {
        val (resolver, server) = fixture()
        server.expect(requestTo(SHARE_URL))
            .andRespond(withStatus(HttpStatus.FOUND).header(HttpHeaders.LOCATION, "/p/PrivateIdentifierLongerThan11/"))
        assertFailsWith<PrivatePostException> { resolver.resolve(SHARE_URL) }
        server.verify()
    }

    @Test
    fun `missing redirect or a login HTML page is not treated as a post`() {
        listOf(HttpStatus.FOUND, HttpStatus.OK).forEach { status ->
            val (resolver, server) = fixture()
            server.expect(requestTo(SHARE_URL)).andRespond(withStatus(status))
            assertFailsWith<UnsupportedPostUrlException> { resolver.resolve(SHARE_URL) }
            server.verify()
        }
    }

    @Test
    fun `missing content and provider errors retain distinct error semantics`() {
        listOf(HttpStatus.NOT_FOUND, HttpStatus.GONE).forEach { status ->
            val (resolver, server) = fixture()
            server.expect(requestTo(SHARE_URL)).andRespond(withStatus(status))
            assertFailsWith<PostContentNotFoundException> { resolver.resolve(SHARE_URL) }
            server.verify()
        }
        listOf(HttpStatus.FORBIDDEN, HttpStatus.TOO_MANY_REQUESTS, HttpStatus.BAD_GATEWAY).forEach { status ->
            val (resolver, server) = fixture()
            server.expect(requestTo(SHARE_URL)).andRespond(withStatus(status))
            assertFailsWith<PostContentProviderException> { resolver.resolve(SHARE_URL) }
            server.verify()
        }
    }

    @Test
    fun `network timeouts and connection failures are classified`() {
        val (resolver, server) = fixture()
        server.expect(requestTo(SHARE_URL)).andRespond(withException(SocketTimeoutException("timed out")))
        server.expect(requestTo(SHARE_URL)).andRespond(withException(HttpTimeoutException("request timed out")))
        server.expect(requestTo(SHARE_URL)).andRespond(withException(IOException("connection failed")))
        assertFailsWith<PostContentProviderTimeoutException> { resolver.resolve(SHARE_URL) }
        assertFailsWith<PostContentProviderTimeoutException> { resolver.resolve(SHARE_URL) }
        assertFailsWith<PostContentProviderException> { resolver.resolve(SHARE_URL) }
        server.verify()
    }

    private fun fixture(): Pair<InstagramShareUrlResolver, MockRestServiceServer> {
        val builder = RestClient.builder()
        val server = MockRestServiceServer.bindTo(builder).build()
        return InstagramShareUrlResolver(builder.build()) to server
    }

    private companion object {
        const val SHARE_URL = "https://www.instagram.com/share/Oxy14k5D9"
        const val REEL_URL = "https://www.instagram.com/reel/DgOehijOWre/"
        const val POST_URL = "https://www.instagram.com/p/ABC123/"
    }
}
