package fyi.slot.konkr.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import fyi.slot.konkr.R
import fyi.slot.konkr.Systems
import fyi.slot.konkr.input.ConsoleKeyEngine
import fyi.slot.konkr.input.KeyTrigger
import fyi.slot.konkr.ui.ConsoleTheme.ButtonRole
import fyi.slot.konkr.ui.ConsoleTheme.dp
import fyi.slot.konkr.ui.ConsoleTheme.sdp
import fyi.slot.konkr.ui.ConsoleTheme.styleBody
import fyi.slot.konkr.ui.ConsoleTheme.styleLabel
import fyi.slot.konkr.ui.ConsoleTheme.styleTitle
import java.util.Locale

/**
 * Clean 2-pane Minimal Flat Dark console settings overlay:
 * Library · Platforms Checklist · Controls & Keys · Display & UI · System.
 */
internal class ConsoleSettingsOverlay(
    context: Context,
    private val keyEngine: ConsoleKeyEngine,
    private val hiddenSystems: MutableSet<String>,
    private val versionName: String,
    private val onPickRomFolder: () -> Unit,
    private val onPickBiosFolder: () -> Unit,
    private val onRefreshLibrary: () -> Unit,
    private val onRestoreHiddenGames: () -> Unit = {},
    private val onRemoveDuplicateRoms: () -> Unit = {},
    private val onPickSaveFolder: () -> Unit,
    private val onPickStateFolder: () -> Unit,
    private val onTogglePlatform: (key: String, hideNow: Boolean) -> Unit,
    private val onOpenKeyMapper: () -> Unit,
    private val onDisplayScaleChanged: () -> Unit = {},
    private val onThemeChanged: () -> Unit = {},
    private val onUiPrefsChanged: () -> Unit = {},
    private val onClearArtCache: () -> Unit,
    private val onCheckUpdates: () -> Unit,
    private val onInstallUpdate: () -> Unit = {},
    private val onOpenRa: () -> Unit,
    private val onShowCredits: () -> Unit = {},
    private val onExportBackup: () -> Unit = {},
    private val onImportBackup: () -> Unit = {},
    private val onFetchCovers: () -> Unit = {},
    private val onResetPlaytime: () -> Unit = {},
    private val onCreateCollection: () -> Unit = {},
    private val onEmulationPrefsChanged: () -> Unit = {},
    private val onSleepTimerChanged: () -> Unit = {},
    private val activeSleepLabel: () -> String = { "" },
    private val onShowHardwareReport: () -> Unit = {},
    private val onClose: () -> Unit,
) : FrameLayout(context) {

    private enum class Cat(val label: String, val icon: Int) {
        LIBRARY("Library", R.drawable.ic_ui_folder),
        PLATFORMS("Platforms", R.drawable.ic_ui_layers),
        EMULATION("Emulation", R.drawable.ic_ui_play),
        CONTROLS("Controls & Keys", R.drawable.ic_ui_gamepad),
        DISPLAY("Display & UI", R.drawable.ic_ui_bolt),
        ADVANCED("Advanced", R.drawable.ic_ui_sliders),
        SYSTEM("System", R.drawable.ic_ui_settings),
    }

    private data class SettingRow(
        val title: String,
        val subtitle: String = "",
        val value: String = "",
        val valueColor: Int = ConsoleTheme.inkSecondary,
        val interactive: Boolean = true,
        val action: () -> Unit = {},
    )

    private var activeCat = 0
    private var focusInRight = false
    private var selectedRow = 0
    private val catViews = ArrayList<LinearLayout>()
    private val rowViews = ArrayList<LinearLayout>()
    private val rightRows = ArrayList<SettingRow>()
    private val rightBox = LinearLayout(context)
    private val rightScroll = ScrollView(context)
    private val rightHeading = TextView(context)
    private val statusNote = TextView(context)
    private val footer = LinearLayout(context)
    private val headerIcon: ImageView
    private val headerTitle: TextView
    private val railScroll = ScrollView(context)
    private val rail = LinearLayout(context)
    private val rightPane: LinearLayout
    private val main = Handler(Looper.getMainLooper())
    private var spaceCaptureModal: View? = null
    private var spaceCaptureTimeout: Runnable? = null
    private var updateCode: Int = 0
    private var updateAvailable: String = ""
    private var updateProgress: Int = -1
    private var updateSubView: TextView? = null
    private var updateValView: TextView? = null
    private var updateProgressTrack: FrameLayout? = null
    private var updateProgressFill: View? = null
    private var noteClearRun: Runnable? = null

    fun refreshControllers() {
        if (Cat.entries[activeCat] == Cat.CONTROLS) {
            rebuildRight()
        }
    }

    override fun onDetachedFromWindow() {
        closeSpaceCapture()
        noteClearRun?.let { removeCallbacks(it) }
        noteClearRun = null
        main.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }

    fun setUpdateStatus(code: Int, available: String) {
        updateCode = code
        updateAvailable = available
        if (code != fyi.slot.konkr.SlotUpdater.DOWNLOADING) updateProgress = -1
        if (Cat.entries[activeCat] == Cat.SYSTEM) {
            rebuildRight()
        }
    }

    fun setUpdateProgress(percent: Int) {
        updateProgress = percent
        if (Cat.entries[activeCat] != Cat.SYSTEM) return
        if (updateCode != fyi.slot.konkr.SlotUpdater.DOWNLOADING) return
        val sub = updateSubView
        val valView = updateValView
        val track = updateProgressTrack
        val fill = updateProgressFill
        if (sub == null || valView == null || track == null || fill == null) {
            rebuildRight()
            return
        }
        sub.text = if (percent in 0..100) "Downloading $percent% · Verifying checksum" else "Downloading package…"
        valView.text = if (percent in 0..100) "$percent%" else "…"
        track.visibility = View.VISIBLE
        track.post {
            val w = track.width
            if (w > 0) {
                val frac = if (percent in 0..100) percent / 100f else 0.35f
                val targetW = (w * frac).toInt().coerceIn(dp(context, 4), w)
                fill.layoutParams = (fill.layoutParams as FrameLayout.LayoutParams).apply { width = targetW }
                fill.requestLayout()
            }
        }
    }

    init {
        setBackgroundColor(ConsoleTheme.bg)
        isClickable = true
        isFocusable = true

        val outer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 22), dp(context, 16), dp(context, 22), dp(context, 12))
        }
        addView(outer, LayoutParams(-1, -1))

        // Header
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerIcon = ConsoleTheme.iconView(context, R.drawable.ic_ui_settings, 21, ConsoleTheme.accent)
        header.addView(headerIcon)
        headerTitle = TextView(context).apply {
            text = "Settings"
            styleTitle(19f)
            setPadding(dp(context, 10), 0, 0, 0)
        }
        header.addView(headerTitle, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(statusNote.apply {
            styleLabel(11f, ConsoleTheme.success)
        })
        outer.addView(header, LinearLayout.LayoutParams(-1, dp(context, 34)))

        // 2-pane body
        val body = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        railScroll.apply {
            isFocusable = false
            isFocusableInTouchMode = false
            isVerticalScrollBarEnabled = false
            background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 12f, ConsoleTheme.border, 1f)
            addView(rail)
        }
        rail.apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 8))
        }
        Cat.entries.forEachIndexed { idx, cat ->
            val v = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10))
                setOnClickListener {
                    activeCat = idx
                    selectedRow = 0
                    focusInRight = true
                    rebuildRail()
                    rebuildRight()
                }
            }
            v.addView(ConsoleTheme.iconView(context, cat.icon, 18, ConsoleTheme.inkSecondary))
            v.addView(TextView(context).apply {
                text = cat.label
                styleBody(13.5f, ConsoleTheme.ink, bold = true)
                setPadding(dp(context, 10), 0, 0, 0)
            })
            catViews.add(v)
            rail.addView(v, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 4) })
        }
        body.addView(railScroll, LinearLayout.LayoutParams(dp(context, 210), -1).apply { rightMargin = dp(context, 16) })

        rightPane = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 12f, ConsoleTheme.border, 1f)
            setPadding(dp(context, 18), dp(context, 14), dp(context, 18), dp(context, 14))
        }
        rightHeading.apply {
            styleTitle(16f)
            setPadding(0, 0, 0, dp(context, 10))
        }
        rightPane.addView(rightHeading)
        rightBox.orientation = LinearLayout.VERTICAL
        rightScroll.apply {
            isFocusable = false
            isFocusableInTouchMode = false
            addView(rightBox)
        }
        rightPane.addView(rightScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        body.addView(rightPane, LinearLayout.LayoutParams(0, -1, 1f))

        outer.addView(body, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(context, 10) })

        // Footer
        footer.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(context, 8), 0, 0)
        }
        rebuildFooter()
        outer.addView(footer, LinearLayout.LayoutParams(-1, sdp(context, 30)))

        rebuildRail()
        rebuildRight()
    }

    fun applyTheme() {
        setBackgroundColor(ConsoleTheme.bg)
        headerIcon.imageTintList = android.content.res.ColorStateList.valueOf(ConsoleTheme.accent)
        headerTitle.setTextColor(ConsoleTheme.ink)
        statusNote.setTextColor(ConsoleTheme.success)
        railScroll.background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 12f, ConsoleTheme.border, 1f)
        rightPane.background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 12f, ConsoleTheme.border, 1f)
        rightHeading.setTextColor(ConsoleTheme.ink)
        rebuildRail()
        rebuildRight()
        rebuildFooter()
    }

    private fun rebuildFooter() {
        footer.removeAllViews()
        val iconPx = sdp(context, 18)
        fun hint(role: ButtonRole, label: String) {
            val iv = ImageView(context).apply {
                setImageResource(ConsoleTheme.buttonIcon(context, role))
                imageTintList = android.content.res.ColorStateList.valueOf(ConsoleTheme.inkSecondary)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            footer.addView(iv, LinearLayout.LayoutParams(iconPx, iconPx))
            footer.addView(TextView(context).apply {
                text = label
                styleLabel(11f, ConsoleTheme.inkSecondary)
                setPadding(dp(context, 5), 0, dp(context, 14), 0)
            })
        }
        hint(ButtonRole.CONFIRM, "Select / Toggle")
        hint(ButtonRole.DPAD, "Switch Pane")
        hint(ButtonRole.BACK, "Close")
    }

    private fun rebuildRail() {
        catViews.forEachIndexed { idx, view ->
            val selected = idx == activeCat
            view.background = when {
                selected && !focusInRight -> ConsoleTheme.flatBox(context, ConsoleTheme.focusFill, 9f, ConsoleTheme.focusRing, 1.5f)
                selected -> ConsoleTheme.flatBox(context, ConsoleTheme.surfaceElevated, 9f, ConsoleTheme.borderStrong, 1f)
                else -> null
            }
            val icon = view.getChildAt(0) as? android.widget.ImageView
            val label = view.getChildAt(1) as? TextView
            val tint = if (selected) ConsoleTheme.accent else ConsoleTheme.inkSecondary
            icon?.imageTintList = android.content.res.ColorStateList.valueOf(tint)
            label?.setTextColor(if (selected) ConsoleTheme.ink else ConsoleTheme.inkSecondary)
        }
    }

    private fun rebuildRight() {
        rightRows.clear()
        rowViews.clear()
        rightBox.removeAllViews()
        updateSubView = null
        updateValView = null
        updateProgressTrack = null
        updateProgressFill = null
        val cat = Cat.entries[activeCat]
        rightHeading.text = cat.label

        when (cat) {
            Cat.LIBRARY -> {
                val sortOrder = ConsoleStore.sortOrder(context)
                val rememberFocus = ConsoleStore.rememberPlatformFocus(context)
                rightRows.add(SettingRow("Choose ROM Folder", "Select where your games live (PSP uses /psp)") { onClose(); onPickRomFolder() })
                rightRows.add(SettingRow("Choose BIOS Folder", "Required for Neo Geo, Lynx, PICO-8 (not PSP)") { onClose(); onPickBiosFolder() })
                rightRows.add(SettingRow("Refresh Library", "Re-scan your ROM folder now") { onClose(); onRefreshLibrary() })
                rightRows.add(SettingRow("Fetch Missing Cover Art", "Re-run automatic box art lookup on demand", "FETCH", ConsoleTheme.accent) {
                    onFetchCovers()
                    note("Cover lookup started…")
                })
                rightRows.add(SettingRow("New Custom Collection", "Create a playlist tab (Kids Picks, RPGs, Multiplayer…)", "CREATE", ConsoleTheme.accent) {
                    onCreateCollection()
                })
                rightRows.add(SettingRow(
                    title = "Default Sort Order",
                    subtitle = "How games are ordered across shelves",
                    value = sortOrder.label,
                    valueColor = ConsoleTheme.accent,
                ) {
                    val vals = SortOrder.entries
                    val next = vals[(vals.indexOf(sortOrder) + 1) % vals.size]
                    ConsoleStore.setSortOrder(context, next)
                    onUiPrefsChanged()
                    note("Sort: ${next.label}")
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "Remember Focus per Platform",
                    subtitle = "Restore last selected game when switching tabs",
                    value = if (rememberFocus) "ON" else "OFF",
                    valueColor = if (rememberFocus) ConsoleTheme.success else ConsoleTheme.inkMuted,
                ) {
                    val next = !rememberFocus
                    ConsoleStore.setRememberPlatformFocus(context, next)
                    note("Focus memory: ${if (next) "ON" else "OFF"}")
                    rebuildRight()
                })
                rightRows.add(SettingRow("Choose Save Folder", "Shared battery / SRAM folder") { onClose(); onPickSaveFolder() })
                rightRows.add(SettingRow("Choose Save State Folder", "Shared state snapshots folder") { onClose(); onPickStateFolder() })
            }
            Cat.EMULATION -> {
                val autoResume = ConsoleStore.isAutoResumeState(context)
                val showFps = ConsoleStore.showFpsCounter(context)
                val ffSpeed = ConsoleStore.fastForwardSpeed(context)
                val pspRes = ConsoleStore.pspResScale(context)
                val pspFs = ConsoleStore.pspFrameskip(context)
                val pspAutoFs = ConsoleStore.pspAutoFrameskip(context)
                val pspCircle = ConsoleStore.pspConfirmCircle(context)
                rightRows.add(SettingRow(
                    title = "Auto Save & Resume State",
                    subtitle = "Resume games where you left off (off = always boot fresh)",
                    value = if (autoResume) "ON" else "OFF",
                    valueColor = if (autoResume) ConsoleTheme.success else ConsoleTheme.inkMuted,
                ) {
                    ConsoleStore.setAutoResumeState(context, !autoResume)
                    note("Auto resume: ${if (!autoResume) "ON" else "OFF"}")
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "Show FPS / Perf Counter",
                    subtitle = "Displays live emulation FPS & catch-up while playing",
                    value = if (showFps) "ON" else "OFF",
                    valueColor = if (showFps) ConsoleTheme.success else ConsoleTheme.inkMuted,
                ) {
                    ConsoleStore.setShowFpsCounter(context, !showFps)
                    onEmulationPrefsChanged()
                    note("FPS counter: ${if (!showFps) "ON" else "OFF"}")
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "Fast-Forward Speed",
                    subtitle = "Frame limit multiplier when holding fast-forward",
                    value = if (ffSpeed == 0) "MAX" else "${ffSpeed}×",
                    valueColor = ConsoleTheme.accent,
                ) {
                    val steps = listOf(2, 3, 4, 6, 0)
                    val curIdx = steps.indexOf(ffSpeed).let { if (it < 0) 0 else it }
                    val next = steps[(curIdx + 1) % steps.size]
                    ConsoleStore.setFastForwardSpeed(context, next)
                    onEmulationPrefsChanged()
                    note("Fast-forward: ${if (next == 0) "MAX" else "${next}×"}")
                    rebuildRight()
                })
                val hw = fyi.slot.konkr.HardwareCapabilities.detect(context)
                val pspSub = hw.pspBlockReason
                    ?: "Recommended: ${hw.recommendedPspRes}× on ${hw.gpuFamily} · Zero BIOS setup"
                val pspColor = if (hw.pspTier == fyi.slot.konkr.HardwareCapabilities.PspTier.UNSUPPORTED) {
                    ConsoleTheme.danger
                } else if (pspRes > hw.recommendedPspRes) {
                    ConsoleTheme.warning
                } else {
                    ConsoleTheme.accent
                }
                rightRows.add(SettingRow(
                    title = "PSP Internal Resolution (Beta)",
                    subtitle = pspSub,
                    value = if (hw.pspTier == fyi.slot.konkr.HardwareCapabilities.PspTier.UNSUPPORTED) {
                        "UNSUPP."
                    } else {
                        when (pspRes) { 1 -> "1× (480×272)"; 3 -> "3× (1440×816)"; else -> "2× (960×544)" }
                    },
                    valueColor = pspColor,
                ) {
                    val warnBlock = hw.pspBlockReason
                    if (warnBlock != null) {
                        fyi.slot.konkr.SlotToast.makeText(context, warnBlock, android.widget.Toast.LENGTH_LONG).show()
                        note("PSP unavailable on this hardware")
                        return@SettingRow
                    }
                    val next = when (pspRes) { 1 -> 2; 2 -> 3; else -> 1 }
                    ConsoleStore.setPspResScale(context, next)
                    onEmulationPrefsChanged()
                    val warning = hw.warningForPspRes(next)
                    if (warning != null) {
                        fyi.slot.konkr.SlotToast.makeText(context, warning, android.widget.Toast.LENGTH_LONG).show()
                        note("Warning: ${next}× exceeds ${hw.recommendedPspRes}×")
                    } else {
                        note("PSP resolution: ${next}×")
                    }
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "PSP Auto Frameskip",
                    subtitle = "Automatically skip frames to keep PSP audio smooth",
                    value = if (pspAutoFs) "ON" else "OFF",
                    valueColor = if (pspAutoFs) ConsoleTheme.success else ConsoleTheme.inkMuted,
                ) {
                    ConsoleStore.setPspAutoFrameskip(context, !pspAutoFs)
                    onEmulationPrefsChanged()
                    note("PSP auto frameskip: ${if (!pspAutoFs) "ON" else "OFF"}")
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "PSP Manual Frameskip",
                    subtitle = "Skip 0, 1, or 2 frames on heavier 3D games",
                    value = if (pspFs == 0) "OFF" else "$pspFs",
                    valueColor = ConsoleTheme.accent,
                ) {
                    val next = (pspFs + 1) % 3
                    ConsoleStore.setPspFrameskip(context, next)
                    onEmulationPrefsChanged()
                    note("PSP frameskip: ${if (next == 0) "OFF" else next.toString()}")
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "PSP Confirm Button",
                    subtitle = "Choose Western (✕ Cross) or Japanese (○ Circle)",
                    value = if (pspCircle) "○ CIRCLE" else "✕ CROSS",
                    valueColor = ConsoleTheme.accent,
                ) {
                    ConsoleStore.setPspConfirmCircle(context, !pspCircle)
                    onEmulationPrefsChanged()
                    note("PSP confirm: ${if (!pspCircle) "○ Circle" else "✕ Cross"}")
                    rebuildRight()
                })
            }
            Cat.PLATFORMS -> {
                Systems.PLATFORMS.forEach { p ->
                    val key = p.lowercase(Locale.ROOT)
                    val hidden = key in hiddenSystems
                    rightRows.add(
                        SettingRow(
                            title = ConsoleTheme.platformDisplayName(p),
                            subtitle = if (hidden) "Hidden from home strip" else "Shown on home strip",
                            value = if (hidden) "OFF" else "ON",
                            valueColor = if (hidden) ConsoleTheme.inkMuted else ConsoleTheme.success,
                        ) {
                            val hideNow = key !in hiddenSystems
                            if (hideNow) hiddenSystems.add(key) else hiddenSystems.remove(key)
                            onTogglePlatform(key, hideNow)
                            note("${ConsoleTheme.platformDisplayName(p)}: ${if (hideNow) "Hidden" else "Visible"}")
                            rebuildRight()
                        }
                    )
                }
            }
            Cat.CONTROLS -> {
                val pads = ConsoleKeyEngine.connectedControllers()
                val profile = ConsoleStore.controllerProfile(context)
                val effective = ConsoleStore.effectiveProfile(context)
                val swap = ConsoleStore.isSwapAb(context)
                val haptics = ConsoleStore.isHapticEnabled(context)
                val spaceAction = ConsoleStore.spaceKeyAction(context)
                val extraList = ConsoleStore.extraKeyTriggers(context)
                val extraSummary = if (extraList.isEmpty()) "Default"
                else extraList.mapNotNull { KeyTrigger.parse(it)?.label() }.joinToString(", ")
                val isXbox = keyEngine.isXboxLayout(ConsoleKeyEngine.ALL_CONSOLES_SCOPE)

                rightRows.add(SettingRow(
                    title = "Controller Profile",
                    subtitle = if (profile == ControllerProfile.AUTO)
                        "Auto-detected: ${effective.label}" else "Manual button icons & prompt style",
                    value = if (profile == ControllerProfile.AUTO) "AUTO (${effective.shortLabel})" else profile.label,
                    valueColor = ConsoleTheme.accent,
                ) {
                    val entries = ControllerProfile.entries
                    val next = entries[(entries.indexOf(profile) + 1) % entries.size]
                    ConsoleStore.setControllerProfile(context, next)
                    onUiPrefsChanged()
                    rebuildFooter()
                    note("Controller profile: ${next.label}")
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "Swap Menu Confirm / Back",
                    subtitle = "Active prompts: ${ConsoleTheme.confirmGlyphName(context)} Confirm / ${ConsoleTheme.backGlyphName(context)} Back",
                    value = if (swap) "SWAPPED" else "DEFAULT",
                    valueColor = if (swap) ConsoleTheme.accent else ConsoleTheme.inkMuted,
                ) {
                    ConsoleStore.setSwapAb(context, !swap)
                    onUiPrefsChanged()
                    rebuildFooter()
                    note("Menu prompts: ${ConsoleTheme.confirmGlyphName(context)} Confirm / ${ConsoleTheme.backGlyphName(context)} Back")
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "Extra / Quick Key Action",
                    subtitle = "Applies to built-in handheld extra keys & learned buttons",
                    value = spaceAction.label,
                    valueColor = ConsoleTheme.accent,
                ) {
                    val entries = SpaceKeyAction.entries
                    val next = entries[(entries.indexOf(spaceAction) + 1) % entries.size]
                    ConsoleStore.setSpaceKeyAction(context, next)
                    note("Extra key: ${next.label}")
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "Assign Extra / Quick Key",
                    subtitle = "Press any handheld paddle, menu, or custom button to add it",
                    value = extraSummary,
                    valueColor = ConsoleTheme.success,
                ) {
                    openSpaceCapture()
                })
                rightRows.add(SettingRow(
                    title = "In-Game Layout (All Consoles)",
                    subtitle = "Quick preset swapping A↔B and X↔Y in cores",
                    value = if (isXbox) "XBOX / PS" else "NINTENDO",
                    valueColor = ConsoleTheme.accent,
                ) {
                    if (isXbox) keyEngine.applyNintendoPreset(ConsoleKeyEngine.ALL_CONSOLES_SCOPE)
                    else keyEngine.applyXboxSwapPreset(ConsoleKeyEngine.ALL_CONSOLES_SCOPE)
                    note("In-game layout: ${if (isXbox) "Nintendo" else "Xbox / PS"}")
                    rebuildRight()
                })
                rightRows.add(SettingRow("Live Key Detector & Mapper", "Inspect every button/trigger/scanCode & remap per console", "OPEN", ConsoleTheme.accent) {
                    onOpenKeyMapper()
                })
                val deadzone = ConsoleStore.analogDeadzonePct(context)
                val stickDpad2d = ConsoleStore.isLeftStickDpadIn2d(context)
                rightRows.add(SettingRow(
                    title = "Analog Stick Deadzone",
                    subtitle = "Center deadzone for PSP analog & stick navigation",
                    value = "$deadzone%",
                    valueColor = ConsoleTheme.accent,
                ) {
                    val steps = listOf(15, 20, 25, 35, 45)
                    val idx = steps.indexOf(deadzone).let { if (it < 0) 2 else it }
                    val next = steps[(idx + 1) % steps.size]
                    ConsoleStore.setAnalogDeadzonePct(context, next)
                    note("Analog deadzone: $next%")
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "Left Stick as D-Pad in 2D Cores",
                    subtitle = "PSP always receives true analog input",
                    value = if (stickDpad2d) "ON" else "OFF",
                    valueColor = if (stickDpad2d) ConsoleTheme.success else ConsoleTheme.inkMuted,
                ) {
                    ConsoleStore.setLeftStickDpadIn2d(context, !stickDpad2d)
                    note("Stick as D-Pad (2D): ${if (!stickDpad2d) "ON" else "OFF"}")
                    rebuildRight()
                })
                val hwCtrl = fyi.slot.konkr.HardwareCapabilities.detect(context)
                rightRows.add(SettingRow(
                    title = "Navigation Haptics",
                    subtitle = if (hwCtrl.spec.hasVibrator) "Subtle click feedback on D-pad moves"
                        else "No vibration motor detected on this device",
                    value = if (!hwCtrl.spec.hasVibrator) "N/A" else if (haptics) "ON" else "OFF",
                    valueColor = when {
                        !hwCtrl.spec.hasVibrator -> ConsoleTheme.warning
                        haptics -> ConsoleTheme.success
                        else -> ConsoleTheme.inkMuted
                    },
                ) {
                    if (!hwCtrl.spec.hasVibrator) {
                        fyi.slot.konkr.SlotToast.makeText(
                            context,
                            "This device has no vibration motor — Haptics unavailable.",
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                        note("No vibration hardware")
                        return@SettingRow
                    }
                    ConsoleStore.setHapticEnabled(context, !haptics)
                    note("Haptics: ${if (!haptics) "ON" else "OFF"}")
                    rebuildRight()
                })
                if (pads.isEmpty()) {
                    rightRows.add(SettingRow("Detected Controllers", "None attached", "0", ConsoleTheme.inkMuted, interactive = false))
                } else {
                    pads.forEach { p ->
                        val caps = buildList {
                            add(p.detectedProfile.shortLabel)
                            if (p.hasSticks) add("Sticks")
                            if (p.hasTriggers) add("Triggers")
                            if (p.external) add("External") else add("Built-in")
                        }.joinToString(" · ")
                        rightRows.add(SettingRow(p.name, caps, p.vidPid, ConsoleTheme.inkSecondary, interactive = false))
                    }
                }
            }
            Cat.DISPLAY -> {
                val themeMode = ConsoleStore.themeMode(context)
                val scaleStep = ConsoleStore.uiScaleStep(context)
                rightRows.add(
                    SettingRow(
                        title = "Theme",
                        subtitle = "Choose Dark, true-black AMOLED, or crisp Light mode",
                        value = themeMode.label,
                        valueColor = ConsoleTheme.accent,
                    ) {
                        val modes = ThemeMode.entries
                        val next = modes[(modes.indexOf(themeMode) + 1) % modes.size]
                        ConsoleStore.setThemeMode(context, next)
                        ConsoleTheme.syncTheme(context)
                        onThemeChanged()
                        applyTheme()
                        note("Theme: ${next.label}")
                    }
                )
                rightRows.add(
                    SettingRow(
                        title = "Display & Icon Size",
                        subtitle = "Scales icons, game cards, labels & button prompts",
                        value = ConsoleStore.uiScaleLabel(scaleStep),
                        valueColor = ConsoleTheme.accent,
                    ) {
                        val next = (scaleStep + 1) % ConsoleStore.uiScaleStepCount()
                        ConsoleStore.setUiScaleStep(context, next)
                        onDisplayScaleChanged()
                        rightHeading.styleTitle(16f)
                        rebuildFooter()
                        note("Display size: ${ConsoleStore.uiScaleLabel(next)}")
                        rebuildRight()
                    }
                )
                val battMode = ConsoleStore.batteryDisplayMode(context)
                val showWifi = ConsoleStore.showWifiIcon(context)
                val showBt = ConsoleStore.showBluetoothIcon(context)
                rightRows.add(
                    SettingRow(
                        title = "Battery Indicator",
                        subtitle = "Choose proportional icon, percentage, both, or hidden",
                        value = battMode.label,
                        valueColor = ConsoleTheme.accent,
                    ) {
                        val modes = BatteryDisplayMode.entries
                        val next = modes[(modes.indexOf(battMode) + 1) % modes.size]
                        ConsoleStore.setBatteryDisplayMode(context, next)
                        onUiPrefsChanged()
                        note("Battery indicator: ${next.label}")
                        rebuildRight()
                    }
                )
                val hwDisp = fyi.slot.konkr.HardwareCapabilities.detect(context)
                rightRows.add(
                    SettingRow(
                        title = "Show Wi-Fi Icon",
                        subtitle = if (hwDisp.spec.hasWifi) "Display Wi-Fi status in the top bar"
                            else "No Wi-Fi hardware detected on this device",
                        value = if (!hwDisp.spec.hasWifi) "NO HW" else if (showWifi) "ON" else "OFF",
                        valueColor = if (!hwDisp.spec.hasWifi) ConsoleTheme.warning else if (showWifi) ConsoleTheme.success else ConsoleTheme.inkMuted,
                    ) {
                        if (!hwDisp.spec.hasWifi) {
                            fyi.slot.konkr.SlotToast.makeText(
                                context,
                                "No Wi-Fi hardware detected on this device.",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                            return@SettingRow
                        }
                        val next = !showWifi
                        ConsoleStore.setShowWifiIcon(context, next)
                        onUiPrefsChanged()
                        note("Wi-Fi icon: ${if (next) "ON" else "OFF"}")
                        rebuildRight()
                    }
                )
                val accentPreset = ConsoleStore.accentPreset(context)
                val gridCols = ConsoleStore.gridColsOverride(context)
                val showTitles = ConsoleStore.showCardTitles(context)
                val ptMode = ConsoleStore.playtimeBadgeMode(context)
                val clock24h = ConsoleStore.isClock24h(context)
                val showLegend = ConsoleStore.showLegendBar(context)
                rightRows.add(
                    SettingRow(
                        title = "Accent Color",
                        subtitle = "Customize highlights, active icons & progress bars",
                        value = accentPreset.label,
                        valueColor = ConsoleTheme.accent,
                    ) {
                        val vals = AccentPreset.entries
                        val next = vals[(vals.indexOf(accentPreset) + 1) % vals.size]
                        ConsoleStore.setAccentPreset(context, next)
                        ConsoleTheme.syncTheme(context)
                        onThemeChanged()
                        applyTheme()
                        note("Accent: ${next.label}")
                    }
                )
                rightRows.add(
                    SettingRow(
                        title = "Grid Columns",
                        subtitle = "Auto adapts to screen width, or lock 2–6 cards per row",
                        value = if (gridCols == 0) "AUTO" else "$gridCols COLS",
                        valueColor = ConsoleTheme.accent,
                    ) {
                        val steps = listOf(0, 2, 3, 4, 5, 6)
                        val next = steps[(steps.indexOf(gridCols).coerceAtLeast(0) + 1) % steps.size]
                        ConsoleStore.setGridColsOverride(context, next)
                        onUiPrefsChanged()
                        note("Grid columns: ${if (next == 0) "Auto" else next.toString()}")
                        rebuildRight()
                    }
                )
                rightRows.add(
                    SettingRow(
                        title = "Show Game Titles on Cards",
                        subtitle = "Turn off for a minimalist cover-only gallery",
                        value = if (showTitles) "ON" else "OFF",
                        valueColor = if (showTitles) ConsoleTheme.success else ConsoleTheme.inkMuted,
                    ) {
                        ConsoleStore.setShowCardTitles(context, !showTitles)
                        onUiPrefsChanged()
                        note("Card titles: ${if (!showTitles) "ON" else "OFF"}")
                        rebuildRight()
                    }
                )
                rightRows.add(
                    SettingRow(
                        title = "Playtime Badges",
                        subtitle = "Show total hours played & last-played date",
                        value = ptMode.label,
                        valueColor = ConsoleTheme.accent,
                    ) {
                        val vals = PlaytimeBadgeMode.entries
                        val next = vals[(vals.indexOf(ptMode) + 1) % vals.size]
                        ConsoleStore.setPlaytimeBadgeMode(context, next)
                        onUiPrefsChanged()
                        note("Playtime badges: ${next.label}")
                        rebuildRight()
                    }
                )
                rightRows.add(
                    SettingRow(
                        title = "Clock Format",
                        subtitle = "Top-bar clock display style",
                        value = if (clock24h) "24-HOUR" else "12-HOUR",
                        valueColor = ConsoleTheme.accent,
                    ) {
                        ConsoleStore.setClock24h(context, !clock24h)
                        onUiPrefsChanged()
                        note("Clock: ${if (!clock24h) "24-hour" else "12-hour"}")
                        rebuildRight()
                    }
                )
                rightRows.add(
                    SettingRow(
                        title = "Show Bottom Button Hints",
                        subtitle = "Toggle the SVG control legend bar on the home screen",
                        value = if (showLegend) "ON" else "OFF",
                        valueColor = if (showLegend) ConsoleTheme.success else ConsoleTheme.inkMuted,
                    ) {
                        ConsoleStore.setShowLegendBar(context, !showLegend)
                        onUiPrefsChanged()
                        note("Button hints: ${if (!showLegend) "ON" else "OFF"}")
                        rebuildRight()
                    }
                )
                val hwBt = fyi.slot.konkr.HardwareCapabilities.detect(context)
                rightRows.add(
                    SettingRow(
                        title = "Show Bluetooth Icon",
                        subtitle = if (hwBt.spec.hasBluetooth) "Display Bluetooth status in the top bar"
                            else "No Bluetooth hardware detected on this device",
                        value = if (!hwBt.spec.hasBluetooth) "NO HW" else if (showBt) "ON" else "OFF",
                        valueColor = if (!hwBt.spec.hasBluetooth) ConsoleTheme.warning else if (showBt) ConsoleTheme.success else ConsoleTheme.inkMuted,
                    ) {
                        if (!hwBt.spec.hasBluetooth) {
                            fyi.slot.konkr.SlotToast.makeText(
                                context,
                                "No Bluetooth hardware detected on this device.",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                            return@SettingRow
                        }
                        val next = !showBt
                        ConsoleStore.setShowBluetoothIcon(context, next)
                        onUiPrefsChanged()
                        note("Bluetooth icon: ${if (next) "ON" else "OFF"}")
                        rebuildRight()
                    }
                )
            }
            Cat.ADVANCED -> {
                val (ramMb, tier) = ConsoleStore.ramSummary()
                val scanMode = ConsoleStore.duplicateScanMode(context)
                val regionPrio = ConsoleStore.regionPriority(context)
                rightRows.add(SettingRow(
                    title = "Duplicate Scan Mode",
                    subtitle = "Smart Title Match or add exact SHA-1 byte comparison",
                    value = scanMode.label,
                    valueColor = ConsoleTheme.accent,
                ) {
                    val vals = fyi.slot.konkr.DuplicateRomFinder.DuplicateScanMode.entries
                    val next = vals[(vals.indexOf(scanMode) + 1) % vals.size]
                    ConsoleStore.setDuplicateScanMode(context, next)
                    note("Scan mode: ${next.label}")
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "Duplicate Region Priority",
                    subtitle = "Which region to keep when duplicates are found",
                    value = regionPrio.label,
                    valueColor = ConsoleTheme.accent,
                ) {
                    val vals = fyi.slot.konkr.DuplicateRomFinder.RegionPriority.entries
                    val next = vals[(vals.indexOf(regionPrio) + 1) % vals.size]
                    ConsoleStore.setRegionPriority(context, next)
                    note("Region priority: ${next.label}")
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "Remove Duplicate ROMs",
                    subtitle = "Scan & remove duplicate copies (keeps best region, favorites & saves)",
                    value = "SCAN",
                    valueColor = ConsoleTheme.accent,
                ) {
                    onRemoveDuplicateRoms()
                    note("Scanning for duplicate ROMs…")
                })
                rightRows.add(SettingRow(
                    title = "Export Backup (.zip)",
                    subtitle = "Save all Saves, Config, Collections, Playtime & Settings",
                    value = "EXPORT",
                    valueColor = ConsoleTheme.success,
                ) {
                    onClose()
                    onExportBackup()
                })
                rightRows.add(SettingRow(
                    title = "Restore Backup (.zip)",
                    subtitle = "Import a ko.slot backup archive (zip-slip protected)",
                    value = "IMPORT",
                    valueColor = ConsoleTheme.accent,
                ) {
                    onClose()
                    onImportBackup()
                })
                rightRows.add(SettingRow(
                    title = "Reset Playtime Stats",
                    subtitle = "Clear local recorded playtime & last-played history",
                    value = "RESET",
                    valueColor = ConsoleTheme.danger,
                ) {
                    onResetPlaytime()
                })
                rightRows.add(SettingRow(
                    title = "Restore Hidden Games",
                    subtitle = "Bring back any games hidden from your shelves",
                    value = "RESTORE",
                    valueColor = ConsoleTheme.accent,
                ) {
                    onRestoreHiddenGames()
                    note("Restoring hidden games…")
                })
                rightRows.add(SettingRow(
                    title = "Clear Thumbnail Cache",
                    subtitle = "Frees up to 12 MB of decoded cover art",
                    value = "CLEAR",
                    valueColor = ConsoleTheme.inkSecondary,
                ) {
                    onClearArtCache()
                    note("Art cache cleared")
                })
                rightRows.add(
                    SettingRow(
                        title = "Automatic Low-RAM Tier",
                        subtitle = "Detected from /proc/meminfo ($ramMb MiB total)",
                        value = ConsoleStore.tierLabel(tier),
                        valueColor = ConsoleTheme.accent,
                        interactive = false,
                    )
                )
            }
            Cat.SYSTEM -> {
                val isDownloading = updateCode == fyi.slot.konkr.SlotUpdater.DOWNLOADING
                val (updTitle, updSub, updVal, updColor) = when (updateCode) {
                    fyi.slot.konkr.SlotUpdater.CHECKING -> listOf("Checking for Updates…", "Looking for a newer release", "WAIT", ConsoleTheme.inkSecondary)
                    fyi.slot.konkr.SlotUpdater.DOWNLOADING -> listOf(
                        "Downloading Update…",
                        if (updateProgress in 0..100) "Downloading $updateProgress% · Verifying checksum" else "Downloading package…",
                        if (updateProgress in 0..100) "$updateProgress%" else "…",
                        ConsoleTheme.accent,
                    )
                    fyi.slot.konkr.SlotUpdater.READY -> listOf("Install Update v$updateAvailable", "Downloaded & verified — select to install", "INSTALL", ConsoleTheme.success)
                    fyi.slot.konkr.SlotUpdater.AVAILABLE -> listOf("Update Available: v$updateAvailable", "Select to download and install", "UPDATE", ConsoleTheme.accent)
                    fyi.slot.konkr.SlotUpdater.FAILED -> listOf("Update Check Failed", "Select to try again", "RETRY", ConsoleTheme.danger)
                    else -> listOf("Check for Updates", "You are on the latest version", "CHECK", ConsoleTheme.accent)
                }
                rightRows.add(SettingRow(
                    title = updTitle as String,
                    subtitle = updSub as String,
                    value = updVal as String,
                    valueColor = updColor as Int,
                ) {
                    if (updateCode == fyi.slot.konkr.SlotUpdater.AVAILABLE || updateCode == fyi.slot.konkr.SlotUpdater.READY) {
                        onInstallUpdate()
                    } else if (!isDownloading) {
                        onCheckUpdates()
                        note("Checking for updates…")
                    }
                })
                val kidSafe = ConsoleStore.isKidSafeMode(context)
                val sleepMins = ConsoleStore.sleepTimerMinutes(context)
                val sleepLock = ConsoleStore.isSleepTimerLock(context)
                val sleepStatus = activeSleepLabel()
                rightRows.add(SettingRow(
                    title = "Kid-Safe Mode",
                    subtitle = "Hold START (1.5s) for Settings · hides Hide Game & Core switch",
                    value = if (kidSafe) "ON" else "OFF",
                    valueColor = if (kidSafe) ConsoleTheme.success else ConsoleTheme.inkMuted,
                ) {
                    val next = !kidSafe
                    ConsoleStore.setKidSafeMode(context, next)
                    note("Kid-Safe Mode: ${if (next) "ON" else "OFF"}")
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "Sleep Timer (Bedtime)",
                    subtitle = if (sleepStatus.isNotEmpty()) "Active: $sleepStatus"
                        else "Cleanly saves & exits gameplay after chosen minutes",
                    value = if (sleepMins == 0) "OFF" else "${sleepMins}m",
                    valueColor = if (sleepMins > 0) ConsoleTheme.accent else ConsoleTheme.inkMuted,
                ) {
                    val steps = listOf(0, 15, 30, 45, 60, 90)
                    val curIdx = steps.indexOf(sleepMins).let { if (it < 0) 0 else it }
                    val next = steps[(curIdx + 1) % steps.size]
                    ConsoleStore.setSleepTimerMinutes(context, next)
                    onSleepTimerChanged()
                    note("Sleep timer: ${if (next == 0) "OFF" else "${next}m"}")
                    rebuildRight()
                })
                rightRows.add(SettingRow(
                    title = "Bedtime Lock After Timer",
                    subtitle = "Show lock screen when sleep timer finishes (hold confirm)",
                    value = if (sleepLock) "LOCK" else "HOME ONLY",
                    valueColor = if (sleepLock) ConsoleTheme.warning else ConsoleTheme.inkMuted,
                ) {
                    ConsoleStore.setSleepTimerLock(context, !sleepLock)
                    note("After timer: ${if (!sleepLock) "Lock screen" else "Save & Home"}")
                    rebuildRight()
                })
                rightRows.add(SettingRow("RetroAchievements", "Sign in or manage achievement notices", "OPEN", ConsoleTheme.inkSecondary) {
                    onClose()
                    onOpenRa()
                })
                rightRows.add(SettingRow("Shortcut", "Press START + SELECT anytime to go Home", "HOME", ConsoleTheme.inkMuted, interactive = false))
                val hwSys = fyi.slot.konkr.HardwareCapabilities.detect(context)
                rightRows.add(SettingRow(
                    title = "Hardware & Compatibility",
                    subtitle = hwSys.formatSummary(),
                    value = "VIEW",
                    valueColor = ConsoleTheme.accent,
                ) {
                    onShowHardwareReport()
                })
                rightRows.add(SettingRow("Version", "ko.slot — Modern Kotlin Console", "v$versionName", ConsoleTheme.inkSecondary, interactive = false))
                rightRows.add(SettingRow("Credits & Open Source", "Baggio94 · Brandon Kowalski · Markus · Libretro · RA", "VIEW", ConsoleTheme.accent) {
                    onShowCredits()
                })
            }
        }

        rightRows.forEachIndexed { idx, row ->
            val v = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10))
                if (row.interactive) {
                    setOnClickListener {
                        focusInRight = true
                        selectedRow = idx
                        rebuildRail()
                        updateRightFocus()
                        row.action()
                    }
                }
            }
            val textCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            textCol.addView(TextView(context).apply {
                text = row.title
                styleBody(13.5f, if (row.interactive) ConsoleTheme.ink else ConsoleTheme.inkSecondary, bold = true)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            if (row.subtitle.isNotEmpty()) {
                val subTv = TextView(context).apply {
                    text = row.subtitle
                    styleLabel(11f, ConsoleTheme.inkMuted)
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(context, 2), 0, 0)
                }
                textCol.addView(subTv)
                if (cat == Cat.SYSTEM && idx == 0) updateSubView = subTv
            }
            if (cat == Cat.SYSTEM && idx == 0 && updateCode == fyi.slot.konkr.SlotUpdater.DOWNLOADING) {
                val track = FrameLayout(context).apply {
                    background = ConsoleTheme.flatBox(context, ConsoleTheme.borderStrong, 2f)
                }
                val fill = View(context).apply {
                    background = ConsoleTheme.flatBox(context, ConsoleTheme.accent, 2f)
                }
                track.addView(fill, FrameLayout.LayoutParams(dp(context, 4), -1))
                textCol.addView(track, LinearLayout.LayoutParams(-1, dp(context, 4)).apply {
                    topMargin = dp(context, 6)
                })
                updateProgressTrack = track
                updateProgressFill = fill
                track.post {
                    val w = track.width
                    if (w > 0) {
                        val frac = if (updateProgress in 0..100) updateProgress / 100f else 0.35f
                        val targetW = (w * frac).toInt().coerceIn(dp(context, 4), w)
                        fill.layoutParams = (fill.layoutParams as FrameLayout.LayoutParams).apply { width = targetW }
                        fill.requestLayout()
                    }
                }
            }
            v.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f))
            if (row.value.isNotEmpty()) {
                val valTv = TextView(context).apply {
                    text = row.value
                    styleLabel(11.5f, row.valueColor, tabular = true)
                    setPadding(dp(context, 12), 0, 0, 0)
                }
                v.addView(valTv)
                if (cat == Cat.SYSTEM && idx == 0) updateValView = valTv
            }
            rowViews.add(v)
            rightBox.addView(v, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 4) })
        }

        selectedRow = selectedRow.coerceIn(0, (rightRows.size - 1).coerceAtLeast(0))
        updateRightFocus()
    }

    private fun updateRightFocus() {
        rowViews.forEachIndexed { idx, v ->
            val focused = focusInRight && idx == selectedRow
            v.background = ConsoleTheme.rowBg(context, focused)
        }
        if (focusInRight) {
            rowViews.getOrNull(selectedRow)?.let { target ->
                post {
                    val top = target.top
                    val bottom = target.bottom
                    val sy = rightScroll.scrollY
                    val vh = rightScroll.height
                    val pad = dp(context, 14)
                    if (top - pad < sy) rightScroll.smoothScrollTo(0, (top - pad).coerceAtLeast(0))
                    else if (bottom + pad > sy + vh) rightScroll.smoothScrollTo(0, bottom + pad - vh)
                }
            }
        }
    }

    private fun note(msg: String) {
        noteClearRun?.let { removeCallbacks(it) }
        statusNote.text = msg
        val clear = Runnable {
            noteClearRun = null
            if (statusNote.text == msg) statusNote.text = ""
        }
        noteClearRun = clear
        postDelayed(clear, 2600L)
    }

    private fun openSpaceCapture() {
        closeSpaceCapture()
        val veil = FrameLayout(context).apply {
            setBackgroundColor(ConsoleTheme.bgOverlay)
            isClickable = true
        }
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 16f, ConsoleTheme.accent, 1.5f)
            setPadding(dp(context, 28), dp(context, 22), dp(context, 28), dp(context, 20))
        }
        box.addView(TextView(context).apply {
            text = "DETECT EXTRA KEY"
            styleLabel(10.5f, ConsoleTheme.accent)
        })
        box.addView(TextView(context).apply {
            text = "Press your handheld's extra or quick button"
            styleTitle(17f)
            gravity = Gravity.CENTER
            setPadding(0, dp(context, 8), 0, dp(context, 4))
        })
        box.addView(TextView(context).apply {
            text = "Auto-cancels in 5s"
            styleLabel(11f, ConsoleTheme.inkMuted)
            setPadding(0, 0, 0, dp(context, 14))
        })
        val btns = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        btns.addView(TextView(context).apply {
            text = "Cancel"
            styleLabel(12f, ConsoleTheme.ink)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.borderStrong, 1f)
            setPadding(dp(context, 16), dp(context, 8), dp(context, 16), dp(context, 8))
            setOnClickListener { closeSpaceCapture() }
        }, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 10) })
        btns.addView(TextView(context).apply {
            text = "Reset Default"
            styleLabel(12f, ConsoleTheme.danger)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.danger, 1f)
            setPadding(dp(context, 16), dp(context, 8), dp(context, 16), dp(context, 8))
            setOnClickListener {
                ConsoleStore.clearExtraKeyTriggers(context)
                closeSpaceCapture()
                note("Extra keys reset to default")
                rebuildRight()
            }
        })
        box.addView(btns)
        veil.addView(box, LayoutParams(dp(context, 400), -2, Gravity.CENTER))
        spaceCaptureModal = veil
        addView(veil, LayoutParams(-1, -1))

        val armedAt = SystemClock.uptimeMillis() + 250L
        keyEngine.captureListener = { cap ->
            if (cap.pressed && SystemClock.uptimeMillis() >= armedAt) {
                main.post {
                    ConsoleStore.addExtraKeyTrigger(context, cap.trigger.id)
                    closeSpaceCapture()
                    note("Added extra key: ${cap.trigger.label()} (k=${cap.keyCode} s=${cap.scanCode})")
                    rebuildRight()
                }
            }
        }
        val timeout = Runnable { closeSpaceCapture() }
        spaceCaptureTimeout = timeout
        main.postDelayed(timeout, 5000L)
    }

    private fun closeSpaceCapture() {
        spaceCaptureTimeout?.let { main.removeCallbacks(it) }
        spaceCaptureTimeout = null
        if (spaceCaptureModal != null) {
            keyEngine.captureListener = null
            removeView(spaceCaptureModal)
            spaceCaptureModal = null
        }
    }

    fun handleKey(keyCode: Int): Boolean {
        if (spaceCaptureModal != null) return true
        val swap = ConsoleStore.isSwapAb(context)
        val effective = if (swap) when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_BUTTON_B
            KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BUTTON_A
            else -> keyCode
        } else keyCode
        when (effective) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (!focusInRight) {
                    if (activeCat > 0) {
                        activeCat--
                        selectedRow = 0
                        ConsoleTheme.hapticTick(this)
                        rebuildRail()
                        rebuildRight()
                    }
                } else if (selectedRow > 0) {
                    selectedRow--
                    ConsoleTheme.hapticTick(this)
                    updateRightFocus()
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (!focusInRight) {
                    if (activeCat < Cat.entries.size - 1) {
                        activeCat++
                        selectedRow = 0
                        ConsoleTheme.hapticTick(this)
                        rebuildRail()
                        rebuildRight()
                    }
                } else if (selectedRow < rightRows.size - 1) {
                    selectedRow++
                    ConsoleTheme.hapticTick(this)
                    updateRightFocus()
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (!focusInRight) {
                    focusInRight = true
                    selectedRow = 0
                    rebuildRail()
                    updateRightFocus()
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (focusInRight) {
                    focusInRight = false
                    rebuildRail()
                    updateRightFocus()
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                if (!focusInRight) {
                    focusInRight = true
                    selectedRow = 0
                    rebuildRail()
                    updateRightFocus()
                } else {
                    rightRows.getOrNull(selectedRow)?.takeIf { it.interactive }?.action?.invoke()
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_START -> {
                onClose()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_L1 -> {
                activeCat = (activeCat - 1 + Cat.entries.size) % Cat.entries.size
                selectedRow = 0
                rebuildRail()
                rebuildRight()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R1 -> {
                activeCat = (activeCat + 1) % Cat.entries.size
                selectedRow = 0
                rebuildRail()
                rebuildRight()
                return true
            }
        }
        return true
    }
}
