package com.fluix.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                UpdateState.UpToDate
            } else {
                UpdateState.Available(remoteSha, remoteBuild, apkUrl)
            }
        }.getOrElse { err ->
            UpdateState.Error(err.message ?: "Update check failed")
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
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var manualCheck by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(2000)
        state = UpdateState.Checking
        val res = Updater.check(context, prefs)
        state = if (res is UpdateState.Error && !manualCheck) UpdateState.Idle else res
    }

    Surface(
        color = Color(0xFF141417),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Updates", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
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
                        Text("Tap Check for updates to query GitHub releases.", color = Color(0xFF9A9AA6), fontSize = 13.sp)
                    UpdateState.Checking ->
                        Text("Checking GitHub releases...", color = Color(0xFFD4D4DC), fontSize = 13.sp)
                    UpdateState.UpToDate ->
                        Text("Up to date", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    is UpdateState.Available ->
                        Text("New build #${s.build} available (${s.remoteSha.take(7)})", color = accent, fontSize = 13.sp)
                    is UpdateState.Error ->
                        Text(s.message, color = Color(0xFFEF4444), fontSize = 13.sp)
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    manualCheck = true
                    scope.launch {
                        state = UpdateState.Checking
                        state = Updater.check(context, prefs)
                    }
                }) {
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
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(avail.apkUrl)))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Download new APK", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
