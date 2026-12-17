package org.every.nook.api.infrastructure.instagram

import org.every.nook.api.application.group.port.GroupOwnershipPort
import org.every.nook.api.application.post.CreatePostUseCase
import org.every.nook.api.application.post.port.CreatePostPort
import org.every.nook.api.application.post.port.CreatedPost
import org.every.nook.api.application.post.port.ExistingPost
import org.every.nook.api.application.post.port.FindExistingPostPort
import org.every.nook.api.application.post.port.ReusePostPort
import org.every.nook.api.domain.post.Post
import org.every.nook.api.domain.post.PostContentParsingStatus
import org.every.nook.api.domain.post.PostSource
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.web.client.RestClient
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedPostCreationTest {
    @Test
    fun `ordinary and different share URLs reuse one content source regardless of save order`() {
        listOf(true, false).forEach { shareFirst ->
            val builder = RestClient.builder()
            val server = MockRestServiceServer.bindTo(builder).build()
            listOf(SHARE_URL, OTHER_SHARE_URL).forEach { shared ->
                server.expect(requestTo(shared))
                    .andRespond(withStatus(HttpStatus.FOUND).header(HttpHeaders.LOCATION, "$CONTENT_URL?lqvp=tracking"))
            }
            val posts = mutableMapOf<PostSource, Post>()
            var creates = 0
            var reuses = 0
            val useCase = CreatePostUseCase(
                groupOwnershipPort = GroupOwnershipPort { _, _ -> true },
                postUrlResolver = InstagramShareUrlResolver(builder.build()),
                postSourceResolver = InstagramPostSourceResolver(),
                findExistingPostPort = FindExistingPostPort { source ->
                    if (source in posts) ExistingPost(PostContentParsingStatus.PENDING, null) else null
                },
                createPostPort = CreatePostPort { _, post, _, _ ->
                    creates += 1
                    posts[post.source] = post
                    CREATED
                },
                reusePostPort = ReusePostPort { _, source, _, _ ->
                    reuses += 1
                    assertEquals("DgOehijOWre", source.externalPostId)
                    CREATED
                },
            )
            val urls = if (shareFirst) {
                listOf(SHARE_URL, CONTENT_URL, OTHER_SHARE_URL)
            } else {
                listOf(CONTENT_URL, SHARE_URL, OTHER_SHARE_URL)
            }
            urls.forEach { url ->
                assertEquals(11L, useCase(CreatePostUseCase.Command(7, url, groupIds = listOf(3))).postId)
            }
            assertEquals(1, creates)
            assertEquals(2, reuses)
            assertEquals(CONTENT_URL, posts.values.single().canonicalUrl)
            server.verify()
        }
    }

    private companion object {
        const val CONTENT_URL = "https://www.instagram.com/reel/DgOehijOWre/"
        const val SHARE_URL = "https://www.instagram.com/share/Oxy14k5D9"
        const val OTHER_SHARE_URL = "https://www.instagram.com/share/another-code"
        val CREATED = CreatedPost(11, PostContentParsingStatus.PENDING, null)
    }
}
