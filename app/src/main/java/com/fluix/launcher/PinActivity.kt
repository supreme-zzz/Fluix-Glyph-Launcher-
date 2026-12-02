package com.fluix.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap

private data class PendingPinPreview(
    val title: String,
    val subtitle: String,
    val sizeTag: String,
    val icon: Bitmap?,
    val isWidget: Boolean
)

class PinActivity : ComponentActivity() {

    private var allocatedWidgetId: Int = -1
    private val widgetHost by lazy { AppWidgetHost(applicationContext, 1024) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = Prefs(this)
        if (!prefs.shortcutPinningEnabled) {
            Toast.makeText(this, "Enable Shortcut Pinning in Fluix settings", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val launcherApps = getSystemService(LauncherApps::class.java)
        val request = runCatching { launcherApps?.getPinItemRequest(intent) }.getOrNull()
        val dpi = resources.displayMetrics.densityDpi

        if (request != null && request.isValid) {
            when (request.requestType) {
                LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT -> {
                    val info = request.shortcutInfo
                    if (info == null) {
                        finish()
                        return
                    }
                    val appLabel = runCatching {
                        val ai = packageManager.getApplicationInfo(info.`package`, 0)
                        packageManager.getApplicationLabel(ai).toString()
                    }.getOrNull() ?: info.`package`
                    val label = info.shortLabel?.toString()?.takeIf { it.isNotBlank() }
                        ?: info.longLabel?.toString()?.takeIf { it.isNotBlank() }
                        ?: appLabel
                    val bmp = runCatching {
                        launcherApps?.getShortcutIconDrawable(info, dpi)?.toBitmap(192, 192)
                            ?: packageManager.getApplicationIcon(info.`package`).toBitmap(192, 192)
                    }.getOrNull()

                    showDynamicConfirmation(
                        prefs = prefs,
                        preview = PendingPinPreview(
                            title = label,
                            subtitle = appLabel,
                            sizeTag = "1 × 1",
                            icon = bmp,
                            isWidget = false
                        ),
                        onConfirm = {
                            if (runCatching { request.accept() }.getOrDefault(false)) {
                                prefs.addHomeShortcut(info.`package`, info.id, label)
                                Toast.makeText(this, "Added $label to Home", Toast.LENGTH_SHORT).show()
                            }
                            finish()
                        },
                        onCancel = { finish() }
                    )
                    return
                }

                LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET -> {
                    val provider = request.getAppWidgetProviderInfo(this)
                    if (provider == null) {
                        finish()
                        return
                    }
                    val providerPkg = provider.provider.packageName
                    val label = provider.loadLabel(packageManager)?.toString()?.takeIf { it.isNotBlank() }
                        ?: "Widget"
                    val bmp = runCatching {
                        provider.loadIcon(this, dpi)?.toBitmap(192, 192)
                            ?: provider.loadPreviewImage(this, dpi)?.toBitmap(192, 192)
                            ?: packageManager.getApplicationIcon(providerPkg).toBitmap(192, 192)
                    }.getOrNull()

                    showDynamicConfirmation(
                        prefs = prefs,
                        preview = PendingPinPreview(
                            title = label,
                            subtitle = providerPkg,
                            sizeTag = "1 × 1",
                            icon = bmp,
                            isWidget = true
                        ),
                        onConfirm = {
                            allocatedWidgetId = runCatching { widgetHost.allocateAppWidgetId() }.getOrDefault(-1)
                            val options = if (allocatedWidgetId != -1) {
                                Bundle().apply { putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, allocatedWidgetId) }
                            } else {
                                null
                            }
                            val accepted = runCatching { request.accept(options) }.getOrDefault(false)
                            if (accepted && allocatedWidgetId != -1) {
                                prefs.addHomeWidget(
                                    appWidgetId = allocatedWidgetId,
                                    packageName = providerPkg,
                                    label = label,
                                    colSpan = 1,
                                    rowSpan = 1
                                )
                                Toast.makeText(this, "Added $label to Home", Toast.LENGTH_SHORT).show()
                            } else if (allocatedWidgetId != -1) {
                                runCatching { widgetHost.deleteAppWidgetId(allocatedWidgetId) }
                            }
                            finish()
                        },
                        onCancel = { finish() }
                    )
                    return
                }
            }
        }

        // Legacy INSTALL_SHORTCUT fallback
        @Suppress("DEPRECATION")
        val legacyShortcutIntent = intent.getParcelableExtra<Intent>(Intent.EXTRA_SHORTCUT_INTENT)
        val legacyName = intent.getStringExtra(Intent.EXTRA_SHORTCUT_NAME)
        val legacyPkg = legacyShortcutIntent?.component?.packageName ?: legacyShortcutIntent?.`package`
        if (legacyShortcutIntent != null && !legacyPkg.isNullOrBlank()) {
            val label = legacyName?.takeIf { it.isNotBlank() } ?: legacyPkg
            val bmp = runCatching {
                packageManager.getApplicationIcon(legacyPkg).toBitmap(192, 192)
            }.getOrNull()
            showDynamicConfirmation(
                prefs = prefs,
                preview = PendingPinPreview(
                    title = label,
                    subtitle = legacyPkg,
                    sizeTag = "1 × 1",
                    icon = bmp,
                    isWidget = false
                ),
                onConfirm = {
                    prefs.addHomeApp(
                        packageName = legacyPkg,
                        componentName = legacyShortcutIntent.component?.flattenToString() ?: legacyPkg,
                        label = label
                    )
                    Toast.makeText(this, "Added $label to Home", Toast.LENGTH_SHORT).show()
                    finish()
                },
                onCancel = { finish() }
            )
            return
        }

        finish()
    }

    private fun showDynamicConfirmation(
        prefs: Prefs,
        preview: PendingPinPreview,
        onConfirm: () -> Unit,
        onCancel: () -> Unit
    ) {
        val accent = prefs.accentColor()
        val shape: Shape = when (prefs.iconShape) {
            IconShape.CIRCLE -> CircleShape
            IconShape.SQUIRCLE -> RoundedCornerShape(22.dp)
            IconShape.SQUARE -> RoundedCornerShape(8.dp)
        }

        setContent {
            var visible by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { visible = true }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (visible) 0.58f else 0f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCancel
                    ),
                contentAlignment = Alignment.BottomCenter
            ) {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(fluixTween(prefs, 220)) +
                        slideInVertically(fluixTween(prefs, 280)) { it },
                    exit = fadeOut(fluixTween(prefs, 160)) +
                        slideOutVertically(fluixTween(prefs, 200)) { it }
                ) {
                    Surface(
                        color = Color(0xFF16161B),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                Color.White.copy(alpha = 0.12f),
                                RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f))
                            )
                            Spacer(Modifier.height(18.dp))
                            Text(
                                "Fluix",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Adds to the top-leftmost available spot on your Home screen. Touch & hold anytime to move or remove.",
                                color = Color(0xFF9A9AA6),
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(22.dp))

                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(shape)
                                    .background(Color(0xFF22222A)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (preview.icon != null) {
                                    Image(
                                        bitmap = preview.icon.asImageBitmap(),
                                        contentDescription = preview.title,
                                        filterQuality = FilterQuality.High,
                                        colorFilter = null,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(shape)
                                    )
                                } else {
                                    FourPointStar(color = Color.White, modifier = Modifier.size(34.dp))
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Text(
                                preview.title,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                preview.sizeTag,
                                color = Color(0xFF9A9AA6),
                                fontSize = 12.sp
                            )

                            Spacer(Modifier.height(24.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onCancel,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF272730),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Cancel", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                                Button(
                                    onClick = onConfirm,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accent,
                                        contentColor = Color.Black
                                    ),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .weight(1.45f)
                                        .height(48.dp)
                                ) {
                                    Text("Add to Home screen", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
