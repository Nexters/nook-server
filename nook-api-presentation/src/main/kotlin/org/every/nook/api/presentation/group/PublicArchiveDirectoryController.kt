package org.every.nook.api.presentation.group

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import org.every.nook.api.application.group.GetPublicDirectoryArchiveUseCase
import org.every.nook.api.application.group.GetPublicDirectoryPlaceUseCase
import org.every.nook.api.application.group.GetPublicDirectoryPostUseCase
import org.every.nook.api.application.group.ListPublicDirectoryIdsUseCase
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.CacheControl
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.util.HtmlUtils.htmlEscape
import java.net.URI

@RestController
@RequestMapping(DIRECTORY_PATH)
class PublicArchiveDirectoryController(
    private val getArchive: GetPublicDirectoryArchiveUseCase,
    private val getPost: GetPublicDirectoryPostUseCase,
    private val getPlace: GetPublicDirectoryPlaceUseCase,
    private val listIds: ListPublicDirectoryIdsUseCase,
    @Value("\${archive-directory.indexing-enabled:false}") private val indexingEnabled: Boolean,
    @Value("\${archive-directory.base-url:https://api.everynook.co.kr}") private val baseUrl: String,
) {
    @Operation(summary = "전체 공개 아카이브의 검색용 웹 페이지")
    @GetMapping("/archives/{id}", produces = [MediaType.TEXT_HTML_VALUE])
    fun archive(
        @PathVariable @Parameter(description = "아카이브 식별자") id: Long,
        @RequestParam(defaultValue = "0") @Parameter(description = "게시물·장소 목록 페이지") page: Int,
    ): ResponseEntity<String> {
        val archive = getArchive(id, page)
        val posts = archive.posts.joinToString("") {
            """<li><a href="$DIRECTORY_PATH/archives/$id/posts/${it.id}">${htmlEscape(it.name)}</a></li>"""
        }
        val places = archive.places.joinToString("") {
            """<li><a href="$DIRECTORY_PATH/places/${it.id}">${htmlEscape(it.name)}</a></li>"""
        }
        val nextPage = if (archive.hasNextPage) {
            """<p><a href="$DIRECTORY_PATH/archives/$id?page=${page + 1}">다음 페이지</a></p>"""
        } else {
            ""
        }
        return page(
            archive.name,
            archive.description,
            archive.imageUrl,
            "<h2>게시물</h2><ul>$posts</ul><h2>장소</h2><ul>$places</ul>$nextPage",
        )
    }

    @Operation(summary = "전체 공개 아카이브의 게시물 웹 상세")
    @GetMapping("/archives/{archiveId}/posts/{id}", produces = [MediaType.TEXT_HTML_VALUE])
    fun post(
        @PathVariable @Parameter(description = "아카이브 식별자") archiveId: Long,
        @PathVariable @Parameter(description = "게시물 식별자") id: Long,
    ): ResponseEntity<String> {
        val post = getPost(archiveId, id)
        val original = httpsUrl(post.canonicalUrl)?.let {
            """<p><a href="${htmlEscape(it)}" rel="noopener noreferrer">원본 보기</a></p>"""
        }.orEmpty()
        return page(post.title ?: "게시물", post.body, null, original)
    }

    @Operation(summary = "전체 공개 아카이브에 포함된 장소 카드")
    @GetMapping("/places/{id}", produces = [MediaType.TEXT_HTML_VALUE])
    fun place(@PathVariable @Parameter(description = "장소 식별자") id: Long): ResponseEntity<String> {
        val place = getPlace(id)
        val description = listOfNotNull(place.city, place.category).joinToString(" · ")
        return page(place.name, description, place.imageUrl, "")
    }

    @Operation(summary = "전체 공개 페이지 URL 목록")
    @GetMapping("/sitemap.xml", produces = [MediaType.APPLICATION_XML_VALUE])
    fun sitemap(): ResponseEntity<String> {
        val ids = listIds()
        val root = baseUrl.trimEnd('/') + DIRECTORY_PATH
        val urls = ids.archives.map { "$root/archives/$it" } + ids.places.map { "$root/places/$it" }
        val entries = urls.joinToString("") { "<url><loc>${htmlEscape(it)}</loc></url>" }
        return response(MediaType.APPLICATION_XML).body(
            """<?xml version="1.0" encoding="UTF-8"?>""" +
                """<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">$entries</urlset>""",
        )
    }

    private fun page(title: String, description: String?, imageUrl: String?, contents: String): ResponseEntity<String> {
        val safeTitle = htmlEscape(title)
        val safeDescription = htmlEscape(description.orEmpty())
        val image = httpsUrl(imageUrl)?.let { htmlEscape(it) }
        val metaImage = image?.let { """<meta property="og:image" content="$it">""" }.orEmpty()
        val img = image?.let { """<img alt="" src="$it">""" }.orEmpty()
        return response(MediaType.TEXT_HTML).body(
            """
            <!doctype html>
            <html lang="ko"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width">
            <title>$safeTitle</title><meta name="description" content="$safeDescription">
            <meta property="og:title" content="$safeTitle">$metaImage</head>
            <body><main><h1>$safeTitle</h1>$img<p>$safeDescription</p>$contents</main></body></html>
            """.trimIndent(),
        )
    }

    private fun response(type: MediaType): ResponseEntity.BodyBuilder =
        ResponseEntity.ok().contentType(type).cacheControl(CacheControl.noStore()).apply {
            if (!indexingEnabled) header("X-Robots-Tag", "noindex")
        }

    private fun httpsUrl(value: String?): String? = value?.takeIf {
        runCatching { URI.create(it) }.getOrNull()?.let { uri -> uri.scheme == "https" && uri.host != null } == true
    }
}

private const val DIRECTORY_PATH = "/api/public/v1/archive-directory"
