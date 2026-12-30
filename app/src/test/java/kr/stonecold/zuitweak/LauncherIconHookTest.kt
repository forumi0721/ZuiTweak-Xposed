package kr.stonecold.zuitweak

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherIconHookTest {
    @Test fun hidesOnlyOurSyntheticIconWhenHidden() {
        assertTrue(shouldHideSyntheticIcon("kr.stonecold.zuitweak", "android.app.AppDetailsActivity", true))
        assertFalse(shouldHideSyntheticIcon("kr.stonecold.zuitweak", "android.app.AppDetailsActivity", false))
        assertFalse(shouldHideSyntheticIcon("other.package", "android.app.AppDetailsActivity", true))
        assertFalse(shouldHideSyntheticIcon("kr.stonecold.zuitweak", "kr.stonecold.zuitweak.MainActivity", true))
        assertFalse(shouldHideSyntheticIcon(null, null, true))
    }
}
