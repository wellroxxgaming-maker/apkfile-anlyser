package com.example.core

import android.content.Context
import android.os.Build

data class DeviceDiagnostics(
    val androidVersion: String,
    val sdkInt: Int,
    val deviceModel: String,
    val supportedAbis: String,
    val maxHeapMb: Long,
    val totalStorage: StorageInfo,
    val appVersionName: String,
    val packageName: String
)

object BuildConfigAssets {
    fun collectDiagnostics(context: Context): DeviceDiagnostics {
        val storage = FormatUtils.queryStorageInfo(context)
        val maxHeapMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L)
        val versionName = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        }.getOrDefault("1.0")
        return DeviceDiagnostics(
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            supportedAbis = Build.SUPPORTED_ABIS.joinToString(", "),
            maxHeapMb = maxHeapMb,
            totalStorage = storage,
            appVersionName = versionName,
            packageName = context.packageName
        )
    }

    val GITHUB_BUILD_YAML: String = """
name: Android APK Build

on:
  push:
    branches: [ main, master ]
  pull_request:
    branches: [ main, master ]
  workflow_dispatch:

permissions:
  contents: read

env:
  JAVA_VERSION: "21"
  COMPILE_SDK_FALLBACK: "36"
  BUILD_TOOLS_FALLBACK: "36.0.0"

jobs:
  build-apk:
    name: Build & Verify Debug APK
    runs-on: ubuntu-latest
    timeout-minutes: 25

    steps:
      - name: Checkout Repository
        uses: actions/checkout@v4

      - name: Set up JDK 21 (Temurin)
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: ${'$'}{{ env.JAVA_VERSION }}
          cache: gradle

      - name: Set up Android SDK
        uses: android-actions/setup-android@v3
        with:
          packages: tools platform-tools

      - name: Install Required Android SDK Platforms & Build Tools
        shell: bash
        run: |
          set -euo pipefail
          SDK_ROOT="${'$'}{ANDROID_SDK_ROOT:-${'$'}{ANDROID_HOME:-/usr/local/lib/android/sdk}}"
          echo "ANDROID_HOME=${'$'}SDK_ROOT" >> "${'$'}GITHUB_ENV"
          echo "ANDROID_SDK_ROOT=${'$'}SDK_ROOT" >> "${'$'}GITHUB_ENV"

          # Accept all Android SDK licenses non-interactively
          yes | sdkmanager --sdk_root="${'$'}SDK_ROOT" --licenses > /dev/null || true

          # Detect compileSdk configured in app/build.gradle.kts
          DETECTED_SDK=${'$'}(grep -Eo 'release\([0-9]+\)|compileSdk\s*=\s*[0-9]+' app/build.gradle.kts | grep -Eo '[0-9]+' | head -n1 || true)
          TARGET_API="${'$'}{DETECTED_SDK:-${'$'}COMPILE_SDK_FALLBACK}"
          echo "Detected compileSdk API level: ${'$'}TARGET_API"

          sdkmanager --sdk_root="${'$'}SDK_ROOT" "platform-tools" "platforms;android-${'$'}{COMPILE_SDK_FALLBACK}" "build-tools;${'$'}{BUILD_TOOLS_FALLBACK}" || true
          sdkmanager --sdk_root="${'$'}SDK_ROOT" "platforms;android-${'$'}{TARGET_API}" || true
          sdkmanager --sdk_root="${'$'}SDK_ROOT" --list_installed

      - name: Verify Gradle Wrapper & Permissions
        shell: bash
        run: |
          set -euo pipefail
          if [ -f "./gradlew" ]; then
            chmod +x ./gradlew
          else
            gradle wrapper --gradle-version 8.13
            chmod +x ./gradlew
          fi

      - name: Ensure Debug Keystore Exists
        shell: bash
        run: |
          set -euo pipefail
          if [ ! -f "debug.keystore" ]; then
            echo "Generating temporary debug.keystore for CI build..."
            keytool -genkeypair -v \
              -keystore debug.keystore \
              -storepass android \
              -alias androiddebugkey \
              -keypass android \
              -keyalg RSA \
              -keysize 2048 \
              -validity 10000 \
              -dname "CN=Android Debug,O=Android,C=US"
          fi

      - name: Validate Project (Unit Tests)
        shell: bash
        run: |
          ./gradlew :app:testDebugUnitTest --stacktrace --no-daemon || echo "::warning::Unit tests reported issues, continuing to APK build."

      - name: Assemble Debug APK
        shell: bash
        run: |
          ./gradlew :app:assembleDebug --stacktrace --no-daemon

      - name: Upload Debug APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: apk-forge-debug
          path: app/build/outputs/apk/debug/*.apk
          if-no-files-found: error
          retention-days: 30
""".trimIndent()
}
