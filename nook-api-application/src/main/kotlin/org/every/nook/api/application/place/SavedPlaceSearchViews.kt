package org.every.nook.api.application.place

import java.math.BigDecimal

data class SavedPlaceSearchItemView(
    val id: Long,
    val name: String,
    val address: String,
    val category: String?,
    val categoryDisplay: PlaceCategoryDisplay = PlaceCategoryDisplay.from(null, category),
    val thumbnailUrl: String?,
    val latitude: BigDecimal,
    val longitude: BigDecimal,
    val accessType: PlaceAccessType = PlaceAccessType.OWNED,
    val shareToken: String? = null,
    val sharedOwnerProfiles: List<SharedPlaceOwnerProfileView> = emptyList(),
)

data class SavedPlaceSearchGroupView(val id: Long, val name: String, val color: String, val matchedPlaceCount: Long)

data class SavedPlaceSearchPageView(
    val items: List<SavedPlaceSearchItemView>,
    val groups: List<SavedPlaceSearchGroupView>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean,
)
