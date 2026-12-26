package fyi.slot.konkr.ui

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import fyi.slot.konkr.R
import fyi.slot.konkr.ui.ConsoleTheme.dp
import fyi.slot.konkr.ui.ConsoleTheme.styleBody
import fyi.slot.konkr.ui.ConsoleTheme.styleLabel
import fyi.slot.konkr.ui.ConsoleTheme.styleTitle

/**
 * Translucent Minimal Flat Dark overlay shown over a paused retro game.
 * Gives instant access to Resume, Key Detector & Mapper, Native Core/Screen Menu,
 * and Save & Exit back to the zero-GL Kotlin home screen.
 */
internal class InGameMenuOverlay(
    context: Context,
    gameTitle: String,
    platform: String?,
    sleepTimerLabel: String = "",
    private val onResume: () -> Unit,
    private val onRestartGame: (() -> Unit)? = null,
    private val onOpenKeyMapper: () -> Unit,
    private val onSaveAndExit: () -> Unit,
) : FrameLayout(context) {

    private data class Item(val icon: Int, val label: String, val hint: String, val danger: Boolean = false, val run: () -> Unit)

    private val items = buildList {
        add(Item(R.drawable.ic_ui_play, "Resume", "Continue game") { onResume() })
        if (onRestartGame != null) {
            add(Item(R.drawable.ic_ui_refresh, "Restart Game", "Fresh boot (keeps your save)") { onRestartGame.invoke() })
        }
        add(Item(R.drawable.ic_ui_keyboard, "Controls & Key Mapper", "Live button detection & remap") { onOpenKeyMapper() })
        add(Item(R.drawable.ic_ui_power, "Save & Exit to Home", "Return to lightweight UI", danger = true) { onSaveAndExit() })
    }
    private val rowViews = ArrayList<LinearLayout>()
    private var selected = 0

    init {
        setBackgroundColor(ConsoleTheme.bgOverlay)
        isClickable = true
        isFocusable = true

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 16f, ConsoleTheme.borderStrong, 1f)
            setPadding(dp(context, 24), dp(context, 20), dp(context, 24), dp(context, 18))
        }
        addView(card, LayoutParams(dp(context, 440), -2, Gravity.CENTER))

        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val pKey = platform ?: ""
        head.addView(ConsoleTheme.iconView(context, ConsoleTheme.platformIcon(pKey), 24, ConsoleTheme.platformAccent(pKey)))
        val titles = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 12), 0, 0, 0)
        }
        titles.addView(TextView(context).apply {
            text = if (sleepTimerLabel.isNotEmpty()) "PAUSED  ·  $sleepTimerLabel" else "PAUSED"
            styleLabel(10f, ConsoleTheme.accent)
        })
        titles.addView(TextView(context).apply {
            text = gameTitle.ifBlank { "Running Game" }
            styleTitle(17f)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        })
        head.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        if (!platform.isNullOrBlank()) {
            head.addView(TextView(context).apply {
                text = ConsoleTheme.platformShortName(platform)
                styleLabel(10.5f, ConsoleTheme.inkSecondary)
                background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.border, 1f)
                setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4))
            })
        }
        card.addView(head, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 16) })

        items.forEachIndexed { idx, item ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
                setOnClickListener {
                    selected = idx
                    item.run()
                }
            }
            val color = if (item.danger) ConsoleTheme.danger else ConsoleTheme.ink
            row.addView(ConsoleTheme.iconView(context, item.icon, 20, color))
            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(context, 12), 0, 0, 0)
            }
            col.addView(TextView(context).apply { text = item.label; styleBody(14f, color, bold = true) })
            col.addView(TextView(context).apply { text = item.hint; styleLabel(11f, ConsoleTheme.inkMuted) })
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(ConsoleTheme.iconView(context, R.drawable.ic_ui_chevron_right, 16, ConsoleTheme.inkMuted))
            rowViews.add(row)
            card.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 6) })
        }

        val hints = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(context, 10), 0, 0)
        }
        hints.addView(ConsoleTheme.iconView(context, ConsoleTheme.buttonIcon(context, ConsoleTheme.ButtonRole.CONFIRM), 16, ConsoleTheme.inkSecondary))
        hints.addView(TextView(context).apply {
            text = "Select"
            styleLabel(10.5f, ConsoleTheme.inkSecondary)
            setPadding(dp(context, 5), 0, dp(context, 14), 0)
        })
        hints.addView(ConsoleTheme.iconView(context, ConsoleTheme.buttonIcon(context, ConsoleTheme.ButtonRole.BACK), 16, ConsoleTheme.inkSecondary))
        hints.addView(TextView(context).apply {
            text = "Resume"
            styleLabel(10.5f, ConsoleTheme.inkSecondary)
            setPadding(dp(context, 5), 0, dp(context, 14), 0)
        })
        hints.addView(TextView(context).apply {
            text = "START + SELECT — Go Home"
            styleLabel(10.5f, ConsoleTheme.inkMuted)
        })
        card.addView(hints)

        updateFocus()
    }

    private fun updateFocus() {
        rowViews.forEachIndexed { idx, row ->
            row.background = ConsoleTheme.rowBg(context, idx == selected)
        }
    }

    fun handleKey(keyCode: Int): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (selected > 0) {
                    selected--
                    ConsoleTheme.hapticTick(this)
                    updateFocus()
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (selected < items.size - 1) {
                    selected++
                    ConsoleTheme.hapticTick(this)
                    updateFocus()
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                items[selected].run()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_MODE,
            KeyEvent.KEYCODE_BUTTON_START -> {
                onResume()
                return true
            }
        }
        return true
    }
}
