package org.every.nook.api.application.group

import org.every.nook.api.application.group.error.GroupNotFoundException

data class PublicDirectoryEntry(val id: Long, val name: String)

data class PublicDirectoryArchive(
    val name: String,
    val description: String?,
    val imageUrl: String?,
    val posts: List<PublicDirectoryEntry>,
    val places: List<PublicDirectoryEntry>,
    val hasNextPage: Boolean,
)

data class PublicDirectoryPost(val title: String?, val body: String?, val canonicalUrl: String)

data class PublicDirectoryPlace(val name: String, val city: String?, val category: String?, val imageUrl: String?)

data class PublicDirectoryIds(val archives: List<Long>, val places: List<Long>)

interface PublicArchiveDirectoryPort {
    fun findArchive(id: Long, page: Int): PublicDirectoryArchive?
    fun findPost(archiveId: Long, id: Long): PublicDirectoryPost?
    fun findPlace(id: Long): PublicDirectoryPlace?
    fun listIds(): PublicDirectoryIds
}

class GetPublicDirectoryArchiveUseCase(private val port: PublicArchiveDirectoryPort) {
    operator fun invoke(id: Long, page: Int): PublicDirectoryArchive {
        require(page >= 0)
        return port.findArchive(id, page) ?: throw GroupNotFoundException()
    }
}

class GetPublicDirectoryPostUseCase(private val port: PublicArchiveDirectoryPort) {
    operator fun invoke(archiveId: Long, id: Long): PublicDirectoryPost =
        port.findPost(archiveId, id) ?: throw GroupNotFoundException()
}

class GetPublicDirectoryPlaceUseCase(private val port: PublicArchiveDirectoryPort) {
    operator fun invoke(id: Long): PublicDirectoryPlace = port.findPlace(id) ?: throw GroupNotFoundException()
}

class ListPublicDirectoryIdsUseCase(private val port: PublicArchiveDirectoryPort) {
    operator fun invoke(): PublicDirectoryIds = port.listIds()
}
