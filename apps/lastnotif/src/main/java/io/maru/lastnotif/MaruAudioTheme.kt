package io.maru.lastnotif

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape

// -------------------------------------------------------------------------------------------------
// MARU AUDIO DESIGN TOKENS
// Mirrors the Maru Study / Maru Website dark_corporate language: square corners, acrylic panels,
// hairline borders, one blue accent. NamiRec keeps its own pastel cassette highlights.
// -------------------------------------------------------------------------------------------------

val MaruPageTop = Color(0xFF18191A)
val MaruPageMid = Color(0xFF111315)
val MaruPageBottom = Color(0xFF0B0D0F)

val MaruPanel = Color(0xF0202327)
val MaruPanelAlt = Color(0xF5242526)
val MaruPanelDeep = Color(0xF4111213)
val MaruPanelSolid = Color(0xFF202327)
val MaruPanelDeepSolid = Color(0xFF111213)
val MaruBorderSoft = Color(0xFF3A3B3C)
val MaruBorderStrong = Color(0xFF4B4C4E)

val MaruAccent = Color(0xFF2A7FFF)
val MaruAccentDeep = Color(0xFF2374E1)
val MaruAccentSoft = Color(0x6B2374E1)
val MaruAccentBorder = Color(0xB83E8FFF)
val MaruAccentGlow = Color(0x332A7FFF)

val MaruTextStrong = Color(0xFFE4E6EB)
val MaruTextMuted = Color(0xFFB0B3B8)
val MaruTextFaint = Color(0xFF82858B)
val MaruDanger = Color(0xFFFF8D8D)
val MaruSuccess = Color(0xFF6FCF97)
val MaruWarning = Color(0xFFF0C674)
val LastFmRed = Color(0xFFD51007)

// The design language zeroes every radius.
val MaruShape = RoundedCornerShape(0.dp)
val MaruCardShape = MaruShape
val MaruInputShape = MaruShape
val MaruPillShape = MaruShape

// NamiRec pastel cassette accents pulled from the Cloudflare Month in Songs page.
val NamiRecPink = Color(0xFFFF6EA8)
val NamiRecCyan = Color(0xFF37D8FF)
val NamiRecYellow = Color(0xFFFFD45C)
val NamiRecPurple = Color(0xFF8168FF)
val NamiRecMint = Color(0xFF6EE7B7)
val NamiRecPaper = Color(0xFFFFF9EC)
val NamiRecInk = Color(0xFF2D213F)

private val MaruShapes = Shapes(
    extraSmall = MaruShape,
    small = MaruShape,
    medium = MaruShape,
    large = MaruShape,
    extraLarge = MaruShape
)

@Composable
fun MaruAudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = MaruAccent,
            onPrimary = Color.White,
            secondary = MaruAccentDeep,
            onSecondary = Color.White,
            background = MaruPageMid,
            onBackground = MaruTextStrong,
            surface = MaruPanelSolid,
            onSurface = MaruTextStrong,
            surfaceVariant = MaruPanelAlt,
            onSurfaceVariant = MaruTextMuted,
            outline = MaruBorderSoft,
            error = MaruDanger
        ),
        shapes = MaruShapes,
        content = content
    )
}

@Composable
fun MaruBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to MaruPageTop,
                    0.55f to MaruPageMid,
                    1f to MaruPageBottom
                )
            )
    ) {
        content()
    }
}

@Composable
fun MaruScreenHeader(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                eyebrow.uppercase(),
                color = MaruAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            Text(
                title,
                color = MaruTextStrong,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    color = MaruTextMuted,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
fun MaruSectionLabel(
    title: String,
    icon: ImageVector? = null,
    accent: Color = MaruAccent,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            title.uppercase(),
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) trailing()
    }
}

@Composable
fun MaruTagLabel(
    text: String,
    color: Color = MaruAccent,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .border(1.dp, MaruBorderSoft)
            .background(MaruPanelDeep)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text.uppercase(),
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MaruDivider(color: Color = MaruBorderSoft) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color)
    )
}

// Lets MaruRibbonButton tell the bar which slice of content is active so it can scroll into view.
private val LocalRibbonReport = compositionLocalOf<(Int, Int) -> Unit> { { _, _ -> } }

@Composable
fun MaruRibbonBar(content: @Composable RowScope.() -> Unit) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val report: (Int, Int) -> Unit = remember(scrollState) {
        { start, width ->
            scope.launch {
                val viewport = scrollState.viewportSize
                val centered = if (viewport > 0) start - (viewport - width) / 2 else start
                scrollState.animateScrollTo(centered.coerceAtLeast(0))
            }
        }
    }

    CompositionLocalProvider(LocalRibbonReport provides report) {
        Column(Modifier.fillMaxWidth().background(MaruPanelDeepSolid)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                content = content
            )
            MaruDivider()
        }
    }
}

@Composable
fun RowScope.MaruRibbonButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val background = if (active && enabled) MaruAccentSoft else Color.Transparent
    val tint = when {
        !enabled -> MaruTextFaint.copy(alpha = 0.5f)
        active -> MaruAccent
        else -> MaruTextMuted
    }
    val report = LocalRibbonReport.current
    var bounds by remember { mutableStateOf<IntRange?>(null) }

    LaunchedEffect(active, bounds) {
        if (active && enabled) bounds?.let { report(it.first, it.last - it.first) }
    }

    Row(
        Modifier
            .height(44.dp)
            .onGloballyPositioned { coords ->
                if (active) {
                    val x = coords.positionInParent().x.toInt()
                    bounds = x..(x + coords.size.width)
                }
            }
            .background(background)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            label,
            color = tint,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun MaruRibbonSeparator() {
    Box(Modifier.width(1.dp).height(20.dp).background(MaruBorderSoft))
}

@Composable
fun MaruStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = MaruAccent
) {
    Surface(
        modifier = modifier,
        shape = MaruShape,
        color = MaruPanel,
        border = BorderStroke(1.dp, MaruBorderSoft)
    ) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                label.uppercase(),
                color = accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp
            )
            Text(
                value,
                color = MaruTextStrong,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MaruEmptyState(
    title: String,
    subtitle: String,
    icon: ImageVector = Icons.Default.GraphicEq,
    accent: Color = MaruAccent,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaruShape,
        color = MaruPanel,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Text(title, color = MaruTextStrong, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(subtitle, color = MaruTextMuted, fontSize = 12.5.sp, lineHeight = 18.sp)
        }
    }
}

/**
 * Quiet loading placeholder that matches the acrylic panel language instead of a bare spinner.
 */
@Composable
fun MaruSkeletonCard(
    modifier: Modifier = Modifier,
    rows: Int = 3,
    showArtwork: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "MaruSkeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "MaruSkeletonPulse"
    )

    val blockColor = MaruBorderSoft.copy(alpha = pulse)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaruShape,
        color = MaruPanel,
        border = BorderStroke(1.dp, MaruBorderSoft.copy(alpha = 0.6f))
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showArtwork) {
                Box(
                    Modifier
                        .size(52.dp)
                        .background(blockColor)
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth(0.45f)
                        .height(9.dp)
                        .background(blockColor)
                )
                Box(
                    Modifier
                        .fillMaxWidth(0.78f)
                        .height(13.dp)
                        .background(blockColor)
                )
                if (rows > 2) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.6f)
                            .height(10.dp)
                            .background(blockColor)
                    )
                }
            }
        }
    }
}

@Composable
fun MaruSkeletonList(count: Int = 5, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(count) { index ->
            MaruSkeletonCard(showArtwork = index % 3 != 2)
        }
    }
}

/**
 * Cassette reel loader echoing the NamiRec / Month in Songs site motif.
 */
@Composable
fun MaruCassetteLoader(
    modifier: Modifier = Modifier.size(64.dp, 40.dp),
    reelColor: Color = NamiRecPink
) {
    val transition = rememberInfiniteTransition(label = "CassetteReels")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "CassetteRotation"
    )

    Canvas(modifier = modifier) {
        val reelRadius = size.height * 0.32f
        val hub = size.height * 0.11f
        val left = Offset(size.width * 0.28f, size.height * 0.5f)
        val right = Offset(size.width * 0.72f, size.height * 0.5f)

        drawRoundRect(
            color = NamiRecInk.copy(alpha = 0.55f),
            topLeft = Offset(0f, 0f),
            size = size,
            cornerRadius = CornerRadius(3.dp.toPx())
        )
        listOf(left, right).forEach { center ->
            drawCircle(color = NamiRecPaper.copy(alpha = 0.9f), radius = reelRadius, center = center)
            rotate(degrees = rotation, pivot = center) {
                drawCircle(color = reelColor, radius = hub, center = center)
                repeat(3) { spoke ->
                    rotate(degrees = spoke * 120f, pivot = center) {
                        drawLine(
                            color = reelColor.copy(alpha = 0.7f),
                            start = center,
                            end = Offset(center.x, center.y - reelRadius * 0.9f),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MaruStatusDot(
    active: Boolean,
    modifier: Modifier = Modifier,
    activeColor: Color = MaruSuccess
) {
    Box(
        modifier
            .size(8.dp)
            .background(
                if (active) activeColor else MaruTextFaint,
                CircleShape
            )
    )
}

@Composable
fun MaruBrandMark(size: Int = 26) {
    MaruCassetteMark(modifier = Modifier.size(size.dp))
}

@Composable
fun MaruCassetteMark(
    modifier: Modifier = Modifier.size(32.dp),
    shellColor: Color = MaruAccent,
    windowColor: Color = MaruPageBottom,
    reelColor: Color = MaruTextStrong
) {
    Canvas(modifier = modifier) {
        val padX = size.width * 0.08f
        val padY = size.height * 0.18f
        val shellW = size.width - padX * 2f
        val shellH = size.height - padY * 2f

        drawRoundRect(
            color = shellColor,
            topLeft = Offset(padX, padY),
            size = Size(shellW, shellH),
            cornerRadius = CornerRadius(size.minDimension * 0.08f)
        )
        val winX = padX + shellW * 0.11f
        val winY = padY + shellH * 0.17f
        val winW = shellW * 0.78f
        val winH = shellH * 0.56f
        drawRoundRect(
            color = windowColor,
            topLeft = Offset(winX, winY),
            size = Size(winW, winH),
            cornerRadius = CornerRadius(size.minDimension * 0.04f)
        )
        val reelR = winH * 0.28f
        val leftCenter = Offset(winX + winW * 0.27f, winY + winH * 0.5f)
        val rightCenter = Offset(winX + winW * 0.73f, winY + winH * 0.5f)
        drawLine(
            color = MaruBorderSoft,
            start = Offset(leftCenter.x + reelR, leftCenter.y),
            end = Offset(rightCenter.x - reelR, rightCenter.y),
            strokeWidth = (size.minDimension * 0.04f).coerceAtLeast(1f)
        )
        listOf(leftCenter, rightCenter).forEach { c ->
            drawCircle(color = reelColor, radius = reelR, center = c)
            drawCircle(color = windowColor, radius = reelR * 0.6f, center = c)
            drawCircle(color = shellColor, radius = reelR * 0.34f, center = c)
        }
        val stripY = padY + shellH * 0.81f
        drawRect(
            color = reelColor,
            topLeft = Offset(padX + shellW * 0.20f, stripY),
            size = Size(shellW * 0.60f, shellH * 0.07f)
        )
    }
}
