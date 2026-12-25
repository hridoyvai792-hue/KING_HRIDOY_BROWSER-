# KING HRIDOY BROWSER — Android Kotlin Project

4-panel multi-profile isolated WebView browser built in Kotlin with ViewBinding, Material Components, AndroidX WebKit (`ProfileStore`), WebRTC media permission forwarding, and AudioManager speaker routing. Launches directly into the 4-panel browser view with **no lock screen, no PIN, and no password**.

---

## 1. Prerequisites
- **Android Studio Ladybug (2024.2+)** or newer
- **JDK 17** (bundled with Android Studio)
- **Android SDK 35** (Platform 35 + Build-Tools 35.0.0)
- Device/Emulator with **Android WebView 119+** recommended for native `MULTI_PROFILE` isolation

---

## 2. Step-by-Step Build Commands (Debug & Release APK)

### Option A — Android Studio
1. Extract the downloaded ZIP into a folder such as `KING-HRIDOY-BROWSER`.
2. Open Android Studio -> **Open** -> select the folder containing `settings.gradle.kts`.
3. Let Gradle sync (downloads AGP 8.7.3, Kotlin 2.0.21, `androidx.webkit:1.12.1`, and Coil 2.7.0).
4. Run **Build -> Build Bundle(s) / APK(s) -> Build APK(s)** for Debug, or **Generate Signed Bundle / APK...** for Release.

### Option B — Command Line (Gradle)
If the wrapper JAR is not yet initialized, run `gradle wrapper --gradle-version 8.9` once, then:

```bash
# 1. Clean & compile Debug APK
./gradlew clean assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# 2. Install directly on a connected Android device via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk

# 3. Compile Release APK (minified & resource-shrunk)
./gradlew assembleRelease
# Output: app/build/outputs/apk/release/app-release-unsigned.apk

# 4. Generate a signing keystore (one-time)
keytool -genkey -v -keystore release-key.jks \
  -alias mc-hridoy-key -keyalg RSA -keysize 2048 -validity 10000

# 5. Align & sign Release APK (using Android SDK build-tools)
$ANDROID_HOME/build-tools/35.0.0/zipalign -v -p 4 \
  app/build/outputs/apk/release/app-release-unsigned.apk \
  app/build/outputs/apk/release/mc-hridoy-browser-aligned.apk

$ANDROID_HOME/build-tools/35.0.0/apksigner sign \
  --ks release-key.jks --ks-key-alias mc-hridoy-key \
  --out app/build/outputs/apk/release/mc-hridoy-browser-release.apk \
  app/build/outputs/apk/release/mc-hridoy-browser-aligned.apk
```

---

## 3. Synchronized RED / BLUE LED Controller (`LedSyncController.kt`)
All 4 browser panels share **one centralized main-looper state machine** so Red and Blue are never ON simultaneously and every panel updates in the same UI frame:
- **RED ON:** `500ms` (Red bulb lit + subtle red glass border)
- **ALL OFF:** `150ms` (both bulbs OFF + neutral cyan glass border)
- **BLUE ON:** `500ms` (Blue bulb lit + blue glass border)
- **ALL OFF:** `150ms` (both bulbs OFF + neutral cyan glass border)
- **Lifecycle safety:** Starts cleanly in `MainActivity.onResume()` / `onStart()` and removes all pending callbacks in `onPause()` / `onStop()` / `onDestroy()` to prevent leaks and resume reliably after the screen turns off and back on.

---

## 4. Multi-Profile WebView Isolation Architecture
Each panel (`ID 1`, `ID 2`, `ID 3`, `ID 4`, `ID 5`) uses **AndroidX WebKit `ProfileStore`** (`WebViewCompat.setProfile`) when `WebViewFeature.MULTI_PROFILE` is supported (Chromium WebView 119+):
- `profile_id_1`, `profile_id_2`, `profile_id_3`, `profile_id_4`, `profile_id_5`
- Each profile maintains its own **isolated CookieManager, WebStorage (localStorage / IndexedDB), and ServiceWorkerController**.
- **Limitation on older Android WebView (<119)**: Devices without `MULTI_PROFILE` share a single underlying Chromium cookie jar and storage partition across all `WebView` instances inside the same process. On those devices, the app logs a fallback warning and clears the shared `CookieManager`/`WebStorage` when "Clear All 5 Sessions" is tapped. To guarantee isolation on older Android builds, update **Android System WebView** from the Play Store.

---

## 4. Messenger DOM & WebRTC Limitations in Android WebView
1. **Dynamic Obfuscated DOM Selectors**: Messenger Web (`https://www.messenger.com/`) periodically updates React class names and `aria-label` attributes. `PanelSessionManager.buildCallScript()` and `buildEndCallScript()` use resilient multi-selector heuristics (`aria-label*="voice call"`, `"audio call"`, `"video call"`, `"end call"`, `"leave"`, `"hang up"`, etc.) and work best when a conversation thread is already open in each panel.
2. **Simultaneous 4-Way WebRTC Audio**: Running 4 concurrent Messenger WebRTC calls inside a single Android app shares one hardware microphone pipeline and one audio output route (`AudioManager.MODE_IN_COMMUNICATION`). Some Android OEMs allow only a single active `AudioRecord` consumer at a time; newer Android 10+ devices handle concurrent capture differently depending on HAL policy.
3. **Echo Cancellation & Speakerphone Routing**: Hardware acoustic echo cancellation (AEC) may attenuate audio when 4 panels play simultaneously through the loudspeaker. Using wired/Bluetooth headphones or muting idle panels (`MIC OFF`) gives the cleanest audio quality.
4. **Desktop Web Mode & Messenger Calling UI**: Messenger's mobile web layout hides direct voice/video calling controls behind "Open in Messenger app" prompts. Desktop Web Mode (ON by default) sends a desktop Chrome User-Agent with `useWideViewPort = true` and `loadWithOverviewMode = true` so the full web calling controls appear.
5. **Runtime Permissions**: Both Android runtime permissions (`RECORD_AUDIO`, `CAMERA`) AND `WebChromeClient.onPermissionRequest()` must grant the request for WebRTC `getUserMedia()` to succeed.
6. **Memory Usage**: 4 simultaneous desktop Chromium renderer views typically consume 500 MB–1.2 GB RAM. Devices with 6 GB+ RAM perform best when all 4 panels run active media calls.
7. **Clear Session Scope**: On WebView 119+, clearing all 4 sessions deletes every profile's cookies, `WebStorage`, and cache individually via `ProfileStore`. On older devices, clearing wipes the single shared WebView cookie jar.
