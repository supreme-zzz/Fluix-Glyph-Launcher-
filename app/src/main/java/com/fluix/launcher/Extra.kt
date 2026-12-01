package com.fluix.launcher

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun fluixDurationMs(prefs: Prefs, baseMs: Int = 280): Int {
    if (prefs.lightweightMode || prefs.animStyle == AnimStyle.SHARP) return 130
    val styleBase = when (prefs.animStyle) {
        AnimStyle.SOFT -> (baseMs * 1.35f).toInt()
        AnimStyle.BOUNCE -> (baseMs * 1.45f).toInt()
        else -> baseMs
    }
    return (styleBase * prefs.animIntensity).toInt().coerceIn(90, 900)
}

fun fluixEasing(prefs: Prefs): Easing {
    if (prefs.lightweightMode || prefs.animStyle == AnimStyle.SHARP) {
        return CubicBezierEasing(0.2f, 0f, 0f, 1f)
    }
    return when (prefs.animStyle) {
        AnimStyle.SOFT -> CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
        AnimStyle.BOUNCE -> CubicBezierEasing(0.34f, 1.32f, 0.64f, 1f)
        else -> FastOutSlowInEasing
    }
}

fun <T> fluixTween(prefs: Prefs, baseMs: Int = 280): TweenSpec<T> =
    tween(durationMillis = fluixDurationMs(prefs, baseMs), easing = fluixEasing(prefs))

fun fluixFloatSpring(prefs: Prefs): SpringSpec<Float> {
    if (prefs.lightweightMode || prefs.animStyle == AnimStyle.SHARP) {
        return spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    }
    val damping = when (prefs.animStyle) {
        AnimStyle.BOUNCE -> Spring.DampingRatioMediumBouncy
        AnimStyle.SOFT -> Spring.DampingRatioNoBouncy
        else -> 0.85f
    }
    val stiffness = (Spring.StiffnessMedium / prefs.animIntensity).coerceIn(120f, 1600f)
    return spring(dampingRatio = damping, stiffness = stiffness)
}

@Composable
fun ShortcutPinningSection(
    prefs: Prefs,
    accent: Color,
    isDefaultHome: Boolean,
    onPinsChanged: () -> Unit
) {
    var pinningEnabled by remember { mutableStateOf(prefs.shortcutPinningEnabled) }
    var pins by remember { mutableStateOf(prefs.pinnedShortcuts()) }

    SectionCard("Shortcut Pinning") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Enable shortcut pinning", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    "Accept pinned icons and shortcuts from icon changers & apps",
                    color = Color(0xFF9A9AA6),
                    fontSize = 12.sp
                )
            }
            Switch(
                checked = pinningEnabled,
                onCheckedChange = {
                    pinningEnabled = it
                    prefs.shortcutPinningEnabled = it
                    onPinsChanged()
                }
            )
        }

        AnimatedVisibility(
            visible = !isDefaultHome,
            enter = fadeIn(fluixTween(prefs)) + expandVertically(fluixTween(prefs)),
            exit = fadeOut(fluixTween(prefs, 180)) + shrinkVertically(fluixTween(prefs, 180))
        ) {
            Surface(
                color = Color(0xFF1E1E24),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            ) {
                Text(
                    "Set Fluix as your default Home app in Home & Launcher so Android routes pin requests to Fluix.",
                    color = accent,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("Pinned on Home (${pins.size})", color = Color(0xFF9A9AA6), fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))

        AnimatedContent(
            targetState = pins.isEmpty(),
            transitionSpec = { fadeIn(fluixTween(prefs)) togetherWith fadeOut(fluixTween(prefs, 160)) },
            label = "pins_empty_state"
        ) { isEmpty ->
            if (isEmpty) {
                Surface(
                    color = Color(0xFF1A1A1F),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.PushPin, contentDescription = null, tint = Color(0xFF9A9AA6), modifier = Modifier.size(16.dp))
                        Text(
                            "No pinned shortcuts yet. Use your icon changer or app 'Add to Home screen' to pin here.",
                            color = Color(0xFF9A9AA6),
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pins.forEach { pin ->
                        Surface(
                            color = Color(0xFF1B1B20),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pin.shortcutId, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text(pin.packageName, color = Color(0xFF9A9AA6), fontSize = 11.sp)
                                }
                                IconButton(
                                    onClick = {
                                        prefs.removePinnedShortcut(pin)
                                        pins = prefs.pinnedShortcuts()
                                        onPinsChanged()
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Unpin", tint = Color(0xFF9A9AA6), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PrivateAppsSection(
    prefs: Prefs,
    accent: Color,
    onPrivateChanged: () -> Unit
) {
    val context = LocalContext.current
    var count by remember { mutableIntStateOf(prefs.privatePackages().size) }

    SectionCard("Private Vault") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(
                "$count hidden app${if (count == 1) "" else "s"} in Private",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Long-press any app inside your Home drawer to move it to Private. Hidden apps disappear from search and suggestions until unlocked with biometrics or device PIN, and re-lock automatically when the drawer closes.",
            color = Color(0xFF9A9AA6),
            fontSize = 12.sp,
            lineHeight = 18.sp
        )
        AnimatedVisibility(
            visible = count > 0,
            enter = fadeIn(fluixTween(prefs)) + expandVertically(fluixTween(prefs)),
            exit = fadeOut(fluixTween(prefs, 160)) + shrinkVertically(fluixTween(prefs, 160))
        ) {
            Column {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        prefs.clearPrivate()
                        count = 0
                        onPrivateChanged()
                        Toast.makeText(context, "All apps restored to drawer", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Unhide all private apps", color = Color.White)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LookAndMotionSection(
    prefs: Prefs,
    accent: Color,
    onAccentChanged: () -> Unit
) {
    var style by remember { mutableStateOf(prefs.animStyle) }
    var intensity by remember { mutableFloatStateOf(prefs.animIntensity) }
    var lightweight by remember { mutableStateOf(prefs.lightweightMode) }
    var hue by remember { mutableFloatStateOf(prefs.accentHue) }
    var sat by remember { mutableFloatStateOf(prefs.accentSaturation) }
    var alpha by remember { mutableFloatStateOf(prefs.drawerAlpha) }
    var blur by remember { mutableIntStateOf(prefs.drawerBlur) }
    var shape by remember { mutableStateOf(prefs.iconShape) }

    SectionCard("Look & Motion") {
        Text("Animation style", color = Color(0xFF9A9AA6), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimStyle.entries.forEach { item ->
                val active = item == style
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.94f else if (active) 1.02f else 1f,
                    animationSpec = fluixFloatSpring(prefs),
                    label = "anim_style_scale"
                )
                val bgColor by animateColorAsState(
                    targetValue = if (active) accent else Color(0xFF1E1E24),
                    animationSpec = fluixTween(prefs, 200),
                    label = "anim_style_bg"
                )
                val txtColor by animateColorAsState(
                    targetValue = if (active) Color.Black else Color.White,
                    animationSpec = fluixTween(prefs, 200),
                    label = "anim_style_txt"
                )

                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(bgColor)
                        .clickable(interactionSource = interaction, indication = null) {
                            style = item
                            prefs.animStyle = item
                            onAccentChanged()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        item.label,
                        color = txtColor,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Intensity (${String.format("%.1f", intensity)}x)", color = Color.White, fontSize = 13.sp)
        Slider(
            value = intensity,
            onValueChange = {
                intensity = it
                prefs.animIntensity = it
                onAccentChanged()
            },
            valueRange = 0.3f..2.0f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Lightweight performance mode", color = Color.White, fontSize = 14.sp)
            Switch(checked = lightweight, onCheckedChange = {
                lightweight = it
                prefs.lightweightMode = it
                onAccentChanged()
            })
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(accent)
                    .border(1.dp, Color(0xFF3F3F46), CircleShape)
            )
            Text("Accent color (app icons stay full color)", color = Color.White, fontSize = 13.sp)
        }
        Slider(
            value = hue,
            onValueChange = {
                hue = it
                prefs.accentHue = it
                onAccentChanged()
            },
            valueRange = 0f..360f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
        Slider(
            value = sat,
            onValueChange = {
                sat = it
                prefs.accentSaturation = it
                onAccentChanged()
            },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )

        Spacer(Modifier.height(8.dp))
        Text("Drawer opacity (${(alpha * 100).toInt()}%)", color = Color.White, fontSize = 13.sp)
        Slider(
            value = alpha,
            onValueChange = {
                alpha = it
                prefs.drawerAlpha = it
            },
            valueRange = 0.25f..0.98f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )

        Text("Drawer blur (${blur}px · Android 12+)", color = Color.White, fontSize = 13.sp)
        Slider(
            value = blur.toFloat(),
            onValueChange = {
                blur = it.toInt()
                prefs.drawerBlur = it.toInt()
            },
            valueRange = 0f..80f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )

        Spacer(Modifier.height(8.dp))
        Text("Icon shape", color = Color(0xFF9A9AA6), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconShape.entries.forEach { item ->
                val active = item == shape
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.94f else if (active) 1.02f else 1f,
                    animationSpec = fluixFloatSpring(prefs),
                    label = "shape_scale"
                )
                val bgColor by animateColorAsState(
                    targetValue = if (active) accent else Color(0xFF1E1E24),
                    animationSpec = fluixTween(prefs, 200),
                    label = "shape_bg"
                )
                val txtColor by animateColorAsState(
                    targetValue = if (active) Color.Black else Color.White,
                    animationSpec = fluixTween(prefs, 200),
                    label = "shape_txt"
                )

                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(bgColor)
                        .clickable(interactionSource = interaction, indication = null) {
                            shape = item
                            prefs.iconShape = item
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        item.label,
                        color = txtColor,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun BackupSection(prefs: Prefs, onRestored: () -> Unit) {
    val context = LocalContext.current
    SectionCard("Backup & Restore") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Fluix Backup", prefs.exportJson()))
                Toast.makeText(context, "Settings copied to clipboard", Toast.LENGTH_SHORT).show()
            }) {
                Text("Copy JSON", color = Color.White)
            }
            OutlinedButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val raw = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                val ok = prefs.importJson(raw)
                Toast.makeText(
                    context,
                    if (ok) "Settings restored" else "Clipboard is not valid Fluix JSON",
                    Toast.LENGTH_SHORT
                ).show()
                if (ok) onRestored()
            }) {
                Text("Restore JSON", color = Color.White)
            }
        }
    }
}

@Composable
fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        color = Color(0xFF141417),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
