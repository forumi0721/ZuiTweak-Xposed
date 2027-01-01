package kr.stonecold.zuitweak.module

import org.junit.Assert.assertEquals
import org.junit.Test

class ZuiModuleOptionsTest {
    @Test fun configPreservesIndependentChoices() {
        val options = ZuiModuleOptions(korean = true, google = true, gps = true)
        assertEquals("""zui_korean_patch=Y
zui_block_promotions=N
zui_google_play=Y
zui_debloat_apps=N
zui_keyboard_mapping=N
zui_pen_service=N
zui_gps_feature=Y
""", options.config())
    }
}
