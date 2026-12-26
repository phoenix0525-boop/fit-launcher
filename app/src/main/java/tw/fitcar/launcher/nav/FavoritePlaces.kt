package tw.fitcar.launcher.nav

/** 0.4.41：自訂常用目的地（回家／去公司之外再 3 組）。只存在車機，交給與回家／公司相同的導航流程。 */
data class FavoritePlace(val label: String, val address: String, val lat: Double? = null, val lng: Double? = null)

object FavoritePlaces {
    const val MAX = 3
    const val LABEL_MAX = 8
    const val DEFAULT_LABEL = "目的地"

    /** 地址沿用 [Places.clean]；名稱去除多餘空白、最多 [LABEL_MAX] 字，空白時用「目的地 N」。 */
    fun clean(label: String?, address: String?, index: Int = 0, lat: Double? = null, lng: Double? = null): FavoritePlace? {
        val coords = PlaceCoordinates.from(lat, lng)
        val a = Places.clean(address) ?: if (coords != null) "" else return null
        val l = label?.replace(Regex("\\s+"), " ")?.trim()?.take(LABEL_MAX)?.takeIf { it.isNotEmpty() }
            ?: "$DEFAULT_LABEL ${index + 1}"
        return FavoritePlace(l, a, coords?.lat, coords?.lng)
    }

    /** 固定 [MAX] 格；地址空白的格子為 null（保留位置，不往前擠）。 */
    fun normalize(list: List<FavoritePlace?>): List<FavoritePlace?> =
        List(MAX) { i -> list.getOrNull(i)?.let { clean(it.label, it.address, i, it.lat, it.lng) } }

    fun present(list: List<FavoritePlace?>): List<FavoritePlace> = list.filterNotNull()

    fun labelKey(i: Int) = "fav_${i + 1}_label"
    fun latKey(i: Int) = "fav_${i + 1}_lat"
    fun lngKey(i: Int) = "fav_${i + 1}_lng"
    fun addressKey(i: Int) = "fav_${i + 1}_address"
}
