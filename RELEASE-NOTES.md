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
