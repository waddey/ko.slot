<p align="center"><img src=".github/resources/slot-lite-modern-ui.png" alt="slot. Lite Modern Kotlin Edition running on Ayaneo Pocket Air Mini (1280×960)" width="100%"></p>

# slot. Lite — Modern Kotlin Edition

**An ultra-lightweight, pure-Kotlin console frontend for Android handhelds — powered by [slot. for Android](https://github.com/Baggio94/slot-for-android)'s built-in libretro cores.**

[![Download v4.1.0-modern (APK)](https://img.shields.io/badge/Download-v4.1.0--modern%20(Kotlin%20Lite)-38BDF8?style=for-the-badge&logo=kotlin&logoColor=white)](https://github.com/waddey/slot-for-android-lowram/releases/download/v4.1.0-modern/slot-for-android-4.1.0-modern-arm64.apk)
[![All Releases](https://img.shields.io/badge/Releases-GitHub-161920?style=for-the-badge&logo=github&logoColor=white)](https://github.com/waddey/slot-for-android-lowram/releases)

---

## Why `slot. Lite`?

Originally forked as a low-RAM build of `slot. for Android` for **3 GB RAM handhelds** (such as the **Ayaneo Pocket Air Mini** — MT8185V, 1280×960, GammaOS Next Lite), **`v4.0.0-modern`** takes it a step further with a **brand-new pure Kotlin Minimal Flat Dark console UI**.

When browsing your library, **OpenGL ES stays completely off (0 FPS idle, zero polling loop)** — saving massive RAM and battery life. The native libretro engine wakes lazily *only* when you press **A** to play a game, launching straight into the core with zero animation delay and returning cleanly to Kotlin when you exit.

### Key Highlights (`v4.0.0-modern`)
- **Pure Kotlin, Event-Driven UI**
  - SteamOS / Analogue / Switch-inspired **Minimal Flat Dark** design (`#0E1014` ground, `#161920` flat cards, crisp `#E8EEF8` focus ring, zero blur or shader bloat).
  - Zero extra framework dependencies (no Compose, no idle GLSurfaceView, no 100 ms polling timer while browsing).
  - System status (clock, Wi-Fi, battery %, charging) updates via Android `BroadcastReceiver` events only.
- **All-SVG Vector Icons & Modern Typography**
  - **49 crisp geometric `VectorDrawable` XML icons** (UI actions, status badges, platform emblems, and `A/B/X/Y/L1/R1/L2/R2/START` controller button prompts) tinted dynamically with zero PNG bloat.
  - Modern system variable sans-serif typography with tabular numerals (`tnum`) for clocks, counts, battery, and hardware keycodes — zero extra font memory footprint.
- **Tiny RAM & Battery Footprint**
  - **Lazy GLES Core Host:** `GLSurfaceView` isn't even created until you launch a game; wallpaper mosaic decoding & background cartridge prefetch are skipped in Kotlin UI mode.
  - **Hard-Capped Thumbnail Cache:** 12 MB `RGB_565` `LruCache` (≤ 240 px) decoding Slot's existing `Labels/<hash>.png` asynchronously with instant tinted SVG fallbacks.
  - **Automatic Low-RAM Tiering:** Reads `/proc/meminfo` `MemTotal` (plus `ActivityManager.isLowRamDevice()` / `MemoryInfo.totalMem`) at startup:
    - **`<= 2.2 GiB`** → **Ultra (`1.0×`)**
    - **`<= 3.5 GiB`** → **Balanced (`4/3×`)** (e.g. Ayaneo Pocket Air Mini ~2.8 GiB)
    - **`> 3.5 GiB`** → **Full**
- **Universal Hardware Key Detector & Mapper**
  - Inspects **every** connected physical controller (`name`, `VID:PID`, built-in vs external, sticks, analog triggers).
  - **Live Hardware Key Tester:** press *any* button, D-pad, hat axis, analog trigger (`L2`/`R2`/`BRAKE`/`GAS`), stick (with hysteresis), or custom vendor scanCode (Ayaneo `753`/`754`, Anbernic `F10`, rear paddles, etc.) to see its exact `keyCode`, `scanCode`, and trigger ID in real time.
  - **Global & Per-Console Remapping:** customize UI actions, in-game hotkeys, and individual retro console buttons (`GBA`, `GB`, `GBC`, `NES`, `SNES`, `MD`, `SMS`, `GG`, `NGP`, `WS`, `LYNX`, `POKEMINI`, `PICO-8`, `NEOGEO`, `PCE`), with **Xbox A↔B / X↔Y** swap presets and JSON persistence (`console_keymap.json`).
  - Accessible both from **Settings → Controls & Keys** and directly inside the **In-Game Pause Menu** without closing your game.
- **Console-First UX All Around**
  - Instant platform filter strip (`Recents`, `Favorites`, `All`, visible retro systems, and `Android` apps) with **`L1`/`R1`** switching.
  - Collapsible inline **Quick Search (`L2`)** and **`A–Z` Letter Jump (`R2`)**.
  - **Game Action Sheet (`X`)**: Play, Play from Start, Toggle Favorite, Cycle Emulator Core, Hide Game.
  - **2-Pane Flat Settings (`START`)**: Library folders, **Platforms ON/OFF Checklist**, Controls & Key Mapper, Performance & UI, and System / Updates / RetroAchievements.
  - **100% Controller-Only & Modern Dialogs:** Every dialog, confirmation, RetroAchievements panel, and toast uses Minimal Flat Dark cards, modern sans-serif typography, and crisp SVG button hints. Classic Cartridge UI has been retired completely for instant, flicker-free game closes.
  - Subtle **haptic click feedback** on D-pad navigation (toggleable).

---

## Downloads

| Release | Package | Notes |
| --- | --- | --- |
| **[`v4.1.0-modern`](https://github.com/waddey/slot-for-android-lowram/releases/tag/v4.1.0-modern)** *(Recommended)* | [APK (`fyi.slot.konkr`)](https://github.com/waddey/slot-for-android-lowram/releases/download/v4.1.0-modern/slot-for-android-4.1.0-modern-arm64.apk) · [`libslot_android.so`](https://github.com/waddey/slot-for-android-lowram/releases/download/v4.1.0-modern/libslot_android.so) · [`SHA256SUMS.txt`](https://github.com/waddey/slot-for-android-lowram/releases/download/v4.1.0-modern/SHA256SUMS.txt) | **Classic Cartridge UI fully removed** (eliminates flashes/hiccups on game exit), **smooth D-pad scrolling** to the bottom across grid, settings, key mapper & dialogs, **100% controller-only UX** (hold `B`/`START` to exit button tester, `X` to reset bindings, D-pad Down from search), **Ayaneo Space (`753`/`754`) = `SELECT`**, removed top `LOW-RAM` pill, **all remaining dialogs & toasts modernized** with SVG button glyphs. |
| [`v4.0.1-modern`](https://github.com/waddey/slot-for-android-lowram/releases/tag/v4.0.1-modern) | [APK (`fyi.slot.konkr`, 93.4 MB)](https://github.com/waddey/slot-for-android-lowram/releases/download/v4.0.1-modern/slot-for-android-4.0.1-modern-arm64.apk) · [`libslot_android.so`](https://github.com/waddey/slot-for-android-lowram/releases/download/v4.0.1-modern/libslot_android.so) · [`SHA256SUMS.txt`](https://github.com/waddey/slot-for-android-lowram/releases/download/v4.0.1-modern/SHA256SUMS.txt) | Parallel core loading + hover ROM pre-warming, 3-tab Key Detector & Mapper, live in-app GitHub updater status. |
| [`v4.0.0-modern`](https://github.com/waddey/slot-for-android-lowram/releases/tag/v4.0.0-modern) | [APK (`fyi.slot.konkr`, 93.4 MB)](https://github.com/waddey/slot-for-android-lowram/releases/download/v4.0.0-modern/slot-for-android-4.0.0-modern-arm64.apk) · [`SHA256SUMS.txt`](https://github.com/waddey/slot-for-android-lowram/releases/download/v4.0.0-modern/SHA256SUMS.txt) | Initial `slot. Lite` pure-Kotlin Minimal Flat Dark edition. |
| [`v3.4.0-lowram.3`](https://github.com/waddey/slot-for-android-lowram/releases/tag/v3.4.0-lowram.3) *(Legacy Cartridge UI)* | [APK (`fyi.slot.konkr`, 93.2 MB)](https://github.com/waddey/slot-for-android-lowram/releases/download/v3.4.0-lowram.3/slot-for-android-3.4.0-lowram.3-arm64.apk) · [`SHA256SUMS.txt`](https://github.com/waddey/slot-for-android-lowram/releases/download/v3.4.0-lowram.3/SHA256SUMS.txt) | Classic OpenGL cartridge shelf with low-RAM optimizations, Platforms checklist, automatic RAM detection, and Flat theme. |

> **Signing note:** All releases in this repository are signed with the same community key (`CN=slot-lowram, O=community, C=US`), so upgrading in-place preserves saves, labels, favorites, and settings. Installing over upstream `fyi.slot.konkr` requires uninstalling first (back up your saves/labels).

---

## Controls (Default — Fully Remappable)

| Input | Home Screen | In-Game |
| --- | --- | --- |
| **D-Pad / Left Stick** | Navigate grid (with hold repeat) | Game directions |
| **A** | Play selected game / app | A |
| **B** | Close overlay / clear search | B |
| **X** | Game Action Sheet (Resume, Fresh Boot, Core, Hide) | X |
| **Y** | Toggle Favorite | Y |
| **L1 / R1** | Previous / Next platform | L / R |
| **L2** | Toggle Quick Search | L2 / Rewind |
| **R2** | Jump to next letter (`A–Z`) | R2 / Fast Forward |
| **START** | Open 2-Pane Settings | START |
| **SELECT / Ayaneo Space (`753`/`754`)** | Quick Search | SELECT (`SELECT+X` Pause Menu, `SELECT+START` Exit) |
| **MODE** | Open Settings | Pause Overlay (Resume, Key Mapper, Save & Exit) |

---

## Measured Memory History (Ayaneo Pocket Air Mini, 2.8 GiB RAM, 3,537 Carts)

| Build | Native Heap Alloc | Total PSS | Notes |
| --- | ---: | ---: | --- |
| Stock upstream `v3.4.0` | 550.8 MB | 578.6 MB | 2.0× density, 160-face GL LRU, 120 prefetch |
| Low-RAM `v3.4.0-lowram.1` | 247.7 MB | 386.7 MB | 4/3× density cap, 48-face LRU |
| Low-RAM `v3.4.0-lowram.2` | 193.5 MB | 310.4 MB | Lazy bar themes, compact labels, rewind cap |
| Low-RAM `v3.4.0-lowram.3` | 200.1 MB | 291.8 MB | Auto RAM tiering, Platforms checklist, Flat theme |
| **Kotlin Lite `v4.0.0-modern`** | **22.5 MB** *(−96%)* | **123.4 MB** *(−79%)* | **0 KB GLES**, **28 KB SwapPss**, pure Kotlin Views, 49 SVGs, lazy GL |

---

## Credits & Attribution

- **[Baggio94/slot-for-android](https://github.com/Baggio94/slot-for-android)** — unofficial Android port of slot., libretro core host, RetroAchievements, save sync, and tooling.
- **[Brandon Kowalski](https://github.com/BrandonKowalski/slot)** — original **slot.** playshell.
- **[Markus](https://github.com/MarkusMaribu)** — original artwork.
- This fork replaces the idle frontend with a lightweight Kotlin console UI, adds all-SVG VectorDrawable icons, automatic RAM tiering, and a universal hardware key detector & remapper.

## Build Notes

```bash
# 1. Build native libretro host library (Rust 1.96 + NDK r27c)
export SLOT_VERSION=4.1.0-modern
cargo +1.96 build --locked --release --target aarch64-linux-android -p slot-android
llvm-strip --strip-unneeded target/aarch64-linux-android/release/libslot_android.so

# 2. Build & test signed Kotlin APK (JDK 17 + Gradle 8.9)
cd android
gradle :app:assembleRelease :app:testDebugUnitTest \
  --tests fyi.slot.konkr.SlotUpdatePolicyTest \
  --tests fyi.slot.konkr.ConsoleKeyEngineTest
```
