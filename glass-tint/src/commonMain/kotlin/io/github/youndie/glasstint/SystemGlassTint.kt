package io.github.youndie.glasstint

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The system's Liquid Glass tint, read the way UIKit reads it.
 *
 * iOS 27 has a slider and iOS 26.1 to 26.x a Clear / Tinted switch; [GlassTint] says how each maps
 * onto one scale. Everywhere else — iOS 26.0 and earlier, Android, the JVM, the browser —
 * [isSupported] is false and every value is `null`, so a caller in common code needs no platform
 * check of its own.
 *
 * Apple publishes no API for this preference. The value comes from where UIKit itself stores it, so
 * a future iOS may move it — iOS 27 already did, from the switch to the slider. The library then
 * reports the default, not explicit, rather than failing.
 */
public object SystemGlassTint {
    private val source: GlassTintSource? = platformGlassTintSource()

    /** Whether this platform has the setting at all. */
    public val isSupported: Boolean get() = source != null

    /** The preference now, or `null` where [isSupported] is false. */
    public fun current(): GlassTint? = source?.read()

    /**
     * The preference, kept current while the process lives: it changes when the user moves the
     * slider, without a restart. `null` where [isSupported] is false.
     *
     * Listening starts on first access and is never stopped; it costs one notification
     * registration per process.
     */
    public val tint: StateFlow<GlassTint?> by lazy {
        val state = MutableStateFlow(current())
        val _ = source?.observe { state.value = current() }
        state.asStateFlow()
    }
}

/** One platform's way to read the preference and to hear that it changed. */
internal interface GlassTintSource {
    fun read(): GlassTint

    /**
     * [onChange] runs on the platform's main thread after every change, for the life of the
     * process. Returns false when the platform refused the registration: the value is then read
     * once and never updated.
     */
    fun observe(onChange: () -> Unit): Boolean
}

/** `null` where the platform has no such setting. */
internal expect fun platformGlassTintSource(): GlassTintSource?

/**
 * UIKit's rounding: the nearest 1/20, ties away from zero (`frinta(v * 20) / 20`) — not Kotlin's
 * `round`, which rounds ties to even.
 */
internal fun quantizeLikeUIKit(value: Double): Float {
    val scaled = value * 20.0
    val away = if (scaled >= 0) kotlin.math.floor(scaled + 0.5) else kotlin.math.ceil(scaled - 0.5)
    return (away / 20.0).toFloat()
}
