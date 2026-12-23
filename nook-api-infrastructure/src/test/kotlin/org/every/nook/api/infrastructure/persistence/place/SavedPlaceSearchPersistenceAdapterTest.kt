package org.every.nook.api.infrastructure.persistence.place

import org.every.nook.api.application.place.PlaceAccessType
import org.every.nook.api.application.place.PlaceOrdering
import org.every.nook.api.application.place.PlaceSort
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SavedPlaceSearchPersistenceAdapterTest {
    private val repository = mock(UserPlaceBookmarkJpaRepository::class.java)
    private val ownerProfiles = mock(SharedPlaceOwnerProfiles::class.java)
    private val adapter = SavedPlaceSearchPersistenceAdapter(repository, ownerProfiles)

    @Test
    fun `maps a saved place page and escapes like wildcards`() {
        val row = mock(SavedPlaceSearchProjection::class.java)
        `when`(row.latitude).thenReturn(BigDecimal("37.541234"))
        `when`(row.longitude).thenReturn(BigDecimal("127.055678"))
        val group = mock(SavedPlaceSearchGroupProjection::class.java)
        val pageable = PageRequest.of(1, 2)
        `when`(row.id).thenReturn(17)
        `when`(row.name).thenReturn("카페 100%_!")
        `when`(row.address).thenReturn("서울 성동구")
        `when`(row.category).thenReturn("카페")
        `when`(row.thumbnailUrl).thenReturn("https://cdn.example.com/place.jpg")
        `when`(group.id).thenReturn(9)
        `when`(group.name).thenReturn("카페 모음")
        `when`(group.color).thenReturn("MINT")
        `when`(group.matchedPlaceCount).thenReturn(3)
        `when`(repository.searchSavedPlaces(7, "%100!%!_!!%", listOf(9L), pageable, filterByGroups = true)).thenReturn(
            PageImpl(listOf(row), pageable, 3),
        )
        `when`(repository.findSavedPlaceSearchGroups(7, "%100!%!_!!%")).thenReturn(listOf(group))

        val result = adapter.search(
            userId = 7,
            keyword = "100%_!",
            groupIds = listOf(9L),
            page = 1,
            size = 2,
            ordering = null,
        )

        assertEquals(BigDecimal("37.541234"), result.items.single().latitude)
        assertEquals(BigDecimal("127.055678"), result.items.single().longitude)
        assertEquals(PlaceAccessType.OWNED, result.items.single().accessType)
        assertEquals(null, result.items.single().shareToken)
        assertEquals(17, result.items.single().id)
        assertEquals("카페 100%_!", result.items.single().name)
        assertEquals("서울 성동구", result.items.single().address)
        assertEquals("카페", result.items.single().category)
        assertEquals("https://cdn.example.com/place.jpg", result.items.single().thumbnailUrl)
        assertEquals(9, result.groups.single().id)
        assertEquals("카페 모음", result.groups.single().name)
        assertEquals("MINT", result.groups.single().color)
        assertEquals(3, result.groups.single().matchedPlaceCount)
        assertEquals(3, result.totalElements)
        assertEquals(2, result.totalPages)
        assertFalse(result.hasNext)
        verify(repository).searchSavedPlaces(7, "%100!%!_!!%", listOf(9L), pageable, filterByGroups = true)
        verify(repository).findSavedPlaceSearchGroups(7, "%100!%!_!!%")
    }

    @Test
    fun `shared search results carry the public detail token`() {
        val row = mock(SavedPlaceSearchProjection::class.java)
        `when`(row.latitude).thenReturn(BigDecimal("37.541234"))
        `when`(row.longitude).thenReturn(BigDecimal("127.055678"))
        `when`(row.name).thenReturn("공유 카페")
        `when`(row.address).thenReturn("서울")
        `when`(row.shareToken).thenReturn("share-token-value")
        `when`(repository.searchSavedPlaces(7, "%카페%", listOf(0L), PageRequest.of(0, 20))).thenReturn(
            PageImpl(listOf(row)),
        )

        val result = adapter.search(7, "카페", null, 0, 20, null)

        assertEquals(BigDecimal("37.541234"), result.items.single().latitude)
        assertEquals(BigDecimal("127.055678"), result.items.single().longitude)
        assertEquals(PlaceAccessType.SHARED, result.items.single().accessType)
        assertEquals("share-token-value", result.items.single().shareToken)
    }

    @Test
    fun `geographic candidates filter page and facets without replacing requested ordering`() {
        val geography = mock(SavedPlaceGeographicSearch::class.java)
        val adapter = SavedPlaceSearchPersistenceAdapter(repository, ownerProfiles, geography)
        val pageable = PageRequest.of(0, 20)
        `when`(geography.findPlaceIds(7, "군자")).thenReturn(emptyList())
        `when`(repository.searchSavedPlaces(7, "%군자%", listOf(0L), pageable, "LATEST", null, null, true, listOf(0L)))
            .thenReturn(PageImpl(emptyList(), pageable, 0))

        val result = adapter.search(7, "군자", null, 0, 20, PlaceOrdering(PlaceSort.LATEST))

        assertEquals(0, result.totalElements)
        verify(repository).searchSavedPlaces(7, "%군자%", listOf(0L), pageable, "LATEST", null, null, true, listOf(0L))
        verify(repository).findSavedPlaceSearchGroups(7, "%군자%", true, listOf(0L))
    }
}
