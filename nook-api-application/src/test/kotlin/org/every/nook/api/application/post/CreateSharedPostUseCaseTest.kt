package org.every.nook.api.application.post

import org.every.nook.api.application.content.PostContentProviderTimeoutException
import org.every.nook.api.application.content.PostSourceResolver
import org.every.nook.api.application.content.PostUrlResolver
import org.every.nook.api.application.group.error.GroupNotFoundException
import org.every.nook.api.application.group.port.GroupOwnershipPort
import org.every.nook.api.application.post.port.CreatePostPort
import org.every.nook.api.application.post.port.CreatedPost
import org.every.nook.api.application.post.port.ExistingPost
import org.every.nook.api.application.post.port.FindExistingPostPort
import org.every.nook.api.application.post.port.ReusePostPort
import org.every.nook.api.domain.post.PostContentParsingStatus
import org.every.nook.api.domain.post.PostSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CreateSharedPostUseCaseTest {
    @Test
    fun `resolves a share before source lookup and persists only the resolved content URL`() {
        listOf(false, true).forEach { exists ->
            val calls = mutableListOf<String>()
            val useCase = CreatePostUseCase(
                groupOwnershipPort = GroupOwnershipPort { _, _ ->
                    calls += "groups"
                    true
                },
                postUrlResolver = PostUrlResolver { url ->
                    calls += "url"
                    assertEquals(SHARE_URL, url)
                    CONTENT_URL
                },
                postSourceResolver = PostSourceResolver { url ->
                    calls += "source"
                    assertEquals(CONTENT_URL, url)
                    SOURCE
                },
                findExistingPostPort = FindExistingPostPort { source ->
                    calls += "find"
                    assertEquals(SOURCE, source)
                    if (exists) ExistingPost(PostContentParsingStatus.COMPLETED, null) else null
                },
                createPostPort = CreatePostPort { userId, post, memo, groupIds ->
                    check(!exists)
                    calls += "create"
                    assertEquals(7L, userId)
                    assertEquals(CONTENT_URL, post.canonicalUrl)
                    assertEquals(SOURCE, post.source)
                    assertEquals("메모", memo)
                    assertEquals(setOf(3L), groupIds)
                    CREATED
                },
                reusePostPort = ReusePostPort { userId, source, memo, groupIds ->
                    check(exists)
                    calls += "reuse"
                    assertEquals(7L, userId)
                    assertEquals(SOURCE, source)
                    assertEquals("메모", memo)
                    assertEquals(setOf(3L), groupIds)
                    CREATED
                },
            )

            assertEquals(11L, useCase(COMMAND).postId)
            assertEquals(listOf("groups", "url", "source", "find", if (exists) "reuse" else "create"), calls)
        }
    }

    @Test
    fun `rejects unauthorized groups before any URL network resolution`() {
        val useCase = useCase(GroupOwnershipPort { _, _ -> false }, PostUrlResolver { error("must not resolve") })
        assertFailsWith<GroupNotFoundException> { useCase(COMMAND) }
    }

    @Test
    fun `failed resolution never reaches source lookup or persistence`() {
        val useCase = useCase(
            GroupOwnershipPort { _, _ -> true },
            PostUrlResolver { throw PostContentProviderTimeoutException() },
        )
        assertFailsWith<PostContentProviderTimeoutException> { useCase(COMMAND) }
    }

    private fun useCase(groups: GroupOwnershipPort, urls: PostUrlResolver): CreatePostUseCase = CreatePostUseCase(
        groupOwnershipPort = groups,
        postUrlResolver = urls,
        postSourceResolver = PostSourceResolver { error("must not inspect source") },
        findExistingPostPort = FindExistingPostPort { error("must not query existing") },
        reusePostPort = ReusePostPort { _, _, _, _ -> error("must not reuse") },
        createPostPort = CreatePostPort { _, _, _, _ -> error("must not create") },
    )

    private companion object {
        const val SHARE_URL = "https://www.instagram.com/share/Oxy14k5D9"
        const val CONTENT_URL = "https://www.instagram.com/reel/DgOehijOWre/"
        val SOURCE = PostSource("INSTAGRAM", "DgOehijOWre")
        val CREATED = CreatedPost(11, PostContentParsingStatus.PENDING, null)
        val COMMAND = CreatePostUseCase.Command(7, SHARE_URL, "메모", listOf(3))
    }
}
