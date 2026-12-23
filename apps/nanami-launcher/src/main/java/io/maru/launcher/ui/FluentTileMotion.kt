package io.maru.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Windows 10 Fluent Design tile surface with:
 * - Authentic 3D corner/center perspective tilt on press (Windows Phone / Win10 Start physics)
 * - Fluent Reveal radial spotlight + illuminated border on touch
 * - Non-blocking Turnstile micro-cascade when returning to Start (0ms launch delay!)
 */
@Composable
fun FluentTileSurface(
    modifier: Modifier = Modifier,
    cornerRadiusDp: Float = 2f,
    scrimAlpha: Float = 0.24f,
    showRevealBorder: Boolean = true,
    customTint: Color? = null,
    resumeGeneration: Int = 0,
    cascadeIndex: Int = 0,
    onTap: (android.graphics.Rect?) -> Unit,
    onLongPress: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    var touchOffset by remember { mutableStateOf(Offset.Unspecified) }
    var tileSize by remember { mutableStateOf(IntSize.Zero) }
    var windowBounds by remember { mutableStateOf<android.graphics.Rect?>(null) }

    // Non-blocking Turnstile micro-settle when returning to Start
    val entranceScale = remember { Animatable(1f) }
    val entranceRotY = remember { Animatable(0f) }
    val entranceAlpha = remember { Animatable(1f) }

    LaunchedEffect(resumeGeneration) {
        if (resumeGeneration > 0) {
            val staggerMs = (cascadeIndex.coerceAtMost(10)) * 12L
            entranceScale.snapTo(0.95f)
            entranceRotY.snapTo(-7f)
            entranceAlpha.snapTo(0.75f)
            if (staggerMs > 0) delay(staggerMs)
            launch {
                entranceScale.animateTo(
                    1f,
                    spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
                )
            }
            launch {
                entranceRotY.animateTo(
                    0f,
                    spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
                )
            }
            launch {
                entranceAlpha.animateTo(1f, tween(150))
            }
        }
    }

    // Compute authentic Windows 10 Start 3D tilt based on where finger touches the tile
    val (targetRotX, targetRotY, targetScale) = if (pressed && tileSize.width > 0 && tileSize.height > 0 && touchOffset != Offset.Unspecified) {
        val nx = ((touchOffset.x / tileSize.width) - 0.5f) * 2f  // -1..1
        val ny = ((touchOffset.y / tileSize.height) - 0.5f) * 2f // -1..1
        Triple(-ny * 6.5f, nx * 6.5f, 0.965f)
    } else {
        Triple(0f, 0f, 1f)
    }

    val pressRotX by animateFloatAsState(
        targetValue = targetRotX,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
        label = "tiltX"
    )
    val pressRotY by animateFloatAsState(
        targetValue = targetRotY,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
        label = "tiltY"
    )
    val pressScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
        label = "scale"
    )
    val revealAlpha by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(if (pressed) 70 else 220),
        label = "reveal"
    )

    val shape = RoundedCornerShape(cornerRadiusDp.dp)
    val borderColor = if (showRevealBorder) {
        Color.White.copy(alpha = 0.14f + 0.34f * revealAlpha)
    } else {
        Color.Transparent
    }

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
                scaleX = pressScale * entranceScale.value
                scaleY = pressScale * entranceScale.value
                rotationX = pressRotX
                rotationY = pressRotY + entranceRotY.value
                alpha = entranceAlpha.value
                cameraDistance = 14f * density
            }
            .clip(shape)
            .border(1.dp, borderColor, shape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        touchOffset = offset
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = {
                        // Fire IMMEDIATELY on release (0ms delay!) with exact window bounds
                        onTap(windowBounds)
                    },
                    onLongPress = {
                        pressed = false
                        onLongPress()
                    }
                )
            }
    ) {
        // Wallpaper blend translucent scrim + Fluent Reveal radial spotlight
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseColor = customTint ?: Color.Black
            drawRect(color = baseColor.copy(alpha = scrimAlpha))

            // Subtle top Fluent glass sheen
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.07f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.16f)
                    )
                )
            )

            // Fluent Reveal spotlight following press point
            if (revealAlpha > 0.01f && touchOffset != Offset.Unspecified) {
                val radius = maxOf(size.width, size.height) * 0.85f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f * revealAlpha),
                            Color.White.copy(alpha = 0.06f * revealAlpha),
                            Color.Transparent
                        ),
                        center = touchOffset,
                        radius = radius
                    ),
                    radius = radius,
                    center = touchOffset
                )
            }
        }

        content()
    }
}
