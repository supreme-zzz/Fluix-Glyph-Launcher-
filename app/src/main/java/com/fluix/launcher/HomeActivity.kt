package com.fluix.launcher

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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        prefs = Prefs(this)

        setContent {
            HomeScreen(
                prefs = prefs,
                homePressTick = homePressTick,
                onUpdateBlur = { progress -> applyWindowBlur(progress) },
                onAuthenticatePrivate = { onSuccess -> promptBiometric(onSuccess) }
            )
        }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeScreen(
    prefs: Prefs,
    homePressTick: Int,
    onUpdateBlur: (Float) -> Unit,
    onAuthenticatePrivate: (() -> Unit) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var drawerTarget by remember { mutableStateOf(false) }
    var quickSettingsOpen by remember { mutableStateOf(false) }
    var privateUnlocked by remember { mutableStateOf(false) }
    var privateSet by remember { mutableStateOf(prefs.privatePackages()) }
    var pins by remember { mutableStateOf(prefs.pinnedShortcuts()) }
    var pinIcons by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    var prefsTick by remember { mutableIntStateOf(0) }

    val drawerProgress = remember { Animatable(0f) }
    val accent by animateColorAsState(
        targetValue = remember(prefsTick) { prefs.accentColor() },
        animationSpec = fluixTween(prefs, 220),
        label = "home_accent"
    )
    val iconShape = remember(prefsTick) { shapeFor(prefs.iconShape) }

    fun closeDrawer() {
        drawerTarget = false
        query = ""
        quickSettingsOpen = false
        privateUnlocked = false
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    LaunchedEffect(homePressTick) {
        if (homePressTick > 0) {
            closeDrawer()
        }
    }

    LaunchedEffect(Unit) {
        apps = loadInstalledApps(context)
    }

    LaunchedEffect(pins) {
        pinIcons = loadPinnedShortcutIcons(context, pins)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    prefsTick++
                    pins = prefs.pinnedShortcuts()
                    privateSet = prefs.privatePackages()
                    scope.launch {
                        apps = loadInstalledApps(context)
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    closeDrawer()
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

    BackHandler(enabled = drawerTarget || quickSettingsOpen || query.isNotEmpty()) {
        when {
            quickSettingsOpen -> quickSettingsOpen = false
            query.isNotEmpty() -> query = ""
            drawerTarget -> closeDrawer()
        }
    }

    val visibleApps = remember(apps, privateSet, query) {
        val base = apps.filter { it.packageName !in privateSet }
        if (query.isBlank()) base
        else base.filter { it.label.contains(query, ignoreCase = true) }
    }

    val privateApps = remember(apps, privateSet, query) {
        val base = apps.filter { it.packageName in privateSet }
        if (query.isBlank()) base
        else base.filter { it.label.contains(query, ignoreCase = true) }
    }

    val suggestions = remember(apps, privateSet) {
        val nonPrivatePkgs = apps.filter { it.packageName !in privateSet }.map { it.packageName }.toSet()
        val topPkgs = prefs.topSuggestions(nonPrivatePkgs, 4)
        topPkgs.mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
    }

    val drawerNestedScroll = remember {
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
                        closeDrawer()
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

    val p = drawerProgress.value
    val searchBorderColor by animateColorAsState(
        targetValue = if (searchFocused || drawerTarget) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f),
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
            .fillMaxSize()
            .background(Color.Black.copy(alpha = prefs.drawerAlpha * p))
    ) {
        // Tap-anywhere-to-dismiss Quick Settings backdrop
        if (quickSettingsOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { quickSettingsOpen = false }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            // Top Search Bar (always cleanly stacked above drawer)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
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
                            onValueChange = {
                                query = it
                                if (it.isNotEmpty() && !drawerTarget) drawerTarget = true
                            },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                            cursorBrush = SolidColor(accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = {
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
                            }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { searchFocused = it.isFocused }
                        )
                    }

                    AnimatedVisibility(
                        visible = query.isNotEmpty(),
                        enter = fadeIn(fluixTween(prefs, 160)) + scaleIn(fluixTween(prefs, 160)),
                        exit = fadeOut(fluixTween(prefs, 120)) + scaleOut(fluixTween(prefs, 120))
                    ) {
                        IconButton(onClick = { query = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = Color(0xFF9A9AA6), modifier = Modifier.size(16.dp))
                        }
                    }

                    IconButton(onClick = { quickSettingsOpen = !quickSettingsOpen }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.MoreHoriz, contentDescription = "Quick settings", tint = Color.White)
                    }
                }
            }

            // Remaining Canvas: Closed Home + Pins OR Animated Drawer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Closed Home Canvas (swipe up anywhere or tap bottom pill to open drawer)
                if (!drawerTarget) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                var totalDrag = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { totalDrag = 0f },
                                    onVerticalDrag = { _, dragAmount -> totalDrag += dragAmount },
                                    onDragEnd = {
                                        if (totalDrag < -60f) {
                                            drawerTarget = true
                                        }
                                    }
                                )
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 20.dp, vertical = 18.dp)
                                .alpha(1f - p),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (pins.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    pins.forEach { pin ->
                                        val customIcon = pinIcons[pin.encode()]
                                        val fallbackApp = apps.firstOrNull { it.packageName == pin.packageName }
                                        val bitmap = customIcon ?: fallbackApp?.icon
                                        val pinInteraction = remember { MutableInteractionSource() }
                                        val pinPressed by pinInteraction.collectIsPressedAsState()
                                        val pinScale by animateFloatAsState(
                                            targetValue = if (pinPressed) 0.9f else 1f,
                                            animationSpec = fluixFloatSpring(prefs),
                                            label = "pin_scale"
                                        )

                                        Box(
                                            modifier = Modifier
                                                .size(50.dp)
                                                .graphicsLayer {
                                                    scaleX = pinScale
                                                    scaleY = pinScale
                                                }
                                                .clip(iconShape)
                                                .combinedClickable(
                                                    interactionSource = pinInteraction,
                                                    indication = null,
                                                    onClick = { launchPinnedShortcut(context, pin) },
                                                    onLongClick = {
                                                        prefs.removePinnedShortcut(pin)
                                                        pins = prefs.pinnedShortcuts()
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (bitmap != null) {
                                                Image(
                                                    bitmap = bitmap.asImageBitmap(),
                                                    contentDescription = pin.shortcutId,
                                                    filterQuality = FilterQuality.High,
                                                    colorFilter = null,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(iconShape)
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Color.Black.copy(alpha = 0.6f))
                                                        .border(1.dp, Color.White.copy(alpha = 0.2f), iconShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        pin.shortcutId.take(2).uppercase(),
                                                        color = Color.White,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Subtle drawer opener cue
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.Black.copy(alpha = 0.42f))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                                    .clickable { drawerTarget = true }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.KeyboardArrowUp,
                                    contentDescription = "Open app drawer",
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("Apps", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Animated App Drawer (slide + fade + subtle scale)
                if (p > 0.01f) {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(drawerNestedScroll)
                            .graphicsLayer {
                                alpha = p
                                translationY = (1f - p) * 140f
                                val s = 0.96f + 0.04f * p
                                scaleX = s
                                scaleY = s
                            }
                            .padding(horizontal = 18.dp)
                    ) {
                        if (query.isBlank() && suggestions.isNotEmpty()) {
                            item(key = "suggestions_header") {
                                Text("Suggestions", color = Color(0xFF9A9AA6), fontSize = 12.sp)
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    suggestions.forEach { app ->
                                        val sugInteraction = remember { MutableInteractionSource() }
                                        val sugPressed by sugInteraction.collectIsPressedAsState()
                                        val sugScale by animateFloatAsState(
                                            targetValue = if (sugPressed) 0.92f else 1f,
                                            animationSpec = fluixFloatSpring(prefs),
                                            label = "sug_scale"
                                        )
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .weight(1f)
                                                .graphicsLayer {
                                                    scaleX = sugScale
                                                    scaleY = sugScale
                                                }
                                                .combinedClickable(
                                                    interactionSource = sugInteraction,
                                                    indication = null,
                                                    onClick = {
                                                        launchApp(context, prefs, app)
                                                        closeDrawer()
                                                    },
                                                    onLongClick = {
                                                        prefs.togglePrivate(app.packageName)
                                                        privateSet = prefs.privatePackages()
                                                    }
                                                )
                                        ) {
                                            Image(
                                                bitmap = app.icon.asImageBitmap(),
                                                contentDescription = app.label,
                                                filterQuality = FilterQuality.High,
                                                colorFilter = null,
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(iconShape)
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(app.label, color = Color.White, fontSize = 11.sp, maxLines = 1)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                        }

                        item(key = "private_toggle") {
                            val privBg by animateColorAsState(
                                targetValue = if (privateUnlocked) Color(0xFF1F1F27) else Color(0xFF16161B),
                                animationSpec = fluixTween(prefs, 200),
                                label = "priv_bg"
                            )
                            Surface(
                                color = privBg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            if (!privateUnlocked) {
                                                onAuthenticatePrivate { privateUnlocked = true }
                                            } else {
                                                privateUnlocked = false
                                            }
                                        }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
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
                            items(privateApps, key = { "priv_" + it.componentName }) { app ->
                                AppRow(
                                    app = app,
                                    prefs = prefs,
                                    shape = iconShape,
                                    modifier = Modifier.animateItem(),
                                    onClick = {
                                        launchApp(context, prefs, app)
                                        closeDrawer()
                                    },
                                    onLongClick = {
                                        prefs.togglePrivate(app.packageName)
                                        privateSet = prefs.privatePackages()
                                    }
                                )
                            }
                        }

                        items(visibleApps, key = { it.componentName }) { app ->
                            AppRow(
                                app = app,
                                prefs = prefs,
                                shape = iconShape,
                                modifier = Modifier.animateItem(),
                                onClick = {
                                    launchApp(context, prefs, app)
                                    closeDrawer()
                                },
                                onLongClick = {
                                    prefs.togglePrivate(app.packageName)
                                    privateSet = prefs.privatePackages()
                                }
                            )
                        }

                        if (query.isNotBlank() && visibleApps.isEmpty()) {
                            item(key = "web_search") {
                                TextButton(onClick = {
                                    val url = "https://www.google.com/search?q=" + Uri.encode(query)
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    closeDrawer()
                                }) {
                                    Text("Search Google for \"$query\"", color = accent)
                                }
                            }
                        }

                        item(key = "bottom_spacer") { Spacer(Modifier.height(36.dp)) }
                    }
                }
            }
        }

        // Animated Quick Settings Floating Menu
        AnimatedVisibility(
            visible = quickSettingsOpen,
            enter = fadeIn(fluixTween(prefs, 180)) +
                scaleIn(initialScale = 0.9f, transformOrigin = TransformOrigin(1f, 0f), animationSpec = fluixTween(prefs, 220)) +
                expandVertically(fluixTween(prefs, 220)),
            exit = fadeOut(fluixTween(prefs, 140)) +
                scaleOut(targetScale = 0.92f, transformOrigin = TransformOrigin(1f, 0f), animationSpec = fluixTween(prefs, 140)) +
                shrinkVertically(fluixTween(prefs, 140)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .systemBarsPadding()
                .padding(top = 70.dp, end = 18.dp)
        ) {
            Surface(
                color = Color(0xFF16161C),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .width(210.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(6.dp)) {
                    QuickMenuItem("Wi-Fi") {
                        quickSettingsOpen = false
                        context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                    }
                    QuickMenuItem("Bluetooth") {
                        quickSettingsOpen = false
                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                    }
                    QuickMenuItem("Display") {
                        quickSettingsOpen = false
                        context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                    }
                    QuickMenuItem("Sound") {
                        quickSettingsOpen = false
                        context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS))
                    }
                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.1f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    QuickMenuItem("Fluix settings", textColor = accent) {
                        quickSettingsOpen = false
                        context.startActivity(
                            Intent(context, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                    }
                }
            }
        }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(
    app: AppEntry,
    prefs: Prefs,
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = fluixFloatSpring(prefs),
        label = "app_row_scale"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Image(
            bitmap = app.icon.asImageBitmap(),
            contentDescription = app.label,
            filterQuality = FilterQuality.High,
            colorFilter = null,
            modifier = Modifier
                .size(40.dp)
                .clip(shape)
        )
        Text(app.label, color = Color.White, fontSize = 15.sp)
    }
}

private fun shapeFor(shape: IconShape): Shape = when (shape) {
    IconShape.CIRCLE -> CircleShape
    IconShape.SQUIRCLE -> RoundedCornerShape(28)
    IconShape.SQUARE -> RoundedCornerShape(6.dp)
}

private fun launchPinnedShortcut(context: Context, pin: PinnedEntry) {
    val launched = runCatching {
        val la = context.getSystemService(LauncherApps::class.java)
        if (la != null) {
            la.startShortcut(pin.packageName, pin.shortcutId, null, null, Process.myUserHandle())
            true
        } else {
            false
        }
    }.getOrDefault(false)

    if (!launched) {
        val fallback = context.packageManager.getLaunchIntentForPackage(pin.packageName) ?: return
        context.startActivity(fallback)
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

private suspend fun loadPinnedShortcutIcons(
    context: Context,
    pins: List<PinnedEntry>
): Map<String, Bitmap> = withContext(Dispatchers.IO) {
    val la = context.getSystemService(LauncherApps::class.java) ?: return@withContext emptyMap()
    if (!la.hasShortcutHostPermission()) return@withContext emptyMap()
    val dpi = context.resources.displayMetrics.densityDpi

    val result = mutableMapOf<String, Bitmap>()
    val flags = LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
    for (pin in pins) {
        runCatching {
            val query = LauncherApps.ShortcutQuery()
                .setPackage(pin.packageName)
                .setShortcutIds(listOf(pin.shortcutId))
                .setQueryFlags(flags)
            val info = la.getShortcuts(query, Process.myUserHandle())?.firstOrNull()
            val drawable = info?.let { la.getShortcutIconDrawable(it, dpi) }
            if (drawable != null) {
                result[pin.encode()] = drawable.toBitmap(144, 144)
            }
        }
    }
    result
}
