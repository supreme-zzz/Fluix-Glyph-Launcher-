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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        prefs = Prefs(this)

        setContent {
            HomeScreen(
                prefs = prefs,
                onUpdateBlur = { progress -> applyWindowBlur(progress) },
                onAuthenticatePrivate = { onSuccess -> promptBiometric(onSuccess) }
            )
        }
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
    onUpdateBlur: (Float) -> Unit,
    onAuthenticatePrivate: (() -> Unit) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var drawerTarget by remember { mutableStateOf(false) }
    var quickSettingsOpen by remember { mutableStateOf(false) }
    var privateUnlocked by remember { mutableStateOf(false) }
    var privateSet by remember { mutableStateOf(prefs.privatePackages()) }
    var pins by remember { mutableStateOf(prefs.pinnedShortcuts()) }
    var pinIcons by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }

    val drawerProgress = remember { Animatable(0f) }
    val accent = prefs.accentColor()
    val iconShape = shapeFor(prefs.iconShape)

    LaunchedEffect(Unit) {
        apps = loadInstalledApps(context)
    }

    LaunchedEffect(pins) {
        pinIcons = loadPinnedShortcutIcons(context, pins)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                pins = prefs.pinnedShortcuts()
                privateSet = prefs.privatePackages()
                scope.launch {
                    apps = loadInstalledApps(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(drawerTarget) {
        val target = if (drawerTarget) 1f else 0f
        if (!drawerTarget) {
            privateUnlocked = false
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
            drawerTarget -> drawerTarget = false
        }
    }

    fun triggerAction(action: GestureAction) {
        when (action) {
            GestureAction.DRAWER -> drawerTarget = true
            GestureAction.NOTIFICATIONS -> FluixAccess.instance?.openNotifications()
            GestureAction.LOCK -> FluixAccess.instance?.lockScreen()
            GestureAction.QUICK_SETTINGS -> quickSettingsOpen = true
            GestureAction.NONE -> Unit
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(drawerTarget, prefs.gesturesEnabled) {
                detectTapGestures(
                    onDoubleTap = {
                        if (!drawerTarget && prefs.gesturesEnabled) {
                            triggerAction(prefs.doubleTap)
                        }
                    }
                )
            }
            .pointerInput(drawerTarget, prefs.gesturesEnabled) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { _, dragAmount -> totalDrag += dragAmount },
                    onDragEnd = {
                        if (!prefs.gesturesEnabled) return@detectVerticalDragGestures
                        if (totalDrag < -70f && !drawerTarget) {
                            triggerAction(prefs.swipeUp)
                        } else if (totalDrag > 70f) {
                            if (drawerTarget) drawerTarget = false
                            else triggerAction(prefs.swipeDown)
                        }
                    }
                )
            }
            .systemBarsPadding()
    ) {
        val p = drawerProgress.value
        if (p > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = prefs.drawerAlpha * p))
                    .graphicsLayer {
                        alpha = p
                        translationY = (1f - p) * 140f
                    }
                    .padding(top = 84.dp, start = 18.dp, end = 18.dp)
            ) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (query.isBlank() && suggestions.isNotEmpty()) {
                        item {
                            Text("Suggestions", color = Color(0xFF9A9AA6), fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                suggestions.forEach { app ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .combinedClickable(
                                                onClick = { launchApp(context, prefs, app) },
                                                onLongClick = {
                                                    prefs.togglePrivate(app.packageName)
                                                    privateSet = prefs.privatePackages()
                                                }
                                            )
                                    ) {
                                        Image(
                                            bitmap = app.icon.asImageBitmap(),
                                            contentDescription = app.label,
                                            modifier = Modifier.size(44.dp).clip(iconShape)
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(app.label, color = Color.White, fontSize = 11.sp, maxLines = 1)
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }

                    item {
                        Surface(
                            color = Color(0xFF16161B),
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
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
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
                                shape = iconShape,
                                onClick = { launchApp(context, prefs, app) },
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
                            shape = iconShape,
                            onClick = { launchApp(context, prefs, app) },
                            onLongClick = {
                                prefs.togglePrivate(app.packageName)
                                privateSet = prefs.privatePackages()
                            }
                        )
                    }

                    if (query.isNotBlank() && visibleApps.isEmpty()) {
                        item {
                            TextButton(onClick = {
                                val url = "https://www.google.com/search?q=" + Uri.encode(query)
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }) {
                                Text("Search Google for \"$query\"", color = accent)
                            }
                        }
                    }

                    item { Spacer(Modifier.height(36.dp)) }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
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
                                launchApp(context, prefs, first)
                            } else if (query.isNotBlank()) {
                                val url = "https://www.google.com/search?q=" + Uri.encode(query)
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                IconButton(onClick = { quickSettingsOpen = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.MoreHoriz, contentDescription = "Quick settings", tint = Color.White)
                }
            }

            DropdownMenu(
                expanded = quickSettingsOpen,
                onDismissRequest = { quickSettingsOpen = false }
            ) {
                DropdownMenuItem(text = { Text("Wi-Fi") }, onClick = {
                    quickSettingsOpen = false
                    context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                })
                DropdownMenuItem(text = { Text("Bluetooth") }, onClick = {
                    quickSettingsOpen = false
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                })
                DropdownMenuItem(text = { Text("Display") }, onClick = {
                    quickSettingsOpen = false
                    context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                })
                DropdownMenuItem(text = { Text("Sound") }, onClick = {
                    quickSettingsOpen = false
                    context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS))
                })
                DropdownMenuItem(text = { Text("Fluix settings") }, onClick = {
                    quickSettingsOpen = false
                    context.startActivity(Intent(context, MainActivity::class.java))
                })
            }
        }

        if (!drawerTarget && pins.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp, vertical = 22.dp)
                    .alpha(1f - p),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                pins.forEach { pin ->
                    val customIcon = pinIcons[pin.encode()]
                    val fallbackApp = apps.firstOrNull { it.packageName == pin.packageName }
                    val bitmap = customIcon ?: fallbackApp?.icon
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(iconShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), iconShape)
                            .combinedClickable(
                                onClick = {
                                    val la = context.getSystemService(LauncherApps::class.java)
                                    la?.startShortcut(
                                        pin.packageName,
                                        pin.shortcutId,
                                        null,
                                        null,
                                        Process.myUserHandle()
                                    )
                                },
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
                                modifier = Modifier.size(32.dp).clip(iconShape)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(
    app: AppEntry,
    shape: Shape,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Image(
            bitmap = app.icon.asImageBitmap(),
            contentDescription = app.label,
            modifier = Modifier.size(38.dp).clip(shape)
        )
        Text(app.label, color = Color.White, fontSize = 15.sp)
    }
}

private fun shapeFor(shape: IconShape): Shape = when (shape) {
    IconShape.CIRCLE -> CircleShape
    IconShape.SQUIRCLE -> RoundedCornerShape(28)
    IconShape.SQUARE -> RoundedCornerShape(6.dp)
}

private fun launchApp(context: Context, prefs: Prefs, app: AppEntry) {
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
    runCatching {
        la.getActivityList(null, Process.myUserHandle())
            .map { info ->
                val bmp = runCatching { info.getIcon(0)?.toBitmap(96, 96) }.getOrNull()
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

    val result = mutableMapOf<String, Bitmap>()
    for (pin in pins) {
        runCatching {
            val query = LauncherApps.ShortcutQuery()
                .setPackage(pin.packageName)
                .setShortcutIds(listOf(pin.shortcutId))
                .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            val info = la.getShortcuts(query, Process.myUserHandle())?.firstOrNull()
            val drawable = info?.let { la.getShortcutIconDrawable(it, 0) }
            if (drawable != null) {
                result[pin.encode()] = drawable.toBitmap(96, 96)
            }
        }
    }
    result
}
