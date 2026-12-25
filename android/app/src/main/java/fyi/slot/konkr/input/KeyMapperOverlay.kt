package fyi.slot.konkr.input

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import fyi.slot.konkr.R
import fyi.slot.konkr.Systems
import fyi.slot.konkr.ui.ConsoleTheme
import fyi.slot.konkr.ui.ConsoleTheme.dp
import fyi.slot.konkr.ui.ConsoleTheme.styleBody
import fyi.slot.konkr.ui.ConsoleTheme.styleLabel
import fyi.slot.konkr.ui.ConsoleTheme.styleTitle

/**
 * Fullscreen Minimal Flat Dark Universal Hardware Key Detector & Mapper.
 * Lists connected controllers, detects EVERY physical keyCode/scanCode/axis/trigger
 * in real time, and lets the user bind Global UI/Hotkeys or per-console retro buttons.
 */
internal class KeyMapperOverlay(
    context: Context,
    private val keyEngine: ConsoleKeyEngine,
    initialScope: String = ConsoleKeyEngine.GLOBAL_SCOPE,
    private val onClose: () -> Unit,
) : FrameLayout(context) {

    private val scopes: List<String> = listOf(ConsoleKeyEngine.GLOBAL_SCOPE) + Systems.PLATFORMS
    private var scopeIndex = scopes.indexOf(initialScope).coerceAtLeast(0)
    private var selectedRow = 0
    private var listeningForRow: Int? = null
    private val main = Handler(Looper.getMainLooper())
    private var cancelListenRun: Runnable? = null

    private val deviceText = TextView(context)
    private val testerBadge = TextView(context)
    private val testerMeta = TextView(context)
    private val scopeStrip = LinearLayout(context)
    private val scopeScroll = HorizontalScrollView(context)
    private val listContainer = LinearLayout(context)
    private val listScroll = ScrollView(context)
    private val rowViews = ArrayList<LinearLayout>()
    private val statusText = TextView(context)

    init {
        setBackgroundColor(ConsoleTheme.bg)
        isClickable = true
        isFocusable = true

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 22), dp(context, 16), dp(context, 22), dp(context, 12))
        }
        addView(root, LayoutParams(-1, -1))

        // Header
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(ConsoleTheme.iconView(context, R.drawable.ic_ui_keyboard, 22, ConsoleTheme.accent))
        header.addView(TextView(context).apply {
            text = "Key Detector & Mapper"
            styleTitle(19f)
            setPadding(dp(context, 10), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(deviceText.apply {
            styleLabel(11f, ConsoleTheme.inkSecondary, tabular = true)
            maxLines = 1
        })
        root.addView(header, LinearLayout.LayoutParams(-1, dp(context, 34)))

        // Live hardware key detector card
        val testerCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 12f, ConsoleTheme.borderStrong, 1f)
            setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 12))
        }
        val testerLeft = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        testerLeft.addView(TextView(context).apply {
            text = "LIVE HARDWARE DETECTOR"
            styleLabel(10f, ConsoleTheme.accent)
        })
        testerMeta.apply {
            text = "Press any button, trigger, paddle, or stick to inspect its code"
            styleLabel(11.5f, ConsoleTheme.inkSecondary, tabular = true)
            setPadding(0, dp(context, 3), 0, 0)
        }
        testerLeft.addView(testerMeta)
        testerCard.addView(testerLeft, LinearLayout.LayoutParams(0, -2, 1f))

        testerBadge.apply {
            text = "READY"
            styleLabel(12f, ConsoleTheme.ink, tabular = true)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.accentDim, ConsoleTheme.accent, 1f)
            setPadding(dp(context, 14), dp(context, 7), dp(context, 14), dp(context, 7))
        }
        testerCard.addView(testerBadge)
        root.addView(testerCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 10) })

        // Scope strip (Global + Platforms)
        scopeScroll.apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = false
            scopeStrip.orientation = LinearLayout.HORIZONTAL
            scopeStrip.gravity = Gravity.CENTER_VERTICAL
            addView(scopeStrip)
        }
        root.addView(scopeScroll, LinearLayout.LayoutParams(-1, dp(context, 40)).apply { topMargin = dp(context, 10) })

        // Mapping list
        listContainer.orientation = LinearLayout.VERTICAL
        listScroll.apply {
            isVerticalScrollBarEnabled = true
            addView(listContainer)
        }
        root.addView(listScroll, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(context, 8) })

        // Footer legend
        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(context, 8), 0, 0)
        }
        fun addHint(icon: Int, label: String) {
            footer.addView(ConsoleTheme.iconView(context, icon, 18, ConsoleTheme.inkSecondary))
            footer.addView(TextView(context).apply {
                text = label
                styleLabel(11f, ConsoleTheme.inkSecondary)
                setPadding(dp(context, 5), 0, dp(context, 14), 0)
            })
        }
        addHint(R.drawable.ic_btn_a, "Rebind")
        addHint(R.drawable.ic_btn_x, "Clear")
        addHint(R.drawable.ic_btn_y, "Xbox/Reset")
        addHint(R.drawable.ic_btn_l1, "Scope")
        addHint(R.drawable.ic_btn_b, "Close")
        footer.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        footer.addView(statusText.apply { styleLabel(11f, ConsoleTheme.success) })
        root.addView(footer, LinearLayout.LayoutParams(-1, dp(context, 30)))

        refreshDevices()
        rebuildScopeStrip()
        rebuildRows()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        keyEngine.captureListener = { cap -> main.post { onCaptured(cap) } }
    }

    override fun onDetachedFromWindow() {
        keyEngine.captureListener = null
        cancelListenRun?.let { main.removeCallbacks(it) }
        super.onDetachedFromWindow()
    }

    private fun currentScope(): String = scopes[scopeIndex]

    private fun refreshDevices() {
        val pads = ConsoleKeyEngine.connectedControllers()
        deviceText.text = if (pads.isEmpty()) "No controller detected"
        else pads.joinToString("  •  ") { "${it.name} (${it.vidPid})" }
    }

    private fun rebuildScopeStrip() {
        scopeStrip.removeAllViews()
        scopes.forEachIndexed { idx, scope ->
            val selected = idx == scopeIndex
            val label = if (scope == ConsoleKeyEngine.GLOBAL_SCOPE) "Global & Hotkeys"
            else ConsoleTheme.platformShortName(scope)
            val pill = TextView(context).apply {
                text = label
                styleLabel(11.5f, if (selected) ConsoleTheme.bg else ConsoleTheme.inkSecondary)
                background = ConsoleTheme.pillBg(
                    context,
                    if (selected) ConsoleTheme.focusRing else ConsoleTheme.surface,
                    if (selected) ConsoleTheme.focusRing else ConsoleTheme.border,
                    1f,
                )
                setPadding(dp(context, 13), dp(context, 6), dp(context, 13), dp(context, 6))
                setOnClickListener {
                    scopeIndex = idx
                    selectedRow = 0
                    listeningForRow = null
                    rebuildScopeStrip()
                    rebuildRows()
                }
            }
            scopeStrip.addView(pill, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 6) })
            if (selected) {
                main.post {
                    scopeScroll.smoothScrollTo((pill.left - dp(context, 40)).coerceAtLeast(0), 0)
                }
            }
        }
    }

    private fun rowCount(): Int =
        if (currentScope() == ConsoleKeyEngine.GLOBAL_SCOPE) ConsoleAction.entries.size
        else RetroButton.entries.size

    private fun rebuildRows() {
        listContainer.removeAllViews()
        rowViews.clear()
        val scope = currentScope()
        if (scope == ConsoleKeyEngine.GLOBAL_SCOPE) {
            ConsoleAction.entries.forEachIndexed { idx, action ->
                val binding = ConsoleKeyEngine.formatTriggerList(keyEngine.globalTriggers(action))
                addRow(idx, action.title, action.category, binding)
            }
        } else {
            RetroButton.entries.forEachIndexed { idx, btn ->
                val custom = keyEngine.platformTriggerFor(scope, btn)?.let { KeyTrigger.parse(it)?.label() }
                val value = custom ?: "${KeyTrigger.Key(btn.androidCode).label()} (default)"
                addRow(idx, btn.title, scope, value, custom != null)
            }
        }
        updateFocusVisuals()
    }

    private fun addRow(index: Int, title: String, tag: String, value: String, highlightValue: Boolean = false) {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 14), dp(context, 10), dp(context, 14), dp(context, 10))
            setOnClickListener {
                selectedRow = index
                startListening(index)
            }
        }
        val titleView = TextView(context).apply {
            text = title
            styleBody(13.5f, ConsoleTheme.ink, bold = true)
        }
        row.addView(titleView, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(context).apply {
            text = tag
            styleLabel(10f, ConsoleTheme.inkMuted)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated)
            setPadding(dp(context, 8), dp(context, 3), dp(context, 8), dp(context, 3))
        }, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 12) })
        row.addView(TextView(context).apply {
            text = if (listeningForRow == index) "Press any button…" else value
            styleLabel(
                12f,
                when {
                    listeningForRow == index -> ConsoleTheme.warning
                    highlightValue -> ConsoleTheme.accent
                    value == "Unbound" -> ConsoleTheme.inkMuted
                    else -> ConsoleTheme.inkSecondary
                },
                tabular = true,
            )
            minWidth = dp(context, 120)
            gravity = Gravity.END
        })
        rowViews.add(row)
        listContainer.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 4) })
    }

    private fun updateFocusVisuals() {
        rowViews.forEachIndexed { idx, row ->
            val focused = idx == selectedRow
            row.background = if (listeningForRow == idx) {
                ConsoleTheme.flatBox(context, ConsoleTheme.accentDim, 9f, ConsoleTheme.warning, 1.5f)
            } else {
                ConsoleTheme.rowBg(context, focused)
            }
        }
        rowViews.getOrNull(selectedRow)?.let { target ->
            main.post {
                val top = target.top
                val bottom = target.bottom
                val scrollY = listScroll.scrollY
                val viewH = listScroll.height
                if (top < scrollY) listScroll.smoothScrollTo(0, (top - dp(context, 12)).coerceAtLeast(0))
                else if (bottom > scrollY + viewH) listScroll.smoothScrollTo(0, bottom - viewH + dp(context, 12))
            }
        }
    }

    private fun startListening(index: Int) {
        listeningForRow = index
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        statusText.text = "Listening… (auto-cancels in 6s)"
        statusText.setTextColor(ConsoleTheme.warning)
        cancelListenRun?.let { main.removeCallbacks(it) }
        val r = Runnable {
            if (listeningForRow == index) {
                listeningForRow = null
                statusText.text = "Cancelled"
                statusText.setTextColor(ConsoleTheme.inkMuted)
                rebuildRows()
            }
        }
        cancelListenRun = r
        main.postDelayed(r, 6000L)
        rebuildRows()
    }

    private fun onCaptured(cap: CapturedInput) {
        val stateLabel = if (cap.pressed) "DOWN" else "UP"
        testerBadge.text = "${cap.trigger.label()}  $stateLabel"
        testerBadge.setTextColor(if (cap.pressed) ConsoleTheme.bg else ConsoleTheme.ink)
        testerBadge.background = ConsoleTheme.pillBg(
            context,
            if (cap.pressed) ConsoleTheme.accent else ConsoleTheme.accentDim,
            ConsoleTheme.accent,
            1f,
        )
        testerMeta.text = "keyCode=${cap.keyCode}   scanCode=${cap.scanCode}   id=${cap.trigger.id}   device=${cap.deviceName}"

        if (!cap.pressed) return

        val listenIdx = listeningForRow
        if (listenIdx != null) {
            cancelListenRun?.let { main.removeCallbacks(it) }
            listeningForRow = null
            val scope = currentScope()
            if (scope == ConsoleKeyEngine.GLOBAL_SCOPE) {
                val action = ConsoleAction.entries[listenIdx]
                keyEngine.setGlobalPrimary(action, cap.trigger)
                statusText.text = "${action.title} → ${cap.trigger.label()}"
            } else {
                val btn = RetroButton.entries[listenIdx]
                keyEngine.setPlatformBinding(scope, btn, cap.trigger)
                statusText.text = "$scope ${btn.title} → ${cap.trigger.label()}"
            }
            statusText.setTextColor(ConsoleTheme.success)
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            rebuildRows()
            return
        }

        // Normal navigation inside KeyMapperOverlay
        when (cap.trigger) {
            KeyTrigger.Key(KeyEvent.KEYCODE_DPAD_UP, 0),
            KeyTrigger.Axis(android.view.MotionEvent.AXIS_HAT_Y, false),
            KeyTrigger.Axis(android.view.MotionEvent.AXIS_Y, false) -> {
                if (selectedRow > 0) {
                    selectedRow--
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    updateFocusVisuals()
                }
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_DPAD_DOWN, 0),
            KeyTrigger.Axis(android.view.MotionEvent.AXIS_HAT_Y, true),
            KeyTrigger.Axis(android.view.MotionEvent.AXIS_Y, true) -> {
                if (selectedRow < rowCount() - 1) {
                    selectedRow++
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    updateFocusVisuals()
                }
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_L1, 0) -> {
                scopeIndex = (scopeIndex - 1 + scopes.size) % scopes.size
                selectedRow = 0
                rebuildScopeStrip()
                rebuildRows()
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_R1, 0) -> {
                scopeIndex = (scopeIndex + 1) % scopes.size
                selectedRow = 0
                rebuildScopeStrip()
                rebuildRows()
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_A, 0),
            KeyTrigger.Key(KeyEvent.KEYCODE_ENTER, 0),
            KeyTrigger.Key(KeyEvent.KEYCODE_DPAD_CENTER, 0) -> {
                startListening(selectedRow)
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_X, 0) -> {
                val scope = currentScope()
                if (scope == ConsoleKeyEngine.GLOBAL_SCOPE) {
                    val action = ConsoleAction.entries[selectedRow]
                    keyEngine.clearGlobal(action)
                    statusText.text = "${action.title} cleared"
                } else {
                    val btn = RetroButton.entries[selectedRow]
                    keyEngine.clearPlatformButton(scope, btn)
                    statusText.text = "${btn.title} reset to default"
                }
                statusText.setTextColor(ConsoleTheme.inkSecondary)
                rebuildRows()
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_Y, 0) -> {
                val scope = currentScope()
                if (scope == ConsoleKeyEngine.GLOBAL_SCOPE || !keyEngine.platformBindings.containsKey(scope)) {
                    keyEngine.applyXboxSwapPreset(scope)
                    statusText.text = "Applied Xbox A↔B / X↔Y preset"
                } else {
                    keyEngine.resetScope(scope)
                    statusText.text = "$scope reset to defaults"
                }
                statusText.setTextColor(ConsoleTheme.accent)
                rebuildRows()
            }
            KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_B, 0),
            KeyTrigger.Key(KeyEvent.KEYCODE_BACK, 0) -> {
                onClose()
            }
            else -> {}
        }
    }
}
