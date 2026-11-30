package com.fluix.launcher

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

enum class GestureAction(val key: String, val label: String) {
    DRAWER("drawer", "Drawer"),
    NOTIFICATIONS("notifications", "Notifications"),
    LOCK("lock", "Lock"),
    QUICK_SETTINGS("quick_settings", "Quick settings"),
    NONE("none", "None");

    companion object {
        fun fromKey(key: String?): GestureAction =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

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

    var gesturesEnabled: Boolean
        get() = sp.getBoolean("gestures_enabled", true)
        set(v) = sp.edit().putBoolean("gestures_enabled", v).apply()

    var swipeUp: GestureAction
        get() = GestureAction.fromKey(sp.getString("swipe_up", GestureAction.DRAWER.key))
        set(v) = sp.edit().putString("swipe_up", v.key).apply()

    var swipeDown: GestureAction
        get() = GestureAction.fromKey(sp.getString("swipe_down", GestureAction.NOTIFICATIONS.key))
        set(v) = sp.edit().putString("swipe_down", v.key).apply()

    var doubleTap: GestureAction
        get() = GestureAction.fromKey(sp.getString("double_tap", GestureAction.LOCK.key))
        set(v) = sp.edit().putString("double_tap", v.key).apply()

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
        limit: Int = 4,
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
        obj.put("gesturesEnabled", gesturesEnabled)
        obj.put("swipeUp", swipeUp.key)
        obj.put("swipeDown", swipeDown.key)
        obj.put("doubleTap", doubleTap.key)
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
        return obj.toString(2)
    }

    fun importJson(raw: String): Boolean = runCatching {
        val obj = JSONObject(raw)
        if (obj.has("gesturesEnabled")) gesturesEnabled = obj.getBoolean("gesturesEnabled")
        if (obj.has("swipeUp")) swipeUp = GestureAction.fromKey(obj.getString("swipeUp"))
        if (obj.has("swipeDown")) swipeDown = GestureAction.fromKey(obj.getString("swipeDown"))
        if (obj.has("doubleTap")) doubleTap = GestureAction.fromKey(obj.getString("doubleTap"))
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
        true
    }.getOrDefault(false)
}
