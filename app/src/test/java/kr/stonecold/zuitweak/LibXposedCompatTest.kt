package kr.stonecold.zuitweak

import kr.stonecold.zuitweak.common.ResourceHookManager
import kr.stonecold.zuitweak.common.XResources
import kr.stonecold.zuitweak.common.XposedHelpers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LibXposedCompatTest {
    private class SampleTarget(var count: Int = 10) {
        private var flag: Boolean = false
        private var label: String = "init"

        fun add(delta: Int): Int {
            count += delta
            return count
        }

        inner class Inner {
            fun parent(): SampleTarget = this@SampleTarget
        }

        companion object {
            @JvmStatic
            private val STATIC_CODE = 42

            @JvmStatic
            fun greet(name: String): String = "Hello, $name"
        }
    }

    @Test
    fun reflectionHelpersWork() {
        val target = SampleTarget()
        assertEquals(10, XposedHelpers.getIntField(target, "count"))
        XposedHelpers.setIntField(target, "count", 25)
        assertEquals(25, target.count)

        assertFalse(XposedHelpers.getBooleanField(target, "flag"))
        XposedHelpers.setBooleanField(target, "flag", true)
        assertTrue(XposedHelpers.getBooleanField(target, "flag"))

        assertEquals("init", XposedHelpers.getObjectField(target, "label"))
        XposedHelpers.setObjectField(target, "label", "updated")
        assertEquals("updated", XposedHelpers.getObjectField(target, "label"))

        assertEquals(30, XposedHelpers.callMethod(target, "add", 5))
        assertEquals(42, XposedHelpers.getStaticIntField(SampleTarget::class.java, "STATIC_CODE"))
        assertEquals("Hello, Zui", XposedHelpers.callStaticMethod(SampleTarget::class.java, "greet", "Zui"))

        val inner = target.Inner()
        assertSame(target, XposedHelpers.getSurroundingThis(inner))

        assertNotNull(XposedHelpers.findClassIfExists(SampleTarget::class.java.name, javaClass.classLoader))
        assertNull(XposedHelpers.findClassIfExists("kr.stonecold.nonexistent.Class", javaClass.classLoader))
    }

    @Test
    fun resourceHookManagerRegistersReplacements() {
        val xres = XResources("com.android.settings")
        xres.setReplacement("com.android.settings", "string", "sound", "소리")
        assertTrue(ResourceHookManager.hasReplacements("com.android.settings"))
        assertFalse(ResourceHookManager.hasReplacements("com.example.other"))
    }
}
