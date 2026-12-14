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

/** The key UIKit stores the slider under: a number from 0 to 1, absent until the slider is moved. */
internal const val TINT_KEY: String = "UIViewGlassTintAmount"

/** The Darwin notification UIKit's setter posts after every write, and UIKit drops its cache on. */
internal const val TINT_CHANGED: String = "UIViewGlassTintAmountUpdateNotification"

internal actual fun platformGlassTintSource(): GlassTintSource? =
    if (isAtLeastIos27()) {
        UIKitGlassTintSource(NSUserDefaults(suiteName = UIKIT_SUITE), TINT_KEY, TINT_CHANGED)
    } else {
        null
    }

/**
 * Reads the slider exactly as UIKit's private `UIViewGlassGetTintAmount()` does on iOS 27: the
 * number under [key] in [defaults], rounded to 1/20, [GlassTint.DEFAULT_AMOUNT] when absent; and
 * re-reads on the Darwin notification [notification], which UIKit's setter posts.
 *
 * The suite, key and notification are parameters only so that tests can use their own.
 */
@OptIn(ExperimentalForeignApi::class)
internal class UIKitGlassTintSource(
    private val defaults: NSUserDefaults,
    private val key: String,
    private val notification: String,
) : GlassTintSource {
    override fun read(): GlassTint {
        val stored =
            (defaults.objectForKey(key) as? NSNumber)?.doubleValue
                ?: return GlassTint(GlassTint.DEFAULT_AMOUNT, isExplicit = false)
        return GlassTint(quantizeLikeUIKit(stored).coerceIn(0f, 1f), isExplicit = true)
    }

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
private fun isAtLeastIos27(): Boolean =
    NSProcessInfo.processInfo.isOperatingSystemAtLeastVersion(
        cValue<NSOperatingSystemVersion> {
            majorVersion = 27
            minorVersion = 0
            patchVersion = 0
        },
    )
