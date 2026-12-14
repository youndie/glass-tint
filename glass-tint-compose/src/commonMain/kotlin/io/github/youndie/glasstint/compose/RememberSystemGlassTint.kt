package io.github.youndie.glasstint.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import io.github.youndie.glasstint.GlassTint
import io.github.youndie.glasstint.SystemGlassTint

/**
 * The system's Liquid Glass tint as Compose state: it recomposes the caller when the user moves the
 * slider in Settings, without a restart.
 *
 * `null` where the platform has no such setting — every platform but iOS 27 and later.
 */
@Composable
public fun rememberSystemGlassTint(): State<GlassTint?> = SystemGlassTint.tint.collectAsState()
