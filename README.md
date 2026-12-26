<p align="center"><img src=".github/resources/ko-slot-dark.png" alt="ko. Modern Kotlin Console — Dark Mode (1280×960)" width="100%"></p>

# ko. — Modern Kotlin Console

**An ultra-lightweight, standalone pure-Kotlin console frontend for Android handhelds (`com.ef50.ko`) — with built-in libretro cores and zero-setup PSP beta.**

[![Download ko. v1.0.0-beta1 (Standalone + PSP Fix)](https://img.shields.io/badge/Beta-ko.%20v1.0.0--beta1%20(com.ef50.ko)-A78BFA?style=for-the-badge&logo=playstationportable&logoColor=white)](https://github.com/waddey/ko.slot/releases/download/v1.0.0-beta1/ko-1.0.0-beta1-arm64.apk)
[![All Releases](https://img.shields.io/badge/Releases-GitHub-161920?style=for-the-badge&logo=github&logoColor=white)](https://github.com/waddey/ko.slot/releases)

> **Note:** `ko.` (`com.ef50.ko`) is a standalone app with its own package ID and built-in updater (`ko-*-arm64.apk`). It installs cleanly alongside legacy `ko.slot` (`fyi.slot.konkr`). See **Credits & Upstream Attribution** below.

---

## Why `ko.`?

**`ko.`** is a **pure-Kotlin Minimal Flat Dark console OS** built for Android handhelds (such as the **Ayaneo Pocket Air Mini** — MT8185V, 1280×960, GammaOS Next Lite) with zero OpenGL overhead while browsing.

When you are on the home screen, **OpenGL ES stays completely off (0 FPS idle, zero polling loop)** — saving RAM and battery life. The native libretro engine wakes lazily *only* when you press Confirm to play a game, launching straight into the core and returning cleanly to Kotlin on exit.

## Screenshots

| Light Mode | AMOLED Black | 2-Pane Settings |
| :---: | :---: | :---: |
| <img src=".github/resources/ko-slot-light.png" alt="ko. Light Mode" width="100%"> | <img src=".github/resources/ko-slot-amoled.png" alt="ko. AMOLED Black" width="100%"> | <img src=".github/resources/ko-slot-settings.png" alt="ko. 2-Pane Settings with live update progress" width="100%"> |

---

### What's New in `ko. v1.0.0-beta1`

- **Standalone App (`com.ef50.ko`):** App name is now **`ko.`** with package ID `com.ef50.ko`, clean standalone updater matching `ko-*-arm64.apk`, and full upstream attribution in Credits.
- **PSP Black Screen & Sound-Only Rendering Fix:**
  - Fixed `libretro.h` HW render ABI constants (`GET_PREFERRED_HW_RENDER = 56`, `HW_CONTEXT_OPENGLES3 = 4`, `HW_CONTEXT_OPENGLES_VERSION = 5`, rejecting Vulkan `6`).
  - Full GLES 3.0 / 2.0 state isolation after `PPSSPP`'s `retro_run()` (samplers, divisors, attrib arrays, UBO/PBO, pixel store, blend/stencil/cull state).
  - Thread-safe `CURRENT_FBO` and `SharedEnv` snapshot for PPSSPP's background `EmuThread`, plus dynamic FBO resizing.
  - Guaranteed base `None/Off` shader path for HW frames in `GamePass::draw()` and valid buffered-rendering options (`ppsspp_skip_buffer_effects`, `ppsspp_skip_gpu_readbacks`, `ppsspp_software_rendering`, `ppsspp_inflight_frames`).

### Highlights from `v4.4.0-beta1` (Beta + Built-in PSP)

- **Built-in PSP (Beta — Zero BIOS Setup)**
  - Bundled **`libppsspp_libretro.so`** (`arm64-v8a`) and lean **`ppsspp_assets.zip`** (fonts, `flash0`, `compat.ini`, shaders, and English strings) directly inside the APK. On first PSP launch, `ko.slot` auto-extracts assets into internal storage — **no BIOS download, no RetroArch setup, no extra files**.
  - Supports **`.iso`, `.cso`, `.chd`, and `.pbp`** placed in your `psp/` folder (just like every other console!).
  - Uses direct-path loading for large PSP disc images (zero unnecessary GB copies into cache) with automatic cache eviction fallback.
  - Native **OpenGL ES 3.0 hardware rendering** (with **automatic GLES 2.0 & depth-only FBO fallbacks** for older GPUs) and **true analog stick input** (`DEVICE_ANALOG` with configurable deadzone).
  - *Note:* RetroAchievements, Rewind, and Run-Ahead are automatically disabled for PSP in this beta to keep memory footprint tight on 2–3 GB handhelds.

- **Broad Processor & GPU Support + Hardware Capability Alerts**
  - Works across **Qualcomm Snapdragon (Adreno)**, **MediaTek Dimensity / Helio (Mali / Immortalis)**, **Samsung Exynos (Xclipse)**, **Unisoc / PowerVR**, **Rockchip**, and **NVIDIA Tegra** — plus automatic **OpenGL ES 3.0 → 2.0** context & framebuffer completeness fallbacks.
  - Live **Hardware Capability Probe** (`Settings → System → Hardware & Compatibility`) reports your SoC/Board, CPU cores, ABI, RAM, GPU vendor/renderer, OpenGL ES version, PSP tier, haptics motor, Wi-Fi, and Bluetooth status.
  - Smart **in-app Hardware Alerts** warn you clearly before launching PSP on limited/unsupported hardware (missing `arm64-v8a`, GLES < 2.0, GLES 2.0 compatibility mode, low RAM, or software renderer), when selecting a PSP resolution higher than recommended for your GPU, or when toggling Haptics / Wi-Fi / Bluetooth on devices lacking that hardware.

- **All 8 New Quality-of-Life Features**
  1. **Custom Collections:** Create custom playlists (`Kids Picks`, `Multiplayer`, `RPGs`, `Quick Play`, or any custom name) that appear right beside `Recents` & `Favorites` on the home strip. Add/remove games straight from the **Options (`X`)** sheet.
  2. **Playtime & Last-Played Badges:** Tracks local playtime & session dates (`konkr-playtime.json`) with zero idle overhead. Show durations on the **Options Sheet**, **Cards + Sheet**, or **Hidden** — and sort shelves by **Recently Played** or **Most Played**.
  3. **Sleep Timer / Bedtime Lock:** Optional `15 / 30 / 45 / 60 / 90` minute timer (`Settings → System`) with `5m` and `1m` warnings, clean save & exit at `0`, active countdown inside the Pause Menu, and optional **Bedtime Lock** screen requiring parent unlock.
  4. **One-Press ZIP Backup & Restore:** Export and restore all `Saves/`, `Config/`, `Favorites`, `Recents`, `Collections`, `Playtime`, and `ko.slot` settings as a single `.zip` using Android's file picker (`Settings → Advanced`), protected by strict zip-slip validation.
  5. **Region Priority & Exact SHA-1 Duplicate Removal:** Choose your preferred keep order (`USA First`, `Europe First`, `Japan First`, `World First`) and switch between **Smart Title Match** and **Title + Exact SHA-1** (catches byte-identical renamed duplicates while still protecting every favorite, recent, and save).
  6. **Quick Letter-Jump HUD Pill:** Pressing `R2` flashes a crisp centered letter badge (`M · 14 / 86`) so jumping through large libraries feels instant and tactile.
  7. **On-Device Missing Cover Fetch:** Trigger automatic missing box-art lookup anytime from `Settings → Library → Fetch Missing Cover Art`.
  8. **Per-Platform Grid Focus Memory:** Remembers your last selected game position separately for every tab when switching with `L1` / `R1` (toggleable in `Settings → Library`).

---

## Feature Guide & 7-Tab Settings Reference

| Settings Tab | Controls Available |
| --- | --- |
| **Library** | Choose ROM / BIOS / Save / State folders, Refresh Library, **Fetch Missing Cover Art**, **New Custom Collection**, **Default Sort Order** (`A→Z`, `Z→A`, `Recently Played`, `Most Played`), **Remember Focus per Platform** |
| **Platforms** | Checklist to show or hide any system (including **PSP (Beta)**) on the home strip |
| **Emulation** | **Auto Save & Resume State**, **Show FPS / Perf Counter**, **Fast-Forward Speed** (`2×`/`3×`/`4×`/`6×`/`MAX`), **PSP Internal Resolution** (`1×`/`2×`/`3×` with GPU warnings), **PSP Auto Frameskip**, **PSP Manual Frameskip** (`OFF`/`1`/`2`), **PSP Confirm Button** (`✕ Cross` / `○ Circle`) |
| **Controls & Keys** | **Controller Profile** (`Auto`, `Xbox`, `Nintendo`, `PlayStation`, `Generic`), **Swap Menu Confirm / Back**, **Extra / Quick Key Action & Assign**, **In-Game Layout Preset**, **Live Key Detector & Mapper**, **Analog Stick Deadzone** (`15%–45%`), **Left Stick as D-Pad in 2D Cores**, **Navigation Haptics** (auto-checks vibrator hardware), Connected Controllers readout |
| **Display & UI** | **Theme** (`Dark`, `AMOLED Black`, `Light`), **Accent Color** (`Sky Cyan`, `Emerald`, `Violet`, `Amber`, `Rose`, `Monochrome`), **Display & Icon Size** (`85%–130%`), **Grid Columns** (`Auto` or `2–6`), **Show Game Titles on Cards**, **Playtime Badges** (`Options Sheet`, `Cards + Sheet`, `Hidden`), **Clock Format** (`24h`/`12h`), **Show Bottom Button Hints**, **Battery Indicator** (`Icon + %`, `Icon`, `%`, `Hidden`), **Show Wi-Fi / Bluetooth Icon** (auto-checks hardware) |
| **Advanced** | **Duplicate Scan Mode** (`Smart Title` / `Title + Exact SHA-1`), **Duplicate Region Priority**, **Remove Duplicate ROMs**, **Export Backup (.zip)**, **Restore Backup (.zip)**, **Reset Playtime Stats**, **Restore Hidden Games**, **Clear Thumbnail Cache**, **Automatic Low-RAM Tier** |
| **System** | **Check for Updates** (live `%` progress bar), **Kid-Safe Mode** (1.5s hold `START`), **Sleep Timer (Bedtime)**, **Bedtime Lock After Timer**, **RetroAchievements**, **Hardware & Compatibility Report**, Version, Credits & Open Source |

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
| **[`v1.0.0-beta1`](https://github.com/waddey/ko.slot/releases/tag/v1.0.0-beta1)** *(Standalone `ko.` + PSP Fix)* | [APK (`com.ef50.ko`)](https://github.com/waddey/ko.slot/releases/download/v1.0.0-beta1/ko-1.0.0-beta1-arm64.apk) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v1.0.0-beta1/SHA256SUMS.txt) | **Standalone `ko.` (`com.ef50.ko`)**, **fixes PSP black screen / sound-only rendering bug** (`libretro.h` HW render ABI, GLES3 state isolation, `EmuThread` env snapshot, dynamic FBO resize, base `None/Off` shader path). |
| [`v4.4.0-beta2`](https://github.com/waddey/ko.slot/releases/tag/v4.4.0-beta2) *(Legacy `ko.slot`)* | [APK (`fyi.slot.konkr`)](https://github.com/waddey/ko.slot/releases/download/v4.4.0-beta2/ko-slot-4.4.0-beta2-arm64.apk) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v4.4.0-beta2/SHA256SUMS.txt) | Critical launch crash hotfix (theme TOML line endings + direct POSIX PSP paths + startup loading state). |
| [`v4.4.0-beta1`](https://github.com/waddey/ko.slot/releases/tag/v4.4.0-beta1) *(Legacy `ko.slot`)* | [APK (`fyi.slot.konkr`)](https://github.com/waddey/ko.slot/releases/download/v4.4.0-beta1/ko-slot-4.4.0-beta1-arm64.apk) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v4.4.0-beta1/SHA256SUMS.txt) | First beta with zero-setup bundled PSP, CPU/GPU capability alerts, all 8 QoL features, and 7-tab Settings. |
| [`v4.3.6-modern`](https://github.com/waddey/ko.slot/releases/tag/v4.3.6-modern) *(Legacy Stable)* | [APK (`fyi.slot.konkr`)](https://github.com/waddey/ko.slot/releases/download/v4.3.6-modern/ko-slot-4.3.6-modern-arm64.apk) · [`SHA256SUMS.txt`](https://github.com/waddey/ko.slot/releases/download/v4.3.6-modern/SHA256SUMS.txt) | Safer Duplicate ROM removal, guarded Restart/Exit edge cases, and flat-theme CI fix. |

> **Upgrade Note:** Standalone **`ko.`** uses package ID **`com.ef50.ko`** and installs fresh alongside legacy `ko.slot` (`fyi.slot.konkr`). After installing once, future updates arrive via **Settings → System → Check for Updates** (which only tracks `ko-*-arm64.apk` releases).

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
| Legacy OpenGL shelf baseline | 550.8 MB | 578.6 MB | 2.0× density, 160-face GL LRU, 120 prefetch |
| Low-RAM tiering pass | 200.1 MB | 291.8 MB | Auto RAM tiering, Platforms checklist, Flat theme |
| **Pure-Kotlin UI (`ko.`)** | **22.5 MB** *(−96%)* | **123.4 MB** *(−79%)* | **0 KB GLES**, **28 KB SwapPss**, pure Kotlin Views, 53 SVGs, lazy GL |

---

## Credits & Upstream Attribution

**`ko.`** is maintained by **waddey** as a standalone pure-Kotlin console frontend with themes, UI/icon scaling, controller profiles, SVG button glyphs, universal hardware key detection/remapping, CPU/GPU capability alerts, and bundled PSP beta. Full credit to the upstream foundations that make it possible:

- **[Baggio94/slot-for-android](https://github.com/Baggio94/slot-for-android)** — Android native libretro runtime, RetroAchievements integration, save sync, and tooling.
- **[Brandon Kowalski](https://github.com/BrandonKowalski/slot)** — original **slot.** playshell.
- **[Markus (MarkusMaribu)](https://github.com/MarkusMaribu)** — original artwork.
- **[Libretro Team & Core Authors](https://www.libretro.com/)** — emulation cores powering `ko.`: mGBA, gpSP, Gambatte, SameBoy, FCEUmm, Nestopia, Snes9x, bsnes, Genesis Plus GX, PicoDrive, Gearsystem, Beetle PCE / NGP / WonderSwan / Lynx, FinalBurn Neo, Geolith, PokeMini, Fake-08, and **PPSSPP** (Henrik Rydgård & Libretro PPSSPP).
- **[RetroAchievements](https://retroachievements.org/) & [rcheevos](https://github.com/RetroAchievements/rcheevos)** — achievement tracking and offline badge caching.
- **Kotlin & Android Open Source Project (AOSP)** — platform UI, input framework, and vector rendering.

## Build Notes

```bash
# 1. Build native libretro host library (Rust 1.96 + NDK r27c)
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
