package org.every.nook.api.application.place

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaceCategoryDisplayTest {
    @Test
    fun `cafe pins keep the specific provider label`() {
        listOf("베이커리", "디저트", "브런치").forEach { label ->
            assertEquals(
                PlaceCategoryDisplay(PlaceCategoryGroup.CAFE, label),
                PlaceCategoryDisplay.from("음식점 > 카페 > $label", "음식점"),
            )
        }
    }

    @Test
    fun `keeps the deepest nonblank label even for unclassified places`() {
        val cases = mapOf(
            "카페,디저트>카페" to PlaceCategoryDisplay(PlaceCategoryGroup.CAFE, "카페"),
            "음식점 > 일식 > " to PlaceCategoryDisplay(PlaceCategoryGroup.RESTAURANT, "일식"),
            "생활,편의>사진,스튜디오" to PlaceCategoryDisplay(PlaceCategoryGroup.ETC, "사진,스튜디오"),
            "쇼핑,유통>서점" to PlaceCategoryDisplay(PlaceCategoryGroup.SHOPPING, "서점"),
            "음식점 > 술집 > 이자카야" to PlaceCategoryDisplay(PlaceCategoryGroup.BAR, "이자카야"),
            "여행 > 숙박 > 호텔" to PlaceCategoryDisplay(PlaceCategoryGroup.LODGING, "호텔"),
            "여행>관광명소>공원" to PlaceCategoryDisplay(PlaceCategoryGroup.TOURISM, "공원"),
        )
        cases.forEach { (path, expected) -> assertEquals(expected, PlaceCategoryDisplay.from(path, null)) }
    }

    @Test
    fun `uses legacy detail then group label then other`() {
        assertEquals("한식", PlaceCategoryDisplay.from(null, "한식").label)
        assertEquals("식당", PlaceCategoryDisplay.from(" ", "음식점").label)
        assertEquals("카페", PlaceCategoryDisplay.from("카페,디저트", null).label)
        assertEquals("기타", PlaceCategoryDisplay.from("가정,생활", null).label)
        assertEquals("기타", PlaceCategoryDisplay.from(null, null).label)
    }
}
