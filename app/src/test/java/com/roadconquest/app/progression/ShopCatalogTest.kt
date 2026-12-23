package com.roadconquest.app.progression

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// These deterministic fixtures do not depend on Android API behavior.
@Config(sdk = [37], manifest = Config.NONE)
class ShopCatalogTest {
    @Test fun catalogIdsAndPricesAreValidAndDefaultCosmeticsAreFree() {
        val items = ShopCatalog.items
        assertEquals(items.size, items.map { it.id }.distinct().size)
        assertTrue(items.all { it.cost >= 0L })
        assertEquals(0L, items.first { it.id == "car_style_classic" }.cost)
        assertEquals(0L, items.first { it.id == "road_color_blue" }.cost)
        assertEquals(0L, items.first { it.id == "ui_standard" }.cost)
    }

    @Test fun allCosmeticsReferenceRealStylesAndColors() {
        ShopCatalog.items.forEach { item ->
            val valid = when (item.type) {
                CosmeticType.CAR_STYLE -> CarStyle.entries.any { it.id == item.value }
                CosmeticType.CAR_COLOR -> CarColor.entries.any { it.id == item.value }
                CosmeticType.ROAD_COLOR -> RoadColor.entries.any { it.id == item.value }
                CosmeticType.APP_THEME -> item.value == "standard" || item.value == "gold"
            }
            assertTrue("Invalid cosmetic target for ${item.id}", valid)
        }
    }
}
