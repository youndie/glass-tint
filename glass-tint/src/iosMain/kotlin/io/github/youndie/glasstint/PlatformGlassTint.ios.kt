package io.github.youndie.glasstint

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.cValue
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.ptr
import platform.Foundation.NSNumber
import platform.Foundation.NSOperatingSystemVersion
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSUserDefaults
import platform.darwin.NOTIFY_STATUS_OK
import platform.darwin.dispatch_get_main_queue
import platform.darwin.notify_register_dispatch

/** UIKit's own defaults suite; it is readable from the app's sandbox. */
internal const val UIKIT_SUITE: String = "com.apple.UIKit"

/** iOS 27: the slider, a number from 0 to 1, absent until the slider is moved. */
internal const val TINT_KEY: String = "UIViewGlassTintAmount"

/** iOS 27: the Darwin notification UIKit's setter posts after every write, and UIKit drops its cache on. */
internal const val TINT_CHANGED: String = "UIViewGlassTintAmountUpdateNotification"

/** iOS 26: the Clear / Tinted switch, an integer; [LEGIBILITY_TINTED] is Tinted, anything else draws as Clear. */
internal const val LEGIBILITY_KEY: String = "UIViewGlassLegibilitySetting"

/** iOS 26: the Darwin notification UIKit's setter posts after every write of [LEGIBILITY_KEY]. */
internal const val LEGIBILITY_CHANGED: String = "UIViewGlassLegibilityUpdateNotification"

internal const val LEGIBILITY_TINTED: Long = 1

/**
 * The first iOS with the Clear / Tinted switch. UIKitCore 26.0 has neither its key nor its functions
 * (checked); 26.5 has both. The switch shipped in Settings with 26.1; that 26.1 already keeps it
 * under the same key is assumed from 26.5, not checked.
 */
internal const val LEGIBILITY_SINCE_MINOR: Long = 1

internal actual fun platformGlassTintSource(): GlassTintSource? {
    val defaults = NSUserDefaults(suiteName = UIKIT_SUITE)
    return when {
        isAtLeastIos(27, 0) -> UIKitGlassTintSource(defaults, TINT_KEY, TINT_CHANGED)
        isAtLeastIos(26, LEGIBILITY_SINCE_MINOR) -> UIKitLegibilitySource(defaults, LEGIBILITY_KEY, LEGIBILITY_CHANGED)
        else -> null
    }
}

/**
 * iOS 27. Reads the slider exactly as UIKit's private `UIViewGlassGetTintAmount()` does: the number
 * under [key] in [defaults], rounded to 1/20, [GlassTint.DEFAULT_AMOUNT] when absent.
 *
 * The suite, key and notification are parameters only so that tests can use their own.
 */
internal class UIKitGlassTintSource(
    private val defaults: NSUserDefaults,
    private val key: String,
    notification: String,
) : DarwinNotifiedSource(notification) {
    override fun read(): GlassTint {
        val stored =
            (defaults.objectForKey(key) as? NSNumber)?.doubleValue
                ?: return GlassTint(GlassTint.DEFAULT_AMOUNT, isExplicit = false)
        return GlassTint(quantizeLikeUIKit(stored).coerceIn(0f, 1f), isExplicit = true)
    }
}

/**
 * iOS 26.1 to 26.x. Reads the Clear / Tinted switch as UIKit's private
 * `UIViewGlassGetLegibilitySetting()` does — the integer under [key], 0 when absent — and maps it onto
 * the iOS 27 scale's two ends: Tinted is 1, anything else is 0, which is how UIKit draws it.
 */
internal class UIKitLegibilitySource(
    private val defaults: NSUserDefaults,
    private val key: String,
    notification: String,
) : DarwinNotifiedSource(notification) {
    override fun read(): GlassTint {
        val stored =
            (defaults.objectForKey(key) as? NSNumber)?.longLongValue
                ?: return GlassTint(0f, isExplicit = false)
        return GlassTint(if (stored == LEGIBILITY_TINTED) 1f else 0f, isExplicit = true)
    }
}

/** Re-reads on a Darwin notification, which UIKit's setters post after every write. */
@OptIn(ExperimentalForeignApi::class)
internal abstract class DarwinNotifiedSource(
    private val notification: String,
) : GlassTintSource {
    override fun observe(onChange: () -> Unit): Boolean {
        // The token is never released: the registration lives as long as the process.
        val token = nativeHeap.alloc<IntVar>()
        val status = notify_register_dispatch(notification, token.ptr, dispatch_get_main_queue()) { _ -> onChange() }
        // Not OK where there is no notifyd to register with — a process spawned outside the
        // device's launchd, such as a standalone simulator test run.
        return status == NOTIFY_STATUS_OK.toUInt()
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun isAtLeastIos(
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
