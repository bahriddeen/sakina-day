package uz.sakina.ui.components

import androidx.compose.ui.graphics.Path

/** A monotone cubic through (i·[stepX], ys[i]): smooth, but never overshooting a peak or dipping below a trough. */
fun smoothPath(stepX: Float, ys: List<Float>): Path {
    val n = ys.size
    val slopes = FloatArray(n - 1) { (ys[it + 1] - ys[it]) / stepX }
    val tangents = FloatArray(n) { i ->
        when (i) {
            0 -> slopes[0]
            n - 1 -> slopes[n - 2]
            else -> if (slopes[i - 1] * slopes[i] <= 0f) 0f else (slopes[i - 1] + slopes[i]) / 2
        }
    }
    for (i in 0 until n - 1) {
        if (slopes[i] == 0f) { tangents[i] = 0f; tangents[i + 1] = 0f; continue }
        val a = tangents[i] / slopes[i]
        val b = tangents[i + 1] / slopes[i]
        val h = a * a + b * b
        if (h > 9f) { val t = 3f / kotlin.math.sqrt(h); tangents[i] = t * a * slopes[i]; tangents[i + 1] = t * b * slopes[i] }
    }
    return Path().apply {
        moveTo(0f, ys[0])
        for (i in 0 until n - 1) {
            val x0 = i * stepX
            val x1 = x0 + stepX
            cubicTo(x0 + stepX / 3, ys[i] + tangents[i] * stepX / 3, x1 - stepX / 3, ys[i + 1] - tangents[i + 1] * stepX / 3, x1, ys[i + 1])
        }
    }
}
