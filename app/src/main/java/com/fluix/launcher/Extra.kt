package com.fluix.launcher

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private data class AccentSwatch(
    val name: String,
    val hue: Float,
    val sat: Float,
    val color: Color
)

private val ACCENT_SWATCHES = listOf(
    AccentSwatch("Mono", 210f, 0f, Color.White),
    AccentSwatch("Cobalt", 218f, 0.85f, Color(0xFF3B82F6)),
    AccentSwatch("Emerald", 156f, 0.78f, Color(0xFF10B981)),
    AccentSwatch("Violet", 262f, 0.80f, Color(0xFF8B5CF6)),
    AccentSwatch("Amber", 38f, 0.90f, Color(0xFFF59E0B)),
    AccentSwatch("Rose", 346f, 0.82f, Color(0xFFF43F5E))
)

fun fluixDurationMs(prefs: Prefs, baseMs: Int = 300): Int {
    if (prefs.lightweightMode || prefs.animStyle == AnimStyle.SHARP) return 105
    val styleBase = when (prefs.animStyle) {
        AnimStyle.SOFT -> (baseMs * 1.55f).toInt()
        AnimStyle.BOUNCE -> (baseMs * 1.45f).toInt()
        else -> (baseMs * 1.15f).toInt()
    }
    return (styleBase * prefs.animIntensity).toInt().coerceIn(85, 1100)
}

fun fluixEasing(prefs: Prefs): Easing {
    if (prefs.lightweightMode || prefs.animStyle == AnimStyle.SHARP) {
        return CubicBezierEasing(0.2f, 0f, 0f, 1f)
    }
    return when (prefs.animStyle) {
        AnimStyle.SOFT -> CubicBezierEasing(0.18f, 1f, 0.32f, 1f)
        AnimStyle.BOUNCE -> CubicBezierEasing(0.34f, 1.42f, 0.64f, 1f)
        else -> CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    }
}

fun <T> fluixTween(prefs: Prefs, baseMs: Int = 300): TweenSpec<T> =
    tween(durationMillis = fluixDurationMs(prefs, baseMs), easing = fluixEasing(prefs))

fun fluixFloatSpring(prefs: Prefs): SpringSpec<Float> {
    if (prefs.lightweightMode || prefs.animStyle == AnimStyle.SHARP) {
        return spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    }
    val damping = when (prefs.animStyle) {
        AnimStyle.BOUNCE -> 0.48f
        AnimStyle.SOFT -> 0.94f
        else -> 0.76f
    }
    val baseStiff = when (prefs.animStyle) {
        AnimStyle.SOFT -> 220f
        AnimStyle.BOUNCE -> 320f
        else -> 400f
    }
    val stiffness = (baseStiff / prefs.animIntensity).coerceIn(90f, 1600f)
    return spring(dampingRatio = damping, stiffness = stiffness)
}

fun fluixIntOffsetSpring(prefs: Prefs): SpringSpec<IntOffset> {
    if (prefs.lightweightMode || prefs.animStyle == AnimStyle.SHARP) {
        return spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    }
    val damping = when (prefs.animStyle) {
        AnimStyle.BOUNCE -> 0.52f
        AnimStyle.SOFT -> 0.94f
        else -> 0.80f
    }
    val baseStiff = when (prefs.animStyle) {
        AnimStyle.SOFT -> 240f
        AnimStyle.BOUNCE -> 340f
        else -> 420f
    }
    val stiffness = (baseStiff / prefs.animIntensity).coerceIn(100f, 1600f)
    return spring(dampingRatio = damping, stiffness = stiffness)
}

fun fluixDpSpring(prefs: Prefs): SpringSpec<Dp> {
    if (prefs.lightweightMode || prefs.animStyle == AnimStyle.SHARP) {
        return spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    }
    val damping = when (prefs.animStyle) {
        AnimStyle.BOUNCE -> 0.56f
        AnimStyle.SOFT -> 0.94f
        else -> 0.78f
    }
    val baseStiff = when (prefs.animStyle) {
        AnimStyle.SOFT -> 240f
        AnimStyle.BOUNCE -> 340f
        else -> 420f
    }
    val stiffness = (baseStiff / prefs.animIntensity).coerceIn(100f, 1600f)
    return spring(dampingRatio = damping, stiffness = stiffness)
}

@Composable
fun ShortcutPinningSection(
    prefs: Prefs,
    accent: Color,
    isDefaultHome: Boolean,
    onPinsChanged: () -> Unit
) {
    val context = LocalContext.current
    var pinningEnabled by remember { mutableStateOf(prefs.shortcutPinningEnabled) }

    val shortcutSupported = remember(isDefaultHome) {
        runCatching {
            val sm = context.getSystemService(ShortcutManager::class.java)
            sm?.isRequestPinShortcutSupported == true
        }.getOrDefault(false)
    }
    val widgetSupported = remember(isDefaultHome) {
        runCatching {
            AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
        }.getOrDefault(false)
    }

    SectionCard("Shortcut & Icon Pinning") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Allow pinning to Home", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    "Accept shortcuts & widgets at their requested size",
                    color = Color(0xFF9A9AA6),
                    fontSize = 12.sp
                )
            }
            Switch(
                checked = pinningEnabled,
                onCheckedChange = {
                    pinningEnabled = it
                    prefs.shortcutPinningEnabled = it
                    onPinsChanged()
                }
            )
        }

        Spacer(Modifier.height(10.dp))
        Surface(
            color = Color(0xFF1A1A20),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (isDefaultHome) {
                        "System status: Shortcuts ${if (shortcutSupported) "Ready" else "Pending"} · Widgets ${if (widgetSupported) "Ready" else "Pending"}"
                    } else {
                        "Set Fluix as your default Home app so Android routes external pin requests to Fluix."
                    },
                    color = if (isDefaultHome && (shortcutSupported || widgetSupported)) accent else Color(0xFF9A9AA6),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Text(
                    "New apps, shortcuts, and widgets fill the top-leftmost open spot on your ${prefs.homeCols}×${prefs.homeRows} Home grid.",
                    color = Color(0xFF9A9AA6),
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

const val EXTRA_DECIPHER_AUTH = "com.fluix.launcher.DECIPHER_AUTH"
const val EXTRA_DECIPHER_PRINT = "com.fluix.launcher.DECIPHER_PRINT"
const val EXTRA_DECIPHER_UNLOCKED = "com.fluix.launcher.DECIPHER_UNLOCKED"
private const val STEALTH_SCRIPT_KEY = "stealth_script"
private const val DECIPHER_CHANNEL_ID = "fluix_stealth_channel"
private const val DECIPHER_NOTIF_ID = 7042

class StealthInputReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val remoteInput = RemoteInput.getResultsFromIntent(intent) ?: return
        val entered = remoteInput.getCharSequence(STEALTH_SCRIPT_KEY)?.toString().orEmpty()
        val prefs = Prefs(context)
        if (prefs.hasPrivatePasscode() && prefs.verifyPrivatePasscode(entered)) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(DECIPHER_NOTIF_ID)
            val openVault = Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_DECIPHER_AUTH, true)
                putExtra(EXTRA_DECIPHER_UNLOCKED, true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            context.startActivity(openVault)
        } else {
            sendDecipherNotification(context, statusHint = "Incorrect script — try again or tap for Print")
        }
    }
}

fun sendDecipherNotification(context: Context, statusHint: String = "Script · Print"): Boolean {
    return runCatching {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            DECIPHER_CHANNEL_ID,
            "Stealth",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Stealth verification prompt"
        }
        nm.createNotificationChannel(channel)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_DECIPHER_AUTH, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val tapPi = PendingIntent.getActivity(
            context,
            DECIPHER_NOTIF_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val printIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_DECIPHER_AUTH, true)
            putExtra(EXTRA_DECIPHER_PRINT, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val printPi = PendingIntent.getActivity(
            context,
            DECIPHER_NOTIF_ID + 1,
            printIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val replyIntent = Intent(context, StealthInputReceiver::class.java)
        val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPi = PendingIntent.getBroadcast(
            context,
            DECIPHER_NOTIF_ID + 2,
            replyIntent,
            replyFlags
        )

        val remoteInput = RemoteInput.Builder(STEALTH_SCRIPT_KEY)
            .setLabel("Script")
            .build()

        val scriptAction = Notification.Action.Builder(null as Icon?, "Script", replyPi)
            .addRemoteInput(remoteInput)
            .build()

        val printAction = Notification.Action.Builder(null as Icon?, "Print", printPi)
            .build()

        val notif = Notification.Builder(context, DECIPHER_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Stealth")
            .setContentText(statusHint)
            .setAutoCancel(true)
            .setContentIntent(tapPi)
            .addAction(scriptAction)
            .addAction(printAction)
            .build()

        nm.notify(DECIPHER_NOTIF_ID, notif)
        true
    }.getOrDefault(false)
}

@Composable
fun PrivateAppsSection(
    prefs: Prefs,
    accent: Color,
    decipherTriggerTick: Int = 0,
    decipherForceUnlock: Boolean = false,
    decipherAutoPrint: Boolean = false,
    onRequestBiometric: (onSuccess: () -> Unit, onFailureMsg: (String) -> Unit) -> Unit = { _, _ -> },
    onPrivateChanged: () -> Unit
) {
    val context = LocalContext.current
    var privateSet by remember { mutableStateOf(prefs.privatePackages()) }
    var unlocked by remember { mutableStateOf(decipherForceUnlock) }
    var hasPasscode by remember { mutableStateOf(prefs.hasPrivatePasscode()) }
    var biometricEnabled by remember { mutableStateOf(prefs.privateBiometricEnabled) }
    var passcodeInput by remember { mutableStateOf("") }
    var confirmInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var changingPassword by remember { mutableStateOf(false) }
    var showAddApps by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }
    var installedApps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    val btnContentTint = if (accent.luminance() > 0.78f) Color.Black else Color.White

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

    fun triggerDecipher() {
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

    LaunchedEffect(decipherTriggerTick, decipherForceUnlock, decipherAutoPrint) {
        if (decipherForceUnlock) {
            unlocked = true
            passcodeInput = ""
            errorMsg = ""
        } else if (decipherTriggerTick > 0 && decipherAutoPrint && !unlocked && biometricEnabled) {
            onRequestBiometric(
                {
                    unlocked = true
                    passcodeInput = ""
                    errorMsg = ""
                },
                { msg ->
                    if (msg.isNotBlank()) Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    LaunchedEffect(unlocked) {
        if (unlocked && installedApps.isEmpty()) {
            installedApps = loadInstalledApps(context)
        }
    }

    SectionCard("Stealth") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    if (unlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        if (unlocked) "Stealth unlocked (${privateSet.size} apps)" else "Stealth locked",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "Accessible only through Decipher",
                        color = Color(0xFF9A9AA6),
                        fontSize = 11.sp
                    )
                }
            }
            if (unlocked) {
                Text(
                    "Lock",
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF22222B))
                        .clickable {
                            unlocked = false
                            passcodeInput = ""
                            changingPassword = false
                            showAddApps = false
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (!hasPasscode || changingPassword) {
            Surface(
                color = Color(0xFF1A1A22),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (changingPassword) "Change Private Password" else "Create Private Space Password",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    PasscodeField(
                        value = passcodeInput,
                        onValueChange = {
                            passcodeInput = it
                            errorMsg = ""
                        },
                        placeholder = "Enter password (min 4 chars)",
                        showPassword = showPassword,
                        onToggleShow = { showPassword = !showPassword },
                        accent = accent
                    )
                    PasscodeField(
                        value = confirmInput,
                        onValueChange = {
                            confirmInput = it
                            errorMsg = ""
                        },
                        placeholder = "Confirm password",
                        showPassword = showPassword,
                        onToggleShow = { showPassword = !showPassword },
                        accent = accent
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Allow Fingerprint / Device PIN", color = Color.White, fontSize = 13.sp)
                        Switch(
                            checked = biometricEnabled,
                            onCheckedChange = {
                                biometricEnabled = it
                                prefs.privateBiometricEnabled = it
                            }
                        )
                    }
                    if (errorMsg.isNotBlank()) {
                        Text(errorMsg, color = Color(0xFFF87171), fontSize = 12.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (changingPassword) {
                            OutlinedButton(
                                onClick = {
                                    changingPassword = false
                                    passcodeInput = ""
                                    confirmInput = ""
                                    errorMsg = ""
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel", color = Color.White)
                            }
                        }
                        Button(
                            onClick = {
                                val p = passcodeInput.trim()
                                val c = confirmInput.trim()
                                when {
                                    p.length < 4 -> errorMsg = "Use at least 4 characters"
                                    p != c -> errorMsg = "Passwords do not match"
                                    else -> {
                                        prefs.setPrivatePasscode(p)
                                        hasPasscode = true
                                        unlocked = true
                                        changingPassword = false
                                        passcodeInput = ""
                                        confirmInput = ""
                                        errorMsg = ""
                                        Toast.makeText(context, "Private password saved", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = btnContentTint),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Text("Save & Unlock", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else if (!unlocked) {
            Surface(
                color = Color(0xFF14141A),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Stealth",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left: Script (Vault password underline field)
                        Column(
                            modifier = Modifier.weight(1.45f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Script",
                                color = Color(0xFFA0A0AC),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.height(10.dp))
                            BasicTextField(
                                value = passcodeInput,
                                onValueChange = { next ->
                                    passcodeInput = next
                                    errorMsg = ""
                                    if (prefs.verifyPrivatePasscode(next)) {
                                        unlocked = true
                                        passcodeInput = ""
                                    }
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(accent),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (prefs.verifyPrivatePasscode(passcodeInput)) {
                                            unlocked = true
                                            passcodeInput = ""
                                            errorMsg = ""
                                        } else {
                                            errorMsg = "Incorrect script"
                                        }
                                    }
                                ),
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.5.dp)
                                    .background(
                                        if (passcodeInput.isNotEmpty()) accent else Color.White.copy(alpha = 0.45f)
                                    )
                            )
                        }

                        // Right: Print (Fingerprint circle "O")
                        Column(
                            modifier = Modifier.weight(0.75f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Print",
                                color = Color(0xFFA0A0AC),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = 2.dp,
                                        color = if (biometricEnabled) Color.White else Color.White.copy(alpha = 0.35f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        if (biometricEnabled) {
                                            onRequestBiometric(
                                                {
                                                    unlocked = true
                                                    passcodeInput = ""
                                                    errorMsg = ""
                                                },
                                                { msg ->
                                                    if (msg.isNotBlank()) Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                }
                                            )
                                        } else {
                                            errorMsg = "Enable Print unlock after entering Script"
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Fingerprint,
                                    contentDescription = "Print",
                                    tint = if (biometricEnabled) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.25f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (errorMsg.isNotBlank()) {
                        Text(
                            errorMsg,
                            color = Color(0xFFF87171),
                            fontSize = 12.sp,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }

                    Button(
                        onClick = { triggerDecipher() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF262631), contentColor = Color.White),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Decipher", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = unlocked && !changingPassword,
            enter = fadeIn(fluixTween(prefs)) + expandVertically(fluixTween(prefs)),
            exit = fadeOut(fluixTween(prefs, 160)) + shrinkVertically(fluixTween(prefs, 160))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { triggerDecipher() },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Decipher", color = Color.White, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            changingPassword = true
                            passcodeInput = ""
                            confirmInput = ""
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Password", color = Color.White, fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1B1B22))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Fingerprint / Device PIN unlock", color = Color.White, fontSize = 13.sp)
                    Switch(
                        checked = biometricEnabled,
                        onCheckedChange = {
                            biometricEnabled = it
                            prefs.privateBiometricEnabled = it
                        }
                    )
                }

                val privateEntries = remember(installedApps, privateSet) {
                    installedApps.filter { it.packageName in privateSet }
                }

                if (privateSet.isEmpty()) {
                    Surface(
                        color = Color(0xFF1A1A20),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "No apps in Stealth yet. Tap below to add apps.",
                            color = Color(0xFF9A9AA6),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    privateEntries.forEach { app ->
                        val img = remember(app.icon) { app.icon.asImageBitmap() }
                        Surface(
                            color = Color(0xFF1B1B22),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .clickable { launchApp(context, prefs, app) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    bitmap = img,
                                    contentDescription = app.label,
                                    modifier = Modifier.size(34.dp).clip(shapeForIcon(prefs.iconShape))
                                )
                                Text(app.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { launchApp(context, prefs, app) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = "Open", tint = accent, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        prefs.togglePrivate(app.packageName)
                                        privateSet = prefs.privatePackages()
                                        onPrivateChanged()
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Unhide", tint = Color(0xFF9A9AA6), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showAddApps = !showAddApps },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(if (showAddApps) "Done picking apps" else "Add app to Stealth", color = Color.White, fontSize = 12.sp)
                }

                AnimatedVisibility(
                    visible = showAddApps,
                    enter = fadeIn(fluixTween(prefs)) + expandVertically(fluixTween(prefs)),
                    exit = fadeOut(fluixTween(prefs, 160)) + shrinkVertically(fluixTween(prefs, 160))
                ) {
                    val candidates = remember(installedApps, privateSet) {
                        installedApps.filter { it.packageName !in privateSet && it.packageName != context.packageName }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        candidates.forEach { app ->
                            val img = remember(app.icon) { app.icon.asImageBitmap() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF18181F))
                                    .clickable {
                                        prefs.togglePrivate(app.packageName)
                                        privateSet = prefs.privatePackages()
                                        onPrivateChanged()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    bitmap = img,
                                    contentDescription = app.label,
                                    modifier = Modifier.size(30.dp).clip(shapeForIcon(prefs.iconShape))
                                )
                                Text(app.label, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Icon(Icons.Default.Lock, contentDescription = "Hide", tint = accent, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }

                if (privateSet.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            prefs.clearPrivate()
                            privateSet = emptySet()
                            onPrivateChanged()
                            Toast.makeText(context, "All Stealth apps restored to drawer", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Restore all from Stealth", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun PasscodeField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    showPassword: Boolean,
    onToggleShow: () -> Unit,
    accent: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF24242E))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(placeholder, color = Color(0xFF9A9AA6), fontSize = 13.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        IconButton(onClick = onToggleShow, modifier = Modifier.size(24.dp)) {
            Icon(
                if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = null,
                tint = Color(0xFF9A9AA6),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeLayoutAndGesturesSection(
    prefs: Prefs,
    accent: Color,
    onChanged: () -> Unit
) {
    val context = LocalContext.current
    var cols by remember { mutableIntStateOf(prefs.homeCols) }
    var rows by remember { mutableIntStateOf(prefs.homeRows) }
    var appSize by remember { mutableIntStateOf(prefs.appSizePercent) }
    var dock by remember { mutableStateOf(prefs.dockEnabled) }
    var invisibleDock by remember { mutableStateOf(prefs.invisibleDock) }
    var badges by remember { mutableStateOf(prefs.notificationBadgesEnabled) }
    var contacts by remember { mutableStateOf(prefs.contactsSearchEnabled) }
    var swipeDown by remember { mutableStateOf(prefs.swipeDownAction) }
    var grouping by remember { mutableStateOf(prefs.drawerGrouping) }
    val listenerEnabled = remember { NotificationBadgeStore.isListenerEnabled(context) }

    val chipActiveText = if (accent.luminance() > 0.78f) Color.Black else Color.White

    SectionCard("Home Grid & Dock") {
        Text("Grid Columns ($cols)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(4, 5, 6).forEach { value ->
                val active = cols == value
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) accent else Color(0xFF1E1E24))
                        .clickable {
                            cols = value
                            prefs.homeCols = value
                            onChanged()
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("$value cols", color = if (active) chipActiveText else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Grid Rows ($rows)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 6, 7).forEach { value ->
                val active = rows == value
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) accent else Color(0xFF1E1E24))
                        .clickable {
                            rows = value
                            prefs.homeRows = value
                            onChanged()
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("$value rows", color = if (active) chipActiveText else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("App Size", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${appSize}%", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                if (appSize != 100) {
                    Text(
                        "Reset",
                        color = Color(0xFFD4D4DC),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1E1E24))
                            .clickable {
                                appSize = 100
                                prefs.appSizePercent = 100
                                onChanged()
                            }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
        Slider(
            value = appSize.toFloat(),
            onValueChange = { next ->
                val snapped = kotlin.math.round(next).toInt().coerceIn(85, 200)
                appSize = snapped
                prefs.appSizePercent = snapped
                onChanged()
            },
            valueRange = 85f..200f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("85% · Smaller", color = Color(0xFF9A9AA6), fontSize = 10.sp)
            Text("200% · Bigger", color = Color(0xFF9A9AA6), fontSize = 10.sp)
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Bottom Dock", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text("Always symmetrical bottom bar across Home pages", color = Color(0xFF9A9AA6), fontSize = 12.sp)
            }
            Switch(checked = dock, onCheckedChange = {
                dock = it
                prefs.dockEnabled = it
                onChanged()
            })
        }

        if (dock) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Invisible Dock", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Hide dock outline and background completely", color = Color(0xFF9A9AA6), fontSize = 12.sp)
                }
                Switch(checked = invisibleDock, onCheckedChange = {
                    invisibleDock = it
                    prefs.invisibleDock = it
                    onChanged()
                })
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("App Drawer Grouping", color = Color(0xFF9A9AA6), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DrawerGrouping.entries.forEach { mode ->
                val active = grouping == mode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) accent else Color(0xFF1E1E24))
                        .clickable {
                            grouping = mode
                            prefs.drawerGrouping = mode
                            onChanged()
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(mode.label, color = if (active) chipActiveText else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    SectionCard("Gestures, Badges & Search") {
        Text("Swipe down on Home screen", color = Color(0xFF9A9AA6), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SwipeDownAction.entries.forEach { action ->
                val active = swipeDown == action
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) accent else Color(0xFF1E1E24))
                        .clickable {
                            swipeDown = action
                            prefs.swipeDownAction = action
                            onChanged()
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(action.label, color = if (active) chipActiveText else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Also active: Swipe up for App Drawer, Swipe left/right across Home pages, Two-finger Pinch for Page Overview, and Long-press empty space.",
            color = Color(0xFF9A9AA6),
            fontSize = 11.sp,
            lineHeight = 16.sp
        )

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Notification dots / badges", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    if (listenerEnabled) "Listener active · live badges enabled" else "Tap below to allow notification access",
                    color = Color(0xFF9A9AA6),
                    fontSize = 12.sp
                )
            }
            Switch(checked = badges, onCheckedChange = {
                badges = it
                prefs.notificationBadgesEnabled = it
                onChanged()
            })
        }

        if (!listenerEnabled && badges) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { NotificationBadgeStore.openListenerSettings(context) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Notifications, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(8.dp))
                Text("Enable notification badge access", color = Color.White)
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Search contacts", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text("Show matching contacts in Search bar", color = Color(0xFF9A9AA6), fontSize = 12.sp)
            }
            Switch(checked = contacts, onCheckedChange = {
                contacts = it
                prefs.contactsSearchEnabled = it
                onChanged()
            })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LookAndMotionSection(
    prefs: Prefs,
    accent: Color,
    onAccentChanged: () -> Unit
) {
    var style by remember { mutableStateOf(prefs.animStyle) }
    var intensity by remember { mutableFloatStateOf(prefs.animIntensity) }
    var lightweight by remember { mutableStateOf(prefs.lightweightMode) }
    var hue by remember { mutableFloatStateOf(prefs.accentHue) }
    var sat by remember { mutableFloatStateOf(prefs.accentSaturation) }
    var alpha by remember { mutableFloatStateOf(prefs.drawerAlpha) }
    var blur by remember { mutableIntStateOf(prefs.drawerBlur) }
    var shape by remember { mutableStateOf(prefs.iconShape) }

    SectionCard("Accent & Motion") {
        Text("UI Accent Preset (app icons stay full color)", color = Color(0xFF9A9AA6), fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ACCENT_SWATCHES.forEach { sw ->
                val selected = (sw.sat == 0f && sat <= 0.02f) ||
                    (sw.sat > 0f && sat > 0.02f && kotlin.math.abs(hue - sw.hue) < 12f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable {
                        hue = sw.hue
                        sat = sw.sat
                        prefs.accentHue = sw.hue
                        prefs.accentSaturation = sw.sat
                        onAccentChanged()
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(sw.color)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = sw.name,
                                tint = if (sw.color.luminance() > 0.78f) Color.Black else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        sw.name,
                        color = if (selected) Color.White else Color(0xFF9A9AA6),
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Slider(
            value = hue,
            onValueChange = {
                hue = it
                prefs.accentHue = it
                onAccentChanged()
            },
            valueRange = 0f..360f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
        Slider(
            value = sat,
            onValueChange = {
                sat = it
                prefs.accentSaturation = it
                onAccentChanged()
            },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )

        Spacer(Modifier.height(10.dp))
        Text("Animation style", color = Color(0xFF9A9AA6), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        val chipActiveText = if (accent.luminance() > 0.78f) Color.Black else Color.White
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimStyle.entries.forEach { item ->
                val active = item == style
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.94f else if (active) 1.02f else 1f,
                    animationSpec = fluixFloatSpring(prefs),
                    label = "anim_style_scale"
                )
                val bgColor by animateColorAsState(
                    targetValue = if (active) accent else Color(0xFF1E1E24),
                    animationSpec = fluixTween(prefs, 200),
                    label = "anim_style_bg"
                )
                val txtColor by animateColorAsState(
                    targetValue = if (active) chipActiveText else Color.White,
                    animationSpec = fluixTween(prefs, 200),
                    label = "anim_style_txt"
                )

                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(RoundedCornerShape(10.dp))
                        .background(bgColor)
                        .clickable(interactionSource = interaction, indication = null) {
                            style = item
                            prefs.animStyle = item
                            onAccentChanged()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        item.label,
                        color = txtColor,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Intensity (${String.format("%.1f", intensity)}x)", color = Color.White, fontSize = 13.sp)
        Slider(
            value = intensity,
            onValueChange = {
                intensity = it
                prefs.animIntensity = it
                onAccentChanged()
            },
            valueRange = 0.3f..2.0f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )

        var previewToggle by remember { mutableStateOf(false) }
        val previewProgress by animateFloatAsState(
            targetValue = if (previewToggle) 1f else 0f,
            animationSpec = fluixFloatSpring(prefs),
            label = "motion_preview"
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF1B1B22))
                .clickable { previewToggle = !previewToggle }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Tap to test ${style.label} motion", color = Color(0xFFD4D4DC), fontSize = 12.sp)
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        val s = 0.88f + 0.32f * previewProgress
                        scaleX = s
                        scaleY = s
                        translationX = (previewProgress - 0.5f) * 16f
                    }
                    .clip(CircleShape)
                    .background(accent)
            )
        }
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Lightweight performance mode", color = Color.White, fontSize = 14.sp)
            Switch(checked = lightweight, onCheckedChange = {
                lightweight = it
                prefs.lightweightMode = it
                onAccentChanged()
            })
        }

        Spacer(Modifier.height(10.dp))
        Text("Drawer opacity (${(alpha * 100).toInt()}%)", color = Color.White, fontSize = 13.sp)
        Slider(
            value = alpha,
            onValueChange = {
                alpha = it
                prefs.drawerAlpha = it
            },
            valueRange = 0.25f..0.98f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )

        Text("Drawer blur (${blur}px · Android 12+)", color = Color.White, fontSize = 13.sp)
        Slider(
            value = blur.toFloat(),
            onValueChange = {
                blur = it.toInt()
                prefs.drawerBlur = it.toInt()
            },
            valueRange = 0f..80f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )

        Spacer(Modifier.height(8.dp))
        Text("Icon shape", color = Color(0xFF9A9AA6), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconShape.entries.forEach { item ->
                val active = item == shape
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.94f else if (active) 1.02f else 1f,
                    animationSpec = fluixFloatSpring(prefs),
                    label = "shape_scale"
                )
                val bgColor by animateColorAsState(
                    targetValue = if (active) accent else Color(0xFF1E1E24),
                    animationSpec = fluixTween(prefs, 200),
                    label = "shape_bg"
                )
                val txtColor by animateColorAsState(
                    targetValue = if (active) chipActiveText else Color.White,
                    animationSpec = fluixTween(prefs, 200),
                    label = "shape_txt"
                )

                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(RoundedCornerShape(10.dp))
                        .background(bgColor)
                        .clickable(interactionSource = interaction, indication = null) {
                            shape = item
                            prefs.iconShape = item
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        item.label,
                        color = txtColor,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun BackupSection(prefs: Prefs, onRestored: () -> Unit) {
    val context = LocalContext.current
    SectionCard("Backup & Restore") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Fluix Backup", prefs.exportJson()))
                Toast.makeText(context, "Settings copied to clipboard", Toast.LENGTH_SHORT).show()
            }) {
                Text("Copy JSON", color = Color.White)
            }
            OutlinedButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val raw = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                val ok = prefs.importJson(raw)
                Toast.makeText(
                    context,
                    if (ok) "Settings restored" else "Clipboard is not valid Fluix JSON",
                    Toast.LENGTH_SHORT
                ).show()
                if (ok) onRestored()
            }) {
                Text("Restore JSON", color = Color.White)
            }
        }
    }
}

@Composable
fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        color = Color(0xFF141418),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
