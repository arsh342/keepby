package com.arsh.keepby.ads

import org.junit.Assert.*
import org.junit.Test

class BannerBoundsTest {
    @Test fun onlyFullyExposedSlotsClearBothOverlays() {
        fun fits(y: Float) = bannerFits(y, 120, 720, 40f, 160f)
        assertFalse(fits(39f))
        assertTrue(fits(40f))
        assertTrue(fits(440f))
        assertFalse(fits(441f))
        assertFalse(bannerFits(40f, 120, 300, 40f, 160f))
    }
}
