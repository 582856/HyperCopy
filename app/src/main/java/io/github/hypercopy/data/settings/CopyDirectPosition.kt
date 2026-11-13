package io.github.hypercopy.data.settings

import io.github.hypercopy.Config
import kotlin.math.roundToInt

data class CopyDirectPosition(
    val enabled: Boolean = false,
    val leftRatio: Float = Config.DEFAULT_COPY_DIRECT_POSITION,
    val rightRatio: Float = Config.DEFAULT_COPY_DIRECT_POSITION,
) {
    fun normalized() = copy(leftRatio = normalize(leftRatio), rightRatio = normalize(rightRatio))

    companion object {
        @JvmStatic
        fun normalize(ratio: Float): Float =
            if (ratio.isFinite()) ratio.coerceIn(0f, 1f) else Config.DEFAULT_COPY_DIRECT_POSITION

        @JvmStatic
        fun top(availableHeight: Int, bubbleHeight: Int, ratio: Float): Int =
            ((availableHeight - bubbleHeight).coerceAtLeast(0) * normalize(ratio)).roundToInt()

        fun ratio(availableHeight: Int, bubbleHeight: Int, top: Float): Float {
            val range = (availableHeight - bubbleHeight).coerceAtLeast(0)
            return if (range == 0) 0f else normalize(top / range)
        }
    }
}
