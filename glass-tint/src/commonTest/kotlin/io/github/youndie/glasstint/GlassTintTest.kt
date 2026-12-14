package io.github.youndie.glasstint

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class GlassTintTest {
    @Test
    fun rounds_to_twentieths_like_uikit() {
        assertEquals(0.85f, quantizeLikeUIKit(0.83))
        assertEquals(0.35f, quantizeLikeUIKit(0.33))
        assertEquals(0.0f, quantizeLikeUIKit(0.0))
        assertEquals(1.0f, quantizeLikeUIKit(1.0))
    }

    @Test
    fun rounds_ties_away_from_zero_not_to_even() {
        // 0.125 * 20 = 2.5: half-to-even would give 2 (0.1), UIKit's frinta gives 3 (0.15).
        assertEquals(0.15f, quantizeLikeUIKit(0.125))
        // 0.175 * 20 = 3.5: both give 4; the case above is the one that tells them apart.
        assertEquals(0.2f, quantizeLikeUIKit(0.175))
    }

    @Test
    fun equality_is_by_value() {
        assertEquals(GlassTint(0.5f, isExplicit = false), GlassTint(0.5f, isExplicit = false))
        assertNotEquals(GlassTint(0.5f, isExplicit = false), GlassTint(0.5f, isExplicit = true))
    }
}
