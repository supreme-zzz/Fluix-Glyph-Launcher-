package com.fluix.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

private enum class SettingsRoute(val title: String, val subtitle: String) {
    MENU("Fluix", "Main Menu"),
    LAUNCHER("Home & Launcher", "Default home app & quick jump"),
    PINNING("Shortcut Pinning", "Icon changers & home shortcuts"),
    LOOK_MOTION("Look & Motion", "Animations, accent, opacity & icon shape"),
    PRIVATE("Private Apps", "Biometric vault & hidden apps"),
    BACKUP_UPDATES("Backup & Updates", "JSON export, OTA notes & APK updates")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = Prefs(this)

        setContent {
            var refreshTick by remember { mutableIntStateOf(0) }
            val accent by animateColorAsState(
                targetValue = remember(refreshTick) { prefs.accentColor() },
                animationSpec = fluixTween(prefs, 220),
                label = "accent_color"
            )

            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color.Black,
                    surface = Color(0xFF141417),
                    primary = accent
                )
            ) {
                var stage by remember {
                    mutableStateOf(if (prefs.firstLaunchDone) "settings" else "welcome")
                }

                AnimatedContent(
                    targetState = stage,
                    transitionSpec = {
                        (fadeIn(fluixTween(prefs, 320)) + scaleIn(initialScale = 0.96f, animationSpec = fluixTween(prefs, 320))) togetherWith
                            (fadeOut(fluixTween(prefs, 200)) + scaleOut(targetScale = 1.03f, animationSpec = fluixTween(prefs, 200)))
                    },
                    label = "root_stage"
                ) { currentStage ->
                    when (currentStage) {
                        "welcome" -> WelcomeScreen(prefs = prefs) {
                            stage = "loading"
                        }
                        "loading" -> LoadingScreen {
                            prefs.firstLaunchDone = true
                            stage = "settings"
                        }
                        else -> SettingsHost(
                            prefs = prefs,
                            accent = accent,
                            refreshTick = refreshTick,
                            onPrefsChanged = { refreshTick++ },
                            onReplayWelcome = { stage = "welcome" }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeScreen(prefs: Prefs, onContinue: () -> Unit) {
    val scale = remember { Animatable(0.55f) }
    val rotation = remember { Animatable(-28f) }
    var textVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        scale.animateTo(1f, fluixFloatSpring(prefs))
        rotation.animateTo(0f, tween(480, easing = FastOutSlowInEasing))
        textVisible = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        rotationZ = rotation.value
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                FourPointStar(color = Color.Black, modifier = Modifier.size(46.dp))
            }
            Spacer(Modifier.height(24.dp))
            AnimatedVisibility(
                visible = textVisible,
                enter = fadeIn(tween(340)) + slideInVertically(tween(340)) { it / 3 }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Welcome to Fluix", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("A quiet space for your phone.", color = Color(0xFF9A9AA6), fontSize = 14.sp)
                    Spacer(Modifier.height(32.dp))
                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                    ) {
                        Text("Continue", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingScreen(onDone: () -> Unit) {
    val infinite = rememberInfiniteTransition(label = "loading_pulse")
    val starScale by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "star_pulse"
    )

    LaunchedEffect(Unit) {
        delay(900)
        onDone()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(56.dp))
                FourPointStar(
                    color = Color.White,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer {
                            scaleX = starScale
                            scaleY = starScale
                        }
                )
            }
            Spacer(Modifier.height(16.dp))
            Text("Preparing Fluix...", color = Color(0xFF9A9AA6), fontSize = 13.sp)
        }
    }
}

@Composable
private fun SettingsHost(
    prefs: Prefs,
    accent: Color,
    refreshTick: Int,
    onPrefsChanged: () -> Unit,
    onReplayWelcome: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var route by remember { mutableStateOf(SettingsRoute.MENU) }
    var isDefaultHome by remember { mutableStateOf(isDefaultLauncher(context)) }

    BackHandler(enabled = route != SettingsRoute.MENU) {
        route = SettingsRoute.MENU
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isDefaultHome = isDefaultLauncher(context)
                onPrefsChanged()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
    ) {
        // Persistent Top Header (Main Menu vs Sub-screen Back Bar)
        AnimatedContent(
            targetState = route == SettingsRoute.MENU,
            transitionSpec = { fadeIn(fluixTween(prefs, 200)) togetherWith fadeOut(fluixTween(prefs, 160)) },
            label = "header_bar"
        ) { isMenu ->
            if (isMenu) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            FourPointStar(color = Color.Black, modifier = Modifier.size(23.dp))
                        }
                        Column {
                            Text("Fluix", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text("Main Menu · Features & Settings", color = Color(0xFF9A9AA6), fontSize = 12.sp)
                        }
                    }

                    AnimatedVisibility(visible = isDefaultHome) {
                        OutlinedButton(onClick = { openFluixHome(context) }) {
                            Text("Home", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = { route = SettingsRoute.MENU }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Main Menu",
                            tint = Color.White
                        )
                    }
                    Column {
                        Text(route.title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text(route.subtitle, color = Color(0xFF9A9AA6), fontSize = 12.sp)
                    }
                }
            }
        }

        // Animated Navigation between Main Menu and Feature Sub-screens
        AnimatedContent(
            targetState = route,
            transitionSpec = {
                val tweenSpec = fluixTween<androidx.compose.ui.unit.IntOffset>(prefs, 280)
                val fadeSpec = fluixTween<Float>(prefs, 240)
                if (targetState == SettingsRoute.MENU) {
                    (slideInHorizontally(tweenSpec) { -it / 4 } + fadeIn(fadeSpec)) togetherWith
                        (slideOutHorizontally(tweenSpec) { it / 3 } + fadeOut(fadeSpec))
                } else {
                    (slideInHorizontally(tweenSpec) { it / 3 } + fadeIn(fadeSpec)) togetherWith
                        (slideOutHorizontally(tweenSpec) { -it / 4 } + fadeOut(fadeSpec))
                }
            },
            modifier = Modifier.weight(1f),
            label = "settings_route"
        ) { activeRoute ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeRoute) {
                    SettingsRoute.MENU -> {
                        val pinCount = remember(refreshTick) { prefs.pinnedShortcuts().size }
                        val privateCount = remember(refreshTick) { prefs.privatePackages().size }

                        MainMenuCard(
                            index = 0,
                            prefs = prefs,
                            icon = Icons.Default.Home,
                            accent = accent,
                            title = "Home & Launcher",
                            subtitle = if (isDefaultHome) "Active as default Home app" else "Tap to set Fluix as default Home",
                            highlight = !isDefaultHome,
                            onClick = { route = SettingsRoute.LAUNCHER }
                        )
                        MainMenuCard(
                            index = 1,
                            prefs = prefs,
                            icon = Icons.Default.PushPin,
                            accent = accent,
                            title = "Shortcut Pinning",
                            subtitle = if (prefs.shortcutPinningEnabled) {
                                "Enabled · $pinCount pinned shortcut${if (pinCount == 1) "" else "s"}"
                            } else {
                                "Disabled · Tap to turn on"
                            },
                            onClick = { route = SettingsRoute.PINNING }
                        )
                        MainMenuCard(
                            index = 2,
                            prefs = prefs,
                            icon = Icons.Default.Tune,
                            accent = accent,
                            title = "Look & Motion",
                            subtitle = "${prefs.animStyle.label} animations · ${prefs.iconShape.label} icons",
                            onClick = { route = SettingsRoute.LOOK_MOTION }
                        )
                        MainMenuCard(
                            index = 3,
                            prefs = prefs,
                            icon = Icons.Default.Lock,
                            accent = accent,
                            title = "Private Apps",
                            subtitle = "$privateCount hidden · Biometric vault",
                            onClick = { route = SettingsRoute.PRIVATE }
                        )
                        MainMenuCard(
                            index = 4,
                            prefs = prefs,
                            icon = Icons.Default.SystemUpdate,
                            accent = accent,
                            title = "Backup & Updates",
                            subtitle = "Build #${BuildConfig.BUILD} · Export JSON & OTA",
                            onClick = { route = SettingsRoute.BACKUP_UPDATES }
                        )
                    }

                    SettingsRoute.LAUNCHER -> {
                        LauncherSetupCard(
                            prefs = prefs,
                            accent = accent,
                            isDefaultHome = isDefaultHome
                        )
                    }

                    SettingsRoute.PINNING -> {
                        ShortcutPinningSection(
                            prefs = prefs,
                            accent = accent,
                            isDefaultHome = isDefaultHome,
                            onPinsChanged = onPrefsChanged
                        )
                    }

                    SettingsRoute.LOOK_MOTION -> {
                        LookAndMotionSection(
                            prefs = prefs,
                            accent = accent,
                            onAccentChanged = onPrefsChanged
                        )
                    }

                    SettingsRoute.PRIVATE -> {
                        PrivateAppsSection(
                            prefs = prefs,
                            accent = accent,
                            onPrivateChanged = onPrefsChanged
                        )
                    }

                    SettingsRoute.BACKUP_UPDATES -> {
                        BackupSection(prefs = prefs, onRestored = onPrefsChanged)
                        UpdateSection(prefs = prefs, accent = accent)
                        SectionCard("First Launch") {
                            OutlinedButton(
                                onClick = onReplayWelcome,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Replay welcome animation", color = Color.White)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun MainMenuCard(
    index: Int,
    prefs: Prefs,
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 40L)
        visible = true
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = fluixFloatSpring(prefs),
        label = "menu_card_scale"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(fluixTween(prefs, 240)) + slideInVertically(fluixTween(prefs, 260)) { it / 4 }
    ) {
        Surface(
            color = if (highlight) Color(0xFF1A1A21) else Color(0xFF141417),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(16.dp))
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color(0xFF1F1F26)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, color = Color(0xFF9A9AA6), fontSize = 12.sp)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFF6E6E7A))
            }
        }
    }
}

@Composable
private fun LauncherSetupCard(
    prefs: Prefs,
    accent: Color,
    isDefaultHome: Boolean
) {
    val context = LocalContext.current
    SectionCard("Default Home App") {
        Text(
            if (isDefaultHome) {
                "Fluix is active as your default Home app. Swipe up on the home wallpaper or type in the search bar to open your full-color app drawer."
            } else {
                "Choose Fluix as your default Home app so your Home button opens the clean Fluix wallpaper screen and enables shortcut pinning."
            },
            color = Color(0xFF9A9AA6),
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (isDefaultHome) "Default launcher: Fluix (change)" else "Set as default launcher",
                fontWeight = FontWeight.SemiBold
            )
        }

        AnimatedVisibility(
            visible = isDefaultHome,
            enter = fadeIn(fluixTween(prefs)) + expandVertically(fluixTween(prefs)),
            exit = fadeOut(fluixTween(prefs, 160)) + shrinkVertically(fluixTween(prefs, 160))
        ) {
            Column {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { openFluixHome(context) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Go to Home screen", color = Color.White)
                }
            }
        }
    }
}

private fun openFluixHome(context: Context) {
    val homeIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_HOME)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    context.startActivity(homeIntent)
}

private fun isDefaultLauncher(context: Context): Boolean {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val resolved = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    return resolved?.activityInfo?.packageName == context.packageName
}

@Composable
fun FourPointStar(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val inner = w * 0.16f
        val path = Path().apply {
            moveTo(cx, 0f)
            lineTo(cx + inner, cy - inner)
            lineTo(w, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, h)
            lineTo(cx - inner, cy + inner)
            lineTo(0f, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        drawPath(path, color)
    }
}
