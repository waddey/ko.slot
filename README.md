<p align="center"><img src=".github/resources/slot-for-android-hero.png" alt="slot. for Android on an Anbernic RG Rotate, a KONKR Pocket Advance, a Retroid Pocket Classic and a KONKR Pocket Block" width="100%"></p>

# slot. for Android

**A cartridge-first playshell for Android handhelds.**

An unofficial Android port of [slot.](https://slot-cfw.fyi/#hero). Games appear as cartridges on a shelf: pick one, insert it and play.

## Downloads

[![Download v3.4.0-lowram-arcade (Release APK)](https://img.shields.io/badge/Download-v3.4.0--lowram--arcade%20(Release%20APK)-2ea44f?style=for-the-badge&logo=android&logoColor=white)](https://github.com/waddey/slot-for-android-lowram/releases/download/v3.4.0-lowram-arcade/slot-for-android-v3.4.0-lowram-arcade-release.apk)
[![Download v3.4.0-lowram.3 (Base Low-RAM)](https://img.shields.io/badge/Download-v3.4.0--lowram.3%20(Base%20Low--RAM)-0969da?style=for-the-badge&logo=android&logoColor=white)](https://github.com/waddey/slot-for-android-lowram/releases/download/v3.4.0-lowram.3/slot-for-android-3.4.0-lowram.3-arm64.apk)

| Release | Download | What's Included |
| --- | --- | --- |
| **[`v3.4.0-lowram-arcade`](https://github.com/waddey/slot-for-android-lowram/releases/tag/v3.4.0-lowram-arcade)** *(Recommended for Arcade)* | [Release APK (`fyi.slot.konkr`, 107.5 MB)](https://github.com/waddey/slot-for-android-lowram/releases/download/v3.4.0-lowram-arcade/slot-for-android-v3.4.0-lowram-arcade-release.apk) · [Side-by-side Debug APK (`fyi.slot.konkr.diag`, 112 MB)](https://github.com/waddey/slot-for-android-lowram/releases/download/v3.4.0-lowram-arcade/slot-for-android-v3.4.0-lowram-arcade.apk) | **Base v1 low-RAM optimizations + dedicated `ARCADE` shelf + full FinalBurn Neo core** (CPS1/2/3, Capcom, Konami, Sega, Cave, Neo Geo, and more). Use the release APK to replace stock `slot.`, or the debug APK to test alongside it. |
| **[`v3.4.0-lowram.3`](https://github.com/waddey/slot-for-android-lowram/releases/tag/v3.4.0-lowram.3)** *(Base Low-RAM v3)* | [Release APK (`fyi.slot.konkr`, 93.2 MB)](https://github.com/waddey/slot-for-android-lowram/releases/download/v3.4.0-lowram.3/slot-for-android-3.4.0-lowram.3-arm64.apk) · [Root Drop-in `libslot_android.so` (74.3 MB)](https://github.com/waddey/slot-for-android-lowram/releases/download/v3.4.0-lowram.3/libslot_android.so) · [`SHA256SUMS.txt`](https://github.com/waddey/slot-for-android-lowram/releases/download/v3.4.0-lowram.3/SHA256SUMS.txt) | **Non-arcade low-RAM v3** (keeps stock Neo Geo-only FBNeo subset): **Check off platforms** (`Menu → Library → Platforms`, ON/OFF toggle backed by `hidden_systems`), **fully automatic Low-RAM Mode** based on actual `/proc/meminfo` `MemTotal` (`<= 2.2 GiB` Ultra 1×, `<= 3.5 GiB` Balanced 4/3×, `> 3.5 GiB` Full), **built-in Flat theme** (matte dark slate, zero mosaic pattern/blur fast path), plus all v2 features (lazy bar themes, 8 MiB rewind cap, Compact Labels, Ayaneo Extra Keys `753`/`754`, GitHub Releases updater). |

> **Signing note:** `v3.4.0-lowram`, `v3.4.0-lowram.2`, `v3.4.0-lowram.3`, and `v3.4.0-lowram-arcade` release APKs are all signed with the same community key (`CN=slot-lowram`), so upgrading between them works in-place. Installing over upstream `fyi.slot.konkr` requires uninstalling first (back up your saves/labels).

**[All Releases](https://github.com/waddey/slot-for-android-lowram/releases)** · **[Upstream Wiki](https://github.com/Baggio94/slot-for-android/wiki)**

---

## About This Low-RAM Fork

This repository is a low-RAM backup fork of **[Baggio94/slot-for-android](https://github.com/Baggio94/slot-for-android)** (`v3.4.0`), tuned specifically for **3 GB RAM Android handhelds** such as the **Ayaneo Pocket Air Mini (MT8185V, 1280×960, GammaOS Next Lite)**.

All credit for **slot. for Android** goes to **[Baggio94](https://github.com/Baggio94)**, original **slot.** to **[Brandon Kowalski](https://github.com/BrandonKowalski/slot)**, and its artwork to **[Markus](https://github.com/MarkusMaribu)**. This fork only adjusts internal density/cache caps to cut native memory usage roughly in half.

### Why It Was Patched
On a 1280×960 screen with 2.8 GB usable RAM, stock `v3.4.0`:
- Set `slot_ui::density::set_scale(960 / 480)` = **`2.0×`**, multiplying every cached console slot bar, bezel, home mould, shadow, font glyph, and cartridge face by **2.25×–4×** in `slot-ui`'s `OnceLock` caches and Mali's GLES driver (~351 MB in `scudo:secondary`).
- Cached **`160`** cartridge faces in the GLES LRU (`CART_TEXTURE_CACHE_CAPACITY`), prefetched **`120`** on idle (`CART_IDLE_PREFETCH_CAP`), and filled **`2500`** faces to disk (`DISK_FILL_CAP`), even though its own comment assumed 96 faces on a 4 GB KONKR.

### Changes Made
1. **`crates/slot-android/src/runtime/startup.rs`** — capped `slot_ui::density::set_scale` at **`4/3` (`1.33×`, KONKR density)** instead of `2.0×`.
2. **`crates/slot-ui/src/native_assets.rs`** — matched `native_scale()` cap at **`4/3`**.
3. **`crates/slot-android/src/runtime.rs`** — lowered cache limits for 3 GB devices:
   - `CART_TEXTURE_CACHE_CAPACITY`: `160` → **`48`**
   - `CART_IDLE_PREFETCH_CAP`: `120` → **`24`**
   - `CART_LOOK_AHEAD`: `6` → **`3`**
   - `DISK_FILL_CAP`: `2500` → **`500`**

### Measured Impact (Ayaneo Pocket Air Mini, GammaOS Next Lite v1.3.2, 3,537 carts)
| Metric | Before (Stock `v3.4.0`) | After (Patched) | Change |
|---|---:|---:|---:|
| **Konkr Native Heap Alloc** | 550.8 MB (404 MB at boot) | **247.7 MB** | **−303 MB (−55%)** |
| **Konkr Native Heap Size** | 590.1 MB (437 MB at boot) | **277.3 MB** | **−313 MB (−53%)** |
| **`scudo:secondary` total** | 351.5 MB | **154.4 MB** | **−197.1 MB (−56%)** |
| **Konkr Total PSS** | 578.6 MB (492 MB at boot) | **386.7 MB** | **−192 MB (−33%)** |
| **Konkr SwapPss** | 515.9 MB | **0.9 MB** | **−515 MB (−99.8%)** |
| **System zRAM Used** | 672 MB | **176 MB** | **−496 MB (−74%)** |
| **System Free RAM** | 160 MB | **349 MB** | **+189 MB (+118%)** |

### Build & Deploy Notes
Because `fyi.slot.konkr` v3.4.0 ships with `extractNativeLibs=true`, you can compile only `libslot_android.so` (without resigning the APK or wiping app data on a rooted device):
```bash
export SLOT_VERSION=3.4.0
rustup toolchain install 1.96
rustup target add aarch64-linux-android --toolchain 1.96
cargo +1.96 build --locked --release --target aarch64-linux-android -p slot-android
llvm-strip --strip-unneeded target/aarch64-linux-android/release/libslot_android.so
```

---

## Dedicated Arcade Shelf (Full FinalBurn Neo)

Release **[`v3.4.0-lowram-arcade`](https://github.com/waddey/slot-for-android-lowram/releases/tag/v3.4.0-lowram-arcade)** adds a dedicated **`ARCADE`** shelf on top of all low-RAM optimizations above.

- **Full FBNeo core:** Replaced the stock `FinalBurn Neo (neogeo subset)` (8.8 MB) with the full official libretro nightly **`libfbneo_libretro.so`** (`arm64-v8a`, 81.3 MB uncompressed), enabling **CPS1, CPS2, CPS3, Capcom, Konami, Sega, Cave, Neo Geo**, and more.
- **Code changes:** Added `Platform::Arcade` across `slot-store`, `slot-ui`, and `slot-android`, plus `Systems.ARCADE` and folder routing in `android/app/src/main/java/fyi/slot/konkr/` (`Systems.kt`, `RomLibrary.kt`). Reuses the Neo Geo shell/shader/bezel settings initially.
- **Supported ROM folders:** `arcade`, `fbneo`, `cps1`, `cps2`, `cps3`, `mame` (`.zip` / `.7z` FBNeo-compatible sets — non-merged sets recommended).
- **Routing:** Neo Geo sets stay on the **`NEOGEO`** shelf; non-Neo-Geo arcade sets route to **`ARCADE`** and do **not** require `neogeo.zip`.
- **Side-by-side install:** The `v3.4.0-lowram-arcade` debug APK uses package ID **`fyi.slot.konkr.diag`**, so it installs alongside stock `fyi.slot.konkr` without touching existing saves or labels.
- **Credits:** Thanks to **[FinalBurn Neo / Libretro](https://github.com/libretro/FBNeo)** for the full FBNeo core.

---

## Why I made this port

When I watched [Russ from Retro Game Corps showcase slot.](https://www.youtube.com/watch?v=vndbnpH0QoE&t=1167s), I thought it would be perfect for the KONKR Pocket Advance, a handheld I mostly use for Game Boy Advance games.

The round button on top of the KONKR fits slot. naturally: press it to insert a cartridge, hold it while playing to eject it. It feels close to handling a real cartridge.

The port has since grown to other Android handhelds and more systems. The goal stays the same as the original: less time in menus, more time playing.

## Highlights

- **Cartridges first.** Games are cartridges on a shelf, with their real labels, insert and eject animations and sounds.
- **15 systems, and Android.** From Game Boy to Neo Geo, PC Engine and PICO-8, with a choice of cores, and PokeDaisy for the Pokémon games. Android games have their own cartridges and shelf too.
- **Collections.** Custom shelves with games from any system, hidden games and systems, and an edit mode to sort everything.
- **Cart Studio and themes.** Labels, shell colours and shapes edited on the handheld, with a theme and a wallpaper per shelf.
- **Screen options.** LCD and CRT shaders, overlays and effects, per system or per game, plus custom RetroArch shaders and overlays.
- **Multiplayer.** Link Cable and two-player netplay with rollback, on the same Wi-Fi or over the Internet, and Cart Share to share a game with another handheld.
- **slot. folder.** Saves, labels, collections and settings carried to another handheld, compatible with RetroArch and Syncthing.
- **RomM.** Game and BIOS downloads, and save sync, with a self-hosted RomM server.
- **Cheats.** RetroArch's cheat database built in, plus custom cheat files.
- **RetroAchievements**, online or offline.

## Getting Started

1. Download the low-RAM APK or `libslot_android.so` from [Releases](https://github.com/waddey/slot-for-android-lowram/releases/latest) (on top of the upstream APK from [Baggio94/slot-for-android](https://github.com/Baggio94/slot-for-android/releases/latest) if using the drop-in `.so`) and install it on an Android handheld (Android 12 or later).
2. Open slot., press **START → Library → Choose ROM Folder**, and select the games folder.
3. Pick a cartridge, insert it, and play.

For PICO-8, place the Raspberry Pi build (`pico-8_*_raspi.zip`) in the BIOS folder and refresh the library to unlock the Splore cartridge. Games added to favorites in Splore automatically appear on the PICO-8 shelf.

The [Tour](https://github.com/Baggio94/slot-for-android/wiki/Tour) explains slot. in five minutes.

## Controls

The **slot. cap** is the KONKR's round top button, the Retroid Pocket Classic's centre key and the RG Rotate's middle button. Other handhelds use **A** and the **SELECT** shortcuts.

| Button | On the shelf (press · hold) | While playing |
| --- | --- | --- |
| **A** / slot. cap | Play · play from the start | slot. cap: game menu · hold: save and eject |
| **B** | All shelves · other shelves page | |
| **X** | Cart Studio · share the game | **SELECT + X**: game menu |
| **Y** | Favorite · add to a collection | **SELECT + Y**: screen settings |
| **SELECT** | Choose the core · edit mode | Hotkey button |
| **START** | Main menu | **SELECT + START**: save and eject |
| **L1 / R1** | Previous / next shelf | **SELECT + L1 / R1**: load / save a state |
| **L2 / R2** | Systems ⇄ collections · hold both: delete | Hold: rewind / fast forward |

Touch: swipe to browse, tap the middle cartridge to play, hold one finger for the edit mode, two fingers for Cart Studio, swipe two fingers up to share. Every shortcut and gesture is on [Controls & Hotkeys](https://github.com/Baggio94/slot-for-android/wiki/Controls-and-Hotkeys).

## Documentation

The [Wiki](https://github.com/Baggio94/slot-for-android/wiki) covers everything, from installing to every setting, and [Troubleshooting & FAQ](https://github.com/Baggio94/slot-for-android/wiki/Troubleshooting-and-FAQ) lists common problems.

## Credits & License


Thanks to **[Brandon Kowalski](https://github.com/BrandonKowalski/slot)**, creator of the original [slot.](https://slot-cfw.fyi/), **[Markus](https://github.com/MarkusMaribu)** for its artwork, and to the authors of the emulation cores, shaders, overlays and tools slot. for Android uses.

The full list of contributors and third-party acknowledgements is available on the [Credits](https://github.com/Baggio94/slot-for-android/wiki/Credits) page.

This is an unofficial community port, not affiliated with or endorsed by the original Slot developers or any handheld manufacturer. The Slot-derived source code is distributed under the [GNU GPL-3.0](LICENSE). Third-party components keep their own licenses, listed in [licenses](licenses).
