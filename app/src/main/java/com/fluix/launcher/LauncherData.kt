package com.fluix.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

data class AppEntry(
    val packageName: String,
    val componentName: String,
    val label: String,
    val categoryName: String,
    val icon: Bitmap
)

data class ContactEntry(
    val id: String,
    val name: String,
    val phone: String
)

data class ShortcutOption(
    val packageName: String,
    val id: String,
    val label: String,
    val icon: Bitmap?
)

data class WidgetProviderEntry(
    val providerInfo: AppWidgetProviderInfo,
    val packageName: String,
    val appLabel: String,
    val widgetLabel: String,
    val preview: Bitmap?,
    val defaultColSpan: Int,
    val defaultRowSpan: Int
)

fun shapeForIcon(shape: IconShape): Shape = when (shape) {
    IconShape.CIRCLE -> CircleShape
    IconShape.SQUIRCLE -> RoundedCornerShape(28)
    IconShape.SQUARE -> RoundedCornerShape(6.dp)
}

private val customIconCache = ConcurrentHashMap<String, Bitmap>()

fun ensureSoftwareBitmap(bmp: Bitmap): Bitmap {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.config == Bitmap.Config.HARDWARE) {
        bmp.copy(Bitmap.Config.ARGB_8888, false) ?: bmp
    } else if (bmp.config != Bitmap.Config.ARGB_8888) {
        bmp.copy(Bitmap.Config.ARGB_8888, false) ?: bmp
    } else {
        bmp
    }
}

fun drawableToSoftwareBitmap(drawable: Drawable, sizePx: Int = 512): Bitmap {
    if (drawable is BitmapDrawable) {
        val raw = drawable.bitmap
        if (raw != null && !raw.isRecycled && raw.width > 0 && raw.height > 0) {
            return ensureSoftwareBitmap(raw)
        }
    }
    val iw = drawable.intrinsicWidth
    val ih = drawable.intrinsicHeight
    val (w, h) = if (iw > 0 && ih > 0) {
        val maxSide = maxOf(iw, ih).toFloat()
        val scale = if (maxSide > sizePx) sizePx / maxSide else if (maxSide < 96f) 96f / maxSide else 1f
        (iw * scale).toInt().coerceIn(96, sizePx) to (ih * scale).toInt().coerceIn(96, sizePx)
    } else {
        sizePx to sizePx
    }
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val oldBounds = drawable.copyBounds()
    drawable.setBounds(0, 0, w, h)
    drawable.draw(canvas)
    drawable.bounds = oldBounds
    return out
}

fun trimSquareShortcutBitmap(bmp: Bitmap): Bitmap {
    val safeBmp = ensureSoftwareBitmap(bmp)
    val w = safeBmp.width
    val h = safeBmp.height
    if (w < 8 || h < 8) return safeBmp

    val pixels = IntArray(w * h)
    safeBmp.getPixels(pixels, 0, w, 0, 0, w, h)

    fun scanBounds(alphaThreshold: Int): IntArray? {
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val alpha = (pixels[rowOffset + x] ushr 24) and 0xFF
                if (alpha > alphaThreshold) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        return if (maxX > minX && maxY > minY) intArrayOf(minX, minY, maxX, maxY) else null
    }

    // Use 25% alpha threshold first so outer drop shadows / glow halos don't shrink the icon body;
    // fall back to lower threshold for ultra-light wireframe icons.
    val bounds = scanBounds(64) ?: scanBounds(16) ?: return safeBmp
    val minX = bounds[0]
    val minY = bounds[1]
    val maxX = bounds[2]
    val maxY = bounds[3]

    val cw = maxX - minX + 1
    val ch = maxY - minY + 1
    if (minX <= 1 && minY <= 1 && maxX >= w - 2 && maxY >= h - 2) return safeBmp

    val innerSide = maxOf(cw, ch).coerceAtLeast(8)
    // Match native Android app icon mask footprint (~2% outer bleed vs 0% edge-to-edge)
    val margin = (innerSide * 0.02f).toInt()
    val side = (innerSide + margin * 2).coerceAtLeast(8)
    val out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val srcRect = android.graphics.Rect(minX, minY, maxX + 1, maxY + 1)
    val dx = (side - cw) / 2
    val dy = (side - ch) / 2
    val dstRect = android.graphics.Rect(dx, dy, dx + cw, dy + ch)
    canvas.drawBitmap(safeBmp, srcRect, dstRect, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
    return out
}

fun saveCustomIconBitmap(context: Context, key: String, bitmap: Bitmap): String {
    return runCatching {
        val dir = File(context.filesDir, "custom_icons")
        if (!dir.exists()) dir.mkdirs()
        val safeBmp = ensureSoftwareBitmap(bitmap)
        val safeName = key.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
        val outFile = File(dir, "$safeName.png")
        FileOutputStream(outFile).use { fos ->
            safeBmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        if (outFile.exists() && outFile.length() > 0L) {
            customIconCache[outFile.absolutePath] = safeBmp
            outFile.absolutePath
        } else {
            ""
        }
    }.getOrDefault("")
}

fun loadCustomIconBitmap(path: String): Bitmap? {
    if (path.isBlank()) return null
    customIconCache[path]?.let { return it }
    val bmp = runCatching {
        val f = File(path)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
    }.getOrNull()
    if (bmp != null) {
        customIconCache[path] = bmp
    }
    return bmp
}

fun resolveHomeItemBitmap(
    item: HomeItem,
    apps: List<AppEntry>,
    shortcutIcons: Map<String, Bitmap>
): Bitmap? {
    if (item.type == HomeItemType.SHORTCUT || item.type == HomeItemType.WIDGET) {
        shortcutIcons[item.id]?.let { return it }
    }
    if (item.customIconPath.isNotBlank()) {
        loadCustomIconBitmap(item.customIconPath)?.let { raw ->
            return if (item.type == HomeItemType.SHORTCUT && item.colSpan == 1 && item.rowSpan == 1) {
                trimSquareShortcutBitmap(raw)
            } else {
                raw
            }
        }
    }
    return when (item.type) {
        HomeItemType.APP ->
            apps.firstOrNull { it.componentName == item.componentName }?.icon
                ?: apps.firstOrNull { it.packageName == item.packageName }?.icon
        HomeItemType.SHORTCUT ->
            shortcutIcons[item.id]
                ?: apps.firstOrNull { it.packageName == item.packageName }?.icon
        HomeItemType.WIDGET ->
            shortcutIcons[item.id]
                ?: apps.firstOrNull { it.packageName == item.packageName }?.icon
        HomeItemType.FOLDER -> null
    }
}

fun resolveFolderChildBitmap(
    child: HomeFolderChild,
    apps: List<AppEntry>,
    shortcutIcons: Map<String, Bitmap>
): Bitmap? {
    if (child.type == HomeItemType.SHORTCUT) {
        shortcutIcons[child.id]?.let { return it }
    }
    if (child.customIconPath.isNotBlank()) {
        loadCustomIconBitmap(child.customIconPath)?.let { raw ->
            return if (child.type == HomeItemType.SHORTCUT) {
                trimSquareShortcutBitmap(raw)
            } else {
                raw
            }
        }
    }
    return when (child.type) {
        HomeItemType.SHORTCUT ->
            shortcutIcons[child.id]
                ?: apps.firstOrNull { it.packageName == child.packageName }?.icon
        else ->
            apps.firstOrNull { it.componentName == child.componentName }?.icon
                ?: apps.firstOrNull { it.packageName == child.packageName }?.icon
    }
}

fun launchHomeItem(context: Context, prefs: Prefs, item: HomeItem) {
    when (item.type) {
        HomeItemType.APP -> {
            if (item.packageName == context.packageName) {
                context.startActivity(
                    Intent(context, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                return
            }
            val launched = runCatching {
                val la = context.getSystemService(LauncherApps::class.java)
                val cn = ComponentName.unflattenFromString(item.componentName)
                if (la != null && cn != null) {
                    la.startMainActivity(cn, Process.myUserHandle(), null, null)
                    prefs.recordLaunch(item.packageName)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (!launched) {
                val fallback = context.packageManager.getLaunchIntentForPackage(item.packageName) ?: return
                prefs.recordLaunch(item.packageName)
                context.startActivity(fallback)
            }
        }
        HomeItemType.SHORTCUT -> {
            launchDeepShortcut(context, prefs, item.packageName, item.shortcutId, item.shortcutIntentUri)
        }
        HomeItemType.WIDGET -> {
            val fallback = context.packageManager.getLaunchIntentForPackage(item.packageName) ?: return
            prefs.recordLaunch(item.packageName)
            context.startActivity(fallback)
        }
        HomeItemType.FOLDER -> Unit
    }
}

fun launchFolderChild(context: Context, prefs: Prefs, child: HomeFolderChild) {
    if (child.type == HomeItemType.SHORTCUT) {
        launchDeepShortcut(context, prefs, child.packageName, child.shortcutId, child.shortcutIntentUri)
        return
    }
    if (child.packageName == context.packageName) {
        context.startActivity(
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        return
    }
    val launched = runCatching {
        val la = context.getSystemService(LauncherApps::class.java)
        val cn = ComponentName.unflattenFromString(child.componentName)
        if (la != null && cn != null) {
            la.startMainActivity(cn, Process.myUserHandle(), null, null)
            prefs.recordLaunch(child.packageName)
            true
        } else {
            false
        }
    }.getOrDefault(false)
    if (!launched) {
        val fallback = context.packageManager.getLaunchIntentForPackage(child.packageName) ?: return
        prefs.recordLaunch(child.packageName)
        context.startActivity(fallback)
    }
}

fun launchDeepShortcut(
    context: Context,
    prefs: Prefs,
    packageName: String,
    shortcutId: String,
    shortcutIntentUri: String = ""
) {
    val launchedByLauncherApps = if (shortcutId.isNotBlank() && !shortcutId.startsWith("legacy_")) {
        runCatching {
            val la = context.getSystemService(LauncherApps::class.java)
            if (la != null) {
                la.startShortcut(packageName, shortcutId, null, null, Process.myUserHandle())
                prefs.recordLaunch(packageName)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    } else {
        false
    }
    if (launchedByLauncherApps) return

    if (shortcutIntentUri.isNotBlank()) {
        val launchedByUri = runCatching {
            val parsed = Intent.parseUri(shortcutIntentUri, Intent.URI_INTENT_SCHEME).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val targetPkg = parsed.component?.packageName ?: parsed.`package` ?: packageName
            prefs.recordLaunch(targetPkg)
            context.startActivity(parsed)
            true
        }.getOrDefault(false)
        if (launchedByUri) return
    }

    val fallback = context.packageManager.getLaunchIntentForPackage(packageName) ?: return
    prefs.recordLaunch(packageName)
    context.startActivity(fallback)
}

fun launchApp(context: Context, prefs: Prefs, app: AppEntry) {
    if (app.packageName == context.packageName) {
        context.startActivity(
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        return
    }
    runCatching {
        val la = context.getSystemService(LauncherApps::class.java)
        val cn = ComponentName.unflattenFromString(app.componentName)
        if (la != null && cn != null) {
            la.startMainActivity(cn, Process.myUserHandle(), null, null)
            prefs.recordLaunch(app.packageName)
            return
        }
    }
    val intent = context.packageManager.getLaunchIntentForPackage(app.packageName) ?: return
    prefs.recordLaunch(app.packageName)
    context.startActivity(intent)
}

fun openAppInfo(context: Context, packageName: String) {
    runCatching {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

fun uninstallApp(context: Context, packageName: String) {
    if (packageName == context.packageName) {
        Toast.makeText(context, "Cannot uninstall active launcher", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Uninstall not supported for this system app", Toast.LENGTH_SHORT).show()
    }
}

fun openWallpaperPicker(context: Context) {
    runCatching {
        val picker = Intent(Intent.ACTION_SET_WALLPAPER)
        context.startActivity(Intent.createChooser(picker, "Change wallpaper"))
    }.onFailure {
        Toast.makeText(context, "No wallpaper picker found", Toast.LENGTH_SHORT).show()
    }
}

@SuppressLint("WrongConstant", "PrivateApi")
fun expandNotificationShade(context: Context): Boolean {
    return runCatching {
        val sbService = context.getSystemService("statusbar") ?: return false
        val sbManager = Class.forName("android.app.StatusBarManager")
        val method = sbManager.getMethod("expandNotificationsPanel")
        method.invoke(sbService)
        true
    }.getOrDefault(false)
}

fun hasContactsPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
        PackageManager.PERMISSION_GRANTED

private fun categoryLabel(info: ApplicationInfo): String {
    if ((info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 && info.category == ApplicationInfo.CATEGORY_UNDEFINED) {
        return "System"
    }
    return when (info.category) {
        ApplicationInfo.CATEGORY_GAME -> "Games"
        ApplicationInfo.CATEGORY_SOCIAL -> "Communication"
        ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE -> "Media"
        ApplicationInfo.CATEGORY_NEWS -> "News & Reading"
        ApplicationInfo.CATEGORY_MAPS -> "Maps & Travel"
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
        else -> {
            if (Build.VERSION.SDK_INT >= 31 && info.category == ApplicationInfo.CATEGORY_ACCESSIBILITY) {
                "Accessibility"
            } else {
                "Utilities"
            }
        }
    }
}

suspend fun loadInstalledApps(context: Context): List<AppEntry> = withContext(Dispatchers.IO) {
    val la = context.getSystemService(LauncherApps::class.java) ?: return@withContext emptyList()
    val dpi = context.resources.displayMetrics.densityDpi
    runCatching {
        la.getActivityList(null, Process.myUserHandle())
            .map { info ->
                val drawable = runCatching { info.getBadgedIcon(dpi) }.getOrNull()
                    ?: runCatching { info.getIcon(0) }.getOrNull()
                val bmp = runCatching { drawable?.let { drawableToSoftwareBitmap(it, 144) } }.getOrNull()
                    ?: Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
                AppEntry(
                    packageName = info.applicationInfo.packageName,
                    componentName = info.componentName.flattenToString(),
                    label = info.label?.toString().orEmpty().ifBlank { info.applicationInfo.packageName },
                    categoryName = categoryLabel(info.applicationInfo),
                    icon = bmp
                )
            }
    }.getOrDefault(emptyList())
}

suspend fun loadAppShortcuts(context: Context, packageName: String): List<ShortcutOption> = withContext(Dispatchers.IO) {
    val la = context.getSystemService(LauncherApps::class.java) ?: return@withContext emptyList()
    if (!la.hasShortcutHostPermission()) return@withContext emptyList()
    val dpi = context.resources.displayMetrics.densityDpi
    val flags = LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
    runCatching {
        val q = LauncherApps.ShortcutQuery()
            .setPackage(packageName)
            .setQueryFlags(flags)
        la.getShortcuts(q, Process.myUserHandle())
            .orEmpty()
            .filter { it.isEnabled }
            .take(5)
            .map { info ->
                val drawable = runCatching { la.getShortcutIconDrawable(info, dpi) }.getOrNull()
                    ?: runCatching { la.getShortcutIconDrawable(info, 0) }.getOrNull()
                    ?: runCatching { la.getShortcutBadgedIconDrawable(info, dpi) }.getOrNull()
                val icon = runCatching { drawable?.let { drawableToSoftwareBitmap(it, 192) } }.getOrNull()
                ShortcutOption(
                    packageName = info.`package`,
                    id = info.id,
                    label = info.shortLabel?.toString()?.takeIf { it.isNotBlank() }
                        ?: info.longLabel?.toString()?.takeIf { it.isNotBlank() }
                        ?: info.id,
                    icon = icon
                )
            }
    }.getOrDefault(emptyList())
}

suspend fun loadHomeShortcutIcons(
    context: Context,
    items: List<HomeItem>
): Map<String, Bitmap> = withContext(Dispatchers.IO) {
    val result = mutableMapOf<String, Bitmap>()
    for (item in items) {
        if (item.customIconPath.isNotBlank()) {
            loadCustomIconBitmap(item.customIconPath)?.let { raw ->
                val processed = if (item.type == HomeItemType.SHORTCUT && item.colSpan == 1 && item.rowSpan == 1) {
                    trimSquareShortcutBitmap(raw)
                } else {
                    raw
                }
                result[item.id] = processed
            }
        }
        if (item.type == HomeItemType.FOLDER) {
            for (child in item.children) {
                if (child.customIconPath.isNotBlank()) {
                    loadCustomIconBitmap(child.customIconPath)?.let { raw ->
                        val processed = if (child.type == HomeItemType.SHORTCUT) {
                            trimSquareShortcutBitmap(raw)
                        } else {
                            raw
                        }
                        result[child.id] = processed
                    }
                }
            }
        }
    }

    val la = context.getSystemService(LauncherApps::class.java) ?: return@withContext result
    if (!la.hasShortcutHostPermission()) return@withContext result
    val dpi = context.resources.displayMetrics.densityDpi
    val flags = LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST

    for (item in items) {
        if (item.type == HomeItemType.SHORTCUT && !result.containsKey(item.id)) {
            runCatching {
                val query = LauncherApps.ShortcutQuery()
                    .setPackage(item.packageName)
                    .setShortcutIds(listOf(item.shortcutId))
                    .setQueryFlags(flags)
                val info = la.getShortcuts(query, Process.myUserHandle())?.firstOrNull()
                val drawable = info?.let {
                    runCatching { la.getShortcutIconDrawable(it, dpi) }.getOrNull()
                        ?: runCatching { la.getShortcutIconDrawable(it, 0) }.getOrNull()
                        ?: runCatching { la.getShortcutBadgedIconDrawable(it, dpi) }.getOrNull()
                }
                if (drawable != null) {
                    val raw = drawableToSoftwareBitmap(drawable, 192)
                    result[item.id] = if (item.colSpan == 1 && item.rowSpan == 1) {
                        trimSquareShortcutBitmap(raw)
                    } else {
                        raw
                    }
                }
            }
        } else if (item.type == HomeItemType.FOLDER) {
            for (child in item.children) {
                if (child.type != HomeItemType.SHORTCUT || result.containsKey(child.id)) continue
                runCatching {
                    val query = LauncherApps.ShortcutQuery()
                        .setPackage(child.packageName)
                        .setShortcutIds(listOf(child.shortcutId))
                        .setQueryFlags(flags)
                    val info = la.getShortcuts(query, Process.myUserHandle())?.firstOrNull()
                    val drawable = info?.let {
                        runCatching { la.getShortcutIconDrawable(it, dpi) }.getOrNull()
                            ?: runCatching { la.getShortcutIconDrawable(it, 0) }.getOrNull()
                            ?: runCatching { la.getShortcutBadgedIconDrawable(it, dpi) }.getOrNull()
                    }
                    if (drawable != null) {
                        result[child.id] = trimSquareShortcutBitmap(drawableToSoftwareBitmap(drawable, 192))
                    }
                }
            }
        }
    }
    result
}

private fun readPositiveSpan(bundle: Bundle?, vararg keys: String): Int? {
    if (bundle == null) return null
    for (k in keys) {
        val intVal = bundle.getInt(k, 0)
        if (intVal > 0) return intVal
        val strVal = bundle.getString(k)?.trim()?.toIntOrNull()
        if (strVal != null && strVal > 0) return strVal
    }
    return null
}

fun resolveWidgetCellSpan(
    context: Context,
    info: AppWidgetProviderInfo,
    maxCols: Int,
    maxRows: Int,
    extras: Bundle? = null
): Pair<Int, Int> {
    val opts = extras?.getBundle(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS) ?: extras
    if (opts != null) {
        val spanX = readPositiveSpan(opts, "spanX", "colSpan", "w", "-w", "cols", "width_cells", "targetCellWidth")
        val spanY = readPositiveSpan(opts, "spanY", "rowSpan", "h", "-h", "rows", "height_cells", "targetCellHeight")
        if (spanX != null && spanY != null) {
            return spanX.coerceIn(1, maxCols) to spanY.coerceIn(1, maxRows)
        }
        val optMinW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val optMinH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        if (optMinW > 0 && optMinH > 0) {
            val c = kotlin.math.round((optMinW + 30f) / 70f).toInt().coerceIn(1, maxCols)
            val r = kotlin.math.round((optMinH + 30f) / 70f).toInt().coerceIn(1, maxRows)
            return c to r
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val tcW = info.targetCellWidth
        val tcH = info.targetCellHeight
        if (tcW > 0 && tcH > 0) {
            return tcW.coerceIn(1, maxCols) to tcH.coerceIn(1, maxRows)
        }
    }
    val cols = if (info.minWidth > 0) {
        kotlin.math.round((info.minWidth + 30f) / 70f).toInt().coerceIn(1, maxCols)
    } else {
        1
    }
    val rows = if (info.minHeight > 0) {
        kotlin.math.round((info.minHeight + 30f) / 70f).toInt().coerceIn(1, maxRows)
    } else {
        1
    }
    return cols to rows
}

suspend fun loadInstalledWidgets(
    context: Context,
    maxCols: Int,
    maxRows: Int
): List<WidgetProviderEntry> = withContext(Dispatchers.IO) {
    val awm = AppWidgetManager.getInstance(context)
    val pm = context.packageManager
    val dpi = context.resources.displayMetrics.densityDpi
    runCatching {
        awm.installedProviders.map { info ->
            val pkg = info.provider.packageName
            val appLabel = runCatching {
                val ai = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(ai).toString()
            }.getOrDefault(pkg)
            val widgetLabel = info.loadLabel(pm)?.toString().orEmpty().ifBlank { appLabel }
            val previewDrawable = runCatching { info.loadPreviewImage(context, dpi) }.getOrNull()
                ?: runCatching { info.loadIcon(context, dpi) }.getOrNull()
                ?: runCatching { pm.getApplicationIcon(pkg) }.getOrNull()
            val preview = runCatching { previewDrawable?.let { drawableToSoftwareBitmap(it, 160) } }.getOrNull()
            val (cols, rows) = resolveWidgetCellSpan(context, info, maxCols, maxRows)
            WidgetProviderEntry(
                providerInfo = info,
                packageName = pkg,
                appLabel = appLabel,
                widgetLabel = widgetLabel,
                preview = preview,
                defaultColSpan = cols,
                defaultRowSpan = rows
            )
        }.sortedWith(compareBy({ it.appLabel.lowercase() }, { it.widgetLabel.lowercase() }))
    }.getOrDefault(emptyList())
}

suspend fun searchContacts(
    context: Context,
    query: String
): List<ContactEntry> = withContext(Dispatchers.IO) {
    if (query.isBlank() || !hasContactsPermission(context)) return@withContext emptyList()
    val results = mutableListOf<ContactEntry>()
    val seen = mutableSetOf<String>()
    runCatching {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%$query%")
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            selection,
            args,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext() && results.size < 5) {
                val id = cursor.getString(idIdx) ?: continue
                if (!seen.add(id)) continue
                val name = cursor.getString(nameIdx) ?: continue
                val num = cursor.getString(numIdx) ?: ""
                results += ContactEntry(id = id, name = name, phone = num)
            }
        }
    }
    results
}
