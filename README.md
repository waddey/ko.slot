<p align="center"><img src=".github/resources/ko-slot-dark.png" alt="ko.slot Modern Kotlin Console — Dark Mode (1280×960)" width="100%"></p>

# ko.slot — Modern Kotlin Console

**An ultra-lightweight, pure-Kotlin console frontend for Android handhelds — powered by [slot. for Android](https://github.com/Baggio94/slot-for-android)'s built-in libretro cores.**

[![Download v4.3.6-modern (APK)](https://img.shields.io/badge/Download-v4.3.6--modern%20(ko.slot)-38BDF8?style=for-the-badge&logo=kotlin&logoColor=white)](https://github.com/waddey/ko.slot/releases/download/v4.3.6-modern/ko-slot-4.3.6-modern-arm64.apk)
[![All Releases](https://img.shields.io/badge/Releases-GitHub-161920?style=for-the-badge&logo=github&logoColor=white)](https://github.com/waddey/ko.slot/releases)

---

## Why `ko.slot`?

Originally forked from `slot. for Android` as a low-RAM build for **3 GB RAM handhelds** (such as the **Ayaneo Pocket Air Mini** — MT8185V, 1280×960, GammaOS Next Lite), **`ko.slot`** has evolved into a **pure-Kotlin Minimal Flat Dark console OS** with zero OpenGL overhead while browsing.

When you are on the home screen, **OpenGL ES stays completely off (0 FPS idle, zero polling loop)** — saving RAM and battery life. The native libretro engine wakes lazily *only* when you press Confirm to play a game, launching straight into the core and returning cleanly to Kotlin on exit.

## Screenshots

| Light Mode | AMOLED Black | 2-Pane Settings |
| :---: | :---: | :---: |
| <img src=".github/resources/ko-slot-light.png" alt="ko.slot Light Mode" width="100%"> | <img src=".github/resources/ko-slot-amoled.png" alt="ko.slot AMOLED Black" width="100%"> | <img src=".github/resources/ko-slot-settings.png" alt="ko.slot 2-Pane Settings with live update progress" width="100%"> |

---

### Key Highlights (`v4.3.6-modern`)
- **Safer Duplicate ROM Removal (`Settings → Advanced`)**
  - Fixed favorite/recent matching against portable `GameKeys` names, added local `Saves/` and `States/` inspection so saved ROMs are always kept, protected every marked copy when multiple variants exist, and preserved multi-disc (`Disc 1`/`Disc 2`), multi-side (`Side A`/`Side B`), fan-translation (`[T+Eng]`, `(English)`), and ROM-hack variants.
- **In-Game Restart & Exit Reliability**
  - Guarded **Restart Game** against stale delayed relaunches when exiting early, routed **Exit Game** hotkeys through the full Home exit flow, and updated the Hide Game dialog path to **Settings → Advanced**.
- **CI, Tests & Default Branch Sync**
  - Synced `main` with `lowram`, fixed JNI bridge/Classic GL/modal-heading tests, and updated GitHub Actions release packaging for `ko-slot-<version>-arm64.apk`.

### Key Highlights (`v4.3.5-modern`)
- **Fixed Selected Cover Not Loading on Platform Switch**
  - Replaced single-target `inFlight` tracking in `ConsoleArtCache` with multi-waiter tracking so Android `GridView.measureScrapChild` can no longer steal the decode callback from the first visible card after switching platforms.
- **Android-Standard Circular App Icon**
  - Redesigned adaptive foreground/monochrome vectors into a clean circular medallion and regenerated all 10 `mdpi`–`xxxhdpi` circular `ic_launcher.png` / `ic_launcher_round.png` mipmaps.
- **Remove Duplicate ROMs (`Settings → Advanced`)**
  - Smart same-platform duplicate scanner (`DuplicateRomFinder`) that **always protects favorites, recents, and saves**, ranks clean/verified regions & revisions highest, previews `Keep` vs `Remove` + reclaimable MB, and asks for confirmation before deleting.
  - Added a dedicated **Advanced** tab in Settings housing **Remove Duplicate ROMs**, **Restore Hidden Games**, **Clear Thumbnail Cache**, and **Automatic Low-RAM Tier**.
- **Full Credits & Libraries Page**
  - Expanded **Credits & Libraries** to list every contributor, all 19 built-in libretro cores, Android/Kotlin libraries, Rust crates, fonts, and integrations — plus enabled unlimited lines and D-pad scrolling inside `SlotModalDialog`.

### Key Highlights (`v4.3.4-modern`)
- **Dynamic Filled Battery Icon & Customizable Status Bar**
  - Replaced the empty battery outline with a custom **`BatteryIconView`** whose inner bar fills proportionally from `0%`–`100%` (red `<= 15%`, amber `16–30%`, white/dark `> 30%`, green with centered bolt while charging).
  - Configure **Battery Indicator** (`Icon + %`, `Icon Only`, `Percentage Only`, or `Hidden`), **Show Wi-Fi Icon**, and **Show Bluetooth Icon** directly in **Settings → Display & UI** with live updates.
- **Full-Cover Ambient Stage Cards (Zero Cropping, Consistent Grid)**
  - New lightweight `CoverStageView` renders **100% of every game cover** (tall NES/GB/GBC/MD boxes, square GBA/PICO-8 labels, wide SNES carts, and app icons) at its true aspect ratio — zero cropped logos, titles, or box edges.
  - Each uniform rounded card stage generates a harmonious **2-tone diagonal ambient gradient** extracted from the cover's own palette (only 8 bytes per cached entry, zero blurred-bitmap RAM overhead) with a soft drop shadow and hairline rim tailored for **Dark**, **AMOLED Black**, and **Light** modes.
  - Added a translucent circular pill behind the gold Favorite star so it remains readable over any bright cover corner.

### Key Highlights (`v4.3.3-modern`)
- **Removed Classic Cartridge Power-On Animation Completely**
  - Fixed the 220 ms cartridge/slot flash (`screen_power < 1.0`) that still appeared when starting SNES and other console games. Kotlin UI mode now sets `screen_power = 1.0` immediately, always pushes `Draw::Game` directly, and renders flat black in `push_hold_scene` — zero cartridge animation anywhere.

### Key Highlights (`v4.3.2-modern`)
- **Kid & Adult Friendly UX**
  - **Kid-Safe Mode** (`Settings → System`, default `OFF`): Locks Settings behind a 1.5s hold of `START` and hides **Emulator Core** & **Hide Game** inside the Game Action Sheet so kids can play safely without accidentally changing cores or hiding games.
  - **Safe Confirmations:** Hiding a game asks for confirmation first (defaulting to **Keep Game**); **Reset All Shortcuts** requires a second tap to confirm.
  - **Restore Hidden Games** (`Settings → Library`): One tap brings back any hidden games.
  - **Restart Game** inside the Pause Menu for quick fresh boots without losing saves.
  - Larger **36 dp** top-bar touch targets, clean ellipsis on long titles, real per-game saved core display, and haptics that properly respect the **Navigation Haptics** toggle across every overlay.
- **Memory Leak Elimination & Lower Power Drain**
  - `WeakReference<ImageView>` + in-flight decode deduplication in `ConsoleArtCache` and `WeakReference<Toast>` in `SlotToast` prevent destroyed Activity leaks.
  - Full `onTrimMemory()` / `onLowMemory()` support + clearing thumbnail cache and pausing Home broadcast receivers while playing a game.
  - Stopped `rumblePulse` during pause menus, skipped unused Classic-UI background tasks/receivers in Kotlin mode, increased hover ROM-warm debounce (`350 ms` → `900 ms`), and eliminated per-keystroke `Recents` map allocations and redundant `GridAdapter` drawable allocations.
  - Cleaned up all `Handler` callbacks and remaining background executors in `onDestroy()` and `onDetachedFromWindow()`.
- **Updated Screenshots & `ko.slot` Branding**
  - Refreshed hero and gallery screenshots showcasing **Dark**, **Light**, **AMOLED Black**, and **2-Pane Settings** (with live update progress bar and clean UI).

### Key Highlights (`v4.3.1-modern`)
- **Instant Core Launch Fixes & No Loading Screen**
  - Fixed Game Boy (and all core) launch hangs caused by `DirectLaunch` / `GameReady` ordering races, stale shelf lookups, blocked `a_down_at` state, and swallowed launch errors.
  - Added a direct library fallback inside Rust `DirectLaunch` and prevented `GLSurfaceView` from dozing during core launch.
  - Removed the `"Loading <platform> core…"` veil completely — transitions cleanly over flat black straight into the running core, just like upstream `slot.`.
- **Guaranteed Escape Hatch & Automatic Recovery**
  - Pressing **`B` / `BACK` / `MODE` / `START + SELECT`** while a launch is starting immediately cancels it and returns cleanly to the home screen.
  - SAF errors, core open failures, and a 10-second launch watchdog automatically recover to the home screen with a clear toast instead of hanging.
- **`START + SELECT` Always Goes Home**
  - Pressing **`START + SELECT`** (in either press order, including any handheld extra/Space key mapped to `SELECT`) always returns Home from gameplay, pending launches, pause menus, settings, search, or action sheets.
- **Live Update Download Progress & Clean Settings UI**
  - Shows a live flat progress bar (`0%`–`100%`) and percentage counter inside **Settings → System → Check for Updates** (plus top-bar progress while downloading) and hides raw repository URLs from the UI.

### Key Highlights (`v4.3.0-modern`)
- **Dark, AMOLED Black & Light Theme Modes**
  - Switch live in **Settings → Display & UI → Theme** between **Dark** (`#0E1014`), true-black **AMOLED Black** (`#000000`), and crisp **Light** (`#F4F6FA`) — updating the home screen, settings, overlays, dialogs, toasts, and contrast-tuned platform accents instantaneously.
- **Brand-New `ko.slot` Icon & Full Rebrand**
  - Custom geometric **`ko.slot`** adaptive icon (slate console card, cyan slot bar & glowing dot), Material You monochrome layer, matching `#0E1014` splash background, top-bar brand mark, and refreshed PNG mipmaps (`mdpi`–`xxxhdpi`).
- **Real Android App Icons in Apps Section**
  - The **Apps** tab now renders crisp real launcher icons (`PackageManager.getApplicationIcon`) asynchronously inside the shared 12 MB cache with clean framing.
- **Bulletproof Soft Keyboard Auto-Hide**
  - Search stays non-focusable until explicitly opened; pressing any controller navigation button (`B`, `D-Pad`, `L1`/`R1`, `START`, `A`), launching a game, switching tabs, or opening Settings/Dialogs immediately dismisses the IME via both `WindowInsetsController` and `InputMethodManager`.
- **Universal Handheld & Controller Compatibility**
  - Brand-neutral **Controller Profiles** (`Auto-Detect`, `Xbox / PC`, `Nintendo`, `PlayStation (PS4/PS5)`, `Generic Handheld`) supporting **Retroid, Anbernic, Powkiddy, TrimUI, Miyoo, AYN Odin, Ayaneo, GPD, Steam Deck, ASUS ROG Ally, Lenovo Legion, Logitech G Cloud, Abxylute, Razer Kishi, Backbone, GameSir, 8BitDo, Xbox, PlayStation DualShock/DualSense, and Switch Pro**.
- **Improved Key Detection & Assignment**
  - **250 ms capture arm-delay guard** prevents accidental self-binding when opening capture modals.
  - **Stick-drift protection** (`0.72` threshold during capture) and **L2/R2 digital/analog deduplication**.
  - **Multi-key Extra / Quick Key assignment** (learn multiple handheld paddles/extra buttons).
  - Enhanced **Test Buttons** readout showing live mapping and recent 3-event history with `key`, `scan`, and `VID:PID`.
- **Pure Kotlin, Event-Driven UI (No Classic Cartridge UI)**
  - SteamOS / Analogue / Switch-inspired **Minimal Flat Dark** design (`#0E1014` ground, `#161920` flat cards, crisp `#E8EEF8` focus ring).
  - Zero Compose, zero idle `GLSurfaceView`, zero 100 ms polling loop while browsing; clock, Wi-Fi, and battery update via Android `BroadcastReceiver` events.
  - Every dialog, confirmation, RetroAchievements panel, and toast uses the same modern flat styling and SVG button prompts.
- **Adjustable Display & Icon Scaling**
  - Configure **Display & Icon Size** live in **Settings → Display & UI**: `Compact (85%)`, `Standard (100%)`, `Large (115%)`, or `Extra Large (130%)` — dynamically adjusting grid columns, card thumbnails, icons, labels, and footer prompts.
- **Selectable & Configurable Controller Profiles**
  - Choose **Auto-Detect**, **Ayaneo**, **Xbox**, **PlayStation (PS4 / PS5)**, **Nintendo**, or **Generic** in **Settings → Controls & Keys**.
  - **All-SVG Vector Icons** including dedicated PlayStation (`✕ ○ □ △`) and Xbox/Nintendo (`A B X Y`) button glyphs that **automatically swap** across the Home bar, Settings, Action Sheet, In-Game Pause Menu, Key Mapper, and dialogs whenever **Swap Menu Confirm / Back** is toggled.
- **Overhauled Hardware Key Detection & Ayaneo Space Support**
  - Activity-level `dispatchKeyEvent` / `dispatchGenericMotionEvent` interception eliminates swallowed or duplicated stick-to-D-pad `FLAG_FALLBACK` events.
  - Accurate controller classification (`VID:PID` + device filtering excluding touchpads/sensors/IMUs) and live hot-plug updates.
  - Configurable **Ayaneo Space / Extra Key** (`753`/`754` or any learned button via **Detect Space / Extra Key**) defaulting to **`SELECT`** everywhere — including `SELECT + X` (Pause Menu) and `SELECT + START` (Save & Exit) — sent directly as Player 1 input so separate keypad device IDs are never dropped by cores.
  - **Keymap schema v2** automatically migrates older saved configs by removing stale `753`/`754` entries from `MENU` / `PAUSE_MENU`.
- **Rock-Solid Stability (Zero Setup Crashes / "No Recent Items" Freezes)**
  - Removed process-killing Home-task restarts in `SlotHome` that triggered Android 14's launcher backoff.
  - Backgrounded ROM cache loading and serialized organizer writes off the UI thread; guarded all `view` / `vsyncCallback` / `GridAdapter` accesses.
- **Tiny RAM & Battery Footprint**
  - **Hard-Capped Thumbnail Cache:** 12 MB `RGB_565` `LruCache` (≤ 240 px) reading existing `Labels/<hash>.png` asynchronously with instant tinted SVG fallbacks.
  - **Automatic Low-RAM Tiering:** Reads `/proc/meminfo` `MemTotal` (`<= 2.2 GiB` Ultra `1.0×`, `<= 3.5 GiB` Balanced `4/3×`, `> 3.5 GiB` Full).

---

## Downloads

| Release | Package | Notes |
| --- | --- | --- |
| **[`v4.3.5-modern`](https://github.com/waddey/ko.slot/releases/tag/v4.3.5-modern)** *(Recommended)* | [APK (`fyi.slot.konkr`)](https://github.com/waddey/ko.slot/releases/download/v4.3.5-modern/ko-slot-4.3.5-modern-arm64.apk) · [`libslot_android.so`](https://github.com/waddey/ko.slot/releases/download/v4.3.5-modern/libslot_android.so) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v4.3.5-modern/SHA256SUMS.txt) | **Fixes selected cover load on platform switch**, **Android-standard circular app icon**, **Remove Duplicate ROMs** in new **Settings → Advanced** tab, and **full scrollable Credits & Libraries page**. |
| [`v4.3.4-modern`](https://github.com/waddey/ko.slot/releases/tag/v4.3.4-modern) | [APK (`fyi.slot.konkr`)](https://github.com/waddey/ko.slot/releases/download/v4.3.4-modern/ko-slot-4.3.4-modern-arm64.apk) · [`libslot_android.so`](https://github.com/waddey/ko.slot/releases/download/v4.3.4-modern/libslot_android.so) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v4.3.4-modern/SHA256SUMS.txt) | **Full-Cover Ambient Stage cards** (100% uncropped covers over color-matched 2-tone gradients), **proportional filled battery icon** (with charging bolt), and **status bar visibility settings** (Battery mode, Wi-Fi & Bluetooth toggles). |
| [`v4.3.3-modern`](https://github.com/waddey/ko.slot/releases/tag/v4.3.3-modern) | [APK (`fyi.slot.konkr`)](https://github.com/waddey/ko.slot/releases/download/v4.3.3-modern/ko-slot-4.3.3-modern-arm64.apk) · [`libslot_android.so`](https://github.com/waddey/ko.slot/releases/download/v4.3.3-modern/libslot_android.so) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v4.3.3-modern/SHA256SUMS.txt) | **Removes the remaining Classic cartridge power-on flash** on SNES and all cores — instant flat-black-to-game transition. |
| [`v4.3.2-modern`](https://github.com/waddey/ko.slot/releases/tag/v4.3.2-modern) | [APK (`fyi.slot.konkr`)](https://github.com/waddey/ko.slot/releases/download/v4.3.2-modern/ko-slot-4.3.2-modern-arm64.apk) · [`libslot_android.so`](https://github.com/waddey/ko.slot/releases/download/v4.3.2-modern/libslot_android.so) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v4.3.2-modern/SHA256SUMS.txt) | **Kid-Safe Mode**, **Restart Game**, **Restore Hidden Games**, safe confirmations, **memory leak fixes** (`WeakReference`, `onTrimMemory`, executor/handler cleanup), **lower power drain** (pauses receivers/rumble/Classic tasks), real saved core display, global haptic toggle fix, and refreshed screenshots. |
| [`v4.3.1-modern`](https://github.com/waddey/ko.slot/releases/tag/v4.3.1-modern) | [APK (`fyi.slot.konkr`)](https://github.com/waddey/ko.slot/releases/download/v4.3.1-modern/ko-slot-4.3.1-modern-arm64.apk) · [`libslot_android.so`](https://github.com/waddey/ko.slot/releases/download/v4.3.1-modern/libslot_android.so) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v4.3.1-modern/SHA256SUMS.txt) | **Fixes Game Boy & core launch hangs**, removes the `"Loading … core"` screen (clean black transition), adds **instant escape hatch + 10s watchdog**, **`START + SELECT` always goes Home** (either order, anywhere), **live update download progress bar**, and hides update URLs. |
| [`v4.3.0-modern`](https://github.com/waddey/ko.slot/releases/tag/v4.3.0-modern) | [APK (`fyi.slot.konkr`)](https://github.com/waddey/ko.slot/releases/download/v4.3.0-modern/slot-for-android-4.3.0-modern-arm64.apk) · [`libslot_android.so`](https://github.com/waddey/ko.slot/releases/download/v4.3.0-modern/libslot_android.so) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v4.3.0-modern/SHA256SUMS.txt) | **Dark / AMOLED Black / Light theme modes**, **brand-new `ko.slot` icon** (adaptive, monochrome, PNG mipmaps, splash), **real Android app icons** in Apps, **bulletproof keyboard auto-hide**, **universal handheld brand compatibility** (brand-neutral menus), **improved key detection & assignment** (250ms arm guard, stick-drift filter, trigger dedup, multi extra keys, live mapping history). |
| [`v4.2.0-modern`](https://github.com/waddey/ko.slot/releases/tag/v4.2.0-modern) | [APK (`fyi.slot.konkr`, 93.5 MB)](https://github.com/waddey/ko.slot/releases/download/v4.2.0-modern/slot-for-android-4.2.0-modern-arm64.apk) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v4.2.0-modern/SHA256SUMS.txt) | Rebranded to `ko.slot`, `dispatchKeyEvent` routing, Display & Icon Scaling, Controller Profiles & PlayStation SVGs, Android 14 Home stability fixes. |
| [`v4.1.0-modern`](https://github.com/waddey/ko.slot/releases/tag/v4.1.0-modern) | [APK (`fyi.slot.konkr`, 93.5 MB)](https://github.com/waddey/ko.slot/releases/download/v4.1.0-modern/slot-for-android-4.1.0-modern-arm64.apk) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v4.1.0-modern/SHA256SUMS.txt) | Removed Classic Cartridge UI, fixed D-pad scrolling, 100% controller-only UX, modernized all dialogs & toasts. |
| [`v4.0.1-modern`](https://github.com/waddey/ko.slot/releases/tag/v4.0.1-modern) | [APK (`fyi.slot.konkr`, 93.4 MB)](https://github.com/waddey/ko.slot/releases/download/v4.0.1-modern/slot-for-android-4.0.1-modern-arm64.apk) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v4.0.1-modern/SHA256SUMS.txt) | Parallel core loading + hover ROM pre-warming, 3-tab Key Detector & Mapper, live in-app GitHub updater status. |
| [`v3.4.0-lowram.3`](https://github.com/waddey/ko.slot/releases/tag/v3.4.0-lowram.3) *(Legacy Cartridge UI)* | [APK (`fyi.slot.konkr`, 93.2 MB)](https://github.com/waddey/ko.slot/releases/download/v3.4.0-lowram.3/slot-for-android-3.4.0-lowram.3-arm64.apk) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v3.4.0-lowram.3/SHA256SUMS.txt) | Classic OpenGL cartridge shelf with low-RAM optimizations, Platforms checklist, automatic RAM detection, and Flat theme. |

> **Upgrade & Signing Note:** Package ID remains `fyi.slot.konkr` and all releases are signed with the same community key (`CN=slot-lowram, O=community, C=US`), so updating online via **Settings → System → Check for Updates** preserves all saves, labels, favorites, and settings. Installing over upstream `Baggio94/slot-for-android` requires uninstalling first (back up your saves/labels).

---

## Controls (Default — Fully Remappable)

| Input | Home Screen | In-Game |
| --- | --- | --- |
| **D-Pad / Left Stick** | Navigate grid (with hold repeat) | Game directions |
| **A** *(or `B` / `✕` / `○`)* | Play selected game / Confirm | Confirm / Face button |
| **B** *(or `A` / `○` / `✕`)* | Close overlay / Clear search | Cancel / Face button |
| **X** *(or `□`)* | Game Action Sheet (Resume, Fresh Boot, Core, Hide) | Face button |
| **Y** *(or `△`)* | Toggle Favorite | Face button |
| **L1 / R1** | Previous / Next platform | L / R |
| **L2** | Toggle Quick Search | L2 / Rewind |
| **R2** | Jump to next letter (`A–Z`) | R2 / Fast Forward |
| **START** | Open 2-Pane Settings | START |
| **SELECT / Extra Key** | Quick Search | `SELECT` (`SELECT+X` Pause Menu, **`START+SELECT` Always Go Home**) |
| **START + SELECT** *(either order)* | **Always return to Home grid** | **Always Save & Exit / Abort Launch to Home** |
| **MODE** | Open Settings | Pause Overlay (Resume, Key Mapper, Save & Exit) |

---

## Measured Memory History (Ayaneo Pocket Air Mini, 2.8 GiB RAM, 3,537 Carts)

| Build | Native Heap Alloc | Total PSS | Notes |
| --- | ---: | ---: | --- |
| Stock upstream `v3.4.0` | 550.8 MB | 578.6 MB | 2.0× density, 160-face GL LRU, 120 prefetch |
| Low-RAM `v3.4.0-lowram.1` | 247.7 MB | 386.7 MB | 4/3× density cap, 48-face LRU |
| Low-RAM `v3.4.0-lowram.2` | 193.5 MB | 310.4 MB | Lazy bar themes, compact labels, rewind cap |
| Low-RAM `v3.4.0-lowram.3` | 200.1 MB | 291.8 MB | Auto RAM tiering, Platforms checklist, Flat theme |
| **Kotlin UI (`v4.x`)** | **22.5 MB** *(−96%)* | **123.4 MB** *(−79%)* | **0 KB GLES**, **28 KB SwapPss**, pure Kotlin Views, 53 SVGs, lazy GL |

---

## Credits & Attribution

- **[Baggio94/slot-for-android](https://github.com/Baggio94/slot-for-android)** — Android port of slot., libretro core host, RetroAchievements integration, save sync, and tooling.
- **[Brandon Kowalski](https://github.com/BrandonKowalski/slot)** — original **slot.** playshell.
- **[Markus (MarkusMaribu)](https://github.com/MarkusMaribu)** — original artwork.
- **[Libretro Team & Core Authors](https://www.libretro.com/)** — emulation cores powering `ko.slot`: mGBA, gpSP, Gambatte, SameBoy, FCEUmm, Nestopia, Snes9x, bsnes, Genesis Plus GX, PicoDrive, Gearsystem, Beetle PCE / NGP / WonderSwan / Lynx, FinalBurn Neo, Geolith, PokeMini, and Fake-08.
- **[RetroAchievements](https://retroachievements.org/) & [rcheevos](https://github.com/RetroAchievements/rcheevos)** — achievement tracking and offline badge caching.
- **Kotlin & Android Open Source Project (AOSP)** — platform UI, input framework, and vector rendering.
- **`ko.slot` Fork (`waddey`)** — pure-Kotlin Minimal Flat Dark frontend, UI/icon scaling, controller profile system, SVG button glyphs, universal hardware key detector/remapper, Ayaneo Space support, and low-RAM tuning.

## Build Notes

```bash
# 1. Build native libretro host library (Rust 1.96 + NDK r27c)
export SLOT_VERSION=4.3.3-modern
cargo +1.96 build --locked --release --target aarch64-linux-android -p slot-android
llvm-strip --strip-unneeded target/aarch64-linux-android/release/libslot_android.so

# 2. Build & test signed Kotlin APK (JDK 17 + Gradle 8.9)
cd android
gradle :app:assembleRelease :app:testDebugUnitTest \
  --tests fyi.slot.konkr.SlotUpdatePolicyTest \
  --tests fyi.slot.konkr.ConsoleKeyEngineTest
```
