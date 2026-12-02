package com.fluix.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Process
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.launch
import java.util.UUID

private data class PendingPinPreview(
    val title: String,
    val subtitle: String,
    val sizeTag: String,
    val icon: Bitmap?,
    val remoteViews: RemoteViews? = null,
    val isWidget: Boolean = false
)

private data class PendingWidgetBindState(
    val prefs: Prefs,
    val request: LauncherApps.PinItemRequest,
    val widgetId: Int,
    val providerPkg: String,
    val label: String,
    val colSpan: Int,
    val rowSpan: Int,
    val previewBmp: Bitmap?,
    val options: Bundle
)

class PinActivity : ComponentActivity() {

    private var pendingWidgetBind: PendingWidgetBindState? = null
    private val widgetHost by lazy { AppWidgetHost(applicationContext, 1024) }

    private val widgetBindLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val pending = pendingWidgetBind
        pendingWidgetBind = null
        if (pending == null) {
            finish()
            return@registerForActivityResult
        }
        val awm = AppWidgetManager.getInstance(this)
        if (res.resultCode == RESULT_OK) {
            runCatching { pending.request.accept(pending.options) }
            val boundInfo = runCatching { awm.getAppWidgetInfo(pending.widgetId) }.getOrNull()
            if (boundInfo != null) {
                finalizePinnedWidget(pending)
            } else {
                runCatching { widgetHost.deleteAppWidgetId(pending.widgetId) }
                Toast.makeText(this, "Could not bind ${pending.label}", Toast.LENGTH_SHORT).show()
            }
        } else {
            runCatching { widgetHost.deleteAppWidgetId(pending.widgetId) }
            Toast.makeText(this, "Widget permission denied", Toast.LENGTH_SHORT).show()
        }
        finish()
    }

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
                    val targetIntent = info.intent ?: info.intents?.lastOrNull()
                    var targetUri = targetIntent?.toUri(Intent.URI_INTENT_SCHEME).orEmpty()
                    val targetPkg = targetIntent?.component?.packageName
                        ?: targetIntent?.`package`
                        ?: info.`package`

                    val appLabel = runCatching {
                        val ai = packageManager.getApplicationInfo(targetPkg, 0)
                        packageManager.getApplicationLabel(ai).toString()
                    }.getOrNull() ?: targetPkg

                    val label = info.shortLabel?.toString()?.takeIf { it.isNotBlank() }
                        ?: info.longLabel?.toString()?.takeIf { it.isNotBlank() }
                        ?: appLabel

                    val directShortcutDrawable = runCatching { launcherApps?.getShortcutIconDrawable(info, dpi) }.getOrNull()
                        ?: runCatching { launcherApps?.getShortcutIconDrawable(info, 0) }.getOrNull()
                        ?: runCatching { launcherApps?.getShortcutBadgedIconDrawable(info, dpi) }.getOrNull()

                    val previewDrawable = directShortcutDrawable
                        ?: runCatching { targetIntent?.component?.let { packageManager.getActivityIcon(it) } }.getOrNull()
                        ?: runCatching { packageManager.getApplicationIcon(targetPkg) }.getOrNull()
                        ?: runCatching { packageManager.getApplicationIcon(info.`package`) }.getOrNull()

                    val bmp = runCatching { previewDrawable?.let { drawableToSoftwareBitmap(it, 256) } }.getOrNull()

                    val scExtras = request.extras
                    val scCols = (scExtras?.getInt("spanX", 0)?.takeIf { it > 0 }
                        ?: scExtras?.getInt("colSpan", 0)?.takeIf { it > 0 } ?: 1)
                        .coerceIn(1, prefs.homeCols)
                    val scRows = (scExtras?.getInt("spanY", 0)?.takeIf { it > 0 }
                        ?: scExtras?.getInt("rowSpan", 0)?.takeIf { it > 0 } ?: 1)
                        .coerceIn(1, prefs.homeRows)

                    showDynamicConfirmation(
                        prefs = prefs,
                        preview = PendingPinPreview(
                            title = label,
                            subtitle = appLabel,
                            sizeTag = "$scCols × $scRows",
                            icon = bmp,
                            isWidget = false
                        ),
                        onConfirm = {
                            val accepted = runCatching { request.accept() }.getOrDefault(false)
                            if (accepted) {
                                var finalBmp = bmp
                                val freshInfo = runCatching {
                                    val flags = LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
                                        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                                    val query = LauncherApps.ShortcutQuery()
                                        .setPackage(info.`package`)
                                        .setShortcutIds(listOf(info.id))
                                        .setQueryFlags(flags)
                                    launcherApps?.getShortcuts(query, Process.myUserHandle())?.firstOrNull()
                                }.getOrNull()

                                if (freshInfo != null) {
                                    if (targetUri.isBlank()) {
                                        val freshIntent = freshInfo.intent ?: freshInfo.intents?.lastOrNull()
                                        targetUri = freshIntent?.toUri(Intent.URI_INTENT_SCHEME).orEmpty()
                                    }
                                    if (directShortcutDrawable == null || finalBmp == null) {
                                        val freshDrawable = runCatching { launcherApps?.getShortcutIconDrawable(freshInfo, dpi) }.getOrNull()
                                            ?: runCatching { launcherApps?.getShortcutIconDrawable(freshInfo, 0) }.getOrNull()
                                            ?: runCatching { launcherApps?.getShortcutBadgedIconDrawable(freshInfo, dpi) }.getOrNull()
                                        val freshBmp = runCatching {
                                            freshDrawable?.let { drawableToSoftwareBitmap(it, 256) }
                                        }.getOrNull()
                                        if (freshBmp != null) finalBmp = freshBmp
                                    }
                                }

                                val iconPath = if (finalBmp != null) {
                                    saveCustomIconBitmap(
                                        this,
                                        "sc_${info.`package`}_${info.id}_${System.currentTimeMillis()}",
                                        finalBmp
                                    )
                                } else {
                                    ""
                                }
                                prefs.addHomeShortcut(
                                    packageName = info.`package`,
                                    shortcutId = info.id,
                                    label = label,
                                    shortcutIntentUri = targetUri,
                                    customIconPath = iconPath,
                                    colSpan = scCols,
                                    rowSpan = scRows
                                )
                                Toast.makeText(this, "Added $label to Home", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(this, "Could not pin $label", Toast.LENGTH_SHORT).show()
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
                    val (colSpan, rowSpan) = resolveWidgetCellSpan(
                        context = this,
                        info = provider,
                        maxCols = prefs.homeCols,
                        maxRows = prefs.homeRows,
                        extras = request.extras
                    )

                    @Suppress("DEPRECATION")
                    val previewRv = runCatching {
                        request.extras?.getParcelable<RemoteViews>(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW)
                            ?: request.extras?.getParcelable<RemoteViews>("appWidgetPreview")
                    }.getOrNull()

                    val rvBitmap = previewRv?.let { renderRemoteViewsBitmap(it) }
                    val fallbackDrawable = runCatching { provider.loadPreviewImage(this, dpi) }.getOrNull()
                        ?: runCatching { provider.loadIcon(this, dpi) }.getOrNull()
                        ?: runCatching { packageManager.getApplicationIcon(providerPkg) }.getOrNull()
                    val bmp = rvBitmap ?: runCatching {
                        fallbackDrawable?.let { drawableToSoftwareBitmap(it, 256) }
                    }.getOrNull()

                    showDynamicConfirmation(
                        prefs = prefs,
                        preview = PendingPinPreview(
                            title = label,
                            subtitle = providerPkg,
                            sizeTag = "$colSpan × $rowSpan",
                            icon = bmp,
                            remoteViews = previewRv,
                            isWidget = true
                        ),
                        onConfirm = {
                            val widgetId = runCatching { widgetHost.allocateAppWidgetId() }.getOrDefault(-1)
                            if (widgetId == -1) {
                                Toast.makeText(this, "Could not allocate widget", Toast.LENGTH_SHORT).show()
                                finish()
                                return@showDynamicConfirmation
                            }

                            val awm = AppWidgetManager.getInstance(this)
                            val dm = resources.displayMetrics
                            val cellWdp = (((dm.widthPixels / dm.density) - 20f) / prefs.homeCols).coerceAtLeast(60f)
                            val cellHdp = (((dm.heightPixels / dm.density) * 0.72f) / prefs.homeRows).coerceAtLeast(64f)
                            val minW = (colSpan * cellWdp).toInt().coerceAtLeast(60)
                            val minH = (rowSpan * cellHdp).toInt().coerceAtLeast(64)
                            val sizeBundle = Bundle().apply {
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, minW)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, minH)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minW)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minH)
                            }
                            val options = Bundle(sizeBundle).apply {
                                putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                            }

                            val pendingState = PendingWidgetBindState(
                                prefs = prefs,
                                request = request,
                                widgetId = widgetId,
                                providerPkg = providerPkg,
                                label = label,
                                colSpan = colSpan,
                                rowSpan = rowSpan,
                                previewBmp = bmp,
                                options = options
                            )

                            val allowed = runCatching {
                                awm.bindAppWidgetIdIfAllowed(widgetId, provider.profile, provider.provider, sizeBundle)
                            }.getOrDefault(false)

                            if (allowed) {
                                runCatching { request.accept(options) }
                                if (runCatching { awm.getAppWidgetInfo(widgetId) }.getOrNull() != null) {
                                    finalizePinnedWidget(pendingState)
                                } else {
                                    runCatching { widgetHost.deleteAppWidgetId(widgetId) }
                                    Toast.makeText(this, "Could not add $label", Toast.LENGTH_SHORT).show()
                                }
                                finish()
                            } else {
                                val acceptedDirectly = runCatching { request.accept(options) }.getOrDefault(false)
                                val boundDirectly = runCatching { awm.getAppWidgetInfo(widgetId) }.getOrNull() != null
                                if (acceptedDirectly && boundDirectly) {
                                    finalizePinnedWidget(pendingState)
                                    finish()
                                } else if (boundDirectly) {
                                    finalizePinnedWidget(pendingState)
                                    finish()
                                } else {
                                    pendingWidgetBind = pendingState
                                    val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
                                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.profile)
                                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, sizeBundle)
                                    }
                                    runCatching {
                                        widgetBindLauncher.launch(bindIntent)
                                    }.onFailure {
                                        pendingWidgetBind = null
                                        runCatching { widgetHost.deleteAppWidgetId(widgetId) }
                                        Toast.makeText(this, "Unable to request widget permission", Toast.LENGTH_SHORT).show()
                                        finish()
                                    }
                                }
                            }
                        },
                        onCancel = { finish() }
                    )
                    return
                }
            }
        }

        // Legacy INSTALL_SHORTCUT fallback (preserves custom EXTRA_SHORTCUT_ICON & target Intent)
        @Suppress("DEPRECATION")
        val legacyShortcutIntent = intent.getParcelableExtra<Intent>(Intent.EXTRA_SHORTCUT_INTENT)
        val legacyName = intent.getStringExtra(Intent.EXTRA_SHORTCUT_NAME)
        val legacyPkg = legacyShortcutIntent?.component?.packageName
            ?: legacyShortcutIntent?.`package`
            ?: packageName
        if (legacyShortcutIntent != null) {
            val label = legacyName?.takeIf { it.isNotBlank() } ?: legacyPkg
            @Suppress("DEPRECATION")
            val directIcon = intent.getParcelableExtra<Bitmap>(Intent.EXTRA_SHORTCUT_ICON)
                ?.let { runCatching { ensureSoftwareBitmap(it) }.getOrNull() }
            @Suppress("DEPRECATION")
            val iconRes = intent.getParcelableExtra<Intent.ShortcutIconResource>(Intent.EXTRA_SHORTCUT_ICON_RESOURCE)
            val resBmp = iconRes?.let { res ->
                runCatching {
                    val pkgRes = packageManager.getResourcesForApplication(res.packageName)
                    val id = pkgRes.getIdentifier(res.resourceName, null, null).takeIf { it != 0 }
                        ?: pkgRes.getIdentifier(res.resourceName, "drawable", res.packageName).takeIf { it != 0 }
                        ?: pkgRes.getIdentifier(res.resourceName, "mipmap", res.packageName)
                    if (id != 0) {
                        ResourcesCompat.getDrawable(pkgRes, id, null)?.let { drawableToSoftwareBitmap(it, 256) }
                    } else {
                        null
                    }
                }.getOrNull()
            }
            val fallbackIconDrawable = runCatching {
                legacyShortcutIntent.component?.let { packageManager.getActivityIcon(it) }
            }.getOrNull() ?: runCatching { packageManager.getApplicationIcon(legacyPkg) }.getOrNull()
            val bmp = directIcon ?: resBmp ?: runCatching {
                fallbackIconDrawable?.let { drawableToSoftwareBitmap(it, 256) }
            }.getOrNull()

            val targetUri = legacyShortcutIntent.toUri(Intent.URI_INTENT_SCHEME)
            val legacyId = "legacy_${UUID.randomUUID().toString().take(8)}"
            val legCols = (intent.getIntExtra("spanX", 0).takeIf { it > 0 }
                ?: intent.getIntExtra("colSpan", 0).takeIf { it > 0 } ?: 1)
                .coerceIn(1, prefs.homeCols)
            val legRows = (intent.getIntExtra("spanY", 0).takeIf { it > 0 }
                ?: intent.getIntExtra("rowSpan", 0).takeIf { it > 0 } ?: 1)
                .coerceIn(1, prefs.homeRows)

            showDynamicConfirmation(
                prefs = prefs,
                preview = PendingPinPreview(
                    title = label,
                    subtitle = legacyPkg,
                    sizeTag = "$legCols × $legRows",
                    icon = bmp,
                    isWidget = false
                ),
                onConfirm = {
                    val iconPath = if (bmp != null) {
                        saveCustomIconBitmap(this, "sc_${legacyId}_${System.currentTimeMillis()}", bmp)
                    } else {
                        ""
                    }
                    prefs.addHomeShortcut(
                        packageName = legacyPkg,
                        shortcutId = legacyId,
                        label = label,
                        shortcutIntentUri = targetUri,
                        customIconPath = iconPath,
                        colSpan = legCols,
                        rowSpan = legRows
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

    private fun finalizePinnedWidget(pending: PendingWidgetBindState) {
        val iconPath = if (pending.previewBmp != null) {
            saveCustomIconBitmap(
                this,
                "wg_${pending.widgetId}_${System.currentTimeMillis()}",
                pending.previewBmp
            )
        } else {
            ""
        }
        pending.prefs.addHomeWidget(
            appWidgetId = pending.widgetId,
            packageName = pending.providerPkg,
            label = pending.label,
            colSpan = pending.colSpan,
            rowSpan = pending.rowSpan,
            customIconPath = iconPath
        )
        Toast.makeText(this, "Added ${pending.label} to Home", Toast.LENGTH_SHORT).show()
    }

    private fun renderRemoteViewsBitmap(rv: RemoteViews): Bitmap? = runCatching {
        val parent = FrameLayout(this)
        val view = rv.apply(this, parent)
        val sizePx = (72 * resources.displayMetrics.density).toInt().coerceIn(96, 320)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(sizePx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(sizePx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, sizePx, sizePx)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        view.draw(canvas)
        bitmap
    }.getOrNull()

    private fun showDynamicConfirmation(
        prefs: Prefs,
        preview: PendingPinPreview,
        onConfirm: () -> Unit,
        onCancel: () -> Unit
    ) {
        val accent = prefs.accentColor()
        val shape: Shape = shapeForIcon(prefs.iconShape)

        setContent {
            PinConfirmationSheet(
                prefs = prefs,
                preview = preview,
                accent = accent,
                shape = shape,
                onConfirm = onConfirm,
                onCancel = onCancel
            )
        }
    }
}

@Composable
private fun PinConfirmationSheet(
    prefs: Prefs,
    preview: PendingPinPreview,
    accent: Color,
    shape: Shape,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val anim = remember { Animatable(0f) }
    val previewImage = remember(preview.icon) { preview.icon?.asImageBitmap() }
    LaunchedEffect(Unit) {
        anim.animateTo(1f, fluixFloatSpring(prefs))
    }

    fun closeWithAnim(after: () -> Unit) {
        scope.launch {
            anim.animateTo(0f, fluixTween(prefs, 160))
            after()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f * anim.value.coerceIn(0f, 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { closeWithAnim(onCancel) }
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color(0xFF16161B),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val v = anim.value
                    alpha = v.coerceIn(0f, 1f)
                    translationY = (1f - v) * 320f
                }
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
                Text("Fluix", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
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
                    val rv = preview.remoteViews
                    if (rv != null) {
                        AndroidView(
                            factory = { ctx ->
                                FrameLayout(ctx).apply {
                                    runCatching {
                                        addView(rv.apply(ctx, this))
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize().clip(shape)
                        )
                    } else if (previewImage != null) {
                        Image(
                            bitmap = previewImage,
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
                Text(preview.sizeTag, color = Color(0xFF9A9AA6), fontSize = 12.sp)

                Spacer(Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { closeWithAnim(onCancel) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF272730),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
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
                        modifier = Modifier.weight(1.45f).height(48.dp)
                    ) {
                        Text("Add to Home screen", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
