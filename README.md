<p align="center"><img src=".github/resources/ko-dark.png" alt="ko. — Ultra-Lightweight Kotlin Console Frontend (1280×960)" width="100%"></p>

# ko. — Ultra-Lightweight Console Frontend

**A fast, pure-Kotlin console frontend for Android handhelds (`com.ef50.ko`), engineered from the ground up for ultra-low RAM, ultra-low CPU usage, and zero idle battery drain — with built-in libretro cores and zero-setup PSP (beta).**

[![Download ko. v1.0.0-beta1](https://img.shields.io/badge/Beta-ko.%20v1.0.0--beta1%20(com.ef50.ko)-A78BFA?style=for-the-badge&logo=playstationportable&logoColor=white)](https://github.com/waddey/ko/releases/download/v1.0.0-beta1/ko-1.0.0-beta1-arm64.apk)
[![Releases](https://img.shields.io/badge/Releases-GitHub-161920?style=for-the-badge&logo=github&logoColor=white)](https://github.com/waddey/ko/releases)

---

## Engineered for Ultra-Low RAM & Low CPU

Most Android console frontends keep an OpenGL scene running continuously in the background, eating hundreds of megabytes of RAM and draining battery even while you are just picking a game. **`ko.` takes the opposite approach:**

- **0 FPS Idle · 0 KB GLES on the Home Screen:** OpenGL ES stays completely shut off while you browse your library, search, or tweak settings. The native graphics pipeline wakes lazily *only* the moment you launch a game and shuts right back down on exit.
- **Zero Background Polling Loops:** Clock, battery, Wi-Fi, and Bluetooth indicators are 100% event-driven through Android `BroadcastReceiver`s — no 100 ms ticker, no idle rumble thread, and all home monitors pause cleanly during gameplay.
- **Tiny Memory Footprint:** Built with pure Android/Kotlin Views (no Jetpack Compose overhead, no heavy animation frameworks) and a hard-capped **12 MB `RGB_565` thumbnail LRU cache** (≤ 240 px). On a 3 GB handheld with **3,537 games**, `ko.` idles at **~22.5 MB native heap** and **~123 MB total PSS**.
- **Automatic RAM Tiering:** Reads `/proc/meminfo` `MemTotal` at launch and tunes texture density automatically — **Ultra (`1.0×`)** ≤ 2.2 GiB, **Balanced (`4/3×`)** ≤ 3.5 GiB, and **Full** > 3.5 GiB — so 2–3 GB handhelds stay snappy without manual tweaking.
- **Low-CPU Disc & Asset Handling:** Large PSP disc images (`.iso`, `.cso`, `.chd`, `.pbp`) stream directly by POSIX path with `need_fullpath` (avoiding multi-GB copies into cache), hover ROM pre-warming uses a 900 ms debounce, and `onTrimMemory()` / `onLowMemory()` free caches immediately when Android asks.

| Metric (3,537 Games, 2.8 GiB RAM Handheld) | Heavy GL Frontend Baseline | **`ko.` Pure-Kotlin UI** | Reduction |
| --- | ---: | ---: | ---: |
| **Native Heap Allocation (Idle)** | 550.8 MB | **22.5 MB** | **−96%** |
| **Total PSS (Idle)** | 578.6 MB | **123.4 MB** | **−79%** |
| **Active GLES Memory (Home Screen)** | Active FBOs & Atlas | **0 KB (Off)** | **−100%** |
| **Idle Frame Rate / Polling** | Continuous / Timers | **0 FPS (Event-Driven)** | **Zero drain** |

---

## Screenshots

| Light Mode | AMOLED Black | 2-Pane Settings |
| :---: | :---: | :---: |
| <img src=".github/resources/ko-light.png" alt="ko. Light Mode" width="100%"> | <img src=".github/resources/ko-amoled.png" alt="ko. AMOLED Black" width="100%"> | <img src=".github/resources/ko-settings.png" alt="ko. 2-Pane Settings" width="100%"> |

---

## What's New in `ko. v1.0.0-beta1`

- **Standalone App (`com.ef50.ko`):** Clean standalone identity, app label **`ko.`**, and built-in GitHub updater tracking `ko-*-arm64.apk` releases from `https://github.com/waddey/ko`.
- **Built-in PSP (Beta — Zero BIOS Setup):** Bundled **`libppsspp_libretro.so`** (`arm64-v8a`) and lean **`ppsspp_assets.zip`** (fonts, `flash0`, `compat.ini`, shaders, English strings). Assets auto-extract on first PSP launch — drop `.iso`, `.cso`, `.chd`, or `.pbp` into your `psp/` folder and play immediately.
- **PSP Black Screen & Sound-Only Rendering Fix:**
  - Fixed `libretro.h` hardware-render ABI constants (`GET_PREFERRED_HW_RENDER = 56`, `HW_CONTEXT_OPENGLES3 = 4`, `HW_CONTEXT_OPENGLES_VERSION = 5`, rejecting Vulkan `6`).
  - Full GLES 3.0 / 2.0 state isolation after PPSSPP's `retro_run()` (unbinds samplers, vertex attribute divisors, extra attrib arrays, UBO/PBO buffers, pixel-store row lengths, stencil/blend/cull/polygon-offset state, and texture units).
  - Thread-safe atomic `CURRENT_FBO` and read-only `SharedEnv` snapshot for PPSSPP's background `EmuThread`, plus dynamic FBO resizing.
  - Guaranteed base `None/Off` shader path for HW-rendered frames and valid buffered-rendering options (`ppsspp_skip_buffer_effects`, `ppsspp_skip_gpu_readbacks`, `ppsspp_software_rendering`, `ppsspp_inflight_frames`).
- **Broad Processor & GPU Support + Hardware Alerts:** Dynamic OpenGL ES 3.0 → 2.0 context & depth/stencil FBO fallbacks across Adreno, Mali, Immortalis, Xclipse, PowerVR, and Tegra GPUs, plus a live **Hardware & Compatibility Report** and smart alerts for PSP resolution, haptics, Wi-Fi, and Bluetooth.

---

## Features

- **100% Controller-Only Modern UI:** Dark (`#0E1014`), **AMOLED Black** (`#000000`), and **Light** (`#F4F6FA`) modes, 6 accent colors, adjustable display/icon scaling (`85%–130%`), and crisp geometric SVG icons.
- **Full-Cover Ambient Stage Cards:** Renders 100% of every game cover at its true aspect ratio over a color-matched 2-tone diagonal gradient extracted using just 8 bytes per cached entry.
- **Universal Key Detection & Profiles:** Activity-level key/motion interception, controller profiles (`Auto`, `Xbox`, `Nintendo`, `PlayStation`, `Generic`), auto-swapping AB/✕○ glyphs, analog deadzone & stick-as-D-pad toggle, live key detector with 250 ms arm guard, and configurable extra/quick key.
- **Custom Collections & Per-Platform Focus:** Create custom playlists (`Kids Picks`, `Multiplayer`, `RPGs`, `Quick Play`, or custom names) and remember your last selected card separately for every platform tab.
- **Playtime Badges & Smart Sorting:** Zero-overhead local session tracking (`konkr-playtime.json`) with `Recently Played` and `Most Played` sort orders and `R2` Quick Letter-Jump HUD pill.
- **Kid-Safe Mode & Sleep Timer:** Lock Settings behind a 1.5 s `START` hold, hide risky actions, confirm hides/resets, and set a `15–90 min` sleep timer with `5m`/`1m` warnings and optional bedtime unlock screen.
- **One-Press ZIP Backup & Safe Duplicate Removal:** Zip-slip-protected backup/restore of saves, config, collections, playtime, and settings; region-priority & optional exact SHA-1 duplicate scanner that always protects favorites, recents, and saves.
- **Clean Launch & Instant Escape:** Zero loading screens, instant `START + SELECT` Home shortcut (either order, anywhere), `B`/`BACK`/`MODE` escape hatch while launching, and 10 s launch watchdog recovery.

---

## 7-Tab Settings Reference

| Tab | Controls |
| --- | --- |
| **Library** | ROM / BIOS / Save / State folders, Refresh Library, Fetch Missing Cover Art, New Custom Collection, Default Sort Order, Remember Focus per Platform |
| **Platforms** | Checklist to show or hide any system (including **PSP (Beta)**) on the home strip |
| **Emulation** | Auto Save & Resume State, Show FPS / Perf Counter, Fast-Forward Speed (`2×`/`3×`/`4×`/`6×`/`MAX`), PSP Internal Resolution (`1×`/`2×`/`3×`), PSP Auto/Manual Frameskip, PSP Confirm Button (`✕ Cross` / `○ Circle`) |
| **Controls & Keys** | Controller Profile, Swap Menu Confirm / Back, Extra / Quick Key Action & Assign, In-Game Layout Preset, Live Key Detector & Mapper, Analog Deadzone (`15%–45%`), Left Stick as D-Pad in 2D Cores, Navigation Haptics, Connected Controllers |
| **Display & UI** | Theme (`Dark` / `AMOLED Black` / `Light`), Accent Color, Display & Icon Size (`85%–130%`), Grid Columns (`Auto` / `2–6`), Show Card Titles, Playtime Badges, Clock Format (`24h`/`12h`), Bottom Hints, Battery Mode, Wi-Fi & Bluetooth Icon toggles |
| **Advanced** | Duplicate Scan Mode (`Smart Title` / `Title + Exact SHA-1`), Region Priority, Remove Duplicate ROMs, Export/Restore Backup (`.zip`), Reset Playtime, Restore Hidden Games, Clear Thumbnail Cache, Automatic Low-RAM Tier |
| **System** | Check for Updates (live `%` progress bar), Kid-Safe Mode, Sleep Timer & Bedtime Lock, RetroAchievements, Hardware & Compatibility Report, Version, Credits & Open Source |

---

## Controls (Default — Fully Remappable)

| Input | Home Screen | In-Game |
| --- | --- | --- |
| **D-Pad / Left Stick** | Navigate grid (hold repeat) | Game directions |
| **A** *(or `B` / `✕` / `○`)* | Play / Confirm | Confirm / Face button |
| **B** *(or `A` / `○` / `✕`)* | Back / Clear search | Cancel / Face button |
| **X** *(or `□`)* | Game Action Sheet (Resume, Fresh Boot, Core, Collections, Hide) | Face button |
| **Y** *(or `△`)* | Toggle Favorite | Face button |
| **L1 / R1** | Previous / Next platform | L / R |
| **L2** | Toggle Quick Search | L2 / Rewind |
| **R2** | Quick Letter Jump (`A–Z`) | R2 / Fast Forward |
| **START** | Open 2-Pane Settings | START |
| **SELECT / Extra Key** | Quick Search | `SELECT` (`SELECT+X` Pause Menu) |
| **START + SELECT** *(either order)* | **Always return Home** | **Always Save & Exit / Abort Launch** |
| **MODE** | Open Settings | Pause Menu (Resume, Restart, Key Mapper, Save & Exit) |

---

## Download

| Release | Package | SHA-256 | Notes |
| --- | --- | --- | --- |
| **[`v1.0.0-beta1`](https://github.com/waddey/ko/releases/tag/v1.0.0-beta1)** *(Pre-release)* | [`ko-1.0.0-beta1-arm64.apk`](https://github.com/waddey/ko/releases/download/v1.0.0-beta1/ko-1.0.0-beta1-arm64.apk) · [`SHA256SUMS.txt`](https://github.com/waddey/ko/releases/download/v1.0.0-beta1/SHA256SUMS.txt) | See `SHA256SUMS.txt` | Standalone **`ko.`** (`com.ef50.ko`), ultra-low RAM & low-CPU pure-Kotlin UI, built-in zero-setup PSP beta, and PSP black-screen rendering fix. |

> **System Requirements:** Android 12+ (`minSdk 31`), `arm64-v8a`, OpenGL ES 2.0+ (GLES 3.0 recommended for PSP). Updates install seamlessly via **Settings → System → Check for Updates**.

---

## Build Notes

```bash
# 1. Build native libretro host library (Rust 1.96 + Android NDK r27c)
export SLOT_VERSION=1.0.0-beta1
cargo +1.96 build --release --target aarch64-linux-android -p slot-android
llvm-strip --strip-unneeded target/aarch64-linux-android/release/libslot_android.so

# 2. Build & test signed Kotlin APK (JDK 17 + Gradle 8.9)
cd android
gradle :app:assembleRelease :app:testDebugUnitTest \
  --tests com.ef50.ko.ConsoleKeyEngineTest \
  --tests com.ef50.ko.DuplicateRomFinderTest \
  --tests com.ef50.ko.HeadingsTest \
  --tests com.ef50.ko.PlaytimeAndCollectionsTest \
  --tests com.ef50.ko.SlotUpdatePolicyTest
```

---

## Credits & Upstream Attribution

**`ko.`** (`com.ef50.ko`) is developed and maintained by **waddey** (GPL-3.0-or-later). Huge thanks to the upstream projects and authors whose work powers this frontend:

- **[Baggio94/slot-for-android](https://github.com/Baggio94/slot-for-android)** — Android native libretro runtime, RetroAchievements integration, save sync, and tooling.
- **[Brandon Kowalski](https://github.com/BrandonKowalski/slot)** — original **slot.** playshell.
- **[Markus (MarkusMaribu)](https://github.com/MarkusMaribu)** — original artwork.
- **[Libretro Team & Core Authors](https://www.libretro.com/)** — emulation cores: mGBA, gpSP, Gambatte, SameBoy, FCEUmm, Nestopia, Snes9x, bsnes, Genesis Plus GX, PicoDrive, Gearsystem, Beetle PCE / NGP / WonderSwan / Lynx, FinalBurn Neo, Geolith, PokeMini, Fake-08, and **PPSSPP** (Henrik Rydgård & Libretro PPSSPP).
- **[RetroAchievements](https://retroachievements.org/) & [rcheevos](https://github.com/RetroAchievements/rcheevos)** — achievement tracking and offline badge caching.
- **Kotlin & Android Open Source Project (AOSP)** — UI framework, input routing, and vector rendering.
