<p align="center">
  <img src="docs/logo.jpg" width="140" alt="Z Archive IOS Logo" />
</p>

<h1 align="center">Z Archive IOS — File Manager Liquid</h1>

<p align="center">
  <strong>Classic ZArchiver layout & workflow enhanced with iOS-style Liquid Glass UI, fluid scroll/click animations, and a dedicated Liquid Glass & Animation customization menu.</strong>
</p>

- **App Name:** `Z Archive IOS`
- **Package Name:** `com.zarchive.ios`
- **Repository:** `File-Manager-Liquid`
- **Min / Target SDK:** `23` (Android 6.0) / `35` (Android 15)
- **Language:** Kotlin + XML Views + Material 3

---

## ✨ Features

### Exact ZArchiver Workflow (No Extra Bottom Dock or Clutter)
- Classic ActionBar with folder title (`▾` quick navigation & favorites) + full path subtitle
- Top-right controls: **Search**, **View mode / Sort**, **Multi-select**, **Overflow menu** (`Settings`, `About`, `Exit`)
- Optional **Two tabs** mode in `Settings → Interface`
- **3 view modes:** Detailed, Compact, Grid
- Classic right-bottom circular **`+` FAB** expanding to *New folder*, *New file*, *Create archive*
- Full file operations: Browse, Copy, Cut/Move, Paste, Rename, Delete, Hidden files toggle, Thumbnails, MD5 checksum & File Info

### Real Archive Engine (Open-Source Libraries)
- **Create:** `ZIP` (levels 0–9, AES password encryption, split volumes), `7Z`, `TAR`, `TAR.GZ`, `TAR.BZ2`, `TAR.XZ`, `TAR.ZST`
- **List / Extract / Test:** `ZIP`, `7Z`, `RAR`, `TAR`, `GZ`, `BZ2`, `XZ`, `ZST`, `JAR`, `APK`, `APKS`, `XAPK`, `APKM`
- Zip-slip path traversal protection
- Background `ForegroundService` (`FileOpsService`) with live notification progress & Cancel action

### Built-in Tools
- **APK & Split-APK Installer** (`.apk`, `.apks`, `.xapk`, `.apkm` via `PackageInstaller`)
- **Text / Code Editor** with line numbers, word wrap, keyword highlighting & charset switcher
- **Image Viewer** with pinch-to-zoom & pan
- **Shizuku & Root** helper (`Android/data` & `Android/obb`)

### 🧊 Liquid Glass & Animation Settings
Added right inside `Settings → Liquid Glass & Animation` with a **live preview card**:
- **Quick Presets:** `iOS Liquid`, `Ultra Glass`, `Minimal Smooth`, `Battery Saver`
- **Liquid Glass Surface:** On/Off toggle, Blur Intensity (`0–32`), Opacity (`15%–90%`), Specular Rim Brightness, Corner Radius
- **Liquid Bar:** Edge-to-Edge Glass (Classic ZArchiver) or Floating Glass Pill, Bar Height, Dynamic Scroll Response, Specular Shimmer Sweep
- **Scroll Animations:** `Spring Cascade`, `Slide Up`, `Scale In`, `Fade`, `Off` + Elastic Overscroll
- **Click & Transition Animations:** `Liquid Press + Ripple`, `Press Scale`, `Glow Bounce`, `Ripple Only`, Animation Speed (`0.5x–2.0x`), Fluid Dialog Transitions, Haptic Feedback

---

## 🛠️ Build APK

### Automatic (GitHub Actions)
Push to `main` (or run **Actions → Build Android APK → Run workflow**) to download the compiled `Z-Archive-IOS-debug-apk` artifact automatically.

### Local (Android Studio)
1. Open the `File-Manager-Liquid` folder in Android Studio.
2. Sync Gradle (`JDK 17`, `Android SDK 35`).
3. Run or build **Debug APK**.

---

## 📂 Project Structure
```
app/src/main/java/com/zarchive/ios/
├── app/ZArchiveApp.kt
├── archive/ArchiveEngine.kt
├── editor/TextEditorActivity.kt
├── glass/
│   ├── LiquidGlassConfig.kt
│   ├── LiquidGlassDrawable.kt
│   ├── LiquidGlassHelper.kt
│   └── LiquidAnimationHelper.kt
├── installer/InstallApkActivity.kt
├── io/
│   ├── FileClipboard.kt
│   └── PrivilegedStorage.kt
├── model/FileItem.kt
├── service/FileOpsService.kt
├── ui/
│   ├── MainActivity.kt
│   ├── FileAdapter.kt
│   ├── SettingsActivity.kt
│   ├── ExtractActivity.kt
│   ├── SelectFileActivity.kt
│   └── AboutActivity.kt
├── util/FormatUtils.kt
└── viewer/ImageViewerActivity.kt
```

## License & Notice
This is an independent Kotlin reimplementation inspired by classic file manager/archiver workflows. No proprietary code or binaries are included. Open-source libraries used: `zip4j`, `Apache Commons Compress`, `XZ for Java`, `zstd-jni`, `junrar`, `Shizuku API`, and `AndroidX / Material Components`.
