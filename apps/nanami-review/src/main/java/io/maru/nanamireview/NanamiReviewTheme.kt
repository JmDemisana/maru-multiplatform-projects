package io.maru.nanamireview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val ReviewPageTop = Color(0xFF18191A)
val ReviewPageMid = Color(0xFF111315)
val ReviewPageBottom = Color(0xFF0B0D0F)

val ReviewPanel = Color(0xFF202327)
val ReviewPanelAlt = Color(0xFF262A30)
val ReviewPanelDeep = Color(0xFF121417)
val ReviewBorder = Color(0xFF3A3B3C)
val ReviewBorderStrong = Color(0xFF52555A)

val ReviewAccent = Color(0xFF2A7FFF)
val ReviewAccentSoft = Color(0x332A7FFF)
val ReviewAccentText = Color(0xFF7EB6FF)

val ReviewTextStrong = Color(0xFFE8EDF2)
val ReviewTextMuted = Color(0xFFB0B3B8)
val ReviewTextFaint = Color(0xFF82858B)

val ReviewSuccess = Color(0xFF2DD4BF)
val ReviewSuccessBg = Color(0x242DD4BF)
val ReviewWarning = Color(0xFFF59E0B)
val ReviewWarningBg = Color(0x24F59E0B)
val ReviewDanger = Color(0xFFFF6B81)
val ReviewDangerBg = Color(0x24FF6B81)
val ReviewPurple = Color(0xFFA78BFA)

val ReviewShape = RoundedCornerShape(0.dp)

private val ReviewShapes = Shapes(
    extraSmall = ReviewShape,
    small = ReviewShape,
    medium = ReviewShape,
    large = ReviewShape,
    extraLarge = ReviewShape
)

@Composable
fun NanamiReviewTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = ReviewAccent,
            onPrimary = Color.White,
            secondary = ReviewPurple,
            onSecondary = Color.White,
            background = ReviewPageMid,
            onBackground = ReviewTextStrong,
            surface = ReviewPanel,
            onSurface = ReviewTextStrong,
            surfaceVariant = ReviewPanelAlt,
            onSurfaceVariant = ReviewTextMuted,
            outline = ReviewBorder,
            error = ReviewDanger
        ),
        shapes = ReviewShapes,
        content = content
    )
}

@Composable
fun ReviewBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to ReviewPageTop,
                    0.55f to ReviewPageMid,
                    1f to ReviewPageBottom
                )
            )
    ) {
        content()
    }
}

@Composable
fun ReviewRibbonBar(content: @Composable RowScope.() -> Unit) {
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxWidth().background(ReviewPanelDeep)) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(scroll)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            content = content
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(ReviewBorder))
    }
}

@Composable
fun RowScope.ReviewRibbonButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val bg = if (active) ReviewAccentSoft else Color.Transparent
    val fg = if (active) ReviewAccentText else ReviewTextMuted
    val borderColor = if (active) ReviewAccent else Color.Transparent

    Row(
        Modifier
            .height(40.dp)
            .background(bg)
            .border(1.dp, borderColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            color = fg,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun ReviewRibbonSeparator() {
    Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(20.dp).background(ReviewBorder))
}

@Composable
fun ReviewTag(text: String, color: Color = ReviewAccentText, modifier: Modifier = Modifier) {
    Box(
        modifier
            .border(1.dp, color.copy(alpha = 0.6f))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text.uppercase(),
            color = color,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ReviewStatTile(
    label: String,
    value: String,
    accent: Color = ReviewAccentText,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = ReviewShape,
        color = ReviewPanel,
        border = BorderStroke(1.dp, ReviewBorder)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = label.uppercase(),
                color = accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                maxLines = 1
            )
            Text(
                text = value,
                color = ReviewTextStrong,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ReviewProgressBar(
    fraction: Float,
    color: Color = ReviewAccent,
    modifier: Modifier = Modifier.fillMaxWidth().height(8.dp)
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier
            .background(ReviewPanelDeep)
            .border(1.dp, ReviewBorder)
    ) {
        Box(
            Modifier
                .fillMaxWidth(clamped)
                .height(8.dp)
                .background(color)
        )
    }
}

@Composable
fun ReviewPrimaryButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    color: Color = ReviewAccent,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = ReviewShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = Color.White,
            disabledContainerColor = ReviewPanelAlt,
            disabledContentColor = ReviewTextFaint
        ),
        modifier = modifier.height(42.dp)
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
fun ReviewSecondaryButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    borderColor: Color = ReviewBorderStrong,
    textColor: Color = ReviewTextStrong,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = ReviewShape,
        border = BorderStroke(1.dp, if (enabled) borderColor else ReviewBorder),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = textColor),
        modifier = modifier.height(42.dp)
    ) {
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
fun ReviewFormulaBox(text: String, accent: Color = ReviewAccent, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .background(ReviewPanelDeep)
            .border(1.dp, ReviewBorder)
            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Row {
            Box(Modifier.width(3.dp).height(20.dp).background(accent))
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                color = Color(0xFFDCE8F8),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
fun ChibiNamiReactionBanner(
    message: String,
    accent: Color = ReviewAccent,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val painter = LocalChibiNamiPainter.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ReviewShape,
        color = ReviewPanel,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Row(
            Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (painter != null) {
                Image(
                    painter = painter,
                    contentDescription = "Chibi Nami",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(42.dp)
                        .background(ReviewPanelDeep)
                        .border(1.dp, accent)
                )
            } else {
                Box(
                    Modifier
                        .size(42.dp)
                        .background(ReviewPanelDeep)
                        .border(1.dp, accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text("N", color = accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "NANAMI",
                    color = accent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    message,
                    color = ReviewTextStrong,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}
