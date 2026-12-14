package io.github.youndie.glasstint

import kotlin.test.Test
import kotlin.test.assertEquals

class SystemGlassTintTest {
    @Test
    fun flow_starts_at_the_current_value() {
        assertEquals(SystemGlassTint.current(), SystemGlassTint.tint.value)
        assertEquals(SystemGlassTint.isSupported, SystemGlassTint.current() != null)
    }
}
