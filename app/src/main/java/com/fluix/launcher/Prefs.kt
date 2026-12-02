package com.fluix.launcher

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

const val HOME_GRID_COLS = 5
const val HOME_GRID_ROWS = 6

enum class AnimStyle(val key: String, val label: String) {
    FLUID("fluid", "Fluid"),
    SOFT("soft", "Soft"),
    SHARP("sharp", "Sharp"),
    BOUNCE("bounce", "Bounce");

    companion object {
        fun fromKey(key: String?): AnimStyle =
            entries.firstOrNull { it.key == key } ?: FLUID
    }
}

enum class IconShape(val key: String, val label: String) {
    CIRCLE("circle", "Circle"),
    SQUIRCLE("squircle", "Squircle"),
    SQUARE("square", "Square");

    companion object {
        fun fromKey(key: String?): IconShape =
            entries.firstOrNull { it.key == key } ?: SQUIRCLE
    }
}

enum class TimeBucket(val key: String) {
    NIGHT("night"),
    MORNING("morning"),
    AFTERNOON("afternoon"),
    EVENING("evening");

    companion object {
        fun current(): TimeBucket {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            return when (hour) {
                in 5..11 -> MORNING
                in 12..16 -> AFTERNOON
                in 17..21 -> EVENING
                else -> NIGHT
            }
        }
    }
}

enum class HomeItemType(val key: String) {
    APP("app"),
    SHORTCUT("shortcut"),
    WIDGET("widget");

    companion object {
        fun fromKey(key: String?): HomeItemType =
            entries.firstOrNull { it.key == key } ?: SHORTCUT
    }
}

data class HomeItem(
    val id: String,
    val type: HomeItemType,
    val packageName: String,
    val componentName: String = "",
    val shortcutId: String = "",
    val appWidgetId: Int = -1,
    val label: String = "",
    val row: Int = 0,
    val col: Int = 0
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type.key)
        put("packageName", packageName)
        put("componentName", componentName)
        put("shortcutId", shortcutId)
        put("appWidgetId", appWidgetId)
        put("label", label)
        put("row", row)
        put("col", col)
    }

    companion object {
        fun fromJson(obj: JSONObject): HomeItem? {
            val id = obj.optString("id", "")
            val pkg = obj.optString("packageName", "")
            if (id.isBlank() || pkg.isBlank()) return null
            return HomeItem(
                id = id,
                type = HomeItemType.fromKey(obj.optString("type")),
                packageName = pkg,
                componentName = obj.optString("componentName", ""),
                shortcutId = obj.optString("shortcutId", ""),
                appWidgetId = obj.optInt("appWidgetId", -1),
                label = obj.optString("label", ""),
                row = obj.optInt("row", 0).coerceAtLeast(0),
                col = obj.optInt("col", 0).coerceIn(0, HOME_GRID_COLS - 1)
            )
        }
    }
}

data class PinnedEntry(
    val packageName: String,
    val shortcutId: String
) {
    fun encode(): String = "$packageName\u0001$shortcutId"

    companion object {
        fun decode(raw: String): PinnedEntry? {
            val idx = raw.indexOf('\u0001')
            if (idx <= 0) return null
            val pkg = raw.substring(0, idx)
            val id = raw.substring(idx + 1)
            return PinnedEntry(pkg, id)
        }
    }
}

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("fluix_prefs", Context.MODE_PRIVATE)

    var firstLaunchDone: Boolean
        get() = sp.getBoolean("first_launch_done", false)
        set(v) = sp.edit().putBoolean("first_launch_done", v).apply()

    var shortcutPinningEnabled: Boolean
        get() = sp.getBoolean("shortcut_pinning_enabled", true)
        set(v) = sp.edit().putBoolean("shortcut_pinning_enabled", v).apply()

    var animStyle: AnimStyle
        get() = AnimStyle.fromKey(sp.getString("anim_style", AnimStyle.FLUID.key))
        set(v) = sp.edit().putString("anim_style", v.key).apply()

    var animIntensity: Float
        get() = sp.getFloat("anim_intensity", 1.0f).coerceIn(0.3f, 2.0f)
        set(v) = sp.edit().putFloat("anim_intensity", v.coerceIn(0.3f, 2.0f)).apply()

    var lightweightMode: Boolean
        get() = sp.getBoolean("lightweight_mode", false)
        set(v) = sp.edit().putBoolean("lightweight_mode", v).apply()

    var accentHue: Float
        get() = sp.getFloat("accent_hue", 210f).coerceIn(0f, 360f)
        set(v) = sp.edit().putFloat("accent_hue", v.coerceIn(0f, 360f)).apply()

    var accentSaturation: Float
        get() = sp.getFloat("accent_saturation", 0f).coerceIn(0f, 1f)
        set(v) = sp.edit().putFloat("accent_saturation", v.coerceIn(0f, 1f)).apply()

    var drawerAlpha: Float
        get() = sp.getFloat("drawer_alpha", 0.85f).coerceIn(0.25f, 0.98f)
        set(v) = sp.edit().putFloat("drawer_alpha", v.coerceIn(0.25f, 0.98f)).apply()

    var drawerBlur: Int
        get() = sp.getInt("drawer_blur", 40).coerceIn(0, 80)
        set(v) = sp.edit().putInt("drawer_blur", v.coerceIn(0, 80)).apply()

    var iconShape: IconShape
        get() = IconShape.fromKey(sp.getString("icon_shape", IconShape.SQUIRCLE.key))
        set(v) = sp.edit().putString("icon_shape", v.key).apply()

    var otaSha: String
        get() = sp.getString("ota_sha", "") ?: ""
        set(v) = sp.edit().putString("ota_sha", v).apply()

    fun accentColor(): Color {
        if (accentSaturation <= 0.01f) return Color.White
        return Color.hsl(accentHue, accentSaturation, 0.60f)
    }

    fun privatePackages(): Set<String> =
        sp.getStringSet("private_packages", emptySet())?.toSet() ?: emptySet()

    fun togglePrivate(packageName: String) {
        val next = privatePackages().toMutableSet()
        if (!next.add(packageName)) {
            next.remove(packageName)
        }
        sp.edit().putStringSet("private_packages", next).apply()
    }

    fun clearPrivate() {
        sp.edit().putStringSet("private_packages", emptySet()).apply()
    }

    // ---- Home Grid Items (Apps, Shortcuts, 1x1 Widgets) with Top-Leftmost Placement ----

    fun homeItems(): List<HomeItem> {
        val raw = sp.getString("home_items_json", null)
        if (raw != null) {
            val out = mutableListOf<HomeItem>()
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    HomeItem.fromJson(arr.getJSONObject(i))?.let(out::add)
                }
            }
            return out.sortedWith(compareBy({ it.row }, { it.col }))
        }
        // Migrate legacy pinned_shortcuts_json once if present
        val legacy = pinnedShortcuts()
        if (legacy.isEmpty()) return emptyList()
        val migrated = mutableListOf<HomeItem>()
        for (pin in legacy) {
            val (r, c) = findTopLeftAvailableSlot(migrated)
            migrated += HomeItem(
                id = "shortcut:${pin.encode()}",
                type = HomeItemType.SHORTCUT,
                packageName = pin.packageName,
                shortcutId = pin.shortcutId,
                label = pin.shortcutId,
                row = r,
                col = c
            )
        }
        saveHomeItems(migrated)
        return migrated
    }

    private fun saveHomeItems(items: List<HomeItem>) {
        val arr = JSONArray()
        items.forEach { arr.put(it.toJson()) }
        sp.edit().putString("home_items_json", arr.toString()).apply()
    }

    fun findTopLeftAvailableSlot(items: List<HomeItem>): Pair<Int, Int> {
        val occupied = items.map { it.row to it.col }.toSet()
        for (r in 0 until HOME_GRID_ROWS) {
            for (c in 0 until HOME_GRID_COLS) {
                if ((r to c) !in occupied) return r to c
            }
        }
        val nextRow = (items.maxOfOrNull { it.row } ?: (HOME_GRID_ROWS - 1)) + 1
        return nextRow to 0
    }

    fun hasHomeApp(componentName: String): Boolean =
        homeItems().any { it.type == HomeItemType.APP && it.componentName == componentName }

    fun addHomeApp(packageName: String, componentName: String, label: String): Boolean {
        val current = homeItems().toMutableList()
        val itemId = "app:$componentName"
        if (current.any { it.id == itemId }) return false
        val (r, c) = findTopLeftAvailableSlot(current)
        current.add(
            HomeItem(
                id = itemId,
                type = HomeItemType.APP,
                packageName = packageName,
                componentName = componentName,
                label = label,
                row = r,
                col = c
            )
        )
        saveHomeItems(current)
        return true
    }

    fun addHomeShortcut(packageName: String, shortcutId: String, label: String): Boolean {
        val current = homeItems().toMutableList()
        val itemId = "shortcut:$packageName\u0001$shortcutId"
        if (current.any { it.id == itemId }) return false
        val (r, c) = findTopLeftAvailableSlot(current)
        current.add(
            HomeItem(
                id = itemId,
                type = HomeItemType.SHORTCUT,
                packageName = packageName,
                shortcutId = shortcutId,
                label = label,
                row = r,
                col = c
            )
        )
        saveHomeItems(current)
        addPinnedShortcut(packageName, shortcutId)
        return true
    }

    fun addHomeWidget(appWidgetId: Int, packageName: String, label: String) {
        val current = homeItems().toMutableList()
        val itemId = "widget:$appWidgetId"
        if (current.any { it.id == itemId }) return
        val (r, c) = findTopLeftAvailableSlot(current)
        current.add(
            HomeItem(
                id = itemId,
                type = HomeItemType.WIDGET,
                packageName = packageName,
                appWidgetId = appWidgetId,
                label = label,
                row = r,
                col = c
            )
        )
        saveHomeItems(current)
    }

    fun moveHomeItem(itemId: String, targetRow: Int, targetCol: Int) {
        val current = homeItems().toMutableList()
        val idx = current.indexOfFirst { it.id == itemId }
        if (idx < 0) return
        val safeRow = targetRow.coerceIn(0, HOME_GRID_ROWS - 1)
        val safeCol = targetCol.coerceIn(0, HOME_GRID_COLS - 1)
        val occupantIdx = current.indexOfFirst { it.row == safeRow && it.col == safeCol && it.id != itemId }
        val moving = current[idx]
        if (occupantIdx >= 0) {
            val occupant = current[occupantIdx]
            current[occupantIdx] = occupant.copy(row = moving.row, col = moving.col)
        }
        current[idx] = moving.copy(row = safeRow, col = safeCol)
        saveHomeItems(current)
    }

    fun removeHomeItem(itemId: String) {
        val current = homeItems()
        val target = current.firstOrNull { it.id == itemId }
        val next = current.filterNot { it.id == itemId }
        saveHomeItems(next)
        if (target?.type == HomeItemType.SHORTCUT) {
            removePinnedShortcut(PinnedEntry(target.packageName, target.shortcutId))
        }
    }

    fun clearHomeItems() {
        saveHomeItems(emptyList())
        savePins(emptyList())
    }

    fun pinnedShortcuts(): List<PinnedEntry> {
        val raw = sp.getString("pinned_shortcuts_json", "[]") ?: "[]"
        val out = mutableListOf<PinnedEntry>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                PinnedEntry.decode(arr.getString(i))?.let(out::add)
            }
        }
        return out
    }

    fun addPinnedShortcut(packageName: String, shortcutId: String) {
        val list = pinnedShortcuts().toMutableList()
        val entry = PinnedEntry(packageName, shortcutId)
        if (list.none { it.packageName == packageName && it.shortcutId == shortcutId }) {
            list.add(entry)
            savePins(list)
        }
    }

    fun removePinnedShortcut(entry: PinnedEntry) {
        val list = pinnedShortcuts().filterNot {
            it.packageName == entry.packageName && it.shortcutId == entry.shortcutId
        }
        savePins(list)
    }

    private fun savePins(list: List<PinnedEntry>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.encode()) }
        sp.edit().putString("pinned_shortcuts_json", arr.toString()).apply()
    }

    fun recordLaunch(packageName: String, bucket: TimeBucket = TimeBucket.current()) {
        val root = loadUsageJson()
        val bucketObj = root.optJSONObject(bucket.key) ?: JSONObject()
        val next = bucketObj.optInt(packageName, 0) + 1
        bucketObj.put(packageName, next)
        root.put(bucket.key, bucketObj)
        sp.edit().putString("usage_counts_json", root.toString()).apply()
    }

    fun topSuggestions(
        availablePackages: Set<String>,
        limit: Int = 5,
        bucket: TimeBucket = TimeBucket.current()
    ): List<String> {
        val root = loadUsageJson()
        val bucketObj = root.optJSONObject(bucket.key) ?: return emptyList()
        val scores = mutableListOf<Pair<String, Int>>()
        val keys = bucketObj.keys()
        while (keys.hasNext()) {
            val pkg = keys.next()
            if (pkg in availablePackages) {
                scores += pkg to bucketObj.optInt(pkg, 0)
            }
        }
        return scores.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    private fun loadUsageJson(): JSONObject {
        val raw = sp.getString("usage_counts_json", "{}") ?: "{}"
        return runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
    }

    fun exportJson(): String {
        val obj = JSONObject()
        obj.put("shortcutPinningEnabled", shortcutPinningEnabled)
        obj.put("animStyle", animStyle.key)
        obj.put("animIntensity", animIntensity.toDouble())
        obj.put("lightweightMode", lightweightMode)
        obj.put("accentHue", accentHue.toDouble())
        obj.put("accentSaturation", accentSaturation.toDouble())
        obj.put("drawerAlpha", drawerAlpha.toDouble())
        obj.put("drawerBlur", drawerBlur)
        obj.put("iconShape", iconShape.key)
        obj.put("privatePackages", JSONArray(privatePackages().toList()))
        obj.put("pinnedShortcuts", JSONArray(pinnedShortcuts().map { it.encode() }))
        val homeArr = JSONArray()
        homeItems().forEach { homeArr.put(it.toJson()) }
        obj.put("homeItems", homeArr)
        return obj.toString(2)
    }

    fun importJson(raw: String): Boolean = runCatching {
        val obj = JSONObject(raw)
        if (obj.has("shortcutPinningEnabled")) {
            shortcutPinningEnabled = obj.getBoolean("shortcutPinningEnabled")
        }
        if (obj.has("animStyle")) animStyle = AnimStyle.fromKey(obj.getString("animStyle"))
        if (obj.has("animIntensity")) animIntensity = obj.getDouble("animIntensity").toFloat()
        if (obj.has("lightweightMode")) lightweightMode = obj.getBoolean("lightweightMode")
        if (obj.has("accentHue")) accentHue = obj.getDouble("accentHue").toFloat()
        if (obj.has("accentSaturation")) accentSaturation = obj.getDouble("accentSaturation").toFloat()
        if (obj.has("drawerAlpha")) drawerAlpha = obj.getDouble("drawerAlpha").toFloat()
        if (obj.has("drawerBlur")) drawerBlur = obj.getInt("drawerBlur")
        if (obj.has("iconShape")) iconShape = IconShape.fromKey(obj.getString("iconShape"))
        if (obj.has("privatePackages")) {
            val arr = obj.getJSONArray("privatePackages")
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) set += arr.getString(i)
            sp.edit().putStringSet("private_packages", set).apply()
        }
        if (obj.has("pinnedShortcuts")) {
            val arr = obj.getJSONArray("pinnedShortcuts")
            sp.edit().putString("pinned_shortcuts_json", arr.toString()).apply()
        }
        if (obj.has("homeItems")) {
            val arr = obj.getJSONArray("homeItems")
            val imported = mutableListOf<HomeItem>()
            for (i in 0 until arr.length()) {
                HomeItem.fromJson(arr.getJSONObject(i))?.let(imported::add)
            }
            saveHomeItems(imported)
        }
        true
    }.getOrDefault(false)
}
