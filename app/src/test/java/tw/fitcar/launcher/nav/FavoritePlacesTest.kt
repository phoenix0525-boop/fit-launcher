package tw.fitcar.launcher.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoritePlacesTest {
    @Test fun cleanRequiresAddressAndDefaultsLabel() {
        assertNull(FavoritePlaces.clean("公司", "   "))
        assertNull(FavoritePlaces.clean("公司", null))
        assertEquals(FavoritePlace("目的地 2", "桃園市八德區 介壽路"), FavoritePlaces.clean("  ", " 桃園市八德區  介壽路 ", 1))
        assertEquals(FavoritePlace("岳父母家", "台北市"), FavoritePlaces.clean(" 岳父母家 ", "台北市"))
        // 名稱最多 8 字
        assertEquals("一二三四五六七八", FavoritePlaces.clean("一二三四五六七八九十", "台北市")!!.label)
    }

    @Test fun normalizeKeepsThreeFixedSlots() {
        val list = FavoritePlaces.normalize(listOf(null, FavoritePlace("", "台中市"), FavoritePlace("x", "高雄市"), FavoritePlace("y", "多出來")))
        assertEquals(3, list.size)
        assertNull(list[0])
        assertEquals(FavoritePlace("目的地 2", "台中市"), list[1])
        assertEquals(FavoritePlace("x", "高雄市"), list[2])
        assertEquals(listOf(FavoritePlace("目的地 2", "台中市"), FavoritePlace("x", "高雄市")), FavoritePlaces.present(list))
        assertEquals(List(3) { null }, FavoritePlaces.normalize(emptyList()))
    }

    @Test fun preferenceKeysAreOneBased() {
        assertEquals("fav_1_label", FavoritePlaces.labelKey(0))
        assertEquals("fav_3_address", FavoritePlaces.addressKey(2))
    }
}
