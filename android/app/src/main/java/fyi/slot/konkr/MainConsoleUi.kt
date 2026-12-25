package fyi.slot.konkr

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
import fyi.slot.konkr.input.ConsoleAction
import fyi.slot.konkr.input.ConsoleKeyEngine
import fyi.slot.konkr.input.KeyMapperOverlay
import fyi.slot.konkr.input.KeyTrigger
import fyi.slot.konkr.ui.ConsoleShellView
import fyi.slot.konkr.ui.ConsoleStore
import fyi.slot.konkr.ui.ConsoleTheme
import fyi.slot.konkr.ui.ConsoleTheme.dp
import fyi.slot.konkr.ui.ConsoleTheme.styleLabel
import fyi.slot.konkr.ui.ConsoleTheme.styleTitle
import fyi.slot.konkr.ui.InGameMenuOverlay
import fyi.slot.konkr.ui.SpaceKeyAction
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

/* Zero-GL Minimal Flat Dark Kotlin console UI lifecycle, lazy GL core launcher, and key routing. */

private val organizerWorker = Executors.newSingleThreadExecutor { r ->
    Thread(r, "ko-slot-organizer").apply { isDaemon = true }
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
                    "CREDITS & OPEN SOURCE",
                    "ko.slot — Modern Kotlin Edition\n\n" +
                        "• Baggio94 — slot-for-android (Android port, RetroAchievements, save sync & tooling)\n" +
                        "• Brandon Kowalski — Original slot. playshell\n" +
                        "• Markus (MarkusMaribu) — Original artwork\n" +
                        "• Libretro Team & Core Authors — mGBA, gpSP, Gambatte, SameBoy, FCEUmm, Nestopia, " +
                        "Snes9x, bsnes, Genesis Plus GX, PicoDrive, Gearsystem, Beetle PCE / NGP / WonderSwan / Lynx, " +
                        "FinalBurn Neo, Geolith, PokeMini & Fake-08\n" +
                        "• RetroAchievements & rcheevos — Achievements integration\n" +
                        "• Kotlin & Android Open Source Project",
                )
                dialog.addButton("Close") { dialog.dismiss() }
                dialog.show()
            }
        },
    )
    consoleShell = shell
    frame.addView(shell, FrameLayout.LayoutParams(-1, -1))
    slotUpdater.onStatusChange = { status, available ->
        if (!isDestroyed) consoleShell?.setUpdateStatus(status, available)
    }
    loadHiddenSystemsIntoConsoleUi(shell)
    shell.loadAndroidAppsAsync()

    // Populate cached ROMs off the UI thread so startup and setup transitions stay instant.
    val saved = getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE).getString(MainActivity.ROM_ROOT, null)
    if (saved != null) {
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
private var modernSelectHeld: Boolean = false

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
    uiHandler.postDelayed(r, 350L)
}

internal fun MainActivity.launchGameFromConsoleUi(entry: RomLibrary.IndexEntry, fresh: Boolean) {
    val frame = rootFrame ?: return
    pendingWarmUri = null
    warmDebounceRun?.let { uiHandler.removeCallbacks(it) }
    ConsoleStore.recordRecent(filesDir, entry.uri)
    activeGamePlatform = entry.platform
    activeGameTitle = entry.displayTitle.ifBlank { entry.title }.ifBlank { entry.filename }
    glGameSessionActive = true
    glGameHasStarted = false

    // Start staging/unzipping the ROM immediately at T=0ms in parallel with GL init!
    raLaunchPending = true
    raLaunchRequestedAt = android.os.SystemClock.elapsedRealtime()
    raPendingGameNotice = null
    loadGameFromSaf(entry.uri)

    // Lazily create and wake GLSurfaceView only when a game is actually launched
    ensureGlSurface()
    view.surfaceView.visibility = View.VISIBLE
    view.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
    view.onResume()
    view.queueEvent { nativePresentationResume() }

    // Hide Kotlin home screen so zero extra view drawing occurs during gameplay
    consoleShell?.visibility = View.GONE

    // Show clean flat loading indicator until first core frame arrives
    if (glLoadingVeil == null) {
        val veil = FrameLayout(this).apply {
            setBackgroundColor(ConsoleTheme.bg)
            isClickable = true
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        box.addView(ConsoleTheme.iconView(this, ConsoleTheme.platformIcon(entry.platform), 34, ConsoleTheme.platformAccent(entry.platform)))
        box.addView(TextView(this).apply {
            text = activeGameTitle
            styleTitle(18f)
            setPadding(0, dp(this@launchGameFromConsoleUi, 14), 0, dp(this@launchGameFromConsoleUi, 4))
            gravity = Gravity.CENTER
            maxLines = 2
        })
        box.addView(TextView(this).apply {
            text = "Loading ${ConsoleTheme.platformDisplayName(entry.platform)} core…"
            styleLabel(12f, ConsoleTheme.inkSecondary)
            gravity = Gravity.CENTER
        })
        veil.addView(box, FrameLayout.LayoutParams(dp(this, 420), -2, Gravity.CENTER))
        glLoadingVeil = veil
        frame.addView(veil, FrameLayout.LayoutParams(-1, -1))
    }

    // Start the native supervision loop for audio, launches, saves & RA
    uiHandler.removeCallbacks(pulse)
    uiHandler.removeCallbacks(rumblePulse)
    uiHandler.post(pulse)
    uiHandler.post(rumblePulse)

    val launchQueued = Runnable {
        nativeLaunchDirect(entry.uri, fresh)
        wakeCarouselRender()
    }
    view.queueEvent(launchQueued)
}

internal fun MainActivity.returnToConsoleUi() {
    drainPendingSaveFlush()
    hideInGameMenu()
    inGameKeyMapper?.let { rootFrame?.removeView(it) }
    inGameKeyMapper = null
    glLoadingVeil?.let { rootFrame?.removeView(it) }
    glLoadingVeil = null

    glGameSessionActive = false
    glGameHasStarted = false
    modernSelectHeld = false
    activeGamePlatform = null
    activeGameTitle = ""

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
    stopAudio()
    val menu = InGameMenuOverlay(
        context = this,
        gameTitle = activeGameTitle,
        platform = activeGamePlatform,
        onResume = { hideInGameMenu() },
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
                    if (glGameSessionActive) nativeExitGame()
                }
                else -> {}
            }
        }
        return true
    }

    val effectiveCode = if (isSpaceKey) KeyEvent.KEYCODE_BUTTON_SELECT else keyCode
    val trigger = KeyTrigger.fromKeyEvent(effectiveCode, if (isSpaceKey) 0 else event.scanCode)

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
        if (!pressed) return true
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
        if (action != null && shell.handleAction(action)) return true
        return shell.handleKeyCode(effectiveCode)
    }

    // 6. Actively playing a retro game: SELECT/Space combos, hotkeys, and per-platform remaps
    if (glGameSessionActive) {
        if (effectiveCode == KeyEvent.KEYCODE_BUTTON_SELECT) {
            modernSelectHeld = pressed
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
            if (modernSelectHeld && effectiveCode == KeyEvent.KEYCODE_BUTTON_START) {
                modernSelectHeld = false
                nativeExitGame()
                return true
            }
            when (keyEngine.matchInGameAction(trigger)) {
                ConsoleAction.PAUSE_MENU -> {
                    showInGameMenu()
                    return true
                }
                ConsoleAction.EXIT_GAME -> {
                    nativeExitGame()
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
    val edges = keyEngine.extractAxisEdges(event)
    if (edges.isEmpty()) return false

    val capture = keyEngine.captureListener
    if (capture != null) {
        val deviceName = event.device?.name ?: "Built-in"
        for ((axisTrigger, down) in edges) {
            capture(
                fyi.slot.konkr.input.CapturedInput(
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
        for ((axisTrigger, down) in edges) {
            val mapped = keyEngine.remapForPlatform(activeGamePlatform, axisTrigger, 0)
            if (mapped != 0) {
                sendKey(event, mapped, down, stick = axisTrigger.axis in setOf(MotionEvent.AXIS_X, MotionEvent.AXIS_Y))
            }
        }
        return true
    }
    return false
}
