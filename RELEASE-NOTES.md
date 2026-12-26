## ko. v1.0.0-beta1 (Standalone Release — `com.ef50.ko` + PSP Rendering Fix)

### What's New
- **Standalone App Identity: `ko.` (`com.ef50.ko`)**
  - Rebranded from `ko.slot` (`fyi.slot.konkr`) to standalone **`ko.`** (`com.ef50.ko`, `versionCode = 1`, `versionName = 1.0.0-beta1`).
  - Installs cleanly as a separate app alongside legacy `ko.slot` / `slot.` installations. Its built-in updater only tracks standalone `ko-*-arm64.apk` releases.
  - Preserves full attribution & credits to upstream foundations (Baggio94 / `slot-for-android`, Brandon Kowalski / `slot.`, Markus / `MarkusMaribu`, Libretro, and PPSSPP).
- **Fixed PSP Black Screen & Sound-Only Rendering Bug**
  - Fixed `libretro.h` ABI constants in `slot-retro/src/ffi.rs`: `GET_PREFERRED_HW_RENDER` (`56`), `HW_CONTEXT_OPENGLES3` (`4`), `HW_CONTEXT_OPENGLES_VERSION` (`5`), and rejected `HW_CONTEXT_VULKAN` (`6`) as OpenGL ES.
  - Expanded GLES 3.0 / 2.0 state isolation in `hw_render.rs` after `PPSSPP`'s `retro_run()` (unbinds samplers `0..8`, vertex attrib divisors `0..8`, vertex attrib arrays `1..8`, UBO/PBO buffers, GLES3 unpack/pack row length, stencil/blend/cull/polygon-offset/alpha-to-coverage state, and texture units `0..3`) so PPSSPP never poisons `GamePass` sampling into a black screen while audio plays.
  - Added atomic `CURRENT_FBO` and a process-wide read-only `SharedEnv` snapshot so PPSSPP's background `EmuThread` receives valid `GET_CURRENT_FRAMEBUFFER`, `GET_SYSTEM_DIRECTORY`, `GET_SAVE_DIRECTORY`, `GET_USERNAME`, and `GET_VARIABLE` responses.
  - Added dynamic FBO resizing on `SET_SYSTEM_AV_INFO` and `video_refresh` resolution changes.
  - Fixed `GamePass::draw()` for hardware-rendered frames to always use the guaranteed-compiled base `None/Off` shader program (regardless of LCD effect setting) and skip software-framebuffer `prepare()` passes while a HW frame is active.
  - Replaced nonexistent `ppsspp_block_transfer_gpu` with valid core options: `ppsspp_skip_buffer_effects = "disabled"`, `ppsspp_skip_gpu_readbacks = "disabled"`, `ppsspp_software_rendering = "disabled"`, and `ppsspp_inflight_frames = "1"`.

### Upgrade Note
- Because `com.ef50.ko` is a brand-new standalone package ID, install this APK once alongside (not over) legacy `ko.slot`. Future updates arrive automatically via `ko.`'s built-in updater.

### Verification
- Package ID: `com.ef50.ko` (`ko.`), `versionCode = 1`, `versionName = 1.0.0-beta1`, ABI: `arm64-v8a`
- Signed with `CN=slot-lowram, O=community, C=US` (`305cbbe5b913172971838f48abc5c69dee0ac35b1cb8b34161671d94ad5765db`).

---

## ko.slot v4.4.0-beta2 (Pre-release — Critical Launch Crash Hotfix)

### Fixes
- **Fixed Game Launch Crash Across All Platforms (Theme TOML Corruption)**
  - Normalized line endings in all 5 built-in theme files (`dark.toml`, `flat.toml`, `light.toml`, `oled.toml`, `original.toml`) to remove stray bare CR (`\r\r\n`) bytes inserted when `shelves.PSP` was added in `v4.4.0-beta1`. Previously this caused TOML parsing to fail on all built-in themes and crash inside `Engine::new()` on the first game launch.
  - Hardened `themes::parse()` to normalize CRLF / bare CR line endings before parsing any theme file.
- **Fixed PPSSPP Chip Preview Face (`board.rs`)**
  - Removed the invalid `Core::Ppsspp => Some(HomeMould::Android)` mapping that produced a `0×0` chip texture during cold renderer initialization.
- **Fixed Direct-Path PSP Disc Launch & Fullpath Loading**
  - Updated `GameSession::open_internal` to derive a deterministic 16-byte hex ID from the path hash when opening direct POSIX PSP disc images (`.iso`, `.cso`, `.chd`, `.pbp`), avoiding the `"Unsafe ROM cache file name"` error.
  - Enabled libretro `need_fullpath` streaming unconditionally for `libppsspp_libretro.so` (even for files under 64 MiB) and skipped `identify_home` on PSP images.
- **Hardened Cold Renderer Init Across JNI**
  - Wrapped `Engine::new()` in `std::panic::catch_unwind` inside `nativeSurfaceCreated` so unexpected renderer init failures log cleanly and return `0` instead of aborting the process.
- **Fixed Cold-Startup `"No ROM folder selected"` Flash**
  - Shows `"Loading library…"` while the cached library loads asynchronously when a ROM folder is already saved, clearing automatically once games load (or after a short fallback timeout).

### Verification
- Package ID: `fyi.slot.konkr` (`ko.slot`), `versionCode = 841`, `versionName = 4.4.0-beta2`, ABI: `arm64-v8a`
- Signed with `CN=slot-lowram, O=community, C=US` (`305cbbe5b913172971838f48abc5c69dee0ac35b1cb8b34161671d94ad5765db`) for seamless upgrades from `v4.3.x` and `v4.4.0-beta1`.

---

## ko.slot v4.4.0-beta1 (Pre-release — Built-in PSP Beta)

### What's New
- **Built-in PSP (Beta — Zero BIOS Setup)**
  - Bundled `libppsspp_libretro.so` (`arm64-v8a`) and lean `ppsspp_assets.zip` (86 files: `flash0`, fonts, `compat.ini`, shaders, and English strings). Assets auto-extract on first PSP launch — **no BIOS download or manual setup required**.
  - Drop `.iso`, `.cso`, `.chd`, or `.pbp` files into your `psp/` folder and play just like any other platform.
  - Direct-path loading for large PSP disc images (avoids multi-GB cache copies) + bounded cache eviction fallback, **OpenGL ES 3.0 hardware rendering**, and **true analog stick support** (`DEVICE_ANALOG` with configurable deadzone).
  - RetroAchievements, Rewind, and Run-Ahead are disabled on PSP in this beta to keep memory footprint lean.
- **Broad Processor & GPU Support + Hardware Capability Alerts**
  - Dynamic **OpenGL ES 3.0 / 2.0** context selection (`SlotPresenter`) and automatic `DEPTH24_STENCIL8` → `DEPTH_COMPONENT16` framebuffer completeness fallback (`hw_render.rs`) for Adreno, Mali, Immortalis, Xclipse, PowerVR, and Tegra GPUs.
  - Added **`HardwareCapabilities`** probe + scrollable **Hardware & Compatibility Report** (`Settings → System`) showing SoC, CPU cores, ABIs, RAM, GPU vendor/renderer, GLES version, PSP tier, vibrator, Wi-Fi, and Bluetooth status.
  - Alerts clearly before launching PSP on limited/unsupported hardware (with a safe `1× + Auto Frameskip` option), when picking a PSP resolution above your GPU's recommended tier, or when toggling Haptics / Wi-Fi / Bluetooth on devices missing that hardware.
- **All 8 New Quality-of-Life Features**
  1. **Custom Collections** (`Kids Picks`, `Multiplayer`, `RPGs`, `Quick Play`, or custom name) on the home strip & Options sheet.
  2. **Playtime & Last-Played Badges** (`konkr-playtime.json`) with **Recently Played** / **Most Played** sort modes.
  3. **Sleep Timer & Bedtime Lock** (`15/30/45/60/90m`) with `5m`/`1m` warnings, Pause Menu countdown, and optional parent unlock dialog.
  4. **One-Press ZIP Backup & Restore** (`Settings → Advanced`) for `Saves/`, `Config/`, `konkr-*.json`, and UI settings (zip-slip protected).
  5. **Region Priority & Exact SHA-1 Duplicate Removal** (`USA` / `Europe` / `Japan` / `World First`, `Smart Title` or `Title + Exact SHA-1`).
  6. **Quick Letter-Jump HUD Pill** on `R2`.
  7. **On-Device Missing Cover Fetch** (`Settings → Library`).
  8. **Per-Platform Grid Focus Memory** across `L1` / `R1`.
- **Expanded 7-Tab Settings**
  - Added dedicated **Emulation** tab plus **Accent Color** (6 presets), **Grid Columns Override** (`Auto`/`2–6`), **Show Card Titles**, **Clock 12h/24h**, **Show Bottom Button Hints**, **Auto Save & Resume State**, **Show FPS Counter**, **Fast-Forward Speed**, **PSP Resolution / Frameskip / Confirm Button**, and **Analog Deadzone / Stick-as-D-Pad in 2D Cores**.

### Verification
- Package ID: `fyi.slot.konkr` (`ko.slot`), `versionCode = 840`, `versionName = 4.4.0-beta1`, ABI: `arm64-v8a`
- Signed with `CN=slot-lowram, O=community, C=US` (`305cbbe5b913172971838f48abc5c69dee0ac35b1cb8b34161671d94ad5765db`) for seamless upgrades from `v4.3.x`.
