package com.fluix.launcher

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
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
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

sealed class UpdateState {
    data object Idle : UpdateState()
    data object Checking : UpdateState()
    data object UpToDate : UpdateState()
    data class Available(val remoteSha: String, val build: String, val apkUrl: String) : UpdateState()
    data class Downloading(val progress: Float, val apkUrl: String) : UpdateState()
    data class NeedsInstallPermission(val apkFile: File, val apkUrl: String) : UpdateState()
    data class ReadyToInstall(val apkFile: File, val apkUrl: String) : UpdateState()
    data class SignatureConflict(val apkFile: File, val apkUrl: String, val detail: String) : UpdateState()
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
                    // Dispatch to the foreground Activity instead of starting from a BroadcastReceiver
                    // so Android 13-15 BAL restrictions never auto-cancel the confirmation prompt.
                    if (!Updater.emitConfirmIntent(confirmIntent)) {
                        confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(confirmIntent) }
                            .onFailure { Updater.reportInstallStatus("Tap Install update now to confirm installation.") }
                    }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                Updater.clearCachedApk(context)
                Updater.reportInstallStatus("Fluix updated successfully.")
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                Updater.reportInstallStatus(
                    "System installer cancelled. Tap Install update now (uses standard installer) or Open APK link in browser."
                )
            }
            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                Updater.reportInstallStatus(
                    "Signature mismatch with installed Fluix. Uninstall current Fluix once or install via browser."
                )
            }
            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                Updater.reportInstallStatus("Not enough storage space to install update.")
            }
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    ?.takeIf { it.isNotBlank() }
                    ?: "Install failed (code $status). Try Open APK link in browser."
                Updater.reportInstallStatus(msg)
            }
        }
    }
}

object Updater {

    private val updaterScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeDownloadJob: Job? = null

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _installFeedback = MutableStateFlow<String?>(null)
    val installFeedback: StateFlow<String?> = _installFeedback.asStateFlow()

    private val _pendingConfirmIntent = MutableSharedFlow<Intent>(extraBufferCapacity = 4)
    val pendingConfirmIntent: SharedFlow<Intent> = _pendingConfirmIntent.asSharedFlow()

    fun emitConfirmIntent(intent: Intent): Boolean {
        if (_pendingConfirmIntent.subscriptionCount.value <= 0) return false
        return _pendingConfirmIntent.tryEmit(intent)
    }

    fun reportInstallStatus(message: String?) {
        _installFeedback.value = message
    }

    fun clearCachedApk(context: Context) {
        runCatching {
            File(context.filesDir, "updates/Fluix-update.apk").delete()
            File(context.filesDir, "updates/Fluix-update.tmp").delete()
            File(context.filesDir, "updates/Fluix-update.meta").delete()
        }
    }

    fun refreshStateFromCache(context: Context) {
        val current = _state.value
        if (current is UpdateState.NeedsInstallPermission && canInstallInApp(context)) {
            _state.value = UpdateState.ReadyToInstall(current.apkFile, current.apkUrl)
        }
    }

    suspend fun check(context: Context, prefs: Prefs, silentOnError: Boolean = false) {
        if (_state.value is UpdateState.Downloading) return
        _state.value = UpdateState.Checking
        val result = withContext(Dispatchers.IO) {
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
                    clearCachedApk(context)
                    return@runCatching UpdateState.UpToDate
                }

                // If we already downloaded a complete APK for this exact remote SHA (e.g., before permission grant),
                // reuse it immediately instead of cancelling or re-downloading.
                val cachedApk = File(context.filesDir, "updates/Fluix-update.apk")
                val cachedMeta = File(context.filesDir, "updates/Fluix-update.meta")
                val cachedSha = runCatching { if (cachedMeta.exists()) cachedMeta.readText().trim() else "" }.getOrDefault("")
                if (cachedSha == remoteSha && isValidApkFile(cachedApk)) {
                    val sigIssue = checkSignatureConflict(context, cachedApk)
                    if (sigIssue != null) {
                        return@runCatching UpdateState.SignatureConflict(cachedApk, apkUrl, sigIssue)
                    }
                    return@runCatching if (canInstallInApp(context)) {
                        UpdateState.ReadyToInstall(cachedApk, apkUrl)
                    } else {
                        UpdateState.NeedsInstallPermission(cachedApk, apkUrl)
                    }
                }

                UpdateState.Available(remoteSha, remoteBuild, apkUrl)
            }.getOrElse { err ->
                UpdateState.Error(err.message ?: "Update check failed")
            }
        }
        _state.value = if (result is UpdateState.Error && silentOnError) UpdateState.Idle else result
    }

    fun startDownload(context: Context, available: UpdateState.Available, onReadyToInstall: (File) -> Unit) {
        if (activeDownloadJob?.isActive == true) return
        val appContext = context.applicationContext
        _installFeedback.value = null
        _state.value = UpdateState.Downloading(0.03f, available.apkUrl)

        activeDownloadJob = updaterScope.launch {
            val res = runCatching {
                val dir = File(appContext.filesDir, "updates")
                if (!dir.exists()) dir.mkdirs()
                val tmpFile = File(dir, "Fluix-update.tmp")
                val outFile = File(dir, "Fluix-update.apk")
                val metaFile = File(dir, "Fluix-update.meta")
                if (tmpFile.exists()) tmpFile.delete()

                val separator = if ('?' in available.apkUrl) "&" else "?"
                val conn = openConnectionFollowingRedirects(
                    urlString = "${available.apkUrl}${separator}ts=${System.currentTimeMillis()}",
                    connectTimeoutMs = 15_000,
                    readTimeoutMs = 45_000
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
                                if (now - lastEmitMs >= 80L) {
                                    lastEmitMs = now
                                    val p = if (total > 0L) {
                                        (downloaded.toFloat() / total.toFloat()).coerceIn(0.03f, 0.99f)
                                    } else {
                                        0.5f
                                    }
                                    _state.value = UpdateState.Downloading(p, available.apkUrl)
                                }
                            }
                            output.flush()
                        }
                    }

                    if (total > 0L && downloaded != total) {
                        tmpFile.delete()
                        throw IOException("Incomplete download ($downloaded / $total bytes). Tap Check for updates and retry.")
                    }
                } finally {
                    conn.disconnect()
                }

                if (!isValidApkFile(tmpFile)) {
                    tmpFile.delete()
                    throw IOException("Downloaded file is corrupt or not a valid APK.")
                }

                if (outFile.exists()) outFile.delete()
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true)
                    tmpFile.delete()
                }
                runCatching { metaFile.writeText(available.remoteSha) }
                outFile
            }

            withContext(Dispatchers.Main) {
                res.onSuccess { file ->
                    val sigIssue = checkSignatureConflict(appContext, file)
                    if (sigIssue != null) {
                        _state.value = UpdateState.SignatureConflict(file, available.apkUrl, sigIssue)
                        return@onSuccess
                    }
                    if (canInstallInApp(appContext)) {
                        _state.value = UpdateState.ReadyToInstall(file, available.apkUrl)
                        onReadyToInstall(file)
                    } else {
                        _state.value = UpdateState.NeedsInstallPermission(file, available.apkUrl)
                    }
                }.onFailure { err ->
                    _state.value = UpdateState.Error(
                        err.message ?: "In-app download failed",
                        available.apkUrl
                    )
                }
            }
        }
    }

    fun buildStandardInstallIntent(context: Context, apkFile: File): Intent? {
        if (!apkFile.exists() || !isValidApkFile(apkFile)) {
            _installFeedback.value = "Downloaded APK is missing or incomplete. Please check updates again."
            return null
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                // Also grant via ClipData for strict OEM package installers (ColorOS / MIUI / Android 14+)
                clipData = android.content.ClipData.newRawUri("Fluix.apk", uri)
            }
        }.getOrNull()
    }

    fun launchSessionInstaller(context: Context, apkFile: File): Boolean {
        _installFeedback.value = null
        if (!apkFile.exists() || !isValidApkFile(apkFile)) {
            _installFeedback.value = "Downloaded APK is missing or incomplete. Please check updates again."
            return false
        }
        return runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(apkFile.length())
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
            true
        }.getOrElse { err ->
            _installFeedback.value = err.message ?: "Session installer failed."
            false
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

    fun buildUnknownSourcesIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        )
    }

    private fun checkSignatureConflict(context: Context, apkFile: File): String? {
        return runCatching {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            @Suppress("DEPRECATION")
            val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
                ?: return@runCatching "Could not read APK package metadata."
            if (archiveInfo.packageName != context.packageName) {
                return@runCatching "APK package (${archiveInfo.packageName}) does not match ${context.packageName}."
            }
            @Suppress("DEPRECATION")
            val installedInfo = pm.getPackageInfo(context.packageName, flags)

            val installedSigs = extractCertBytes(installedInfo)
            val archiveSigs = extractCertBytes(archiveInfo)
            if (installedSigs.isNotEmpty() && archiveSigs.isNotEmpty()) {
                val sharesCert = installedSigs.any { inst -> archiveSigs.any { arc -> inst.contentEquals(arc) } }
                if (!sharesCert) {
                    return@runCatching "This APK was signed with a different key than the installed Fluix build, so Android will block an in-place update. Uninstall Fluix once or install the release build cleanly."
                }
            }
            null
        }.getOrNull()
    }

    private fun extractCertBytes(info: android.content.pm.PackageInfo): List<ByteArray> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val si = info.signingInfo
            if (si != null) {
                val signers = if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
                if (!signers.isNullOrEmpty()) {
                    return signers.map { it.toByteArray() }
                }
            }
        }
        @Suppress("DEPRECATION")
        return info.signatures?.map { it.toByteArray() }.orEmpty()
    }

    private fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < 100_000L) return false
        return runCatching {
            ZipFile(file).use { zf ->
                zf.getEntry("AndroidManifest.xml") != null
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
    val state by Updater.state.collectAsState()
    val installFeedback by Updater.installFeedback.collectAsState()
    var manualCheck by remember { mutableStateOf(false) }
    val accentBtnTint = if (accent.luminance() > 0.78f) Color.Black else Color.White

    // Foreground ActivityResultLauncher for the standard Android APK installer
    val installerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == android.app.Activity.RESULT_CANCELED) {
            Updater.reportInstallStatus(
                "Installer closed before finishing. Tap Install update now to retry, or try Session installer / Open in browser."
            )
        }
    }

    fun launchStandardInstaller(apkFile: File) {
        Updater.reportInstallStatus(null)
        val intent = Updater.buildStandardInstallIntent(context, apkFile) ?: return
        runCatching {
            installerLauncher.launch(intent)
        }.onFailure {
            // Fallback: try with NEW_TASK or PackageInstaller session
            runCatching {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }.onFailure {
                if (!Updater.launchSessionInstaller(context, apkFile)) {
                    Updater.reportInstallStatus("Unable to launch Android installer. Try Open APK link in browser.")
                }
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        Updater.refreshStateFromCache(context)
        val ready = Updater.state.value as? UpdateState.ReadyToInstall
        if (ready != null) {
            launchStandardInstaller(ready.apkFile)
        }
    }

    // Forward any PackageInstaller STATUS_PENDING_USER_ACTION prompt directly through the foreground Activity
    LaunchedEffect(Unit) {
        Updater.pendingConfirmIntent.collect { confirmIntent ->
            val fgIntent = Intent(confirmIntent).apply {
                flags = flags and Intent.FLAG_ACTIVITY_NEW_TASK.inv()
            }
            runCatching {
                installerLauncher.launch(fgIntent)
            }.onFailure {
                runCatching {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(confirmIntent)
                }.onFailure {
                    Updater.reportInstallStatus("Tap Install update now to confirm installation.")
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val current = Updater.state.value
        if (current is UpdateState.Idle) {
            delay(700)
            Updater.check(context, prefs, silentOnError = !manualCheck)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                Updater.refreshStateFromCache(context)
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
                        Text("Updates download and install directly inside Fluix.", color = Color(0xFF9A9AA6), fontSize = 13.sp)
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
                        Text("Allow Fluix to install unknown apps once, then install will start automatically.", color = Color(0xFFFBBF24), fontSize = 13.sp)
                    is UpdateState.ReadyToInstall ->
                        Text("Update downloaded! Tap Install to apply.", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    is UpdateState.SignatureConflict ->
                        Text(s.detail, color = Color(0xFFFBBF24), fontSize = 12.sp, lineHeight = 17.sp)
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
                            Updater.check(context, prefs, silentOnError = false)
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
                                Updater.startDownload(context, avail) { downloadedFile ->
                                    launchStandardInstaller(downloadedFile)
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
                            onClick = {
                                val intent = Updater.buildUnknownSourcesIntent(context)
                                if (intent != null) {
                                    runCatching { permLauncher.launch(intent) }
                                        .onFailure {
                                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            runCatching { context.startActivity(intent) }
                                        }
                                }
                            },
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
                            onClick = { launchStandardInstaller(ready.apkFile) },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = accentBtnTint),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Install update now", fontWeight = FontWeight.SemiBold)
                        }
                        if (!installFeedback.isNullOrBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { Updater.launchSessionInstaller(context, ready.apkFile) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Session installer", color = Color.White, fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { Updater.openApkInBrowser(context, ready.apkUrl) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Open in browser", color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            val conflict = state as? UpdateState.SignatureConflict
            if (conflict != null) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { Updater.openApkInBrowser(context, conflict.apkUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open APK link in browser", color = Color.White)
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
