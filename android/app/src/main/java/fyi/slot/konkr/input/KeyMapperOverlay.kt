package fyi.slot.konkr.input

import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import fyi.slot.konkr.R
import fyi.slot.konkr.Systems
import fyi.slot.konkr.ui.ConsoleStore
import fyi.slot.konkr.ui.ConsoleTheme
import fyi.slot.konkr.ui.ControllerProfile
import fyi.slot.konkr.ui.ConsoleTheme.dp
import fyi.slot.konkr.ui.ConsoleTheme.styleBody
import fyi.slot.konkr.ui.ConsoleTheme.styleLabel
import fyi.slot.konkr.ui.ConsoleTheme.styleTitle

/**
 * Crystal-clear 3-tab Key Detector & Mapper:
 *  1) Test Buttons: safe sandbox — every pressed button lights up live with zero accidental exits.
 *  2) Console Buttons: one-tap Nintendo / Xbox layout presets + 2-col button grid + safe Capture Modal.
 *  3) Shortcuts: the 5 essential console hotkeys & extra keys with plain-English descriptions.
 */
internal class KeyMapperOverlay(
    context: Context,
    private val keyEngine: ConsoleKeyEngine,
    initialScope: String = ConsoleKeyEngine.ALL_CONSOLES_SCOPE,
    private val onClose: () -> Unit,
) : FrameLayout(context) {

    private enum class Tab(val label: String) {
        TEST("Test Buttons"),
        CONSOLE("Console Buttons"),
        SHORTCUTS("Shortcuts"),
    }

    private data class ShortcutEntry(val action: ConsoleAction, val title: String, val desc: String)

    private val shortcuts = listOf(
        ShortcutEntry(ConsoleAction.PAUSE_MENU, "In-Game Pause Menu", "Opens Pause overlay while playing"),
        ShortcutEntry(ConsoleAction.EXIT_GAME, "One-Button Save & Exit", "Immediately saves and returns home"),
        ShortcutEntry(ConsoleAction.MENU, "Home Settings Menu", "Opens Settings from the home screen"),
        ShortcutEntry(ConsoleAction.SEARCH, "Quick Search (Home)", "Opens title filter bar"),
        ShortcutEntry(ConsoleAction.LETTER_JUMP, "A–Z Letter Jump (Home)", "Skips to next starting letter"),
    )

    private val consoleButtons = listOf(
        RetroButton.A, RetroButton.B, RetroButton.X, RetroButton.Y,
        RetroButton.L1, RetroButton.R1, RetroButton.L2, RetroButton.R2,
        RetroButton.START, RetroButton.SELECT, RetroButton.L3, RetroButton.R3,
    )

    private val scopes = listOf(ConsoleKeyEngine.ALL_CONSOLES_SCOPE) + Systems.PLATFORMS
    private var scopeIdx = scopes.indexOf(initialScope).coerceAtLeast(0)
    private var activeTab = Tab.CONSOLE
    private var selectedIndex = 0
    private val main = Handler(Looper.getMainLooper())

    // Views
    private val tabViews = ArrayList<TextView>()
    private val contentFrame = FrameLayout(context)
    private val footerText = TextView(context)
    private val controllerLine = TextView(context)

    // Test tab live state
    private val testTiles = LinkedHashMap<String, TextView>()
    private val testReadout = TextView(context)
    private val testHistory = TextView(context)
    private val recentEvents = ArrayDeque<String>()
    private var testExitKeyHeldAt = 0L
    private var resetConfirmArmed = false
    private val testExitRun = Runnable {
        if (activeTab == Tab.TEST && testExitKeyHeldAt > 0L) {
            testExitKeyHeldAt = 0L
            ConsoleTheme.hapticTick(this)
            switchTab(Tab.CONSOLE)
        }
    }

    // Console/Shortcuts interactive views
    private var activeScroll: ScrollView? = null
    private val cardViews = ArrayList<Triple<View, () -> Unit, () -> Unit>>()
    private var captureModal: View? = null
    private var captureTarget: ((KeyTrigger) -> Unit)? = null
    private var captureReset: (() -> Unit)? = null
    private var captureTimerRun: Runnable? = null
    private var captureArmedAt: Long = 0L

    init {
        setBackgroundColor(ConsoleTheme.bg)
        isClickable = true
        isFocusable = true

        val outer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 22), dp(context, 14), dp(context, 22), dp(context, 12))
        }
        addView(outer, LayoutParams(-1, -1))

        // Top Header + Back button
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(ConsoleTheme.iconView(context, R.drawable.ic_ui_keyboard, 22, ConsoleTheme.accent))
        header.addView(TextView(context).apply {
            text = "Controls & Key Mapper"
            styleTitle(19f)
            setPadding(dp(context, 10), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(TextView(context).apply {
            text = "Done"
            styleLabel(11.5f, ConsoleTheme.ink)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.borderStrong, 1f)
            setPadding(dp(context, 14), dp(context, 6), dp(context, 14), dp(context, 6))
            setOnClickListener { onClose() }
        })
        outer.addView(header, LinearLayout.LayoutParams(-1, dp(context, 34)))

        controllerLine.apply {
            styleLabel(11f, ConsoleTheme.inkMuted, tabular = true)
            maxLines = 1
            setPadding(0, dp(context, 2), 0, dp(context, 8))
        }
        outer.addView(controllerLine)

        // 3 Clear Tabs
        val tabBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        Tab.entries.forEachIndexed { idx, tab ->
            val tv = TextView(context).apply {
                text = tab.label
                styleLabel(12f, ConsoleTheme.inkSecondary)
                gravity = Gravity.CENTER
                setPadding(dp(context, 18), dp(context, 9), dp(context, 18), dp(context, 9))
                setOnClickListener {
                    switchTab(tab)
                }
            }
            tabViews.add(tv)
            tabBar.addView(tv, LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (idx < Tab.entries.lastIndex) rightMargin = dp(context, 8)
            })
        }
        outer.addView(tabBar, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 12) })

        outer.addView(contentFrame, LinearLayout.LayoutParams(-1, 0, 1f))

        // Clear Footer
        footerText.apply {
            styleLabel(11f, ConsoleTheme.inkSecondary)
            setPadding(dp(context, 2), dp(context, 8), 0, 0)
        }
        outer.addView(footerText)

        refreshControllers()
        renderActiveTab()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        keyEngine.captureListener = { cap -> main.post { onCaptured(cap) } }
    }

    override fun onDetachedFromWindow() {
        keyEngine.captureListener = null
        main.removeCallbacks(testExitRun)
        captureTimerRun?.let { main.removeCallbacks(it) }
        main.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }

    internal fun refreshControllers() {
        val pads = ConsoleKeyEngine.connectedControllers()
        controllerLine.text = if (pads.isEmpty()) "No controller detected"
        else "Detected: " + pads.joinToString("  •  ") { "[${it.detectedProfile.shortLabel}] ${it.name} (${it.vidPid})" }
    }

    private fun switchTab(tab: Tab) {
        if (activeTab == tab) return
        activeTab = tab
        selectedIndex = 0
        resetConfirmArmed = false
        main.removeCallbacks(testExitRun)
        testExitKeyHeldAt = 0L
        renderActiveTab()
    }

    private fun currentScope(): String = scopes[scopeIdx]

    private fun updateTabBar() {
        tabViews.forEachIndexed { idx, tv ->
            val on = Tab.entries[idx] == activeTab
            tv.setTextColor(if (on) ConsoleTheme.bg else ConsoleTheme.inkSecondary)
            tv.background = ConsoleTheme.pillBg(
                context,
                if (on) ConsoleTheme.focusRing else ConsoleTheme.surface,
                if (on) ConsoleTheme.focusRing else ConsoleTheme.border,
                1f,
            )
        }
    }

    private fun renderActiveTab() {
        updateTabBar()
        contentFrame.removeAllViews()
        activeScroll = null
        cardViews.clear()
        testTiles.clear()

        when (activeTab) {
            Tab.TEST -> renderTestTab()
            Tab.CONSOLE -> renderConsoleTab()
            Tab.SHORTCUTS -> renderShortcutsTab()
        }
    }

    // --- TAB 1: SAFE BUTTON TESTER ---
    private fun renderTestTab() {
        val backLbl = ConsoleTheme.backGlyphName(context)
        footerText.text = "Press any button to test it safely. Hold $backLbl or START (0.8s) to go back."
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 12f, ConsoleTheme.border, 1f)
            setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14))
        }
        val isPs = ConsoleStore.effectiveProfile(context) == ControllerProfile.PLAYSTATION
        val labels = if (isPs) listOf(
            listOf("D-UP", "D-DOWN", "D-LEFT", "D-RIGHT", "✕", "○"),
            listOf("□", "△", "L1", "R1", "L2", "R2"),
            listOf("SELECT", "START", "L3", "R3", "MODE", "EXTRA"),
        ) else listOf(
            listOf("D-UP", "D-DOWN", "D-LEFT", "D-RIGHT", "A", "B"),
            listOf("X", "Y", "L1", "R1", "L2", "R2"),
            listOf("SELECT", "START", "L3", "R3", "MODE", "EXTRA"),
        )
        labels.forEach { rowLabels ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            rowLabels.forEachIndexed { i, lbl ->
                val tile = TextView(context).apply {
                    text = lbl
                    styleLabel(12f, ConsoleTheme.inkSecondary, tabular = true)
                    gravity = Gravity.CENTER
                    background = ConsoleTheme.flatBox(context, ConsoleTheme.surfaceElevated, 10f, ConsoleTheme.border, 1f)
                    setPadding(dp(context, 6), dp(context, 18), dp(context, 6), dp(context, 18))
                }
                testTiles[lbl] = tile
                row.addView(tile, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (i < rowLabels.lastIndex) rightMargin = dp(context, 8)
                })
            }
            box.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 8) })
        }

        testReadout.apply {
            text = "Press any button, trigger, stick, or extra key on your handheld…"
            styleLabel(12.5f, ConsoleTheme.accent, tabular = true)
            gravity = Gravity.CENTER
            background = ConsoleTheme.flatBox(context, ConsoleTheme.accentDim, 10f, ConsoleTheme.accent, 1f)
            setPadding(dp(context, 14), dp(context, 11), dp(context, 14), dp(context, 11))
        }
        box.addView(testReadout, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 10) })
        testHistory.apply {
            text = if (recentEvents.isEmpty()) "Recent events will appear here."
            else recentEvents.joinToString("\n")
            styleLabel(10.5f, ConsoleTheme.inkMuted, tabular = true)
            gravity = Gravity.CENTER
            setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 2))
        }
        box.addView(testHistory, LinearLayout.LayoutParams(-1, -2))
        contentFrame.addView(box, LayoutParams(-1, -1))
    }

    private fun testTileKey(cap: CapturedInput): String? {
        if (cap.keyCode in setOf(753, 754) || cap.scanCode in setOf(753, 754)) return "EXTRA"
        val isPs = ConsoleStore.effectiveProfile(context) == ControllerProfile.PLAYSTATION
        val lbl = cap.trigger.label()
        if (isPs) {
            when (lbl) {
                "A" -> return "○"
                "B" -> return "✕"
                "X" -> return "△"
                "Y" -> return "□"
            }
        }
        return when {
            lbl in testTiles -> lbl
            lbl.startsWith("HAT-") -> lbl.replace("HAT-", "D-")
            lbl.startsWith("LS-") -> lbl.replace("LS-", "D-")
            lbl == "L2-TRIG" || lbl == "BRAKE" -> "L2"
            lbl == "R2-TRIG" || lbl == "GAS" -> "R2"
            else -> "EXTRA"
        }
    }

    // --- TAB 2: CONSOLE BUTTONS & PRESETS ---
    private fun renderConsoleTab() {
        val cLbl = ConsoleTheme.confirmGlyphName(context)
        val bLbl = ConsoleTheme.backGlyphName(context)
        val xLbl = ConsoleTheme.optionsGlyphName(context)
        footerText.text = "$cLbl: Rebind / Preset  ·  $xLbl: Reset  ·  L1/R1: Console  ·  L2/R2: Tab  ·  $bLbl: Close"
        val scope = currentScope()
        val scroll = ScrollView(context).apply {
            isFocusable = false
            isFocusableInTouchMode = false
        }
        activeScroll = scroll
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        // Scope selector strip
        val scopeScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
        val scopeRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        scopes.forEachIndexed { idx, s ->
            val on = idx == scopeIdx
            val label = if (s == ConsoleKeyEngine.ALL_CONSOLES_SCOPE) "All Consoles"
            else ConsoleTheme.platformShortName(s)
            val pill = TextView(context).apply {
                text = label
                styleLabel(11f, if (on) ConsoleTheme.bg else ConsoleTheme.inkSecondary)
                background = ConsoleTheme.pillBg(
                    context,
                    if (on) ConsoleTheme.accent else ConsoleTheme.surface,
                    if (on) ConsoleTheme.accent else ConsoleTheme.border,
                    1f,
                )
                setPadding(dp(context, 12), dp(context, 5), dp(context, 12), dp(context, 5))
                setOnClickListener {
                    scopeIdx = idx
                    selectedIndex = 0
                    renderActiveTab()
                }
            }
            scopeRow.addView(pill, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 6) })
        }
        scopeScroll.addView(scopeRow)
        col.addView(scopeScroll, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 10) })

        // Two big layout preset cards
        val isXbox = keyEngine.isXboxLayout(scope)
        val presetsRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }

        fun addPresetCard(title: String, desc: String, active: Boolean, rightMarginDp: Int, action: () -> Unit) {
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(context, 14), dp(context, 10), dp(context, 14), dp(context, 10))
                setOnClickListener { action() }
            }
            val top = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            top.addView(TextView(context).apply {
                text = title
                styleBody(13.5f, ConsoleTheme.ink, bold = true)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            if (active) {
                top.addView(TextView(context).apply {
                    text = "ACTIVE"
                    styleLabel(9.5f, ConsoleTheme.bg)
                    background = ConsoleTheme.pillBg(context, ConsoleTheme.success)
                    setPadding(dp(context, 7), dp(context, 2), dp(context, 7), dp(context, 2))
                })
            }
            card.addView(top)
            card.addView(TextView(context).apply {
                text = desc
                styleLabel(10.5f, ConsoleTheme.inkSecondary)
                setPadding(0, dp(context, 2), 0, 0)
            })
            cardViews.add(Triple(card, action, {}))
            presetsRow.addView(card, LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (rightMarginDp > 0) rightMargin = dp(context, rightMarginDp)
            })
        }

        addPresetCard("Nintendo Layout", "A = Right · B = Down (Default)", !isXbox, 10) {
            keyEngine.applyNintendoPreset(scope)
            renderActiveTab()
        }
        addPresetCard("Xbox / PS Layout", "Swap A↔B and X↔Y (Cross/A = Bottom)", isXbox, 0) {
            keyEngine.applyXboxSwapPreset(scope)
            renderActiveTab()
        }
        col.addView(presetsRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 12) })

        // 2-column button grid
        consoleButtons.chunked(2).forEach { pair ->
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEachIndexed { idx, btn ->
                val custom = keyEngine.platformTriggerFor(scope, btn)?.let { KeyTrigger.parse(it)?.label() }
                val value = custom ?: KeyTrigger.Key(btn.androidCode).label()
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(context, 14), dp(context, 10), dp(context, 14), dp(context, 10))
                }
                val action = {
                    openCaptureModal(
                        promptTitle = "Game ${btn.title}",
                        scopeLabel = if (scope == ConsoleKeyEngine.ALL_CONSOLES_SCOPE) "All Consoles" else scope,
                        onBind = { trigger ->
                            keyEngine.setPlatformBinding(scope, btn, trigger)
                            renderActiveTab()
                        },
                        onReset = {
                            keyEngine.clearPlatformButton(scope, btn)
                            renderActiveTab()
                        },
                    )
                }
                card.setOnClickListener { action() }
                card.addView(TextView(context).apply {
                    text = btn.title
                    styleBody(13f, ConsoleTheme.ink, bold = true)
                }, LinearLayout.LayoutParams(0, -2, 1f))
                card.addView(TextView(context).apply {
                    text = if (custom != null) "$value ★" else value
                    styleLabel(11.5f, if (custom != null) ConsoleTheme.accent else ConsoleTheme.inkSecondary, tabular = true)
                })
                val resetAction: () -> Unit = {
                    keyEngine.clearPlatformButton(scope, btn)
                    renderActiveTab()
                }
                cardViews.add(Triple(card, action, resetAction))
                row.addView(card, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (idx == 0) rightMargin = dp(context, 8)
                })
            }
            col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 6) })
        }

        scroll.addView(col)
        contentFrame.addView(scroll, LayoutParams(-1, -1))
        updateCardFocus()
    }

    // --- TAB 3: ESSENTIAL SHORTCUTS ---
    private fun renderShortcutsTab() {
        val cLbl = ConsoleTheme.confirmGlyphName(context)
        val bLbl = ConsoleTheme.backGlyphName(context)
        val xLbl = ConsoleTheme.optionsGlyphName(context)
        footerText.text = "$cLbl: Rebind  ·  $xLbl: Clear  ·  L1/R1 or L2/R2: Tab  ·  $bLbl: Close"
        val scroll = ScrollView(context).apply {
            isFocusable = false
            isFocusableInTouchMode = false
        }
        activeScroll = scroll
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        shortcuts.forEach { entry ->
            val current = ConsoleKeyEngine.formatTriggerList(keyEngine.globalTriggers(entry.action))
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(context, 16), dp(context, 13), dp(context, 16), dp(context, 13))
            }
            val action = {
                openCaptureModal(
                    promptTitle = entry.title,
                    scopeLabel = "Global Shortcut",
                    onBind = { trigger ->
                        keyEngine.setGlobalPrimary(entry.action, trigger)
                        renderActiveTab()
                    },
                    onReset = {
                        keyEngine.clearGlobal(entry.action)
                        renderActiveTab()
                    },
                )
            }
            card.setOnClickListener { action() }
            val textCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            textCol.addView(TextView(context).apply {
                text = entry.title
                styleBody(14f, ConsoleTheme.ink, bold = true)
            })
            textCol.addView(TextView(context).apply {
                text = entry.desc
                styleLabel(11f, ConsoleTheme.inkMuted)
                setPadding(0, dp(context, 2), 0, 0)
            })
            card.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(TextView(context).apply {
                text = current
                styleLabel(11.5f, if (current == "Unbound") ConsoleTheme.inkMuted else ConsoleTheme.accent, tabular = true)
            })
            val resetAction: () -> Unit = {
                keyEngine.clearGlobal(entry.action)
                renderActiveTab()
            }
            cardViews.add(Triple(card, action, resetAction))
            col.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 8) })
        }

        // Explicit Reset All Shortcuts row
        val resetCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
        }
        val resetAction = {
            if (!resetConfirmArmed) {
                resetConfirmArmed = true
                renderActiveTab()
            } else {
                resetConfirmArmed = false
                keyEngine.resetScope(ConsoleKeyEngine.GLOBAL_SCOPE)
                renderActiveTab()
            }
        }
        resetCard.setOnClickListener { resetAction() }
        resetCard.addView(TextView(context).apply {
            text = if (resetConfirmArmed) "Press again to confirm Reset All Shortcuts" else "Reset All Shortcuts to Default"
            styleBody(13f, ConsoleTheme.danger, bold = true)
        })
        cardViews.add(Triple(resetCard, resetAction, {}))
        col.addView(resetCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 6) })

        scroll.addView(col)
        contentFrame.addView(scroll, LayoutParams(-1, -1))
        updateCardFocus()
    }

    private fun updateCardFocus() {
        selectedIndex = selectedIndex.coerceIn(0, (cardViews.size - 1).coerceAtLeast(0))
        cardViews.forEachIndexed { idx, (view, _, _) ->
            view.background = ConsoleTheme.cardBg(context, idx == selectedIndex, 10f)
        }
        val scroll = activeScroll ?: return
        val target = cardViews.getOrNull(selectedIndex)?.first ?: return
        target.post {
            val content = scroll.getChildAt(0) ?: return@post
            var top = 0
            var node: View? = target
            while (node != null && node !== content) {
                top += node.top
                node = node.parent as? View
            }
            val bottom = top + target.height
            val sy = scroll.scrollY
            val vh = scroll.height
            if (vh <= 0) return@post
            val pad = dp(context, 14)
            if (top - pad < sy) {
                scroll.smoothScrollTo(0, (top - pad).coerceAtLeast(0))
            } else if (bottom + pad > sy + vh) {
                scroll.smoothScrollTo(0, bottom + pad - vh)
            }
        }
    }

    // --- SAFE CENTERED CAPTURE MODAL ---
    private fun openCaptureModal(
        promptTitle: String,
        scopeLabel: String,
        onBind: (KeyTrigger) -> Unit,
        onReset: () -> Unit,
    ) {
        closeCaptureModal()
        captureTarget = onBind
        captureReset = onReset
        captureArmedAt = SystemClock.uptimeMillis() + 250L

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
            text = scopeLabel.uppercase()
            styleLabel(10.5f, ConsoleTheme.accent)
        })
        box.addView(TextView(context).apply {
            text = "Press any button for"
            styleBody(13.5f, ConsoleTheme.inkSecondary)
            setPadding(0, dp(context, 8), 0, 0)
        })
        box.addView(TextView(context).apply {
            text = promptTitle
            styleTitle(19f)
            setPadding(0, dp(context, 4), 0, dp(context, 16))
        })
        val buttons = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(TextView(context).apply {
            text = "Cancel"
            styleLabel(12f, ConsoleTheme.ink)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.borderStrong, 1f)
            setPadding(dp(context, 18), dp(context, 8), dp(context, 18), dp(context, 8))
            setOnClickListener { closeCaptureModal() }
        }, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 12) })
        buttons.addView(TextView(context).apply {
            text = "Reset Default"
            styleLabel(12f, ConsoleTheme.danger)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.danger, 1f)
            setPadding(dp(context, 18), dp(context, 8), dp(context, 18), dp(context, 8))
            setOnClickListener {
                val r = captureReset
                closeCaptureModal()
                r?.invoke()
            }
        })
        box.addView(buttons)
        veil.addView(box, LayoutParams(dp(context, 380), -2, Gravity.CENTER))
        captureModal = veil
        addView(veil, LayoutParams(-1, -1))

        val r = Runnable { closeCaptureModal() }
        captureTimerRun = r
        main.postDelayed(r, 5000L)
    }

    private fun closeCaptureModal() {
        captureTimerRun?.let { main.removeCallbacks(it) }
        captureTimerRun = null
        captureTarget = null
        captureReset = null
        captureModal?.let { removeView(it) }
        captureModal = null
    }

    private fun onCaptured(cap: CapturedInput) {
        // 1. Safe Capture Modal active: ignore accidental bounces within first 250ms
        val bind = captureTarget
        if (bind != null) {
            if (!cap.pressed || SystemClock.uptimeMillis() < captureArmedAt) return
            ConsoleTheme.hapticTick(this)
            closeCaptureModal()
            bind(cap.trigger)
            controllerLine.text = "Assigned ${cap.trigger.label()}  •  key=${cap.keyCode}  scan=${cap.scanCode}"
            return
        }

        // 2. Test Buttons tab: safe sandbox (ZERO accidental exits or edits!)
        if (activeTab == Tab.TEST) {
            val tileKey = testTileKey(cap)
            if (tileKey != null) {
                testTiles[tileKey]?.apply {
                    background = if (cap.pressed) {
                        ConsoleTheme.flatBox(context, ConsoleTheme.accent, 10f, ConsoleTheme.focusRing, 1.5f)
                    } else {
                        ConsoleTheme.flatBox(context, ConsoleTheme.surfaceElevated, 10f, ConsoleTheme.border, 1f)
                    }
                    setTextColor(if (cap.pressed) ConsoleTheme.bg else ConsoleTheme.inkSecondary)
                }
            }
            if (cap.pressed) {
                val vidPid = android.view.InputDevice.getDevice(cap.deviceId)
                    ?.let { "  •  %04x:%04x".format(it.vendorId, it.productId) }
                    .orEmpty()
                val mappedTo = keyEngine.describeMapping(context, cap.trigger)
                testReadout.text = "${cap.trigger.label()}  •  key=${cap.keyCode}  scan=${cap.scanCode}  •  $mappedTo"
                recentEvents.addFirst("${cap.trigger.label()} (k=${cap.keyCode}, s=${cap.scanCode}) — ${cap.deviceName}$vidPid")
                while (recentEvents.size > 3) recentEvents.removeLast()
                testHistory.text = recentEvents.joinToString("\n")
                if (cap.keyCode == KeyEvent.KEYCODE_BUTTON_START || cap.keyCode == KeyEvent.KEYCODE_BUTTON_B) {
                    testExitKeyHeldAt = System.currentTimeMillis()
                    main.removeCallbacks(testExitRun)
                    main.postDelayed(testExitRun, 800L)
                }
            } else if (cap.keyCode == KeyEvent.KEYCODE_BUTTON_START || cap.keyCode == KeyEvent.KEYCODE_BUTTON_B) {
                testExitKeyHeldAt = 0L
                main.removeCallbacks(testExitRun)
            }
            return
        }

        // 3. Normal navigation on Console Buttons / Shortcuts tabs
        if (!cap.pressed) return
        val swap = ConsoleStore.isSwapAb(context)
        val normalized = if (swap && cap.trigger is KeyTrigger.Key) {
            when (cap.trigger.keyCode) {
                KeyEvent.KEYCODE_BUTTON_A -> KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_B, 0)
                KeyEvent.KEYCODE_BUTTON_B -> KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_A, 0)
                else -> cap.trigger
            }
        } else cap.trigger
        when (normalized) {
            KeyTrigger.Key(KeyEvent.KEYCODE_DPAD_UP, 0),
            KeyTrigger.Axis(MotionEvent.AXIS_HAT_Y, false),
            KeyTrigger.Axis(MotionEvent.AXIS_Y, false) -> {
                val step = if (activeTab == Tab.CONSOLE && selectedIndex >= 2) 2 else 1
                if (selectedIndex >= step) {
                    selectedIndex -= step
                    ConsoleTheme.hapticTick(this)
                    updateCardFocus()
                }
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_DPAD_DOWN, 0),
            KeyTrigger.Axis(MotionEvent.AXIS_HAT_Y, true),
            KeyTrigger.Axis(MotionEvent.AXIS_Y, true) -> {
                val step = if (activeTab == Tab.CONSOLE && selectedIndex >= 2) 2 else 1
                val next = if (selectedIndex + step < cardViews.size) selectedIndex + step
                else cardViews.lastIndex
                if (next > selectedIndex && next >= 0) {
                    selectedIndex = next
                    ConsoleTheme.hapticTick(this)
                    updateCardFocus()
                }
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_DPAD_LEFT, 0),
            KeyTrigger.Axis(MotionEvent.AXIS_HAT_X, false),
            KeyTrigger.Axis(MotionEvent.AXIS_X, false) -> {
                if (selectedIndex > 0) {
                    selectedIndex--
                    ConsoleTheme.hapticTick(this)
                    updateCardFocus()
                }
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_DPAD_RIGHT, 0),
            KeyTrigger.Axis(MotionEvent.AXIS_HAT_X, true),
            KeyTrigger.Axis(MotionEvent.AXIS_X, true) -> {
                if (selectedIndex < cardViews.size - 1) {
                    selectedIndex++
                    ConsoleTheme.hapticTick(this)
                    updateCardFocus()
                }
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_L1, 0) -> {
                if (activeTab == Tab.CONSOLE) {
                    scopeIdx = (scopeIdx - 1 + scopes.size) % scopes.size
                    selectedIndex = 0
                    renderActiveTab()
                } else {
                    switchTab(Tab.entries[(activeTab.ordinal - 1 + Tab.entries.size) % Tab.entries.size])
                }
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_R1, 0) -> {
                if (activeTab == Tab.CONSOLE) {
                    scopeIdx = (scopeIdx + 1) % scopes.size
                    selectedIndex = 0
                    renderActiveTab()
                } else {
                    switchTab(Tab.entries[(activeTab.ordinal + 1) % Tab.entries.size])
                }
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_A, 0),
            KeyTrigger.Key(KeyEvent.KEYCODE_ENTER, 0),
            KeyTrigger.Key(KeyEvent.KEYCODE_DPAD_CENTER, 0) -> {
                cardViews.getOrNull(selectedIndex)?.second?.invoke()
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_X, 0) -> {
                cardViews.getOrNull(selectedIndex)?.third?.invoke()
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_B, 0),
            KeyTrigger.Key(KeyEvent.KEYCODE_BACK, 0) -> {
                onClose()
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_L2, 0),
            KeyTrigger.Axis(MotionEvent.AXIS_LTRIGGER, true) -> {
                switchTab(Tab.entries[(activeTab.ordinal - 1 + Tab.entries.size) % Tab.entries.size])
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_R2, 0),
            KeyTrigger.Axis(MotionEvent.AXIS_RTRIGGER, true) -> {
                switchTab(Tab.entries[(activeTab.ordinal + 1) % Tab.entries.size])
            }
            else -> {}
        }
    }
}
