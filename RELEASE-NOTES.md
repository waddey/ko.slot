## ko.slot v4.3.6-modern

### What's New & Fixed
- **Safer Duplicate ROM Removal (`Settings → Advanced`)**
  - Fixed favorite and recent protection to match portable game keys (`GameKeys.name`) as well as raw SAF URIs.
  - Added local `Saves/` and `States/` inspection (by digest and ROM stem) so ROMs with saves or save states are always protected.
  - Never marks any protected copy (favorite, recent, or saved) for deletion when multiple variants share a title.
  - Replaced blanket `(...)` / `[...]` stripping with an allowlist of region, language, revision, pre-release, and dump tags so multi-disc/side games (`Disc 1`/`Disc 2`, `Side A`/`Side B`), fan translations (`[T+Eng]`, `(English)`), and ROM hacks (`(Kaizo)`) are preserved instead of merged.
- **In-Game Restart & Exit Reliability**
  - Guarded **Restart Game**'s delayed relaunch with the launch serial and cancelled pending restarts on Home/Exit so exiting during restart never relaunches the game.
  - Routed `Space` and custom **Exit Game** hotkeys through the full Home exit flow (`wakeCarouselRender` + launch-abort fallback).
  - Updated the Hide Game confirmation message to point to **Settings → Advanced**.
- **CI, Tests & Default Branch Sync**
  - Synced `main` with `lowram` (`v4.3.5-modern` + fixes) and removed the stale Arcade leftover.
  - Fixed JNI bridge directory scanning (`ui/` & `input/`), Classic GL menu render tests (including the 5th `Flat` theme), and missing modal heading exports (`BACK TO KO.SLOT`, `CREDITS & LIBRARIES`, `REMOVE DUPLICATE ROMS`).
  - Updated GitHub Actions release packaging to fall back to pinned upstream PokeDaisy source when no draft release is present and to publish `ko-slot-<version>-arm64.apk`.

### Verification
- Package ID: `fyi.slot.konkr` (`ko.slot`), `versionCode = 830`, `versionName = 4.3.6-modern`
- Seamless in-app upgrade from `v4.3.5-modern` and earlier `ko.slot` builds when signed with the same release certificate.
