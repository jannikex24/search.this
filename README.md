<div align="center">

# SearchThis 🔍
### The Ultimate Floating Taskbar & Universal Instant Search for Android

[![Platform](https://img.shields.io/badge/Platform-Android%205.0%2B%20(API%2021)-3DDC84?style=for-the-badge&logo=android&logoColor=white)]()
[![Target SDK](https://img.shields.io/badge/Target%20SDK-35-007ACC?style=for-the-badge&logo=android&logoColor=white)]()
[![Kotlin](https://img.shields.io/badge/Language-Kotlin%20100%25-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)]()
[![Build & Release](https://img.shields.io/badge/Build-GitHub%20Actions%20CI-2088FF?style=for-the-badge&logo=github-actions&logoColor=white)]()
[![Architecture](https://img.shields.io/badge/Performance-O(1)%20Caching%20%7C%20Coroutines-FF6F00?style=for-the-badge)]()

*SearchThis turns your Android device into a productivity powerhouse with a sleek, translucent floating taskbar that gives you instant, zero-lag access to all your apps, contacts, and web searches right over any open app.*

</div>

---

## 🌟 Visual Showcase

<div align="center">
  <table>
    <tr>
      <td align="center" width="33%"><b>Floating Taskbar & Search</b></td>
      <td align="center" width="33%"><b>Instant Unified Results</b></td>
      <td align="center" width="33%"><b>Quick Widget Access</b></td>
    </tr>
    <tr>
      <td align="center">
        <img src="app/src/main/res/drawable/taskbar_design_verlauf_dark.png" width="220" alt="Taskbar Preview" />
      </td>
      <td align="center">
        <img src="app/src/main/res/drawable/setting_result.png" width="220" alt="Search Results" />
      </td>
      <td align="center">
        <img src="app/src/main/res/drawable/example_appwidget.png" width="220" alt="Widget Preview" />
      </td>
    </tr>
  </table>
</div>

---

## ✨ Key Features

### ⚡ Instant Floating Taskbar (`OverlayService`)
- **Access Anywhere:** Swipe or trigger the overlay from over any running app without losing your current context.
- **Flawless Drag Usability (`DraggableOverlayLayout`):** Grab and drag the taskbar smoothly across the screen from the top handle or anywhere on the bar padding. Thanks to intelligent `onInterceptTouchEvent` handling, tapping inside the search field never triggers accidental window moves, and typing/cursor placement is 100% responsive.
- **Glassmorphic & Customizable:** Sleek translucent design featuring soft rounded corners and smooth open/close animations.

### ⭐ Multi-Page Pinned Favorites (`FavoritePagesAdapter`)
- **Pagination & Snap Helper:** Swipe horizontally through organized pages of your most-used apps with dynamic page indicators (`pageIndicatorContainer`).
- **Instant $O(1)$ Lookup:** Powered by an in-memory `HashSet` cache, favorite checkups happen in constant time without Main-Thread lag.

### 🔍 Unified Lightning Search Engine (`SearchResultAdapter`)
- **Multi-Source Indexing:** Type any query to simultaneously filter through **Installed Apps**, **System Contacts**, and **Web Queries**.
- **Asynchronous Coroutine Engine:** Heavy queries and `PackageManager` lookups are offloaded completely to `Dispatchers.IO`, ensuring the UI stays butter-smooth even during high-frequency typing (`afterTextChanged`).

### 🛠️ Deep Customization (`SettingsActivity`)
- **Auto-Keyboard Pop-Up:** Toggle whether the soft keyboard automatically springs up when the overlay opens (`isAutoKeyboardEnabled`).
- **Custom Positioning:** Automatically remembers your last dragged vertical window coordinate (`overlay_y_position`) across restarts.

---

## 🏗️ Technical Architecture & Performance Highlights

This repository has been engineered to strict modern Android standards with zero bloat:

| Technical Highlight | Description |
| :--- | :--- |
| **`DraggableOverlayLayout`** | Subclasses `FrameLayout` and overrides `ViewGroup.onInterceptTouchEvent` to clearly separate `ACTION_DOWN` taps (for `EditText` typing) from vertical `ACTION_MOVE` gestures (`dy > touchSlop`) that smoothly update `WindowManager.LayoutParams.y`. |
| **$O(1)$ Favorites Lookup** | Replaced $O(N)$ `SharedPreferences` iterations inside active search loops with an in-memory `cachedFavoritesSet`, eliminating frame drops. |
| **Zero-Blocking IPC** | App icon loading, title formatting, and cache invalidation run entirely off the Main-Thread via `CoroutineScope(Dispatchers.IO)`. |
| **Memory & Animator Security** | Strict cleanup of all `VideoView` players (`WelcomeFragment`, setup tutorials) inside `onDestroyView()`, preventing `SurfaceView` and `ObjectAnimator` memory leaks. |
| **Lean Package Footprint** | Purged 48+ MB of duplicate raw video assets (`raw-en-notnight/`) and stripped unused compose/boilerplate dependencies. |

---

## 🚀 Download & Installation

### Option 1: Automated 1-Click Install via GitHub Releases (Recommended)
Every time a new release is published, our automated GitHub Actions workflow (`.github/workflows/release-apk.yml`) builds and attaches a ready-to-install debug signed APK:
1. Navigate to the [Releases page](../../releases) of this repository.
2. Download the latest **`Searchthis-<version>.apk`** asset (e.g. `Searchthis-v1.0.1.apk`).
3. Open on your Android device (`API 21+`) and install instantly — no custom certificates or manual signing required!

### Option 2: Build Locally from Source
Make sure you have [Android Studio](https://developer.android.com/studio) and JDK 17+ installed:

```bash
# 1. Clone the repository
git clone https://github.com/jannikex24/search.this.git
cd search.this

# 2. Build the installable Debug APK via Gradle
./gradlew assembleDebug

# 3. Install directly to your connected Android device via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## 🔐 Permissions Required

To deliver its floating productivity experience, SearchThis requests minimal required system permissions:

- **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`):** Required by `OverlayService` to display the floating taskbar on top of other running apps.
- **Read Contacts (`READ_CONTACTS` - Optional):** Requested gracefully on setup (`MainActivity`) so you can search and dial phone contacts directly from the unified search bar. If denied, the app continues to operate seamlessly for app & web search.

---

<div align="center">
  <b>Built with ❤️ using 100% Kotlin & Modern Android Practices.</b>
</div>
