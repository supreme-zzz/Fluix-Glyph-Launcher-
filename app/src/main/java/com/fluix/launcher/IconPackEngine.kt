package com.fluix.launcher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import android.widget.ImageView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import kotlin.math.abs

data class IconPackInfo(
    val packageName: String,
    val label: String,
    val icon: Bitmap?
)

data class ParsedIconPack(
    val packageName: String,
    val resources: Resources,
    val componentMap: HashMap<String, String>,
    val packageFallbackMap: HashMap<String, String>,
    val scaleFactor: Float,
    val iconBacks: List<String>,
    val iconMask: String?,
    val iconUpon: String?
)

/**
 * Full 14-step Android Icon Pack theming pipeline (Icon Pack Studio compatible):
 * 1. Permission: QUERY_ALL_PACKAGES verification + manifest <queries>
 * 2. Discovery: queryIntentActivities across ADW/Nova/Apex/Go/Smart/Tesla theme intents
 * 3. Selection: Persisted via SharedPreferences (Prefs.selectedIconPackPackage)
 * 4. Access: PackageManager.getResourcesForApplication
 * 5. Parsing: XmlPullParser on res/xml/appfilter.xml and assets/appfilter.xml
 * 6. Mapping: HashMap<ComponentInfo, drawableName> + scale/iconback/iconmask/iconupon
 * 7. Lookup: Exact ComponentInfo{pkg/cls}, short-class expansion & package fallback
 * 8. Retrieval: getIdentifier + ResourcesCompat.getDrawable
 * 9. Scaling: <scale factor="..."/>
 * 10. Masking: <iconmask> via PorterDuffXfermode (auto DST_OUT / DST_IN detection)
 * 11. Layering: <iconback> & <iconupon>
 * 12. Compositing: Multi-layer Canvas + Bitmap synthesis
 * 13. Caching: android.util.LruCache<String, Bitmap>
 * 14. Rendering: Native ImageView (via Compose AndroidView with FIT_CENTER)
 */
object IconPackManager {

    private val ICON_PACK_INTENTS: List<Intent> = listOf(
        Intent("org.adw.launcher.THEMES"),
        Intent("com.novalauncher.THEME"),
        Intent("com.anddoes.launcher.THEME"),
        Intent("com.gau.go.launcherex.theme"),
        Intent("com.teslacoilsw.launcher.THEME"),
        Intent("ginlemon.smartlauncher.THEMES"),
        Intent(Intent.ACTION_MAIN).addCategory("com.anddoes.launcher.THEME"),
        Intent(Intent.ACTION_MAIN).addCategory("com.fede.launcher.THEME_ICONPACK"),
        Intent(Intent.ACTION_MAIN).addCategory("com.teslacoilsw.launcher.THEME")
    )

    // Step 13: Caching — LruCache keyed by "$packPackage|$componentName"
    private val bitmapCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L).toInt() / 8).coerceIn(8 * 1024, 48 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    @Volatile
    private var cachedParsedPack: ParsedIconPack? = null

    fun clearCache() {
        bitmapCache.evictAll()
        cachedParsedPack = null
    }

    // Step 1: Verify QUERY_ALL_PACKAGES permission capability
    fun hasPackageQueryPermission(context: Context): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.QUERY_ALL_PACKAGES
        ) == PackageManager.PERMISSION_GRANTED
        return granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.R || runCatching {
            val info = context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_PERMISSIONS
            )
            info.requestedPermissions?.contains(Manifest.permission.QUERY_ALL_PACKAGES) == true
        }.getOrDefault(true)
    }

    // Step 2: Discover installed icon packs (including Icon Pack Studio themes) via queryIntentActivities
    suspend fun discoverInstalledIconPacks(context: Context): List<IconPackInfo> =
        withContext(Dispatchers.IO) {
            hasPackageQueryPermission(context)
            val pm = context.packageManager
            val discovered = linkedMapOf<String, IconPackInfo>()

            for (probe in ICON_PACK_INTENTS) {
                val resolved = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.queryIntentActivities(
                            probe,
                            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        pm.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
                    }
                }.getOrDefault(emptyList())

                for (ri in resolved) {
                    val pkg = ri.activityInfo?.packageName ?: continue
                    if (pkg == context.packageName || discovered.containsKey(pkg)) continue
                    val label = runCatching { ri.loadLabel(pm)?.toString() }.getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: runCatching {
                            val ai = pm.getApplicationInfo(pkg, 0)
                            pm.getApplicationLabel(ai).toString()
                        }.getOrDefault(pkg)
                    val icon = runCatching {
                        ri.loadIcon(pm)?.let { drawableToSoftwareBitmap(it, 128) }
                    }.getOrNull()
                    discovered[pkg] = IconPackInfo(packageName = pkg, label = label, icon = icon)
                }
            }

            discovered.values.sortedBy { it.label.lowercase() }
        }

    // Steps 4, 5, 6: Access icon pack resources, parse appfilter.xml with XmlPullParser, build HashMap
    fun getOrLoadPack(context: Context, packPackage: String): ParsedIconPack? {
        if (packPackage.isBlank()) return null
        cachedParsedPack?.takeIf { it.packageName == packPackage }?.let { return it }

        val res = runCatching {
            // Step 4: Access icon pack resources via getResourcesForApplication
            context.packageManager.getResourcesForApplication(packPackage)
        }.getOrNull() ?: return null

        val componentMap = HashMap<String, String>(512)
        val packageFallbackMap = HashMap<String, String>(256)
        val iconBacks = mutableListOf<String>()
        var iconMask: String? = null
        var iconUpon: String? = null
        var scaleFactor = 1.0f

        // Step 5: Parse res/xml/appfilter.xml first, then fallback to assets/appfilter.xml (Icon Pack Studio)
        val xmlResId = res.getIdentifier("appfilter", "xml", packPackage)
        var parsedAny = false
        if (xmlResId != 0) {
            runCatching {
                res.getXml(xmlResId).use { parser ->
                    scaleFactor = parseAppFilterXml(
                        parser = parser,
                        componentMap = componentMap,
                        packageFallbackMap = packageFallbackMap,
                        iconBacks = iconBacks,
                        onMask = { iconMask = it },
                        onUpon = { iconUpon = it }
                    )
                    parsedAny = true
                }
            }
        }
        if (!parsedAny) {
            runCatching {
                res.assets.open("appfilter.xml").use { stream ->
                    val factory = XmlPullParserFactory.newInstance()
                    factory.isNamespaceAware = false
                    val parser = factory.newPullParser()
                    parser.setInput(stream, "UTF-8")
                    scaleFactor = parseAppFilterXml(
                        parser = parser,
                        componentMap = componentMap,
                        packageFallbackMap = packageFallbackMap,
                        iconBacks = iconBacks,
                        onMask = { iconMask = it },
                        onUpon = { iconUpon = it }
                    )
                }
            }
        }

        val parsed = ParsedIconPack(
            packageName = packPackage,
            resources = res,
            componentMap = componentMap,
            packageFallbackMap = packageFallbackMap,
            scaleFactor = scaleFactor,
            iconBacks = iconBacks,
            iconMask = iconMask,
            iconUpon = iconUpon
        )
        cachedParsedPack = parsed
        return parsed
    }

    private fun parseAppFilterXml(
        parser: XmlPullParser,
        componentMap: HashMap<String, String>,
        packageFallbackMap: HashMap<String, String>,
        iconBacks: MutableList<String>,
        onMask: (String) -> Unit,
        onUpon: (String) -> Unit
    ): Float {
        var scaleFactor = 1.0f
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                when (parser.name?.lowercase()) {
                    "item" -> {
                        val componentRaw = parser.getAttributeValue(null, "component")?.trim().orEmpty()
                        val drawableRaw = parser.getAttributeValue(null, "drawable")?.trim().orEmpty()
                        if (componentRaw.isNotEmpty() && drawableRaw.isNotEmpty()) {
                            // Step 6: Map ComponentInfo into HashMap
                            normalizeComponentKey(componentRaw).forEach { key ->
                                componentMap[key] = drawableRaw
                            }
                            extractPackageFromComponent(componentRaw)?.let { pkg ->
                                packageFallbackMap.putIfAbsent(pkg, drawableRaw)
                            }
                        }
                    }
                    "calendar" -> {
                        val componentRaw = parser.getAttributeValue(null, "component")?.trim().orEmpty()
                        val prefix = parser.getAttributeValue(null, "prefix")?.trim().orEmpty()
                        if (componentRaw.isNotEmpty() && prefix.isNotEmpty()) {
                            val dayOfMonth = java.util.Calendar.getInstance()
                                .get(java.util.Calendar.DAY_OF_MONTH)
                            val drawableName = "$prefix$dayOfMonth"
                            normalizeComponentKey(componentRaw).forEach { key ->
                                componentMap[key] = drawableName
                            }
                        }
                    }
                    "scale" -> {
                        val factorStr = parser.getAttributeValue(null, "factor")
                        factorStr?.toFloatOrNull()?.let { f ->
                            if (f in 0.25f..1.5f) scaleFactor = f
                        }
                    }
                    "iconback" -> {
                        for (i in 0 until parser.attributeCount) {
                            val valStr = parser.getAttributeValue(i)?.trim().orEmpty()
                            if (valStr.isNotEmpty()) iconBacks += valStr
                        }
                    }
                    "iconmask" -> {
                        val img = parser.getAttributeValue(null, "img1")
                            ?: parser.getAttributeValue(null, "img")
                            ?: (0 until parser.attributeCount).firstNotNullOfOrNull { idx ->
                                parser.getAttributeValue(idx)?.trim()?.takeIf { it.isNotEmpty() }
                            }
                        if (!img.isNullOrBlank()) onMask(img)
                    }
                    "iconupon" -> {
                        val img = parser.getAttributeValue(null, "img1")
                            ?: parser.getAttributeValue(null, "img")
                            ?: (0 until parser.attributeCount).firstNotNullOfOrNull { idx ->
                                parser.getAttributeValue(idx)?.trim()?.takeIf { it.isNotEmpty() }
                            }
                        if (!img.isNullOrBlank()) onUpon(img)
                    }
                }
            }
            eventType = parser.next()
        }
        return scaleFactor
    }

    private fun extractInnerComponent(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("ComponentInfo{") && trimmed.endsWith("}")) {
            trimmed.substring("ComponentInfo{".length, trimmed.length - 1).trim()
        } else {
            trimmed
        }
    }

    private fun normalizeComponentKey(raw: String): List<String> {
        val inner = extractInnerComponent(raw)
        if (!inner.contains('/')) return listOf(inner, inner.lowercase())
        val slash = inner.indexOf('/')
        val pkg = inner.substring(0, slash)
        val cls = inner.substring(slash + 1)
        val expanded = if (cls.startsWith(".")) "$pkg$cls" else cls
        val keys = linkedSetOf(
            "ComponentInfo{$pkg/$expanded}",
            "$pkg/$expanded",
            "$pkg/$cls",
            "ComponentInfo{$pkg/$expanded}".lowercase(),
            "$pkg/$expanded".lowercase()
        )
        return keys.toList()
    }

    private fun extractPackageFromComponent(raw: String): String? {
        val inner = extractInnerComponent(raw)
        val slash = inner.indexOf('/')
        return if (slash > 0) inner.substring(0, slash) else null
    }

    // Step 8: Retrieve drawable from pack resources with getIdentifier / getDrawable
    private fun loadPackDrawable(pack: ParsedIconPack, drawableName: String): Drawable? {
        val clean = drawableName.substringBeforeLast('.').trim()
        if (clean.isEmpty()) return null
        val resId = pack.resources.getIdentifier(clean, "drawable", pack.packageName)
            .takeIf { it != 0 }
            ?: pack.resources.getIdentifier(clean, "mipmap", pack.packageName)
        if (resId == 0) return null
        return runCatching {
            ResourcesCompat.getDrawable(pack.resources, resId, null)
        }.getOrNull()
    }

    // Steps 7–13: Lookup, Retrieve, Scale, Mask (PorterDuffXfermode), Layer, Composite & LruCache
    fun themeAppIcon(
        context: Context,
        packPackage: String,
        packageName: String,
        componentName: String,
        fallbackBitmap: Bitmap,
        outputSizePx: Int = 192
    ): Bitmap {
        if (packPackage.isBlank()) return fallbackBitmap

        val cacheKey = "$packPackage|$componentName"
        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }

        val pack = getOrLoadPack(context, packPackage) ?: return fallbackBitmap

        // Step 7: Lookup using ComponentInfo variants
        val lookupKeys = normalizeComponentKey("ComponentInfo{$componentName}")
        val matchedDrawableName = lookupKeys.firstNotNullOfOrNull { pack.componentMap[it] }
            ?: pack.packageFallbackMap[packageName]

        // Step 8: Retrieve themed icon drawable if mapped
        if (matchedDrawableName != null) {
            val packDrawable = loadPackDrawable(pack, matchedDrawableName)
            if (packDrawable != null) {
                val direct = drawableToSoftwareBitmap(packDrawable, outputSizePx)
                bitmapCache.put(cacheKey, direct)
                return direct
            }
        }

        // Steps 9–12: Unthemed / Icon-pack-masked icon synthesis (Scale + Mask + Layer + Composite)
        val composited = compositeIconWithMaskAndLayers(
            pack = pack,
            packageName = packageName,
            sourceIcon = fallbackBitmap,
            sizePx = outputSizePx
        )
        bitmapCache.put(cacheKey, composited)
        return composited
    }

    private fun compositeIconWithMaskAndLayers(
        pack: ParsedIconPack,
        packageName: String,
        sourceIcon: Bitmap,
        sizePx: Int
    ): Bitmap {
        val safeSource = ensureSoftwareBitmap(sourceIcon)
        val hasLayers = pack.iconBacks.isNotEmpty() || pack.iconMask != null || pack.iconUpon != null || abs(pack.scaleFactor - 1f) > 0.01f
        if (!hasLayers) return safeSource

        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val filterPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        // Step 11a: Draw <iconback> underneath
        if (pack.iconBacks.isNotEmpty()) {
            val backIdx = abs(packageName.hashCode()) % pack.iconBacks.size
            val backDrawable = loadPackDrawable(pack, pack.iconBacks[backIdx])
            if (backDrawable != null) {
                val backBmp = drawableToSoftwareBitmap(backDrawable, sizePx)
                canvas.drawBitmap(backBmp, null, Rect(0, 0, sizePx, sizePx), filterPaint)
            }
        }

        // Step 9 & Step 10: Scale original icon + apply <iconmask> with PorterDuffXfermode
        val iconLayer = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val iconCanvas = Canvas(iconLayer)

        val scale = pack.scaleFactor.coerceIn(0.35f, 1.35f)
        val scaledSide = (sizePx * scale).toInt().coerceAtLeast(8)
        val offset = (sizePx - scaledSide) / 2
        val dstRect = Rect(offset, offset, offset + scaledSide, offset + scaledSide)
        iconCanvas.drawBitmap(safeSource, null, dstRect, filterPaint)

        pack.iconMask?.let { maskName ->
            loadPackDrawable(pack, maskName)?.let { maskDrawable ->
                val maskBmp = drawableToSoftwareBitmap(maskDrawable, sizePx)
                val xferMode = detectMaskXferMode(maskBmp)
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    xfermode = PorterDuffXfermode(xferMode)
                }
                iconCanvas.drawBitmap(maskBmp, null, Rect(0, 0, sizePx, sizePx), maskPaint)
            }
        }

        // Step 12: Composite masked icon layer onto canvas
        canvas.drawBitmap(iconLayer, 0f, 0f, filterPaint)

        // Step 11b: Draw <iconupon> overlay above
        pack.iconUpon?.let { uponName ->
            loadPackDrawable(pack, uponName)?.let { uponDrawable ->
                val uponBmp = drawableToSoftwareBitmap(uponDrawable, sizePx)
                canvas.drawBitmap(uponBmp, null, Rect(0, 0, sizePx, sizePx), filterPaint)
            }
        }

        return out
    }

    /**
     * ADW/Nova packs commonly ship either:
     * - White opaque center + transparent corners -> PorterDuff.Mode.DST_IN
     * - Transparent center + opaque corners (cutout stencil, e.g. Icon Pack Studio) -> PorterDuff.Mode.DST_OUT
     */
    private fun detectMaskXferMode(maskBmp: Bitmap): PorterDuff.Mode {
        val w = maskBmp.width
        val h = maskBmp.height
        if (w < 4 || h < 4) return PorterDuff.Mode.DST_IN
        val cornerAlpha = (maskBmp.getPixel(1, 1) ushr 24) and 0xFF
        val centerAlpha = (maskBmp.getPixel(w / 2, h / 2) ushr 24) and 0xFF
        return if (cornerAlpha > centerAlpha) PorterDuff.Mode.DST_OUT else PorterDuff.Mode.DST_IN
    }
}

/**
 * Step 14: Render final icon bitmap inside native android.widget.ImageView
 */
@Composable
fun ThemedIconImageView(
    bitmap: Bitmap,
    contentDescription: String,
    modifier: Modifier = Modifier,
    scaleType: ImageView.ScaleType = ImageView.ScaleType.FIT_CENTER
) {
    AndroidView(
        factory = { ctx ->
            ImageView(ctx).apply {
                this.scaleType = scaleType
                this.adjustViewBounds = true
                setPadding(0, 0, 0, 0)
                setImageBitmap(bitmap)
                this.contentDescription = contentDescription
            }
        },
        update = { view ->
            if (view.scaleType != scaleType) view.scaleType = scaleType
            view.setImageBitmap(bitmap)
            view.contentDescription = contentDescription
        },
        modifier = modifier
    )
}
