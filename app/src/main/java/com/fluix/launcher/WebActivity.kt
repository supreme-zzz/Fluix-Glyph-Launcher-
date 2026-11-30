package com.fluix.launcher

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import java.io.File

class WebActivity : ComponentActivity() {

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = Prefs(this)
        val otaFile = File(filesDir, "web_ota/index.html")
        val hasOta = otaFile.exists()

        val baseUri = if (hasOta) {
            Uri.fromFile(otaFile)
        } else {
            Uri.parse("file:///android_asset/web/index.html")
        }

        val finalUri = baseUri.buildUpon()
            .appendQueryParameter("sha", prefs.otaSha.ifBlank { BuildConfig.COMMIT_SHA })
            .appendQueryParameter("build", BuildConfig.BUILD)
            .appendQueryParameter("source", if (hasOta) "ota" else "bundled")
            .build()

        val webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.allowFileAccess = true
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean = false
            }
            loadUrl(finalUri.toString())
        }

        setContentView(webView)
    }
}
