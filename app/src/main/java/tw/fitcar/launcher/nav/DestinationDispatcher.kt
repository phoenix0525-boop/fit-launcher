package tw.fitcar.launcher.nav

/** A destination plan is pure and does not infer any third-party private URI. */
data class DestinationPlan(val route: PlaceRoute, val destination: String, val clipboardText: String)

object DestinationDispatcher {
    fun plan(address: String?, lat: Double?, lng: Double?, packageName: String?,
        acceptsGeo: Boolean, compatibilityMode: Boolean = false): DestinationPlan? {
        val clean = Places.clean(address)
        val coordinate = PlaceCoordinates.from(lat, lng)?.text()
        val clipboard = clean ?: coordinate ?: return null
        val route = PlaceRouting.route(packageName, acceptsGeo, compatibilityMode)
        val destination = if (route == PlaceRoute.GOOGLE) coordinate ?: clipboard else clipboard
        return DestinationPlan(route, destination, clipboard)
    }
}
