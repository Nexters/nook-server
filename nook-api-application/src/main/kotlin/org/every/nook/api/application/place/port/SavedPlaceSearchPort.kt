package org.every.nook.api.application.place.port

import org.every.nook.api.application.place.PlaceOrdering
import org.every.nook.api.application.place.SavedPlaceSearchPageView

fun interface SavedPlaceSearchPort {
    fun search(
        userId: Long,
        keyword: String,
        groupIds: List<Long>?,
        page: Int,
        size: Int,
        ordering: PlaceOrdering?,
    ): SavedPlaceSearchPageView
}
