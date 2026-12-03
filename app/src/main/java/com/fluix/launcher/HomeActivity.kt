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
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private class FluixAppWidgetHostView(
    context: Context,
    private val onLongPressTrigger: () -> Unit
) : AppWidgetHostView(context) {
    private val handler = Handler(Looper.getMainLooper())
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var downX = 0f
    private var downY = 0f
    private var longPressed = false

    private val longPressRunnable = Runnable {
        longPressed = true
        onLongPressTrigger()
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                longPressed = false
                handler.removeCallbacks(longPressRunnable)
                handler.postDelayed(longPressRunnable, 500L)
            }
            MotionEvent.ACTION_MOVE -> {
                if (hypot(ev.x - downX, ev.y - downY) > touchSlop) {
                    handler.removeCallbacks(longPressRunnable)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                if (longPressed) {
                    longPressed = false
                    return true
                }
            }
        }
        return longPressed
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
    private var widgetLongPressHandler by mutableStateOf<(Int) -> Unit>({})
    private var lastBlurRadius: Int = -1
    private var pendingWidgetConfigCallback: ((Boolean) -> Unit)? = null
    private val appWidgetHost by lazy {
        object : AppWidgetHost(applicationContext, 1024) {
            override fun onCreateView(
                context: Context,
                appWidgetId: Int,
                appWidget: AppWidgetProviderInfo?
            ): AppWidgetHostView {
                return FluixAppWidgetHostView(context) {
                    widgetLongPressHandler(appWidgetId)
                }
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
                onRegisterWidgetLongPress = { widgetLongPressHandler = it },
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
    onRegisterWidgetLongPress: ((Int) -> Unit) -> Unit,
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
    var contacts by remember { mutableStateOf<List<ContactEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var drawerSearchExpanded by remember { mutableStateOf(false) }
    var drawerTarget by remember { mutableStateOf(false) }
    var quickSettingsOpen by remember { mutableStateOf(false) }
    var emptySpaceSlot by remember { mutableStateOf<GridSlotTarget?>(null) }
    var widgetPickerOpen by remember { mutableStateOf(false) }
    var addAppMode by remember { mutableStateOf<String?>(null) } // "home", "folder:<id>"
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
    var movingHomeItem by remember { mutableStateOf<HomeItem?>(null) }
    var mergingSourceItem by remember { mutableStateOf<HomeItem?>(null) }
    var placingDrawerApp by remember { mutableStateOf<AppEntry?>(null) }
    var draggingDrawerApp by remember { mutableStateOf<AppEntry?>(null) }
    var dragFingerPos by remember { mutableStateOf(Offset.Zero) }
    var gridBounds by remember { mutableStateOf(Rect.Zero) }
    var dockBounds by remember { mutableStateOf(Rect.Zero) }
    var editHomeMode by remember { mutableStateOf(false) }

    var pendingWidgetEntry by remember { mutableStateOf<WidgetProviderEntry?>(null) }
    var pendingWidgetId by remember { mutableIntStateOf(-1) }

    val badgeCounts by NotificationBadgeStore.counts.collectAsState()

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
    val iconShape = remember(prefsTick) { shapeForIcon(prefs.iconShape) }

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
            if (sendDecipherNotification(context)) {
                Toast.makeText(context, "Stealth notification sent", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Allow notifications for Stealth alert", Toast.LENGTH_SHORT).show()
        }
    }

    fun triggerStealthDecipher() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            if (sendDecipherNotification(context)) {
                Toast.makeText(context, "Stealth notification sent", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Could not send Stealth notification", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun addCommittedWidget(entry: WidgetProviderEntry, id: Int) {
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
        val dm = context.resources.displayMetrics
        val screenWdp = (dm.widthPixels / dm.density).roundToInt().coerceAtLeast(320)
        val screenHdp = (dm.heightPixels / dm.density).roundToInt().coerceAtLeast(560)
        val cellWdp = ((screenWdp - 20) / prefs.homeCols.coerceAtLeast(1)).coerceAtLeast(56)
        val cellHdp = ((screenHdp - 140) / prefs.homeRows.coerceAtLeast(1)).coerceAtLeast(72)
        val minW = (entry.defaultColSpan * cellWdp).coerceAtLeast(64)
        val minH = (entry.defaultRowSpan * cellHdp).coerceAtLeast(64)
        val sizeBundle = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, minW)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, minH)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minW)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minH)
        }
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
            movingHomeItem = null
            mergingSourceItem = null
            placingDrawerApp = null
            openFolderId = null
            emptySpaceSlot = null
            widgetPickerOpen = false
            addAppMode = null
            pageOverviewOpen = false
            recentsOpen = false
            editHomeMode = false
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
                    if (apps.isEmpty()) {
                        scope.launch { apps = loadInstalledApps(context) }
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    closeDrawer()
                    selectedHomeItem = null
                    movingHomeItem = null
                    mergingSourceItem = null
                    placingDrawerApp = null
                    openFolderId = null
                    emptySpaceSlot = null
                    widgetPickerOpen = false
                    addAppMode = null
                    pageOverviewOpen = false
                    recentsOpen = false
                    editHomeMode = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(homeItems) {
        onRegisterWidgetLongPress { widgetId ->
            val match = homeItems.firstOrNull { it.type == HomeItemType.WIDGET && it.appWidgetId == widgetId }
            if (match != null) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                selectedHomeItem = match
            }
        }
    }

    LaunchedEffect(drawerTarget, prefsTick) {
        val target = if (drawerTarget) 1f else 0f
        onUpdateBlur(target)
        if (!drawerTarget) {
            selectedDrawerApp = null
        }
        val animSpec = if (prefs.lightweightMode || prefs.animStyle == AnimStyle.SHARP) {
            tween<Float>(durationMillis = 75)
        } else {
            spring<Float>(
                dampingRatio = if (prefs.animStyle == AnimStyle.BOUNCE) 0.72f else Spring.DampingRatioNoBouncy,
                stiffness = if (prefs.animStyle == AnimStyle.SOFT) 880f else 1500f
            )
        }
        drawerProgress.animateTo(target, animSpec)
        if (!drawerTarget && draggingDrawerApp == null &&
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
            movingHomeItem != null ||
            mergingSourceItem != null ||
            placingDrawerApp != null ||
            editHomeMode
    ) {
        when {
            selectedDrawerApp != null -> selectedDrawerApp = null
            selectedHomeItem != null -> selectedHomeItem = null
            openFolderId != null -> openFolderId = null
            widgetPickerOpen -> widgetPickerOpen = false
            addAppMode != null -> addAppMode = null
            emptySpaceSlot != null -> emptySpaceSlot = null
            pageOverviewOpen -> pageOverviewOpen = false
            recentsOpen -> recentsOpen = false
            movingHomeItem != null -> movingHomeItem = null
            mergingSourceItem != null -> mergingSourceItem = null
            placingDrawerApp != null -> placingDrawerApp = null
            editHomeMode -> editHomeMode = false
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
                        movingHomeItem = movingHomeItem,
                        mergingSourceItem = mergingSourceItem,
                        placingDrawerApp = placingDrawerApp,
                        editHomeMode = editHomeMode,
                        onGridBounds = { gridBounds = it },
                        onDockBounds = { dockBounds = it },
                        onOpenQuickSettings = { quickSettingsOpen = !quickSettingsOpen },
                        onOpenDrawer = {
                            drawerSearchExpanded = false
                            drawerTarget = true
                        },
                        onSwipeDown = {
                            if (prefs.swipeDownAction == SwipeDownAction.NOTIFICATIONS) {
                                if (!expandNotificationShade(context)) {
                                    drawerSearchExpanded = true
                                    drawerTarget = true
                                }
                            } else {
                                drawerSearchExpanded = true
                                drawerTarget = true
                            }
                        },
                        onPinchOverview = { pageOverviewOpen = true },
                        onDoneMode = {
                            movingHomeItem = null
                            mergingSourceItem = null
                            placingDrawerApp = null
                            editHomeMode = false
                        },
                        onLongPressEmpty = { slot ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            emptySpaceSlot = slot
                        },
                        onTapEmptySlot = { page, row, col, isDock ->
                            val moving = movingHomeItem
                            val placing = placingDrawerApp
                            when {
                                moving != null -> {
                                    prefs.moveHomeItem(moving.id, page, row, col, toDock = isDock)
                                    homeItems = prefs.homeItems()
                                    movingHomeItem = null
                                }
                                placing != null -> {
                                    prefs.addHomeApp(
                                        placing.packageName,
                                        placing.componentName,
                                        placing.label,
                                        page = page,
                                        row = row,
                                        col = col,
                                        toDock = isDock
                                    )
                                    homeItems = prefs.homeItems()
                                    placingDrawerApp = null
                                }
                            }
                        },
                        onTapHomeItem = { tapped ->
                            val moving = movingHomeItem
                            val merging = mergingSourceItem
                            val placing = placingDrawerApp
                            when {
                                merging != null -> {
                                    if (prefs.mergeItemsIntoFolder(merging.id, tapped.id)) {
                                        homeItems = prefs.homeItems()
                                        Toast.makeText(context, "Added to folder", Toast.LENGTH_SHORT).show()
                                    }
                                    mergingSourceItem = null
                                }
                                moving != null -> {
                                    if (tapped.type == HomeItemType.FOLDER &&
                                        (moving.type == HomeItemType.APP || moving.type == HomeItemType.SHORTCUT)
                                    ) {
                                        prefs.mergeItemsIntoFolder(moving.id, tapped.id)
                                    } else {
                                        prefs.moveHomeItem(moving.id, tapped.page, tapped.row, tapped.col, toDock = tapped.isDock)
                                    }
                                    homeItems = prefs.homeItems()
                                    movingHomeItem = null
                                }
                                placing != null -> {
                                    if (tapped.type == HomeItemType.FOLDER) {
                                        prefs.addChildToFolder(
                                            tapped.id,
                                            HomeFolderChild(
                                                id = "app:${placing.componentName}",
                                                type = HomeItemType.APP,
                                                packageName = placing.packageName,
                                                componentName = placing.componentName,
                                                label = placing.label
                                            )
                                        )
                                    } else {
                                        prefs.addHomeApp(placing.packageName, placing.componentName, placing.label, page = tapped.page)
                                    }
                                    homeItems = prefs.homeItems()
                                    placingDrawerApp = null
                                }
                                editHomeMode -> selectedHomeItem = tapped
                                tapped.type == HomeItemType.FOLDER -> openFolderId = tapped.id
                                else -> launchHomeItem(context, prefs, tapped)
                            }
                        },
                        onLongPressHomeItem = { held ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            selectedHomeItem = held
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
                            draggingDrawerApp = app
                            dragFingerPos = pos
                            drawerTarget = false
                        },
                        onMoveDragApp = { pos -> dragFingerPos = pos },
                        onDropDragApp = { pos ->
                            val dropped = draggingDrawerApp
                            draggingDrawerApp = null
                            if (dropped != null) {
                                handleDropFromDrawer(
                                    dropped = dropped,
                                    pos = pos,
                                    gridBounds = gridBounds,
                                    dockBounds = dockBounds,
                                    currentPage = pagerState.currentPage,
                                    prefs = prefs
                                )
                                homeItems = prefs.homeItems()
                                Toast.makeText(context, "Added ${dropped.label}", Toast.LENGTH_SHORT).show()
                            }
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

        // Floating dragged icon from Drawer to Home
        val dragging = draggingDrawerApp
        if (dragging != null) {
            val density = LocalDensity.current
            val halfPx = with(density) { 28.dp.toPx() }
            val dragImg = remember(dragging.icon) { dragging.icon.asImageBitmap() }
            Image(
                bitmap = dragImg,
                contentDescription = dragging.label,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (dragFingerPos.x - halfPx).roundToInt(),
                            (dragFingerPos.y - halfPx).roundToInt()
                        )
                    }
                    .size(56.dp)
                    .graphicsLayer {
                        scaleX = 1.15f
                        scaleY = 1.15f
                        alpha = 0.92f
                    }
                    .clip(iconShape)
            )
        }

        // Overlays & Modal Sheets
        if (quickSettingsOpen) {
            QuickSettingsOverlay(
                prefs = prefs,
                accent = accent,
                canEditHome = !drawerTarget && homeItems.isNotEmpty(),
                editHomeMode = editHomeMode,
                onToggleEditHome = {
                    quickSettingsOpen = false
                    editHomeMode = !editHomeMode
                    movingHomeItem = null
                },
                onTriggerDecipher = {
                    quickSettingsOpen = false
                    triggerStealthDecipher()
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
                onOpenAddApp = {
                    addAppMode = "home"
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
                onEditLayout = {
                    emptySpaceSlot = null
                    editHomeMode = true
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
            val isOnHome = homeItems.any { !it.isDock && it.type == HomeItemType.APP && it.componentName == drawerApp.componentName }
            val isOnDock = homeItems.any { it.isDock && it.type == HomeItemType.APP && it.componentName == drawerApp.componentName }
            DrawerAppActionSheet(
                app = drawerApp,
                onHome = isOnHome,
                onDock = isOnDock,
                isPrivate = drawerApp.packageName in privateSet,
                isHidden = drawerApp.packageName in hiddenSet,
                prefs = prefs,
                accent = accent,
                iconShape = iconShape,
                onOpenApp = {
                    selectedDrawerApp = null
                    launchApp(context, prefs, drawerApp)
                    closeDrawer()
                },
                onToggleHome = {
                    if (isOnHome) {
                        prefs.removeHomeItem("app:${drawerApp.componentName}")
                        Toast.makeText(context, "Removed ${drawerApp.label} from Home", Toast.LENGTH_SHORT).show()
                    } else {
                        prefs.addHomeApp(drawerApp.packageName, drawerApp.componentName, drawerApp.label, page = pagerState.currentPage)
                        Toast.makeText(context, "Added ${drawerApp.label} to Home", Toast.LENGTH_SHORT).show()
                    }
                    homeItems = prefs.homeItems()
                    selectedDrawerApp = null
                },
                onToggleDock = {
                    if (isOnDock) {
                        prefs.removeHomeItem("app:${drawerApp.componentName}")
                    } else {
                        val added = prefs.addHomeApp(drawerApp.packageName, drawerApp.componentName, drawerApp.label, toDock = true)
                        if (!added) Toast.makeText(context, "Dock is full", Toast.LENGTH_SHORT).show()
                    }
                    homeItems = prefs.homeItems()
                    selectedDrawerApp = null
                },
                onPlaceOnHome = {
                    placingDrawerApp = drawerApp
                    selectedDrawerApp = null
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
                            bmp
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
                    Toast.makeText(context, "Pinned ${sc.label} to Home", Toast.LENGTH_SHORT).show()
                },
                onTogglePrivate = {
                    prefs.togglePrivate(drawerApp.packageName)
                    privateSet = prefs.privatePackages()
                    selectedDrawerApp = null
                },
                onToggleHidden = {
                    prefs.toggleHidden(drawerApp.packageName)
                    hiddenSet = prefs.hiddenPackages()
                    selectedDrawerApp = null
                },
                onShare = {
                    selectedDrawerApp = null
                    shareApp(context, drawerApp.label, drawerApp.packageName)
                },
                onOpenAppInfo = {
                    selectedDrawerApp = null
                    openAppInfo(context, drawerApp.packageName)
                },
                onForceStop = {
                    selectedDrawerApp = null
                    openAppInfo(context, drawerApp.packageName, showForceStopHint = true)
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
                onMove = {
                    movingHomeItem = homeItem
                    selectedHomeItem = null
                    editHomeMode = false
                },
                onToggleDock = {
                    if (homeItem.isDock) {
                        prefs.undockHomeItem(homeItem.id, pagerState.currentPage)
                        homeItems = prefs.homeItems()
                        selectedHomeItem = null
                        Toast.makeText(context, "Moved ${homeItem.label} to Home", Toast.LENGTH_SHORT).show()
                    } else if (prefs.dockHomeItem(homeItem.id)) {
                        homeItems = prefs.homeItems()
                        selectedHomeItem = null
                        Toast.makeText(context, "Moved ${homeItem.label} to Dock", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Dock is full — use Move to swap a slot", Toast.LENGTH_SHORT).show()
                    }
                },
                onCreateFolderFromItem = {
                    mergingSourceItem = homeItem
                    selectedHomeItem = null
                    editHomeMode = false
                },
                onOpenFolder = {
                    openFolderId = homeItem.id
                    selectedHomeItem = null
                },
                onResize = { newColSpan, newRowSpan ->
                    if (prefs.resizeHomeItem(homeItem.id, newColSpan, newRowSpan)) {
                        homeItems = prefs.homeItems()
                        selectedHomeItem = homeItems.firstOrNull { it.id == homeItem.id }
                    } else {
                        Toast.makeText(context, "Not enough space to resize", Toast.LENGTH_SHORT).show()
                    }
                },
                onOpenAppInfo = {
                    selectedHomeItem = null
                    openAppInfo(context, homeItem.packageName)
                },
                onForceStop = {
                    selectedHomeItem = null
                    openAppInfo(context, homeItem.packageName, showForceStopHint = true)
                },
                onShare = {
                    selectedHomeItem = null
                    shareApp(context, homeItem.label, homeItem.packageName)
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
                    editHomeMode = false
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
                onResizeFolder = { cs, rs ->
                    if (prefs.resizeHomeItem(activeFolder.id, cs, rs)) {
                        homeItems = prefs.homeItems()
                    } else {
                        Toast.makeText(context, "Not enough space to resize folder", Toast.LENGTH_SHORT).show()
                    }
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
        if (mode != null) {
            AddAppPickerSheet(
                title = if (mode.startsWith("folder:")) "Add to Folder" else "Add App to Home",
                apps = visibleApps,
                prefs = prefs,
                accent = accent,
                iconShape = iconShape,
                onPickApp = { picked ->
                    if (mode.startsWith("folder:")) {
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
                    } else {
                        val slot = emptySpaceSlot
                        prefs.addHomeApp(
                            picked.packageName,
                            picked.componentName,
                            picked.label,
                            page = slot?.page ?: pagerState.currentPage,
                            row = slot?.row,
                            col = slot?.col
                        )
                        emptySpaceSlot = null
                    }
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
            val recentEntries = remember(prefsTick, apps) {
                prefs.recentPackages().mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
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

private fun handleDropFromDrawer(
    dropped: AppEntry,
    pos: Offset,
    gridBounds: Rect,
    dockBounds: Rect,
    currentPage: Int,
    prefs: Prefs
) {
    if (prefs.dockEnabled && dockBounds.contains(pos) && dockBounds.width > 0f) {
        val relX = ((pos.x - dockBounds.left) / dockBounds.width).coerceIn(0f, 0.999f)
        val col = (relX * prefs.homeCols).toInt().coerceIn(0, prefs.homeCols - 1)
        prefs.addHomeApp(dropped.packageName, dropped.componentName, dropped.label, col = col, toDock = true)
        return
    }
    if (gridBounds.contains(pos) && gridBounds.width > 0f && gridBounds.height > 0f) {
        val col = (((pos.x - gridBounds.left) / gridBounds.width).coerceIn(0f, 0.999f) * prefs.homeCols)
            .toInt().coerceIn(0, prefs.homeCols - 1)
        val row = (((pos.y - gridBounds.top) / gridBounds.height).coerceIn(0f, 0.999f) * prefs.homeRows)
            .toInt().coerceIn(0, prefs.homeRows - 1)
        prefs.addHomeApp(dropped.packageName, dropped.componentName, dropped.label, page = currentPage, row = row, col = col)
        return
    }
    prefs.addHomeApp(dropped.packageName, dropped.componentName, dropped.label, page = currentPage)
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
    movingHomeItem: HomeItem?,
    mergingSourceItem: HomeItem?,
    placingDrawerApp: AppEntry?,
    editHomeMode: Boolean,
    onGridBounds: (Rect) -> Unit,
    onDockBounds: (Rect) -> Unit,
    onOpenQuickSettings: () -> Unit,
    onOpenDrawer: () -> Unit,
    onSwipeDown: () -> Unit,
    onPinchOverview: () -> Unit,
    onDoneMode: () -> Unit,
    onLongPressEmpty: (GridSlotTarget) -> Unit,
    onTapEmptySlot: (Int, Int, Int, Boolean) -> Unit,
    onTapHomeItem: (HomeItem) -> Unit,
    onLongPressHomeItem: (HomeItem) -> Unit
) {
    val activeModeBanner = when {
        mergingSourceItem != null -> "Tap another app or folder to combine with ${mergingSourceItem.label}"
        movingHomeItem != null -> "Tap any slot or folder to place ${movingHomeItem.label}"
        placingDrawerApp != null -> "Tap any Home or Dock slot to place ${placingDrawerApp.label}"
        editHomeMode -> "Tap any item to move, resize, or remove"
        else -> null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val dp = drawerProgressProvider()
                alpha = (1f - dp * 1.15f).coerceIn(0f, 1f)
                val s = 1f - 0.08f * dp.coerceIn(0f, 1.1f)
                scaleX = s
                scaleY = s
            }
            .pointerInput(movingHomeItem, mergingSourceItem, placingDrawerApp, editHomeMode) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var triggered = false
                    val startPos = down.position
                    val blocked = movingHomeItem != null ||
                        mergingSourceItem != null ||
                        placingDrawerApp != null ||
                        editHomeMode
                    while (!triggered) {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } >= 2) break
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (blocked) continue
                        val dx = change.position.x - startPos.x
                        val dy = change.position.y - startPos.y
                        if (abs(dy) > 14f && abs(dy) > abs(dx) * 1.15f) {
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
            // Clean wallpaper top bar: just a subtle top-right menu button (no search bar on Home)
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
                        TextButton(onClick = onDoneMode) {
                            Text("Done", color = accent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onGloballyPositioned { onGridBounds(it.boundsInRoot()) }
            ) { pageIdx ->
                val pageOffset = (pagerState.currentPage - pageIdx) + pagerState.currentPageOffsetFraction
                val pageScale = (1f - 0.06f * abs(pageOffset)).coerceIn(0.88f, 1f)
                val pageAlpha = (1f - 0.35f * abs(pageOffset)).coerceIn(0.4f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = pageScale
                            scaleY = pageScale
                            alpha = pageAlpha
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
                        isHighlightMode = movingHomeItem != null || placingDrawerApp != null || mergingSourceItem != null,
                        isEditMode = editHomeMode,
                        selectedMoveId = movingHomeItem?.id ?: mergingSourceItem?.id,
                        onLongPressEmpty = { r, c -> onLongPressEmpty(GridSlotTarget(pageIdx, r, c)) },
                        onTapEmptySlot = { r, c -> onTapEmptySlot(pageIdx, r, c, false) },
                        onTapItem = onTapHomeItem,
                        onLongPressItem = onLongPressHomeItem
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
                            animationSpec = fluixTween(prefs, 220),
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
                val canDockMovedItem = movingHomeItem != null &&
                    movingHomeItem.type != HomeItemType.WIDGET &&
                    movingHomeItem.colSpan == 1 &&
                    movingHomeItem.rowSpan == 1
                HomeDockBar(
                    cols = prefs.homeCols,
                    dockItems = dockItems,
                    apps = apps,
                    shortcutIcons = shortcutIcons,
                    badgeCounts = badgeCounts,
                    iconShape = iconShape,
                    prefs = prefs,
                    accent = accent,
                    isHighlightMode = canDockMovedItem || placingDrawerApp != null,
                    selectedMoveId = movingHomeItem?.id,
                    modifier = Modifier.onGloballyPositioned { onDockBounds(it.boundsInRoot()) },
                    onTapEmptySlot = { c -> onTapEmptySlot(0, 0, c, true) },
                    onLongPressEmpty = { c -> onLongPressEmpty(GridSlotTarget(pagerState.currentPage, 0, c)) },
                    onTapItem = onTapHomeItem,
                    onLongPressItem = onLongPressHomeItem,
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
    isHighlightMode: Boolean,
    isEditMode: Boolean,
    selectedMoveId: String?,
    onLongPressEmpty: (Int, Int) -> Unit,
    onTapEmptySlot: (Int, Int) -> Unit,
    onTapItem: (HomeItem) -> Unit,
    onLongPressItem: (HomeItem) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        val cellW = maxWidth / cols
        val cellH = maxHeight / rows

        val highlightAlpha by animateFloatAsState(
            targetValue = if (isHighlightMode) 0.34f else 0f,
            animationSpec = fluixTween(prefs, 180),
            label = "grid_highlight_alpha"
        )

        // Empty cell touch targets (supports empty-space long-press & slot placement)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val occupied = pageItems.any { item ->
                    r >= item.row && r < item.row + item.rowSpan &&
                        c >= item.col && c < item.col + item.colSpan
                }
                if (!occupied) {
                    Box(
                        modifier = Modifier
                            .offset(x = cellW * c, y = cellH * r)
                            .size(width = cellW, height = cellH)
                            .padding(2.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .then(
                                if (highlightAlpha > 0.01f) {
                                    Modifier
                                        .background(Color.White.copy(alpha = (highlightAlpha * 0.16f).coerceIn(0f, 1f)))
                                        .border(1.dp, accent.copy(alpha = highlightAlpha.coerceIn(0f, 1f)), RoundedCornerShape(14.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { if (isHighlightMode) onTapEmptySlot(r, c) },
                                onLongClick = { onLongPressEmpty(r, c) }
                            )
                    )
                }
            }
        }

        // Positioned Home items (Apps, Shortcuts, Multi-cell Folders & Widgets) with dynamic move/resize springs
        pageItems.forEach { item ->
            key(item.id) {
                val animX by animateDpAsState(
                    targetValue = cellW * item.col,
                    animationSpec = fluixDpSpring(prefs),
                    label = "tile_x"
                )
                val animY by animateDpAsState(
                    targetValue = cellH * item.row,
                    animationSpec = fluixDpSpring(prefs),
                    label = "tile_y"
                )
                val animW by animateDpAsState(
                    targetValue = cellW * item.colSpan,
                    animationSpec = fluixDpSpring(prefs),
                    label = "tile_w"
                )
                val animH by animateDpAsState(
                    targetValue = cellH * item.rowSpan,
                    animationSpec = fluixDpSpring(prefs),
                    label = "tile_h"
                )
                val isSelected = selectedMoveId == item.id
                HomeGridItemTile(
                    item = item,
                    apps = apps,
                    shortcutIcons = shortcutIcons,
                    badgeCounts = badgeCounts,
                    appWidgetHost = appWidgetHost,
                    iconShape = iconShape,
                    prefs = prefs,
                    accent = accent,
                    cellWidthDp = cellW.value,
                    cellHeightDp = cellH.value,
                    isMoveTarget = isHighlightMode,
                    isEditMode = isEditMode,
                    isSelectedToMove = isSelected,
                    modifier = Modifier
                        .zIndex(if (isSelected) 2f else 0f)
                        .offset(x = animX, y = animY)
                        .size(width = animW, height = animH)
                        .padding(2.dp),
                    onTapItem = { onTapItem(item) },
                    onLongPressItem = { onLongPressItem(item) }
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
    isHighlightMode: Boolean,
    selectedMoveId: String?,
    modifier: Modifier = Modifier,
    onTapEmptySlot: (Int) -> Unit,
    onLongPressEmpty: (Int) -> Unit,
    onTapItem: (HomeItem) -> Unit,
    onLongPressItem: (HomeItem) -> Unit,
    onOpenDrawer: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .padding(bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppsDrawerPill(accent = accent, onClick = onOpenDrawer)
        Spacer(Modifier.height(6.dp))
        val dockBorderAlpha by animateFloatAsState(
            targetValue = if (isHighlightMode) 0.42f else 0.12f,
            animationSpec = fluixTween(prefs, 180),
            label = "dock_border_alpha"
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black.copy(alpha = 0.42f))
                .border(1.dp, (if (isHighlightMode) accent else Color.White).copy(alpha = dockBorderAlpha.coerceIn(0f, 1f)), RoundedCornerShape(24.dp))
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (c in 0 until cols) {
                val item = dockItems.firstOrNull { it.col == c }
                if (item != null) {
                    val bmp = resolveHomeItemBitmap(item, apps, shortcutIcons)
                    val badge = computeItemBadge(item, badgeCounts, prefs)
                    val selected = selectedMoveId == item.id
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val itemScale by animateFloatAsState(
                        targetValue = if (pressed) 0.90f else if (selected) 1.08f else 1f,
                        animationSpec = fluixFloatSpring(prefs),
                        label = "dock_item_scale"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .zIndex(if (selected) 2f else 0f)
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                            }
                            .clip(RoundedCornerShape(16.dp))
                            .then(
                                when {
                                    selected -> Modifier
                                        .background(accent.copy(alpha = 0.14f))
                                        .border(1.5.dp, accent, RoundedCornerShape(16.dp))
                                    isHighlightMode -> Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                                    else -> Modifier
                                }
                            )
                            .combinedClickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = { onTapItem(item) },
                                onLongClick = { onLongPressItem(item) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (item.type == HomeItemType.FOLDER) {
                            FolderIconPreview(
                                folder = item,
                                apps = apps,
                                shortcutIcons = shortcutIcons,
                                iconShape = iconShape,
                                badgeCount = badge,
                                accent = accent,
                                sizeDp = 46
                            )
                        } else {
                            BadgedHomeIcon(
                                bitmap = bmp,
                                label = item.label,
                                iconShape = iconShape,
                                badgeCount = badge,
                                accent = accent,
                                sizeDp = 46
                            )
                        }
                    }
                } else {
                    val emptyScale by animateFloatAsState(
                        targetValue = if (isHighlightMode) 0.96f else 1f,
                        animationSpec = fluixFloatSpring(prefs),
                        label = "dock_empty_scale"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .graphicsLayer {
                                scaleX = emptyScale
                                scaleY = emptyScale
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .then(
                                if (isHighlightMode) {
                                    Modifier
                                        .background(accent.copy(alpha = 0.08f))
                                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { if (isHighlightMode) onTapEmptySlot(c) },
                                onLongClick = { onLongPressEmpty(c) }
                            )
                    )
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
    isMoveTarget: Boolean,
    isEditMode: Boolean,
    isSelectedToMove: Boolean,
    modifier: Modifier = Modifier,
    onTapItem: () -> Unit,
    onLongPressItem: () -> Unit
) {
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else if (isSelectedToMove) 1.08f else 1f,
        animationSpec = fluixFloatSpring(prefs),
        label = "slot_scale"
    )
    val badge = computeItemBadge(item, badgeCounts, prefs)

    val isWidgetLive = item.type == HomeItemType.WIDGET && !isMoveTarget && !isEditMode
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (isSelectedToMove) {
                    Modifier
                        .background(accent.copy(alpha = 0.14f))
                        .border(1.5.dp, accent, RoundedCornerShape(14.dp))
                } else if (isMoveTarget || isEditMode) {
                    Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(14.dp)
                    )
                } else {
                    Modifier
                }
            )
            .then(
                if (isWidgetLive) {
                    Modifier
                } else {
                    Modifier.combinedClickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onTapItem,
                        onLongClick = onLongPressItem
                    )
                }
            ),
        contentAlignment = if (item.type == HomeItemType.WIDGET || item.colSpan > 1 || item.rowSpan > 1) {
            Alignment.Center
        } else {
            Alignment.TopCenter
        }
    ) {
        val itemBitmap = remember(item.id, item.customIconPath, apps, shortcutIcons) {
            resolveHomeItemBitmap(item, apps, shortcutIcons)
        }
        when (item.type) {
            HomeItemType.WIDGET -> {
                val info = remember(item.appWidgetId) {
                    if (item.appWidgetId == -1) null
                    else runCatching { AppWidgetManager.getInstance(context).getAppWidgetInfo(item.appWidgetId) }.getOrNull()
                }
                if (info != null) {
                    val wDp = (cellWidthDp * item.colSpan).roundToInt().coerceAtLeast(48)
                    val hDp = (cellHeightDp * item.rowSpan).roundToInt().coerceAtLeast(48)
                    Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp))) {
                        key(item.id, item.colSpan, item.rowSpan) {
                            AndroidView(
                                factory = { ctx ->
                                    appWidgetHost.createView(ctx, item.appWidgetId, info).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        val sizeBundle = Bundle().apply {
                                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, wDp)
                                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, hDp)
                                            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, wDp)
                                            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, hDp)
                                        }
                                        runCatching { updateAppWidgetSize(sizeBundle, wDp, hDp, wDp, hDp) }
                                    }
                                },
                                update = { view ->
                                    val sizeBundle = Bundle().apply {
                                        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, wDp)
                                        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, hDp)
                                        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, wDp)
                                        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, hDp)
                                    }
                                    runCatching {
                                        view.updateAppWidgetSize(sizeBundle, wDp, hDp, wDp, hDp)
                                    }
                                    view.requestLayout()
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (isMoveTarget || isEditMode) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .combinedClickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = onTapItem,
                                        onLongClick = onLongPressItem
                                    )
                            )
                        }
                    }
                } else if (item.colSpan > 1 || item.rowSpan > 1) {
                    val wgImg = remember(itemBitmap) { itemBitmap?.asImageBitmap() }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp)
                            .clip(RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (wgImg != null) {
                            Image(
                                bitmap = wgImg,
                                contentDescription = item.label,
                                contentScale = ContentScale.Crop,
                                filterQuality = FilterQuality.High,
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF22222A))
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(18.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(item.label.take(2).uppercase(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    BadgedHomeIcon(
                        bitmap = itemBitmap,
                        label = item.label,
                        iconShape = iconShape,
                        badgeCount = badge,
                        accent = accent,
                        sizeDp = 50
                    )
                }
            }
            HomeItemType.FOLDER -> {
                if (item.colSpan > 1 || item.rowSpan > 1) {
                    ExpandedFolderTile(
                        folder = item,
                        apps = apps,
                        shortcutIcons = shortcutIcons,
                        iconShape = iconShape,
                        badgeCount = badge,
                        accent = accent
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 2.dp, end = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        FolderIconPreview(
                            folder = item,
                            apps = apps,
                            shortcutIcons = shortcutIcons,
                            iconShape = iconShape,
                            badgeCount = badge,
                            accent = accent,
                            sizeDp = 50
                        )
                        Spacer(Modifier.height(4.dp))
                        HomeLabelText(item.label.ifBlank { "Folder" })
                    }
                }
            }
            HomeItemType.SHORTCUT, HomeItemType.APP -> {
                if (item.colSpan > 1 || item.rowSpan > 1) {
                    val scBitmap = remember(itemBitmap) { itemBitmap?.asImageBitmap() }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp)
                            .clip(RoundedCornerShape(18.dp)),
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
                                    .clip(RoundedCornerShape(18.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF22222A))
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(18.dp)),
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
                                    color = Color.Black,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 2.dp, end = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BadgedHomeIcon(
                            bitmap = itemBitmap,
                            label = item.label,
                            iconShape = iconShape,
                            badgeCount = badge,
                            accent = accent,
                            sizeDp = 50
                        )
                        Spacer(Modifier.height(4.dp))
                        HomeLabelText(item.label.ifBlank { item.packageName })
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
private fun HomeLabelText(text: String) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        style = TextStyle(
            shadow = Shadow(color = Color.Black.copy(alpha = 0.85f), offset = Offset(0f, 1.5f), blurRadius = 4f)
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
    sizeDp: Int
) {
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }
    Box {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = label,
                filterQuality = FilterQuality.High,
                modifier = Modifier.size(sizeDp.dp).clip(iconShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(sizeDp.dp)
                    .clip(iconShape)
                    .background(Color(0xFF22222A))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), iconShape),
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
                    color = Color.Black,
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
    sizeDp: Int
) {
    val previewChildren = folder.children.take(4)
    Box {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(iconShape)
                .background(Color.White.copy(alpha = 0.16f))
                .border(1.dp, Color.White.copy(alpha = 0.22f), iconShape)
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
    badgeCount: Int,
    accent: Color
) {
    val preview = folder.children.take((folder.colSpan * 3).coerceIn(3, 9))
    val cols = (folder.colSpan * 2).coerceIn(2, 4)
    Surface(
        color = Color.Black.copy(alpha = 0.55f),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxSize()
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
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
                        sizeDp = 48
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
