import { RepoFile } from '../types/fluix';

export const ANDROID_REPO_FILES: RepoFile[] = [
  {
    path: 'settings.gradle.kts',
    language: 'kotlin',
    category: 'root',
    summary: 'Root Gradle settings (AGP 8.5.2, Gradle 8.9 via CI)',
    content: `pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\\\.android.*")
                includeGroupByRegex("com\\\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Fluix"
include(":app")
`,
  },
  {
    path: 'build.gradle.kts',
    language: 'kotlin',
    category: 'root',
    summary: 'Top-level Gradle plugins (AGP 8.5.2, Kotlin 2.0.20, Compose Compiler)',
    content: `plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20" apply false
}
`,
  },
  {
    path: 'gradle.properties',
    language: 'properties',
    category: 'root',
    summary: 'JVM & AndroidX flags',
    content: `org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
`,
  },
  {
    path: '.gitignore',
    language: 'gitignore',
    category: 'root',
    summary: 'Ignores build outputs, local properties, and keystores',
    content: `*.apk
*.aab
*.jks
*.keystore
.gradle/
.idea/
local.properties
build/
app/build/
dist/
`,
  },
  {
    path: 'README.md',
    language: 'markdown',
    category: 'root',
    summary: 'Setup, GitHub secrets, and release instructions',
    content: `# Fluix Launcher

Minimalist Android launcher built with Kotlin & Jetpack Compose.

- **Icon**: White background, sharp black 4-point star.
- **Home screen**: Untouched wallpaper, search bar + optional pinned shortcuts only.
- **Drawer**: Swipe up or type to filter. Smart time-bucket suggestions, biometric Private apps, A-Z list.
- **Settings**: Features & customization inside the Fluix app (no app list or search clutter).

## Build & Release (GitHub Actions)

1. Generate a signing keystore locally (never commit it):
   \`\`\`bash
   keytool -genkey -v -keystore fluix.jks -keyalg RSA -keysize 2048 -validity 10000 -alias fluix
   base64 -w 0 fluix.jks
   \`\`\`
2. Add repository secrets in GitHub:
   - \`KEYSTORE_BASE64\`
   - \`KS_PASS\`
   - \`KEY_ALIAS\`
   - \`KEY_PASS\`
3. Push to \`main\`. Actions builds \`Fluix.apk\`, \`fluix-web-bundle.zip\`, and \`version.json\` under the rolling \`latest\` release.
`,
  },
  {
    path: 'FLUIX_PROMPT.md',
    language: 'markdown',
    category: 'root',
    summary: 'Project specification reference (v1.2)',
    content: `# Fluix Launcher (v1.2)

- Package: \`com.fluix.launcher\`
- Stack: Kotlin 2.0.20, Jetpack Compose Material3 (BOM 2024.09.00), AGP 8.5.2
- SDK: minSdk 26, targetSdk 34, compileSdk 34
- CI: Gradle 8.9 via \`gradle/actions/setup-gradle@v4\`
`,
  },
  {
    path: '.github/workflows/release.yml',
    language: 'yaml',
    category: 'ci',
    summary: 'Rolling "latest" release workflow (APK + OTA web bundle + version.json)',
    content: `name: Build & Release

on:
  push:
    branches: [main, master]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 17

      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.9'

      - name: Prepare web OTA bundle & version.json
        run: |
          mkdir -p dist
          (cd app/src/main/assets/web && zip -r ../../../../../dist/fluix-web-bundle.zip .)
          BUILT_AT=$(date -u +"%Y-%m-%dT%H:%M:%SZ")
          printf '{\n  "sha": "%s",\n  "build": "%s",\n  "repo": "%s",\n  "built_at": "%s"\n}\n' \\
            "\${{ github.sha }}" \\
            "\${{ github.run_number }}" \\
            "\${{ github.repository }}" \\
            "\${BUILT_AT}" > dist/version.json

      - name: Decode keystore if configured
        id: sign
        env:
          KEYSTORE_BASE64: \${{ secrets.KEYSTORE_BASE64 }}
        run: |
          if [ -n "$KEYSTORE_BASE64" ]; then
            echo "$KEYSTORE_BASE64" | base64 -d > app/release.jks
            echo "signed=true" >> "$GITHUB_OUTPUT"
          else
            echo "signed=false" >> "$GITHUB_OUTPUT"
          fi

      - name: Build APK
        env:
          KS_PASS: \${{ secrets.KS_PASS }}
          KEY_ALIAS: \${{ secrets.KEY_ALIAS }}
          KEY_PASS: \${{ secrets.KEY_PASS }}
        run: |
          if [ "\${{ steps.sign.outputs.signed }}" = "true" ]; then
            gradle assembleRelease \\
              -PcommitSha="\${{ github.sha }}" \\
              -PrepoName="\${{ github.repository }}" \\
              -PbuildNumber="\${{ github.run_number }}"
            cp app/build/outputs/apk/release/app-release.apk dist/Fluix.apk
          else
            gradle assembleDebug \\
              -PcommitSha="\${{ github.sha }}" \\
              -PrepoName="\${{ github.repository }}" \\
              -PbuildNumber="\${{ github.run_number }}"
            cp app/build/outputs/apk/debug/app-debug.apk dist/Fluix.apk
          fi

      - name: Upload workflow artifacts
        uses: actions/upload-artifact@v4
        with:
          name: Fluix-APK
          path: |
            dist/Fluix.apk
            dist/fluix-web-bundle.zip
            dist/version.json

      - name: Update rolling latest release
        env:
          GH_TOKEN: \${{ secrets.GITHUB_TOKEN }}
        run: |
          gh release delete latest --yes || true
          git push origin :refs/tags/latest || true
          gh release create latest \\
            dist/Fluix.apk \\
            dist/fluix-web-bundle.zip \\
            dist/version.json \\
            --title "Fluix Latest (\${{ github.run_number }})" \\
            --notes "Automated build \${{ github.run_number }} from \${{ github.sha }}"
`,
  },
  {
    path: 'app/build.gradle.kts',
    language: 'kotlin',
    category: 'root',
    summary: 'App module config (Compose BOM 2024.09.00, BuildConfig metadata, signing)',
    content: `plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val commitSha = (project.findProperty("commitSha") as String?) ?: "local"
val repoName = (project.findProperty("repoName") as String?) ?: "owner/fluix-launcher"
val buildNumberStr = (project.findProperty("buildNumber") as String?) ?: "1"
val buildNumberInt = buildNumberStr.toIntOrNull()?.coerceAtLeast(1) ?: 1

android {
    namespace = "com.fluix.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.fluix.launcher"
        minSdk = 26
        targetSdk = 34
        versionCode = buildNumberInt
        versionName = "1.2.$buildNumberInt"

        buildConfigField("String", "COMMIT_SHA", "\\"$commitSha\\"")
        buildConfigField("String", "REPO", "\\"$repoName\\"")
        buildConfigField("String", "BUILD", "\\"$buildNumberStr\\"")
    }

    signingConfigs {
        val releaseKeystore = file("release.jks")
        if (releaseKeystore.exists()) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("KS_PASS") ?: ""
                keyAlias = System.getenv("KEY_ALIAS") ?: ""
                keyPassword = System.getenv("KEY_PASS") ?: ""
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfigs.findByName("release")?.let {
                signingConfig = it
            }
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.fragment:fragment-ktx:1.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.biometric:biometric:1.1.0")
}
`,
  },
  {
    path: 'app/proguard-rules.pro',
    language: 'properties',
    category: 'root',
    summary: 'R8 keep rules for release builds',
    content: `-keep class com.fluix.launcher.** { *; }
-dontwarn android.window.**
`,
  },
  {
    path: 'app/src/main/AndroidManifest.xml',
    language: 'xml',
    category: 'manifest_res',
    summary: 'Declares HomeActivity (HOME intent), MainActivity, PinActivity, WebActivity, FluixAccess',
    content: `<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.QUERY_ALL_PACKAGES" />

    <application
        android:name=".FluixApp"
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:roundIcon="@mipmap/ic_launcher"
        android:supportsRtl="true"
        android:theme="@style/Theme.Fluix">

        <!-- Settings & feature configuration app -->
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:theme="@style/Theme.Fluix">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <!-- Minimalist Home Launcher -->
        <activity
            android:name=".HomeActivity"
            android:clearTaskOnLaunch="true"
            android:excludeFromRecents="true"
            android:exported="true"
            android:launchMode="singleTask"
            android:stateNotNeeded="true"
            android:theme="@style/Theme.Fluix.Home"
            android:windowSoftInputMode="adjustResize|stateAlwaysHidden">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.HOME" />
                <category android:name="android.intent.category.DEFAULT" />
            </intent-filter>
        </activity>

        <!-- External pin-shortcut receiver -->
        <activity
            android:name=".PinActivity"
            android:exported="true"
            android:theme="@style/Theme.Fluix.Dialog">
            <intent-filter>
                <action android:name="android.content.pm.action.CONFIRM_PIN_SHORTCUT" />
            </intent-filter>
        </activity>

        <!-- OTA What's New WebView -->
        <activity
            android:name=".WebActivity"
            android:exported="false"
            android:theme="@style/Theme.Fluix" />

        <!-- Fallback crash viewer -->
        <activity
            android:name=".CrashActivity"
            android:exported="false"
            android:process=":crash"
            android:theme="@style/Theme.Fluix" />

        <!-- Accessibility service for Lock & Notifications gestures -->
        <service
            android:name=".FluixAccess"
            android:exported="false"
            android:label="@string/access_service_label"
            android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE">
            <intent-filter>
                <action android:name="android.accessibilityservice.AccessibilityService" />
            </intent-filter>
            <meta-data
                android:name="android.accessibilityservice"
                android:resource="@xml/access_config" />
        </service>

    </application>
</manifest>
`,
  },
  {
    path: 'app/src/main/assets/web/index.html',
    language: 'html',
    category: 'web',
    summary: 'OTA "What\'s New" page loaded by WebActivity with query params',
    content: `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Fluix — What's New</title>
  <style>
    :root {
      color-scheme: dark;
      --bg: #08080a;
      --surface: #121216;
      --border: #24242b;
      --text: #f4f4f6;
      --muted: #9a9aa6;
    }
    * { box-sizing: border-box; margin: 0; padding: 0; }
    body {
      background: var(--bg);
      color: var(--text);
      font-family: system-ui, -apple-system, sans-serif;
      padding: 28px 20px 48px;
      line-height: 1.55;
    }
    .header { display: flex; align-items: center; gap: 14px; margin-bottom: 24px; }
    .star {
      width: 40px; height: 40px; background: #fff; border-radius: 10px;
      display: grid; place-items: center; flex-shrink: 0;
    }
    h1 { font-size: 22px; font-weight: 700; letter-spacing: -0.02em; }
    .meta { font-size: 12px; color: var(--muted); font-family: monospace; margin-top: 2px; }
    .card {
      background: var(--surface);
      border: 1px solid var(--border);
      border-radius: 14px;
      padding: 18px;
      margin-bottom: 14px;
    }
    .card h2 { font-size: 15px; font-weight: 600; margin-bottom: 8px; }
    .card p, .card li { font-size: 14px; color: var(--muted); }
    ul { padding-left: 18px; display: grid; gap: 6px; }
  </style>
</head>
<body>
  <div class="header">
    <div class="star">
      <svg width="24" height="24" viewBox="0 0 24 24" fill="#000">
        <path d="M12 1L14.6 9.4L23 12L14.6 14.6L12 23L9.4 14.6L1 12L9.4 9.4Z"/>
      </svg>
    </div>
    <div>
      <h1>Fluix Release Notes</h1>
      <div class="meta" id="meta">Loading build metadata...</div>
    </div>
  </div>

  <div class="card">
    <h2>Core Minimalism (v1.2)</h2>
    <ul>
      <li>Clean home canvas with untouched wallpaper, search bar, and optional pinned shortcuts.</li>
      <li>Single-progress animated app drawer with Android 12+ background blur scaling.</li>
      <li>Time-bucket smart suggestions (Night, Morning, Afternoon, Evening).</li>
      <li>Biometric-gated Private apps row that auto-locks when the drawer closes.</li>
    </ul>
  </div>

  <div class="card">
    <h2>Over-the-Air Web Bundle</h2>
    <p>Release notes update automatically via <code>fluix-web-bundle.zip</code> without requiring a full APK reinstall.</p>
  </div>

  <script>
    const q = new URLSearchParams(location.search);
    const sha = (q.get('sha') || 'local').slice(0, 7);
    const build = q.get('build') || '1';
    const source = q.get('source') || 'bundled';
    document.getElementById('meta').textContent = 'Build #' + build + ' · ' + sha + ' · ' + source;
  </script>
</body>
</html>
`,
  },
  {
    path: 'app/src/main/res/values/strings.xml',
    language: 'xml',
    category: 'manifest_res',
    summary: 'App name and accessibility service description',
    content: `<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">Fluix</string>
    <string name="access_service_label">Fluix gestures</string>
    <string name="access_service_description">Allows Fluix to lock the screen or open the notification shade when you use home screen gestures.</string>
</resources>
`,
  },
  {
    path: 'app/src/main/res/values/themes.xml',
    language: 'xml',
    category: 'manifest_res',
    summary: 'App themes including transparent wallpaper-backed Home theme',
    content: `<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.Fluix" parent="android:Theme.Material.NoActionBar">
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowBackground">@android:color/black</item>
    </style>

    <style name="Theme.Fluix.Home" parent="android:Theme.Material.NoActionBar">
        <item name="android:windowShowWallpaper">true</item>
        <item name="android:windowBackground">@android:color/transparent</item>
        <item name="android:colorBackgroundCacheHint">@null</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowNoTitle">true</item>
    </style>

    <style name="Theme.Fluix.Dialog" parent="android:Theme.Material.Dialog.NoActionBar">
        <item name="android:windowBackground">@android:color/transparent</item>
        <item name="android:windowIsTranslucent">true</item>
    </style>
</resources>
`,
  },
  {
    path: 'app/src/main/res/xml/access_config.xml',
    language: 'xml',
    category: 'manifest_res',
    summary: 'Accessibility service configuration for FluixAccess',
    content: `<?xml version="1.0" encoding="utf-8"?>
<accessibility-service xmlns:android="http://schemas.android.com/apk/res/android"
    android:accessibilityFeedbackType="feedbackGeneric"
    android:canPerformGestures="false"
    android:description="@string/access_service_description"
    android:notificationTimeout="100" />
`,
  },
  {
    path: 'app/src/main/res/drawable/ic_launcher_foreground.xml',
    language: 'xml',
    category: 'manifest_res',
    summary: 'Sharp black 4-point star adaptive icon foreground',
    content: `<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#FF000000"
        android:pathData="M54,22 L61.5,46.5 L86,54 L61.5,61.5 L54,86 L46.5,61.5 L22,54 L46.5,46.5 Z" />
</vector>
`,
  },
  {
    path: 'app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml',
    language: 'xml',
    category: 'manifest_res',
    summary: 'Adaptive launcher icon (pure white background + black 4-point star)',
    content: `<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@android:color/white" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
`,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/Prefs.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'SharedPreferences wrapper, time-bucket usage counts, pins, JSON backup/restore',
    content: `package com.fluix.launcher

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

enum class GestureAction(val key: String, val label: String) {
    DRAWER("drawer", "Drawer"),
    NOTIFICATIONS("notifications", "Notifications"),
    LOCK("lock", "Lock"),
    QUICK_SETTINGS("quick_settings", "Quick settings"),
    NONE("none", "None");

    companion object {
        fun fromKey(key: String?): GestureAction =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

enum class AnimStyle(val key: String, val label: String) {
    FLUID("fluid", "Fluid"),
    SOFT("soft", "Soft"),
    SHARP("sharp", "Sharp"),
    BOUNCE("bounce", "Bounce");

    companion object {
        fun fromKey(key: String?): AnimStyle =
            entries.firstOrNull { it.key == key } ?: FLUID
    }
}

enum class IconShape(val key: String, val label: String) {
    CIRCLE("circle", "Circle"),
    SQUIRCLE("squircle", "Squircle"),
    SQUARE("square", "Square");

    companion object {
        fun fromKey(key: String?): IconShape =
            entries.firstOrNull { it.key == key } ?: SQUIRCLE
    }
}

enum class TimeBucket(val key: String) {
    NIGHT("night"),
    MORNING("morning"),
    AFTERNOON("afternoon"),
    EVENING("evening");

    companion object {
        fun current(): TimeBucket {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            return when (hour) {
                in 5..11 -> MORNING
                in 12..16 -> AFTERNOON
                in 17..21 -> EVENING
                else -> NIGHT
            }
        }
    }
}

data class PinnedEntry(
    val packageName: String,
    val shortcutId: String
) {
    fun encode(): String = "$packageName\\u0001$shortcutId"

    companion object {
        fun decode(raw: String): PinnedEntry? {
            val idx = raw.indexOf('\\u0001')
            if (idx <= 0) return null
            val pkg = raw.substring(0, idx)
            val id = raw.substring(idx + 1)
            return PinnedEntry(pkg, id)
        }
    }
}

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("fluix_prefs", Context.MODE_PRIVATE)

    var firstLaunchDone: Boolean
        get() = sp.getBoolean("first_launch_done", false)
        set(v) = sp.edit().putBoolean("first_launch_done", v).apply()

    var gesturesEnabled: Boolean
        get() = sp.getBoolean("gestures_enabled", true)
        set(v) = sp.edit().putBoolean("gestures_enabled", v).apply()

    var swipeUp: GestureAction
        get() = GestureAction.fromKey(sp.getString("swipe_up", GestureAction.DRAWER.key))
        set(v) = sp.edit().putString("swipe_up", v.key).apply()

    var swipeDown: GestureAction
        get() = GestureAction.fromKey(sp.getString("swipe_down", GestureAction.NOTIFICATIONS.key))
        set(v) = sp.edit().putString("swipe_down", v.key).apply()

    var doubleTap: GestureAction
        get() = GestureAction.fromKey(sp.getString("double_tap", GestureAction.LOCK.key))
        set(v) = sp.edit().putString("double_tap", v.key).apply()

    var animStyle: AnimStyle
        get() = AnimStyle.fromKey(sp.getString("anim_style", AnimStyle.FLUID.key))
        set(v) = sp.edit().putString("anim_style", v.key).apply()

    var animIntensity: Float
        get() = sp.getFloat("anim_intensity", 1.0f).coerceIn(0.3f, 2.0f)
        set(v) = sp.edit().putFloat("anim_intensity", v.coerceIn(0.3f, 2.0f)).apply()

    var lightweightMode: Boolean
        get() = sp.getBoolean("lightweight_mode", false)
        set(v) = sp.edit().putBoolean("lightweight_mode", v).apply()

    var accentHue: Float
        get() = sp.getFloat("accent_hue", 210f).coerceIn(0f, 360f)
        set(v) = sp.edit().putFloat("accent_hue", v.coerceIn(0f, 360f)).apply()

    var accentSaturation: Float
        get() = sp.getFloat("accent_saturation", 0f).coerceIn(0f, 1f)
        set(v) = sp.edit().putFloat("accent_saturation", v.coerceIn(0f, 1f)).apply()

    var drawerAlpha: Float
        get() = sp.getFloat("drawer_alpha", 0.85f).coerceIn(0.25f, 0.98f)
        set(v) = sp.edit().putFloat("drawer_alpha", v.coerceIn(0.25f, 0.98f)).apply()

    var drawerBlur: Int
        get() = sp.getInt("drawer_blur", 40).coerceIn(0, 80)
        set(v) = sp.edit().putInt("drawer_blur", v.coerceIn(0, 80)).apply()

    var iconShape: IconShape
        get() = IconShape.fromKey(sp.getString("icon_shape", IconShape.SQUIRCLE.key))
        set(v) = sp.edit().putString("icon_shape", v.key).apply()

    var otaSha: String
        get() = sp.getString("ota_sha", "") ?: ""
        set(v) = sp.edit().putString("ota_sha", v).apply()

    fun accentColor(): Color {
        if (accentSaturation <= 0.01f) return Color.White
        return Color.hsl(accentHue, accentSaturation, 0.60f)
    }

    fun privatePackages(): Set<String> =
        sp.getStringSet("private_packages", emptySet())?.toSet() ?: emptySet()

    fun togglePrivate(packageName: String) {
        val next = privatePackages().toMutableSet()
        if (!next.add(packageName)) {
            next.remove(packageName)
        }
        sp.edit().putStringSet("private_packages", next).apply()
    }

    fun pinnedShortcuts(): List<PinnedEntry> {
        val raw = sp.getString("pinned_shortcuts_json", "[]") ?: "[]"
        val out = mutableListOf<PinnedEntry>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                PinnedEntry.decode(arr.getString(i))?.let(out::add)
            }
        }
        return out
    }

    fun addPinnedShortcut(packageName: String, shortcutId: String) {
        val list = pinnedShortcuts().toMutableList()
        val entry = PinnedEntry(packageName, shortcutId)
        if (list.none { it.packageName == packageName && it.shortcutId == shortcutId }) {
            list.add(entry)
            savePins(list)
        }
    }

    fun removePinnedShortcut(entry: PinnedEntry) {
        val list = pinnedShortcuts().filterNot {
            it.packageName == entry.packageName && it.shortcutId == entry.shortcutId
        }
        savePins(list)
    }

    private fun savePins(list: List<PinnedEntry>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.encode()) }
        sp.edit().putString("pinned_shortcuts_json", arr.toString()).apply()
    }

    fun recordLaunch(packageName: String, bucket: TimeBucket = TimeBucket.current()) {
        val root = loadUsageJson()
        val bucketObj = root.optJSONObject(bucket.key) ?: JSONObject()
        val next = bucketObj.optInt(packageName, 0) + 1
        bucketObj.put(packageName, next)
        root.put(bucket.key, bucketObj)
        sp.edit().putString("usage_counts_json", root.toString()).apply()
    }

    fun topSuggestions(
        availablePackages: Set<String>,
        limit: Int = 4,
        bucket: TimeBucket = TimeBucket.current()
    ): List<String> {
        val root = loadUsageJson()
        val bucketObj = root.optJSONObject(bucket.key) ?: return emptyList()
        val scores = mutableListOf<Pair<String, Int>>()
        val keys = bucketObj.keys()
        while (keys.hasNext()) {
            val pkg = keys.next()
            if (pkg in availablePackages) {
                scores += pkg to bucketObj.optInt(pkg, 0)
            }
        }
        return scores.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    private fun loadUsageJson(): JSONObject {
        val raw = sp.getString("usage_counts_json", "{}") ?: "{}"
        return runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
    }

    fun exportJson(): String {
        val obj = JSONObject()
        obj.put("gesturesEnabled", gesturesEnabled)
        obj.put("swipeUp", swipeUp.key)
        obj.put("swipeDown", swipeDown.key)
        obj.put("doubleTap", doubleTap.key)
        obj.put("animStyle", animStyle.key)
        obj.put("animIntensity", animIntensity.toDouble())
        obj.put("lightweightMode", lightweightMode)
        obj.put("accentHue", accentHue.toDouble())
        obj.put("accentSaturation", accentSaturation.toDouble())
        obj.put("drawerAlpha", drawerAlpha.toDouble())
        obj.put("drawerBlur", drawerBlur)
        obj.put("iconShape", iconShape.key)
        obj.put("privatePackages", JSONArray(privatePackages().toList()))
        obj.put("pinnedShortcuts", JSONArray(pinnedShortcuts().map { it.encode() }))
        return obj.toString(2)
    }

    fun importJson(raw: String): Boolean = runCatching {
        val obj = JSONObject(raw)
        if (obj.has("gesturesEnabled")) gesturesEnabled = obj.getBoolean("gesturesEnabled")
        if (obj.has("swipeUp")) swipeUp = GestureAction.fromKey(obj.getString("swipeUp"))
        if (obj.has("swipeDown")) swipeDown = GestureAction.fromKey(obj.getString("swipeDown"))
        if (obj.has("doubleTap")) doubleTap = GestureAction.fromKey(obj.getString("doubleTap"))
        if (obj.has("animStyle")) animStyle = AnimStyle.fromKey(obj.getString("animStyle"))
        if (obj.has("animIntensity")) animIntensity = obj.getDouble("animIntensity").toFloat()
        if (obj.has("lightweightMode")) lightweightMode = obj.getBoolean("lightweightMode")
        if (obj.has("accentHue")) accentHue = obj.getDouble("accentHue").toFloat()
        if (obj.has("accentSaturation")) accentSaturation = obj.getDouble("accentSaturation").toFloat()
        if (obj.has("drawerAlpha")) drawerAlpha = obj.getDouble("drawerAlpha").toFloat()
        if (obj.has("drawerBlur")) drawerBlur = obj.getInt("drawerBlur")
        if (obj.has("iconShape")) iconShape = IconShape.fromKey(obj.getString("iconShape"))
        if (obj.has("privatePackages")) {
            val arr = obj.getJSONArray("privatePackages")
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) set += arr.getString(i)
            sp.edit().putStringSet("private_packages", set).apply()
        }
        if (obj.has("pinnedShortcuts")) {
            val arr = obj.getJSONArray("pinnedShortcuts")
            sp.edit().putString("pinned_shortcuts_json", arr.toString()).apply()
        }
        true
    }.getOrDefault(false)
}
`,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/FluixAccess.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'AccessibilityService for screen lock and notification shade actions',
    content: `package com.fluix.launcher

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

class FluixAccess : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun lockScreen(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        } else {
            false
        }
    }

    fun openNotifications(): Boolean =
        performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

    companion object {
        @Volatile
        var instance: FluixAccess? = null
            private set

        fun isEnabled(context: Context): Boolean {
            val expected = ComponentName(context, FluixAccess::class.java).flattenToString()
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
        }
    }
}
`,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/PinActivity.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'Handles CONFIRM_PIN_SHORTCUT via LauncherApps.PinItemRequest',
    content: `package com.fluix.launcher

import android.content.pm.LauncherApps
import android.os.Bundle
import androidx.activity.ComponentActivity

class PinActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val launcherApps = getSystemService(LauncherApps::class.java)
        val request = launcherApps?.getPinItemRequest(intent)

        if (request != null &&
            request.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT
        ) {
            val shortcutInfo = request.shortcutInfo
            if (shortcutInfo != null && request.accept()) {
                Prefs(this).addPinnedShortcut(
                    packageName = shortcutInfo.\`package\`,
                    shortcutId = shortcutInfo.id
                )
            }
        }
        finish()
    }
}
`,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/CrashHandler.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'Uncaught exception handler + :crash stack trace viewer with copy button',
    content: `package com.fluix.launcher

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.system.exitProcess

class FluixApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            val trace = throwable.stackTraceToString()
            runCatching {
                val intent = Intent(this, CrashActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    putExtra("trace", trace)
                }
                startActivity(intent)
            }
            Thread.sleep(200)
            exitProcess(2)
        }
    }
}

class CrashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val trace = intent.getStringExtra("trace") ?: "No stack trace captured"

        setContent {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .systemBarsPadding()
                    .padding(18.dp)
            ) {
                Text(
                    "Fluix ran into an error",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Copy this log and paste it so we can fix it immediately.",
                    color = Color(0xFF9A9AA6),
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Fluix Crash", trace))
                            Toast.makeText(this@CrashActivity, "Crash log copied", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                    ) {
                        Text("Copy crash log", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(onClick = {
                        startActivity(Intent(this@CrashActivity, MainActivity::class.java))
                        finish()
                    }) {
                        Text("Retry", color = Color.White)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    trace,
                    color = Color(0xFFD4D4DC),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                )
            }
        }
    }
}
`,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/WebActivity.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'WebView that loads filesDir/web_ota first, then bundled asset index.html',
    content: `package com.fluix.launcher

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
`,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/Updater.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'GitHub OTA updater (version.json + zip-slip safe fluix-web-bundle.zip) + UpdateSection',
    content: `package com.fluix.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
                    throw SecurityException("Blocked zip-slip path: \${entry.name}")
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

    LaunchedEffect(Unit) {
        delay(2000)
        state = UpdateState.Checking
        state = Updater.check(context, prefs)
    }

    Surface(
        color = Color(0xFF141417),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Updates", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Build \${BuildConfig.BUILD} · \${BuildConfig.COMMIT_SHA.take(7)}",
                color = Color(0xFF9A9AA6),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(12.dp))

            when (val s = state) {
                UpdateState.Idle, UpdateState.Checking ->
                    Text("Checking GitHub releases...", color = Color(0xFFD4D4DC), fontSize = 13.sp)
                UpdateState.UpToDate ->
                    Text("Up to date", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                is UpdateState.Available ->
                    Text("New build #\${s.build} available (\${s.remoteSha.take(7)})", color = accent, fontSize = 13.sp)
                is UpdateState.Error ->
                    Text(s.message, color = Color(0xFFEF4444), fontSize = 13.sp)
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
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
            if (avail != null) {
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
`,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/Extra.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'Extra settings sections: gestures, motion, accent color, shapes, backup/restore',
    content: `package com.fluix.launcher

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GesturesSection(prefs: Prefs, accent: Color) {
    var enabled by remember { mutableStateOf(prefs.gesturesEnabled) }
    var swipeUp by remember { mutableStateOf(prefs.swipeUp) }
    var swipeDown by remember { mutableStateOf(prefs.swipeDown) }
    var doubleTap by remember { mutableStateOf(prefs.doubleTap) }

    SectionCard("Gestures") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enable gestures", color = Color.White, fontSize = 14.sp)
            Switch(checked = enabled, onCheckedChange = {
                enabled = it
                prefs.gesturesEnabled = it
            })
        }
        Spacer(Modifier.height(10.dp))
        ActionPickerRow("Swipe up", swipeUp, accent) {
            swipeUp = it
            prefs.swipeUp = it
        }
        ActionPickerRow("Swipe down", swipeDown, accent) {
            swipeDown = it
            prefs.swipeDown = it
        }
        ActionPickerRow("Double tap", doubleTap, accent) {
            doubleTap = it
            prefs.doubleTap = it
        }
    }
}

@Composable
private fun ActionPickerRow(
    label: String,
    current: GestureAction,
    accent: Color,
    onSelect: (GestureAction) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(label, color = Color(0xFF9A9AA6), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GestureAction.entries.forEach { action ->
                val selected = action == current
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accent else Color(0xFF1E1E24))
                        .clickable { onSelect(action) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        action.label,
                        color = if (selected) Color.Black else Color.White,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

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

    SectionCard("Look & Motion") {
        Text("Animation style", color = Color(0xFF9A9AA6), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimStyle.entries.forEach { item ->
                val active = item == style
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) accent else Color(0xFF1E1E24))
                        .clickable {
                            style = item
                            prefs.animStyle = item
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(item.label, color = if (active) Color.Black else Color.White, fontSize = 12.sp)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Intensity (\${String.format("%.1f", intensity)}x)", color = Color.White, fontSize = 13.sp)
        Slider(
            value = intensity,
            onValueChange = {
                intensity = it
                prefs.animIntensity = it
            },
            valueRange = 0.3f..2.0f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Lightweight performance mode", color = Color.White, fontSize = 14.sp)
            Switch(checked = lightweight, onCheckedChange = {
                lightweight = it
                prefs.lightweightMode = it
            })
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(accent)
                    .border(1.dp, Color(0xFF3F3F46), CircleShape)
            )
            Text("Accent color (saturation 0 = white)", color = Color.White, fontSize = 13.sp)
        }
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

        Spacer(Modifier.height(8.dp))
        Text("Drawer opacity (\${(alpha * 100).toInt()}%)", color = Color.White, fontSize = 13.sp)
        Slider(
            value = alpha,
            onValueChange = {
                alpha = it
                prefs.drawerAlpha = it
            },
            valueRange = 0.25f..0.98f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )

        Text("Drawer blur (\${blur}px · Android 12+)", color = Color.White, fontSize = 13.sp)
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconShape.entries.forEach { item ->
                val active = item == shape
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) accent else Color(0xFF1E1E24))
                        .clickable {
                            shape = item
                            prefs.iconShape = item
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(item.label, color = if (active) Color.Black else Color.White, fontSize = 12.sp)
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
        color = Color(0xFF141417),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
`,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/MainActivity.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'Fluix settings app: animated star welcome -> loading -> settings (no app list, no search bar)',
    content: `package com.fluix.launcher

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = Prefs(this)

        setContent {
            var refreshTick by remember { mutableIntStateOf(0) }
            val accent = remember(refreshTick) { prefs.accentColor() }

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

                when (stage) {
                    "welcome" -> WelcomeScreen {
                        stage = "loading"
                    }
                    "loading" -> LoadingScreen {
                        prefs.firstLaunchDone = true
                        stage = "settings"
                    }
                    else -> SettingsScreen(
                        prefs = prefs,
                        accent = accent,
                        onAccentChanged = { refreshTick++ }
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeScreen(onContinue: () -> Unit) {
    val scale = remember { Animatable(0.6f) }
    val rotation = remember { Animatable(-25f) }

    LaunchedEffect(Unit) {
        scale.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        rotation.animateTo(0f, tween(500, easing = FastOutSlowInEasing))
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

@Composable
private fun LoadingScreen(onDone: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(950)
        onDone()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
            Spacer(Modifier.height(16.dp))
            Text("Preparing Fluix...", color = Color(0xFF9A9AA6), fontSize = 13.sp)
        }
    }
}

@Composable
private fun SettingsScreen(
    prefs: Prefs,
    accent: Color,
    onAccentChanged: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                FourPointStar(color = Color.Black, modifier = Modifier.size(22.dp))
            }
            Column {
                Text("Fluix", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Launcher settings", color = Color(0xFF9A9AA6), fontSize = 12.sp)
            }
        }

        SectionCard("System Setup") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                ) {
                    Text("Set default launcher", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                ) {
                    Text(
                        if (FluixAccess.isEnabled(context)) "Gestures enabled" else "Enable gesture service",
                        color = Color.White
                    )
                }
            }
        }

        GesturesSection(prefs = prefs, accent = accent)
        LookAndMotionSection(prefs = prefs, accent = accent, onAccentChanged = onAccentChanged)
        BackupSection(prefs = prefs, onRestored = onAccentChanged)
        UpdateSection(prefs = prefs, accent = accent)
        Spacer(Modifier.height(20.dp))
    }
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
`,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/HomeActivity.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'Minimalist launcher: search bar + quick settings, animated drawer, Android 12+ blur, Private BiometricPrompt, pins',
    content: `package com.fluix.launcher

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

    val visibleApps = remember(apps, privateSet, privateUnlocked, query) {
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
        // Drawer backdrop + content driven by single progress value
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

                    // Private apps row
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
                                    if (privateUnlocked) "\${privateApps.size} unlocked" else "Tap to unlock",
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
                                Text("Search Google for \\"$query\\"", color = accent)
                            }
                        }
                    }

                    item { Spacer(Modifier.height(36.dp)) }
                }
            }
        }

        // Top Search Bar (always minimal, only home screen anchor)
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

        // Optional floating pinned shortcuts at bottom when drawer is closed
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
`,
  },
];
