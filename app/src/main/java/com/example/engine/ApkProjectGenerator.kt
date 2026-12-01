package com.example.engine

import android.content.Context
import android.net.Uri
import java.io.File

data class ApkBuildConfig(
    val appName: String = "My Vikku WebApp",
    val packageId: String = "com.vikku.webapp",
    val versionName: String = "1.0.0",
    val versionCode: Int = 1,
    val splashBackgroundHex: String = "#0B1220",
    val splashTitle: String = "Loading...",
    val permInternet: Boolean = true,
    val permCamera: Boolean = false,
    val permLocation: Boolean = false,
    val permVibrate: Boolean = false,
    val customIconUri: Uri? = null
)

object ApkProjectGenerator {

    internal fun sanitizePackageId(raw: String): String {
        val cleaned = raw.trim().lowercase().replace(Regex("[^a-z0-9.]"), "")
        val segments = cleaned.split('.').filter { it.isNotBlank() }
        return if (segments.size >= 2) {
            segments.joinToString(".") { seg -> if (seg.first().isDigit()) "app$seg" else seg }
        } else {
            "com.vikku.webapp"
        }
    }

    internal fun sanitizeSplashHex(raw: String): String {
        val trimmed = raw.trim()
        return if (Regex("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$").matches(trimmed)) {
            trimmed
        } else {
            "#0B1220"
        }
    }

    fun generateAndroidWebViewProject(
        context: Context,
        sourceProjectDir: File,
        targetAndroidDir: File,
        config: ApkBuildConfig
    ): List<String> {
        val cleanPkg = sanitizePackageId(config.packageId)
        val pkgPath = cleanPkg.replace('.', '/')
        val safeSplashHex = sanitizeSplashHex(config.splashBackgroundHex)
        val generatedFiles = mutableListOf<String>()

        targetAndroidDir.mkdirs()

        // 1. Copy HTML/CSS/JS files into app/src/main/assets/www/
        val wwwDir = File(targetAndroidDir, "app/src/main/assets/www").apply { mkdirs() }
        sourceProjectDir.walkTopDown()
            .filter { it.isFile && !it.path.contains(".vikku_git_snapshot") && !it.path.contains("android_apk_out") }
            .forEach { src ->
                val rel = src.relativeTo(sourceProjectDir).path
                val dest = File(wwwDir, rel)
                dest.parentFile?.mkdirs()
                src.copyTo(dest, overwrite = true)
                generatedFiles.add("app/src/main/assets/www/$rel")
            }

        // 2. settings.gradle.kts & root build.gradle.kts
        File(targetAndroidDir, "settings.gradle.kts").writeText(
            """pluginManagement {
    repositories {
        google()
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
rootProject.name = "${config.appName.replace("\"", "")}"
include(":app")
""".trimIndent()
        )
        generatedFiles.add("settings.gradle.kts")

        File(targetAndroidDir, "build.gradle.kts").writeText(
            """plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
}
""".trimIndent()
        )
        generatedFiles.add("build.gradle.kts")

        File(targetAndroidDir, "gradle.properties").writeText(
            """org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
""".trimIndent()
        )
        generatedFiles.add("gradle.properties")

        // 3. app/build.gradle.kts
        val appDir = File(targetAndroidDir, "app").apply { mkdirs() }
        File(appDir, "build.gradle.kts").writeText(
            """plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "$cleanPkg"
    compileSdk = 35

    defaultConfig {
        applicationId = "$cleanPkg"
        minSdk = 24
        targetSdk = 35
        versionCode = ${config.versionCode}
        versionName = "${config.versionName}"
    }

    buildTypes {
        release {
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
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.webkit:webkit:1.11.0")
}
""".trimIndent()
        )
        generatedFiles.add("app/build.gradle.kts")

        // 4. AndroidManifest.xml with selected permissions
        val perms = buildString {
            if (config.permInternet) appendLine("""    <uses-permission android:name="android.permission.INTERNET" />""")
            if (config.permCamera) appendLine("""    <uses-permission android:name="android.permission.CAMERA" />""")
            if (config.permLocation) appendLine("""    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />""")
            if (config.permVibrate) appendLine("""    <uses-permission android:name="android.permission.VIBRATE" />""")
        }
        val resDir = File(appDir, "src/main/res").apply { mkdirs() }
        val drawableDir = File(resDir, "drawable").apply { mkdirs() }
        if (config.customIconUri != null) {
            runCatching {
                context.contentResolver.openInputStream(config.customIconUri)?.use { input ->
                    File(drawableDir, "app_icon.png").outputStream().use { out -> input.copyTo(out) }
                }
            }
        }
        val iconAttr = if (File(drawableDir, "app_icon.png").exists()) "@drawable/app_icon" else "@android:drawable/sym_def_app_icon"

        File(appDir, "src/main/AndroidManifest.xml").apply { parentFile?.mkdirs() }.writeText(
            """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
$perms
    <application
        android:allowBackup="true"
        android:icon="$iconAttr"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@style/Theme.AppCompat.DayNight.NoActionBar">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:configChanges="orientation|screenSize|keyboardHidden">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
""".trimIndent()
        )
        generatedFiles.add("app/src/main/AndroidManifest.xml")

        File(resDir, "values/strings.xml").apply { parentFile?.mkdirs() }.writeText(
            """<resources>
    <string name="app_name">${config.appName.replace("<", "&lt;").replace("&", "&amp;")}</string>
</resources>
""".trimIndent()
        )
        generatedFiles.add("app/src/main/res/values/strings.xml")

        // 5. MainActivity.kt WebView host with splash overlay
        val javaDir = File(appDir, "src/main/java/$pkgPath").apply { mkdirs() }
        File(javaDir, "MainActivity.kt").writeText(
            """package $cleanPkg

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.webkit.WebViewAssetLoader

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this)
        webView = WebView(this)
        val splash = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("$safeSplashHex"))
            addView(TextView(context).apply {
                text = "${config.splashTitle.replace("\"", "")}"
                setTextColor(Color.WHITE)
                textSize = 20f
                gravity = Gravity.CENTER
            })
        }

        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
        }
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                return assetLoader.shouldInterceptRequest(request.url)
            }
            override fun onPageFinished(view: WebView?, url: String?) {
                splash.visibility = View.GONE
            }
        }
        root.addView(webView)
        root.addView(splash)
        setContentView(root)
        webView.loadUrl("https://appassets.androidplatform.net/assets/www/index.html")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })
    }
}
""".trimIndent()
        )
        generatedFiles.add("app/src/main/java/$pkgPath/MainActivity.kt")

        // 6. GitHub Actions workflow (.github/workflows/build.yml)
        val workflowDir = File(targetAndroidDir, ".github/workflows").apply { mkdirs() }
        File(workflowDir, "build.yml").writeText(
            """name: Build Android APK

on:
  push:
    branches: [ main, master ]
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '17'
      - uses: android-actions/setup-android@v3
      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.7'
      - name: Build Debug APK
        run: gradle assembleDebug --no-daemon
      - name: Upload APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: app-debug-apk
          path: app/build/outputs/apk/debug/*.apk
          if-no-files-found: error
""".trimIndent()
        )
        generatedFiles.add(".github/workflows/build.yml")

        return generatedFiles
    }
}
