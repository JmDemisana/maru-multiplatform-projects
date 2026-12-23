package io.maru.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.maru.launcher.core.StartAnimationStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Official Microsoft Windows 10 Fluent Design easing curves:
 * Crisp instant velocity with smooth exponential deceleration and zero rubbery bounce.
 */
val FluentDecelerate = CubicBezierEasing(0.1f, 0.9f, 0.2f, 1.0f)
val FluentAccelerate = CubicBezierEasing(0.7f, 0.0f, 1.0f, 0.5f)

/**
 * Rich Windows 10 Fluent Design tile surface:
 * - Authentic Windows 10 Mobile Turnstile fly-left swivel around left screen hinge
 * - Zero-delay app launch (fires onTap immediately at 0ms while tiles fly left in parallel!)
 * - Safe recovery so tiles never remain hidden if a target app is missing
 * - Dual-layer Fluent Acrylic glass edge highlight (top/left specular catch + bottom/right depth)
 * - Radial Fluent Reveal touch spotlight + crisp 3D pointer-down tilt
 */
@Composable
fun FluentTileSurface(
    modifier: Modifier = Modifier,
    tileId: String = "",
    rowIndex: Int = 0,
    cornerRadiusDp: Float = 0f,
    scrimAlpha: Float = 0.08f,
    showRevealBorder: Boolean = true,
    customTint: Color? = null,
    animationStyle: StartAnimationStyle = StartAnimationStyle.TURNSTILE,
    resumeGeneration: Int = 0,
    launchSignal: Pair<Int, String> = 0 to "",
    onTap: (android.graphics.Rect?) -> Unit,
    onLongPress: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    var touchOffset by remember { mutableStateOf(Offset.Unspecified) }
    var tileSize by remember { mutableStateOf(IntSize.Zero) }
    var windowBounds by remember { mutableStateOf<android.graphics.Rect?>(null) }

    val transRotY = remember { Animatable(0f) }
    val transScale = remember { Animatable(1f) }
    val transAlpha = remember { Animatable(1f) }
    val transOffsetX = remember { Animatable(0f) }

    // 1. Returning to Start: Windows 10 Mobile Turnstile Fly-In from Left Hinge
    LaunchedEffect(resumeGeneration) {
        if (resumeGeneration > 0) {
            val staggerMs = (rowIndex.coerceIn(0, 10)) * 22L
            if (animationStyle == StartAnimationStyle.TURNSTILE) {
                transRotY.snapTo(74f)
                transScale.snapTo(1f)
                transAlpha.snapTo(0f)
                transOffsetX.snapTo(64f)
                if (staggerMs > 0) delay(staggerMs)
                launch { transRotY.animateTo(0f, tween(320, easing = FluentDecelerate)) }
                launch { transOffsetX.animateTo(0f, tween(320, easing = FluentDecelerate)) }
                launch { transAlpha.animateTo(1f, tween(210, easing = FluentDecelerate)) }
            } else {
                transRotY.snapTo(0f)
                transScale.snapTo(0.88f)
                transAlpha.snapTo(0f)
                transOffsetX.snapTo(0f)
                if (staggerMs > 0) delay(staggerMs / 2)
                launch { transScale.animateTo(1f, tween(260, easing = FluentDecelerate)) }
                launch { transAlpha.animateTo(1f, tween(200, easing = FluentDecelerate)) }
            }
        }
    }

    // 2. Launching an App: Simultaneous non-blocking Turnstile Fly-Left while app opens at 0ms!
    LaunchedEffect(launchSignal.first) {
        if (launchSignal.first > 0) {
            val isTappedTile = launchSignal.second == tileId
            val delayMs = if (isTappedTile) 45L else (rowIndex.coerceIn(0, 8)) * 12L
            if (delayMs > 0) delay(delayMs)
            if (animationStyle == StartAnimationStyle.TURNSTILE) {
                launch { transRotY.animateTo(-72f, tween(190, easing = FluentAccelerate)) }
                launch { transOffsetX.animateTo(-95f, tween(190, easing = FluentAccelerate)) }
                launch { transAlpha.animateTo(0f, tween(165, easing = FluentAccelerate)) }
            } else {
                launch {
                    transScale.animateTo(
                        if (isTappedTile) 1.07f else 0.90f,
                        tween(170, easing = FluentAccelerate)
                    )
                }
                launch { transAlpha.animateTo(0f, tween(150, easing = FluentAccelerate)) }
            }
            // Safety recovery if Activity never paused (e.g. uninstalled app or non-launching tap)
            delay(550)
            if (transAlpha.value < 0.5f) {
                transRotY.snapTo(0f)
                transOffsetX.snapTo(0f)
                transScale.snapTo(1f)
                transAlpha.animateTo(1f, tween(180, easing = FluentDecelerate))
            }
        }
    }

    // Crisp Windows 10 pointer-down 3D tilt (fast 80ms ease-out, zero bounce)
    val (targetRotX, targetRotY, targetScale) = if (pressed && tileSize.width > 0 && tileSize.height > 0 && touchOffset != Offset.Unspecified) {
        val nx = ((touchOffset.x / tileSize.width) - 0.5f) * 2f
        val ny = ((touchOffset.y / tileSize.height) - 0.5f) * 2f
        Triple(-ny * 5.5f, nx * 5.5f, 0.968f)
    } else {
        Triple(0f, 0f, 1f)
    }

    val pressRotX by animateFloatAsState(
        targetValue = targetRotX,
        animationSpec = tween(durationMillis = if (pressed) 75 else 155, easing = FluentDecelerate),
        label = "tiltX"
    )
    val pressRotY by animateFloatAsState(
        targetValue = targetRotY,
        animationSpec = tween(durationMillis = if (pressed) 75 else 155, easing = FluentDecelerate),
        label = "tiltY"
    )
    val pressScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = if (pressed) 75 else 155, easing = FluentDecelerate),
        label = "scale"
    )
    val revealAlpha by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(if (pressed) 60 else 180, easing = FluentDecelerate),
        label = "reveal"
    )

    val shape = RoundedCornerShape(cornerRadiusDp.dp)
    val isTurnstiling = kotlin.math.abs(transRotY.value) > 0.2f

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                tileSize = coords.size
                val b = coords.boundsInWindow()
                windowBounds = android.graphics.Rect(
                    b.left.toInt(),
                    b.top.toInt(),
                    b.right.toInt(),
                    b.bottom.toInt()
                )
            }
            .graphicsLayer {
                transformOrigin = if (isTurnstiling) {
                    TransformOrigin(0f, 0.5f) // Left-edge door hinge for authentic Windows Turnstile!
                } else {
                    TransformOrigin.Center
                }
                translationX = transOffsetX.value
                scaleX = pressScale * transScale.value
                scaleY = pressScale * transScale.value
                rotationX = pressRotX
                rotationY = pressRotY + transRotY.value
                alpha = transAlpha.value
                cameraDistance = 16f * density
            }
            .clip(shape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        touchOffset = offset
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = {
                        onTap(windowBounds)
                    },
                    onLongPress = {
                        pressed = false
                        onLongPress()
                    }
                )
            }
    ) {
        // Rich Windows 10 Fluent Acrylic glass surface + dual-layer specular bevel + Reveal light
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseColor = customTint ?: Color.Black
            if (scrimAlpha > 0.005f) {
                drawRect(color = baseColor.copy(alpha = scrimAlpha))
            }

            // Luminous Fluent diagonal glass sheen + gentle bottom legibility gradient
            drawRect(
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to Color.White.copy(alpha = 0.14f),
                        0.32f to Color.White.copy(alpha = 0.03f),
                        0.72f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.30f)
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width * 0.35f, size.height)
                )
            )

            // Fluent Reveal touch spotlight
            if (revealAlpha > 0.01f && touchOffset != Offset.Unspecified) {
                val radius = maxOf(size.width, size.height) * 0.95f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.36f * revealAlpha),
                            Color.White.copy(alpha = 0.10f * revealAlpha),
                            Color.Transparent
                        ),
                        center = touchOffset,
                        radius = radius
                    ),
                    radius = radius,
                    center = touchOffset
                )
            }

            // Crisp architectural Fluent dual-layer glass edge catch (top/left bright, bottom/right subtle)
            if (showRevealBorder) {
                val stroke = 1.dp.toPx()
                val topAlpha = (0.24f + 0.42f * revealAlpha).coerceAtMost(0.85f)
                val bottomAlpha = (0.09f + 0.30f * revealAlpha).coerceAtMost(0.65f)
                // Top edge highlight
                drawLine(
                    color = Color.White.copy(alpha = topAlpha),
                    start = Offset(0f, stroke / 2f),
                    end = Offset(size.width, stroke / 2f),
                    strokeWidth = stroke
                )
                // Left edge highlight
                drawLine(
                    color = Color.White.copy(alpha = topAlpha * 0.85f),
                    start = Offset(stroke / 2f, 0f),
                    end = Offset(stroke / 2f, size.height),
                    strokeWidth = stroke
                )
                // Bottom edge depth
                drawLine(
                    color = Color.White.copy(alpha = bottomAlpha),
                    start = Offset(0f, size.height - stroke / 2f),
                    end = Offset(size.width, size.height - stroke / 2f),
                    strokeWidth = stroke
                )
                // Right edge depth
                drawLine(
                    color = Color.White.copy(alpha = bottomAlpha),
                    start = Offset(size.width - stroke / 2f, 0f),
                    end = Offset(size.width - stroke / 2f, size.height),
                    strokeWidth = stroke
                )
            }
        }

        content()
    }
}
