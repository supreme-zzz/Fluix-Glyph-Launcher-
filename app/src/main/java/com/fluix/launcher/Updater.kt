package com.fluix.launcher

import android.content.Context
import android.content.Intent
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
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
    data class Error(val message: String) : UpdateState()
}

object Updater {

    suspend fun check(context: Context, prefs: Prefs): UpdateState = withContext(Dispatchers.IO) {
        runCatching {
            val repo = BuildConfig.REPO
            val versionUrl = "https://github.com/$repo/releases/download/latest/version.json"
            val jsonText = fetchText(versionUrl)
            val obj = JSONObject(jsonText)
            val remoteSha = obj.optString("sha", "")
            val remoteBuild = obj.optString("build", "?")
            val apkUrl = "https://github.com/$repo/releases/download/latest/Fluix.apk"

            if (remoteSha.isBlank()) {
                return@runCatching UpdateState.Error("Invalid version manifest")
            }

            if (remoteSha != prefs.otaSha) {
                val bundleUrl = "https://github.com/$repo/releases/download/latest/fluix-web-bundle.zip"
                downloadAndUnpackOta(context, bundleUrl)
                prefs.otaSha = remoteSha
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
            val dir = File(context.filesDir, "updates")
            if (!dir.exists()) dir.mkdirs()
            val tmpFile = File(dir, "Fluix-update.tmp")
            val outFile = File(dir, "Fluix-update.apk")
            if (tmpFile.exists()) tmpFile.delete()

            val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12000
                readTimeout = 20000
                instanceFollowRedirects = true
            }
            val total = conn.contentLengthLong.coerceAtLeast(1L)
            var downloaded = 0L
            val buf = ByteArray(16 * 1024)

            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(tmpFile).use { output ->
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        val p = if (conn.contentLengthLong > 0) {
                            (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0.5f
                        }
                        withContext(Dispatchers.Main) { onProgress(p) }
                    }
                }
            }
            if (outFile.exists()) outFile.delete()
            if (!tmpFile.renameTo(outFile)) {
                tmpFile.copyTo(outFile, overwrite = true)
                tmpFile.delete()
            }
            outFile
        }
    }

    fun launchInAppInstaller(context: Context, apkFile: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            @Suppress("DEPRECATION")
            val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                data = uri
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                putExtra(Intent.EXTRA_RETURN_RESULT, true)
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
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

    private fun fetchText(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            instanceFollowRedirects = true
        }
        return conn.inputStream.bufferedReader().use { it.readText() }
    }

    private fun downloadAndUnpackOta(context: Context, bundleUrl: String) {
        val tmpDir = File(context.filesDir, "web_ota_tmp")
        val finalDir = File(context.filesDir, "web_ota")
        if (tmpDir.exists()) tmpDir.deleteRecursively()
        tmpDir.mkdirs()

        val conn = (URL(bundleUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 15000
            instanceFollowRedirects = true
        }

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

    LaunchedEffect(Unit) {
        delay(1200)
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
                        Text("Checking GitHub releases & syncing OTA...", color = Color(0xFFD4D4DC), fontSize = 13.sp)
                    UpdateState.UpToDate ->
                        Text("Up to date · OTA bundle synced", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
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
                        Text("Update ready! Tap Install to apply inside Fluix.", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    is UpdateState.Error ->
                        Text(s.message, color = Color(0xFFEF4444), fontSize = 13.sp)
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = state !is UpdateState.Checking && state !is UpdateState.Downloading,
                    onClick = {
                        manualCheck = true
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
                                        state = UpdateState.Error(err.message ?: "In-app update failed")
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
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
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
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
                    Column {
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { Updater.launchInAppInstaller(context, ready.apkFile) },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Install update now", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
