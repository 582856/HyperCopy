package io.github.hypercopy.data.settings

import io.github.hypercopy.Config
import org.junit.Assert.assertEquals
import org.junit.Test

class CopyDirectPositionTest {
    @Test fun positionsStayInsideAvailableBounds() {
        assertEquals(0, CopyDirectPosition.top(1000, 50, -1f))
        assertEquals(950, CopyDirectPosition.top(1000, 50, 2f))
        assertEquals(475, CopyDirectPosition.top(1000, 50, 0.5f))
    }

    @Test fun smallOrUnmeasuredContainersDoNotProduceNegativeOffsets() {
        assertEquals(0, CopyDirectPosition.top(30, 50, 1f))
        assertEquals(0, CopyDirectPosition.top(0, 50, 0.5f))
        assertEquals(0f, CopyDirectPosition.ratio(30, 50, 20f), 0f)
    }

    @Test fun previewAndRuntimeUseTheSameCoordinates() {
        for (height in listOf(800, 1600, 2400)) {
            for (ratio in listOf(0f, 0.2f, 0.75f, 1f)) {
                val top = CopyDirectPosition.top(height, 44, ratio)
                assertEquals(ratio, CopyDirectPosition.ratio(height, 44, top.toFloat()), 0.001f)
            }
        }
    }

    @Test fun leftAndRightHeightsRemainIndependentWhenDisabled() {
        val saved = CopyDirectPosition(true, 0.2f, 0.8f)
        assertEquals(saved, saved.copy(enabled = false).copy(enabled = true))
        assertEquals(190, CopyDirectPosition.top(1000, 50, saved.leftRatio))
        assertEquals(760, CopyDirectPosition.top(1000, 50, saved.rightRatio))
    }

    @Test fun invalidValuesHaveSafeDefaults() {
        val saved = CopyDirectPosition(true, Float.NaN, Float.POSITIVE_INFINITY).normalized()
        assertEquals(Config.DEFAULT_COPY_DIRECT_POSITION, saved.leftRatio, 0f)
        assertEquals(Config.DEFAULT_COPY_DIRECT_POSITION, saved.rightRatio, 0f)
    }

    @Test fun repeatedLayoutDoesNotAccumulateOffset() {
        repeat(100) { assertEquals(713, CopyDirectPosition.top(1000, 50, 0.75f)) }
    }
}
