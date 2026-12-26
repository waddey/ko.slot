package fyi.slot.konkr

import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import fyi.slot.konkr.ui.ConsoleTheme

/**
 * Modern Minimal Flat Dark toast pill with SVG info icon and variable sans-serif font.
 */
internal object SlotToast {
    fun makeText(context: Context, message: CharSequence, duration: Int): Toast {
        val friendly = userMessage(message.toString())
        fun dp(value: Int) = ConsoleTheme.dp(context, value)

        return try {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(8), dp(16), dp(8))
                background = ConsoleTheme.pillBg(
                    context,
                    ConsoleTheme.surfaceElevated,
                    ConsoleTheme.borderStrong,
                    1f,
                )
                elevation = 0f
            }
            row.addView(
                ConsoleTheme.iconView(context, R.drawable.ic_ui_info, 15, ConsoleTheme.accent),
                LinearLayout.LayoutParams(dp(15), dp(15)).apply { rightMargin = dp(8) },
            )
            val text = TextView(context).apply {
                this.text = friendly
                textSize = 12.5f
                includeFontPadding = false
                gravity = Gravity.CENTER_VERTICAL
                maxWidth = (context.resources.displayMetrics.widthPixels - dp(48)).coerceAtLeast(dp(100))
                typeface = ConsoleTheme.semiBold()
                setTextColor(ConsoleTheme.ink)
                maxLines = 3
                contentDescription = friendly
            }
            row.addView(text, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
            @Suppress("DEPRECATION")
            object : Toast(context.applicationContext) {
                override fun show() {
                    if (context is MainActivity && context.nativeIsPlaying()) {
                        overGame = java.lang.ref.WeakReference(this)
                        overGameAt = android.os.SystemClock.uptimeMillis()
                    }
                    super.show()
                }
            }.apply {
                this.duration = duration
                setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0,
                    (context.resources.displayMetrics.heightPixels * .085f).toInt().coerceAtLeast(dp(24)))
                view = row
            }
        } catch (_: Exception) {
            Toast.makeText(context, friendly, duration)
        }
    }

    /** The message last shown over a game, by Android. */
    @Volatile private var overGame: java.lang.ref.WeakReference<Toast>? = null
    @Volatile private var overGameAt = 0L

    /** The game closed: its message doesn't stay over the shelf. One said
     *  as it closed (a save kept, a state not written) stays. */
    fun closeGameMessage() {
        val toast = overGame?.get()
        overGame = null
        if (toast != null && android.os.SystemClock.uptimeMillis() - overGameAt >= 150L) {
            toast.cancel()
        }
    }

    internal fun userMessage(raw: String): String {
        val msg = raw.trim()
        if (msg.isEmpty()) return "Done."
        return when {
            msg.startsWith("Multiplayer:", true) && msg.length > 90 ->
                "Multiplayer failed. Check both consoles."
            msg.contains("java.lang.", true) || msg.contains("Exception:", true) ||
                msg.contains("content://", true) ->
                "Something went wrong. Check your files."
            else -> msg
        }
    }
}
