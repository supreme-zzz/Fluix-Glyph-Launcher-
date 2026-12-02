package com.fluix.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppEntry(
    val packageName: String,
    val componentName: String,
    val label: String,
    val icon: Bitmap
)

class HomeActivity : FragmentActivity() {

    private lateinit var prefs: Prefs
    private var homePressTick by mutableIntStateOf(0)
    private val appWidgetHost by lazy { AppWidgetHost(applicationContext, 1024) }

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
                onUpdateBlur = { progress -> applyWindowBlur(progress) },
                onAuthenticatePrivate = { onSuccess -> promptBiometric(onSuccess) }
            )
        }
    }

    override fun onStart() {
        super.onStart()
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val radius = if (progress <= 0.01f) 0 else (prefs.drawerBlur * progress).toInt()
                window.setBackgroundBlurRadius(radius)
            }
        }
    }

    private fun promptBiometric(onSuccess: () -> Unit) {
        runCatching {
            val executor = ContextCompat.getMainExecutor(this)
            val prompt = BiometricPrompt(
                this,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess()
                    }
                }
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Private Apps")
                .setSubtitle("Authenticate to reveal hidden apps")
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                .build()
            prompt.authenticate(info)
        }
    }
}

@Composable
private fun HomeScreen(
    prefs: Prefs,
    appWidgetHost: AppWidgetHost,
    homePressTick: Int,
    onUpdateBlur: (Float) -> Unit,
    onAuthenticatePrivate: (() -> Unit) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var drawerTarget by remember { mutableStateOf(false) }
    var quickSettingsOpen by remember { mutableStateOf(false) }
    var privateUnlocked by remember { mutableStateOf(false) }
    var privateSet by remember { mutableStateOf(prefs.privatePackages()) }
    var homeItems by remember { mutableStateOf(prefs.homeItems()) }
    var shortcutIcons by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    var prefsTick by remember { mutableIntStateOf(0) }

    var selectedDrawerApp by remember { mutableStateOf<AppEntry?>(null) }
    var selectedHomeItem by remember { mutableStateOf<HomeItem?>(null) }
    var movingHomeItem by remember { mutableStateOf<HomeItem?>(null) }
    var editHomeMode by remember { mutableStateOf(false) }

    val drawerProgress = remember { Animatable(0f) }
    val accent by animateColorAsState(
        targetValue = remember(prefsTick) { prefs.accentColor() },
        animationSpec = fluixTween(prefs, 220),
        label = "home_accent"
    )
    val iconShape = remember(prefsTick) { shapeFor(prefs.iconShape) }

    val closeDrawer: () -> Unit = {
        drawerTarget = false
        query = ""
        quickSettingsOpen = false
        privateUnlocked = false
        selectedDrawerApp = null
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    LaunchedEffect(homePressTick) {
        if (homePressTick > 0) {
            closeDrawer()
            selectedHomeItem = null
            movingHomeItem = null
            editHomeMode = false
        }
    }

    LaunchedEffect(Unit) {
        apps = loadInstalledApps(context)
    }

    LaunchedEffect(homeItems) {
        shortcutIcons = loadHomeShortcutIcons(context, homeItems)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    prefsTick++
                    homeItems = prefs.homeItems()
                    privateSet = prefs.privatePackages()
                    scope.launch {
                        apps = loadInstalledApps(context)
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    closeDrawer()
                    selectedHomeItem = null
                    movingHomeItem = null
                    editHomeMode = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(drawerTarget, prefsTick) {
        val target = if (drawerTarget) 1f else 0f
        if (!drawerTarget) {
            privateUnlocked = false
            selectedDrawerApp = null
            listState.scrollToItem(0)
        }
        if (prefs.lightweightMode || prefs.animStyle == AnimStyle.SHARP) {
            drawerProgress.animateTo(target, tween(130))
        } else {
            val damping = when (prefs.animStyle) {
                AnimStyle.BOUNCE -> Spring.DampingRatioMediumBouncy
                AnimStyle.SOFT -> Spring.DampingRatioNoBouncy
                else -> 0.85f
            }
            val stiffness = (Spring.StiffnessMedium / prefs.animIntensity).coerceIn(120f, 1600f)
            drawerProgress.animateTo(target, spring(dampingRatio = damping, stiffness = stiffness))
        }
    }

    LaunchedEffect(drawerProgress.value) {
        onUpdateBlur(drawerProgress.value)
    }

    BackHandler(
        enabled = drawerTarget ||
            quickSettingsOpen ||
            query.isNotEmpty() ||
            selectedDrawerApp != null ||
            selectedHomeItem != null ||
            movingHomeItem != null ||
            editHomeMode
    ) {
        when {
            selectedDrawerApp != null -> selectedDrawerApp = null
            selectedHomeItem != null -> selectedHomeItem = null
            movingHomeItem != null -> movingHomeItem = null
            editHomeMode -> editHomeMode = false
            quickSettingsOpen -> quickSettingsOpen = false
            query.isNotEmpty() -> query = ""
            drawerTarget -> closeDrawer()
        }
    }

    val visibleApps = remember(apps, privateSet, query) {
        val base = apps.filter { it.packageName !in privateSet }
        if (query.isBlank()) base else base.filter { it.label.contains(query, ignoreCase = true) }
    }

    val privateApps = remember(apps, privateSet, query) {
        val base = apps.filter { it.packageName in privateSet }
        if (query.isBlank()) base else base.filter { it.label.contains(query, ignoreCase = true) }
    }

    val suggestions = remember(apps, privateSet) {
        val nonPrivatePkgs = apps.filter { it.packageName !in privateSet }.map { it.packageName }.toSet()
        prefs.topSuggestions(nonPrivatePkgs, HOME_GRID_COLS).mapNotNull { pkg ->
            apps.firstOrNull { it.packageName == pkg }
        }
    }

    val progress = drawerProgress.value

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = prefs.drawerAlpha * progress))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            HomeSearchBar(
                query = query,
                searchFocused = searchFocused,
                drawerOpen = drawerTarget,
                prefs = prefs,
                accent = accent,
                onFocusChanged = { searchFocused = it },
                onQueryChange = { next ->
                    query = next
                    if (next.isNotEmpty() && !drawerTarget) drawerTarget = true
                },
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
                onToggleQuickSettings = { quickSettingsOpen = !quickSettingsOpen }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (!drawerTarget) {
                    HomeGridCanvas(
                        homeItems = homeItems,
                        apps = apps,
                        shortcutIcons = shortcutIcons,
                        appWidgetHost = appWidgetHost,
                        iconShape = iconShape,
                        prefs = prefs,
                        accent = accent,
                        homeAlpha = 1f - progress,
                        movingHomeItem = movingHomeItem,
                        editHomeMode = editHomeMode,
                        onOpenDrawer = { drawerTarget = true },
                        onDoneEdit = {
                            movingHomeItem = null
                            editHomeMode = false
                        },
                        onMoveItemToSlot = { targetId, row, col ->
                            prefs.moveHomeItem(targetId, row, col)
                            homeItems = prefs.homeItems()
                            movingHomeItem = null
                        },
                        onLaunchItem = { item -> launchHomeItem(context, prefs, item) },
                        onSelectItem = { item -> selectedHomeItem = item },
                        onLongPressItem = { item ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            selectedHomeItem = item
                        }
                    )
                }

                if (progress > 0.01f) {
                    AppDrawerSheet(
                        listState = listState,
                        progress = progress,
                        query = query,
                        suggestions = suggestions,
                        visibleApps = visibleApps,
                        privateApps = privateApps,
                        privateUnlocked = privateUnlocked,
                        prefs = prefs,
                        accent = accent,
                        iconShape = iconShape,
                        onCloseDrawer = closeDrawer,
                        onTogglePrivate = {
                            if (!privateUnlocked) {
                                onAuthenticatePrivate { privateUnlocked = true }
                            } else {
                                privateUnlocked = false
                            }
                        },
                        onClickApp = { app ->
                            launchApp(context, prefs, app)
                            closeDrawer()
                        },
                        onLongPressApp = { app ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            selectedDrawerApp = app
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
                onOpenMainMenu = {
                    quickSettingsOpen = false
                    context.startActivity(
                        Intent(context, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                },
                onDismiss = { quickSettingsOpen = false }
            )
        }

        val drawerApp = selectedDrawerApp
        if (drawerApp != null) {
            val isOnHome = homeItems.any {
                it.type == HomeItemType.APP && it.componentName == drawerApp.componentName
            }
            val isPriv = drawerApp.packageName in privateSet
            DrawerAppActionSheet(
                app = drawerApp,
                onHome = isOnHome,
                isPrivate = isPriv,
                prefs = prefs,
                accent = accent,
                iconShape = iconShape,
                onToggleHome = {
                    if (isOnHome) {
                        prefs.removeHomeItem("app:${drawerApp.componentName}")
                        homeItems = prefs.homeItems()
                        Toast.makeText(context, "Removed ${drawerApp.label} from Home", Toast.LENGTH_SHORT).show()
                    } else {
                        prefs.addHomeApp(drawerApp.packageName, drawerApp.componentName, drawerApp.label)
                        homeItems = prefs.homeItems()
                        Toast.makeText(context, "Added ${drawerApp.label} to Home", Toast.LENGTH_SHORT).show()
                    }
                    selectedDrawerApp = null
                },
                onTogglePrivate = {
                    prefs.togglePrivate(drawerApp.packageName)
                    privateSet = prefs.privatePackages()
                    selectedDrawerApp = null
                },
                onOpenAppInfo = {
                    selectedDrawerApp = null
                    val infoIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", drawerApp.packageName, null)
                    }
                    context.startActivity(infoIntent)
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
    }
}

@Composable
private fun HomeSearchBar(
    query: String,
    searchFocused: Boolean,
    drawerOpen: Boolean,
    prefs: Prefs,
    accent: Color,
    onFocusChanged: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onToggleQuickSettings: () -> Unit
) {
    val searchBorderColor by animateColorAsState(
        targetValue = if (searchFocused || drawerOpen) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f),
        animationSpec = fluixTween(prefs, 220),
        label = "search_border"
    )
    val searchScale by animateFloatAsState(
        targetValue = if (searchFocused) 1.01f else 1f,
        animationSpec = fluixFloatSpring(prefs),
        label = "search_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = searchScale
                    scaleY = searchScale
                }
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.68f))
                .border(1.dp, searchBorderColor, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Search apps...", color = Color(0xFF9A9AA6), fontSize = 15.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onSubmitSearch() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { onFocusChanged(it.isFocused) }
                )
            }

            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear search",
                        tint = Color(0xFF9A9AA6),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            IconButton(onClick = onToggleQuickSettings, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.MoreHoriz, contentDescription = "Quick settings", tint = Color.White)
            }
        }
    }
}

@Composable
private fun HomeGridCanvas(
    homeItems: List<HomeItem>,
    apps: List<AppEntry>,
    shortcutIcons: Map<String, Bitmap>,
    appWidgetHost: AppWidgetHost,
    iconShape: Shape,
    prefs: Prefs,
    accent: Color,
    homeAlpha: Float,
    movingHomeItem: HomeItem?,
    editHomeMode: Boolean,
    onOpenDrawer: () -> Unit,
    onDoneEdit: () -> Unit,
    onMoveItemToSlot: (String, Int, Int) -> Unit,
    onLaunchItem: (HomeItem) -> Unit,
    onSelectItem: (HomeItem) -> Unit,
    onLongPressItem: (HomeItem) -> Unit
) {
    val gridRows = remember(homeItems) {
        val maxItemRow = homeItems.maxOfOrNull { it.row } ?: 0
        maxOf(HOME_GRID_ROWS, maxItemRow + 1)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(homeAlpha)
            .pointerInput(movingHomeItem, editHomeMode) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { _, dragAmount -> totalDrag += dragAmount },
                    onDragEnd = {
                        if (totalDrag < -60f && movingHomeItem == null && !editHomeMode) {
                            onOpenDrawer()
                        }
                    }
                )
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (movingHomeItem != null || editHomeMode) {
                val bannerText = if (movingHomeItem != null) {
                    "Tap any slot to place ${movingHomeItem.label.ifBlank { movingHomeItem.packageName }}"
                } else {
                    "Tap any item to move or remove"
                }
                Surface(
                    color = Color(0xFF16161C),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = bannerText,
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDoneEdit) {
                            Text("Done", color = accent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (r in 0 until gridRows) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (c in 0 until HOME_GRID_COLS) {
                            val item = homeItems.firstOrNull { it.row == r && it.col == c }
                            HomeGridSlot(
                                item = item,
                                apps = apps,
                                shortcutIcons = shortcutIcons,
                                appWidgetHost = appWidgetHost,
                                iconShape = iconShape,
                                prefs = prefs,
                                accent = accent,
                                isMoveTarget = movingHomeItem != null,
                                isEditMode = editHomeMode,
                                isSelectedToMove = movingHomeItem?.id == item?.id,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                                onTapEmptySlot = {
                                    if (movingHomeItem != null) {
                                        onMoveItemToSlot(movingHomeItem.id, r, c)
                                    }
                                },
                                onTapItem = { tapped ->
                                    if (movingHomeItem != null) {
                                        onMoveItemToSlot(movingHomeItem.id, r, c)
                                    } else if (editHomeMode) {
                                        onSelectItem(tapped)
                                    } else {
                                        onLaunchItem(tapped)
                                    }
                                },
                                onLongPressItem = onLongPressItem
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.46f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenDrawer)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowUp,
                        contentDescription = "Open app drawer",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Apps", color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppDrawerSheet(
    listState: LazyListState,
    progress: Float,
    query: String,
    suggestions: List<AppEntry>,
    visibleApps: List<AppEntry>,
    privateApps: List<AppEntry>,
    privateUnlocked: Boolean,
    prefs: Prefs,
    accent: Color,
    iconShape: Shape,
    onCloseDrawer: () -> Unit,
    onTogglePrivate: () -> Unit,
    onClickApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onWebSearch: () -> Unit
) {
    val appRows = remember(visibleApps) { visibleApps.chunked(HOME_GRID_COLS) }
    val privateRows = remember(privateApps) { privateApps.chunked(HOME_GRID_COLS) }
    val drawerNestedScroll = remember(onCloseDrawer) {
        var pullDown = 0f
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && !listState.canScrollBackward) {
                    pullDown += available.y
                    if (pullDown > 130f) {
                        pullDown = 0f
                        onCloseDrawer()
                    }
                } else if (available.y < 0f) {
                    pullDown = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                pullDown = 0f
                return Velocity.Zero
            }
        }
    }
    val privBg by animateColorAsState(
        targetValue = if (privateUnlocked) Color(0xFF1F1F27) else Color(0xFF16161B),
        animationSpec = fluixTween(prefs, 200),
        label = "priv_bg"
    )

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(drawerNestedScroll)
            .graphicsLayer {
                alpha = progress
                translationY = (1f - progress) * 140f
                val s = 0.96f + 0.04f * progress
                scaleX = s
                scaleY = s
            }
            .padding(horizontal = 12.dp)
    ) {
        if (query.isBlank() && suggestions.isNotEmpty()) {
            item(key = "suggestions_header") {
                Text(
                    "Suggestions",
                    color = Color(0xFF9A9AA6),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                Spacer(Modifier.height(6.dp))
                AppGridRow(
                    rowApps = suggestions,
                    prefs = prefs,
                    iconShape = iconShape,
                    onClickApp = onClickApp,
                    onLongPressApp = onLongPressApp
                )
            }
        }

        item(key = "private_toggle") {
            Surface(
                color = privBg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .combinedClickable(onClick = onTogglePrivate)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (privateUnlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("Private", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    Text(
                        if (privateUnlocked) "${privateApps.size} unlocked" else "Tap to unlock",
                        color = Color(0xFF9A9AA6),
                        fontSize = 12.sp
                    )
                }
            }
        }

        if (privateUnlocked) {
            items(privateRows, key = { row -> "priv_" + row.first().componentName }) { rowApps ->
                AppGridRow(
                    rowApps = rowApps,
                    prefs = prefs,
                    iconShape = iconShape,
                    onClickApp = onClickApp,
                    onLongPressApp = onLongPressApp
                )
            }
        }

        items(appRows, key = { row -> row.first().componentName }) { rowApps ->
            AppGridRow(
                rowApps = rowApps,
                prefs = prefs,
                iconShape = iconShape,
                onClickApp = onClickApp,
                onLongPressApp = onLongPressApp
            )
        }

        if (query.isNotBlank() && visibleApps.isEmpty()) {
            item(key = "web_search") {
                TextButton(onClick = onWebSearch) {
                    Text("Search Google for \"$query\"", color = accent)
                }
            }
        }

        item(key = "bottom_spacer") { Spacer(Modifier.height(36.dp)) }
    }
}

@Composable
private fun QuickSettingsOverlay(
    prefs: Prefs,
    accent: Color,
    canEditHome: Boolean,
    editHomeMode: Boolean,
    onToggleEditHome: () -> Unit,
    onOpenMainMenu: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        anim.animateTo(1f, fluixTween(prefs, 200))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        Surface(
            color = Color(0xFF16161C),
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 14.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .systemBarsPadding()
                .padding(top = 68.dp, end = 16.dp)
                .width(220.dp)
                .graphicsLayer {
                    val v = anim.value
                    alpha = v
                    val s = 0.90f + 0.10f * v
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(1f, 0f)
                }
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Column(modifier = Modifier.padding(6.dp)) {
                QuickMenuItem("Wi-Fi") {
                    onDismiss()
                    context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                }
                QuickMenuItem("Bluetooth") {
                    onDismiss()
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }
                QuickMenuItem("Display") {
                    onDismiss()
                    context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                }
                QuickMenuItem("Sound") {
                    onDismiss()
                    context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS))
                }
                if (canEditHome) {
                    QuickMenuItem(if (editHomeMode) "Finish editing Home" else "Edit Home layout") {
                        onToggleEditHome()
                    }
                }
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.1f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                QuickMenuItem("Fluix settings", textColor = accent, onClick = onOpenMainMenu)
            }
        }
    }
}

@Composable
private fun DrawerAppActionSheet(
    app: AppEntry,
    onHome: Boolean,
    isPrivate: Boolean,
    prefs: Prefs,
    accent: Color,
    iconShape: Shape,
    onToggleHome: () -> Unit,
    onTogglePrivate: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    val anim = remember(app.componentName) { Animatable(0f) }
    LaunchedEffect(app.componentName) {
        anim.animateTo(1f, fluixTween(prefs, 240))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f * anim.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color(0xFF16161B),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = anim.value
                    translationY = (1f - anim.value) * 220f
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
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                )
                Spacer(Modifier.height(16.dp))
                Image(
                    bitmap = app.icon.asImageBitmap(),
                    contentDescription = app.label,
                    filterQuality = FilterQuality.High,
                    colorFilter = null,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(iconShape)
                )
                Spacer(Modifier.height(10.dp))
                Text(app.label, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(app.packageName, color = Color(0xFF9A9AA6), fontSize = 11.sp)
                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = onToggleHome,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(
                        if (onHome) Icons.Default.DeleteOutline else Icons.Default.AddToHomeScreen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        if (onHome) "Remove from Home screen" else "Add to Home screen",
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SheetSecondaryButton(
                        icon = Icons.Default.Lock,
                        label = if (isPrivate) "Unhide" else "Private",
                        modifier = Modifier.weight(1f),
                        onClick = onTogglePrivate
                    )
                    SheetSecondaryButton(
                        icon = Icons.Default.Info,
                        label = "App info",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenAppInfo
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeItemActionSheet(
    item: HomeItem,
    previewBmp: Bitmap?,
    prefs: Prefs,
    accent: Color,
    iconShape: Shape,
    onMove: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val anim = remember(item.id) { Animatable(0f) }
    LaunchedEffect(item.id) {
        anim.animateTo(1f, fluixTween(prefs, 240))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f * anim.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color(0xFF16161B),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = anim.value
                    translationY = (1f - anim.value) * 220f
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
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                )
                Spacer(Modifier.height(16.dp))
                if (previewBmp != null) {
                    Image(
                        bitmap = previewBmp.asImageBitmap(),
                        contentDescription = item.label,
                        filterQuality = FilterQuality.High,
                        colorFilter = null,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(iconShape)
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Text(
                    item.label.ifBlank { item.packageName },
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Row ${item.row + 1}, Col ${item.col + 1}",
                    color = Color(0xFF9A9AA6),
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onMove,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.OpenWith, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Move", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onRemove,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF272730),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Remove", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeGridSlot(
    item: HomeItem?,
    apps: List<AppEntry>,
    shortcutIcons: Map<String, Bitmap>,
    appWidgetHost: AppWidgetHost,
    iconShape: Shape,
    prefs: Prefs,
    accent: Color,
    isMoveTarget: Boolean,
    isEditMode: Boolean,
    isSelectedToMove: Boolean,
    modifier: Modifier = Modifier,
    onTapEmptySlot: () -> Unit,
    onTapItem: (HomeItem) -> Unit,
    onLongPressItem: (HomeItem) -> Unit
) {
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else if (isSelectedToMove) 1.06f else 1f,
        animationSpec = fluixFloatSpring(prefs),
        label = "home_slot_scale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (isMoveTarget) {
                    Modifier.border(
                        width = if (isSelectedToMove) 1.5.dp else 1.dp,
                        color = if (isSelectedToMove) accent else Color.White.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(14.dp)
                    )
                } else {
                    Modifier
                }
            )
            .then(
                if (item != null) {
                    Modifier.combinedClickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onTapItem(item) },
                        onLongClick = { onLongPressItem(item) }
                    )
                } else if (isMoveTarget) {
                    Modifier.clickable(onClick = onTapEmptySlot)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        if (item != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, start = 2.dp, end = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (item.type == HomeItemType.WIDGET && item.appWidgetId != -1) {
                    val info = remember(item.appWidgetId) {
                        runCatching {
                            AppWidgetManager.getInstance(context).getAppWidgetInfo(item.appWidgetId)
                        }.getOrNull()
                    }
                    if (info != null) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(iconShape)
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    appWidgetHost.createView(ctx, item.appWidgetId, info).apply {
                                        setAppWidget(item.appWidgetId, info)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isMoveTarget || isEditMode) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable { onTapItem(item) }
                                )
                            }
                        }
                    } else {
                        val fallbackBmp = resolveHomeItemBitmap(item, apps, shortcutIcons)
                        HomeIconVisual(bitmap = fallbackBmp, label = item.label, iconShape = iconShape)
                    }
                } else {
                    val bmp = resolveHomeItemBitmap(item, apps, shortcutIcons)
                    HomeIconVisual(bitmap = bmp, label = item.label, iconShape = iconShape)
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.label.ifBlank { item.packageName },
                    color = Color.White,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 4f
                        )
                    )
                )
            }
        }
    }
}

@Composable
private fun HomeIconVisual(
    bitmap: Bitmap?,
    label: String,
    iconShape: Shape
) {
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = label,
            filterQuality = FilterQuality.High,
            colorFilter = null,
            modifier = Modifier
                .size(50.dp)
                .clip(iconShape)
        )
    } else {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(iconShape)
                .background(Color(0xFF22222A))
                .border(1.dp, Color.White.copy(alpha = 0.2f), iconShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label.take(2).uppercase(),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppGridRow(
    rowApps: List<AppEntry>,
    prefs: Prefs,
    iconShape: Shape,
    modifier: Modifier = Modifier,
    onClickApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (idx in 0 until HOME_GRID_COLS) {
            val app = rowApps.getOrNull(idx)
            if (app != null) {
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.9f else 1f,
                    animationSpec = fluixFloatSpring(prefs),
                    label = "grid_app_scale"
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = { onClickApp(app) },
                            onLongClick = { onLongPressApp(app) }
                        )
                        .padding(vertical = 6.dp, horizontal = 2.dp)
                ) {
                    Image(
                        bitmap = app.icon.asImageBitmap(),
                        contentDescription = app.label,
                        filterQuality = FilterQuality.High,
                        colorFilter = null,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(iconShape)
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

@Composable
private fun SheetSecondaryButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF272730),
            contentColor = Color.White
        ),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.height(46.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.size(6.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun QuickMenuItem(
    label: String,
    textColor: Color = Color.White,
    onClick: () -> Unit
) {
    Text(
        text = label,
        color = textColor,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    )
}

private fun resolveHomeItemBitmap(
    item: HomeItem,
    apps: List<AppEntry>,
    shortcutIcons: Map<String, Bitmap>
): Bitmap? {
    return when (item.type) {
        HomeItemType.APP ->
            apps.firstOrNull { it.componentName == item.componentName }?.icon
                ?: apps.firstOrNull { it.packageName == item.packageName }?.icon
        HomeItemType.SHORTCUT ->
            shortcutIcons[item.id]
                ?: apps.firstOrNull { it.packageName == item.packageName }?.icon
        HomeItemType.WIDGET ->
            apps.firstOrNull { it.packageName == item.packageName }?.icon
    }
}

private fun shapeFor(shape: IconShape): Shape = when (shape) {
    IconShape.CIRCLE -> CircleShape
    IconShape.SQUIRCLE -> RoundedCornerShape(28)
    IconShape.SQUARE -> RoundedCornerShape(6.dp)
}

private fun launchHomeItem(context: Context, prefs: Prefs, item: HomeItem) {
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
            val launched = runCatching {
                val la = context.getSystemService(LauncherApps::class.java)
                if (la != null) {
                    la.startShortcut(item.packageName, item.shortcutId, null, null, Process.myUserHandle())
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (!launched) {
                val fallback = context.packageManager.getLaunchIntentForPackage(item.packageName) ?: return
                context.startActivity(fallback)
            }
        }
        HomeItemType.WIDGET -> {
            val fallback = context.packageManager.getLaunchIntentForPackage(item.packageName) ?: return
            context.startActivity(fallback)
        }
    }
}

private fun launchApp(context: Context, prefs: Prefs, app: AppEntry) {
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

private suspend fun loadInstalledApps(context: Context): List<AppEntry> = withContext(Dispatchers.IO) {
    val la = context.getSystemService(LauncherApps::class.java) ?: return@withContext emptyList()
    val dpi = context.resources.displayMetrics.densityDpi
    runCatching {
        la.getActivityList(null, Process.myUserHandle())
            .map { info ->
                val drawable = runCatching { info.getBadgedIcon(dpi) }.getOrNull()
                    ?: runCatching { info.getIcon(0) }.getOrNull()
                val bmp = runCatching { drawable?.toBitmap(144, 144) }.getOrNull()
                    ?: Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
                AppEntry(
                    packageName = info.applicationInfo.packageName,
                    componentName = info.componentName.flattenToString(),
                    label = info.label?.toString().orEmpty().ifBlank { info.applicationInfo.packageName },
                    icon = bmp
                )
            }
            .sortedBy { it.label.lowercase() }
    }.getOrDefault(emptyList())
}

private suspend fun loadHomeShortcutIcons(
    context: Context,
    items: List<HomeItem>
): Map<String, Bitmap> = withContext(Dispatchers.IO) {
    val la = context.getSystemService(LauncherApps::class.java) ?: return@withContext emptyMap()
    if (!la.hasShortcutHostPermission()) return@withContext emptyMap()
    val dpi = context.resources.displayMetrics.densityDpi

    val result = mutableMapOf<String, Bitmap>()
    val flags = LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
    for (item in items) {
        if (item.type != HomeItemType.SHORTCUT) continue
        runCatching {
            val query = LauncherApps.ShortcutQuery()
                .setPackage(item.packageName)
                .setShortcutIds(listOf(item.shortcutId))
                .setQueryFlags(flags)
            val info = la.getShortcuts(query, Process.myUserHandle())?.firstOrNull()
            val drawable = info?.let { la.getShortcutIconDrawable(it, dpi) }
            if (drawable != null) {
                result[item.id] = drawable.toBitmap(144, 144)
            }
        }
    }
    result
}
