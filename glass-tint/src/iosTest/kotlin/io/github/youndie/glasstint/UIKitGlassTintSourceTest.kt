package io.github.youndie.glasstint

import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointed
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.cValue
import kotlinx.cinterop.interpretCPointer
import kotlinx.cinterop.interpretObjCPointerOrNull
import kotlinx.cinterop.invoke
import kotlinx.cinterop.objcPtr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toCPointer
import platform.Foundation.NSDate
import platform.Foundation.NSNumber
import platform.Foundation.NSOperatingSystemVersion
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSRunLoop
import platform.Foundation.NSUserDefaults
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.numberWithDouble
import platform.Foundation.numberWithLongLong
import platform.Foundation.runUntilDate
import platform.darwin.notify_post
import platform.posix.dlsym
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalForeignApi::class)
class UIKitGlassTintSourceTest {
    // A suite and a notification of the test's own: these tests never touch UIKit's setting.
    private val suite = "io.github.youndie.glasstint.test"
    private val notification = "io.github.youndie.glasstint.test.changed"
    private val defaults = NSUserDefaults(suiteName = suite)
    private val tint = UIKitGlassTintSource(defaults, TINT_KEY, notification)
    private val legibility = UIKitLegibilitySource(defaults, LEGIBILITY_KEY, notification)

    @AfterTest
    fun clear() {
        defaults.removeObjectForKey(TINT_KEY)
        defaults.removeObjectForKey(LEGIBILITY_KEY)
    }

    @Test
    fun absent_slider_is_the_default_and_not_explicit() {
        assertEquals(GlassTint(GlassTint.DEFAULT_AMOUNT, isExplicit = false), tint.read())
    }

    @Test
    fun stored_slider_is_rounded_like_uikit_and_explicit() {
        defaults.setObject(NSNumber.numberWithDouble(0.83), TINT_KEY)
        assertEquals(GlassTint(0.85f, isExplicit = true), tint.read())
        defaults.setObject(NSNumber.numberWithDouble(0.0), TINT_KEY)
        assertEquals(GlassTint(0f, isExplicit = true), tint.read())
    }

    @Test
    fun out_of_range_slider_is_clamped() {
        defaults.setObject(NSNumber.numberWithDouble(1.7), TINT_KEY)
        assertEquals(1f, tint.read().amount)
    }

    @Test
    fun absent_switch_is_clear_and_not_explicit() {
        assertEquals(GlassTint(0f, isExplicit = false), legibility.read())
    }

    @Test
    fun switch_tinted_is_one_and_anything_else_is_clear() {
        defaults.setObject(NSNumber.numberWithLongLong(1), LEGIBILITY_KEY)
        assertEquals(GlassTint(1f, isExplicit = true), legibility.read())
        defaults.setObject(NSNumber.numberWithLongLong(0), LEGIBILITY_KEY)
        assertEquals(GlassTint(0f, isExplicit = true), legibility.read())
        // UIKit 26.5 draws 2 exactly as 0.
        defaults.setObject(NSNumber.numberWithLongLong(2), LEGIBILITY_KEY)
        assertEquals(GlassTint(0f, isExplicit = true), legibility.read())
    }

    @Test
    fun observer_runs_on_the_notification() {
        var calls = 0
        assertTrue(tint.observe { calls++ }, NO_NOTIFYD)
        val _ = notify_post(notification)
        assertTrue(pumpUntil { calls > 0 }, "the observer never ran")
    }

    /**
     * The canary for the day Apple moves the setting: on the simulator's own runtime, write the
     * setting the way Settings does — UIKit's own setter, which writes the defaults and posts the
     * notification — and require [SystemGlassTint] to follow. Restores the value it found.
     */
    @Test
    fun follows_uikit_on_the_real_setting() {
        assertTrue(DarwinProbe.observe(), NO_NOTIFYD)
        when {
            atLeast(27, 0) -> {
                followsSlider()
            }

            atLeast(26, LEGIBILITY_SINCE_MINOR) -> {
                followsSwitch()
            }

            else -> {
                assertNull(SystemGlassTint.current(), "no setting before iOS 26.$LEGIBILITY_SINCE_MINOR")
                println(
                    "follows_uikit_on_the_real_setting: runtime below iOS 26.$LEGIBILITY_SINCE_MINOR, checked null only",
                )
            }
        }
    }

    private fun followsSlider() {
        val set = symbol("UIViewGlassSetTintAmount").reinterpret<CFunction<(COpaquePointer?) -> Unit>>()
        val get = symbol("UIViewGlassGetTintAmount").reinterpret<CFunction<() -> COpaquePointer?>>()
        val before = NSUserDefaults(suiteName = UIKIT_SUITE).objectForKey(TINT_KEY) as? NSNumber
        try {
            SystemGlassTint.tint.value // start listening
            for (value in listOf(0.0, 0.33, 1.0)) {
                set(interpretCPointer<CPointed>(NSNumber.numberWithDouble(value).objcPtr()))
                val expected = quantizeLikeUIKit(value)
                assertTrue(pumpUntil { SystemGlassTint.tint.value?.amount == expected }, "flow never showed $expected")
                val uikit = interpretObjCPointerOrNull<NSNumber>(get()!!.rawValue)!!.doubleValue.toFloat()
                assertEquals(expected, uikit, 1e-4f)
                assertEquals(GlassTint(expected, isExplicit = true), SystemGlassTint.current())
            }
        } finally {
            set(before?.let { interpretCPointer<CPointed>(it.objcPtr()) })
        }
    }

    private fun followsSwitch() {
        val set = symbol("UIViewGlassSetLegibilitySetting").reinterpret<CFunction<(Long) -> Unit>>()
        val get = symbol("UIViewGlassGetLegibilitySetting").reinterpret<CFunction<() -> Long>>()
        val before = get()
        try {
            SystemGlassTint.tint.value // start listening
            for ((setting, expected) in listOf(1L to 1f, 0L to 0f, 1L to 1f)) {
                set(setting)
                assertTrue(pumpUntil { SystemGlassTint.tint.value?.amount == expected }, "flow never showed $expected")
                assertEquals(setting, get())
                assertEquals(GlassTint(expected, isExplicit = true), SystemGlassTint.current())
            }
        } finally {
            set(before)
        }
    }

    private fun symbol(name: String): COpaquePointer {
        val found: COpaquePointer? = dlsym((-2L).toCPointer<CPointed>(), name)
        assertNotNull(found, "UIKit no longer exports $name: the setting may have moved")
        return found
    }

    private fun atLeast(
        major: Long,
        minor: Long,
    ): Boolean =
        NSProcessInfo.processInfo.isOperatingSystemAtLeastVersion(
            cValue<NSOperatingSystemVersion> {
                majorVersion = major
                minorVersion = minor
                patchVersion = 0
            },
        )

    private fun pumpUntil(condition: () -> Boolean): Boolean {
        repeat(100) {
            if (condition()) return true
            NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(0.02))
        }
        return condition()
    }

    /** Whether this process can register for Darwin notifications at all. */
    private object DarwinProbe {
        fun observe(): Boolean =
            UIKitGlassTintSource(NSUserDefaults(), TINT_KEY, "io.github.youndie.glasstint.test.probe").observe {}
    }

    private companion object {
        const val NO_NOTIFYD =
            "notify registration refused: the tests run without notifyd (a standalone simulator " +
                "spawn); glass-tint/build.gradle.kts runs them on a booted simulator"
    }
}
