package com.ef50.ko

import android.content.Context
import android.net.Uri
import android.opengl.GLSurfaceView
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.ef50.ko.input.ConsoleAction
import com.ef50.ko.input.ConsoleKeyEngine
import com.ef50.ko.input.KeyMapperOverlay
import com.ef50.ko.input.KeyTrigger
import com.ef50.ko.ui.CollectionsStore
import com.ef50.ko.ui.ConsoleShellView
import com.ef50.ko.ui.ConsoleStore
import com.ef50.ko.ui.ConsoleTheme
import com.ef50.ko.ui.ConsoleTheme.dp
import com.ef50.ko.ui.ConsoleTheme.styleLabel
import com.ef50.ko.ui.ConsoleTheme.styleTitle
import com.ef50.ko.ui.InGameMenuOverlay
import com.ef50.ko.ui.PlaytimeStore
import com.ef50.ko.ui.SpaceKeyAction
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

/* Zero-GL Minimal Flat Dark Kotlin console UI lifecycle, lazy GL core launcher, and key routing. */

private val organizerWorker = Executors.newSingleThreadExecutor { r ->
    Thread(r, "ko-organizer").apply { isDaemon = true }
}

internal fun MainActivity.mountConsoleUi(frame: FrameLayout) {
    ConsoleTheme.syncTheme(this)
    ConsoleTheme.syncScale(this)
    val shell = ConsoleShellView(
        context = this,
        keyEngine = keyEngine,
        versionName = BuildConfig.VERSION_NAME,
        onLaunchRom = { entry, fresh -> launchGameFromConsoleUi(entry, fresh) },
        onFocusRom = { uri -> warmRomFromConsoleUi(uri) },
        onLaunchApp = { pkg ->
            packageManager.getLaunchIntentForPackage(pkg)?.let {
                runCatching { startActivity(it) }
            } ?: SlotToast.makeText(this, "Cannot launch app.", Toast.LENGTH_SHORT).show()
        },
        onSelectCore = { uri, core ->
            runCatching {
                val cfgDir = File(filesDir, "Config").apply { mkdirs() }
                val file = File(cfgDir, "selected_core.ini")
                val key = GameKeys.key(uri)
                val lines = if (file.isFile) file.readLines(Charsets.UTF_8).toMutableList() else mutableListOf()
                val idx = lines.indexOfFirst { it.substringBefore('=').trim() == key }
                if (idx >= 0) lines[idx] = "$key=$core" else lines.add("$key=$core")
                file.writeText(lines.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
                SlotToast.makeText(this, "Core set to ${core.uppercase(Locale.ROOT)}", Toast.LENGTH_SHORT).show()
            }
        },
        onHideGame = { uri ->
            organizerWorker.execute {
                val cmd = JSONObject().put("action", "hide_game").put("key", GameKeys.name(uri)).put("enabled", true)
                runCatching { nativeOrganizerRequest(cmd.toString()) }
            }
        },
        onConfirmHideGame = { title, onConfirmed ->
            runCatching {
                val dialog = SlotModalDialog(
                    this,
                    "HIDE GAME",
                    "Hide \"$title\" from your shelves? You can restore hidden games anytime in Settings → Advanced.",
                )
                dialog.addButton("Keep Game") { dialog.dismiss() }
                dialog.addButton("Hide Game") {
                    dialog.dismiss()
                    onConfirmed()
                }
                dialog.show()
            }
        },
        onRestoreHiddenGames = {
            organizerWorker.execute {
                var restored = 0
                runCatching {
                    val raw = nativeOrganizerRequest("""{"action":"read"}""") ?: return@runCatching
                    val arr = JSONObject(raw).optJSONObject("data")?.optJSONArray("hidden_games")
                        ?: return@runCatching
                    for (i in 0 until arr.length()) {
                        val key = arr.optString(i).trim()
                        if (key.isNotEmpty()) {
                            val cmd = JSONObject().put("action", "hide_game").put("key", key).put("enabled", false)
                            nativeOrganizerRequest(cmd.toString())
                            restored++
                        }
                    }
                }
                runOnUiThread {
                    if (!isDestroyed) {
                        val msg = if (restored > 0) "Restored $restored hidden game${if (restored == 1) "" else "s"}"
                        else "No hidden games found"
                        SlotToast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                        if (restored > 0) refreshLibrary()
                    }
                }
            }
        },
        onRemoveDuplicateRoms = { removeDuplicateRomsFromConsoleUi() },
        onThemeChangedExternal = {
            rootFrame?.setBackgroundColor(ConsoleTheme.bg)
        },
        onTogglePlatform = { platformKey, hideNow ->
            organizerWorker.execute {
                val cmd = JSONObject().put("action", "hide_system").put("key", platformKey).put("enabled", hideNow)
                runCatching { nativeOrganizerRequest(cmd.toString()) }
            }
        },
        onPickRomFolder = { openRomFolderPicker() },
        onPickBiosFolder = { openBiosFolderPicker() },
        onRefreshLibrary = { refreshLibrary() },
        onPickSaveFolder = { openSharedFolderPicker(MainActivity.SAVE_REQUEST) },
        onPickStateFolder = { openSharedFolderPicker(MainActivity.STATE_REQUEST) },
        onCheckUpdates = { slotUpdater.check(true) },
        onInstallUpdate = { installUpdate() },
        onOpenRa = { openRetroAchievementsAccount() },
        onShowCredits = {
            runCatching {
                val dialog = SlotModalDialog(
                    this,
                    "CREDITS & LIBRARIES",
                    "ko. — Modern Kotlin Console (GPL-3.0-or-later)\n" +
                        "Scroll with D-Pad Up / Down\n\n" +
                        "STANDALONE APP\n" +
                        "• waddey — ko. pure-Kotlin frontend, themes, hardware probe, key mapper & bundled PSP beta\n\n" +
                        "UPSTREAM FOUNDATIONS & CREDITS\n" +
                        "• Baggio94 — slot-for-android (Android native libretro runtime, RA, save sync & tooling)\n" +
                        "• Brandon Kowalski — Original slot. playshell\n" +
                        "• Markus (MarkusMaribu) — Original artwork\n\n" +
                        "BUILT-IN LIBRETRO CORES\n" +
                        "• Libretro Team / RetroArch — libretro API\n" +
                        "• mGBA, gpSP, Gambatte, PokeDaisy (GBA / GB / GBC)\n" +
                        "• FCEUmm, Nestopia (NES)\n" +
                        "• Snes9x, bsnes (SNES)\n" +
                        "• Genesis Plus GX, PicoDrive, Gearsystem (MD / SMS / GG)\n" +
                        "• Beetle PCE / PCE Fast, Beetle NGP, RACE (PCE / NGP)\n" +
                        "• Beetle WonderSwan, Handy, Beetle Lynx (WS / Lynx)\n" +
                        "• FinalBurn Neo, Geolith, PokeMini, Fake-08\n" +
                        "• PPSSPP (PSP Beta — Henrik Rydgård & Libretro PPSSPP)\n\n" +
                        "ANDROID & KOTLIN LIBRARIES\n" +
                        "• Kotlin Standard Library & Android Open Source Project (AOSP)\n" +
                        "• AndroidX Core (androidx.core)\n" +
                        "• zstd-jni — Zstandard decoder (Meta / Luben Karavelov)\n" +
                        "• JUnit 4 & org.json (JVM testing)\n\n" +
                        "RUST & NATIVE CRATES\n" +
                        "• jni, libc, libloading, gl\n" +
                        "• serde, serde_json, toml\n" +
                        "• ring, rustls, ureq, webpki-roots\n" +
                        "• flate2, lz4_flex, png\n" +
                        "• resvg, usvg, tiny-skia, fontdue, rustybuzz\n" +
                        "• unicode-normalization, tempfile\n\n" +
                        "FONTS, ICONS & INTEGRATIONS\n" +
                        "• SIL Open Font License (OFL) label fonts & system sans-serif / monospace\n" +
                        "• Custom geometric SVG vector icons & controller glyphs\n" +
                        "• RetroAchievements & rcheevos\n" +
                        "• ScreenScraper & RomM integrations",
                )
                dialog.addButton("Close") { dialog.dismiss() }
                dialog.show()
            }
        },
        onExportBackup = { openBackupExportPicker() },
        onImportBackup = { openBackupImportPicker() },
        onFetchCovers = {
            requestArtworkRefresh()
            SlotToast.makeText(this, "Fetching missing cover art in background…", Toast.LENGTH_SHORT).show()
        },
        onResetPlaytime = {
            runCatching {
                val dialog = SlotModalDialog(
                    this,
                    "RESET PLAYTIME",
                    "Clear all recorded playtime and last-played timestamps? Your saves and games are NOT affected.",
                )
                dialog.addButton("Cancel") { dialog.dismiss() }
                dialog.addButton("Reset") {
                    PlaytimeStore.clear(filesDir)
                    consoleShell?.refreshState()
                    dialog.dismiss()
                    SlotToast.makeText(this, "Playtime stats cleared", Toast.LENGTH_SHORT).show()
                }
                dialog.show()
            }
        },
        onManageCollections = { uri, title, onDone -> showManageCollectionsDialog(uri, title, onDone) },
        onCreateCollection = { onDone -> showCreateCollectionDialog(onDone) },
        onEmulationPrefsChanged = { syncNativeUserPrefs() },
        onSleepTimerChanged = { rescheduleSleepTimer() },
        activeSleepLabel = { currentSleepRemainingLabel() },
        onShowHardwareReport = { showHardwareReportDialog() },
    )
    consoleShell = shell
    syncNativeUserPrefs()
    frame.addView(shell, FrameLayout.LayoutParams(-1, -1))
    slotUpdater.onStatusChange = { status, available ->
        if (!isDestroyed) consoleShell?.setUpdateStatus(status, available)
    }
    loadHiddenSystemsIntoConsoleUi(shell)
    shell.loadAndroidAppsAsync()

    // Populate cached ROMs off the UI thread so startup and setup transitions stay instant.
    val saved = getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE).getString(MainActivity.ROM_ROOT, null)
    if (saved != null) {
        uiHandler.postDelayed({
            if (!isDestroyed && consoleShell === shell) {
                shell.markInitialLibraryLoaded()
            }
        }, 4000L)
        scanner.execute {
            runCatching {
                val uri = Uri.parse(saved)
                val cached = cachedLibraryGames(uri) ?: return@runCatching
                val entries = RomLibrary.indexEntries(cached)
                runOnUiThread {
                    if (!isDestroyed && consoleShell === shell) {
                        shell.setGames(entries)
                    }
                }
            }
        }
    }
}

private fun MainActivity.removeDuplicateRomsFromConsoleUi() {
    val shell = consoleShell ?: return
    val roms = shell.currentRoms()
    if (roms.isEmpty()) {
        SlotToast.makeText(this, "No ROMs loaded to scan.", Toast.LENGTH_SHORT).show()
        return
    }
    scanner.execute {
        val favorites = ConsoleStore.loadFavorites(filesDir)
        val recents = ConsoleStore.loadRecents(filesDir)
        val savedUris = collectSavedRomUris(filesDir, roms)
        val regionPrio = ConsoleStore.regionPriority(this)
        val scanMode = ConsoleStore.duplicateScanMode(this)
        val hashFn: ((RomLibrary.IndexEntry) -> String?)? =
            if (scanMode == DuplicateRomFinder.DuplicateScanMode.TITLE_AND_SHA1) {
                { entry -> computeSafSha1(entry.uri) }
            } else null
        val report = DuplicateRomFinder.findDuplicates(
            entries = roms,
            favorites = favorites,
            recents = recents,
            saved = savedUris,
            keyOf = { GameKeys.name(it.uri) },
            regionPriority = regionPrio,
            hashOf = hashFn,
        )
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            if (report.totalDuplicates == 0) {
                SlotToast.makeText(this, "No duplicate ROMs found.", Toast.LENGTH_SHORT).show()
                return@runOnUiThread
            }
            val saved = getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
                .getString(MainActivity.ROM_ROOT, null)
            val rootUri = saved?.let(Uri::parse)
            val canWrite = rootUri != null && contentResolver.persistedUriPermissions.any {
                it.uri == rootUri && it.isWritePermission
            }
            if (!canWrite) {
                SlotToast.makeText(
                    this,
                    "Found ${report.totalDuplicates} duplicates, but ROM folder is read-only. Re-select it with write access.",
                    Toast.LENGTH_LONG,
                ).show()
                return@runOnUiThread
            }
            val mb = String.format(Locale.US, "%.1f", report.reclaimableBytes / (1024.0 * 1024.0))
            val preview = report.groups.take(6).joinToString("\n") { g ->
                val remNames = g.remove.joinToString(", ") { it.filename.ifBlank { it.title } }
                "• [${g.platform}] Keep: ${g.keep.filename}\n  Remove: $remNames"
            }
            val more = if (report.groups.size > 6) "\n…and ${report.groups.size - 6} more groups." else ""
            val msg = "Found ${report.totalDuplicates} duplicate ROM(s) across ${report.groups.size} game(s) (~$mb MB).\n" +
                "Favorites, recents, and saves are ALWAYS kept.\n\n" +
                preview + more
            val dialog = SlotModalDialog(this, "REMOVE DUPLICATE ROMS", msg)
            dialog.addButton("Cancel") { dialog.dismiss() }
            dialog.addButton("Remove ${report.totalDuplicates} Duplicates") {
                dialog.dismiss()
                deleteDuplicateRomsConfirmed(report)
            }
            dialog.show()
        }
    }
}

private fun MainActivity.deleteDuplicateRomsConfirmed(report: DuplicateRomFinder.DuplicateReport) {
    SlotToast.makeText(this, "Removing ${report.totalDuplicates} duplicate ROMs…", Toast.LENGTH_SHORT).show()
    scanner.execute {
        val removedUris = HashSet<String>()
        var failed = 0
        for (group in report.groups) {
            for (dup in group.remove) {
                val ok = try {
                    android.provider.DocumentsContract.deleteDocument(contentResolver, Uri.parse(dup.uri))
                } catch (e: Exception) {
                    SlotLog.w(MainActivity.TAG, "Failed to delete duplicate ${dup.filename}", e)
                    false
                }
                if (ok) removedUris.add(dup.uri) else failed++
            }
        }
        if (removedUris.isNotEmpty()) {
            val saved = getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
                .getString(MainActivity.ROM_ROOT, null)?.let(Uri::parse)
            if (saved != null) {
                runCatching {
                    val games = cachedLibraryGames(saved)?.let { org.json.JSONArray(it) }
                    if (games != null) {
                        val kept = org.json.JSONArray()
                        for (i in 0 until games.length()) {
                            val obj = games.optJSONObject(i) ?: continue
                            if (obj.optString("uri") !in removedUris) kept.put(obj)
                        }
                        storeCachedLibrary(saved, kept.toString())
                    }
                }
            }
        }
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            consoleShell?.let { shell ->
                val remaining = shell.currentRoms().filterNot { it.uri in removedUris }
                shell.setGames(remaining)
            }
            val note = if (failed == 0) "Removed ${removedUris.size} duplicate ROM(s)."
            else "Removed ${removedUris.size}, failed $failed."
            SlotToast.makeText(this, note, Toast.LENGTH_LONG).show()
            if (removedUris.isNotEmpty()) refreshLibrary()
        }
    }
}

private fun collectSavedRomUris(filesDir: File, roms: List<RomLibrary.IndexEntry>): Set<String> {
    val savedDigests = HashSet<String>()
    val savedStems = HashSet<String>()
    val savesDir = File(filesDir, "Saves")
    val skipDirs = setOf("FolderBackups", "RetroAchievements", "Resume", "ManualLinks")
    if (savesDir.isDirectory) {
        savesDir.listFiles()?.forEach { child ->
            if (child.isFile && child.length() > 0L) {
                val prefix = child.name.substringBefore('.').lowercase(Locale.ROOT)
                if (prefix.length >= 16) savedDigests.add(prefix)
            } else if (child.isDirectory && child.name !in skipDirs) {
                val isDigestDir = child.name == "ManualImports" || child.name == "ManualExports"
                child.listFiles()?.forEach { f ->
                    if (!f.isFile || f.length() <= 0L) return@forEach
                    if (isDigestDir) {
                        val prefix = f.name.substringBefore('.').lowercase(Locale.ROOT)
                        if (prefix.length >= 16) savedDigests.add(prefix)
                    } else {
                        val stem = saveFileStem(f.name)
                        if (stem.isNotEmpty()) savedStems.add(stem)
                    }
                }
            }
        }
    }
    val statesDir = File(filesDir, "States")
    if (statesDir.isDirectory) {
        statesDir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                child.listFiles()?.forEach { f ->
                    if (f.isFile && f.length() > 0L) {
                        val stem = saveFileStem(f.name)
                        if (stem.isNotEmpty()) savedStems.add(stem)
                    }
                }
            }
        }
    }
    if (savedDigests.isEmpty() && savedStems.isEmpty()) return emptySet()

    val protected = HashSet<String>()
    for (entry in roms) {
        val hasDigest = savedDigests.isNotEmpty() && runCatching {
            GameKeys.digest(entry.uri).lowercase(Locale.ROOT) in savedDigests ||
                GameKeys.legacyDigest(entry.uri).lowercase(Locale.ROOT) in savedDigests
        }.getOrDefault(false)
        if (hasDigest) {
            protected.add(entry.uri)
            continue
        }
        if (savedStems.isNotEmpty()) {
            val rawName = entry.filename.ifBlank { entry.title }
            val stem = romFileStem(rawName)
            if (stem.isNotEmpty() && stem in savedStems) {
                protected.add(entry.uri)
            }
        }
    }
    return protected
}

private fun saveFileStem(fileName: String): String {
    val lower = fileName.lowercase(Locale.ROOT)
    return when {
        lower.endsWith(".state.auto") -> lower.removeSuffix(".state.auto")
        lower.endsWith(".state.png") -> lower.removeSuffix(".state.png")
        '.' in lower -> lower.substringBeforeLast('.')
        else -> lower
    }
}

private fun romFileStem(fileName: String): String {
    val lower = fileName.lowercase(Locale.ROOT)
    return when {
        lower.endsWith(".p8.png") -> lower.removeSuffix(".p8.png")
        '.' in lower -> lower.substringBeforeLast('.')
        else -> lower
    }
}

private fun MainActivity.loadHiddenSystemsIntoConsoleUi(shell: ConsoleShellView) {
    organizerWorker.execute {
        val hidden = LinkedHashSet<String>()
        runCatching {
            val raw = nativeOrganizerRequest("""{"action":"read"}""") ?: return@runCatching
            val root = JSONObject(raw)
            val arr = root.optJSONObject("data")?.optJSONArray("hidden_systems") ?: return@runCatching
            for (i in 0 until arr.length()) {
                val k = arr.optString(i).trim().lowercase(Locale.ROOT)
                if (k.isNotEmpty()) hidden.add(k)
            }
        }
        runOnUiThread {
            if (!isDestroyed && consoleShell === shell) {
                shell.setHiddenSystems(hidden)
            }
        }
    }
}

internal fun MainActivity.ensureGlSurface() {
    val frame = rootFrame ?: return
    val renderer = glRenderer ?: return
    if (hasView) return
    view = SlotPresenter(this, renderer)
    frame.addView(view.surfaceView, 0, FrameLayout.LayoutParams(-1, -1))
}

private var pendingWarmUri: String? = null
private var warmDebounceRun: Runnable? = null
private var pendingRestartRun: Runnable? = null
private var modernSelectHeld: Boolean = false
private var modernStartHeld: Boolean = false
private var kidSettingsHoldRun: Runnable? = null
private var activeGameStartedAtMs: Long = 0L
private var sleepDeadlineMs: Long = 0L
private var sleepWarn5Run: Runnable? = null
private var sleepWarn1Run: Runnable? = null
private var sleepFireRun: Runnable? = null

internal fun MainActivity.syncNativeUserPrefs() {
    runCatching {
        nativeSetUserPrefs(
            ConsoleStore.pspResScale(this),
            ConsoleStore.pspFrameskip(this),
            ConsoleStore.pspAutoFrameskip(this),
            ConsoleStore.pspConfirmCircle(this),
            ConsoleStore.showFpsCounter(this),
            ConsoleStore.fastForwardSpeed(this),
        )
    }
}

internal fun MainActivity.computeSafSha1(rawUri: String): String? = runCatching {
    val digest = java.security.MessageDigest.getInstance("SHA-1")
    contentResolver.openInputStream(Uri.parse(rawUri))?.use { inp ->
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = inp.read(buf)
            if (n < 0) break
            digest.update(buf, 0, n)
        }
    } ?: return null
    digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
}.getOrNull()

internal fun MainActivity.openBackupExportPicker() {
    val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(java.util.Date())
    val intent = android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).apply {
        addCategory(android.content.Intent.CATEGORY_OPENABLE)
        type = "application/zip"
        putExtra(android.content.Intent.EXTRA_TITLE, "ko-backup-$stamp.zip")
    }
    runCatching { startActivityForResult(intent, MainActivity.EXPORT_BACKUP_REQUEST) }
        .onFailure { SlotToast.makeText(this, "No file picker available.", Toast.LENGTH_SHORT).show() }
}

internal fun MainActivity.openBackupImportPicker() {
    val intent = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(android.content.Intent.CATEGORY_OPENABLE)
        type = "application/zip"
    }
    runCatching { startActivityForResult(intent, MainActivity.IMPORT_BACKUP_REQUEST) }
        .onFailure { SlotToast.makeText(this, "No file picker available.", Toast.LENGTH_SHORT).show() }
}

internal fun MainActivity.handleBackupExportResult(uri: Uri) {
    SlotToast.makeText(this, "Exporting backup…", Toast.LENGTH_SHORT).show()
    organizerWorker.execute {
        val result = runCatching {
            contentResolver.openOutputStream(uri)?.use { out ->
                BackupZipManager.exportBackupZip(this, out)
            } ?: error("Cannot open output file")
        }
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            result.onSuccess { res ->
                val mb = String.format(Locale.US, "%.1f", res.bytes / (1024.0 * 1024.0))
                SlotToast.makeText(this, "Backup saved (${res.files} files, $mb MB)", Toast.LENGTH_LONG).show()
            }.onFailure { err ->
                SlotToast.makeText(this, "Export failed: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}

internal fun MainActivity.handleBackupImportResult(uri: Uri) {
    SlotToast.makeText(this, "Restoring backup…", Toast.LENGTH_SHORT).show()
    organizerWorker.execute {
        val result = runCatching {
            contentResolver.openInputStream(uri)?.use { inp ->
                BackupZipManager.importBackupZip(this, inp)
            } ?: error("Cannot open backup file")
        }
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            result.onSuccess { res ->
                ConsoleTheme.syncTheme(this)
                ConsoleTheme.syncScale(this)
                consoleShell?.applyTheme()
                consoleShell?.applyDisplayScale()
                consoleShell?.refreshState()
                syncNativeUserPrefs()
                SlotToast.makeText(this, "Restored ${res.files} files cleanly", Toast.LENGTH_LONG).show()
            }.onFailure { err ->
                SlotToast.makeText(this, "Restore failed: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}

internal fun MainActivity.showHardwareReportDialog() {
    runCatching {
        val report = HardwareCapabilities.detect(this)
        val dialog = SlotModalDialog(this, "HARDWARE REPORT", report.formatFullReport())
        dialog.addButton("Close") { dialog.dismiss() }
        dialog.show()
    }
}

internal fun MainActivity.showCreateCollectionDialog(onDone: () -> Unit) {
    runCatching {
        val dialog = SlotModalDialog(this, "NEW COLLECTION", "Type a custom name or pick a starter list:")
        val input = dialog.addInput("Collection Name", "e.g. Kids Picks")
        dialog.addButton("Create Typed") {
            val typed = input.text?.toString().orEmpty().trim()
            if (CollectionsStore.create(filesDir, typed)) {
                SlotToast.makeText(this, "Created \"$typed\"", Toast.LENGTH_SHORT).show()
                onDone()
                dialog.dismiss()
            } else {
                SlotToast.makeText(this, "Enter a unique name", Toast.LENGTH_SHORT).show()
            }
        }
        for (starter in CollectionsStore.STARTER_NAMES) {
            dialog.addButton("+ $starter") {
                if (CollectionsStore.create(filesDir, starter)) {
                    SlotToast.makeText(this, "Created \"$starter\"", Toast.LENGTH_SHORT).show()
                    onDone()
                }
                dialog.dismiss()
            }
        }
        dialog.addButton("Cancel") { dialog.dismiss() }
        dialog.show()
    }
}

internal fun MainActivity.showManageCollectionsDialog(uri: String, title: String, onDone: () -> Unit) {
    runCatching {
        val all = CollectionsStore.loadAll(filesDir)
        if (all.isEmpty()) {
            val dialog = SlotModalDialog(
                this,
                "COLLECTIONS",
                "No collections yet. Create a starter list for \"$title\"?",
            )
            for (starter in CollectionsStore.STARTER_NAMES) {
                dialog.addButton("Add to $starter") {
                    CollectionsStore.create(filesDir, starter)
                    CollectionsStore.toggleGame(filesDir, starter, uri)
                    SlotToast.makeText(this, "Added to $starter", Toast.LENGTH_SHORT).show()
                    onDone()
                    dialog.dismiss()
                }
            }
            dialog.addButton("Cancel") { dialog.dismiss() }
            dialog.show()
            return
        }
        val dialog = SlotModalDialog(this, "COLLECTIONS", "Toggle collections for \"$title\":")
        for ((name, items) in all) {
            val inside = CollectionsStore.contains(items, uri)
            dialog.addButton(if (inside) "✓ $name" else "+ $name") {
                val added = CollectionsStore.toggleGame(filesDir, name, uri)
                SlotToast.makeText(
                    this,
                    if (added) "Added to $name" else "Removed from $name",
                    Toast.LENGTH_SHORT,
                ).show()
                onDone()
                dialog.dismiss()
            }
        }
        dialog.addButton("Done") { dialog.dismiss() }
        dialog.show()
    }
}

internal fun MainActivity.cancelSleepTimerCallbacks() {
    sleepWarn5Run?.let { uiHandler.removeCallbacks(it) }; sleepWarn5Run = null
    sleepWarn1Run?.let { uiHandler.removeCallbacks(it) }; sleepWarn1Run = null
    sleepFireRun?.let { uiHandler.removeCallbacks(it) }; sleepFireRun = null
}

internal fun MainActivity.rescheduleSleepTimer() {
    cancelSleepTimerCallbacks()
    val mins = ConsoleStore.sleepTimerMinutes(this)
    if (mins <= 0 || !glGameSessionActive) {
        sleepDeadlineMs = 0L
        return
    }
    val totalMs = mins * 60_000L
    sleepDeadlineMs = android.os.SystemClock.elapsedRealtime() + totalMs
    if (mins > 5) {
        sleepWarn5Run = Runnable {
            if (!isDestroyed && glGameSessionActive) {
                SlotToast.makeText(this, "Sleep Timer: 5 minutes remaining", Toast.LENGTH_LONG).show()
            }
        }.also { uiHandler.postDelayed(it, totalMs - 5 * 60_000L) }
    }
    if (mins > 1) {
        sleepWarn1Run = Runnable {
            if (!isDestroyed && glGameSessionActive) {
                SlotToast.makeText(this, "Sleep Timer: 1 minute left — saving soon", Toast.LENGTH_LONG).show()
            }
        }.also { uiHandler.postDelayed(it, totalMs - 60_000L) }
    }
    sleepFireRun = Runnable {
        if (!isDestroyed && glGameSessionActive) {
            sleepDeadlineMs = 0L
            val lock = ConsoleStore.isSleepTimerLock(this)
            goHomeFromChord()
            if (lock) {
                runCatching {
                    val dialog = SlotModalDialog(
                        this,
                        "SLEEP TIMER",
                        "Time is up! Your game has been saved safely.\n\nGreat session — see you next time!",
                    )
                    dialog.addButton("Parent Unlock") { dialog.dismiss() }
                    dialog.show()
                }
            } else {
                SlotToast.makeText(this, "Sleep Timer finished — game saved", Toast.LENGTH_LONG).show()
            }
        }
    }.also { uiHandler.postDelayed(it, totalMs) }
}

internal fun MainActivity.currentSleepRemainingLabel(): String {
    if (sleepDeadlineMs <= 0L) return ""
    val remMs = sleepDeadlineMs - android.os.SystemClock.elapsedRealtime()
    if (remMs <= 0L) return ""
    val remMin = ((remMs + 59_999L) / 60_000L).toInt()
    return "${remMin}m left"
}

internal fun MainActivity.cancelPendingRestart() {
    pendingRestartRun?.let { uiHandler.removeCallbacks(it) }
    pendingRestartRun = null
}

internal fun MainActivity.resetModernChordState() {
    modernSelectHeld = false
    modernStartHeld = false
    kidSettingsHoldRun?.let { uiHandler.removeCallbacks(it) }
    kidSettingsHoldRun = null
}

internal fun MainActivity.cancelPendingRomWarm() {
    pendingWarmUri = null
    warmDebounceRun?.let { uiHandler.removeCallbacks(it) }
    warmDebounceRun = null
}

internal fun MainActivity.warmRomFromConsoleUi(uri: String) {
    if (uri == pendingWarmUri || glGameSessionActive) return
    pendingWarmUri = uri
    warmDebounceRun?.let { uiHandler.removeCallbacks(it) }
    val r = Runnable {
        if (isDestroyed || glGameSessionActive || pendingWarmUri != uri) return@Runnable
        runCatching {
            romWarmWorker.execute {
                RomWarmCache.prepare(
                    applicationContext,
                    uri,
                    shouldContinue = { !isDestroyed && !glGameSessionActive && pendingWarmUri == uri },
                    superseded = { pendingWarmUri != uri },
                )
            }
        }
    }
    warmDebounceRun = r
    uiHandler.postDelayed(r, 900L)
}

internal fun MainActivity.launchGameFromConsoleUi(
    entry: RomLibrary.IndexEntry,
    fresh: Boolean,
    bypassHwAlert: Boolean = false,
) {
    val frame = rootFrame ?: return
    if (entry.platform == Systems.PSP && !bypassHwAlert) {
        val hw = HardwareCapabilities.detect(this)
        if (hw.pspTier == HardwareCapabilities.PspTier.UNSUPPORTED) {
            runCatching {
                val dialog = SlotModalDialog(
                    this,
                    "HARDWARE ALERT",
                    hw.pspBlockReason ?: "PSP is not supported on this device.",
                )
                dialog.addButton("Close") { dialog.dismiss() }
                dialog.show()
            }
            return
        }
        val curRes = ConsoleStore.pspResScale(this)
        val warn = hw.warningForPspRes(curRes)
            ?: if (hw.pspTier == HardwareCapabilities.PspTier.LIMITED_1X && !ConsoleStore.isPspWarnAck(this)) hw.pspLimitWarning else null
        if (warn != null) {
            runCatching {
                val dialog = SlotModalDialog(this, "HARDWARE ALERT", warn)
                dialog.addButton("Use Safe 1× + Auto Frameskip") {
                    ConsoleStore.setPspResScale(this, 1)
                    ConsoleStore.setPspAutoFrameskip(this, true)
                    ConsoleStore.setPspWarnAck(this, true)
                    syncNativeUserPrefs()
                    dialog.dismiss()
                    launchGameFromConsoleUi(entry, fresh, bypassHwAlert = true)
                }
                dialog.addButton("Launch Anyway") {
                    ConsoleStore.setPspWarnAck(this, true)
                    dialog.dismiss()
                    launchGameFromConsoleUi(entry, fresh, bypassHwAlert = true)
                }
                dialog.addButton("Cancel") { dialog.dismiss() }
                dialog.show()
            }
            return
        }
    }
    cancelPendingRomWarm()
    ConsoleStore.recordRecent(filesDir, entry.uri)
    activeGameEntry = entry
    activeGamePlatform = entry.platform
    activeGameTitle = entry.displayTitle.ifBlank { entry.title }.ifBlank { entry.filename }
    glLaunchSerial++
    glLaunchUri = entry.uri
    glLaunchStartedAt = android.os.SystemClock.uptimeMillis()
    activeGameStartedAtMs = android.os.SystemClock.elapsedRealtime()
    glGameSessionActive = true
    glGameHasStarted = false
    resetModernChordState()
    syncNativeUserPrefs()
    rescheduleSleepTimer()

    val effectiveFresh = fresh || !ConsoleStore.isAutoResumeState(this)

    // Release home broadcast receivers & cached thumbnail bitmaps before starting core.
    consoleShell?.pauseSystemMonitors()
    consoleShell?.trimArtCache(clearAll = true)

    // Hide Kotlin home screen over pure black — clean transition straight into the core frame.
    frame.setBackgroundColor(0xFF000000.toInt())
    consoleShell?.visibility = View.GONE

    // Queue DirectLaunch strictly before loadGameFromSaf so Input::DirectLaunch precedes GameReady/GameError.
    nativeLaunchDirect(entry.uri, effectiveFresh)

    // Start staging/unzipping the ROM immediately in parallel with GL init.
    raLaunchPending = true
    raLaunchRequestedAt = android.os.SystemClock.elapsedRealtime()
    raPendingGameNotice = null
    loadGameFromSaf(entry.uri)

    // Lazily create and wake GLSurfaceView only when a game is actually launched.
    ensureGlSurface()
    view.surfaceView.visibility = View.VISIBLE
    view.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
    view.onResume()
    view.queueEvent { nativePresentationResume() }
    wakeCarouselRender()

    // Start the native supervision loop for audio, launches, saves & RA.
    uiHandler.removeCallbacks(pulse)
    uiHandler.removeCallbacks(rumblePulse)
    uiHandler.post(pulse)
    uiHandler.post(rumblePulse)
}

internal fun MainActivity.abortGameLaunch(toastMessage: String? = null) {
    if (!glGameSessionActive) return
    glLaunchSerial++
    glLaunchStartedAt = 0L
    glLaunchUri = null
    nativeExitGame()
    returnToConsoleUi()
    if (!toastMessage.isNullOrBlank()) {
        SlotToast.makeText(this, toastMessage, Toast.LENGTH_LONG).show()
    }
}

internal fun MainActivity.onGameLaunchAborted(rawUri: String, rawMessage: String) {
    if (!modernUiActive || !glGameSessionActive || glGameHasStarted || glLaunchUri != rawUri) return
    val concise = when {
        rawMessage.startsWith("say:") -> rawMessage.removePrefix("say:").trim()
        rawMessage.startsWith("quiet:") -> null
        else -> SlotToast.userMessage(rawMessage)
    }
    abortGameLaunch(concise)
}

internal fun MainActivity.goHomeFromChord() {
    cancelPendingRestart()
    resetModernChordState()
    if (glGameSessionActive) {
        inGameKeyMapper?.let { rootFrame?.removeView(it) }
        inGameKeyMapper = null
        hideInGameMenu(resumeGame = false)
        if (nativeIsPlaying()) {
            nativeExitGame()
            wakeCarouselRender()
            uiHandler.postDelayed({
                if (modernUiActive && glGameSessionActive && !nativeIsPlaying()) {
                    returnToConsoleUi()
                }
            }, 1500L)
        } else {
            abortGameLaunch("Returned home")
        }
    } else {
        consoleShell?.returnHome()
    }
}

internal fun MainActivity.returnToConsoleUi() {
    cancelPendingRestart()
    cancelSleepTimerCallbacks()
    sleepDeadlineMs = 0L
    if (activeGameStartedAtMs > 0L) {
        val elapsedSec = ((android.os.SystemClock.elapsedRealtime() - activeGameStartedAtMs) / 1000L)
        val uri = activeGameEntry?.uri ?: glLaunchUri
        activeGameStartedAtMs = 0L
        if (!uri.isNullOrBlank() && elapsedSec >= 2L) {
            organizerWorker.execute {
                PlaytimeStore.recordSession(filesDir, uri, elapsedSec)
            }
        }
    }
    nativeAnalog(0, 0, 0, 0)
    drainPendingSaveFlush()
    hideInGameMenu()
    inGameKeyMapper?.let { rootFrame?.removeView(it) }
    inGameKeyMapper = null

    glGameSessionActive = false
    glGameHasStarted = false
    glLaunchStartedAt = 0L
    glLaunchUri = null
    resetModernChordState()
    activeGameEntry = null
    activeGamePlatform = null
    activeGameTitle = ""
    rootFrame?.setBackgroundColor(ConsoleTheme.bg)

    uiHandler.removeCallbacks(pulse)
    uiHandler.removeCallbacks(rumblePulse)
    stopRumble()
    stopAudio()

    if (hasView) {
        view.onPause()
        view.surfaceView.visibility = View.GONE
    }
    consoleShell?.apply {
        refreshState()
        visibility = View.VISIBLE
        if (resumed) resumeSystemMonitors()
        requestFocus()
    }
}

internal fun MainActivity.showInGameMenu() {
    val frame = rootFrame ?: return
    if (inGameMenu != null || inGameKeyMapper != null) return
    if (hasView) {
        view.queueEvent { nativeSuspend() }
        view.onPause()
    }
    uiHandler.removeCallbacks(rumblePulse)
    stopRumble()
    stopAudio()
    val restartEntry = activeGameEntry
    val menu = InGameMenuOverlay(
        context = this,
        gameTitle = activeGameTitle,
        platform = activeGamePlatform,
        sleepTimerLabel = currentSleepRemainingLabel(),
        onResume = { hideInGameMenu() },
        onRestartGame = if (restartEntry != null) {
            {
                val expectedSerial = glLaunchSerial
                cancelPendingRestart()
                hideInGameMenu(resumeGame = true)
                nativeExitGame()
                wakeCarouselRender()
                val restartRun = Runnable {
                    pendingRestartRun = null
                    if (!isDestroyed && modernUiActive && glGameSessionActive && glLaunchSerial == expectedSerial) {
                        returnToConsoleUi()
                        launchGameFromConsoleUi(restartEntry, fresh = true)
                    }
                }
                pendingRestartRun = restartRun
                uiHandler.postDelayed(restartRun, 450L)
            }
        } else null,
        onOpenKeyMapper = {
            hideInGameMenu(resumeGame = false)
            val mapper = KeyMapperOverlay(
                context = this,
                keyEngine = keyEngine,
                initialScope = activeGamePlatform ?: ConsoleKeyEngine.GLOBAL_SCOPE,
                onClose = {
                    inGameKeyMapper?.let { frame.removeView(it) }
                    inGameKeyMapper = null
                    showInGameMenu()
                },
            )
            inGameKeyMapper = mapper
            frame.addView(mapper, FrameLayout.LayoutParams(-1, -1))
        },
        onSaveAndExit = {
            hideInGameMenu(resumeGame = true)
            nativeExitGame()
            wakeCarouselRender()
            // Fallback return if core was still loading
            uiHandler.postDelayed({
                if (modernUiActive && glGameSessionActive && !nativeIsPlaying()) {
                    returnToConsoleUi()
                }
            }, 900L)
        },
    )
    inGameMenu = menu
    frame.addView(menu, FrameLayout.LayoutParams(-1, -1))
}

internal fun MainActivity.hideInGameMenu(resumeGame: Boolean = true) {
    inGameMenu?.let { rootFrame?.removeView(it) }
    inGameMenu = null
    if (resumeGame && glGameSessionActive && hasView) {
        view.onResume()
        view.queueEvent { nativePresentationResume() }
        wakeCarouselRender()
        uiHandler.removeCallbacks(rumblePulse)
        uiHandler.post(rumblePulse)
    }
}

/** Route hardware KeyEvents through the universal ConsoleKeyEngine when Modern UI is active. */
internal fun MainActivity.handleModernKey(keyCode: Int, event: KeyEvent, pressed: Boolean): Boolean {
    if (!modernUiActive) return false
    // 1. Live Key Detector / Mapper captures EVERY physical keyCode and scanCode (including raw 753/754)
    if (keyEngine.captureKeyEvent(event)) return true

    // 2. Swallow duplicate Android stick-to-DPAD fallback events right after raw axis D-pad edges
    if ((event.flags and KeyEvent.FLAG_FALLBACK) != 0 &&
        keyCode in MainActivity.DPAD_KEYS && keyEngine.isRecentAxisDpad()
    ) {
        return true
    }

    // 3. Configurable Ayaneo Space / learned extra key
    val isSpaceKey = keyEngine.isSpaceOrExtraKey(this, keyCode, event)
    val spaceAction = if (isSpaceKey) ConsoleStore.spaceKeyAction(this) else SpaceKeyAction.SELECT
    if (isSpaceKey && spaceAction == SpaceKeyAction.DISABLED) return true
    if (isSpaceKey && spaceAction != SpaceKeyAction.SELECT) {
        if (pressed && event.repeatCount == 0) {
            when (spaceAction) {
                SpaceKeyAction.PAUSE_MENU -> {
                    if (glGameSessionActive) showInGameMenu() else consoleShell?.openSettings()
                }
                SpaceKeyAction.SETTINGS -> {
                    if (glGameSessionActive) showInGameMenu() else consoleShell?.openSettings()
                }
                SpaceKeyAction.SEARCH -> {
                    if (glGameSessionActive) showInGameMenu() else consoleShell?.openSearchFromExternal()
                }
                SpaceKeyAction.EXIT_GAME -> {
                    if (glGameSessionActive) goHomeFromChord()
                }
                else -> {}
            }
        }
        return true
    }

    val effectiveCode = if (isSpaceKey) KeyEvent.KEYCODE_BUTTON_SELECT else keyCode
    val trigger = KeyTrigger.fromKeyEvent(effectiveCode, if (isSpaceKey) 0 else event.scanCode)

    // Track START and SELECT regardless of press order so START+SELECT always goes Home.
    if (effectiveCode == KeyEvent.KEYCODE_BUTTON_SELECT) {
        modernSelectHeld = pressed
    } else if (effectiveCode == KeyEvent.KEYCODE_BUTTON_START) {
        modernStartHeld = pressed
    }
    if (pressed && event.repeatCount == 0 && modernSelectHeld && modernStartHeld) {
        goHomeFromChord()
        return true
    }

    // Escape hatch while a core launch is still starting / hanging.
    if (glGameSessionActive && !glGameHasStarted && !nativeIsPlaying() &&
        pressed && event.repeatCount == 0 &&
        effectiveCode in setOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_MODE)
    ) {
        abortGameLaunch("Launch cancelled")
        return true
    }

    // 4. Active in-game overlays
    inGameMenu?.let { menu ->
        if (pressed && event.repeatCount == 0) {
            val swap = ConsoleStore.isSwapAb(this)
            val menuCode = if (swap) when (effectiveCode) {
                KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_BUTTON_B
                KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BUTTON_A
                else -> effectiveCode
            } else effectiveCode
            menu.handleKey(menuCode)
        }
        return true
    }
    if (inGameKeyMapper != null) return true

    // 5. Browsing the zero-GL Kotlin home screen
    val shell = consoleShell
    if (!glGameSessionActive && shell != null) {
        if (shell.isSearchFocused()) {
            if (pressed && effectiveCode in setOf(
                    KeyEvent.KEYCODE_BACK,
                    KeyEvent.KEYCODE_BUTTON_B,
                    KeyEvent.KEYCODE_DPAD_DOWN,
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_BUTTON_L1,
                    KeyEvent.KEYCODE_BUTTON_R1,
                    KeyEvent.KEYCODE_BUTTON_START,
                    KeyEvent.KEYCODE_BUTTON_A,
                )
            ) {
                shell.handleKeyCode(effectiveCode)
                return true
            }
            return false // let EditText handle typing
        }
        if (!pressed) {
            if (effectiveCode == KeyEvent.KEYCODE_BUTTON_START || effectiveCode == KeyEvent.KEYCODE_BUTTON_MODE) {
                kidSettingsHoldRun?.let { uiHandler.removeCallbacks(it) }
                kidSettingsHoldRun = null
            }
            return true
        }
        // Allow smooth D-pad hold repeat on the home grid & overlays
        if (effectiveCode in setOf(
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            )
        ) {
            return shell.handleKeyCode(effectiveCode)
        }
        if (event.repeatCount > 0) return true
        val swap = ConsoleStore.isSwapAb(this)
        val action = keyEngine.matchUiAction(trigger, swapAb = swap)
        // Kid-Safe Mode: require holding START for 1.5s to open Settings from the Home grid.
        if (action == ConsoleAction.MENU && !shell.hasModalOpen() && ConsoleStore.isKidSafeMode(this)) {
            kidSettingsHoldRun?.let { uiHandler.removeCallbacks(it) }
            val holdRun = Runnable {
                kidSettingsHoldRun = null
                if (!isDestroyed && !glGameSessionActive && !shell.hasModalOpen()) {
                    shell.openSettings()
                }
            }
            kidSettingsHoldRun = holdRun
            uiHandler.postDelayed(holdRun, 1500L)
            SlotToast.makeText(this, "Kid-Safe Mode: Hold START (1.5s) for Settings", Toast.LENGTH_SHORT).show()
            return true
        }
        if (action != null && shell.handleAction(action)) return true
        return shell.handleKeyCode(effectiveCode)
    }

    // 6. Actively playing a retro game: SELECT/Space combos, hotkeys, and per-platform remaps
    if (glGameSessionActive) {
        if (effectiveCode == KeyEvent.KEYCODE_BUTTON_SELECT) {
            if (isSpaceKey) {
                // Send directly as Player 1 SELECT (never dropped due to separate keypad deviceId!)
                EmulationDiagnostics.input(keyCode, pressed, event, KeyEvent.KEYCODE_BUTTON_SELECT)
                wakeCarouselRender()
                nativeKey(KeyEvent.KEYCODE_BUTTON_SELECT, pressed)
                return true
            }
            return false
        }
        if (pressed && event.repeatCount == 0) {
            if (modernSelectHeld && effectiveCode == KeyEvent.KEYCODE_BUTTON_X) {
                modernSelectHeld = false
                showInGameMenu()
                return true
            }
            when (keyEngine.matchInGameAction(trigger)) {
                ConsoleAction.PAUSE_MENU -> {
                    showInGameMenu()
                    return true
                }
                ConsoleAction.EXIT_GAME -> {
                    goHomeFromChord()
                    return true
                }
                else -> {}
            }
        }
        val mapped = keyEngine.remapForPlatform(activeGamePlatform, trigger, effectiveCode)
        if (mapped != keyCode && readsKey(mapped)) {
            EmulationDiagnostics.input(keyCode, pressed, event, mapped)
            wakeCarouselRender()
            sendKey(event, mapped, pressed, fromStick(event))
            return true
        }
    }
    return false
}

/** Route analog MotionEvent axes (hat D-pad, sticks, L2/R2/Brake/Gas) via ConsoleKeyEngine. */
internal fun MainActivity.handleModernMotion(event: MotionEvent): Boolean {
    if (!modernUiActive || event.action != MotionEvent.ACTION_MOVE) return false
    val isPsp = activeGamePlatform == Systems.PSP
    if (glGameSessionActive && inGameMenu == null && inGameKeyMapper == null) {
        val dz = ConsoleStore.analogDeadzoneFloat(this)
        fun scaleAxis(raw: Float): Int {
            val mag = kotlin.math.abs(raw)
            if (mag < dz) return 0
            val norm = ((mag - dz) / (1f - dz)).coerceIn(0f, 1f)
            return (kotlin.math.sign(raw) * norm * 32767f).toInt()
        }
        val lx = scaleAxis(event.getAxisValue(MotionEvent.AXIS_X))
        val ly = scaleAxis(event.getAxisValue(MotionEvent.AXIS_Y))
        val rx = scaleAxis(event.getAxisValue(MotionEvent.AXIS_Z))
        val ry = scaleAxis(event.getAxisValue(MotionEvent.AXIS_RZ))
        nativeAnalog(lx, ly, rx, ry)
    }
    val edges = keyEngine.extractAxisEdges(event)
    if (edges.isEmpty()) return false

    val capture = keyEngine.captureListener
    if (capture != null) {
        val deviceName = event.device?.name ?: "Built-in"
        for ((axisTrigger, down) in edges) {
            capture(
                com.ef50.ko.input.CapturedInput(
                    trigger = axisTrigger,
                    keyCode = 0,
                    scanCode = 0,
                    deviceId = event.deviceId,
                    deviceName = deviceName,
                    pressed = down,
                )
            )
        }
        return true
    }

    // In-game menu overlay navigation
    inGameMenu?.let { menu ->
        for ((axisTrigger, down) in edges) {
            if (!down) continue
            val code = keyEngine.remapForPlatform(null, axisTrigger, 0)
            if (code != 0) menu.handleKey(code)
        }
        return true
    }

    // Kotlin home screen navigation + analog L2/R2 search/jump
    val shell = consoleShell
    if (!glGameSessionActive && shell != null) {
        for ((axisTrigger, down) in edges) {
            if (!down) continue
            val action = keyEngine.matchUiAction(axisTrigger, swapAb = ConsoleStore.isSwapAb(this))
            if (action != null && shell.handleAction(action)) continue
            val code = keyEngine.remapForPlatform(null, axisTrigger, 0)
            if (code != 0) shell.handleKeyCode(code)
        }
        return true
    }

    // In-game analog trigger/hat/stick remapping
    if (glGameSessionActive) {
        val stickToDpad = !isPsp && ConsoleStore.isLeftStickDpadIn2d(this)
        for ((axisTrigger, down) in edges) {
            val isLeftStick = axisTrigger.axis in setOf(MotionEvent.AXIS_X, MotionEvent.AXIS_Y)
            if (isLeftStick && !stickToDpad) continue
            val mapped = keyEngine.remapForPlatform(activeGamePlatform, axisTrigger, 0)
            if (mapped != 0) {
                sendKey(event, mapped, down, stick = isLeftStick)
            }
        }
        return true
    }
    return false
}
