package io.maru.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.maru.launcher.core.FluentThemeConfig
import io.maru.launcher.core.LauncherTile
import io.maru.launcher.core.StartAnimationStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FluentSettingsSheet(
    theme: FluentThemeConfig,
    iconPacks: List<Pair<String, String>>,
    notificationBadgesConnected: Boolean,
    onDismiss: () -> Unit,
    onUpdateTheme: ((FluentThemeConfig) -> FluentThemeConfig) -> Unit,
    onAutoImportSquareHome: () -> Unit,
    onPickSquareHomeZip: () -> Unit,
    onPickWallpaper: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenDefaultHomeSettings: () -> Unit
) {
    val accent = Color(theme.accentColorHex)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F1420),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Nanami Launcher · Fluent Settings",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Spacer(Modifier.height(14.dp))

            // Square Home Direct Import Section
            Text("SQUARE HOME MIGRATION", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onPickSquareHomeZip,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Import .zip Backup", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onAutoImportSquareHome,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Auto Scan", color = Color.White)
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("WINDOWS 10 FLUENT MATERIAL", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Wallpaper Blend", color = Color.White, fontSize = 14.sp)
                Switch(
                    checked = theme.wallpaperBlendEnabled,
                    onCheckedChange = { enabled -> onUpdateTheme { it.copy(wallpaperBlendEnabled = enabled) } }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Fluent Reveal Borders", color = Color.White, fontSize = 14.sp)
                Switch(
                    checked = theme.showRevealBorders,
                    onCheckedChange = { enabled -> onUpdateTheme { it.copy(showRevealBorders = enabled) } }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Live Tile Notification Previews", color = Color.White, fontSize = 14.sp)
                Switch(
                    checked = theme.liveTileNotifications,
                    onCheckedChange = { enabled -> onUpdateTheme { it.copy(liveTileNotifications = enabled) } }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Hide Status Bar (Immersive)", color = Color.White, fontSize = 14.sp)
                Switch(
                    checked = theme.hideStatusBar,
                    onCheckedChange = { enabled -> onUpdateTheme { it.copy(hideStatusBar = enabled) } }
                )
            }

            Spacer(Modifier.height(8.dp))
            Text("WINDOWS 10 MOTION STYLE", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                val styles = listOf(
                    "Turnstile (Win10 Mobile)" to StartAnimationStyle.TURNSTILE,
                    "Fluent Drill (Win10)" to StartAnimationStyle.FLUENT_DRILL
                )
                styles.forEach { (label, style) ->
                    val selected = theme.animationStyle == style
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (selected) accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f))
                            .border(1.dp, if (selected) accent else Color.White.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                            .clickable { onUpdateTheme { it.copy(animationStyle = style) } }
                            .padding(vertical = 9.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Text("Tile Scrim Darkness: ${(theme.tileScrimAlpha * 100).toInt()}%", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            Slider(
                value = theme.tileScrimAlpha,
                onValueChange = { v -> onUpdateTheme { it.copy(tileScrimAlpha = v) } },
                valueRange = 0.0f..0.70f,
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
            )

            Text("Tile Gap: ${theme.tileGapDp.toInt()} dp", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            Slider(
                value = theme.tileGapDp,
                onValueChange = { v -> onUpdateTheme { it.copy(tileGapDp = v) } },
                valueRange = 2f..12f,
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
            )

            Text("Acrylic Wallpaper Blur: ${theme.acrylicBlurDp.toInt()} dp", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            Slider(
                value = theme.acrylicBlurDp,
                onValueChange = { v -> onUpdateTheme { it.copy(acrylicBlurDp = v) } },
                valueRange = 0f..20f,
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
            )

            OutlinedButton(
                onClick = onPickWallpaper,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Choose Custom Blend Wallpaper", color = Color.White)
            }

            Spacer(Modifier.height(16.dp))
            Text("ICON PACK", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (theme.iconPackPackage == null) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f))
                    .clickable { onUpdateTheme { it.copy(iconPackPackage = null) } }
                    .padding(10.dp)
            ) {
                Text("System Default Icons", color = Color.White, fontSize = 13.sp)
            }
            iconPacks.forEach { (pkg, name) ->
                Spacer(Modifier.height(4.dp))
                val selected = theme.iconPackPackage == pkg
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f))
                        .border(1.dp, if (selected) accent else Color.Transparent, RoundedCornerShape(4.dp))
                        .clickable { onUpdateTheme { it.copy(iconPackPackage = pkg) } }
                        .padding(10.dp)
                ) {
                    Text(name, color = Color.White, fontSize = 13.sp)
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("SYSTEM INTEGRATION", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onOpenNotificationAccess,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (notificationBadgesConnected) "Badges: Active" else "Enable Badges",
                        color = if (notificationBadgesConnected) accent else Color.White
                    )
                }
                OutlinedButton(
                    onClick = onOpenDefaultHomeSettings,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Set Default Home", color = Color.White)
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TileActionSheet(
    tile: LauncherTile,
    accentHex: Long,
    onDismiss: () -> Unit,
    onResize: (colSpan: Int, rowSpan: Int) -> Unit,
    onUnpin: () -> Unit
) {
    val accent = Color(accentHex)
    val sizes = listOf(
        "1×1" to (1 to 1),
        "2×1" to (2 to 1),
        "2×2" to (2 to 2),
        "4×2" to (4 to 2),
        "4×4" to (4 to 4)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F1420),
        contentColor = Color.White
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(
                text = tile.label ?: tile.componentName?.substringAfterLast('.') ?: "Tile Options",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Spacer(Modifier.height(12.dp))
            Text("RESIZE TILE", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                sizes.forEach { (label, pair) ->
                    val selected = tile.colSpan == pair.first && tile.rowSpan == pair.second
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (selected) accent.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.08f))
                            .border(1.dp, if (selected) accent else Color.White.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                            .clickable {
                                onResize(pair.first, pair.second)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            TextButton(
                onClick = {
                    onUnpin()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Unpin from Start", color = Color(0xFFEF4444), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
