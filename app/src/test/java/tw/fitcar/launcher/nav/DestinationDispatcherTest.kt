package tw.fitcar.launcher.nav

import org.junit.Assert.*
import org.junit.Test

class DestinationDispatcherTest {
    @Test fun googlePrefersValidCoordinatesAndFallsBackToAddress() {
        val plan = DestinationDispatcher.plan("測試路", 24.0, 121.0, "com.google.android.apps.maps", true)!!
        assertEquals(PlaceRoute.GOOGLE, plan.route)
        assertEquals("24.0,121.0", plan.destination)
        assertEquals("測試路", DestinationDispatcher.plan("測試路",0.0,0.0,
            "com.google.android.apps.maps",true)!!.destination)
    }
    @Test fun kingCopiesAddressThenCoordinatesWithoutPrivateUri() {
        val pkg = "com.kingwaytek.a5i_3d.plus"
        val plan = DestinationDispatcher.plan("測試路", 24.0,121.0,pkg,true)!!
        assertEquals(PlaceRoute.CLIPBOARD,plan.route)
        assertEquals("測試路",plan.clipboardText)
        assertEquals("24.0,121.0",DestinationDispatcher.plan(null,24.0,121.0,pkg,false)!!.clipboardText)
        assertEquals(PlaceRoute.CLIPBOARD, DestinationDispatcher.plan("地址",null,null,"test.maps",false,true)!!.route)
        assertNull(DestinationDispatcher.plan(null,0.0,0.0,pkg,true))
    }
}
