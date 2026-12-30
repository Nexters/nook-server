package org.every.nook.api.infrastructure.persistence.place

import org.every.nook.api.application.place.PlaceAccessType
import org.every.nook.api.application.place.PlaceCategoryDisplay
import org.every.nook.api.application.place.PlaceOrdering
import org.every.nook.api.application.place.SavedPlaceSearchGroupView
import org.every.nook.api.application.place.SavedPlaceSearchItemView
import org.every.nook.api.application.place.SavedPlaceSearchPageView
import org.every.nook.api.application.place.port.SavedPlaceSearchPort
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class SavedPlaceSearchPersistenceAdapter(
    private val bookmarkRepository: UserPlaceBookmarkJpaRepository,
    private val ownerProfiles: SharedPlaceOwnerProfiles,
    private val geographicSearch: SavedPlaceGeographicSearch? = null,
) : SavedPlaceSearchPort {
    @Transactional(readOnly = true)
    override fun search(
        userId: Long,
        keyword: String,
        groupIds: List<Long>?,
        page: Int,
        size: Int,
        ordering: PlaceOrdering?,
    ): SavedPlaceSearchPageView {
        val pattern = keyword.toLikePattern()
        val geographicPlaceIds = geographicSearch?.findPlaceIds(userId, keyword)
        val filterByGeography = geographicPlaceIds != null
        val placeIds = geographicPlaceIds?.ifEmpty { listOf(0L) } ?: listOf(0L)
        val result = bookmarkRepository.searchSavedPlaces(
            userId = userId,
            pattern = pattern,
            groupIds = groupIds.orEmpty().ifEmpty { listOf(0L) },
            filterByGroups = groupIds != null,
            pageable = PageRequest.of(page, size),
            sort = ordering?.sort?.name,
            latitude = ordering?.latitude,
            longitude = ordering?.longitude,
            filterByGeography = filterByGeography,
            geographicPlaceIds = placeIds,
        )
        val profiles = ownerProfiles.find(userId, result.content.map { it.id }, groupIds)
        return SavedPlaceSearchPageView(
            items = result.content.map { row ->
                SavedPlaceSearchItemView(
                    id = row.id,
                    name = row.name,
                    address = row.address,
                    category = row.category,
                    categoryDisplay = PlaceCategoryDisplay.from(row.providerCategory, row.category),
                    thumbnailUrl = row.thumbnailUrl,
                    latitude = row.latitude,
                    longitude = row.longitude,
                    accessType = if (row.shareToken == null) PlaceAccessType.OWNED else PlaceAccessType.SHARED,
                    shareToken = row.shareToken,
                    sharedOwnerProfiles = profiles[row.id].orEmpty(),
                )
            },
            groups = bookmarkRepository.findSavedPlaceSearchGroups(
                userId,
                pattern,
                filterByGeography,
                placeIds,
            ).map { row ->
                SavedPlaceSearchGroupView(
                    id = row.id,
                    name = row.name,
                    color = row.color,
                    matchedPlaceCount = row.matchedPlaceCount,
                )
            },
            page = result.number,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
            hasNext = result.hasNext(),
        )
    }

    private fun String.toLikePattern(): String = "%" +
        replace("!", "!!")
            .replace("%", "!%")
            .replace("_", "!_") +
        "%"
}
