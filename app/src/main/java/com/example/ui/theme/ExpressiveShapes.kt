package com.example.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object ExpressiveMotion {
    fun <T> spatialSpring() = spring<T>(
        dampingRatio = 0.62f,
        stiffness = 380f
    )

    fun <T> bouncySpring() = spring<T>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> effectsSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )
}

/**
 * M3 Expressive Cookie / Scallop organic polygon shape with smooth sinusoidal lobes.
 */
class ScallopShape(
    private val lobes: Int = 8,
    private val depthFraction: Float = 0.085f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = min(cx, cy)
        val innerFactor = 1f - depthFraction
        val path = Path()
        val steps = lobes * 12

        for (i in 0..steps) {
            val theta = (2.0 * PI * i) / steps
            val wave = (cos(lobes * theta) + 1.0) / 2.0
            val r = baseRadius * (innerFactor + depthFraction * wave.toFloat())
            val x = cx + r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * M3 Expressive 4-petal Clover shape for hero icons and health score containers.
 */
class CloverShape(
    private val depthFraction: Float = 0.14f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = min(cx, cy)
        val innerFactor = 1f - depthFraction
        val path = Path()
        val steps = 72

        for (i in 0..steps) {
            val theta = (2.0 * PI * i) / steps
            val wave = (cos(4.0 * theta - PI) + 1.0) / 2.0
            val r = baseRadius * (innerFactor + depthFraction * wave.toFloat())
            val x = cx + r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

fun expressiveAsymmetricShape(
    big: Dp = 28.dp,
    small: Dp = 12.dp
) = RoundedCornerShape(
    topStart = big,
    topEnd = small,
    bottomStart = small,
    bottomEnd = big
)
