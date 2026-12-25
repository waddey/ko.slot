package fyi.slot.konkr.ui

import android.content.Context
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import fyi.slot.konkr.R
import fyi.slot.konkr.Systems
import fyi.slot.konkr.input.ConsoleKeyEngine
import fyi.slot.konkr.ui.ConsoleTheme.dp
import fyi.slot.konkr.ui.ConsoleTheme.styleBody
import fyi.slot.konkr.ui.ConsoleTheme.styleLabel
import fyi.slot.konkr.ui.ConsoleTheme.styleTitle
import java.util.Locale

/**
 * Clean 2-pane Minimal Flat Dark console settings overlay:
 * Library · Platforms Checklist · Controls & Key Mapper · Performance & UI · System.
 */
internal class ConsoleSettingsOverlay(
    context: Context,
    private val hiddenSystems: MutableSet<String>,
    private val versionName: String,
    private val onPickRomFolder: () -> Unit,
    private val onPickBiosFolder: () -> Unit,
    private val onRefreshLibrary: () -> Unit,
    private val onPickSaveFolder: () -> Unit,
    private val onPickStateFolder: () -> Unit,
    private val onTogglePlatform: (key: String, hideNow: Boolean) -> Unit,
    private val onOpenKeyMapper: () -> Unit,
    private val onClearArtCache: () -> Unit,
    private val onCheckUpdates: () -> Unit,
    private val onInstallUpdate: () -> Unit = {},
    private val onOpenRa: () -> Unit,
    private val onSwitchToClassicUi: () -> Unit,
    private val onClose: () -> Unit,
) : FrameLayout(context) {

    private enum class Cat(val label: String, val icon: Int) {
        LIBRARY("Library", R.drawable.ic_ui_folder),
        PLATFORMS("Platforms", R.drawable.ic_ui_layers),
        CONTROLS("Controls & Keys", R.drawable.ic_ui_gamepad),
        PERFORMANCE("Performance & UI", R.drawable.ic_ui_bolt),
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
    private var updateCode: Int = 0
    private var updateAvailable: String = ""

    fun setUpdateStatus(code: Int, available: String) {
        updateCode = code
        updateAvailable = available
        if (Cat.entries[activeCat] == Cat.SYSTEM) {
            rebuildRight()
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
        header.addView(ConsoleTheme.iconView(context, R.drawable.ic_ui_settings, 21, ConsoleTheme.accent))
        header.addView(TextView(context).apply {
            text = "Settings"
            styleTitle(19f)
            setPadding(dp(context, 10), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(statusNote.apply {
            styleLabel(11f, ConsoleTheme.success)
        })
        outer.addView(header, LinearLayout.LayoutParams(-1, dp(context, 34)))

        // 2-pane body
        val body = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val rail = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 12f, ConsoleTheme.border, 1f)
            setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 8))
        }
        Cat.entries.forEachIndexed { idx, cat ->
            val v = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(context, 12), dp(context, 11), dp(context, 12), dp(context, 11))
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
        body.addView(rail, LinearLayout.LayoutParams(dp(context, 210), -1).apply { rightMargin = dp(context, 16) })

        val rightPane = LinearLayout(context).apply {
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
        rightScroll.addView(rightBox)
        rightPane.addView(rightScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        body.addView(rightPane, LinearLayout.LayoutParams(0, -1, 1f))

        outer.addView(body, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(context, 10) })

        // Footer
        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(context, 8), 0, 0)
        }
        fun hint(icon: Int, label: String) {
            footer.addView(ConsoleTheme.iconView(context, icon, 18, ConsoleTheme.inkSecondary))
            footer.addView(TextView(context).apply {
                text = label
                styleLabel(11f, ConsoleTheme.inkSecondary)
                setPadding(dp(context, 5), 0, dp(context, 14), 0)
            })
        }
        hint(R.drawable.ic_btn_a, "Select / Toggle")
        hint(R.drawable.ic_btn_dpad, "Switch Pane")
        hint(R.drawable.ic_btn_b, "Close")
        outer.addView(footer, LinearLayout.LayoutParams(-1, dp(context, 28)))

        rebuildRail()
        rebuildRight()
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
        val cat = Cat.entries[activeCat]
        rightHeading.text = cat.label

        when (cat) {
            Cat.LIBRARY -> {
                rightRows.add(SettingRow("Choose ROM Folder", "Select where your games live") { onClose(); onPickRomFolder() })
                rightRows.add(SettingRow("Choose BIOS Folder", "Required for Neo Geo, Lynx, PICO-8") { onClose(); onPickBiosFolder() })
                rightRows.add(SettingRow("Refresh Library", "Re-scan your ROM folder now") { onClose(); onRefreshLibrary() })
                rightRows.add(SettingRow("Choose Save Folder", "Shared battery / SRAM folder") { onClose(); onPickSaveFolder() })
                rightRows.add(SettingRow("Choose Save State Folder", "Shared state snapshots folder") { onClose(); onPickStateFolder() })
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
                val swap = ConsoleStore.isSwapAb(context)
                val haptics = ConsoleStore.isHapticEnabled(context)
                rightRows.add(SettingRow("Live Key Detector & Mapper", "Inspect every button/trigger/scanCode & remap per console", "OPEN", ConsoleTheme.accent) {
                    onOpenKeyMapper()
                })
                rightRows.add(SettingRow("Swap Menu A / B", "Xbox-style confirmation layout", if (swap) "ON" else "OFF", if (swap) ConsoleTheme.accent else ConsoleTheme.inkMuted) {
                    ConsoleStore.setSwapAb(context, !swap)
                    note("Menu A/B swap: ${if (!swap) "ON" else "OFF"}")
                    rebuildRight()
                })
                rightRows.add(SettingRow("Navigation Haptics", "Subtle click feedback on D-pad moves", if (haptics) "ON" else "OFF", if (haptics) ConsoleTheme.success else ConsoleTheme.inkMuted) {
                    ConsoleStore.setHapticEnabled(context, !haptics)
                    note("Haptics: ${if (!haptics) "ON" else "OFF"}")
                    rebuildRight()
                })
                if (pads.isEmpty()) {
                    rightRows.add(SettingRow("Detected Controllers", "None attached", "0", ConsoleTheme.inkMuted, interactive = false))
                } else {
                    pads.forEach { p ->
                        val caps = buildList {
                            if (p.hasSticks) add("Sticks")
                            if (p.hasTriggers) add("Triggers")
                            if (p.external) add("External") else add("Built-in")
                        }.joinToString(" · ")
                        rightRows.add(SettingRow(p.name, caps, p.vidPid, ConsoleTheme.inkSecondary, interactive = false))
                    }
                }
            }
            Cat.PERFORMANCE -> {
                val (ramMb, tier) = ConsoleStore.ramSummary()
                rightRows.add(
                    SettingRow(
                        title = "Automatic Low-RAM Tier",
                        subtitle = "Detected from /proc/meminfo ($ramMb MiB total)",
                        value = ConsoleStore.tierLabel(tier),
                        valueColor = ConsoleTheme.accent,
                        interactive = false,
                    )
                )
                rightRows.add(
                    SettingRow(
                        title = "UI Mode",
                        subtitle = "Kotlin Lite uses 0 FPS idle. Switch back anytime via Settings › Interface › Modern Kotlin UI.",
                        value = "MODERN → CLASSIC",
                        valueColor = ConsoleTheme.warning,
                        action = {
                            ConsoleStore.setModernUiEnabled(context, false)
                            onSwitchToClassicUi()
                        },
                    )
                )
                rightRows.add(SettingRow("Clear Thumbnail Cache", "Frees up to 12 MB of decoded cover art", "CLEAR", ConsoleTheme.inkSecondary) {
                    onClearArtCache()
                    note("Art cache cleared")
                })
            }
            Cat.SYSTEM -> {
                val (updTitle, updSub, updVal, updColor) = when (updateCode) {
                    fyi.slot.konkr.SlotUpdater.CHECKING -> listOf("Checking for Updates…", "Contacting GitHub Releases", "WAIT", ConsoleTheme.inkSecondary)
                    fyi.slot.konkr.SlotUpdater.DOWNLOADING -> listOf("Downloading Update…", "Verifying SHA-256 checksum", "BUSY", ConsoleTheme.accent)
                    fyi.slot.konkr.SlotUpdater.READY -> listOf("Install Update v$updateAvailable", "Downloaded & verified — tap to install", "INSTALL", ConsoleTheme.success)
                    fyi.slot.konkr.SlotUpdater.AVAILABLE -> listOf("Update Available: v$updateAvailable", "Tap to download from GitHub Releases", "UPDATE", ConsoleTheme.accent)
                    fyi.slot.konkr.SlotUpdater.FAILED -> listOf("Update Check Failed", "Tap to retry GitHub Releases", "RETRY", ConsoleTheme.danger)
                    else -> listOf("Check for Updates", "Up to date (waddey/slot-for-android-lowram)", "CHECK", ConsoleTheme.accent)
                }
                rightRows.add(SettingRow(
                    title = updTitle as String,
                    subtitle = updSub as String,
                    value = updVal as String,
                    valueColor = updColor as Int,
                ) {
                    if (updateCode == fyi.slot.konkr.SlotUpdater.AVAILABLE || updateCode == fyi.slot.konkr.SlotUpdater.READY) {
                        onInstallUpdate()
                    } else {
                        onCheckUpdates()
                        note("Checking GitHub Releases…")
                    }
                })
                rightRows.add(SettingRow("RetroAchievements", "Sign in or manage achievement notices", "OPEN", ConsoleTheme.inkSecondary) {
                    onClose()
                    onOpenRa()
                })
                rightRows.add(SettingRow("Version", "slot. Lite — Modern Kotlin Edition", "v$versionName", ConsoleTheme.inkSecondary, interactive = false))
                rightRows.add(SettingRow("Credits", "Baggio94 · Brandon Kowalski · Markus", "Upstream", ConsoleTheme.inkMuted, interactive = false))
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
            })
            if (row.subtitle.isNotEmpty()) {
                textCol.addView(TextView(context).apply {
                    text = row.subtitle
                    styleLabel(11f, ConsoleTheme.inkMuted)
                    setPadding(0, dp(context, 2), 0, 0)
                })
            }
            v.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f))
            if (row.value.isNotEmpty()) {
                v.addView(TextView(context).apply {
                    text = row.value
                    styleLabel(11.5f, row.valueColor, tabular = true)
                    setPadding(dp(context, 12), 0, 0, 0)
                })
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
                    if (top < sy) rightScroll.smoothScrollTo(0, (top - dp(context, 10)).coerceAtLeast(0))
                    else if (bottom > sy + vh) rightScroll.smoothScrollTo(0, bottom - vh + dp(context, 10))
                }
            }
        }
    }

    private fun note(msg: String) {
        statusNote.text = msg
        postDelayed({ if (statusNote.text == msg) statusNote.text = "" }, 2600L)
    }

    fun handleKey(keyCode: Int): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (!focusInRight) {
                    if (activeCat > 0) {
                        activeCat--
                        selectedRow = 0
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        rebuildRail()
                        rebuildRight()
                    }
                } else if (selectedRow > 0) {
                    selectedRow--
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    updateRightFocus()
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (!focusInRight) {
                    if (activeCat < Cat.entries.size - 1) {
                        activeCat++
                        selectedRow = 0
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        rebuildRail()
                        rebuildRight()
                    }
                } else if (selectedRow < rightRows.size - 1) {
                    selectedRow++
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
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
