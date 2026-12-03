package com.fluix.launcher

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

sealed class UpdateState {
    data object Idle : UpdateState()
    data object Checking : UpdateState()
    data object UpToDate : UpdateState()
    data class Available(val remoteSha: String, val build: String, val apkUrl: String) : UpdateState()
    data class Downloading(val progress: Float) : UpdateState()
    data class NeedsInstallPermission(val apkFile: File) : UpdateState()
    data class ReadyToInstall(val apkFile: File) : UpdateState()
    data class Error(val message: String, val apkUrl: String? = null) : UpdateState()
}

class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirmIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirmIntent) }
                        .onFailure { Updater.reportInstallStatus("Tap Install update now to confirm installation.") }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                File(context.filesDir, "updates/Fluix-update.apk").delete()
                Updater.reportInstallStatus("Fluix updated successfully.")
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                Updater.reportInstallStatus("Installation cancelled.")
            }
            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                Updater.reportInstallStatus(
                    "Signature mismatch with installed Fluix. Uninstall current Fluix or tap Open APK in browser."
                )
            }
            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                Updater.reportInstallStatus("Not enough storage space to install update.")
            }
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    ?.takeIf { it.isNotBlank() }
                    ?: "Install failed (code $status). Try tapping Install update now again."
                Updater.reportInstallStatus(msg)
            }
        }
    }
}

object Updater {

    private val _installFeedback = MutableStateFlow<String?>(null)
    val installFeedback: StateFlow<String?> = _installFeedback

    fun reportInstallStatus(message: String?) {
        _installFeedback.value = message
    }

    suspend fun check(context: Context, prefs: Prefs): UpdateState = withContext(Dispatchers.IO) {
        runCatching {
            val repo = BuildConfig.REPO
            val ts = System.currentTimeMillis()
            val versionUrl = "https://github.com/$repo/releases/download/latest/version.json?ts=$ts"
            val jsonText = fetchText(versionUrl)
            val obj = JSONObject(jsonText)
            val remoteSha = obj.optString("sha", "")
            val remoteBuild = obj.optString("build", "?")
            val apkUrl = obj.optString("apkUrl", "").ifBlank {
                "https://github.com/$repo/releases/download/latest/Fluix.apk"
            }

            if (remoteSha.isBlank()) {
                return@runCatching UpdateState.Error("Invalid version manifest")
            }

            if (remoteSha != prefs.otaSha) {
                val bundleUrl = "https://github.com/$repo/releases/download/latest/fluix-web-bundle.zip?ts=$ts"
                runCatching {
                    downloadAndUnpackOta(context, bundleUrl)
                    prefs.otaSha = remoteSha
                }
            }

            if (remoteSha == BuildConfig.COMMIT_SHA) {
                val stale = File(context.filesDir, "updates/Fluix-update.apk")
                if (stale.exists()) stale.delete()
                UpdateState.UpToDate
            } else {
                UpdateState.Available(remoteSha, remoteBuild, apkUrl)
            }
        }.getOrElse { err ->
            UpdateState.Error(err.message ?: "Update check failed")
        }
    }

    suspend fun downloadApkInApp(
        context: Context,
        apkUrl: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            _installFeedback.value = null
            val dir = File(context.filesDir, "updates")
            if (!dir.exists()) dir.mkdirs()
            val tmpFile = File(dir, "Fluix-update.tmp")
            val outFile = File(dir, "Fluix-update.apk")
            if (tmpFile.exists()) tmpFile.delete()

            val separator = if ('?' in apkUrl) "&" else "?"
            val conn = openConnectionFollowingRedirects(
                urlString = "${apkUrl}${separator}ts=${System.currentTimeMillis()}",
                connectTimeoutMs = 15_000,
                readTimeoutMs = 30_000
            )
            try {
                val total = conn.contentLengthLong
                var downloaded = 0L
                val buf = ByteArray(16 * 1024)
                var lastEmitMs = 0L

                BufferedInputStream(conn.inputStream).use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 75L) {
                                lastEmitMs = now
                                val p = if (total > 0L) {
                                    (downloaded.toFloat() / total.toFloat()).coerceIn(0.02f, 0.99f)
                                } else {
                                    0.5f
                                }
                                withContext(Dispatchers.Main) { onProgress(p) }
                            }
                        }
                        output.flush()
                    }
                }
            } finally {
                conn.disconnect()
            }

            if (!isValidApkFile(tmpFile)) {
                tmpFile.delete()
                throw IOException("Downloaded file is not a valid APK package")
            }

            withContext(Dispatchers.Main) { onProgress(1f) }
            if (outFile.exists()) outFile.delete()
            if (!tmpFile.renameTo(outFile)) {
                tmpFile.copyTo(outFile, overwrite = true)
                tmpFile.delete()
            }
            outFile
        }
    }

    fun launchInAppInstaller(context: Context, apkFile: File): Boolean {
        _installFeedback.value = null
        if (!apkFile.exists() || !isValidApkFile(apkFile)) {
            _installFeedback.value = "Downloaded APK is missing or incomplete. Please check updates again."
            return false
        }

        // Primary: Android PackageInstaller session (most reliable on Android 10–15+)
        val sessionOk = runCatching {
            installViaPackageInstallerSession(context, apkFile)
            true
        }.getOrDefault(false)
        if (sessionOk) return true

        // Fallback 1: Standard FileProvider ACTION_VIEW package installer
        val viewOk = runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val fallback = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
            true
        }.getOrDefault(false)
        if (viewOk) return true

        // Fallback 2: Legacy ACTION_INSTALL_PACKAGE
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            @Suppress("DEPRECATION")
            val legacy = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                data = uri
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            }
            context.startActivity(legacy)
            true
        }.getOrDefault(false)
    }

    private fun installViaPackageInstallerSession(context: Context, apkFile: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        val session = installer.openSession(sessionId)
        try {
            FileInputStream(apkFile).use { input ->
                session.openWrite("fluix_update.apk", 0L, apkFile.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val callbackIntent = Intent(context, UpdateInstallReceiver::class.java)
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pending = PendingIntent.getBroadcast(
                context,
                sessionId,
                callbackIntent,
                pendingFlags
            )
            session.commit(pending.intentSender)
        } catch (t: Throwable) {
            runCatching { session.abandon() }
            throw t
        } finally {
            runCatching { session.close() }
        }
    }

    fun openApkInBrowser(context: Context, apkUrl: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun canInstallInApp(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun openUnknownSourcesPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    private fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < 100_000L) return false
        return runCatching {
            FileInputStream(file).use { input ->
                val header = ByteArray(4)
                if (input.read(header) != 4) return@use false
                header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        }.getOrDefault(false)
    }

    private fun openConnectionFollowingRedirects(
        urlString: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): HttpURLConnection {
        var currentUrl = URL(urlString)
        repeat(7) {
            val conn = (currentUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "Fluix-Updater/${BuildConfig.BUILD}")
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect without Location header (HTTP $code)")
                }
                currentUrl = URL(currentUrl, location)
            } else if (code in 200..299) {
                return conn
            } else {
                conn.disconnect()
                throw IOException("Server returned HTTP $code")
            }
        }
        throw IOException("Too many redirects while contacting update server")
    }

    private fun fetchText(urlString: String): String {
        val conn = openConnectionFollowingRedirects(urlString, 10_000, 10_000)
        return try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadAndUnpackOta(context: Context, bundleUrl: String) {
        val tmpDir = File(context.filesDir, "web_ota_tmp")
        val finalDir = File(context.filesDir, "web_ota")
        if (tmpDir.exists()) tmpDir.deleteRecursively()
        tmpDir.mkdirs()

        val conn = openConnectionFollowingRedirects(bundleUrl, 10_000, 15_000)
        try {
            val canonicalTmp = tmpDir.canonicalPath + File.separator
            ZipInputStream(BufferedInputStream(conn.inputStream)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val outFile = File(tmpDir, entry.name)
                    if (!outFile.canonicalPath.startsWith(canonicalTmp)) {
                        throw SecurityException("Blocked zip-slip path: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { out -> zip.copyTo(out) }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } finally {
            conn.disconnect()
        }

        if (finalDir.exists()) finalDir.deleteRecursively()
        tmpDir.renameTo(finalDir)
    }
}

@Composable
fun UpdateSection(prefs: Prefs, accent: Color) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var manualCheck by remember { mutableStateOf(false) }
    val installFeedback by Updater.installFeedback.collectAsState()
    val accentBtnTint = if (accent.luminance() > 0.78f) Color.Black else Color.White

    LaunchedEffect(Unit) {
        delay(900)
        state = UpdateState.Checking
        val res = Updater.check(context, prefs)
        state = if (res is UpdateState.Error && !manualCheck) UpdateState.Idle else res
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val pending = state as? UpdateState.NeedsInstallPermission
                if (pending != null && Updater.canInstallInApp(context)) {
                    state = UpdateState.ReadyToInstall(pending.apkFile)
                    Updater.launchInAppInstaller(context, pending.apkFile)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Surface(
        color = Color(0xFF141417),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("In-App Updater", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Build ${BuildConfig.BUILD} · ${BuildConfig.COMMIT_SHA.take(7)}",
                color = Color(0xFF9A9AA6),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(12.dp))

            AnimatedContent(
                targetState = state,
                transitionSpec = { fadeIn(fluixTween(prefs)) togetherWith fadeOut(fluixTween(prefs, 160)) },
                label = "update_state"
            ) { s ->
                when (s) {
                    UpdateState.Idle ->
                        Text("Updates apply directly inside Fluix without leaving the app.", color = Color(0xFF9A9AA6), fontSize = 13.sp)
                    UpdateState.Checking ->
                        Text("Checking GitHub releases...", color = Color(0xFFD4D4DC), fontSize = 13.sp)
                    UpdateState.UpToDate ->
                        Text("Up to date · Latest build installed", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    is UpdateState.Available ->
                        Text("Update #${s.build} ready (${s.remoteSha.take(7)})", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    is UpdateState.Downloading ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Downloading update in Fluix (${(s.progress * 100).toInt()}%)...", color = accent, fontSize = 13.sp)
                            LinearProgressIndicator(
                                progress = { s.progress },
                                color = accent,
                                trackColor = Color(0xFF262630),
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp))
                            )
                        }
                    is UpdateState.NeedsInstallPermission ->
                        Text("Allow Fluix to install updates once, then tap Install.", color = Color(0xFFFBBF24), fontSize = 13.sp)
                    is UpdateState.ReadyToInstall ->
                        Text("Update downloaded! Tap Install to apply inside Fluix.", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    is UpdateState.Error ->
                        Text(s.message, color = Color(0xFFEF4444), fontSize = 13.sp)
                }
            }

            if (!installFeedback.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    installFeedback.orEmpty(),
                    color = Color(0xFFFBBF24),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = state !is UpdateState.Checking && state !is UpdateState.Downloading,
                    onClick = {
                        manualCheck = true
                        Updater.reportInstallStatus(null)
                        scope.launch {
                            state = UpdateState.Checking
                            state = Updater.check(context, prefs)
                        }
                    }
                ) {
                    Text("Check for updates", color = Color.White)
                }

                OutlinedButton(onClick = {
                    context.startActivity(Intent(context, WebActivity::class.java))
                }) {
                    Text("What's New", color = Color.White)
                }
            }

            val avail = state as? UpdateState.Available
            AnimatedVisibility(
                visible = avail != null,
                enter = fadeIn(fluixTween(prefs)) + expandVertically(fluixTween(prefs)),
                exit = fadeOut(fluixTween(prefs, 160)) + shrinkVertically(fluixTween(prefs, 160))
            ) {
                if (avail != null) {
                    Column {
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    state = UpdateState.Downloading(0.05f)
                                    val res = Updater.downloadApkInApp(context, avail.apkUrl) { p ->
                                        state = UpdateState.Downloading(p)
                                    }
                                    res.onSuccess { file ->
                                        if (Updater.canInstallInApp(context)) {
                                            state = UpdateState.ReadyToInstall(file)
                                            Updater.launchInAppInstaller(context, file)
                                        } else {
                                            state = UpdateState.NeedsInstallPermission(file)
                                            Updater.openUnknownSourcesPermission(context)
                                        }
                                    }.onFailure { err ->
                                        state = UpdateState.Error(err.message ?: "In-app download failed", avail.apkUrl)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = accentBtnTint),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Update inside Fluix", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            val needsPerm = state as? UpdateState.NeedsInstallPermission
            AnimatedVisibility(
                visible = needsPerm != null,
                enter = fadeIn(fluixTween(prefs)) + expandVertically(fluixTween(prefs)),
                exit = fadeOut(fluixTween(prefs, 160)) + shrinkVertically(fluixTween(prefs, 160))
            ) {
                if (needsPerm != null) {
                    Column {
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { Updater.openUnknownSourcesPermission(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = accentBtnTint),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Allow Fluix to install updates", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            val ready = state as? UpdateState.ReadyToInstall
            AnimatedVisibility(
                visible = ready != null,
                enter = fadeIn(fluixTween(prefs)) + expandVertically(fluixTween(prefs)),
                exit = fadeOut(fluixTween(prefs, 160)) + shrinkVertically(fluixTween(prefs, 160))
            ) {
                if (ready != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { Updater.launchInAppInstaller(context, ready.apkFile) },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = accentBtnTint),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Install update now", fontWeight = FontWeight.SemiBold)
                        }
                        if (!installFeedback.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = {
                                    Updater.openApkInBrowser(
                                        context,
                                        "https://github.com/${BuildConfig.REPO}/releases/download/latest/Fluix.apk"
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Open APK link in browser", color = Color.White)
                            }
                        }
                    }
                }
            }

            val errState = state as? UpdateState.Error
            if (errState?.apkUrl != null) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { Updater.openApkInBrowser(context, errState.apkUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open APK link in browser", color = Color.White)
                }
            }
        }
    }
}
