package com.fluix.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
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
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

private enum class SettingsRoute(val title: String, val subtitle: String) {
    MENU("Fluix", "Custom home & widgets"),
    HOME_PINS("Home & Pins", "Shortcut pinning, grid & dock"),
    LOOK_MOTION("Settings", "Motion, look & icon packs"),
    OTHERS("Others", "Backup & updates"),
    SCRIPT("Script", "Password access"),
    PRINT("Print", "Fingerprint access"),
    STEALTH("Stealth", "Private apps")
}

class MainActivity : FragmentActivity() {

    private var stealthRequestTick by mutableIntStateOf(0)
    private var stealthRequestedRoute by mutableStateOf("script")
    private var stealthUnlocked by mutableStateOf(false)
    private var stealthAutoBiometric by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = Prefs(this)
        handleStealthIntent(intent)

        setContent {
            var refreshTick by remember { mutableIntStateOf(0) }
            val accent by animateColorAsState(
                targetValue = remember(refreshTick) { prefs.accentColor() },
                animationSpec = fluixTween(prefs, 220),
                label = "accent_color"
            )

            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF040406),
                    surface = Color(0xFF101014),
                    primary = accent
                )
            ) {
                var stage by remember {
                    mutableStateOf(
                        if (prefs.firstLaunchDone || stealthRequestTick > 0) "settings" else "welcome"
                    )
                }

                LaunchedEffect(stealthRequestTick) {
                    if (stealthRequestTick > 0) {
                        stage = "settings"
                    }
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
                        "welcome" -> WelcomeScreen(prefs = prefs, accent = accent) {
                            stage = "loading"
                        }
                        "loading" -> LoadingScreen(accent = accent) {
                            prefs.firstLaunchDone = true
                            stage = "settings"
                        }
                        else -> SettingsHost(
                            prefs = prefs,
                            accent = accent,
                            stealthRequestTick = stealthRequestTick,
                            stealthRequestedRoute = stealthRequestedRoute,
                            stealthUnlocked = stealthUnlocked,
                            stealthAutoBiometric = stealthAutoBiometric,
                            onSetStealthUnlocked = { stealthUnlocked = it },
                            onConsumeStealthAutoBiometric = { stealthAutoBiometric = false },
                            onRequestBiometric = { onSuccess, onFailureMsg ->
                                promptPrivateBiometric(onSuccess, onFailureMsg)
                            },
                            onExitStealth = {
                                stealthUnlocked = false
                                stealthAutoBiometric = false
                            },
                            onPrefsChanged = { refreshTick++ },
                            onReplayWelcome = { stage = "welcome" }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleStealthIntent(intent)
    }

    private fun handleStealthIntent(intent: Intent?) {
        val routeExtra = intent?.getStringExtra(EXTRA_STEALTH_ROUTE)
        if (!routeExtra.isNullOrBlank()) {
            stealthRequestedRoute = routeExtra
            stealthUnlocked = intent.getBooleanExtra(EXTRA_STEALTH_UNLOCKED, false)
            stealthAutoBiometric = routeExtra == "print"
            intent.removeExtra(EXTRA_STEALTH_ROUTE)
            intent.removeExtra(EXTRA_STEALTH_UNLOCKED)
            stealthRequestTick++
        }
    }

    private fun promptPrivateBiometric(onSuccess: () -> Unit, onFailureMsg: (String) -> Unit) {
        runCatching {
            val manager = BiometricManager.from(this)
            val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            val canAuth = manager.canAuthenticate(authenticators)
            if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
                onFailureMsg("Fingerprint / screen lock not set up on this device — use Script")
                return
            }
            val executor = ContextCompat.getMainExecutor(this)
            val prompt = BiometricPrompt(
                this,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                        if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                            errorCode != BiometricPrompt.ERROR_CANCELED
                        ) {
                            onFailureMsg(errString.toString())
                        }
                    }
                }
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Stealth Print")
                .setSubtitle("Verify fingerprint or device credential")
                .setAllowedAuthenticators(authenticators)
                .build()
            prompt.authenticate(info)
        }.onFailure {
            onFailureMsg("Biometric prompt unavailable — use Script")
        }
    }
}

@Composable
private fun FluixCosmicBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.48f

        // Deep obsidian canvas
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF0E0E13), Color(0xFF040406), Color(0xFF000000)),
                center = Offset(cx, cy),
                radius = maxOf(w, h) * 0.78f
            )
        )

        // Concentric thin orbital rings
        val ringColor = Color.White.copy(alpha = 0.055f)
        val stroke = Stroke(width = 1.2f)
        listOf(0.24f, 0.38f, 0.54f, 0.74f).forEach { factor ->
            drawCircle(
                color = ringColor,
                radius = minOf(w, h) * factor,
                center = Offset(cx, cy),
                style = stroke
            )
        }

        // Subtle central phone frame outline behind the emblem and cards
        val frameW = minOf(w * 0.56f, 260.dp.toPx())
        val frameH = minOf(h * 0.62f, 520.dp.toPx())
        val frameLeft = cx - frameW / 2f
        val frameTop = cy - frameH / 2f - 10.dp.toPx()
        drawRoundRect(
            color = Color.White.copy(alpha = 0.05f),
            topLeft = Offset(frameLeft, frameTop),
            size = Size(frameW, frameH),
            cornerRadius = CornerRadius(34.dp.toPx(), 34.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )

        // Top-left frosted metallic corner card motif
        val tlSize = minOf(w, h) * 0.34f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF3E3E45).copy(alpha = 0.38f), Color(0xFF141418).copy(alpha = 0.25f)),
                start = Offset(0f, 0f),
                end = Offset(tlSize, tlSize)
            ),
            topLeft = Offset(-tlSize * 0.26f, -tlSize * 0.32f),
            size = Size(tlSize, tlSize),
            cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx())
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.14f),
            topLeft = Offset(-tlSize * 0.26f, -tlSize * 0.32f),
            size = Size(tlSize, tlSize),
            cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )

        // Bottom-right frosted metallic corner card motif
        val brW = minOf(w, h) * 0.30f
        val brH = brW * 1.25f
        val brLeft = w - brW * 0.66f
        val brTop = h - brH * 0.52f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF3E3E45).copy(alpha = 0.35f), Color(0xFF121216).copy(alpha = 0.22f)),
                start = Offset(brLeft, brTop),
                end = Offset(w, h)
            ),
            topLeft = Offset(brLeft, brTop),
            size = Size(brW, brH),
            cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx())
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.12f),
            topLeft = Offset(brLeft, brTop),
            size = Size(brW, brH),
            cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )

        // Minimal pinpoint stars
        val stars = listOf(
            Offset(w * 0.18f, h * 0.28f),
            Offset(w * 0.82f, h * 0.26f),
            Offset(w * 0.14f, h * 0.72f),
            Offset(w * 0.78f, h * 0.68f)
        )
        stars.forEach { pt ->
            drawCircle(color = Color.White.copy(alpha = 0.28f), radius = 1.3.dp.toPx(), center = pt)
        }
    }
}

@Composable
private fun FluixTopCapsuleEmblem(accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF0A0A0E))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(26.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF101016))
                .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(18.dp))
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Left glowing Fluix icon badge
            val starTint = if (accent.luminance() > 0.78f) Color.Black else Color.White
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(13.dp),
                        ambientColor = accent.copy(alpha = 0.8f),
                        spotColor = accent.copy(alpha = 0.85f)
                    )
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.96f),
                                accent
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                OutlineSparkStar(color = starTint, modifier = Modifier.size(22.dp))
            }

            // Right mini status-pill glyph (dot + stacked lines)
            Row(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color(0xFF16161D))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(13.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .size(width = 28.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD4D4DE))
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 18.dp, height = 3.5.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF5C5C68))
                    )
                }
            }
        }
    }
}

@Composable
private fun OutlineSparkStar(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.46f
        val cy = h * 0.54f
        val r = minOf(w, h) * 0.36f
        val inner = r * 0.28f

        val mainStar = Path().apply {
            moveTo(cx, cy - r)
            quadraticTo(cx + inner * 0.35f, cy - inner * 0.35f, cx + r, cy)
            quadraticTo(cx + inner * 0.35f, cy + inner * 0.35f, cx, cy + r)
            quadraticTo(cx - inner * 0.35f, cy + inner * 0.35f, cx - r, cy)
            quadraticTo(cx - inner * 0.35f, cy - inner * 0.35f, cx, cy - r)
            close()
        }
        drawPath(
            path = mainStar,
            color = color,
            style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
        )

        // Small secondary spark top-right
        val sx = w * 0.78f
        val sy = h * 0.24f
        val sr = minOf(w, h) * 0.13f
        drawLine(color = color, start = Offset(sx, sy - sr), end = Offset(sx, sy + sr), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(sx - sr, sy), end = Offset(sx + sr, sy), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable
private fun WelcomeScreen(prefs: Prefs, accent: Color, onContinue: () -> Unit) {
    val scale = remember { Animatable(0.55f) }
    val rotation = remember { Animatable(-24f) }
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
    ) {
        FluixCosmicBackdrop()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        rotationZ = rotation.value
                    }
                ) {
                    FluixTopCapsuleEmblem(accent = accent)
                }
                Spacer(Modifier.height(24.dp))
                AnimatedVisibility(
                    visible = textVisible,
                    enter = fadeIn(tween(340)) + slideInVertically(tween(340)) { it / 3 }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Welcome to Fluix", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("Custom home & widgets", color = Color(0xFF9A9AA6), fontSize = 14.sp)
                        Spacer(Modifier.height(32.dp))
                        Button(
                            onClick = onContinue,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = if (accent.luminance() > 0.78f) Color.Black else Color.White
                            ),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("Continue", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingScreen(accent: Color, onDone: () -> Unit) {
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
        FluixCosmicBackdrop()
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(56.dp))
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
    stealthRequestTick: Int,
    stealthRequestedRoute: String,
    stealthUnlocked: Boolean,
    stealthAutoBiometric: Boolean,
    onSetStealthUnlocked: (Boolean) -> Unit,
    onConsumeStealthAutoBiometric: () -> Unit,
    onRequestBiometric: (onSuccess: () -> Unit, onFailureMsg: (String) -> Unit) -> Unit,
    onExitStealth: () -> Unit,
    onPrefsChanged: () -> Unit,
    onReplayWelcome: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var scriptEditMode by remember { mutableStateOf(false) }

    fun resolveStealthRoute(): SettingsRoute = when (stealthRequestedRoute) {
        "print" -> SettingsRoute.PRINT
        "stealth" -> if (stealthUnlocked) SettingsRoute.STEALTH else SettingsRoute.SCRIPT
        else -> SettingsRoute.SCRIPT
    }

    var route by remember {
        mutableStateOf(if (stealthRequestTick > 0) resolveStealthRoute() else SettingsRoute.MENU)
    }
    var isDefaultHome by remember { mutableStateOf(isDefaultLauncher(context)) }

    LaunchedEffect(stealthRequestTick) {
        if (stealthRequestTick > 0) {
            scriptEditMode = false
            route = resolveStealthRoute()
        }
    }

    fun isStealthRoute(r: SettingsRoute): Boolean =
        r == SettingsRoute.SCRIPT || r == SettingsRoute.PRINT || r == SettingsRoute.STEALTH

    BackHandler(enabled = route != SettingsRoute.MENU) {
        when (route) {
            SettingsRoute.PRINT -> {
                onConsumeStealthAutoBiometric()
                if (stealthUnlocked) route = SettingsRoute.STEALTH else {
                    onExitStealth()
                    route = SettingsRoute.MENU
                }
            }
            SettingsRoute.SCRIPT -> {
                if (scriptEditMode && stealthUnlocked) {
                    scriptEditMode = false
                    route = SettingsRoute.STEALTH
                } else {
                    onExitStealth()
                    route = SettingsRoute.MENU
                }
            }
            SettingsRoute.STEALTH -> {
                onExitStealth()
                route = SettingsRoute.MENU
            }
            else -> route = SettingsRoute.MENU
        }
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        FluixCosmicBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            // Sub-screen Back Bar (hidden on Main Menu to preserve exact clean hero aesthetic)
            AnimatedVisibility(
                visible = route != SettingsRoute.MENU,
                enter = fadeIn(fluixTween(prefs, 180)) + expandVertically(fluixTween(prefs, 200)),
                exit = fadeOut(fluixTween(prefs, 140)) + shrinkVertically(fluixTween(prefs, 160))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF16161C))
                            .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape)
                            .clickable {
                                if (isStealthRoute(route)) {
                                    scriptEditMode = false
                                    onExitStealth()
                                }
                                route = SettingsRoute.MENU
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(route.title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text(route.subtitle, color = Color(0xFF9A9AA6), fontSize = 12.sp)
                    }
                }
            }

            AnimatedContent(
                targetState = route,
                transitionSpec = {
                    val offsetSpec = fluixIntOffsetSpring(prefs)
                    val fadeSpec = fluixTween<Float>(prefs, 220)
                    if (targetState == SettingsRoute.MENU) {
                        (slideInHorizontally(offsetSpec) { -it / 3 } + fadeIn(fadeSpec) + scaleIn(initialScale = 0.96f, animationSpec = fluixFloatSpring(prefs))) togetherWith
                            (slideOutHorizontally(offsetSpec) { it / 2 } + fadeOut(fadeSpec))
                    } else {
                        (slideInHorizontally(offsetSpec) { it / 2 } + fadeIn(fadeSpec) + scaleIn(initialScale = 0.96f, animationSpec = fluixFloatSpring(prefs))) togetherWith
                            (slideOutHorizontally(offsetSpec) { -it / 3 } + fadeOut(fadeSpec))
                    }
                },
                modifier = Modifier.weight(1f),
                label = "settings_route"
            ) { activeRoute ->
                if (activeRoute == SettingsRoute.MENU) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 380.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(Modifier.height(12.dp))
                            FluixTopCapsuleEmblem(accent = accent)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Fluix",
                                color = Color.White,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.6).sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Custom home & widgets",
                                color = Color(0xFFA0A0AC),
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(26.dp))

                            // Card 1: Full-width glowing accent primary card
                            GlowingHeroMenuCard(
                                prefs = prefs,
                                accent = accent,
                                icon = Icons.Outlined.DashboardCustomize,
                                title = "Customize",
                                subtitle = "Pinning, grid & widgets",
                                onClick = { route = SettingsRoute.HOME_PINS }
                            )

                            Spacer(Modifier.height(12.dp))

                            // Card 2 & 3: 2-Column dark metallic glass bento cards
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                BentoGlassMenuCard(
                                    index = 0,
                                    prefs = prefs,
                                    icon = Icons.Outlined.Settings,
                                    title = "Settings",
                                    subtitle = "Motion & look",
                                    modifier = Modifier.weight(1f),
                                    onClick = { route = SettingsRoute.LOOK_MOTION }
                                )
                                BentoGlassMenuCard(
                                    index = 1,
                                    prefs = prefs,
                                    icon = Icons.Outlined.GridView,
                                    title = "Others",
                                    subtitle = "Backup & updates",
                                    modifier = Modifier.weight(1f),
                                    onClick = { route = SettingsRoute.OTHERS }
                                )
                            }

                            if (!isDefaultHome) {
                                Spacer(Modifier.height(12.dp))
                                LaunchRowGlassCard(
                                    index = 2,
                                    prefs = prefs,
                                    icon = Icons.Outlined.RocketLaunch,
                                    title = "Set Default Home",
                                    subtitle = "Choose Fluix as your Home app",
                                    onClick = {
                                        runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                                    }
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (activeRoute) {
                            SettingsRoute.HOME_PINS -> {
                                if (!isDefaultHome) {
                                    LauncherSetupCard(
                                        prefs = prefs,
                                        accent = accent
                                    )
                                }
                                ShortcutPinningSection(
                                    prefs = prefs,
                                    accent = accent,
                                    isDefaultHome = isDefaultHome,
                                    onPinsChanged = onPrefsChanged
                                )
                                HomeLayoutAndGesturesSection(
                                    prefs = prefs,
                                    accent = accent,
                                    onChanged = onPrefsChanged
                                )
                            }

                            SettingsRoute.LOOK_MOTION -> {
                                LookAndMotionSection(
                                    prefs = prefs,
                                    accent = accent,
                                    onAccentChanged = onPrefsChanged
                                )
                            }

                            SettingsRoute.OTHERS -> {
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

                            SettingsRoute.SCRIPT -> {
                                ScriptAuthScreen(
                                    prefs = prefs,
                                    accent = accent,
                                    initialEditMode = scriptEditMode,
                                    onRequestBiometric = onRequestBiometric,
                                    onUnlocked = {
                                        scriptEditMode = false
                                        onSetStealthUnlocked(true)
                                        route = SettingsRoute.STEALTH
                                    },
                                    onOpenPrintScreen = {
                                        scriptEditMode = false
                                        onConsumeStealthAutoBiometric()
                                        route = SettingsRoute.PRINT
                                    }
                                )
                            }

                            SettingsRoute.PRINT -> {
                                PrintSetupScreen(
                                    prefs = prefs,
                                    accent = accent,
                                    autoPrompt = stealthAutoBiometric,
                                    onRequestBiometric = onRequestBiometric,
                                    onUnlocked = {
                                        onConsumeStealthAutoBiometric()
                                        onSetStealthUnlocked(true)
                                        route = SettingsRoute.STEALTH
                                    },
                                    onOpenScriptScreen = {
                                        onConsumeStealthAutoBiometric()
                                        scriptEditMode = false
                                        route = SettingsRoute.SCRIPT
                                    }
                                )
                            }

                            SettingsRoute.STEALTH -> {
                                StealthVaultScreen(
                                    prefs = prefs,
                                    accent = accent,
                                    onLock = {
                                        onSetStealthUnlocked(false)
                                        scriptEditMode = false
                                        route = SettingsRoute.SCRIPT
                                    },
                                    onOpenScriptEdit = {
                                        scriptEditMode = true
                                        route = SettingsRoute.SCRIPT
                                    },
                                    onOpenPrintSetup = {
                                        onConsumeStealthAutoBiometric()
                                        route = SettingsRoute.PRINT
                                    },
                                    onPrivateChanged = onPrefsChanged
                                )
                            }

                            SettingsRoute.MENU -> Unit
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun GlowingHeroMenuCard(
    prefs: Prefs,
    accent: Color,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = fluixFloatSpring(prefs),
        label = "hero_scale"
    )
    val contentTint = if (accent.luminance() > 0.78f) Color.Black else Color.White

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = 24.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = accent.copy(alpha = 0.55f),
                spotColor = accent.copy(alpha = 0.65f)
            )
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.92f),
                        accent
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 220f)
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(contentTint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = contentTint, modifier = Modifier.size(21.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = contentTint, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    color = contentTint.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = contentTint.copy(alpha = 0.9f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BentoGlassMenuCard(
    index: Int,
    prefs: Prefs,
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 45L)
        visible = true
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = fluixFloatSpring(prefs),
        label = "bento_scale"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(fluixTween(prefs, 220)) + slideInVertically(fluixIntOffsetSpring(prefs)) { it / 3 },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF1A1A20), Color(0xFF0C0C10))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(22.dp))
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = Color(0xFF7D7D89),
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    color = Color(0xFF8C8C98),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LaunchRowGlassCard(
    index: Int,
    prefs: Prefs,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 45L)
        visible = true
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = fluixFloatSpring(prefs),
        label = "launch_card_scale"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(fluixTween(prefs, 220)) + slideInVertically(fluixIntOffsetSpring(prefs)) { it / 3 }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF16161C), Color(0xFF0B0B0E))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(22.dp))
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1F1F26))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        subtitle,
                        color = Color(0xFF8C8C98),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = Color(0xFF7D7D89),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun LauncherSetupCard(
    prefs: Prefs,
    accent: Color
) {
    val context = LocalContext.current
    val buttonContentTint = if (accent.luminance() > 0.78f) Color.Black else Color.White
    SectionCard("Default Home App") {
        Text(
            "Choose Fluix as your default Home app so your Home button opens the Fluix Home grid and enables shortcut & widget pinning.",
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
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = buttonContentTint),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Text("Set as default launcher", fontWeight = FontWeight.SemiBold)
        }
    }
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
