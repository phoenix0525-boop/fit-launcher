package tw.fitcar.launcher.nav

/** 目的地大按鈕頁的項目（純邏輯）：只列已設定的目的地，不製造假項目。 */
enum class DestinationKind { HOME, WORK, FAVORITE }

data class DestinationItem(
    val kind: DestinationKind,
    /** FAVORITE 時為 favorites 清單索引，其餘為 -1。 */
    val favoriteIndex: Int,
    val label: String,
    val subtitle: String,
)

object DestinationPagePolicy {
    /** 大按鈕高度（dp）：行駛中一瞥可點，遠高於 48dp 下限。 */
    const val BUTTON_HEIGHT_DP = 72

    fun items(hasHome: Boolean, hasWork: Boolean, favorites: List<FavoritePlace>): List<DestinationItem> {
        val out = mutableListOf<DestinationItem>()
        if (hasHome) out += DestinationItem(DestinationKind.HOME, -1, "回家", "已設定")
        if (hasWork) out += DestinationItem(DestinationKind.WORK, -1, "去公司", "已設定")
        favorites.forEachIndexed { i, f ->
            out += DestinationItem(
                DestinationKind.FAVORITE, i, f.label,
                f.address.ifBlank { "已設定座標" },
            )
        }
        return out
    }

    fun isEmpty(hasHome: Boolean, hasWork: Boolean, favorites: List<FavoritePlace>): Boolean =
        items(hasHome, hasWork, favorites).isEmpty()
}
