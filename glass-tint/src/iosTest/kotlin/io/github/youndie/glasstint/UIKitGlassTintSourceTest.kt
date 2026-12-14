package io.github.youndie.glasstint

import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointed
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.interpretCPointer
import kotlinx.cinterop.interpretObjCPointerOrNull
import kotlinx.cinterop.invoke
import kotlinx.cinterop.objcPtr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toCPointer
import platform.Foundation.NSDate
import platform.Foundation.NSNumber
import platform.Foundation.NSRunLoop
import platform.Foundation.NSUserDefaults
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.numberWithDouble
import platform.Foundation.runUntilDate
import platform.darwin.notify_post
import platform.posix.dlsym
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalForeignApi::class)
class UIKitGlassTintSourceTest {
    // A suite and a notification of the test's own: the unit tests never touch UIKit's setting.
    private val suite = "io.github.youndie.glasstint.test"
    private val notification = "io.github.youndie.glasstint.test.changed"
    private val defaults = NSUserDefaults(suiteName = suite)
    private val source = UIKitGlassTintSource(defaults, TINT_KEY, notification)

    @AfterTest
    fun clear() {
        defaults.removeObjectForKey(TINT_KEY)
    }

    @Test
    fun absent_key_is_the_default_and_not_explicit() {
        defaults.removeObjectForKey(TINT_KEY)
        assertEquals(GlassTint(GlassTint.DEFAULT_AMOUNT, isExplicit = false), source.read())
    }

    @Test
    fun stored_value_is_rounded_like_uikit_and_explicit() {
        defaults.setObject(NSNumber.numberWithDouble(0.83), TINT_KEY)
        assertEquals(GlassTint(0.85f, isExplicit = true), source.read())
        defaults.setObject(NSNumber.numberWithDouble(0.0), TINT_KEY)
        assertEquals(GlassTint(0f, isExplicit = true), source.read())
    }

    @Test
    fun out_of_range_values_are_clamped() {
        defaults.setObject(NSNumber.numberWithDouble(1.7), TINT_KEY)
        assertEquals(1f, source.read().amount)
    }

    @Test
    fun observer_runs_on_the_notification() {
        var calls = 0
        assertTrue(source.observe { calls++ }, NO_NOTIFYD)
        val _ = notify_post(notification)
        assertTrue(pumpUntil { calls > 0 }, "the observer never ran")
    }

    /**
     * The canary for the day Apple moves the setting: on an iOS 27 simulator, write the slider the
     * way Settings does — UIKit's own `UIViewGlassSetTintAmount`, which writes the defaults and posts
     * the notification — and require [SystemGlassTint] and UIKit's own getter to agree. Restores the
     * value it found.
     */
    @Test
    fun agrees_with_uikit_on_the_real_setting() {
        if (!SystemGlassTint.isSupported) return // older runtime: nothing to agree with
        val setter = symbol("UIViewGlassSetTintAmount")
        val getter = symbol("UIViewGlassGetTintAmount")
        assertNotNull(setter, "UIKit no longer exports UIViewGlassSetTintAmount: the setting may have moved")
        assertNotNull(getter, "UIKit no longer exports UIViewGlassGetTintAmount: the setting may have moved")
        val set = setter.reinterpret<CFunction<(COpaquePointer?) -> Unit>>()
        val get = getter.reinterpret<CFunction<() -> COpaquePointer?>>()

        assertTrue(source.observe {}, NO_NOTIFYD)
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

    private companion object {
        const val NO_NOTIFYD =
            "notify registration refused: the tests run without notifyd (a standalone simulator " +
                "spawn); glass-tint/build.gradle.kts runs them on a booted simulator"
    }

    private fun symbol(name: String): COpaquePointer? = dlsym((-2L).toCPointer<CPointed>(), name)

    private fun pumpUntil(condition: () -> Boolean): Boolean {
        repeat(100) {
            if (condition()) return true
            NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(0.02))
        }
        return condition()
    }
}
