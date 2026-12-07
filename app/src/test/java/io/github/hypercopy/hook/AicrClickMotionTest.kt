package io.github.hypercopy.hook

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AicrClickMotionTest {
    private enum class Motion { CLICK, LONG_CLICK, SWIPE, DOWN }

    @Test
    fun acceptsLegacyStringAndUpdatedEnum() {
        assertTrue(AicrBubbleTargets.isClickMotion("click"))
        assertTrue(AicrBubbleTargets.isClickMotion(Motion.CLICK))
    }

    @Test
    fun ignoresOtherEventsAndUnknownValues() {
        listOf(null, "CLICK", "long_click", "swipe", "down", 0,
            Motion.LONG_CLICK, Motion.SWIPE, Motion.DOWN).forEach {
            assertFalse("motion=$it", AicrBubbleTargets.isClickMotion(it))
        }
    }
}
