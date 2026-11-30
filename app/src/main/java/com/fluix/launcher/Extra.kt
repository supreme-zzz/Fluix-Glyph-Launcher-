package com.fluix.launcher

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GesturesSection(prefs: Prefs, accent: Color) {
    var enabled by remember { mutableStateOf(prefs.gesturesEnabled) }
    var swipeUp by remember { mutableStateOf(prefs.swipeUp) }
    var swipeDown by remember { mutableStateOf(prefs.swipeDown) }
    var doubleTap by remember { mutableStateOf(prefs.doubleTap) }

    SectionCard("Gestures") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enable gestures", color = Color.White, fontSize = 14.sp)
            Switch(checked = enabled, onCheckedChange = {
                enabled = it
                prefs.gesturesEnabled = it
            })
        }
        Spacer(Modifier.height(10.dp))
        ActionPickerRow("Swipe up", swipeUp, accent) {
            swipeUp = it
            prefs.swipeUp = it
        }
        ActionPickerRow("Swipe down", swipeDown, accent) {
            swipeDown = it
            prefs.swipeDown = it
        }
        ActionPickerRow("Double tap", doubleTap, accent) {
            doubleTap = it
            prefs.doubleTap = it
        }
    }
}

@Composable
private fun ActionPickerRow(
    label: String,
    current: GestureAction,
    accent: Color,
    onSelect: (GestureAction) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(label, color = Color(0xFF9A9AA6), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GestureAction.entries.forEach { action ->
                val selected = action == current
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accent else Color(0xFF1E1E24))
                        .clickable { onSelect(action) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        action.label,
                        color = if (selected) Color.Black else Color.White,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimStyle.entries.forEach { item ->
                val active = item == style
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) accent else Color(0xFF1E1E24))
                        .clickable {
                            style = item
                            prefs.animStyle = item
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(item.label, color = if (active) Color.Black else Color.White, fontSize = 12.sp)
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
            Text("Accent color (saturation 0 = white)", color = Color.White, fontSize = 13.sp)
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconShape.entries.forEach { item ->
                val active = item == shape
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) accent else Color(0xFF1E1E24))
                        .clickable {
                            shape = item
                            prefs.iconShape = item
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(item.label, color = if (active) Color.Black else Color.White, fontSize = 12.sp)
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
