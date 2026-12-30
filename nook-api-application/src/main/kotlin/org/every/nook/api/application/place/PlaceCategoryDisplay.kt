package org.every.nook.api.application.place

data class PlaceCategoryDisplay(val group: PlaceCategoryGroup, val label: String) {
    companion object {
        fun from(providerCategory: String?, category: String?): PlaceCategoryDisplay {
            val path = providerCategory?.takeIf(String::isNotBlank) ?: category
            val parts = path.orEmpty().split('>').map(String::trim).filter(String::isNotEmpty)
            // Discover 주제 키와 기존 enum은 유지하고 지도 핀만 카페로 통합한다.
            val group = when (val original = PlaceCategoryGroup.from(path)) {
                PlaceCategoryGroup.BAKERY -> PlaceCategoryGroup.CAFE
                PlaceCategoryGroup.ETC -> topLevelGroup(parts.firstOrNull())
                else -> original
            }
            val detail = parts.lastOrNull()?.takeUnless { parts.size == 1 && it in BROAD_CATEGORIES }
            return PlaceCategoryDisplay(group, detail ?: group.label)
        }

        private fun topLevelGroup(value: String?): PlaceCategoryGroup = when (value) {
            "쇼핑", "쇼핑,유통" -> PlaceCategoryGroup.SHOPPING
            "숙박" -> PlaceCategoryGroup.LODGING
            "관광" -> PlaceCategoryGroup.TOURISM
            "식당" -> PlaceCategoryGroup.RESTAURANT
            else -> PlaceCategoryGroup.ETC
        }

        private val BROAD_CATEGORIES = setOf(
            "음식점", "카페,디저트", "쇼핑,유통", "가정,생활", "문화,예술", "여행", "여행,명소",
            "생활,편의", "서비스,산업", "숙박", "관광명소", "미분류", "기타",
        )

        private val PlaceCategoryGroup.label: String
            get() = when (this) {
                PlaceCategoryGroup.CAFE, PlaceCategoryGroup.BAKERY -> "카페"
                PlaceCategoryGroup.SHOPPING -> "쇼핑"
                PlaceCategoryGroup.RESTAURANT -> "식당"
                PlaceCategoryGroup.BAR -> "술집"
                PlaceCategoryGroup.LODGING -> "숙박"
                PlaceCategoryGroup.TOURISM -> "관광"
                PlaceCategoryGroup.ETC -> "기타"
            }
    }
}
