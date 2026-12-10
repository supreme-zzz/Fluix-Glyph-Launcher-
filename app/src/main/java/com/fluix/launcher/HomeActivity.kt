package com.fluix.launcher

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.util.SizeF
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.core.content.ContextCompat
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private sealed class HoverTarget {
    data class Grid(val page: Int, val row: Int, val col: Int) : HoverTarget()
    data class Dock(val insertIndex: Int) : HoverTarget()
}

private data class HoverDragSession(
    val sourceHomeItem: HomeItem? = null,
    val sourceDrawerApp: AppEntry? = null,
    val label: String,
    val bitmap: Bitmap?,
    val colSpan: Int,
    val rowSpan: Int,
    val isWidget: Boolean,
    val isFolder: Boolean,
    val fingerPos: Offset
)

private class FluixAppWidgetHostView(
    context: Context,
    private val appWidgetIdValue: Int,
    private val onTouchActiveChange: (Boolean) -> Unit,
    private val onLongPressMenu: (Int) -> Unit,
    private val onHoverStart: (Int, Offset) -> Unit,
    private val onHoverMove: (Offset) -> Unit,
    private val onHoverEnd: (Offset) -> Unit
) : AppWidgetHostView(context) {
    private val handler = Handler(Looper.getMainLooper())
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var downX = 0f
    private var downY = 0f
    private var holdStartX = 0f
    private var holdStartY = 0f
    private var lastWinPos = Offset.Zero
    private var longPressed = false
    private var dragging = false
    private var touchActive = false

    init {
        super.setPadding(0, 0, 0, 0)
        clipToPadding = false
    }

    override fun setPadding(left: Int, top: Int, right: Int, bottom: Int) {
        super.setPadding(0, 0, 0, 0)
    }

    override fun setPaddingRelative(start: Int, top: Int, end: Int, bottom: Int) {
        super.setPaddingRelative(0, 0, 0, 0)
    }

    private fun updateTouchActive(active: Boolean) {
        if (touchActive != active) {
            touchActive = active
            onTouchActiveChange(active)
        }
    }

    private val longPressRunnable = Runnable {
        longPressed = true
        holdStartX = downX
        holdStartY = downY
        parent?.requestDisallowInterceptTouchEvent(true)
    }

    private fun toWindowOffset(ev: MotionEvent): Offset {
        val loc = IntArray(2)
        getLocationInWindow(loc)
        return Offset(loc[0] + ev.x, loc[1] + ev.y)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(longPressRunnable)
        if (dragging) {
            dragging = false
            onHoverEnd(lastWinPos)
        }
        longPressed = false
        updateTouchActive(false)
        super.onDetachedFromWindow()
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                lastWinPos = toWindowOffset(ev)
                longPressed = false
                dragging = false
                updateTouchActive(true)
                handler.removeCallbacks(longPressRunnable)
                handler.postDelayed(longPressRunnable, 460L)
            }
            MotionEvent.ACTION_MOVE -> {
                val pos = toWindowOffset(ev)
                lastWinPos = pos
                if (!longPressed) {
                    if (hypot(ev.x - downX, ev.y - downY) > touchSlop) {
                        handler.removeCallbacks(longPressRunnable)
                    }
                } else {
                    if (!dragging && hypot(ev.x - holdStartX, ev.y - holdStartY) > touchSlop * 0.7f) {
                        dragging = true
                        onHoverStart(appWidgetIdValue, pos)
                    } else if (dragging) {
                        onHoverMove(pos)
                    }
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                val pos = toWindowOffset(ev)
                lastWinPos = pos
                updateTouchActive(false)
                if (longPressed) {
                    val wasDragging = dragging
                    longPressed = false
                    dragging = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    if (wasDragging) onHoverEnd(pos) else onLongPressMenu(appWidgetIdValue)
                    return true
                }
            }
        }
        return longPressed
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (longPressed) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    val pos = toWindowOffset(ev)
                    lastWinPos = pos
                    if (!dragging && hypot(ev.x - holdStartX, ev.y - holdStartY) > touchSlop * 0.7f) {
                        dragging = true
                        onHoverStart(appWidgetIdValue, pos)
                    } else if (dragging) {
                        onHoverMove(pos)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val pos = toWindowOffset(ev)
                    lastWinPos = pos
                    val wasDragging = dragging
                    longPressed = false
                    dragging = false
                    updateTouchActive(false)
                    parent?.requestDisallowInterceptTouchEvent(false)
                    if (wasDragging) onHoverEnd(pos) else onLongPressMenu(appWidgetIdValue)
                }
            }
            return true
        }
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
            updateTouchActive(false)
        }
        return super.onTouchEvent(ev)
    }
}

private class CoordinatesHolder {
    var coords: LayoutCoordinates? = null
}

class HomeActivity : FragmentActivity() {

    companion object {
        private const val REQ_CONFIGURE_WIDGET = 4102
    }

    private lateinit var prefs: Prefs
    private var homePressTick by mutableIntStateOf(0)
    private var widgetTouchActiveHandler by mutableStateOf<(Boolean) -> Unit>({})
    private var widgetLongPressHandler by mutableStateOf<(Int) -> Unit>({})
    private var widgetHoverStartHandler by mutableStateOf<(Int, Offset) -> Unit>({ _, _ -> })
    private var widgetHoverMoveHandler by mutableStateOf<(Offset) -> Unit>({})
    private var widgetHoverEndHandler by mutableStateOf<(Offset) -> Unit>({})
    private var lastBlurRadius: Int = -1
    private var pendingWidgetConfigCallback: ((Boolean) -> Unit)? = null
    private val appWidgetHost by lazy {
        object : AppWidgetHost(applicationContext, 1024) {
            override fun onCreateView(
                context: Context,
                appWidgetId: Int,
                appWidget: AppWidgetProviderInfo?
            ): AppWidgetHostView {
                return FluixAppWidgetHostView(
                    context = context,
                    appWidgetIdValue = appWidgetId,
                    onTouchActiveChange = { active -> widgetTouchActiveHandler(active) },
                    onLongPressMenu = { widgetLongPressHandler(it) },
                    onHoverStart = { id, winPos -> widgetHoverStartHandler(id, winPos) },
                    onHoverMove = { winPos -> widgetHoverMoveHandler(winPos) },
                    onHoverEnd = { winPos -> widgetHoverEndHandler(winPos) }
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        prefs = Prefs(this)

        setContent {
            HomeScreen(
                prefs = prefs,
                appWidgetHost = appWidgetHost,
                homePressTick = homePressTick,
                onRegisterWidgetHandlers = { onTouchActive, onMenu, onStart, onMove, onEnd ->
                    widgetTouchActiveHandler = onTouchActive
                    widgetLongPressHandler = onMenu
                    widgetHoverStartHandler = onStart
                    widgetHoverMoveHandler = onMove
                    widgetHoverEndHandler = onEnd
                },
                onUpdateBlur = { progress -> applyWindowBlur(progress) },
                onLaunchWidgetConfigure = { widgetId, onResult ->
                    pendingWidgetConfigCallback = onResult
                    runCatching {
                        appWidgetHost.startAppWidgetConfigureActivityForResult(
                            this,
                            widgetId,
                            0,
                            REQ_CONFIGURE_WIDGET,
                            null
                        )
                    }.onFailure {
                        pendingWidgetConfigCallback = null
                        onResult(true)
                    }
                }
            )
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CONFIGURE_WIDGET) {
            val cb = pendingWidgetConfigCallback
            pendingWidgetConfigCallback = null
            cb?.invoke(resultCode == Activity.RESULT_OK)
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost.startListening() }
    }

    override fun onResume() {
        super.onResume()
        runCatching { appWidgetHost.startListening() }
    }

    override fun onStop() {
        super.onStop()
        runCatching { appWidgetHost.stopListening() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        homePressTick++
    }

    private fun applyWindowBlur(progress: Float) {
        // Keep wallpaper compositing lock-free at full 60-120fps; GPU drawBehind scrim handles drawer dim cleanly.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lastBlurRadius != 0) {
            runCatching {
                lastBlurRadius = 0
                window.setBackgroundBlurRadius(0)
            }
        }
    }
}

@Composable
private fun HomeScreen(
    prefs: Prefs,
    appWidgetHost: AppWidgetHost,
    homePressTick: Int,
    onRegisterWidgetHandlers: (
        onTouchActive: (Boolean) -> Unit,
        onMenu: (Int) -> Unit,
        onHoverStart: (Int, Offset) -> Unit,
        onHoverMove: (Offset) -> Unit,
        onHoverEnd: (Offset) -> Unit
    ) -> Unit,
    onUpdateBlur: (Float) -> Unit,
    onLaunchWidgetConfigure: (Int, (Boolean) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var lastIconPack by remember { mutableStateOf(prefs.selectedIconPackPackage) }
    var contacts by remember { mutableStateOf<List<ContactEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var drawerSearchExpanded by remember { mutableStateOf(false) }
    var drawerTarget by remember { mutableStateOf(false) }
    var quickSettingsOpen by remember { mutableStateOf(false) }
    var emptySpaceSlot by remember { mutableStateOf<GridSlotTarget?>(null) }
    var widgetPickerOpen by remember { mutableStateOf(false) }
    var addAppMode by remember { mutableStateOf<String?>(null) } // "folder:<id>"
    var pageOverviewOpen by remember { mutableStateOf(false) }
    var recentsOpen by remember { mutableStateOf(false) }
    var openFolderId by remember { mutableStateOf<String?>(null) }

    var privateSet by remember { mutableStateOf(prefs.privatePackages()) }
    var hiddenSet by remember { mutableStateOf(prefs.hiddenPackages()) }
    var homeItems by remember { mutableStateOf(prefs.homeItems()) }
    var shortcutIcons by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    var prefsTick by remember { mutableIntStateOf(0) }
    var drawerGrouping by remember { mutableStateOf(prefs.drawerGrouping) }
    var contactsPermGranted by remember { mutableStateOf(hasContactsPermission(context)) }

    var selectedDrawerApp by remember { mutableStateOf<AppEntry?>(null) }
    var selectedHomeItem by remember { mutableStateOf<HomeItem?>(null) }
    var mergingSourceItem by remember { mutableStateOf<HomeItem?>(null) }
    var hoverDrag by remember { mutableStateOf<HoverDragSession?>(null) }
    var activeItemTouchCount by remember { mutableIntStateOf(0) }
    var widgetTouchActive by remember { mutableStateOf(false) }
    var gridBounds by remember { mutableStateOf(Rect.Zero) }
    var dockBounds by remember { mutableStateOf(Rect.Zero) }
    var rootWindowOffset by remember { mutableStateOf(Offset.Zero) }

    var pendingWidgetEntry by remember { mutableStateOf<WidgetProviderEntry?>(null) }
    var pendingWidgetId by remember { mutableIntStateOf(-1) }
    var editingIconItemId by remember { mutableStateOf<String?>(null) }

    val badgeCounts by NotificationBadgeStore.counts.collectAsState()
    val density = LocalDensity.current

    val pageCount = remember(prefsTick, homeItems) { prefs.homePageCount }
    val pagerState = rememberPagerState(
        initialPage = prefs.defaultHomePage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
        pageCount = { pageCount }
    )

    val drawerProgress = remember { Animatable(0f) }
    val accent by animateColorAsState(
        targetValue = remember(prefsTick) { prefs.accentColor() },
        animationSpec = fluixTween(prefs, 220),
        label = "home_accent"
    )
    val iconShape = remember(prefsTick) {
        shapeForIcon(prefs.iconShape, (58f * (prefs.appSizePercent / 100f)).dp)
    }

    val iconPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val targetId = editingIconItemId
        editingIconItemId = null
        if (targetId != null && res.resultCode == Activity.RESULT_OK) {
            val bmp = decodePickedIconBitmap(context, res.data)
            if (bmp != null) {
                val path = saveCustomIconBitmap(
                    context,
                    "edit_${targetId}_${System.currentTimeMillis()}",
                    bmp
                )
                if (path.isNotBlank()) {
                    prefs.updateHomeItemIcon(targetId, path)
                    homeItems = prefs.homeItems()
                    prefsTick++
                    Toast.makeText(context, "Updated icon", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(context, "Could not read selected icon", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val closeDrawer: () -> Unit = remember(focusManager, keyboardController) {
        {
            drawerTarget = false
            drawerSearchExpanded = false
            query = ""
            quickSettingsOpen = false
            selectedDrawerApp = null
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        contactsPermGranted = granted
        if (granted && query.isNotBlank()) {
            scope.launch { contacts = searchContacts(context, query) }
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (sendStealthNotification(context)) {
                Toast.makeText(context, "Stealth notification sent", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Allow notifications to access Stealth", Toast.LENGTH_SHORT).show()
        }
    }

    fun triggerStealthPrompt() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            if (sendStealthNotification(context)) {
                Toast.makeText(context, "Stealth notification sent", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Allow notifications to access Stealth", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun buildSquareWidgetSizeBundle(colSpan: Int, rowSpan: Int): Bundle {
        val dm = context.resources.displayMetrics
        val screenWdp = dm.widthPixels / dm.density
        val availHdp = (dm.heightPixels / dm.density) - 160f
        val cellDp = computeSquareCellSizeDp(screenWdp, availHdp, prefs.homeCols, prefs.homeRows)
        val wDp = (colSpan * cellDp).roundToInt().coerceAtLeast(48)
        val hDp = (rowSpan * cellDp).roundToInt().coerceAtLeast(48)
        return Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, wDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, hDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, wDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, hDp)
        }
    }

    fun addCommittedWidget(entry: WidgetProviderEntry, id: Int) {
        runCatching {
            val bundle = buildSquareWidgetSizeBundle(entry.defaultColSpan, entry.defaultRowSpan)
            AppWidgetManager.getInstance(context).updateAppWidgetOptions(id, bundle)
        }
        prefs.addHomeWidget(
            appWidgetId = id,
            packageName = entry.packageName,
            label = entry.widgetLabel,
            preferredPage = pagerState.currentPage,
            colSpan = entry.defaultColSpan,
            rowSpan = entry.defaultRowSpan,
            explicitRow = emptySpaceSlot?.row,
            explicitCol = emptySpaceSlot?.col
        )
        homeItems = prefs.homeItems()
        prefsTick++
        emptySpaceSlot = null
        Toast.makeText(context, "Added ${entry.widgetLabel}", Toast.LENGTH_SHORT).show()
    }

    fun finishWidgetPlacement(entry: WidgetProviderEntry, id: Int) {
        val cfg = entry.providerInfo.configure
        if (cfg != null) {
            onLaunchWidgetConfigure(id) { configured ->
                if (configured) {
                    addCommittedWidget(entry, id)
                } else {
                    runCatching { appWidgetHost.deleteAppWidgetId(id) }
                    emptySpaceSlot = null
                    Toast.makeText(context, "Widget setup cancelled", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            addCommittedWidget(entry, id)
        }
    }

    val widgetBindLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val entry = pendingWidgetEntry
        val id = pendingWidgetId
        pendingWidgetEntry = null
        pendingWidgetId = -1
        if (entry != null && id != -1 && res.resultCode == Activity.RESULT_OK) {
            finishWidgetPlacement(entry, id)
        } else {
            if (id != -1) runCatching { appWidgetHost.deleteAppWidgetId(id) }
            Toast.makeText(context, "Widget permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestAddWidget(entry: WidgetProviderEntry) {
        widgetPickerOpen = false
        val id = runCatching { appWidgetHost.allocateAppWidgetId() }.getOrDefault(-1)
        if (id == -1) {
            Toast.makeText(context, "Could not allocate widget", Toast.LENGTH_SHORT).show()
            return
        }
        val awm = AppWidgetManager.getInstance(context)
        val sizeBundle = buildSquareWidgetSizeBundle(entry.defaultColSpan, entry.defaultRowSpan)
        val allowed = runCatching {
            awm.bindAppWidgetIdIfAllowed(id, entry.providerInfo.profile, entry.providerInfo.provider, sizeBundle)
        }.getOrDefault(false)
        if (allowed) {
            finishWidgetPlacement(entry, id)
        } else {
            pendingWidgetEntry = entry
            pendingWidgetId = id
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, entry.providerInfo.provider)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, entry.providerInfo.profile)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, sizeBundle)
            }
            runCatching {
                widgetBindLauncher.launch(bindIntent)
            }.onFailure {
                pendingWidgetEntry = null
                pendingWidgetId = -1
                runCatching { appWidgetHost.deleteAppWidgetId(id) }
                Toast.makeText(context, "Unable to request widget permission", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(homePressTick) {
        if (homePressTick > 0) {
            closeDrawer()
            selectedHomeItem = null
            mergingSourceItem = null
            hoverDrag = null
            openFolderId = null
            emptySpaceSlot = null
            widgetPickerOpen = false
            addAppMode = null
            pageOverviewOpen = false
            recentsOpen = false
            val def = prefs.defaultHomePage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
            if (pagerState.currentPage != def) {
                pagerState.animateScrollToPage(def)
            }
        }
    }

    LaunchedEffect(Unit) { apps = loadInstalledApps(context) }
    LaunchedEffect(homeItems) { shortcutIcons = loadHomeShortcutIcons(context, homeItems) }
    LaunchedEffect(query, contactsPermGranted, prefsTick) {
        contacts = if (prefs.contactsSearchEnabled && contactsPermGranted && query.length >= 2) {
            searchContacts(context, query)
        } else {
            emptyList()
        }
    }

    DisposableEffect(context) {
        val la = context.getSystemService(LauncherApps::class.java)
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                scope.launch { apps = loadInstalledApps(context) }
            }
            override fun onPackageAdded(packageName: String, user: UserHandle) {
                scope.launch { apps = loadInstalledApps(context) }
            }
            override fun onPackageChanged(packageName: String, user: UserHandle) {
                scope.launch { apps = loadInstalledApps(context) }
            }
            override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
                scope.launch { apps = loadInstalledApps(context) }
            }
            override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
                scope.launch { apps = loadInstalledApps(context) }
            }
        }
        runCatching { la?.registerCallback(callback, Handler(Looper.getMainLooper())) }
        onDispose { runCatching { la?.unregisterCallback(callback) } }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    prefsTick++
                    homeItems = prefs.homeItems()
                    privateSet = prefs.privatePackages()
                    hiddenSet = prefs.hiddenPackages()
                    drawerGrouping = prefs.drawerGrouping
                    contactsPermGranted = hasContactsPermission(context)
                    activeItemTouchCount = 0
                    widgetTouchActive = false
                    val currentPack = prefs.selectedIconPackPackage
                    if (apps.isEmpty() || currentPack != lastIconPack) {
                        lastIconPack = currentPack
                        scope.launch { apps = loadInstalledApps(context) }
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    closeDrawer()
                    selectedHomeItem = null
                    mergingSourceItem = null
                    hoverDrag = null
                    activeItemTouchCount = 0
                    widgetTouchActive = false
                    openFolderId = null
                    emptySpaceSlot = null
                    widgetPickerOpen = false
                    addAppMode = null
                    pageOverviewOpen = false
                    recentsOpen = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun finishHoverSession(endPos: Offset) {
        val session = hoverDrag ?: return
        val updated = session.copy(fingerPos = endPos)
        hoverDrag = null
        val target = computeHoverTarget(
            session = updated,
            homeItems = homeItems,
            gridBounds = gridBounds,
            dockBounds = dockBounds,
            currentPage = pagerState.currentPage,
            prefs = prefs,
            density = density
        )
        if (target == null) {
            Toast.makeText(context, "Place onto an empty spot", Toast.LENGTH_SHORT).show()
            return
        }
        val placed = commitHoverPlacement(updated, target, homeItems, prefs)
        if (placed) {
            homeItems = prefs.homeItems()
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        } else {
            Toast.makeText(context, "Not enough empty space there", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(homeItems, apps, shortcutIcons, gridBounds, dockBounds, rootWindowOffset) {
        onRegisterWidgetHandlers(
            { active ->
                widgetTouchActive = active
            },
            { widgetId ->
                val match = homeItems.firstOrNull { it.type == HomeItemType.WIDGET && it.appWidgetId == widgetId }
                if (match != null) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    selectedHomeItem = match
                }
            },
            { widgetId, winPos ->
                val match = homeItems.firstOrNull { it.type == HomeItemType.WIDGET && it.appWidgetId == widgetId }
                if (match != null) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    hoverDrag = HoverDragSession(
                        sourceHomeItem = match,
                        label = match.label,
                        bitmap = resolveHomeItemBitmap(match, apps, shortcutIcons),
                        colSpan = match.colSpan,
                        rowSpan = match.rowSpan,
                        isWidget = true,
                        isFolder = false,
                        fingerPos = winPos - rootWindowOffset
                    )
                }
            },
            { winPos ->
                hoverDrag = hoverDrag?.copy(fingerPos = winPos - rootWindowOffset)
            },
            { winPos ->
                widgetTouchActive = false
                finishHoverSession(winPos - rootWindowOffset)
            }
        )
    }

    val activeHoverTarget = remember(hoverDrag, homeItems, gridBounds, dockBounds, pagerState.currentPage, prefsTick, density) {
        hoverDrag?.let { session ->
            computeHoverTarget(
                session = session,
                homeItems = homeItems,
                gridBounds = gridBounds,
                dockBounds = dockBounds,
                currentPage = pagerState.currentPage,
                prefs = prefs,
                density = density
            )
        }
    }

    // Derived edge-flip direction so tiny finger jitter does not cancel or freeze page flips
    val edgeFlipDir by remember(hoverDrag, gridBounds, pageCount, pagerState.currentPage) {
        derivedStateOf {
            val active = hoverDrag ?: return@derivedStateOf 0
            if (gridBounds.width <= 0f || pageCount <= 1) return@derivedStateOf 0
            val fx = active.fingerPos.x
            when {
                fx < gridBounds.left + 28f && pagerState.currentPage > 0 -> -1
                fx > gridBounds.right - 28f && pagerState.currentPage < pageCount - 1 -> 1
                else -> 0
            }
        }
    }

    LaunchedEffect(edgeFlipDir, pageCount) {
        if (edgeFlipDir != 0) {
            delay(420L)
            val targetPage = (pagerState.currentPage + edgeFlipDir).coerceIn(0, (pageCount - 1).coerceAtLeast(0))
            if (hoverDrag != null && targetPage != pagerState.currentPage) {
                pagerState.animateScrollToPage(targetPage)
            }
        }
    }

    LaunchedEffect(drawerTarget, prefsTick) {
        val target = if (drawerTarget) 1f else 0f
        onUpdateBlur(target)
        if (!drawerTarget) {
            selectedDrawerApp = null
        }
        drawerProgress.animateTo(target, fluixDrawerSpring(prefs))
        if (!drawerTarget && hoverDrag == null &&
            (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)
        ) {
            listState.scrollToItem(0)
        }
    }

    BackHandler(
        enabled = drawerTarget ||
            quickSettingsOpen ||
            query.isNotEmpty() ||
            selectedDrawerApp != null ||
            selectedHomeItem != null ||
            openFolderId != null ||
            emptySpaceSlot != null ||
            widgetPickerOpen ||
            addAppMode != null ||
            pageOverviewOpen ||
            recentsOpen ||
            hoverDrag != null ||
            mergingSourceItem != null
    ) {
        when {
            hoverDrag != null -> hoverDrag = null
            selectedDrawerApp != null -> selectedDrawerApp = null
            selectedHomeItem != null -> selectedHomeItem = null
            openFolderId != null -> openFolderId = null
            widgetPickerOpen -> widgetPickerOpen = false
            addAppMode != null -> addAppMode = null
            emptySpaceSlot != null -> emptySpaceSlot = null
            pageOverviewOpen -> pageOverviewOpen = false
            recentsOpen -> recentsOpen = false
            mergingSourceItem != null -> mergingSourceItem = null
            quickSettingsOpen -> quickSettingsOpen = false
            query.isNotEmpty() -> query = ""
            drawerTarget -> closeDrawer()
        }
    }

    val visibleApps = remember(apps, privateSet, hiddenSet, query) {
        val base = apps.filter { it.packageName !in privateSet && it.packageName !in hiddenSet }
        if (query.isBlank()) base else base.filter { it.label.contains(query, ignoreCase = true) }
    }

    val suggestions = remember(apps, privateSet, hiddenSet, prefsTick) {
        val allowed = apps.filter { it.packageName !in privateSet && it.packageName !in hiddenSet }
            .map { it.packageName }
            .toSet()
        prefs.topSuggestions(allowed, prefs.homeCols).mapNotNull { pkg ->
            apps.firstOrNull { it.packageName == pkg }
        }
    }

    val drawerAlphaPref = remember(prefsTick) { prefs.drawerAlpha }
    val showHomeCanvas by remember {
        derivedStateOf { drawerProgress.isRunning || !drawerTarget || drawerProgress.value < 0.99f }
    }
    val showDrawerSheet by remember {
        derivedStateOf { drawerTarget || drawerProgress.value > 0.01f }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootWindowOffset = it.positionInWindow() }
            .drawBehind {
                val p = drawerProgress.value
                if (p > 0.005f) {
                    drawRect(Color.Black.copy(alpha = (drawerAlphaPref * p).coerceIn(0f, 1f)))
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (showDrawerSheet) 0f else 2f)
                ) {
                    if (showHomeCanvas) {
                        HomeCanvasColumn(
                            prefs = prefs,
                            pagerState = pagerState,
                            pageCount = pageCount,
                            homeItems = homeItems,
                            apps = apps,
                            shortcutIcons = shortcutIcons,
                            badgeCounts = badgeCounts,
                            appWidgetHost = appWidgetHost,
                            iconShape = iconShape,
                            accent = accent,
                            drawerProgressProvider = { drawerProgress.value },
                            hoverSession = hoverDrag,
                            hoverTarget = activeHoverTarget,
                            mergingSourceItem = mergingSourceItem,
                            isHomeTouchActive = activeItemTouchCount > 0 || widgetTouchActive,
                            onItemTouchChange = { active ->
                                activeItemTouchCount = if (active) {
                                    activeItemTouchCount + 1
                                } else {
                                    (activeItemTouchCount - 1).coerceAtLeast(0)
                                }
                            },
                            onGridBounds = { gridBounds = it },
                            onDockBounds = { dockBounds = it },
                            onOpenQuickSettings = { quickSettingsOpen = !quickSettingsOpen },
                            onOpenDrawer = {
                                if (hoverDrag == null && activeItemTouchCount == 0 && !widgetTouchActive) {
                                    drawerSearchExpanded = false
                                    drawerTarget = true
                                }
                            },
                            onSwipeDown = {
                                if (hoverDrag == null && activeItemTouchCount == 0 && !widgetTouchActive) {
                                    if (prefs.swipeDownAction == SwipeDownAction.NOTIFICATIONS) {
                                        if (!expandNotificationShade(context)) {
                                            drawerSearchExpanded = true
                                            drawerTarget = true
                                        }
                                    } else {
                                        drawerSearchExpanded = true
                                        drawerTarget = true
                                    }
                                }
                            },
                            onPinchOverview = { pageOverviewOpen = true },
                            onDoneMerge = { mergingSourceItem = null },
                            onLongPressEmpty = { slot ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                emptySpaceSlot = slot
                            },
                            onTapHomeItem = { tapped ->
                                val merging = mergingSourceItem
                                when {
                                    merging != null -> {
                                        if (prefs.mergeItemsIntoFolder(merging.id, tapped.id)) {
                                            homeItems = prefs.homeItems()
                                            Toast.makeText(context, "Added to folder", Toast.LENGTH_SHORT).show()
                                        }
                                        mergingSourceItem = null
                                    }
                                    tapped.type == HomeItemType.FOLDER -> openFolderId = tapped.id
                                    else -> launchHomeItem(context, prefs, tapped)
                                }
                            },
                            onLongPressHomeItem = { held ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedHomeItem = held
                            },
                            onStartHoverItem = { item, pos ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                hoverDrag = HoverDragSession(
                                    sourceHomeItem = item,
                                    label = item.label,
                                    bitmap = resolveHomeItemBitmap(item, apps, shortcutIcons),
                                    colSpan = item.colSpan,
                                    rowSpan = item.rowSpan,
                                    isWidget = item.type == HomeItemType.WIDGET,
                                    isFolder = item.type == HomeItemType.FOLDER,
                                    fingerPos = pos
                                )
                            },
                            onMoveHoverItem = { pos ->
                                hoverDrag = hoverDrag?.copy(fingerPos = pos)
                            },
                            onEndHoverItem = { pos ->
                                finishHoverSession(pos)
                            }
                        )
                    }
                }

                // Keep AppDrawerSheet pre-composed once apps are loaded so opening reacts with 0ms frame hitch
                if (apps.isNotEmpty() || showDrawerSheet) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(if (showDrawerSheet) 2f else -1f)
                    ) {
                        AppDrawerSheet(
                            listState = listState,
                            drawerProgressProvider = { drawerProgress.value },
                            query = query,
                            searchExpanded = drawerSearchExpanded,
                            grouping = drawerGrouping,
                            suggestions = suggestions,
                            visibleApps = visibleApps,
                            contacts = contacts,
                            contactsEnabled = prefs.contactsSearchEnabled,
                            contactsPermGranted = contactsPermGranted,
                            badgeCounts = badgeCounts,
                            prefs = prefs,
                            accent = accent,
                            iconShape = iconShape,
                            onToggleSearch = {
                                drawerSearchExpanded = !drawerSearchExpanded
                                if (!drawerSearchExpanded) {
                                    query = ""
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }
                            },
                            onQueryChange = { query = it },
                            onSubmitSearch = {
                                val first = visibleApps.firstOrNull()
                                if (first != null) {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    launchApp(context, prefs, first)
                                    closeDrawer()
                                } else if (query.isNotBlank()) {
                                    val url = "https://www.google.com/search?q=" + Uri.encode(query)
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    closeDrawer()
                                }
                            },
                            onOpenQuickSettings = { quickSettingsOpen = !quickSettingsOpen },
                            onSetGrouping = { next ->
                                drawerGrouping = next
                                prefs.drawerGrouping = next
                            },
                            onRequestContactsPerm = {
                                contactsPermLauncher.launch(Manifest.permission.READ_CONTACTS)
                            },
                            onCallContact = { c ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${c.phone}")))
                                }
                                closeDrawer()
                            },
                            onCloseDrawer = closeDrawer,
                            onClickApp = { app ->
                                launchApp(context, prefs, app)
                                closeDrawer()
                            },
                            onLongPressApp = { app ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedDrawerApp = app
                            },
                            onStartDragApp = { app, pos ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                hoverDrag = HoverDragSession(
                                    sourceDrawerApp = app,
                                    label = app.label,
                                    bitmap = app.icon,
                                    colSpan = 1,
                                    rowSpan = 1,
                                    isWidget = false,
                                    isFolder = false,
                                    fingerPos = pos
                                )
                                drawerTarget = false
                            },
                            onMoveDragApp = { pos ->
                                hoverDrag = hoverDrag?.copy(fingerPos = pos)
                            },
                            onDropDragApp = { pos ->
                                finishHoverSession(pos)
                            },
                            onWebSearch = {
                                val url = "https://www.google.com/search?q=" + Uri.encode(query)
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                closeDrawer()
                            }
                        )
                    }
                }
            }
        }

        // Floating hovered icon/item following user finger over Home & Dock
        val activeDrag = hoverDrag
        if (activeDrag != null) {
            val baseScaledDp = 58f * (prefs.appSizePercent / 100f)
            val isMulti = activeDrag.colSpan > 1 || activeDrag.rowSpan > 1
            val floatW = if (isMulti) (64 * activeDrag.colSpan).coerceIn(72, 184).dp else baseScaledDp.dp
            val floatH = if (isMulti) (64 * activeDrag.rowSpan).coerceIn(72, 160).dp else baseScaledDp.dp
            val halfWpx = with(density) { (floatW * 0.5f).toPx() }
            val halfHpx = with(density) { (floatH * 0.5f).toPx() }
            val dragImg = remember(activeDrag.bitmap) { activeDrag.bitmap?.asImageBitmap() }
            val minFloatSide = minOf(floatW.value, floatH.value)
            val floatShape = if (isMulti) {
                cardShapeForStyle(prefs.iconShape, minFloatSide)
            } else {
                iconShape
            }
            Box(
                modifier = Modifier
                    .zIndex(20f)
                    .offset {
                        IntOffset(
                            (activeDrag.fingerPos.x - halfWpx).roundToInt(),
                            (activeDrag.fingerPos.y - halfHpx).roundToInt()
                        )
                    }
                    .size(width = floatW, height = floatH)
                    .graphicsLayer {
                        scaleX = 1.10f
                        scaleY = 1.10f
                        alpha = if (activeHoverTarget != null) 0.94f else 0.72f
                    }
                    .clip(floatShape)
                    .background(FluixCardPalette.Matte.copy(alpha = 0.88f))
                    .border(
                        width = if (isMulti) FluixCardPalette.rimWidthDp(minFloatSide) else 1.5.dp,
                        color = if (activeHoverTarget != null) accent else FluixCardPalette.DarkRim,
                        shape = floatShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (activeDrag.isFolder && activeDrag.sourceHomeItem != null) {
                    FolderIconPreview(
                        folder = activeDrag.sourceHomeItem,
                        apps = apps,
                        shortcutIcons = shortcutIcons,
                        iconShape = iconShape,
                        badgeCount = 0,
                        accent = accent,
                        sizeDp = baseScaledDp
                    )
                } else if (activeDrag.bitmap != null) {
                    ThemedIconImageView(
                        bitmap = activeDrag.bitmap,
                        contentDescription = activeDrag.label,
                        scaleType = if (isMulti) android.widget.ImageView.ScaleType.CENTER_CROP else android.widget.ImageView.ScaleType.FIT_CENTER,
                        modifier = Modifier.fillMaxSize().clip(floatShape)
                    )
                } else {
                    Text(
                        activeDrag.label.take(2).uppercase(),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Overlays & Modal Sheets
        if (quickSettingsOpen) {
            QuickSettingsOverlay(
                prefs = prefs,
                accent = accent,
                onTriggerStealth = {
                    quickSettingsOpen = false
                    triggerStealthPrompt()
                },
                onOpenWallpaper = {
                    quickSettingsOpen = false
                    openWallpaperPicker(context)
                },
                onOpenMainMenu = {
                    quickSettingsOpen = false
                    context.startActivity(Intent(context, MainActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
                },
                onDismiss = { quickSettingsOpen = false }
            )
        }

        val slotForMenu = emptySpaceSlot
        if (slotForMenu != null) {
            EmptySpaceMenuSheet(
                prefs = prefs,
                accent = accent,
                currentPage = pagerState.currentPage,
                pageCount = pageCount,
                defaultPage = prefs.defaultHomePage,
                onSetDefaultPage = {
                    prefs.defaultHomePage = pagerState.currentPage
                    prefsTick++
                    Toast.makeText(context, "Page ${pagerState.currentPage + 1} set as default", Toast.LENGTH_SHORT).show()
                    emptySpaceSlot = null
                },
                onAddPage = {
                    val np = prefs.addHomePage()
                    prefsTick++
                    emptySpaceSlot = null
                    scope.launch { pagerState.animateScrollToPage(np) }
                },
                onRemovePage = {
                    prefs.removeHomePage(pagerState.currentPage)
                    homeItems = prefs.homeItems()
                    prefsTick++
                    emptySpaceSlot = null
                },
                onOpenWallpaper = {
                    emptySpaceSlot = null
                    openWallpaperPicker(context)
                },
                onOpenWidgets = {
                    widgetPickerOpen = true
                },
                onCreateFolder = {
                    val created = prefs.createFolder(
                        name = "Folder",
                        children = emptyList(),
                        preferredPage = slotForMenu.page,
                        explicitRow = slotForMenu.row,
                        explicitCol = slotForMenu.col
                    )
                    homeItems = prefs.homeItems()
                    emptySpaceSlot = null
                    openFolderId = created.id
                },
                onOpenOverview = {
                    emptySpaceSlot = null
                    pageOverviewOpen = true
                },
                onOpenRecents = {
                    emptySpaceSlot = null
                    recentsOpen = true
                },
                onOpenSettings = {
                    emptySpaceSlot = null
                    context.startActivity(Intent(context, MainActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
                },
                onDismiss = { emptySpaceSlot = null }
            )
        }

        val drawerApp = selectedDrawerApp
        if (drawerApp != null) {
            DrawerAppActionSheet(
                app = drawerApp,
                prefs = prefs,
                accent = accent,
                iconShape = iconShape,
                onOpenApp = {
                    selectedDrawerApp = null
                    launchApp(context, prefs, drawerApp)
                    closeDrawer()
                },
                onLaunchShortcut = { sc ->
                    selectedDrawerApp = null
                    launchDeepShortcut(context, prefs, sc.packageName, sc.id)
                    closeDrawer()
                },
                onPinShortcut = { sc ->
                    val customPath = sc.icon?.let { bmp ->
                        saveCustomIconBitmap(
                            context,
                            "sc_${sc.packageName}_${sc.id}_${System.currentTimeMillis()}",
                            trimSquareShortcutBitmap(bmp)
                        )
                    }.orEmpty()
                    prefs.addHomeShortcut(
                        packageName = sc.packageName,
                        shortcutId = sc.id,
                        label = sc.label,
                        preferredPage = pagerState.currentPage,
                        customIconPath = customPath
                    )
                    homeItems = prefs.homeItems()
                    selectedDrawerApp = null
                    Toast.makeText(context, "Pinned ${sc.label}", Toast.LENGTH_SHORT).show()
                },
                onOpenAppInfo = {
                    selectedDrawerApp = null
                    openAppInfo(context, drawerApp.packageName)
                },
                onUninstall = {
                    selectedDrawerApp = null
                    uninstallApp(context, drawerApp.packageName)
                },
                onDismiss = { selectedDrawerApp = null }
            )
        }

        val homeItem = selectedHomeItem
        if (homeItem != null) {
            HomeItemActionSheet(
                item = homeItem,
                previewBmp = resolveHomeItemBitmap(homeItem, apps, shortcutIcons),
                prefs = prefs,
                accent = accent,
                iconShape = iconShape,
                onAppSizeChanged = { pct ->
                    prefs.appSizePercent = pct
                    prefsTick++
                },
                onEditIcon = {
                    editingIconItemId = homeItem.id
                    selectedHomeItem = null
                    runCatching {
                        iconPickerLauncher.launch(buildIconPickerChooserIntent(context))
                    }.onFailure {
                        editingIconItemId = null
                        Toast.makeText(context, "No icon picker found", Toast.LENGTH_SHORT).show()
                    }
                },
                onResetIcon = {
                    prefs.updateHomeItemIcon(homeItem.id, "")
                    homeItems = prefs.homeItems()
                    selectedHomeItem = null
                    prefsTick++
                    Toast.makeText(context, "Reset icon", Toast.LENGTH_SHORT).show()
                },
                onCreateFolderFromItem = {
                    mergingSourceItem = homeItem
                    selectedHomeItem = null
                },
                onOpenFolder = {
                    openFolderId = homeItem.id
                    selectedHomeItem = null
                },
                onOpenAppInfo = {
                    selectedHomeItem = null
                    openAppInfo(context, homeItem.packageName)
                },
                onUninstall = {
                    selectedHomeItem = null
                    uninstallApp(context, homeItem.packageName)
                },
                onRemove = {
                    if (homeItem.type == HomeItemType.WIDGET && homeItem.appWidgetId != -1) {
                        runCatching { appWidgetHost.deleteAppWidgetId(homeItem.appWidgetId) }
                    }
                    prefs.removeHomeItem(homeItem.id)
                    homeItems = prefs.homeItems()
                    selectedHomeItem = null
                },
                onDismiss = { selectedHomeItem = null }
            )
        }

        val activeFolder = openFolderId?.let { fid -> homeItems.firstOrNull { it.id == fid && it.type == HomeItemType.FOLDER } }
        if (activeFolder != null) {
            FolderPopupOverlay(
                folder = activeFolder,
                apps = apps,
                shortcutIcons = shortcutIcons,
                badgeCounts = badgeCounts,
                prefs = prefs,
                accent = accent,
                iconShape = iconShape,
                onRename = { nextName ->
                    prefs.renameFolder(activeFolder.id, nextName)
                    homeItems = prefs.homeItems()
                },
                onLaunchChild = { child ->
                    openFolderId = null
                    launchFolderChild(context, prefs, child)
                },
                onRemoveChild = { childId ->
                    prefs.removeChildFromFolder(activeFolder.id, childId)
                    homeItems = prefs.homeItems()
                },
                onAddAppsToFolder = {
                    addAppMode = "folder:${activeFolder.id}"
                },
                onDismiss = { openFolderId = null }
            )
        }

        if (widgetPickerOpen) {
            WidgetPickerSheet(
                prefs = prefs,
                accent = accent,
                onSelectWidget = { entry -> requestAddWidget(entry) },
                onDismiss = { widgetPickerOpen = false }
            )
        }

        val mode = addAppMode
        if (mode != null && mode.startsWith("folder:")) {
            AddAppPickerSheet(
                title = "Add to Folder",
                apps = visibleApps,
                prefs = prefs,
                accent = accent,
                iconShape = iconShape,
                onPickApp = { picked ->
                    val fid = mode.removePrefix("folder:")
                    prefs.addChildToFolder(
                        fid,
                        HomeFolderChild(
                            id = "app:${picked.componentName}",
                            type = HomeItemType.APP,
                            packageName = picked.packageName,
                            componentName = picked.componentName,
                            label = picked.label
                        )
                    )
                    homeItems = prefs.homeItems()
                    addAppMode = null
                },
                onDismiss = { addAppMode = null }
            )
        }

        if (pageOverviewOpen) {
            PageOverviewOverlay(
                prefs = prefs,
                accent = accent,
                currentPage = pagerState.currentPage,
                pageCount = pageCount,
                defaultPage = prefs.defaultHomePage,
                homeItems = homeItems,
                onSelectPage = { p ->
                    pageOverviewOpen = false
                    scope.launch { pagerState.animateScrollToPage(p) }
                },
                onSetDefaultPage = { p ->
                    prefs.defaultHomePage = p
                    prefsTick++
                    Toast.makeText(context, "Default page set to Page ${p + 1}", Toast.LENGTH_SHORT).show()
                },
                onAddPage = {
                    val np = prefs.addHomePage()
                    prefsTick++
                    scope.launch { pagerState.animateScrollToPage(np) }
                },
                onRemovePage = { p ->
                    prefs.removeHomePage(p)
                    homeItems = prefs.homeItems()
                    prefsTick++
                },
                onOpenWallpaper = {
                    pageOverviewOpen = false
                    openWallpaperPicker(context)
                },
                onOpenWidgets = {
                    pageOverviewOpen = false
                    widgetPickerOpen = true
                },
                onOpenRecents = {
                    pageOverviewOpen = false
                    recentsOpen = true
                },
                onOpenSettings = {
                    pageOverviewOpen = false
                    context.startActivity(Intent(context, MainActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
                },
                onDismiss = { pageOverviewOpen = false }
            )
        }

        if (recentsOpen) {
            val recentEntries = remember(prefsTick, apps, privateSet) {
                prefs.recentPackages()
                    .filter { it !in privateSet }
                    .mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
            }
            RecentAppsSheet(
                recentApps = recentEntries,
                prefs = prefs,
                accent = accent,
                iconShape = iconShape,
                onLaunchApp = { app ->
                    recentsOpen = false
                    launchApp(context, prefs, app)
                },
                onAppInfo = { app ->
                    recentsOpen = false
                    openAppInfo(context, app.packageName)
                },
                onClearRecents = {
                    prefs.clearRecentPackages()
                    prefsTick++
                },
                onDismiss = { recentsOpen = false }
            )
        }
    }
}

private fun computeHoverTarget(
    session: HoverDragSession,
    homeItems: List<HomeItem>,
    gridBounds: Rect,
    dockBounds: Rect,
    currentPage: Int,
    prefs: Prefs,
    density: Density
): HoverTarget? {
    val pos = session.fingerPos
    if (prefs.dockEnabled &&
        !session.isWidget &&
        session.colSpan == 1 &&
        session.rowSpan == 1 &&
        dockBounds.width > 0f &&
        dockBounds.height > 0f &&
        dockBounds.contains(pos)
    ) {
        val otherDockCount = homeItems.count { it.isDock && it.id != session.sourceHomeItem?.id }
        if (otherDockCount < prefs.homeCols) {
            val slotW = dockBounds.width / prefs.homeCols.coerceAtLeast(1)
            val totalSlots = otherDockCount + 1
            val startX = dockBounds.center.x - (slotW * totalSlots) / 2f
            val insertIdx = ((pos.x - startX) / slotW).toInt().coerceIn(0, otherDockCount)
            return HoverTarget.Dock(insertIdx)
        }
    }

    if (gridBounds.width > 0f && gridBounds.height > 0f && gridBounds.contains(pos)) {
        val cols = prefs.homeCols.coerceAtLeast(1)
        val rows = prefs.homeRows.coerceAtLeast(1)
        val hPadPx = with(density) { 16.dp.toPx() }
        val vPadPx = with(density) { 4.dp.toPx() }
        val innerW = (gridBounds.width - hPadPx * 2f).coerceAtLeast(cols.toFloat())
        val innerH = (gridBounds.height - vPadPx * 2f).coerceAtLeast(rows.toFloat())
        val cellPx = minOf(innerW / cols, innerH / rows)
        val originX = gridBounds.left + hPadPx + (innerW - cellPx * cols) / 2f
        val originY = gridBounds.top + vPadPx + (innerH - cellPx * rows) / 2f
        val maxCol = (cols - session.colSpan).coerceAtLeast(0)
        val maxRow = (rows - session.rowSpan).coerceAtLeast(0)
        val col = ((pos.x - originX) / cellPx - (session.colSpan - 1) * 0.5f)
            .toInt()
            .coerceIn(0, maxCol)
        val row = ((pos.y - originY) / cellPx - (session.rowSpan - 1) * 0.5f)
            .toInt()
            .coerceIn(0, maxRow)
        if (prefs.canPlaceAt(
                items = homeItems,
                page = currentPage,
                row = row,
                col = col,
                colSpan = session.colSpan,
                rowSpan = session.rowSpan,
                ignoreItemId = session.sourceHomeItem?.id
            )
        ) {
            return HoverTarget.Grid(currentPage, row, col)
        }
    }
    return null
}

private fun commitHoverPlacement(
    session: HoverDragSession,
    target: HoverTarget,
    homeItems: List<HomeItem>,
    prefs: Prefs
): Boolean {
    val homeItem = session.sourceHomeItem
    if (homeItem != null) {
        return when (target) {
            is HoverTarget.Dock -> prefs.moveHomeItem(homeItem.id, 0, 0, target.insertIndex, toDock = true)
            is HoverTarget.Grid -> prefs.moveHomeItem(homeItem.id, target.page, target.row, target.col, toDock = false)
        }
    }
    val drawerApp = session.sourceDrawerApp ?: return false
    val existingId = "app:${drawerApp.componentName}"
    val existing = homeItems.firstOrNull { it.id == existingId }
    if (existing != null) {
        return when (target) {
            is HoverTarget.Dock -> prefs.moveHomeItem(existing.id, 0, 0, target.insertIndex, toDock = true)
            is HoverTarget.Grid -> prefs.moveHomeItem(existing.id, target.page, target.row, target.col, toDock = false)
        }
    }
    return when (target) {
        is HoverTarget.Dock -> prefs.addHomeApp(
            packageName = drawerApp.packageName,
            componentName = drawerApp.componentName,
            label = drawerApp.label,
            col = target.insertIndex,
            toDock = true
        )
        is HoverTarget.Grid -> prefs.addHomeApp(
            packageName = drawerApp.packageName,
            componentName = drawerApp.componentName,
            label = drawerApp.label,
            page = target.page,
            row = target.row,
            col = target.col,
            toDock = false
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeCanvasColumn(
    prefs: Prefs,
    pagerState: PagerState,
    pageCount: Int,
    homeItems: List<HomeItem>,
    apps: List<AppEntry>,
    shortcutIcons: Map<String, Bitmap>,
    badgeCounts: Map<String, Int>,
    appWidgetHost: AppWidgetHost,
    iconShape: Shape,
    accent: Color,
    drawerProgressProvider: () -> Float,
    hoverSession: HoverDragSession?,
    hoverTarget: HoverTarget?,
    mergingSourceItem: HomeItem?,
    isHomeTouchActive: Boolean,
    onItemTouchChange: (Boolean) -> Unit,
    onGridBounds: (Rect) -> Unit,
    onDockBounds: (Rect) -> Unit,
    onOpenQuickSettings: () -> Unit,
    onOpenDrawer: () -> Unit,
    onSwipeDown: () -> Unit,
    onPinchOverview: () -> Unit,
    onDoneMerge: () -> Unit,
    onLongPressEmpty: (GridSlotTarget) -> Unit,
    onTapHomeItem: (HomeItem) -> Unit,
    onLongPressHomeItem: (HomeItem) -> Unit,
    onStartHoverItem: (HomeItem, Offset) -> Unit,
    onMoveHoverItem: (Offset) -> Unit,
    onEndHoverItem: (Offset) -> Unit
) {
    val activeModeBanner = mergingSourceItem?.let {
        "Tap another app or folder to combine with ${it.label}"
    }
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 48.dp.toPx() }
    val gestureBlocked by rememberUpdatedState(hoverSession != null || mergingSourceItem != null || isHomeTouchActive)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val dp = drawerProgressProvider()
                alpha = (1f - dp * 1.15f).coerceIn(0f, 1f)
                val s = when (prefs.animStyle) {
                    AnimStyle.BOUNCE -> (1f - 0.11f * dp).coerceIn(0.84f, 1.06f)
                    AnimStyle.SOFT -> (1f - 0.09f * dp).coerceIn(0.88f, 1.02f)
                    AnimStyle.SHARP -> (1f - 0.04f * dp).coerceIn(0.95f, 1f)
                    AnimStyle.FLUID -> (1f - 0.08f * dp).coerceIn(0.88f, 1.02f)
                }
                scaleX = s
                scaleY = s
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var triggered = false
                    val startPos = down.position
                    if (gestureBlocked) return@awaitEachGesture
                    while (!triggered) {
                        val event = awaitPointerEvent()
                        if (gestureBlocked) break
                        if (event.changes.any { it.isConsumed }) break
                        if (event.changes.count { it.pressed } >= 2) break
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val dx = change.position.x - startPos.x
                        val dy = change.position.y - startPos.y
                        if (abs(dy) > swipeThresholdPx && abs(dy) > abs(dx) * 1.4f) {
                            triggered = true
                            change.consume()
                            if (dy < 0f) onOpenDrawer() else onSwipeDown()
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var pinchDetected = false
                    do {
                        val event = awaitPointerEvent()
                        if (gestureBlocked) break
                        if (event.changes.count { it.pressed } >= 2 && !pinchDetected) {
                            val zoom = event.calculateZoom()
                            if (zoom < 0.86f || zoom > 1.16f) {
                                pinchDetected = true
                                onPinchOverview()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Clean wallpaper top bar: subtle top-right menu button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenQuickSettings,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f))
                ) {
                    Icon(
                        Icons.Default.MoreHoriz,
                        contentDescription = "Quick settings",
                        tint = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (activeModeBanner != null) {
                Surface(
                    color = Color(0xFF16161C),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(activeModeBanner, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = onDoneMerge) {
                            Text("Done", color = accent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = hoverSession == null && !isHomeTouchActive,
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapAnimationSpec = fluixPagerSnapSpec(prefs)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onGloballyPositioned { onGridBounds(it.boundsInRoot()) }
            ) { pageIdx ->
                val pageOffset = (pagerState.currentPage - pageIdx) + pagerState.currentPageOffsetFraction
                val absOffset = abs(pageOffset)
                val pageScale = when (prefs.animStyle) {
                    AnimStyle.SHARP -> (1f - 0.02f * absOffset).coerceIn(0.96f, 1f)
                    AnimStyle.SOFT -> (1f - 0.09f * absOffset).coerceIn(0.84f, 1f)
                    AnimStyle.BOUNCE -> (1f - 0.11f * absOffset).coerceIn(0.82f, 1f)
                    AnimStyle.FLUID -> (1f - 0.06f * absOffset).coerceIn(0.88f, 1f)
                }
                val pageAlpha = (1f - 0.35f * absOffset).coerceIn(0.4f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = pageScale
                            scaleY = pageScale
                            alpha = pageAlpha
                            if (prefs.animStyle == AnimStyle.BOUNCE) {
                                rotationZ = (pageOffset * 2.2f).coerceIn(-3f, 3f)
                            } else if (prefs.animStyle == AnimStyle.SOFT) {
                                translationX = pageOffset * 28f
                            }
                        }
                ) {
                    val pageItems = remember(homeItems, pageIdx) {
                        homeItems.filter { !it.isDock && it.page == pageIdx }
                    }
                    HomePageGrid(
                        pageIndex = pageIdx,
                        cols = prefs.homeCols,
                        rows = prefs.homeRows,
                        pageItems = pageItems,
                        apps = apps,
                        shortcutIcons = shortcutIcons,
                        badgeCounts = badgeCounts,
                        appWidgetHost = appWidgetHost,
                        iconShape = iconShape,
                        prefs = prefs,
                        accent = accent,
                        hoverSession = hoverSession,
                        hoverTargetGrid = (hoverTarget as? HoverTarget.Grid)?.takeIf { it.page == pageIdx },
                        mergingSourceId = mergingSourceItem?.id,
                        onTouchActiveChange = onItemTouchChange,
                        onLongPressEmpty = { r, c -> onLongPressEmpty(GridSlotTarget(pageIdx, r, c)) },
                        onTapItem = onTapHomeItem,
                        onLongPressItem = onLongPressHomeItem,
                        onStartHoverItem = onStartHoverItem,
                        onMoveHoverItem = onMoveHoverItem,
                        onEndHoverItem = onEndHoverItem
                    )
                }
            }

            if (pageCount > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (p in 0 until pageCount) {
                        val active = pagerState.currentPage == p
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 18.dp else 6.dp,
                            animationSpec = fluixDpSpring(prefs),
                            label = "page_dot_w"
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(width = dotWidth, height = 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) accent else Color.White.copy(alpha = 0.32f)
                                )
                        )
                    }
                }
            }

            if (prefs.dockEnabled) {
                val dockItems = remember(homeItems) { homeItems.filter { it.isDock } }
                val hoverDockInsertIdx = (hoverTarget as? HoverTarget.Dock)?.insertIndex
                HomeDockBar(
                    cols = prefs.homeCols,
                    dockItems = dockItems,
                    apps = apps,
                    shortcutIcons = shortcutIcons,
                    badgeCounts = badgeCounts,
                    iconShape = iconShape,
                    prefs = prefs,
                    accent = accent,
                    hoveringItemId = hoverSession?.sourceHomeItem?.id,
                    hoverInsertIdx = hoverDockInsertIdx,
                    modifier = Modifier.onGloballyPositioned { onDockBounds(it.boundsInRoot()) },
                    onTouchActiveChange = onItemTouchChange,
                    onLongPressEmpty = { c -> onLongPressEmpty(GridSlotTarget(pagerState.currentPage, 0, c)) },
                    onTapItem = onTapHomeItem,
                    onLongPressItem = onLongPressHomeItem,
                    onStartHoverItem = onStartHoverItem,
                    onMoveHoverItem = onMoveHoverItem,
                    onEndHoverItem = onEndHoverItem,
                    onOpenDrawer = onOpenDrawer
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AppsDrawerPill(accent = accent, onClick = onOpenDrawer)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomePageGrid(
    pageIndex: Int,
    cols: Int,
    rows: Int,
    pageItems: List<HomeItem>,
    apps: List<AppEntry>,
    shortcutIcons: Map<String, Bitmap>,
    badgeCounts: Map<String, Int>,
    appWidgetHost: AppWidgetHost,
    iconShape: Shape,
    prefs: Prefs,
    accent: Color,
    hoverSession: HoverDragSession?,
    hoverTargetGrid: HoverTarget.Grid?,
    mergingSourceId: String?,
    onTouchActiveChange: (Boolean) -> Unit,
    onLongPressEmpty: (Int, Int) -> Unit,
    onTapItem: (HomeItem) -> Unit,
    onLongPressItem: (HomeItem) -> Unit,
    onStartHoverItem: (HomeItem, Offset) -> Unit,
    onMoveHoverItem: (Offset) -> Unit,
    onEndHoverItem: (Offset) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        // 1:1 square base cell (~80-88dp on 360-412dp screens) matching 2x1, 2x2, 4x1, 4x2 spans cleanly
        val cellSize = minOf(maxWidth / cols.coerceAtLeast(1), maxHeight / rows.coerceAtLeast(1))
        val originX = (maxWidth - cellSize * cols) / 2f
        val originY = (maxHeight - cellSize * rows) / 2f
        val draggingId = hoverSession?.sourceHomeItem?.id
        val showEmptyOutlines = hoverSession != null

        // Empty cell touch targets & subtle grid hints when hovering
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val occupied = pageItems.any { item ->
                    item.id != draggingId &&
                        r >= item.row && r < item.row + item.rowSpan &&
                        c >= item.col && c < item.col + item.colSpan
                }
                if (!occupied) {
                    Box(
                        modifier = Modifier
                            .offset(x = originX + cellSize * c, y = originY + cellSize * r)
                            .size(width = cellSize, height = cellSize)
                            .clip(cardShapeForStyle(prefs.iconShape, cellSize.value))
                            .then(
                                if (showEmptyOutlines) {
                                    Modifier.border(
                                        1.dp,
                                        Color.White.copy(alpha = 0.12f),
                                        cardShapeForStyle(prefs.iconShape, cellSize.value)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                                onLongClick = { onLongPressEmpty(r, c) }
                            )
                    )
                }
            }
        }

        // Exact empty-space target outline under hovered item (colSpan × rowSpan)
        if (hoverSession != null && hoverTargetGrid != null) {
            val animTargetX by animateDpAsState(
                targetValue = originX + cellSize * hoverTargetGrid.col,
                animationSpec = fluixDpSpring(prefs),
                label = "hover_target_x"
            )
            val animTargetY by animateDpAsState(
                targetValue = originY + cellSize * hoverTargetGrid.row,
                animationSpec = fluixDpSpring(prefs),
                label = "hover_target_y"
            )
            val targetMinSide = minOf((cellSize * hoverSession.colSpan).value, (cellSize * hoverSession.rowSpan).value)
            val targetShape = cardShapeForStyle(prefs.iconShape, targetMinSide)
            Box(
                modifier = Modifier
                    .zIndex(1f)
                    .offset(x = animTargetX, y = animTargetY)
                    .size(width = cellSize * hoverSession.colSpan, height = cellSize * hoverSession.rowSpan)
                    .clip(targetShape)
                    .background(accent.copy(alpha = 0.18f))
                    .border(2.dp, accent.copy(alpha = 0.85f), targetShape)
            )
        }

        // Positioned Home items (Apps, Shortcuts, Folders & Widgets) with 0dp tile/host padding
        pageItems.forEach { item ->
            key(item.id) {
                val isHoverHidden = draggingId == item.id
                val animX by animateDpAsState(
                    targetValue = originX + cellSize * item.col,
                    animationSpec = fluixDpSpring(prefs),
                    label = "tile_x"
                )
                val animY by animateDpAsState(
                    targetValue = originY + cellSize * item.row,
                    animationSpec = fluixDpSpring(prefs),
                    label = "tile_y"
                )
                val isMerging = mergingSourceId == item.id
                HomeGridItemTile(
                    item = item,
                    apps = apps,
                    shortcutIcons = shortcutIcons,
                    badgeCounts = badgeCounts,
                    appWidgetHost = appWidgetHost,
                    iconShape = iconShape,
                    prefs = prefs,
                    accent = accent,
                    cellWidthDp = cellSize.value,
                    cellHeightDp = cellSize.value,
                    isMergeHighlight = mergingSourceId != null,
                    isSelectedForMerge = isMerging,
                    modifier = Modifier
                        .zIndex(if (isMerging) 2f else 0f)
                        .offset(x = animX, y = animY)
                        .size(width = cellSize * item.colSpan, height = cellSize * item.rowSpan)
                        .graphicsLayer { alpha = if (isHoverHidden) 0f else 1f },
                    onTouchActiveChange = onTouchActiveChange,
                    onTapItem = { onTapItem(item) },
                    onLongPressItem = { onLongPressItem(item) },
                    onStartHover = { pos -> onStartHoverItem(item, pos) },
                    onMoveHover = onMoveHoverItem,
                    onEndHover = onEndHoverItem
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeDockBar(
    cols: Int,
    dockItems: List<HomeItem>,
    apps: List<AppEntry>,
    shortcutIcons: Map<String, Bitmap>,
    badgeCounts: Map<String, Int>,
    iconShape: Shape,
    prefs: Prefs,
    accent: Color,
    hoveringItemId: String?,
    hoverInsertIdx: Int?,
    modifier: Modifier = Modifier,
    onTouchActiveChange: (Boolean) -> Unit,
    onLongPressEmpty: (Int) -> Unit,
    onTapItem: (HomeItem) -> Unit,
    onLongPressItem: (HomeItem) -> Unit,
    onStartHoverItem: (HomeItem, Offset) -> Unit,
    onMoveHoverItem: (Offset) -> Unit,
    onEndHoverItem: (Offset) -> Unit,
    onOpenDrawer: () -> Unit
) {
    val sizeScale = prefs.appSizePercent / 100f
    val dockIconSizeDp = (52f * sizeScale).coerceIn(44f, 68f)
    val dockBarHeightDp = maxOf(72f, dockIconSizeDp + 20f).dp
    val invisible = prefs.invisibleDock
    val dockCardShape = cardShapeForStyle(prefs.iconShape, dockBarHeightDp.value)
    val dockRimWidth = FluixCardPalette.rimWidthDp(dockBarHeightDp.value)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppsDrawerPill(accent = accent, onClick = onOpenDrawer)
        Spacer(Modifier.height(6.dp))

        val restingItems = remember(dockItems, hoveringItemId) {
            dockItems.filterNot { it.id == hoveringItemId }.sortedBy { it.col }
        }
        val hasDropGap = hoverInsertIdx != null
        val totalSlots = (restingItems.size + if (hasDropGap) 1 else 0).coerceAtLeast(1)

        val dockContainerMod = Modifier
            .fillMaxWidth()
            .height(dockBarHeightDp)
            .clip(dockCardShape)
            .then(
                if (invisible) {
                    if (hasDropGap) {
                        Modifier.background(Color.White.copy(alpha = 0.05f))
                    } else {
                        Modifier
                    }
                } else {
                    Modifier
                        .background(FluixCardPalette.Matte.copy(alpha = 0.92f))
                        .border(
                            width = dockRimWidth,
                            color = if (hasDropGap) accent.copy(alpha = 0.65f) else FluixCardPalette.DarkRim,
                            shape = dockCardShape
                        )
                }
            )
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = { onLongPressEmpty(restingItems.size) }
            )
            .padding(horizontal = 6.dp)

        // Always symmetrical centered slot layout regardless of odd or even item count
        BoxWithConstraints(modifier = dockContainerMod) {
            val slotW = maxWidth / cols.coerceAtLeast(1)
            val startX = (maxWidth - slotW * totalSlots) / 2f

            if (hoverInsertIdx != null) {
                val safeGapIdx = hoverInsertIdx.coerceIn(0, restingItems.size)
                val gapX by animateDpAsState(
                    targetValue = startX + slotW * safeGapIdx,
                    animationSpec = fluixDpSpring(prefs),
                    label = "dock_gap_x"
                )
                Box(
                    modifier = Modifier
                        .offset(x = gapX)
                        .size(width = slotW, height = dockBarHeightDp)
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.18f))
                        .border(1.5.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                )
            }

            restingItems.forEachIndexed { idx, item ->
                key(item.id) {
                    val visualIdx = if (hoverInsertIdx != null && idx >= hoverInsertIdx) idx + 1 else idx
                    val animX by animateDpAsState(
                        targetValue = startX + slotW * visualIdx,
                        animationSpec = fluixDpSpring(prefs),
                        label = "dock_sym_x"
                    )
                    val bmp = resolveHomeItemBitmap(item, apps, shortcutIcons)
                    val badge = computeItemBadge(item, badgeCounts, prefs)
                    val coordsHolder = remember { CoordinatesHolder() }
                    var isPressed by remember { mutableStateOf(false) }
                    val itemScale by animateFloatAsState(
                        targetValue = if (isPressed) 0.90f else 1f,
                        animationSpec = fluixFloatSpring(prefs),
                        label = "dock_item_scale"
                    )

                    fun resolveRootPos(local: Offset): Offset =
                        coordsHolder.coords?.takeIf { it.isAttached }?.localToRoot(local) ?: local

                    Box(
                        modifier = Modifier
                            .offset(x = animX)
                            .size(width = slotW, height = dockBarHeightDp)
                            .onGloballyPositioned { coordsHolder.coords = it }
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                            }
                            .pointerInput(item.id) {
                                awaitEachGesture {
                                    var touchReported = false
                                    var startedHover = false
                                    var endedCleanly = false
                                    var lastRootPos = Offset.Zero
                                    try {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        isPressed = true
                                        onTouchActiveChange(true)
                                        touchReported = true
                                        lastRootPos = resolveRootPos(down.position)
                                        val longPress = awaitLongPressOrCancellation(down.id)
                                        if (longPress == null) {
                                            endedCleanly = true
                                            val upChange = currentEvent.changes.firstOrNull { it.id == down.id }
                                                ?: currentEvent.changes.firstOrNull()
                                            if (upChange != null && !upChange.pressed &&
                                                (upChange.position - down.position).getDistance() < 20f
                                            ) {
                                                onTapItem(item)
                                            }
                                            return@awaitEachGesture
                                        }
                                        val startPos = longPress.position
                                        lastRootPos = resolveRootPos(startPos)
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: event.changes.firstOrNull()
                                                ?: break
                                            lastRootPos = resolveRootPos(change.position)
                                            if (!change.pressed) {
                                                endedCleanly = true
                                                if (startedHover) {
                                                    onEndHoverItem(lastRootPos)
                                                } else {
                                                    onLongPressItem(item)
                                                }
                                                break
                                            }
                                            val dist = (change.position - startPos).getDistance()
                                            if (!startedHover && dist > 16f) {
                                                startedHover = true
                                                change.consume()
                                                onStartHoverItem(item, lastRootPos)
                                            } else if (startedHover) {
                                                change.consume()
                                                onMoveHoverItem(lastRootPos)
                                            }
                                        }
                                    } finally {
                                        isPressed = false
                                        if (touchReported) onTouchActiveChange(false)
                                        if (startedHover && !endedCleanly) {
                                            onEndHoverItem(lastRootPos)
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val dockItemShape = shapeForIcon(prefs.iconShape, dockIconSizeDp.dp)
                        if (item.type == HomeItemType.FOLDER) {
                            FolderIconPreview(
                                folder = item,
                                apps = apps,
                                shortcutIcons = shortcutIcons,
                                iconShape = dockItemShape,
                                badgeCount = badge,
                                accent = accent,
                                sizeDp = dockIconSizeDp
                            )
                        } else {
                            BadgedHomeIcon(
                                bitmap = bmp,
                                label = item.label,
                                iconShape = dockItemShape,
                                badgeCount = badge,
                                accent = accent,
                                sizeDp = dockIconSizeDp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppsDrawerPill(accent: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Black.copy(alpha = 0.45f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Open app drawer", tint = accent, modifier = Modifier.size(15.dp))
        Text("Apps", color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeGridItemTile(
    item: HomeItem,
    apps: List<AppEntry>,
    shortcutIcons: Map<String, Bitmap>,
    badgeCounts: Map<String, Int>,
    appWidgetHost: AppWidgetHost,
    iconShape: Shape,
    prefs: Prefs,
    accent: Color,
    cellWidthDp: Float,
    cellHeightDp: Float,
    isMergeHighlight: Boolean,
    isSelectedForMerge: Boolean,
    modifier: Modifier = Modifier,
    onTouchActiveChange: (Boolean) -> Unit,
    onTapItem: () -> Unit,
    onLongPressItem: () -> Unit,
    onStartHover: (Offset) -> Unit,
    onMoveHover: (Offset) -> Unit,
    onEndHover: (Offset) -> Unit
) {
    val context = LocalContext.current
    val coordsHolder = remember { CoordinatesHolder() }
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else if (isSelectedForMerge) 1.08f else 1f,
        animationSpec = fluixFloatSpring(prefs),
        label = "slot_scale"
    )
    val badge = computeItemBadge(item, badgeCounts, prefs)
    val scaledIconDp = 58f * (prefs.appSizePercent / 100f)
    val tileIconShape = remember(prefs.iconShape, scaledIconDp) {
        shapeForIcon(prefs.iconShape, scaledIconDp.dp)
    }

    val info = remember(item.appWidgetId, item.type) {
        if (item.type != HomeItemType.WIDGET || item.appWidgetId == -1) null
        else runCatching { AppWidgetManager.getInstance(context).getAppWidgetInfo(item.appWidgetId) }.getOrNull()
    }
    val isWidgetLive = item.type == HomeItemType.WIDGET && info != null && !isMergeHighlight

    fun resolveRootPos(local: Offset): Offset =
        coordsHolder.coords?.takeIf { it.isAttached }?.localToRoot(local) ?: local

    val isMultiCellOrWidget = item.colSpan > 1 || item.rowSpan > 1 || item.type == HomeItemType.WIDGET
    val minTileSideDp = minOf(cellWidthDp * item.colSpan, cellHeightDp * item.rowSpan).coerceAtLeast(48f)
    val multiCardShape = cardShapeForStyle(prefs.iconShape, minTileSideDp)
    val rimWidth = FluixCardPalette.rimWidthDp(minTileSideDp)

    Box(
        modifier = modifier
            .onGloballyPositioned { coordsHolder.coords = it }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (isMultiCellOrWidget || isSelectedForMerge || isMergeHighlight) {
                    Modifier.clip(multiCardShape)
                } else {
                    Modifier
                }
            )
            .then(
                if (isSelectedForMerge) {
                    Modifier
                        .background(accent.copy(alpha = 0.14f))
                        .border(1.5.dp, accent, multiCardShape)
                } else if (isMergeHighlight) {
                    Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.22f),
                        shape = multiCardShape
                    )
                } else {
                    Modifier
                }
            )
            .then(
                if (isWidgetLive) {
                    Modifier
                } else {
                    Modifier.pointerInput(item.id) {
                        awaitEachGesture {
                            var touchReported = false
                            var startedHover = false
                            var endedCleanly = false
                            var lastRootPos = Offset.Zero
                            try {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                isPressed = true
                                onTouchActiveChange(true)
                                touchReported = true
                                lastRootPos = resolveRootPos(down.position)
                                val longPress = awaitLongPressOrCancellation(down.id)
                                if (longPress == null) {
                                    endedCleanly = true
                                    val upChange = currentEvent.changes.firstOrNull { it.id == down.id }
                                        ?: currentEvent.changes.firstOrNull()
                                    if (upChange != null && !upChange.pressed &&
                                        (upChange.position - down.position).getDistance() < 20f
                                    ) {
                                        onTapItem()
                                    }
                                    return@awaitEachGesture
                                }
                                val startPos = longPress.position
                                lastRootPos = resolveRootPos(startPos)
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break
                                    lastRootPos = resolveRootPos(change.position)
                                    if (!change.pressed) {
                                        endedCleanly = true
                                        if (startedHover) {
                                            onEndHover(lastRootPos)
                                        } else {
                                            onLongPressItem()
                                        }
                                        break
                                    }
                                    val dist = (change.position - startPos).getDistance()
                                    if (!startedHover && dist > 16f) {
                                        startedHover = true
                                        change.consume()
                                        onStartHover(lastRootPos)
                                    } else if (startedHover) {
                                        change.consume()
                                        onMoveHover(lastRootPos)
                                    }
                                }
                            } finally {
                                isPressed = false
                                if (touchReported) onTouchActiveChange(false)
                                if (startedHover && !endedCleanly) {
                                    onEndHover(lastRootPos)
                                }
                            }
                        }
                    }
                }
            ),
        contentAlignment = if (isMultiCellOrWidget) Alignment.Center else Alignment.TopCenter
    ) {
        val itemBitmap = remember(item.id, item.customIconPath, item.colSpan, item.rowSpan, apps, shortcutIcons) {
            resolveHomeItemBitmap(item, apps, shortcutIcons)
        }
        when (item.type) {
            HomeItemType.WIDGET -> {
                if (info != null) {
                    val wDp = (cellWidthDp * item.colSpan).roundToInt().coerceAtLeast(48)
                    val hDp = (cellHeightDp * item.rowSpan).roundToInt().coerceAtLeast(48)
                    val widgetCardShape = cardShapeForStyle(prefs.iconShape, minOf(wDp, hDp).toFloat())
                    val awm = remember(context) { AppWidgetManager.getInstance(context) }

                    fun pushWidgetBounds(view: AppWidgetHostView) {
                        view.setPadding(0, 0, 0, 0)
                        val sizeBundle = Bundle().apply {
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, wDp)
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, hDp)
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, wDp)
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, hDp)
                        }
                        runCatching { awm.updateAppWidgetOptions(item.appWidgetId, sizeBundle) }
                        runCatching {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                view.updateAppWidgetSize(
                                    sizeBundle,
                                    listOf(SizeF(wDp.toFloat(), hDp.toFloat()))
                                )
                            } else {
                                @Suppress("DEPRECATION")
                                view.updateAppWidgetSize(sizeBundle, wDp, hDp, wDp, hDp)
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize().clip(widgetCardShape)) {
                        key(item.id, item.colSpan, item.rowSpan) {
                            AndroidView(
                                factory = { ctx ->
                                    appWidgetHost.createView(ctx, item.appWidgetId, info).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        setPadding(0, 0, 0, 0)
                                        pushWidgetBounds(this)
                                    }
                                },
                                update = { view ->
                                    pushWidgetBounds(view)
                                    view.requestLayout()
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                } else if (item.colSpan > 1 || item.rowSpan > 1) {
                    val wgImg = remember(itemBitmap) { itemBitmap?.asImageBitmap() }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(multiCardShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (wgImg != null) {
                            Image(
                                bitmap = wgImg,
                                contentDescription = item.label,
                                contentScale = ContentScale.Crop,
                                filterQuality = FilterQuality.High,
                                modifier = Modifier.fillMaxSize().clip(multiCardShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(FluixCardPalette.Matte)
                                    .border(rimWidth, FluixCardPalette.DarkRim, multiCardShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(item.label.take(2).uppercase(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BadgedHomeIcon(
                            bitmap = itemBitmap,
                            label = item.label,
                            iconShape = tileIconShape,
                            badgeCount = badge,
                            accent = accent,
                            sizeDp = scaledIconDp
                        )
                        Spacer(Modifier.height(2.dp))
                        HomeLabelText(
                            text = item.label.ifBlank { item.packageName },
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
            }
            HomeItemType.FOLDER -> {
                if (item.colSpan > 1 || item.rowSpan > 1) {
                    ExpandedFolderTile(
                        folder = item,
                        apps = apps,
                        shortcutIcons = shortcutIcons,
                        iconShape = tileIconShape,
                        cardShape = multiCardShape,
                        rimWidth = rimWidth,
                        badgeCount = badge,
                        accent = accent
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        FolderIconPreview(
                            folder = item,
                            apps = apps,
                            shortcutIcons = shortcutIcons,
                            iconShape = tileIconShape,
                            badgeCount = badge,
                            accent = accent,
                            sizeDp = scaledIconDp
                        )
                        Spacer(Modifier.height(2.dp))
                        HomeLabelText(
                            text = item.label.ifBlank { "Folder" },
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
            }
            HomeItemType.SHORTCUT, HomeItemType.APP -> {
                if (item.colSpan > 1 || item.rowSpan > 1) {
                    val scBitmap = remember(itemBitmap) { itemBitmap?.asImageBitmap() }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(multiCardShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (scBitmap != null) {
                            Image(
                                bitmap = scBitmap,
                                contentDescription = item.label,
                                contentScale = ContentScale.Crop,
                                filterQuality = FilterQuality.High,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(multiCardShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(FluixCardPalette.Matte)
                                    .border(rimWidth, FluixCardPalette.DarkRim, multiCardShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    item.label.ifBlank { item.packageName }.take(2).uppercase(),
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (badge > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                                    .border(1.5.dp, Color.Black, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (badge > 9) "9+" else "$badge",
                                    color = if (accent.luminance() > 0.78f) Color.Black else Color.White,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    // Frame-perfect 1×1 parity for system apps & unbadged shortcuts (0dp root padding, 58dp fitCenter icon, 2dp/4dp label margins)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BadgedHomeIcon(
                            bitmap = itemBitmap,
                            label = item.label,
                            iconShape = tileIconShape,
                            badgeCount = badge,
                            accent = accent,
                            sizeDp = scaledIconDp
                        )
                        Spacer(Modifier.height(2.dp))
                        HomeLabelText(
                            text = item.label.ifBlank { item.packageName },
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun computeItemBadge(
    item: HomeItem,
    badgeCounts: Map<String, Int>,
    prefs: Prefs
): Int {
    if (!prefs.notificationBadgesEnabled) return 0
    return if (item.type == HomeItemType.FOLDER) {
        item.children.sumOf { badgeCounts[it.packageName] ?: 0 }
    } else {
        badgeCounts[item.packageName] ?: 0
    }
}

@Composable
private fun HomeLabelText(
    text: String,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    Text(
        text = text,
        color = Color.White,
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = modifier,
        style = TextStyle(
            letterSpacing = (-0.02).em,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            shadow = Shadow(
                color = Color(0xE6000000),
                offset = Offset(0f, with(density) { 1.dp.toPx() }),
                blurRadius = with(density) { 3.dp.toPx() }
            )
        )
    )
}

@Composable
private fun BadgedHomeIcon(
    bitmap: Bitmap?,
    label: String,
    iconShape: Shape,
    badgeCount: Int,
    accent: Color,
    sizeDp: Float
) {
    val badgeTextColor = if (accent.luminance() > 0.78f) Color.Black else Color.White
    Box(
        modifier = Modifier.requiredSize(sizeDp.dp)
    ) {
        if (bitmap != null) {
            ThemedIconImageView(
                bitmap = bitmap,
                contentDescription = label,
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER,
                modifier = Modifier.fillMaxSize().clip(iconShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(iconShape)
                    .background(FluixCardPalette.Matte)
                    .border(1.dp, FluixCardPalette.DarkRim, iconShape),
                contentAlignment = Alignment.Center
            ) {
                Text(label.take(2).uppercase(), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(accent)
                    .border(1.5.dp, Color.Black, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else "$badgeCount",
                    color = badgeTextColor,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun FolderIconPreview(
    folder: HomeItem,
    apps: List<AppEntry>,
    shortcutIcons: Map<String, Bitmap>,
    iconShape: Shape,
    badgeCount: Int,
    accent: Color,
    sizeDp: Float
) {
    val previewChildren = folder.children.take(4)
    Box(
        modifier = Modifier.requiredSize(sizeDp.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(iconShape)
                .background(FluixCardPalette.Matte.copy(alpha = 0.85f))
                .border(1.dp, FluixCardPalette.DarkRim, iconShape)
                .padding(5.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                for (r in 0..1) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (c in 0..1) {
                            val child = previewChildren.getOrNull(r * 2 + c)
                            val bmp = remember(child?.id, child?.customIconPath, apps, shortcutIcons) {
                                child?.let { resolveFolderChildBitmap(it, apps, shortcutIcons) }
                            }
                            val childImg = remember(bmp) { bmp?.asImageBitmap() }
                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                if (child != null && childImg != null) {
                                    Image(
                                        bitmap = childImg,
                                        contentDescription = child.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(accent)
                    .border(1.5.dp, Color.Black, CircleShape)
            )
        }
    }
}

@Composable
private fun ExpandedFolderTile(
    folder: HomeItem,
    apps: List<AppEntry>,
    shortcutIcons: Map<String, Bitmap>,
    iconShape: Shape,
    cardShape: Shape,
    rimWidth: Dp,
    badgeCount: Int,
    accent: Color
) {
    val preview = folder.children.take((folder.colSpan * 3).coerceIn(3, 9))
    val cols = (folder.colSpan * 2).coerceIn(2, 4)
    Surface(
        color = FluixCardPalette.Matte,
        shape = cardShape,
        modifier = Modifier
            .fillMaxSize()
            .border(rimWidth, FluixCardPalette.DarkRim, cardShape)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(folder.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (badgeCount > 0) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(accent))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                preview.chunked(cols).forEach { rowKids ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        rowKids.forEach { child ->
                            val bmp = remember(child.id, child.customIconPath, apps, shortcutIcons) {
                                resolveFolderChildBitmap(child, apps, shortcutIcons)
                            }
                            val childImg = remember(bmp) { bmp?.asImageBitmap() }
                            if (childImg != null) {
                                Image(
                                    bitmap = childImg,
                                    contentDescription = child.label,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(28.dp).clip(iconShape)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppDrawerSheet(
    listState: LazyListState,
    drawerProgressProvider: () -> Float,
    query: String,
    searchExpanded: Boolean,
    grouping: DrawerGrouping,
    suggestions: List<AppEntry>,
    visibleApps: List<AppEntry>,
    contacts: List<ContactEntry>,
    contactsEnabled: Boolean,
    contactsPermGranted: Boolean,
    badgeCounts: Map<String, Int>,
    prefs: Prefs,
    accent: Color,
    iconShape: Shape,
    onToggleSearch: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onOpenQuickSettings: () -> Unit,
    onSetGrouping: (DrawerGrouping) -> Unit,
    onRequestContactsPerm: () -> Unit,
    onCallContact: (ContactEntry) -> Unit,
    onCloseDrawer: () -> Unit,
    onClickApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onStartDragApp: (AppEntry, Offset) -> Unit,
    onMoveDragApp: (Offset) -> Unit,
    onDropDragApp: (Offset) -> Unit,
    onWebSearch: () -> Unit
) {
    val cols = prefs.homeCols
    val currentOnClose by rememberUpdatedState(onCloseDrawer)
    val groupedSections = remember(visibleApps, grouping, query) {
        if (query.isNotBlank() || grouping == DrawerGrouping.FLAT) {
            listOf("" to visibleApps)
        } else {
            visibleApps.groupBy { it.categoryName }.entries
                .sortedBy { it.key }
                .map { it.key to it.value }
        }
    }

    val drawerNestedScroll = remember {
        var pullDown = 0f
        var closedThisGesture = false
        fun isAtTop(): Boolean =
            !listState.canScrollBackward ||
                (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset <= 4)

        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    if (available.y > 0f && isAtTop()) {
                        pullDown += available.y
                        if (!closedThisGesture && pullDown > 10f) {
                            closedThisGesture = true
                            pullDown = 0f
                            currentOnClose()
                        }
                        return Offset(0f, available.y)
                    } else if (available.y < 0f) {
                        pullDown = 0f
                        closedThisGesture = false
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && isAtTop()) {
                    pullDown += available.y
                    if (!closedThisGesture && pullDown > 10f) {
                        closedThisGesture = true
                        pullDown = 0f
                        currentOnClose()
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val shouldClose = !closedThisGesture && isAtTop() && available.y > 35f
                pullDown = 0f
                closedThisGesture = false
                if (shouldClose) {
                    currentOnClose()
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val dp = drawerProgressProvider()
                alpha = dp.coerceIn(0f, 1f)
                translationY = (1f - dp) * 160f
                val s = 0.95f + 0.05f * dp
                scaleX = s
                scaleY = s
            }
    ) {
        // Drawer Top Drag Handle (swipe down anywhere here closes drawer immediately)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startY = down.position.y
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            if (change.position.y - startY > 12f) {
                                change.consume()
                                currentOnClose()
                                break
                            }
                        }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.28f))
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Apps", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCloseDrawer, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Default.KeyboardArrowDown,
                            contentDescription = "Close drawer",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onToggleSearch, modifier = Modifier.size(34.dp)) {
                        Icon(
                            if (searchExpanded) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Search drawer",
                            tint = if (searchExpanded) accent else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onOpenQuickSettings, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.MoreHoriz, contentDescription = "Quick settings", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                    }
                }
            }

            AnimatedVisibility(
                visible = searchExpanded,
                enter = fadeIn(fluixTween(prefs, 200)) + expandVertically(fluixTween(prefs, 220)),
                exit = fadeOut(fluixTween(prefs, 150)) + shrinkVertically(fluixTween(prefs, 160))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1A1A22))
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text("Filter apps, contacts, web...", color = Color(0xFF9A9AA6), fontSize = 13.sp)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            cursorBrush = SolidColor(accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { onSubmitSearch() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color(0xFF9A9AA6), modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(drawerNestedScroll)
                .padding(horizontal = 12.dp)
        ) {
            if (query.isBlank() && suggestions.isNotEmpty()) {
                item(key = "suggestions_header") {
                    Text("Suggestions", color = Color(0xFF9A9AA6), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp))
                    Spacer(Modifier.height(6.dp))
                    AppGridRow(
                        rowApps = suggestions,
                        cols = cols,
                        prefs = prefs,
                        iconShape = iconShape,
                        badgeCounts = badgeCounts,
                        onClickApp = onClickApp,
                        onLongPressApp = onLongPressApp,
                        onStartDragApp = onStartDragApp,
                        onMoveDragApp = onMoveDragApp,
                        onDropDragApp = onDropDragApp
                    )
                }
            }

            if (query.isNotBlank() && contactsEnabled) {
                item(key = "contacts_block") {
                    if (!contactsPermGranted) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF18181F))
                                .clickable(onClick = onRequestContactsPerm)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Contacts, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            Text("Allow Contacts search", color = Color.White, fontSize = 13.sp)
                        }
                    } else if (contacts.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Contacts", color = Color(0xFF9A9AA6), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 4.dp))
                            contacts.forEach { c ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF18181F))
                                        .clickable { onCallContact(c) }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(c.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        if (c.phone.isNotBlank()) Text(c.phone, color = Color(0xFF9A9AA6), fontSize = 11.sp)
                                    }
                                    Icon(Icons.Default.Call, contentDescription = "Call", tint = accent, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            groupedSections.forEach { (sectionTitle, sectionApps) ->
                if (sectionTitle.isNotBlank()) {
                    item(key = "sec_$sectionTitle") {
                        Text(
                            text = sectionTitle,
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                val rows = sectionApps.chunked(cols)
                items(rows, key = { row -> "${sectionTitle}_${row.first().componentName}" }) { rowApps ->
                    AppGridRow(
                        rowApps = rowApps,
                        cols = cols,
                        prefs = prefs,
                        iconShape = iconShape,
                        badgeCounts = badgeCounts,
                        onClickApp = onClickApp,
                        onLongPressApp = onLongPressApp,
                        onStartDragApp = onStartDragApp,
                        onMoveDragApp = onMoveDragApp,
                        onDropDragApp = onDropDragApp
                    )
                }
            }

            if (query.isNotBlank()) {
                item(key = "web_search") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF1A1A22))
                            .clickable(onClick = onWebSearch)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Public, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Text("Search Google for \"$query\"", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            item(key = "bottom_spacer") { Spacer(Modifier.height(36.dp)) }
        }
    }
}

@Composable
private fun AppGridRow(
    rowApps: List<AppEntry>,
    cols: Int,
    prefs: Prefs,
    iconShape: Shape,
    badgeCounts: Map<String, Int>,
    onClickApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onStartDragApp: (AppEntry, Offset) -> Unit,
    onMoveDragApp: (Offset) -> Unit,
    onDropDragApp: (Offset) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (idx in 0 until cols) {
            val app = rowApps.getOrNull(idx)
            if (app != null) {
                val coordsHolder = remember { CoordinatesHolder() }
                var pressed by remember { mutableStateOf(false) }
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.86f else 1f,
                    animationSpec = fluixFloatSpring(prefs),
                    label = "grid_app_scale"
                )
                val badge = if (prefs.notificationBadgesEnabled) badgeCounts[app.packageName] ?: 0 else 0

                fun resolveRootPos(local: Offset): Offset =
                    coordsHolder.coords?.takeIf { it.isAttached }?.localToRoot(local) ?: local

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { coordsHolder.coords = it }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(RoundedCornerShape(12.dp))
                        .pointerInput(app.componentName) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                pressed = true
                                val longPress = awaitLongPressOrCancellation(down.id)
                                if (longPress == null) {
                                    pressed = false
                                    val movedFar = (currentEvent.changes.firstOrNull()?.position ?: down.position) - down.position
                                    val upEvent = currentEvent.changes.firstOrNull()
                                    if (upEvent != null && !upEvent.pressed && movedFar.getDistance() < 20f) {
                                        onClickApp(app)
                                    }
                                    return@awaitEachGesture
                                }

                                var startedDrag = false
                                val startPos = longPress.position
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull() ?: break
                                    if (!change.pressed) {
                                        pressed = false
                                        if (startedDrag) {
                                            onDropDragApp(resolveRootPos(change.position))
                                        } else {
                                            onLongPressApp(app)
                                        }
                                        break
                                    }
                                    val dist = (change.position - startPos).getDistance()
                                    if (!startedDrag && dist > 26f) {
                                        startedDrag = true
                                        onStartDragApp(app, resolveRootPos(change.position))
                                    } else if (startedDrag) {
                                        change.consume()
                                        onMoveDragApp(resolveRootPos(change.position))
                                    }
                                }
                            }
                        }
                        .padding(vertical = 6.dp, horizontal = 2.dp)
                ) {
                    BadgedHomeIcon(
                        bitmap = app.icon,
                        label = app.label,
                        iconShape = iconShape,
                        badgeCount = badge,
                        accent = Color.White,
                        sizeDp = (48f * (prefs.appSizePercent / 100f)).coerceAtMost(84f)
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = app.label,
                        color = Color.White,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}
