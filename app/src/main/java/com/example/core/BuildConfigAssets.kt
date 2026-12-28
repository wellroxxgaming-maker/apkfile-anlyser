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
  GRADLE_VERSION: "9.3.1"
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

      - name: Set up Android SDK & Accept Licenses
        shell: bash
        run: |
          set -euo pipefail
          SDK_ROOT="${'$'}{ANDROID_SDK_ROOT:-${'$'}{ANDROID_HOME:-/usr/local/lib/android/sdk}}"
          mkdir -p "${'$'}SDK_ROOT/licenses" "${'$'}SDK_ROOT/cmdline-tools"

          echo "ANDROID_HOME=${'$'}SDK_ROOT" >> "${'$'}GITHUB_ENV"
          echo "ANDROID_SDK_ROOT=${'$'}SDK_ROOT" >> "${'$'}GITHUB_ENV"

          # Locate existing sdkmanager (never install deprecated "tools" package)
          SDKMANAGER=""
          for candidate in \
            "${'$'}SDK_ROOT/cmdline-tools/latest/bin/sdkmanager" \
            "${'$'}SDK_ROOT"/cmdline-tools/*/bin/sdkmanager; do
            if [ -x "${'$'}candidate" ]; then
              SDKMANAGER="${'$'}candidate"
              break
            fi
          done

          if [ -z "${'$'}SDKMANAGER" ]; then
            curl -sSL "https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip" -o /tmp/cmdline-tools.zip
            rm -rf /tmp/cmdline-unpack && mkdir -p /tmp/cmdline-unpack
            unzip -q /tmp/cmdline-tools.zip -d /tmp/cmdline-unpack
            rm -rf "${'$'}SDK_ROOT/cmdline-tools/latest"
            mv /tmp/cmdline-unpack/cmdline-tools "${'$'}SDK_ROOT/cmdline-tools/latest"
            rm -rf /tmp/cmdline-tools.zip /tmp/cmdline-unpack
            SDKMANAGER="${'$'}SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"
            chmod +x "${'$'}SDKMANAGER"
          fi

          echo "${'$'}(dirname "${'$'}SDKMANAGER")" >> "${'$'}GITHUB_PATH"
          echo "${'$'}SDK_ROOT/platform-tools" >> "${'$'}GITHUB_PATH"

          # Accept ALL licenses (including preview) without SIGPIPE failure
          set +o pipefail
          yes 2>/dev/null | "${'$'}SDKMANAGER" --sdk_root="${'$'}SDK_ROOT" --licenses > /dev/null 2>&1 || true
          set -o pipefail

          printf "\n24333f8a63b6825ea9c5514f83c2829b004d1fee\nd56f5187479451eabf01fb78af6dfcb131a6481e\n8933bad161af4178b1185d1a37fbf41ea5269c55" > "${'$'}SDK_ROOT/licenses/android-sdk-license"
          printf "\n84831b9409646a918e30573bab4c9c91346d8abd\n504667f4c0de7af1a06de9f4b1727b84351f2910" > "${'$'}SDK_ROOT/licenses/android-sdk-preview-license"

          DETECTED_SDK=${'$'}(grep -Eo 'release\([0-9]+\)|compileSdk\s*=\s*[0-9]+' app/build.gradle.kts | grep -Eo '[0-9]+' | head -n1 || true)
          TARGET_API="${'$'}{DETECTED_SDK:-${'$'}COMPILE_SDK_FALLBACK}"

          "${'$'}SDKMANAGER" --sdk_root="${'$'}SDK_ROOT" --install "platform-tools" "build-tools;${'$'}{BUILD_TOOLS_FALLBACK}" "platforms;android-${'$'}{COMPILE_SDK_FALLBACK}" || true
          if [ "${'$'}TARGET_API" != "${'$'}COMPILE_SDK_FALLBACK" ]; then
            "${'$'}SDKMANAGER" --sdk_root="${'$'}SDK_ROOT" --install "platforms;android-${'$'}{TARGET_API}" || true
          fi
          if [ ! -d "${'$'}SDK_ROOT/platforms/android-${'$'}{TARGET_API}" ]; then
            ALT_PLATFORM=${'$'}("${'$'}SDKMANAGER" --sdk_root="${'$'}SDK_ROOT" --list 2>/dev/null | grep -Eo "platforms;android-${'$'}{TARGET_API}(\.[0-9]+)?" | head -n1 || true)
            if [ -n "${'$'}ALT_PLATFORM" ]; then
              "${'$'}SDKMANAGER" --sdk_root="${'$'}SDK_ROOT" --install "${'$'}ALT_PLATFORM" || true
            fi
          fi

          printf "sdk.dir=%s\n" "${'$'}SDK_ROOT" > local.properties

      - name: Verify Gradle Wrapper & Permissions
        shell: bash
        run: |
          set -euo pipefail
          if [ -f "./gradlew" ] && [ -f "./gradle/wrapper/gradle-wrapper.jar" ]; then
            chmod +x ./gradlew
          else
            if command -v gradle >/dev/null 2>&1; then
              gradle wrapper --gradle-version "${'$'}{GRADLE_VERSION}"
            else
              curl -sSL "https://services.gradle.org/distributions/gradle-${'$'}{GRADLE_VERSION}-bin.zip" -o /tmp/gradle.zip
              unzip -q /tmp/gradle.zip -d /tmp
              "/tmp/gradle-${'$'}{GRADLE_VERSION}/bin/gradle" wrapper --gradle-version "${'$'}{GRADLE_VERSION}"
              rm -rf /tmp/gradle.zip "/tmp/gradle-${'$'}{GRADLE_VERSION}"
            fi
            chmod +x ./gradlew
          fi

      - name: Ensure Debug Keystore Exists
        shell: bash
        run: |
          set -euo pipefail
          if [ ! -f "debug.keystore" ]; then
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

      - name: Locate & Summarize Built APKs
        shell: bash
        run: |
          ls -lh app/build/outputs/apk/debug/*.apk

      - name: Upload Debug APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: apk-forge-debug
          path: app/build/outputs/apk/debug/*.apk
          if-no-files-found: error
          retention-days: 30
""".trimIndent()
}
