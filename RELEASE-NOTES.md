## ko. v1.0.0-beta1 (Pre-release — `com.ef50.ko`)

### Highlights
- **Standalone App Identity (`com.ef50.ko`)**
  - First standalone release of **`ko.`** (`com.ef50.ko`, `versionCode = 1`, `versionName = 1.0.0-beta1`), hosted at https://github.com/waddey/ko.
  - Built-in updater exclusively tracks `ko-*-arm64.apk` releases from `waddey/ko`.
- **Ultra-Low RAM & Low-CPU Architecture**
  - **0 FPS idle / 0 KB GLES on Home Screen:** OpenGL ES stays completely off while browsing, waking lazily only when launching a game.
  - **~22.5 MB native heap / ~123 MB total PSS** on 3,500+ game libraries with a hard-capped 12 MB `RGB_565` thumbnail cache and automatic `/proc/meminfo` low-RAM tiering (`1.0×` ≤ 2.2 GiB, `4/3×` ≤ 3.5 GiB, Full > 3.5 GiB).
  - **100% event-driven UI:** Zero background polling loops; clock, battery, Wi-Fi, and Bluetooth use Android `BroadcastReceiver`s and pause during gameplay.
  - Direct-path streaming for large PSP disc images (no multi-GB cache copies), 900 ms hover pre-warm debounce, and `onTrimMemory()` / `onLowMemory()` cleanup.
- **Built-in PSP (Beta — Zero BIOS Setup) & Black-Screen Rendering Fix**
  - Bundled `libppsspp_libretro.so` (`arm64-v8a`) and lean `ppsspp_assets.zip` (86 files) — auto-extracts on first PSP launch with no manual downloads or BIOS setup.
  - Fixed `libretro.h` hardware-render ABI constants (`GET_PREFERRED_HW_RENDER = 56`, `HW_CONTEXT_OPENGLES3 = 4`, `HW_CONTEXT_OPENGLES_VERSION = 5`, rejecting Vulkan `6`).
  - Expanded GLES 3.0 / 2.0 state isolation after PPSSPP's `retro_run()` (samplers, divisors, attrib arrays, UBO/PBO, pixel-store row lengths, stencil/blend/cull/polygon-offset state, texture units) to prevent black screens while audio plays.
  - Added atomic `CURRENT_FBO`, thread-safe read-only `SharedEnv` snapshot for PPSSPP's `EmuThread`, dynamic FBO resizing, guaranteed base `None/Off` shader path for HW frames, and valid buffered-rendering options (`ppsspp_skip_buffer_effects`, `ppsspp_skip_gpu_readbacks`, `ppsspp_software_rendering`, `ppsspp_inflight_frames`).
- **Broad Processor & GPU Support + Hardware Alerts**
  - Dynamic OpenGL ES 3.0 → 2.0 context & depth/stencil FBO fallbacks across Adreno, Mali, Immortalis, Xclipse, PowerVR, and Tegra GPUs, plus live **Hardware & Compatibility Report** and alerts in Settings.
- **Full Feature Set**
  - Pure-Kotlin **Dark / AMOLED Black / Light** themes, 6 accent colors, display/icon scaling, full-cover ambient stage cards, universal key detector & controller profiles, Custom Collections, Playtime badges & sorting, Sleep Timer / Bedtime Lock, ZIP Backup & Restore, Region Priority + exact SHA-1 Duplicate Removal, `R2` Letter-Jump HUD pill, Cover Fetch, Per-Platform Focus Memory, Kid-Safe Mode, and 7-tab Settings.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **PPSSPP** (Henrik Rydgård), **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.

### Verification
- Package ID: `com.ef50.ko`, App Label: `ko.`, `versionCode = 1`, `versionName = 1.0.0-beta1`, ABI: `arm64-v8a`
- Signed with `CN=slot-lowram, O=community, C=US` (`305cbbe5b913172971838f48abc5c69dee0ac35b1cb8b34161671d94ad5765db`)
