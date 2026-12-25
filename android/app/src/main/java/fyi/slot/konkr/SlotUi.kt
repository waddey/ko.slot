package fyi.slot.konkr

import android.content.Context
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import fyi.slot.konkr.ui.ConsoleTheme
import java.util.Locale

/**
 * One visual vocabulary for app-owned Android surfaces, taken from Slot's
 * upstream label.ttf (SIL OFL) and its charcoal / cream palette.
 * OS file/permission/IME dialogs and the original Cart Studio web editor
 * intentionally remain owned by Android / upstream Studio.
 */
internal object SlotUi {
    val background: Int = ConsoleTheme.bg
    @Volatile var menuBackground: Int = ConsoleTheme.bg
        private set
    val surface: Int = ConsoleTheme.surface
    @Volatile var selected: Int = ConsoleTheme.focusFill
        private set
    val ink: Int = ConsoleTheme.ink
    val muted: Int = ConsoleTheme.inkSecondary
    val rule: Int = ConsoleTheme.border
    val accent: Int = ConsoleTheme.accent
    val error: Int = ConsoleTheme.danger

    @Volatile var menuInk: Int = ink
        private set
    @Volatile var menuMuted: Int = muted
        private set
    @Volatile var menuRule: Int = rule
        private set
    @Volatile var menuSurface: Int = surface
        private set
    @Volatile var menuField: Int = ConsoleTheme.surfaceElevated
        private set
    @Volatile var menuInkFilter: android.graphics.ColorFilter? = null
        private set

    /** An Apps tile or the Set as Home button: Dark's own greys, else the
     * theme's bar (chosen) on its tiles. */
    fun appTile(chosen: Boolean, home: Boolean = false): Int = when {
        home -> if (chosen) ConsoleTheme.focusFill else ConsoleTheme.surfaceElevated
        else -> if (chosen) ConsoleTheme.focusFill else ConsoleTheme.surface
    }

    private fun blend(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt())

    /** Retained for compatibility with Rust palette notifications; Minimal Flat Dark stays consistent. */
    fun updateMenuPalette(@Suppress("UNUSED_PARAMETER") packed: Long, @Suppress("UNUSED_PARAMETER") darkInk: Int = -1) {
        menuBackground = ConsoleTheme.bg
        selected = ConsoleTheme.focusFill
        menuInk = ConsoleTheme.ink
        menuMuted = ConsoleTheme.inkSecondary
        menuRule = ConsoleTheme.border
        menuSurface = ConsoleTheme.surface
        menuField = ConsoleTheme.surfaceElevated
        menuInkFilter = null
    }

    @Volatile private var legendSplits: Map<String, Int>? = null

    /** Where a legend asset's word starts, in texels (export_apps_legend). */
    private fun legendSplit(context: Context, asset: String): Int? {
        val splits = legendSplits ?: runCatching {
            context.assets.open("apps_controls/legend-splits.txt").bufferedReader().use { reader ->
                reader.readLines().mapNotNull { line ->
                    val parts = line.trim().split(' ')
                    if (parts.size == 2) parts[1].toIntOrNull()?.let { parts[0] to it } else null
                }.toMap()
            }
        }.getOrDefault(emptyMap()).also { legendSplits = it }
        return splits[asset]
    }

    /** Light and Original: a legend's keycap as drawn, its word alone in the
     * menus' ink (as the native legends); unchanged in Dark and OLED. */
    fun inkedLegend(context: Context, asset: String, image: android.graphics.Bitmap): android.graphics.Bitmap {
        val filter = menuInkFilter ?: return image
        val split = (legendSplit(context, asset) ?: 0).coerceIn(0, image.width)
        val out = android.graphics.Bitmap.createBitmap(image.width, image.height,
            android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        val keycap = android.graphics.Rect(0, 0, split, image.height)
        val word = android.graphics.Rect(split, 0, image.width, image.height)
        canvas.drawBitmap(image, keycap, keycap, null)
        canvas.drawBitmap(image, word, word, android.graphics.Paint().apply { colorFilter = filter })
        return out
    }

    fun rowBackground(context: Context, focused: Boolean): GradientDrawable =
        if (focused) {
            ConsoleTheme.flatBox(context, ConsoleTheme.focusFill, 10f, ConsoleTheme.focusRing, 1.5f)
        } else {
            ConsoleTheme.flatBox(context, Color.TRANSPARENT, 10f)
        }

    fun menuHeader(context: Context, title: String): View =
        android.widget.LinearLayout(context).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            val path = when (title.uppercase(Locale.ROOT)) {
                "APPS", "RETROACHIEVEMENTS" -> "MENU"
                "ROMM", "SLOT. FOLDER", "OLD SLOT FOLDER", "BIOS FOLDER" -> "MENU › LIBRARY"
                "FILTER" -> "LIBRARY › ROMM"
                "SIGN OUT", "ACHIEVEMENTS & ACCOUNT" -> "MENU › RETROACHIEVEMENTS"
                "SAVES ALREADY IN THIS FOLDER", "STATES ALREADY IN THIS FOLDER" ->
                    "LIBRARY › SAVES & STATES"
                "SLEEP WHEN CLOSED" -> "SETTINGS › HANDHELD"
                else -> "KO.SLOT"
            }
            addView(TextView(context).apply {
                text = path
                typeface = ConsoleTheme.semiBold()
                textSize = 10.5f
                letterSpacing = 0.08f
                includeFontPadding = false
                setTextColor(ConsoleTheme.accent)
            }, android.widget.LinearLayout.LayoutParams(-1, -2))
            addView(menuHeading(context, title),
                android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 2) })
        }

    fun font(@Suppress("UNUSED_PARAMETER") context: Context): Typeface = ConsoleTheme.medium()

    fun dp(context: Context, amount: Int): Int =
        (context.resources.displayMetrics.density * amount + 0.5f).toInt()

    /** The KONKR's density, against which every other panel is matched. */
    const val KONKR_DPI = 240
    private const val KONKR_SHORT_SIDE = 640

    /** The display's short side in pixels (640 on the KONKR). */
    fun panelShortSide(context: Context): Int {
        val bounds = runCatching {
            context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        }.getOrNull()
        val metrics = context.resources.displayMetrics
        val (w, h) = bounds?.let { it.width() to it.height() }
            ?: (metrics.widthPixels to metrics.heightPixels)
        return minOf(w, h).coerceAtLeast(1)
    }

    /**
     * Android-drawn screens keep the KONKR's proportions on any panel: dp and
     * sp are rescaled so a dp covers the same share of the screen height.
     * The KONKR itself keeps its system density untouched.
     */
    fun panelDensityOverride(base: Context): Configuration? {
        val short = panelShortSide(base)
        if (short == KONKR_SHORT_SIDE) return null
        return Configuration().apply {
            densityDpi = (KONKR_DPI * short / KONKR_SHORT_SIDE.toFloat() + .5f).toInt()
                .coerceAtLeast(120)
        }
    }

    /** Panel pixels per Slot canvas pixel: the canvas is 480 high (4/3 on the KONKR). */
    fun canvasScale(context: Context): Float =
        context.resources.displayMetrics.let { minOf(it.widthPixels, it.heightPixels) } / 480f

    fun plate(context: Context, fill: Int = surface, focused: Boolean = false): GradientDrawable =
        ConsoleTheme.flatBox(
            context,
            fill,
            10f,
            if (focused) ConsoleTheme.focusRing else ConsoleTheme.border,
            if (focused) 2f else 1f,
        )

    fun label(
        context: Context, value: String, sp: Float = 13f,
        color: Int = ink, upper: Boolean = true,
    ): TextView = TextView(context).apply {
        text = value
        typeface = if (upper) ConsoleTheme.semiBold() else ConsoleTheme.medium()
        textSize = sp
        letterSpacing = if (upper) 0.03f else 0.01f
        includeFontPadding = false
        setTextColor(color)
        gravity = Gravity.CENTER_VERTICAL
    }

    /** Native menus paint quick_value_face at (32, 33), with .79
     * geometry scale and .68 alpha, on a 720×480 canvas. Keep the real
     * Rust rasterization and transparent side padding, not Android text.
     */
    /** apps_controls PNGs are drawn at 3x Slot's logical pixels. */
    const val LEGEND_DENSITY = 3f

    fun menuPixel(context: Context, px: Int): Int =
        (px * canvasScale(context) + .5f).toInt()

    /** Native Slot menu headings start at x=32; entries begin at x=37. */
    fun menuEntryInset(context: Context): Int = dp(context, 2)

    fun menuHeading(context: Context, title: String): View = TextView(context).apply {
        text = title.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
        typeface = ConsoleTheme.bold()
        textSize = 20f
        includeFontPadding = false
        setTextColor(ConsoleTheme.ink)
        gravity = Gravity.CENTER_VERTICAL
    }

    fun button(context: Context, value: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = value
            typeface = ConsoleTheme.semiBold()
            textSize = 13f
            setTextColor(ConsoleTheme.ink)
            gravity = Gravity.CENTER
            isFocusable = true
            isClickable = true
            minHeight = dp(context, 41)
            setPadding(dp(context, 14), dp(context, 8), dp(context, 14), dp(context, 8))
            background = plate(context, ConsoleTheme.surfaceElevated, false)
            setOnFocusChangeListener { view, focused ->
                view.background = plate(context, if (focused) ConsoleTheme.focusFill else ConsoleTheme.surfaceElevated, focused)
            }
            setOnClickListener { onClick() }
        }

    /** Modern SVG controller button legend matching ConsoleShellView. */
    fun hint(context: Context, key: String, action: String): android.widget.LinearLayout =
        android.widget.LinearLayout(context).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            val iconRes = when (key.uppercase(Locale.ROOT)) {
                "A" -> ConsoleTheme.buttonIcon(context, ConsoleTheme.ButtonRole.CONFIRM)
                "B" -> ConsoleTheme.buttonIcon(context, ConsoleTheme.ButtonRole.BACK)
                "X" -> ConsoleTheme.buttonIcon(context, ConsoleTheme.ButtonRole.OPTIONS)
                "Y" -> ConsoleTheme.buttonIcon(context, ConsoleTheme.ButtonRole.FAVORITE)
                "L1" -> R.drawable.ic_btn_l1
                "R1" -> R.drawable.ic_btn_r1
                "L2" -> R.drawable.ic_btn_l2
                "R2" -> R.drawable.ic_btn_r2
                "START" -> R.drawable.ic_btn_start
                "SELECT" -> R.drawable.ic_btn_select
                "SWAP", "LEFT RIGHT", "DPAD" -> R.drawable.ic_btn_dpad
                else -> 0
            }
            if (iconRes != 0) {
                addView(ConsoleTheme.iconView(context, iconRes, 18, ConsoleTheme.inkSecondary))
            } else {
                addView(TextView(context).apply {
                    text = key
                    typeface = ConsoleTheme.semiBold()
                    textSize = 10.5f
                    setTextColor(ConsoleTheme.ink)
                    background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.borderStrong, 1f)
                    setPadding(dp(context, 7), dp(context, 2), dp(context, 7), dp(context, 2))
                })
            }
            val name = TextView(context).apply {
                text = action.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
                typeface = ConsoleTheme.medium()
                textSize = 11.5f
                setTextColor(ConsoleTheme.inkSecondary)
                setPadding(dp(context, 6), 0, 0, 0)
            }
            addView(name)
        }

    /** Always render crisp SVG button legends (no legacy PNG sprites). */
    fun nativeHint(context: Context, key: String, action: String): View = hint(context, key, action)


    /** The keyboard's own confirm key (Done, Go, Next, Enter) does what the
     *  page's button does: a name typed and confirmed is saved (beta20.1). */
    fun onKeyboardDone(field: EditText, action: () -> Unit) {
        field.imeOptions = EditorInfo.IME_ACTION_DONE
        field.setOnEditorActionListener { _, actionId, event ->
            val enter = event?.keyCode == android.view.KeyEvent.KEYCODE_ENTER && event.action == android.view.KeyEvent.ACTION_DOWN
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO
                || actionId == EditorInfo.IME_ACTION_NEXT || enter) { action(); true } else false
        }
    }
    fun field(context: Context, hint: String, password: Boolean = false): EditText =
        EditText(context).apply {
            this.hint = hint
            isSingleLine = true
            inputType = if (password)
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            else
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            // Android changes a password field's font when inputType is set:
            // re-apply upstream label.ttf AFTER masking/IME flags.
            typeface = font(context)
            textSize = 15f
            setTextColor(menuInk)
            setHintTextColor(menuMuted)
            letterSpacing = .04f
            imeOptions = if (password) EditorInfo.IME_ACTION_DONE
                else EditorInfo.IME_ACTION_NEXT
            setSelectAllOnFocus(false)
            setPadding(dp(context, 13), dp(context, 10),
                dp(context, 13), dp(context, 10))
            minHeight = dp(context, 48)
            background = fieldPlate(context, false)
            setOnFocusChangeListener { view, focused ->
                view.background = fieldPlate(context, focused)
            }
        }

    /** Flat dark input box with crisp focus ring. */
    private fun fieldPlate(context: Context, focused: Boolean): GradientDrawable =
        ConsoleTheme.flatBox(
            context,
            ConsoleTheme.surfaceElevated,
            10f,
            if (focused) ConsoleTheme.focusRing else ConsoleTheme.borderStrong,
            if (focused) 2f else 1f,
        )
}
