package org.every.nook.api.application.place

import org.every.nook.api.application.group.error.GroupNotFoundException
import org.every.nook.api.application.group.port.GroupOwnershipPort
import org.every.nook.api.application.place.port.SavedPlaceSearchPort

class SearchSavedPlacesUseCase(
    private val searchPort: SavedPlaceSearchPort,
    private val groupOwnershipPort: GroupOwnershipPort,
) {
    operator fun invoke(query: Query): SavedPlaceSearchPageView {
        query.ordering?.validate()
        if (query.hasInvalidKeyword() || query.hasInvalidPagination() || query.hasInvalidGroupFilter()) {
            throw InvalidPlaceSearchRequestException()
        }
        if (query.groupId != null && !groupOwnershipPort.ownsAll(query.userId, setOf(query.groupId))) {
            throw GroupNotFoundException()
        }
        return searchPort.search(
            userId = query.userId,
            keyword = query.keyword.trim(),
            groupIds = query.groupIds ?: query.groupId?.let(::listOf),
            page = query.page,
            size = query.size,
            ordering = query.ordering,
        )
    }

    data class Query(
        val userId: Long,
        val keyword: String,
        val page: Int,
        val size: Int,
        val groupId: Long? = null,
        val ordering: PlaceOrdering? = null,
        val groupIds: List<Long>? = null,
    )

    private fun Query.hasInvalidKeyword(): Boolean = keyword.isBlank() || keyword.length > MAX_QUERY_LENGTH

    private fun Query.hasInvalidPagination(): Boolean = page < 0 || size !in 1..MAX_PAGE_SIZE

    private fun Query.hasInvalidGroupFilter(): Boolean =
        groupIds != null && (groupId != null || groupIds.any { it <= 0 })

    companion object {
        const val MAX_QUERY_LENGTH = 100
        const val MAX_PAGE_SIZE = 100
    }
}
