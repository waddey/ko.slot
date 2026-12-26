package fyi.slot.konkr.ui

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import fyi.slot.konkr.R
import fyi.slot.konkr.Systems
import fyi.slot.konkr.ui.ConsoleTheme.dp
import fyi.slot.konkr.ui.ConsoleTheme.styleBody
import fyi.slot.konkr.ui.ConsoleTheme.styleLabel
import fyi.slot.konkr.ui.ConsoleTheme.styleTitle

/**
 * Clean flat dark action sheet shown when pressing X on a game card.
 * Supports Play, Play from Start, Toggle Favorite, Cycle Core, and Hide Game.
 */
internal class GameActionSheet(
    context: Context,
    private val title: String,
    private val platform: String,
    private var isFavorite: Boolean,
    private val currentCore: String?,
    private val kidSafe: Boolean = false,
    private val playtimeSubtitle: String = "",
    private val collectionCount: Int = 0,
    private val onPlay: (fresh: Boolean) -> Unit,
    private val onToggleFavorite: () -> Boolean,
    private val onManageCollections: (() -> Unit)? = null,
    private val onSelectCore: ((String) -> Unit)?,
    private val onHide: (() -> Unit)?,
    private val onClose: () -> Unit,
) : FrameLayout(context) {

    private data class ActionItem(val icon: Int, val label: String, val value: String = "", val danger: Boolean = false, val run: () -> Unit)

    private val items = ArrayList<ActionItem>()
    private val rowViews = ArrayList<LinearLayout>()
    private var selected = 0
    private val listBox = LinearLayout(context)
    private var activeCore = currentCore

    init {
        setBackgroundColor(ConsoleTheme.bgOverlay)
        isClickable = true
        setOnClickListener { onClose() }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 16f, ConsoleTheme.borderStrong, 1f)
            setPadding(dp(context, 22), dp(context, 18), dp(context, 22), dp(context, 18))
            isClickable = true
        }
        val params = LayoutParams(dp(context, 420), -2, Gravity.CENTER)
        addView(card, params)

        // Header
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(ConsoleTheme.iconView(context, ConsoleTheme.platformIcon(platform), 22, ConsoleTheme.platformAccent(platform)))
        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 12), 0, 0, 0)
        }
        textCol.addView(TextView(context).apply {
            text = title
            styleTitle(16.5f)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        })
        textCol.addView(TextView(context).apply {
            text = ConsoleTheme.platformDisplayName(platform) +
                if (playtimeSubtitle.isNotEmpty()) "  ·  $playtimeSubtitle" else ""
            styleLabel(11f, ConsoleTheme.platformAccent(platform))
            setPadding(0, dp(context, 2), 0, 0)
        })
        head.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(head, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 14) })

        listBox.orientation = LinearLayout.VERTICAL
        card.addView(listBox, LinearLayout.LayoutParams(-1, -2))

        // Footer hints
        val hints = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(context, 12), 0, 0)
        }
        hints.addView(ConsoleTheme.iconView(context, ConsoleTheme.buttonIcon(context, ConsoleTheme.ButtonRole.CONFIRM), 16, ConsoleTheme.inkSecondary))
        hints.addView(TextView(context).apply {
            text = "Select"
            styleLabel(10.5f, ConsoleTheme.inkSecondary)
            setPadding(dp(context, 5), 0, dp(context, 14), 0)
        })
        hints.addView(ConsoleTheme.iconView(context, ConsoleTheme.buttonIcon(context, ConsoleTheme.ButtonRole.BACK), 16, ConsoleTheme.inkSecondary))
        hints.addView(TextView(context).apply {
            text = "Close"
            styleLabel(10.5f, ConsoleTheme.inkSecondary)
            setPadding(dp(context, 5), 0, 0, 0)
        })
        card.addView(hints)

        rebuild()
    }

    private fun rebuild() {
        items.clear()
        rowViews.clear()
        listBox.removeAllViews()

        items.add(ActionItem(R.drawable.ic_ui_play, "Play", "Resume") {
            onClose()
            onPlay(false)
        })
        if (platform != ConsoleTheme.SECTION_APPS) {
            items.add(ActionItem(R.drawable.ic_ui_refresh, "Play from Start", "Fresh boot") {
                onClose()
                onPlay(true)
            })
        }
        items.add(ActionItem(
            if (isFavorite) R.drawable.ic_ui_star else R.drawable.ic_ui_star_outline,
            if (isFavorite) "Remove Favorite" else "Add to Favorites",
        ) {
            isFavorite = onToggleFavorite()
            rebuild()
        })
        if (onManageCollections != null) {
            items.add(ActionItem(
                R.drawable.ic_ui_layers,
                "Collections",
                if (collectionCount > 0) "$collectionCount LIST${if (collectionCount == 1) "" else "S"}" else "ADD",
            ) {
                onClose()
                onManageCollections.invoke()
            })
        }
        val cores = Systems.row(platform)?.cores?.distinct().orEmpty()
        if (!kidSafe && cores.size > 1 && onSelectCore != null) {
            val cur = activeCore ?: cores.first()
            items.add(ActionItem(R.drawable.ic_ui_sliders, "Emulator Core", cur.uppercase()) {
                val nextIdx = (cores.indexOf(cur) + 1) % cores.size
                val next = cores[nextIdx]
                activeCore = next
                onSelectCore.invoke(next)
                rebuild()
            })
        }
        if (!kidSafe && onHide != null) {
            items.add(ActionItem(R.drawable.ic_ui_close, "Hide Game", "", danger = true) {
                onClose()
                onHide.invoke()
            })
        }

        items.forEachIndexed { idx, item ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(context, 12), dp(context, 11), dp(context, 12), dp(context, 11))
                setOnClickListener {
                    selected = idx
                    item.run()
                }
            }
            val iconColor = if (item.danger) ConsoleTheme.danger else ConsoleTheme.ink
            row.addView(ConsoleTheme.iconView(context, item.icon, 19, iconColor))
            row.addView(TextView(context).apply {
                text = item.label
                styleBody(14f, iconColor, bold = true)
                setPadding(dp(context, 12), 0, 0, 0)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            if (item.value.isNotEmpty()) {
                row.addView(TextView(context).apply {
                    text = item.value
                    styleLabel(11f, ConsoleTheme.accent, tabular = true)
                })
            }
            rowViews.add(row)
            listBox.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 4) })
        }
        selected = selected.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        updateFocus()
    }

    private fun updateFocus() {
        rowViews.forEachIndexed { idx, row ->
            row.background = ConsoleTheme.rowBg(context, idx == selected)
        }
    }

    fun handleKey(keyCode: Int): Boolean {
        val swap = ConsoleStore.isSwapAb(context)
        val effective = if (swap) when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_BUTTON_B
            KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BUTTON_A
            else -> keyCode
        } else keyCode
        when (effective) {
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
                items.getOrNull(selected)?.run?.invoke()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_X -> {
                onClose()
                return true
            }
        }
        return true
    }
}
