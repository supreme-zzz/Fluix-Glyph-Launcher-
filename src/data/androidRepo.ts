import { RepoFile } from '../types/fluix';

import settingsGradleKts from '../../settings.gradle.kts?raw';
import buildGradleKts from '../../build.gradle.kts?raw';
import gradleProperties from '../../gradle.properties?raw';
import gitignoreRaw from '../../.gitignore?raw';
import readmeMd from '../../README.md?raw';
import fluixPromptMd from '../../FLUIX_PROMPT.md?raw';
import releaseYml from '../../.github/workflows/release.yml?raw';
import appBuildGradleKts from '../../app/build.gradle.kts?raw';
import proguardRulesPro from '../../app/proguard-rules.pro?raw';
import androidManifestXml from '../../app/src/main/AndroidManifest.xml?raw';
import webIndexHtml from '../../app/src/main/assets/web/index.html?raw';
import stringsXml from '../../app/src/main/res/values/strings.xml?raw';
import themesXml from '../../app/src/main/res/values/themes.xml?raw';
import icLauncherForegroundXml from '../../app/src/main/res/drawable/ic_launcher_foreground.xml?raw';
import icLauncherXml from '../../app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml?raw';
import prefsKt from '../../app/src/main/java/com/fluix/launcher/Prefs.kt?raw';
import pinActivityKt from '../../app/src/main/java/com/fluix/launcher/PinActivity.kt?raw';
import crashHandlerKt from '../../app/src/main/java/com/fluix/launcher/CrashHandler.kt?raw';
import webActivityKt from '../../app/src/main/java/com/fluix/launcher/WebActivity.kt?raw';
import updaterKt from '../../app/src/main/java/com/fluix/launcher/Updater.kt?raw';
import extraKt from '../../app/src/main/java/com/fluix/launcher/Extra.kt?raw';
import mainActivityKt from '../../app/src/main/java/com/fluix/launcher/MainActivity.kt?raw';
import homeActivityKt from '../../app/src/main/java/com/fluix/launcher/HomeActivity.kt?raw';

const androidGitignore = `*.apk
*.aab
*.jks
*.keystore
.gradle/
.idea/
local.properties
build/
app/build/
dist/
`;

export const ANDROID_REPO_FILES: RepoFile[] = [
  {
    path: 'settings.gradle.kts',
    language: 'kotlin',
    category: 'root',
    summary: 'Root Gradle settings (AGP 8.5.2, Gradle 8.9 via CI)',
    content: settingsGradleKts,
  },
  {
    path: 'build.gradle.kts',
    language: 'kotlin',
    category: 'root',
    summary: 'Top-level Gradle plugins (AGP 8.5.2, Kotlin 2.0.20, Compose Compiler)',
    content: buildGradleKts,
  },
  {
    path: 'gradle.properties',
    language: 'properties',
    category: 'root',
    summary: 'JVM & AndroidX flags',
    content: gradleProperties,
  },
  {
    path: '.gitignore',
    language: 'gitignore',
    category: 'root',
    summary: 'Ignores build outputs, local properties, and keystores',
    content: gitignoreRaw ? androidGitignore : androidGitignore,
  },
  {
    path: 'README.md',
    language: 'markdown',
    category: 'root',
    summary: 'Setup, GitHub secrets, and release instructions',
    content: readmeMd,
  },
  {
    path: 'FLUIX_PROMPT.md',
    language: 'markdown',
    category: 'root',
    summary: 'Project specification reference (v1.2)',
    content: fluixPromptMd,
  },
  {
    path: '.github/workflows/release.yml',
    language: 'yaml',
    category: 'ci',
    summary: 'Rolling "latest" release + workflow artifacts (APK + OTA web bundle + version.json)',
    content: releaseYml,
  },
  {
    path: 'app/build.gradle.kts',
    language: 'kotlin',
    category: 'root',
    summary: 'App module config (Compose BOM 2024.09.00, BuildConfig metadata, signing)',
    content: appBuildGradleKts,
  },
  {
    path: 'app/proguard-rules.pro',
    language: 'properties',
    category: 'root',
    summary: 'R8 keep rules for release builds',
    content: proguardRulesPro,
  },
  {
    path: 'app/src/main/AndroidManifest.xml',
    language: 'xml',
    category: 'manifest_res',
    summary: 'Separate taskAffinity for MainActivity & HomeActivity, PinActivity, WebActivity, CrashActivity',
    content: androidManifestXml,
  },
  {
    path: 'app/src/main/assets/web/index.html',
    language: 'html',
    category: 'web',
    summary: 'OTA "What\'s New" page loaded by WebActivity with query params',
    content: webIndexHtml,
  },
  {
    path: 'app/src/main/res/values/strings.xml',
    language: 'xml',
    category: 'manifest_res',
    summary: 'Application display name',
    content: stringsXml,
  },
  {
    path: 'app/src/main/res/values/themes.xml',
    language: 'xml',
    category: 'manifest_res',
    summary: 'App themes including transparent wallpaper-backed Home theme',
    content: themesXml,
  },
  {
    path: 'app/src/main/res/drawable/ic_launcher_foreground.xml',
    language: 'xml',
    category: 'manifest_res',
    summary: 'Sharp black 4-point star adaptive icon foreground',
    content: icLauncherForegroundXml,
  },
  {
    path: 'app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml',
    language: 'xml',
    category: 'manifest_res',
    summary: 'Adaptive launcher icon (pure white background + black 4-point star)',
    content: icLauncherXml,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/Prefs.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'SharedPreferences wrapper, shortcutPinningEnabled, usage counts, pins, JSON backup/restore',
    content: prefsKt,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/PinActivity.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'Handles CONFIRM_PIN_SHORTCUT via LauncherApps.PinItemRequest when enabled',
    content: pinActivityKt,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/CrashHandler.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'Uncaught exception handler + :crash stack trace viewer with copy button',
    content: crashHandlerKt,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/WebActivity.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'WebView that loads filesDir/web_ota first, then bundled asset index.html',
    content: webActivityKt,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/Updater.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'Animated GitHub OTA updater (version.json + zip-slip safe fluix-web-bundle.zip) + UpdateSection',
    content: updaterKt,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/Extra.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'System-wide motion helpers, ShortcutPinningSection, PrivateAppsSection, LookAndMotionSection, BackupSection',
    content: extraKt,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/MainActivity.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'Animated Welcome -> Loading -> Main Menu hub with sub-screen navigation',
    content: mainActivityKt,
  },
  {
    path: 'app/src/main/java/com/fluix/launcher/HomeActivity.kt',
    language: 'kotlin',
    category: 'kotlin',
    summary: 'Minimalist launcher: animated search/quick-settings, full-color app drawer, blur, Private BiometricPrompt, pins',
    content: homeActivityKt,
  },
];
