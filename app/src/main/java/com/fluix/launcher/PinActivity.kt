package com.fluix.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.PersistableBundle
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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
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
    val initialCols: Int,
    val initialRows: Int,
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

private fun readSpanFromBundles(
    bundle: Bundle?,
    persistable: PersistableBundle?,
    vararg keys: String
): Int? {
    val nestedBundle = bundle?.getBundle(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS)
    val bundlesToCheck = listOfNotNull(nestedBundle, bundle)
    for (k in keys) {
        for (b in bundlesToCheck) {
            val iv = b.getInt(k, 0)
            if (iv > 0) return iv
            @Suppress("DEPRECATION")
            val raw = b.get(k)
            when (raw) {
                is Number -> {
                    val n = kotlin.math.round(raw.toDouble()).toInt()
                    if (n > 0) return n
                }
                is String -> {
                    val n = raw.trim().toFloatOrNull()?.let { kotlin.math.round(it).toInt() }
                    if (n != null && n > 0) return n
                }
            }
        }
        if (persistable != null) {
            val piv = persistable.getInt(k, 0)
            if (piv > 0) return piv
            val psv = persistable.getString(k, null)?.trim()?.toFloatOrNull()?.let { kotlin.math.round(it).toInt() }
            if (psv != null && psv > 0) return psv
        }
    }
    return null
}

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

                    val previewDrawable = directShortcutDrawable
                        ?: runCatching { targetIntent?.component?.let { packageManager.getActivityIcon(it) } }.getOrNull()
                        ?: runCatching { packageManager.getApplicationIcon(targetPkg) }.getOrNull()
                        ?: runCatching { packageManager.getApplicationIcon(info.`package`) }.getOrNull()

                    val bmp = runCatching { previewDrawable?.let { drawableToSoftwareBitmap(it, 512) } }.getOrNull()

                    val scExtras = request.extras ?: intent.extras
                    val scCols = (readSpanFromBundles(
                        scExtras,
                        info.extras,
                        "spanX", "colSpan", "w", "-w", "cols", "width_cells", "targetCellWidth", "width", "cellWidth", "columns", "gridWidth"
                    ) ?: 1).coerceIn(1, prefs.homeCols)
                    val scRows = (readSpanFromBundles(
                        scExtras,
                        info.extras,
                        "spanY", "rowSpan", "h", "-h", "rows", "height_cells", "targetCellHeight", "height", "cellHeight", "gridHeight"
                    ) ?: 1).coerceIn(1, prefs.homeRows)

                    showDynamicConfirmation(
                        prefs = prefs,
                        preview = PendingPinPreview(
                            title = label,
                            subtitle = appLabel,
                            initialCols = scCols,
                            initialRows = scRows,
                            icon = bmp,
                            isWidget = false
                        ),
                        onConfirm = { chosenCols, chosenRows ->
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
                                        val freshBmp = runCatching {
                                            freshDrawable?.let { drawableToSoftwareBitmap(it, 512) }
                                        }.getOrNull()
                                        if (freshBmp != null) finalBmp = freshBmp
                                    }
                                }

                                val saveBmp = if (finalBmp != null && chosenCols == 1 && chosenRows == 1) {
                                    trimSquareShortcutBitmap(finalBmp)
                                } else {
                                    finalBmp
                                }
                                val iconPath = if (saveBmp != null) {
                                    saveCustomIconBitmap(
                                        this,
                                        "sc_${info.`package`}_${info.id}_${System.currentTimeMillis()}",
                                        saveBmp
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
                                    colSpan = chosenCols,
                                    rowSpan = chosenRows
                                )
                                Toast.makeText(this, "Added $label ($chosenCols×$chosenRows) to Home", Toast.LENGTH_SHORT).show()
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
                        extras = request.extras ?: intent.extras
                    )

                    @Suppress("DEPRECATION")
                    val previewRv = runCatching {
                        request.extras?.getParcelable<RemoteViews>(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW)
                            ?: request.extras?.getParcelable<RemoteViews>("appWidgetPreview")
                    }.getOrNull()

                    val rvBitmap = previewRv?.let { renderRemoteViewsBitmap(it, colSpan, rowSpan) }
                    val fallbackDrawable = runCatching { provider.loadPreviewImage(this, dpi) }.getOrNull()
                        ?: runCatching { provider.loadIcon(this, dpi) }.getOrNull()
                        ?: runCatching { packageManager.getApplicationIcon(providerPkg) }.getOrNull()
                    val bmp = rvBitmap ?: runCatching {
                        fallbackDrawable?.let { drawableToSoftwareBitmap(it, 512) }
                    }.getOrNull()

                    showDynamicConfirmation(
                        prefs = prefs,
                        preview = PendingPinPreview(
                            title = label,
                            subtitle = providerPkg,
                            initialCols = colSpan,
                            initialRows = rowSpan,
                            icon = bmp,
                            remoteViews = previewRv,
                            isWidget = true
                        ),
                        onConfirm = { chosenCols, chosenRows ->
                            val widgetId = runCatching { widgetHost.allocateAppWidgetId() }.getOrDefault(-1)
                            if (widgetId == -1) {
                                Toast.makeText(this, "Could not allocate widget", Toast.LENGTH_SHORT).show()
                                finish()
                                return@showDynamicConfirmation
                            }

                            val awm = AppWidgetManager.getInstance(this)
                            val dm = resources.displayMetrics
                            val cellDp = computeSquareCellSizeDp(
                                screenWdp = dm.widthPixels / dm.density,
                                availHdp = (dm.heightPixels / dm.density) * 0.72f,
                                cols = prefs.homeCols,
                                rows = prefs.homeRows
                            )
                            val minW = kotlin.math.round(chosenCols * cellDp).toInt().coerceAtLeast(48)
                            val minH = kotlin.math.round(chosenRows * cellDp).toInt().coerceAtLeast(48)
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
                                colSpan = chosenCols,
                                rowSpan = chosenRows,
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
                        ResourcesCompat.getDrawable(pkgRes, id, null)?.let { drawableToSoftwareBitmap(it, 512) }
                    } else {
                        null
                    }
                }.getOrNull()
            }
            val fallbackIconDrawable = runCatching {
                legacyShortcutIntent.component?.let { packageManager.getActivityIcon(it) }
            }.getOrNull() ?: runCatching { packageManager.getApplicationIcon(legacyPkg) }.getOrNull()
            val bmp = directIcon ?: resBmp ?: runCatching {
                fallbackIconDrawable?.let { drawableToSoftwareBitmap(it, 512) }
            }.getOrNull()

            val targetUri = legacyShortcutIntent.toUri(Intent.URI_INTENT_SCHEME)
            val legacyId = "legacy_${UUID.randomUUID().toString().take(8)}"
            val legCols = (readSpanFromBundles(
                intent.extras,
                null,
                "spanX", "colSpan", "w", "-w", "cols", "width_cells", "targetCellWidth", "width", "cellWidth", "columns", "gridWidth"
            ) ?: 1).coerceIn(1, prefs.homeCols)
            val legRows = (readSpanFromBundles(
                intent.extras,
                null,
                "spanY", "rowSpan", "h", "-h", "rows", "height_cells", "targetCellHeight", "height", "cellHeight", "gridHeight"
            ) ?: 1).coerceIn(1, prefs.homeRows)

            showDynamicConfirmation(
                prefs = prefs,
                preview = PendingPinPreview(
                    title = label,
                    subtitle = legacyPkg,
                    initialCols = legCols,
                    initialRows = legRows,
                    icon = bmp,
                    isWidget = false
                ),
                onConfirm = { chosenCols, chosenRows ->
                    val saveBmp = if (bmp != null && chosenCols == 1 && chosenRows == 1) {
                        trimSquareShortcutBitmap(bmp)
                    } else {
                        bmp
                    }
                    val iconPath = if (saveBmp != null) {
                        saveCustomIconBitmap(this, "sc_${legacyId}_${System.currentTimeMillis()}", saveBmp)
                    } else {
                        ""
                    }
                    prefs.addHomeShortcut(
                        packageName = legacyPkg,
                        shortcutId = legacyId,
                        label = label,
                        shortcutIntentUri = targetUri,
                        customIconPath = iconPath,
                        colSpan = chosenCols,
                        rowSpan = chosenRows
                    )
                    Toast.makeText(this, "Added $label ($chosenCols×$chosenRows) to Home", Toast.LENGTH_SHORT).show()
                    finish()
                },
                onCancel = { finish() }
            )
            return
        }

        finish()
    }

    private fun finalizePinnedWidget(pending: PendingWidgetBindState) {
        val sizeOpts = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, pending.options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH))
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, pending.options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT))
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, pending.options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH))
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, pending.options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT))
        }
        runCatching {
            AppWidgetManager.getInstance(this).updateAppWidgetOptions(pending.widgetId, sizeOpts)
        }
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

    private fun renderRemoteViewsBitmap(rv: RemoteViews, colSpan: Int, rowSpan: Int): Bitmap? = runCatching {
        val parent = FrameLayout(this)
        val view = rv.apply(this, parent)
        val basePx = (72 * resources.displayMetrics.density).toInt().coerceIn(96, 220)
        val widthPx = (basePx * colSpan).coerceIn(96, 640)
        val heightPx = (basePx * rowSpan).coerceIn(96, 640)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        view.draw(canvas)
        bitmap
    }.getOrNull()

    private fun showDynamicConfirmation(
        prefs: Prefs,
        preview: PendingPinPreview,
        onConfirm: (Int, Int) -> Unit,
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
    onConfirm: (Int, Int) -> Unit,
    onCancel: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val anim = remember { Animatable(0f) }
    val colSpan = preview.initialCols.coerceIn(1, prefs.homeCols)
    val rowSpan = preview.initialRows.coerceIn(1, prefs.homeRows)
    val previewImage = remember(preview.icon, preview.isWidget, colSpan, rowSpan) {
        val raw = preview.icon ?: return@remember null
        val display = if (!preview.isWidget && colSpan == 1 && rowSpan == 1) {
            trimSquareShortcutBitmap(raw)
        } else {
            raw
        }
        display.asImageBitmap()
    }
    val buttonContentTint = if (accent.luminance() > 0.78f) Color.Black else Color.White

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
                    "Places onto the first open ${colSpan}×${rowSpan} spot on your Home grid. Touch & hold anytime to hover and place.",
                    color = Color(0xFF9A9AA6),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))

                val previewW = if (colSpan > 1 || rowSpan > 1) (58 * colSpan).coerceIn(64, 184).dp else 58.dp
                val previewH = if (colSpan > 1 || rowSpan > 1) (58 * rowSpan).coerceIn(64, 160).dp else 58.dp
                val previewClip = if (colSpan > 1 || rowSpan > 1) {
                    cardShapeForStyle(prefs.iconShape, minOf(previewW.value, previewH.value))
                } else {
                    shapeForIcon(prefs.iconShape, 58.dp)
                }
                Box(
                    modifier = Modifier
                        .size(width = previewW, height = previewH)
                        .clip(previewClip)
                        .background(FluixCardPalette.Matte),
                    contentAlignment = Alignment.Center
                ) {
                    val rv = preview.remoteViews
                    if (rv != null) {
                        AndroidView(
                            factory = { ctx ->
                                FrameLayout(ctx).apply {
                                    setPadding(0, 0, 0, 0)
                                    runCatching {
                                        addView(rv.apply(ctx, this))
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize().clip(previewClip)
                        )
                    } else if (previewImage != null) {
                        Image(
                            bitmap = previewImage,
                            contentDescription = preview.title,
                            contentScale = if (colSpan > 1 || rowSpan > 1) ContentScale.Crop else ContentScale.Fit,
                            filterQuality = FilterQuality.High,
                            colorFilter = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(previewClip)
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
                Spacer(Modifier.height(4.dp))
                Text(
                    "Directed size: $colSpan × $rowSpan",
                    color = Color(0xFF9A9AA6),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(Modifier.height(22.dp))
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
                        onClick = { onConfirm(colSpan, rowSpan) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = buttonContentTint
                        ),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1.45f).height(48.dp)
                    ) {
                        Text("Confirm", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
