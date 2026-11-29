package com.example.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Provides the overlay height of the bottom NavigationBar on compact screens so top-level
 * scrollable screens and FABs pad smoothly without resizing the NavHost during transitions.
 */
val LocalBottomNavInset = compositionLocalOf { 0.dp }

/**
 * Official Material Design 3 Motion Easings & Flicker-Free Transition Patterns:
 * - Overlapping cross-fades (zero dead-alpha gap between exiting and entering screens)
 * - Directional NavHost transitions using AnimatedContentTransitionScope + Predictive Back
 * - Draw-phase deferred spring settles (never hides elements at alpha=0f during screen entry)
 */
object M3Transitions {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    // --- Top-level Tab Transitions (Directional Spatial Glide + Overlapping Crossfade) ---

    fun AnimatedContentTransitionScope<NavBackStackEntry>.tabEnter(forward: Boolean): EnterTransition {
        val dir = if (forward) {
            AnimatedContentTransitionScope.SlideDirection.Start
        } else {
            AnimatedContentTransitionScope.SlideDirection.End
        }
        return slideIntoContainer(
            towards = dir,
            animationSpec = tween(durationMillis = 280, easing = EmphasizedDecelerate),
            initialOffset = { (it * 0.10f).toInt() }
        ) + scaleIn(
            initialScale = 0.97f,
            animationSpec = tween(durationMillis = 280, easing = EmphasizedDecelerate)
        ) + fadeIn(
            animationSpec = tween(durationMillis = 220, easing = EmphasizedDecelerate)
        )
    }

    fun AnimatedContentTransitionScope<NavBackStackEntry>.tabExit(forward: Boolean): ExitTransition {
        val dir = if (forward) {
            AnimatedContentTransitionScope.SlideDirection.Start
        } else {
            AnimatedContentTransitionScope.SlideDirection.End
        }
        return slideOutOfContainer(
            towards = dir,
            animationSpec = tween(durationMillis = 240, easing = StandardEasing),
            targetOffset = { (it * 0.08f).toInt() }
        ) + fadeOut(
            animationSpec = tween(durationMillis = 190, easing = StandardEasing)
        )
    }

    // --- Hierarchical Parent -> Detail Transitions (Parallax Depth + Predictive Back) ---

    fun AnimatedContentTransitionScope<NavBackStackEntry>.detailEnter(): EnterTransition =
        slideIntoContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Start,
            animationSpec = tween(durationMillis = 340, easing = EmphasizedDecelerate),
            initialOffset = { (it * 0.28f).toInt() }
        ) + scaleIn(
            initialScale = 0.94f,
            animationSpec = tween(durationMillis = 340, easing = EmphasizedDecelerate)
        ) + fadeIn(
            animationSpec = tween(durationMillis = 220, easing = EmphasizedDecelerate)
        )

    fun AnimatedContentTransitionScope<NavBackStackEntry>.detailParentExit(): ExitTransition =
        slideOutOfContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Start,
            animationSpec = tween(durationMillis = 340, easing = EmphasizedDecelerate),
            targetOffset = { (it * 0.08f).toInt() }
        ) + scaleOut(
            targetScale = 0.95f,
            animationSpec = tween(durationMillis = 340, easing = EmphasizedDecelerate)
        ) + fadeOut(
            animationSpec = tween(durationMillis = 260, easing = StandardEasing)
        )

    fun AnimatedContentTransitionScope<NavBackStackEntry>.detailParentPopEnter(): EnterTransition =
        slideIntoContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.End,
            animationSpec = tween(durationMillis = 320, easing = EmphasizedDecelerate),
            initialOffset = { (it * 0.08f).toInt() }
        ) + scaleIn(
            initialScale = 0.95f,
            animationSpec = tween(durationMillis = 320, easing = EmphasizedDecelerate)
        ) + fadeIn(
            animationSpec = tween(durationMillis = 220, easing = EmphasizedDecelerate)
        )

    fun AnimatedContentTransitionScope<NavBackStackEntry>.detailPopExit(): ExitTransition =
        slideOutOfContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.End,
            animationSpec = tween(durationMillis = 300, easing = EmphasizedDecelerate),
            targetOffset = { (it * 0.24f).toInt() }
        ) + scaleOut(
            targetScale = 0.90f,
            transformOrigin = TransformOrigin(0.5f, 0.5f),
            animationSpec = tween(durationMillis = 300, easing = EmphasizedDecelerate)
        ) + fadeOut(
            animationSpec = tween(durationMillis = 240, easing = EmphasizedAccelerate)
        )

    // --- Modal Sheet-style Editor Transitions (Vertical Rise & Drop) ---

    fun AnimatedContentTransitionScope<NavBackStackEntry>.modalEnter(): EnterTransition =
        slideIntoContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Up,
            animationSpec = tween(durationMillis = 340, easing = EmphasizedDecelerate),
            initialOffset = { (it * 0.20f).toInt() }
        ) + scaleIn(
            initialScale = 0.96f,
            animationSpec = tween(durationMillis = 340, easing = EmphasizedDecelerate)
        ) + fadeIn(
            animationSpec = tween(durationMillis = 210, easing = EmphasizedDecelerate)
        )

    fun AnimatedContentTransitionScope<NavBackStackEntry>.modalPopExit(): ExitTransition =
        slideOutOfContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Down,
            animationSpec = tween(durationMillis = 300, easing = EmphasizedAccelerate),
            targetOffset = { (it * 0.22f).toInt() }
        ) + scaleOut(
            targetScale = 0.96f,
            animationSpec = tween(durationMillis = 300, easing = EmphasizedAccelerate)
        ) + fadeOut(
            animationSpec = tween(durationMillis = 220, easing = EmphasizedAccelerate)
        )

    // --- AnimatedContent Helpers (Overlapping, zero blink) ---

    fun fadeThroughEnter(): EnterTransition =
        fadeIn(
            animationSpec = tween(durationMillis = 220, easing = EmphasizedDecelerate)
        ) + scaleIn(
            initialScale = 0.96f,
            animationSpec = tween(durationMillis = 240, easing = EmphasizedDecelerate)
        )

    fun fadeThroughExit(): ExitTransition =
        fadeOut(
            animationSpec = tween(durationMillis = 180, easing = StandardEasing)
        )

    fun fadeThroughTransform(): ContentTransform =
        ContentTransform(
            targetContentEnter = fadeThroughEnter(),
            initialContentExit = fadeThroughExit(),
            sizeTransform = SizeTransform(clip = false)
        )

    fun sharedAxisXEnter(forward: Boolean = true): EnterTransition =
        slideInHorizontally(
            animationSpec = tween(durationMillis = 280, easing = EmphasizedDecelerate)
        ) { fullWidth -> if (forward) (fullWidth * 0.16f).toInt() else -(fullWidth * 0.16f).toInt() } +
            fadeIn(animationSpec = tween(durationMillis = 210, easing = StandardEasing))

    fun sharedAxisXExit(forward: Boolean = true): ExitTransition =
        slideOutHorizontally(
            animationSpec = tween(durationMillis = 240, easing = EmphasizedAccelerate)
        ) { fullWidth -> if (forward) -(fullWidth * 0.12f).toInt() else (fullWidth * 0.12f).toInt() } +
            fadeOut(animationSpec = tween(durationMillis = 180, easing = StandardEasing))

    fun sharedAxisXTransform(forward: Boolean = true): ContentTransform =
        ContentTransform(
            targetContentEnter = sharedAxisXEnter(forward),
            initialContentExit = sharedAxisXExit(forward),
            sizeTransform = SizeTransform(clip = false)
        )

    fun sharedAxisYEnter(forward: Boolean = true): EnterTransition =
        slideInVertically(
            animationSpec = tween(durationMillis = 280, easing = EmphasizedDecelerate)
        ) { height -> if (forward) (height * 0.14f).toInt() else -(height * 0.14f).toInt() } +
            fadeIn(animationSpec = tween(durationMillis = 210, easing = StandardEasing))

    fun sharedAxisYExit(forward: Boolean = true): ExitTransition =
        slideOutVertically(
            animationSpec = tween(durationMillis = 240, easing = EmphasizedAccelerate)
        ) { height -> if (forward) -(height * 0.10f).toInt() else (height * 0.10f).toInt() } +
            fadeOut(animationSpec = tween(durationMillis = 180, easing = StandardEasing))

    fun sharedAxisYTransform(forward: Boolean = true): ContentTransform =
        ContentTransform(
            targetContentEnter = sharedAxisYEnter(forward),
            initialContentExit = sharedAxisYExit(forward),
            sizeTransform = SizeTransform(clip = false)
        )

    fun sharedAxisZEnter(forward: Boolean = true): EnterTransition =
        scaleIn(
            initialScale = if (forward) 0.93f else 1.05f,
            animationSpec = tween(durationMillis = 280, easing = EmphasizedDecelerate)
        ) + fadeIn(
            animationSpec = tween(durationMillis = 210, easing = StandardEasing)
        )

    fun sharedAxisZExit(forward: Boolean = true): ExitTransition =
        scaleOut(
            targetScale = if (forward) 1.04f else 0.94f,
            animationSpec = tween(durationMillis = 240, easing = EmphasizedAccelerate)
        ) + fadeOut(
            animationSpec = tween(durationMillis = 180, easing = StandardEasing)
        )

    fun simpleFadeTransform(): ContentTransform =
        (fadeIn(tween(180, easing = EmphasizedDecelerate)) + scaleIn(initialScale = 0.96f, animationSpec = tween(180))) togetherWith
            fadeOut(tween(140, easing = EmphasizedAccelerate))
}

/**
 * Tactile spring squish on press for cards, chips, and interactive containers.
 */
fun Modifier.bouncyPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = ExpressiveMotion.bouncySpring(),
        label = "bouncyPressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Draw-phase deferred spring settle for sections & hero cards.
 * Starts visible (alpha 0.92f) so screen transitions never flash blank frames,
 * while giving cards a lively upward spring settle.
 */
fun Modifier.staggeredEntrance(
    index: Int,
    delayStepMs: Int = 22
): Modifier = composed {
    val offsetY = remember { Animatable(18f) }
    val scale = remember { Animatable(0.985f) }
    LaunchedEffect(Unit) {
        if (index > 0) {
            delay((index.coerceAtMost(6) * delayStepMs).toLong())
        }
        launch { offsetY.animateTo(0f, ExpressiveMotion.spatialSpring()) }
        launch { scale.animateTo(1f, ExpressiveMotion.spatialSpring()) }
    }
    this.graphicsLayer {
        translationY = offsetY.value
        scaleX = scale.value
        scaleY = scale.value
    }
}
