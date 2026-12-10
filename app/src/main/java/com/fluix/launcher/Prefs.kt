package com.fluix.launcher

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

const val HOME_GRID_COLS = 4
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

enum class SwipeDownAction(val key: String, val label: String) {
    NOTIFICATIONS("notifications", "Notifications"),
    SEARCH("search", "Search");

    companion object {
        fun fromKey(key: String?): SwipeDownAction =
            entries.firstOrNull { it.key == key } ?: NOTIFICATIONS
    }
}

enum class DrawerGrouping(val key: String, val label: String) {
    FLAT("flat", "Standard"),
    CATEGORIES("categories", "Categories");

    companion object {
        fun fromKey(key: String?): DrawerGrouping =
            entries.firstOrNull { it.key == key } ?: FLAT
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
    WIDGET("widget"),
    FOLDER("folder");

    companion object {
        fun fromKey(key: String?): HomeItemType =
            entries.firstOrNull { it.key == key } ?: SHORTCUT
    }
}

data class HomeFolderChild(
    val id: String,
    val type: HomeItemType,
    val packageName: String,
    val componentName: String = "",
    val shortcutId: String = "",
    val shortcutIntentUri: String = "",
    val customIconPath: String = "",
    val label: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type.key)
        put("packageName", packageName)
        put("componentName", componentName)
        put("shortcutId", shortcutId)
        put("shortcutIntentUri", shortcutIntentUri)
        put("customIconPath", customIconPath)
        put("label", label)
    }

    companion object {
        fun fromJson(obj: JSONObject): HomeFolderChild? {
            val id = obj.optString("id", "")
            val pkg = obj.optString("packageName", "")
            if (id.isBlank() || pkg.isBlank()) return null
            return HomeFolderChild(
                id = id,
                type = HomeItemType.fromKey(obj.optString("type")),
                packageName = pkg,
                componentName = obj.optString("componentName", ""),
                shortcutId = obj.optString("shortcutId", ""),
                shortcutIntentUri = obj.optString("shortcutIntentUri", ""),
                customIconPath = obj.optString("customIconPath", ""),
                label = obj.optString("label", "")
            )
        }
    }
}

data class HomeItem(
    val id: String,
    val type: HomeItemType,
    val packageName: String,
    val componentName: String = "",
    val shortcutId: String = "",
    val shortcutIntentUri: String = "",
    val customIconPath: String = "",
    val appWidgetId: Int = -1,
    val label: String = "",
    val page: Int = 0,
    val row: Int = 0,
    val col: Int = 0,
    val colSpan: Int = 1,
    val rowSpan: Int = 1,
    val isDock: Boolean = false,
    val children: List<HomeFolderChild> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type.key)
        put("packageName", packageName)
        put("componentName", componentName)
        put("shortcutId", shortcutId)
        put("shortcutIntentUri", shortcutIntentUri)
        put("customIconPath", customIconPath)
        put("appWidgetId", appWidgetId)
        put("label", label)
        put("page", page)
        put("row", row)
        put("col", col)
        put("colSpan", colSpan)
        put("rowSpan", rowSpan)
        put("isDock", isDock)
        if (children.isNotEmpty()) {
            val arr = JSONArray()
            children.forEach { arr.put(it.toJson()) }
            put("children", arr)
        }
    }

    companion object {
        fun fromJson(obj: JSONObject): HomeItem? {
            val id = obj.optString("id", "")
            val pkg = obj.optString("packageName", "")
            if (id.isBlank() || pkg.isBlank()) return null
            val childList = mutableListOf<HomeFolderChild>()
            val childArr = obj.optJSONArray("children")
            if (childArr != null) {
                for (i in 0 until childArr.length()) {
                    HomeFolderChild.fromJson(childArr.getJSONObject(i))?.let(childList::add)
                }
            }
            return HomeItem(
                id = id,
                type = HomeItemType.fromKey(obj.optString("type")),
                packageName = pkg,
                componentName = obj.optString("componentName", ""),
                shortcutId = obj.optString("shortcutId", ""),
                shortcutIntentUri = obj.optString("shortcutIntentUri", ""),
                customIconPath = obj.optString("customIconPath", ""),
                appWidgetId = obj.optInt("appWidgetId", -1),
                label = obj.optString("label", ""),
                page = obj.optInt("page", 0).coerceAtLeast(0),
                row = obj.optInt("row", 0).coerceAtLeast(0),
                col = obj.optInt("col", 0).coerceAtLeast(0),
                colSpan = obj.optInt("colSpan", 1).coerceIn(1, 6),
                rowSpan = obj.optInt("rowSpan", 1).coerceIn(1, 7),
                isDock = obj.optBoolean("isDock", false),
                children = childList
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
            return PinnedEntry(raw.substring(0, idx), raw.substring(idx + 1))
        }
    }
}

data class GridSlotTarget(val page: Int, val row: Int, val col: Int)

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("fluix_prefs", Context.MODE_PRIVATE)

    init {
        if (!sp.getBoolean("mono_default_migrated_v2", false)) {
            sp.edit()
                .putFloat("accent_hue", 210f)
                .putFloat("accent_saturation", 0f)
                .putBoolean("mono_default_migrated_v2", true)
                .apply()
        }
        if (!sp.getBoolean("grid_4col_migrated_v1", false)) {
            sp.edit()
                .putInt("home_cols", HOME_GRID_COLS)
                .putBoolean("grid_4col_migrated_v1", true)
                .apply()
            val existing = homeItems()
            val needsClamp = existing.any { !it.isDock && (it.col + it.colSpan > HOME_GRID_COLS) }
            if (needsClamp) {
                val relocated = mutableListOf<HomeItem>()
                for (item in existing) {
                    if (item.isDock || item.col + item.colSpan <= HOME_GRID_COLS) {
                        relocated += item
                    } else {
                        val safeSpan = item.colSpan.coerceIn(1, HOME_GRID_COLS)
                        val safeCol = item.col.coerceIn(0, HOME_GRID_COLS - safeSpan)
                        val target = if (canPlaceAt(relocated, item.page, item.row, safeCol, safeSpan, item.rowSpan)) {
                            GridSlotTarget(item.page, item.row, safeCol)
                        } else {
                            findTopLeftAvailableSlot(relocated, preferredPage = item.page, colSpan = safeSpan, rowSpan = item.rowSpan)
                        }
                        relocated += item.copy(page = target.page, row = target.row, col = target.col, colSpan = safeSpan)
                    }
                }
                saveHomeItems(relocated)
            }
        }
    }

    var firstLaunchDone: Boolean
        get() = sp.getBoolean("first_launch_done", false)
        set(v) = sp.edit().putBoolean("first_launch_done", v).apply()

    var shortcutPinningEnabled: Boolean
        get() = sp.getBoolean("shortcut_pinning_enabled", true)
        set(v) = sp.edit().putBoolean("shortcut_pinning_enabled", v).apply()

    var homeCols: Int
        get() = sp.getInt("home_cols", HOME_GRID_COLS).coerceIn(4, 6)
        set(v) = sp.edit().putInt("home_cols", v.coerceIn(4, 6)).apply()

    var homeRows: Int
        get() = sp.getInt("home_rows", HOME_GRID_ROWS).coerceIn(5, 7)
        set(v) = sp.edit().putInt("home_rows", v.coerceIn(5, 7)).apply()

    var homePageCount: Int
        get() = sp.getInt("home_page_count", 1).coerceIn(1, 5)
        set(v) = sp.edit().putInt("home_page_count", v.coerceIn(1, 5)).apply()

    var defaultHomePage: Int
        get() = sp.getInt("default_home_page", 0).coerceIn(0, (homePageCount - 1).coerceAtLeast(0))
        set(v) = sp.edit().putInt("default_home_page", v.coerceIn(0, (homePageCount - 1).coerceAtLeast(0))).apply()

    var dockEnabled: Boolean
        get() = sp.getBoolean("dock_enabled", true)
        set(v) = sp.edit().putBoolean("dock_enabled", v).apply()

    var invisibleDock: Boolean
        get() = sp.getBoolean("invisible_dock", false)
        set(v) = sp.edit().putBoolean("invisible_dock", v).apply()

    var appSizePercent: Int
        get() = sp.getInt("app_size_percent", 100).coerceIn(85, 200)
        set(v) = sp.edit().putInt("app_size_percent", v.coerceIn(85, 200)).apply()

    var notificationBadgesEnabled: Boolean
        get() = sp.getBoolean("notification_badges_enabled", true)
        set(v) = sp.edit().putBoolean("notification_badges_enabled", v).apply()

    var contactsSearchEnabled: Boolean
        get() = sp.getBoolean("contacts_search_enabled", true)
        set(v) = sp.edit().putBoolean("contacts_search_enabled", v).apply()

    var swipeDownAction: SwipeDownAction
        get() = SwipeDownAction.fromKey(sp.getString("swipe_down_action", SwipeDownAction.NOTIFICATIONS.key))
        set(v) = sp.edit().putString("swipe_down_action", v.key).apply()

    var drawerGrouping: DrawerGrouping
        get() = DrawerGrouping.fromKey(sp.getString("drawer_grouping", DrawerGrouping.FLAT.key))
        set(v) = sp.edit().putString("drawer_grouping", v.key).apply()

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

    var selectedIconPackPackage: String
        get() = sp.getString("selected_icon_pack", "") ?: ""
        set(v) = sp.edit().putString("selected_icon_pack", v.trim()).apply()

    var otaSha: String
        get() = sp.getString("ota_sha", "") ?: ""
        set(v) = sp.edit().putString("ota_sha", v).apply()

    var privateBiometricEnabled: Boolean
        get() = sp.getBoolean("private_biometric_enabled", true)
        set(v) = sp.edit().putBoolean("private_biometric_enabled", v).apply()

    var privatePrintConfigured: Boolean
        get() = sp.getBoolean("private_print_configured", false)
        set(v) = sp.edit().putBoolean("private_print_configured", v).apply()

    fun hasPrivatePasscode(): Boolean =
        !sp.getString("private_passcode_hash", null).isNullOrBlank()

    fun setPrivatePasscode(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty()) {
            sp.edit().remove("private_passcode_hash").apply()
            return
        }
        sp.edit().putString("private_passcode_hash", hashPasscode(clean)).apply()
    }

    fun verifyPrivatePasscode(raw: String): Boolean {
        val stored = sp.getString("private_passcode_hash", null) ?: return false
        if (stored.isBlank()) return false
        return stored == hashPasscode(raw.trim())
    }

    private fun hashPasscode(raw: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(("fluix_priv_v1:$raw").toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun accentColor(): Color {
        if (accentSaturation <= 0.01f) return Color.White
        return Color.hsl(accentHue, accentSaturation, 0.60f)
    }

    // ---- Private & Hidden Packages ----

    fun privatePackages(): Set<String> =
        sp.getStringSet("private_packages", emptySet())?.toSet() ?: emptySet()

    fun togglePrivate(packageName: String) {
        val next = privatePackages().toMutableSet()
        if (!next.add(packageName)) next.remove(packageName)
        sp.edit().putStringSet("private_packages", next).apply()
    }

    fun clearPrivate() {
        sp.edit().putStringSet("private_packages", emptySet()).apply()
    }

    fun hiddenPackages(): Set<String> =
        sp.getStringSet("hidden_packages", emptySet())?.toSet() ?: emptySet()

    fun toggleHidden(packageName: String) {
        val next = hiddenPackages().toMutableSet()
        if (!next.add(packageName)) next.remove(packageName)
        sp.edit().putStringSet("hidden_packages", next).apply()
    }

    fun clearHidden() {
        sp.edit().putStringSet("hidden_packages", emptySet()).apply()
    }

    // ---- Home Grid Items, Folders, Widgets, Multi-Page & Dock ----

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
            return out.sortedWith(compareBy({ it.isDock }, { it.page }, { it.row }, { it.col }))
        }
        val legacy = pinnedShortcuts()
        if (legacy.isEmpty()) return emptyList()
        val migrated = mutableListOf<HomeItem>()
        for (pin in legacy) {
            val slot = findTopLeftAvailableSlot(migrated, preferredPage = 0)
            migrated += HomeItem(
                id = "shortcut:${pin.encode()}",
                type = HomeItemType.SHORTCUT,
                packageName = pin.packageName,
                shortcutId = pin.shortcutId,
                label = pin.shortcutId,
                page = slot.page,
                row = slot.row,
                col = slot.col
            )
        }
        saveHomeItems(migrated)
        return migrated
    }

    private fun normalizeDockCols(items: List<HomeItem>): List<HomeItem> {
        val dockOrdered = items.filter { it.isDock }.sortedBy { it.col }
        val newColMap = dockOrdered.mapIndexed { index, item -> item.id to index }.toMap()
        return items.map { item ->
            if (item.isDock) item.copy(page = 0, row = 0, col = newColMap[item.id] ?: item.col) else item
        }
    }

    private fun saveHomeItems(items: List<HomeItem>) {
        val normalized = normalizeDockCols(items)
        val maxItemPage = normalized.filterNot { it.isDock }.maxOfOrNull { it.page } ?: 0
        if (maxItemPage + 1 > homePageCount) {
            homePageCount = (maxItemPage + 1).coerceAtMost(5)
        }
        val arr = JSONArray()
        normalized.forEach { arr.put(it.toJson()) }
        sp.edit().putString("home_items_json", arr.toString()).apply()
    }

    private fun rectsOverlap(
        r1: Int, c1: Int, rs1: Int, cs1: Int,
        r2: Int, c2: Int, rs2: Int, cs2: Int
    ): Boolean {
        return r1 < r2 + rs2 && r1 + rs1 > r2 && c1 < c2 + cs2 && c1 + cs1 > c2
    }

    fun canPlaceAt(
        items: List<HomeItem>,
        page: Int,
        row: Int,
        col: Int,
        colSpan: Int,
        rowSpan: Int,
        ignoreItemId: String? = null
    ): Boolean {
        val cols = homeCols
        val rows = homeRows
        if (row < 0 || col < 0 || row + rowSpan > rows || col + colSpan > cols) return false
        return items.none { other ->
            !other.isDock &&
                other.page == page &&
                other.id != ignoreItemId &&
                rectsOverlap(row, col, rowSpan, colSpan, other.row, other.col, other.rowSpan, other.colSpan)
        }
    }

    private fun canFitOnPage(
        items: List<HomeItem>,
        page: Int,
        row: Int,
        col: Int,
        colSpan: Int,
        rowSpan: Int,
        ignoreItemId: String? = null
    ): Boolean = canPlaceAt(items, page, row, col, colSpan, rowSpan, ignoreItemId)

    fun findTopLeftAvailableSlot(
        items: List<HomeItem>,
        preferredPage: Int = defaultHomePage,
        colSpan: Int = 1,
        rowSpan: Int = 1
    ): GridSlotTarget {
        val cols = homeCols
        val rows = homeRows
        val safeColSpan = colSpan.coerceIn(1, cols)
        val safeRowSpan = rowSpan.coerceIn(1, rows)
        val totalPages = homePageCount
        val pageOrder = (listOf(preferredPage.coerceIn(0, totalPages - 1)) + (0 until totalPages).toList()).distinct()

        for (p in pageOrder) {
            for (r in 0..rows - safeRowSpan) {
                for (c in 0..cols - safeColSpan) {
                    if (canFitOnPage(items, p, r, c, safeColSpan, safeRowSpan)) {
                        return GridSlotTarget(p, r, c)
                    }
                }
            }
        }
        val nextPage = totalPages.coerceAtMost(4)
        return GridSlotTarget(nextPage, 0, 0)
    }

    fun middleOutDockColumns(): List<Int> =
        (0 until homeCols).sortedWith(
            compareBy<Int>({ kotlin.math.abs(it * 2 - (homeCols - 1)) }, { it })
        )

    fun findFirstDockSlot(items: List<HomeItem>): Int {
        val occupied = items.filter { it.isDock }.map { it.col }.toSet()
        for (c in middleOutDockColumns()) {
            if (c !in occupied) return c
        }
        return -1
    }

    fun hasHomeApp(componentName: String): Boolean =
        homeItems().any { it.type == HomeItemType.APP && it.componentName == componentName }

    fun addHomeApp(
        packageName: String,
        componentName: String,
        label: String,
        page: Int = defaultHomePage,
        row: Int? = null,
        col: Int? = null,
        toDock: Boolean = false
    ): Boolean {
        val current = homeItems().toMutableList()
        val itemId = "app:$componentName"
        if (current.any { it.id == itemId }) return false

        if (toDock) {
            val dockOrdered = current.filter { it.isDock }.sortedBy { it.col }.toMutableList()
            if (dockOrdered.size >= homeCols) return false
            val insertAt = (col ?: dockOrdered.size).coerceIn(0, dockOrdered.size)
            val newItem = HomeItem(
                id = itemId,
                type = HomeItemType.APP,
                packageName = packageName,
                componentName = componentName,
                label = label,
                page = 0,
                row = 0,
                col = insertAt,
                isDock = true
            )
            dockOrdered.add(insertAt, newItem)
            val nonDock = current.filterNot { it.isDock }
            val reindexedDock = dockOrdered.mapIndexed { idx, it -> it.copy(col = idx, isDock = true) }
            saveHomeItems(nonDock + reindexedDock)
            return true
        }

        val slot = if (row != null && col != null && canFitOnPage(current, page, row, col, 1, 1)) {
            GridSlotTarget(page, row, col)
        } else {
            findTopLeftAvailableSlot(current, preferredPage = page)
        }
        current.add(
            HomeItem(
                id = itemId,
                type = HomeItemType.APP,
                packageName = packageName,
                componentName = componentName,
                label = label,
                page = slot.page,
                row = slot.row,
                col = slot.col
            )
        )
        saveHomeItems(current)
        return true
    }

    fun addHomeShortcut(
        packageName: String,
        shortcutId: String,
        label: String,
        preferredPage: Int = defaultHomePage,
        shortcutIntentUri: String = "",
        customIconPath: String = "",
        colSpan: Int = 1,
        rowSpan: Int = 1
    ): Boolean {
        val current = homeItems().toMutableList()
        val effectiveId = shortcutId.ifBlank { "sc_${UUID.randomUUID().toString().take(8)}" }
        val itemId = "shortcut:$packageName\u0001$effectiveId"
        val safeColSpan = colSpan.coerceIn(1, homeCols)
        val safeRowSpan = rowSpan.coerceIn(1, homeRows)
        val existingIdx = current.indexOfFirst { it.id == itemId }
        if (existingIdx >= 0) {
            val prev = current[existingIdx]
            current[existingIdx] = prev.copy(
                label = label.ifBlank { prev.label },
                shortcutIntentUri = shortcutIntentUri.ifBlank { prev.shortcutIntentUri },
                customIconPath = customIconPath.ifBlank { prev.customIconPath }
            )
            saveHomeItems(current)
            return true
        }
        val slot = findTopLeftAvailableSlot(
            current,
            preferredPage = preferredPage,
            colSpan = safeColSpan,
            rowSpan = safeRowSpan
        )
        current.add(
            HomeItem(
                id = itemId,
                type = HomeItemType.SHORTCUT,
                packageName = packageName,
                shortcutId = effectiveId,
                shortcutIntentUri = shortcutIntentUri,
                customIconPath = customIconPath,
                label = label,
                page = slot.page,
                row = slot.row,
                col = slot.col,
                colSpan = safeColSpan,
                rowSpan = safeRowSpan
            )
        )
        saveHomeItems(current)
        addPinnedShortcut(packageName, effectiveId)
        return true
    }

    fun addHomeWidget(
        appWidgetId: Int,
        packageName: String,
        label: String,
        preferredPage: Int = defaultHomePage,
        colSpan: Int = 2,
        rowSpan: Int = 2,
        explicitRow: Int? = null,
        explicitCol: Int? = null,
        customIconPath: String = ""
    ) {
        val current = homeItems().toMutableList()
        val itemId = "widget:$appWidgetId"
        if (current.any { it.id == itemId }) return
        val safeColSpan = colSpan.coerceIn(1, homeCols)
        val safeRowSpan = rowSpan.coerceIn(1, homeRows)
        val slot = if (
            explicitRow != null &&
            explicitCol != null &&
            canFitOnPage(current, preferredPage, explicitRow, explicitCol, safeColSpan, safeRowSpan)
        ) {
            GridSlotTarget(preferredPage, explicitRow, explicitCol)
        } else {
            findTopLeftAvailableSlot(current, preferredPage = preferredPage, colSpan = safeColSpan, rowSpan = safeRowSpan)
        }
        current.add(
            HomeItem(
                id = itemId,
                type = HomeItemType.WIDGET,
                packageName = packageName,
                customIconPath = customIconPath,
                appWidgetId = appWidgetId,
                label = label,
                page = slot.page,
                row = slot.row,
                col = slot.col,
                colSpan = safeColSpan,
                rowSpan = safeRowSpan
            )
        )
        saveHomeItems(current)
    }

    fun createFolder(
        name: String,
        children: List<HomeFolderChild>,
        preferredPage: Int = defaultHomePage,
        explicitRow: Int? = null,
        explicitCol: Int? = null,
        toDock: Boolean = false
    ): HomeItem {
        val current = homeItems().toMutableList()
        val folderId = "folder:${UUID.randomUUID().toString().take(8)}"
        val folder = if (toDock) {
            val dockCol = explicitCol?.coerceIn(0, homeCols - 1) ?: findFirstDockSlot(current).coerceAtLeast(0)
            HomeItem(
                id = folderId,
                type = HomeItemType.FOLDER,
                packageName = "folder",
                label = name.ifBlank { "Folder" },
                page = 0,
                row = 0,
                col = dockCol,
                isDock = true,
                children = children
            )
        } else {
            val slot = if (explicitRow != null && explicitCol != null && canFitOnPage(current, preferredPage, explicitRow, explicitCol, 1, 1)) {
                GridSlotTarget(preferredPage, explicitRow, explicitCol)
            } else {
                findTopLeftAvailableSlot(current, preferredPage = preferredPage)
            }
            HomeItem(
                id = folderId,
                type = HomeItemType.FOLDER,
                packageName = "folder",
                label = name.ifBlank { "Folder" },
                page = slot.page,
                row = slot.row,
                col = slot.col,
                children = children
            )
        }
        current.add(folder)
        saveHomeItems(current)
        return folder
    }

    fun mergeItemsIntoFolder(sourceItemId: String, targetItemId: String): Boolean {
        if (sourceItemId == targetItemId) return false
        val current = homeItems().toMutableList()
        val source = current.firstOrNull { it.id == sourceItemId } ?: return false
        val target = current.firstOrNull { it.id == targetItemId } ?: return false
        if (source.type != HomeItemType.APP && source.type != HomeItemType.SHORTCUT) return false

        val sourceChild = HomeFolderChild(
            id = source.id,
            type = source.type,
            packageName = source.packageName,
            componentName = source.componentName,
            shortcutId = source.shortcutId,
            shortcutIntentUri = source.shortcutIntentUri,
            customIconPath = source.customIconPath,
            label = source.label
        )

        if (target.type == HomeItemType.FOLDER) {
            val nextChildren = (target.children + sourceChild).distinctBy { it.id }
            val updated = current.filterNot { it.id == source.id }.map {
                if (it.id == target.id) it.copy(children = nextChildren) else it
            }
            saveHomeItems(updated)
            return true
        }

        if (target.type == HomeItemType.APP || target.type == HomeItemType.SHORTCUT) {
            val targetChild = HomeFolderChild(
                id = target.id,
                type = target.type,
                packageName = target.packageName,
                componentName = target.componentName,
                shortcutId = target.shortcutId,
                shortcutIntentUri = target.shortcutIntentUri,
                customIconPath = target.customIconPath,
                label = target.label
            )
            val newFolder = HomeItem(
                id = "folder:${UUID.randomUUID().toString().take(8)}",
                type = HomeItemType.FOLDER,
                packageName = "folder",
                label = "Folder",
                page = target.page,
                row = target.row,
                col = target.col,
                isDock = target.isDock,
                children = listOf(targetChild, sourceChild)
            )
            val updated = current.filterNot { it.id == source.id || it.id == target.id } + newFolder
            saveHomeItems(updated)
            return true
        }
        return false
    }

    fun addChildToFolder(folderId: String, child: HomeFolderChild) {
        val current = homeItems().map { item ->
            if (item.id == folderId && item.type == HomeItemType.FOLDER) {
                item.copy(children = (item.children + child).distinctBy { it.id })
            } else {
                item
            }
        }
        saveHomeItems(current)
    }

    fun removeChildFromFolder(folderId: String, childId: String) {
        val updated = homeItems().mapNotNull { item ->
            if (item.id == folderId && item.type == HomeItemType.FOLDER) {
                val nextChildren = item.children.filterNot { it.id == childId }
                if (nextChildren.isEmpty()) null else item.copy(children = nextChildren)
            } else {
                item
            }
        }
        saveHomeItems(updated)
    }

    fun renameFolder(folderId: String, newName: String) {
        val clean = newName.trim().ifBlank { "Folder" }
        val updated = homeItems().map { item ->
            if (item.id == folderId && item.type == HomeItemType.FOLDER) item.copy(label = clean) else item
        }
        saveHomeItems(updated)
    }

    fun moveHomeItem(
        itemId: String,
        targetPage: Int,
        targetRow: Int,
        targetCol: Int,
        toDock: Boolean = false
    ): Boolean {
        val current = homeItems().toMutableList()
        val idx = current.indexOfFirst { it.id == itemId }
        if (idx < 0) return false
        val moving = current[idx]

        if (toDock) {
            if (moving.type == HomeItemType.WIDGET || moving.colSpan > 1 || moving.rowSpan > 1) return false
            val otherDock = current.filter { it.isDock && it.id != itemId }.sortedBy { it.col }.toMutableList()
            if (otherDock.size >= homeCols) return false
            val insertAt = targetCol.coerceIn(0, otherDock.size)
            otherDock.add(insertAt, moving.copy(page = 0, row = 0, col = insertAt, isDock = true))
            val nonDock = current.filterNot { it.isDock || it.id == itemId }
            val reindexedDock = otherDock.mapIndexed { index, it -> it.copy(col = index, isDock = true) }
            saveHomeItems(nonDock + reindexedDock)
            return true
        }

        val safePage = targetPage.coerceIn(0, (homePageCount - 1).coerceAtLeast(0))
        val safeRow = targetRow.coerceIn(0, (homeRows - moving.rowSpan).coerceAtLeast(0))
        val safeCol = targetCol.coerceIn(0, (homeCols - moving.colSpan).coerceAtLeast(0))

        if (canFitOnPage(current, safePage, safeRow, safeCol, moving.colSpan, moving.rowSpan, ignoreItemId = moving.id)) {
            current[idx] = moving.copy(page = safePage, row = safeRow, col = safeCol, isDock = false)
            saveHomeItems(current)
            return true
        }
        return false
    }

    fun updateHomeItemIcon(itemId: String, customIconPath: String) {
        val updated = homeItems().map { item ->
            if (item.id == itemId) item.copy(customIconPath = customIconPath) else item
        }
        saveHomeItems(updated)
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

    fun addHomePage(): Int {
        val nextCount = (homePageCount + 1).coerceAtMost(5)
        homePageCount = nextCount
        return nextCount - 1
    }

    fun removeHomePage(pageIndex: Int) {
        if (homePageCount <= 1) return
        val current = homeItems()
        val nextItems = current.mapNotNull { item ->
            when {
                item.isDock -> item
                item.page == pageIndex -> null
                item.page > pageIndex -> item.copy(page = item.page - 1)
                else -> item
            }
        }
        homePageCount = (homePageCount - 1).coerceAtLeast(1)
        if (defaultHomePage >= homePageCount) {
            defaultHomePage = homePageCount - 1
        }
        saveHomeItems(nextItems)
    }

    // ---- Legacy Pinned Shortcuts ----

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

    // ---- Usage & Recent Apps ----

    fun recordLaunch(packageName: String, bucket: TimeBucket = TimeBucket.current()) {
        val root = loadUsageJson()
        val bucketObj = root.optJSONObject(bucket.key) ?: JSONObject()
        val next = bucketObj.optInt(packageName, 0) + 1
        bucketObj.put(packageName, next)
        root.put(bucket.key, bucketObj)

        val recents = recentPackages().toMutableList()
        recents.remove(packageName)
        recents.add(0, packageName)
        val arr = JSONArray()
        recents.take(15).forEach { arr.put(it) }

        sp.edit()
            .putString("usage_counts_json", root.toString())
            .putString("recent_packages_json", arr.toString())
            .apply()
    }

    fun recentPackages(): List<String> {
        val raw = sp.getString("recent_packages_json", "[]") ?: "[]"
        val out = mutableListOf<String>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                out += arr.getString(i)
            }
        }
        return out
    }

    fun clearRecentPackages() {
        sp.edit().putString("recent_packages_json", "[]").apply()
    }

    fun topSuggestions(
        availablePackages: Set<String>,
        limit: Int = homeCols,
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
        obj.put("homeCols", homeCols)
        obj.put("homeRows", homeRows)
        obj.put("homePageCount", homePageCount)
        obj.put("defaultHomePage", defaultHomePage)
        obj.put("dockEnabled", dockEnabled)
        obj.put("invisibleDock", invisibleDock)
        obj.put("appSizePercent", appSizePercent)
        obj.put("notificationBadgesEnabled", notificationBadgesEnabled)
        obj.put("contactsSearchEnabled", contactsSearchEnabled)
        obj.put("swipeDownAction", swipeDownAction.key)
        obj.put("drawerGrouping", drawerGrouping.key)
        obj.put("animStyle", animStyle.key)
        obj.put("animIntensity", animIntensity.toDouble())
        obj.put("lightweightMode", lightweightMode)
        obj.put("accentHue", accentHue.toDouble())
        obj.put("accentSaturation", accentSaturation.toDouble())
        obj.put("drawerAlpha", drawerAlpha.toDouble())
        obj.put("drawerBlur", drawerBlur)
        obj.put("iconShape", iconShape.key)
        obj.put("selectedIconPackPackage", selectedIconPackPackage)
        obj.put("privatePackages", JSONArray(privatePackages().toList()))
        obj.put("hiddenPackages", JSONArray(hiddenPackages().toList()))
        obj.put("pinnedShortcuts", JSONArray(pinnedShortcuts().map { it.encode() }))
        val homeArr = JSONArray()
        homeItems().forEach { homeArr.put(it.toJson()) }
        obj.put("homeItems", homeArr)
        return obj.toString(2)
    }

    fun importJson(raw: String): Boolean = runCatching {
        val obj = JSONObject(raw)
        if (obj.has("shortcutPinningEnabled")) shortcutPinningEnabled = obj.getBoolean("shortcutPinningEnabled")
        if (obj.has("homeCols")) homeCols = obj.getInt("homeCols")
        if (obj.has("homeRows")) homeRows = obj.getInt("homeRows")
        if (obj.has("homePageCount")) homePageCount = obj.getInt("homePageCount")
        if (obj.has("defaultHomePage")) defaultHomePage = obj.getInt("defaultHomePage")
        if (obj.has("dockEnabled")) dockEnabled = obj.getBoolean("dockEnabled")
        if (obj.has("invisibleDock")) invisibleDock = obj.getBoolean("invisibleDock")
        if (obj.has("appSizePercent")) appSizePercent = obj.getInt("appSizePercent")
        if (obj.has("notificationBadgesEnabled")) notificationBadgesEnabled = obj.getBoolean("notificationBadgesEnabled")
        if (obj.has("contactsSearchEnabled")) contactsSearchEnabled = obj.getBoolean("contactsSearchEnabled")
        if (obj.has("swipeDownAction")) swipeDownAction = SwipeDownAction.fromKey(obj.getString("swipeDownAction"))
        if (obj.has("drawerGrouping")) drawerGrouping = DrawerGrouping.fromKey(obj.getString("drawerGrouping"))
        if (obj.has("animStyle")) animStyle = AnimStyle.fromKey(obj.getString("animStyle"))
        if (obj.has("animIntensity")) animIntensity = obj.getDouble("animIntensity").toFloat()
        if (obj.has("lightweightMode")) lightweightMode = obj.getBoolean("lightweightMode")
        if (obj.has("accentHue")) accentHue = obj.getDouble("accentHue").toFloat()
        if (obj.has("accentSaturation")) accentSaturation = obj.getDouble("accentSaturation").toFloat()
        if (obj.has("drawerAlpha")) drawerAlpha = obj.getDouble("drawerAlpha").toFloat()
        if (obj.has("drawerBlur")) drawerBlur = obj.getInt("drawerBlur")
        if (obj.has("iconShape")) iconShape = IconShape.fromKey(obj.getString("iconShape"))
        if (obj.has("selectedIconPackPackage")) selectedIconPackPackage = obj.getString("selectedIconPackPackage")
        if (obj.has("privatePackages")) {
            val arr = obj.getJSONArray("privatePackages")
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) set += arr.getString(i)
            sp.edit().putStringSet("private_packages", set).apply()
        }
        if (obj.has("hiddenPackages")) {
            val arr = obj.getJSONArray("hiddenPackages")
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) set += arr.getString(i)
            sp.edit().putStringSet("hidden_packages", set).apply()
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
