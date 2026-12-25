package fyi.slot.konkr.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import fyi.slot.konkr.R
import fyi.slot.konkr.Systems

/**
 * Minimal Flat Dark design tokens, modern variable sans-serif typography,
 * and tinted SVG VectorDrawable helpers for the full Kotlin console UI.
 */
internal object ConsoleTheme {
    // Palette: SteamOS / Analogue / Switch inspired Minimal Flat Dark
    val bg: Int = Color.rgb(0x0E, 0x10, 0x14)
    val bgOverlay: Int = Color.argb(0xD8, 0x0B, 0x0D, 0x11)
    val surface: Int = Color.rgb(0x16, 0x19, 0x20)
    val surfaceElevated: Int = Color.rgb(0x1D, 0x22, 0x2C)
    val surfaceHover: Int = Color.rgb(0x23, 0x29, 0x35)
    val border: Int = Color.rgb(0x25, 0x2B, 0x37)
    val borderStrong: Int = Color.rgb(0x36, 0x3F, 0x50)
    val focusFill: Int = Color.rgb(0x20, 0x28, 0x36)
    val focusRing: Int = Color.rgb(0xE8, 0xEE, 0xF8)
    val accent: Int = Color.rgb(0x38, 0xBD, 0xF8)
    val accentDim: Int = Color.rgb(0x16, 0x2E, 0x3D)

    val ink: Int = Color.rgb(0xF3, 0xF5, 0xF8)
    val inkSecondary: Int = Color.rgb(0x94, 0xA0, 0xB4)
    val inkMuted: Int = Color.rgb(0x62, 0x6E, 0x82)

    val success: Int = Color.rgb(0x34, 0xD3, 0x99)
    val warning: Int = Color.rgb(0xFB, 0xBF, 0x24)
    val danger: Int = Color.rgb(0xF8, 0x71, 0x71)

    // Modern system variable sans-serif (zero extra font mmap RAM)
    private val tfRegular: Typeface by lazy { fontWithWeight(400) }
    private val tfMedium: Typeface by lazy { fontWithWeight(500) }
    private val tfSemiBold: Typeface by lazy { fontWithWeight(600) }
    private val tfBold: Typeface by lazy { fontWithWeight(700) }
    private val tfMono: Typeface by lazy {
        if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.MONOSPACE, 500, false)
        else Typeface.MONOSPACE
    }

    private fun fontWithWeight(weight: Int): Typeface =
        if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.SANS_SERIF, weight, false)
        else if (weight >= 600) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        else Typeface.SANS_SERIF

    fun regular(): Typeface = tfRegular
    fun medium(): Typeface = tfMedium
    fun semiBold(): Typeface = tfSemiBold
    fun bold(): Typeface = tfBold
    fun mono(): Typeface = tfMono

    @Volatile var uiScale: Float = 1.0f

    fun syncScale(context: Context) {
        uiScale = ConsoleStore.uiScaleFloat(context).coerceIn(0.8f, 1.4f)
    }

    fun ssp(baseSp: Float): Float = baseSp * uiScale

    fun TextView.styleTitle(sizeSp: Float = 18f, color: Int = ink) {
        typeface = bold()
        setTextSize(TypedValue.COMPLEX_UNIT_SP, ssp(sizeSp))
        setTextColor(color)
        letterSpacing = -0.015f
    }

    fun TextView.styleBody(sizeSp: Float = 13.5f, color: Int = ink, bold: Boolean = false) {
        typeface = if (bold) semiBold() else medium()
        setTextSize(TypedValue.COMPLEX_UNIT_SP, ssp(sizeSp))
        setTextColor(color)
        letterSpacing = 0.0f
    }

    fun TextView.styleLabel(sizeSp: Float = 11.5f, color: Int = inkSecondary, tabular: Boolean = false) {
        typeface = if (tabular) mono() else semiBold()
        setTextSize(TypedValue.COMPLEX_UNIT_SP, ssp(sizeSp))
        setTextColor(color)
        if (tabular) fontFeatureSettings = "tnum"
        letterSpacing = 0.02f
    }

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun sdp(context: Context, value: Int): Int =
        (value * uiScale * context.resources.displayMetrics.density + 0.5f).toInt().coerceAtLeast(1)

    fun dpF(context: Context, value: Float): Float =
        value * context.resources.displayMetrics.density

    enum class ButtonRole {
        CONFIRM, BACK, OPTIONS, FAVORITE, L1, R1, L2, R2, START, SELECT, DPAD
    }

    fun buttonIcon(context: Context, role: ButtonRole): Int {
        val profile = ConsoleStore.effectiveProfile(context)
        val swap = ConsoleStore.isSwapAb(context)
        val isPs = profile == ControllerProfile.PLAYSTATION
        return when (role) {
            ButtonRole.CONFIRM -> when {
                isPs && swap -> R.drawable.ic_btn_ps_circle
                isPs -> R.drawable.ic_btn_ps_cross
                swap -> R.drawable.ic_btn_b
                else -> R.drawable.ic_btn_a
            }
            ButtonRole.BACK -> when {
                isPs && swap -> R.drawable.ic_btn_ps_cross
                isPs -> R.drawable.ic_btn_ps_circle
                swap -> R.drawable.ic_btn_a
                else -> R.drawable.ic_btn_b
            }
            ButtonRole.OPTIONS -> if (isPs) R.drawable.ic_btn_ps_square else R.drawable.ic_btn_x
            ButtonRole.FAVORITE -> if (isPs) R.drawable.ic_btn_ps_triangle else R.drawable.ic_btn_y
            ButtonRole.L1 -> R.drawable.ic_btn_l1
            ButtonRole.R1 -> R.drawable.ic_btn_r1
            ButtonRole.L2 -> R.drawable.ic_btn_l2
            ButtonRole.R2 -> R.drawable.ic_btn_r2
            ButtonRole.START -> R.drawable.ic_btn_start
            ButtonRole.SELECT -> R.drawable.ic_btn_select
            ButtonRole.DPAD -> R.drawable.ic_btn_dpad
        }
    }

    fun confirmGlyphName(context: Context): String {
        val isPs = ConsoleStore.effectiveProfile(context) == ControllerProfile.PLAYSTATION
        val swap = ConsoleStore.isSwapAb(context)
        return when {
            isPs && swap -> "○"
            isPs -> "✕"
            swap -> "B"
            else -> "A"
        }
    }

    fun backGlyphName(context: Context): String {
        val isPs = ConsoleStore.effectiveProfile(context) == ControllerProfile.PLAYSTATION
        val swap = ConsoleStore.isSwapAb(context)
        return when {
            isPs && swap -> "✕"
            isPs -> "○"
            swap -> "A"
            else -> "B"
        }
    }

    fun optionsGlyphName(context: Context): String =
        if (ConsoleStore.effectiveProfile(context) == ControllerProfile.PLAYSTATION) "□" else "X"

    fun favoriteGlyphName(context: Context): String =
        if (ConsoleStore.effectiveProfile(context) == ControllerProfile.PLAYSTATION) "△" else "Y"

    fun flatBox(
        context: Context,
        fillColor: Int = surface,
        radiusDp: Float = 10f,
        strokeColor: Int = Color.TRANSPARENT,
        strokeDp: Float = 1f,
    ): GradientDrawable = GradientDrawable().apply {
        setColor(fillColor)
        cornerRadius = dpF(context, radiusDp)
        if (strokeColor != Color.TRANSPARENT && strokeDp > 0f) {
            setStroke(maxOf(1, dpF(context, strokeDp).toInt()), strokeColor)
        }
    }

    fun pillBg(
        context: Context,
        fillColor: Int,
        strokeColor: Int = Color.TRANSPARENT,
        strokeDp: Float = 1f,
    ): GradientDrawable = flatBox(context, fillColor, 999f, strokeColor, strokeDp)

    fun cardBg(context: Context, focused: Boolean, radiusDp: Float = 12f): GradientDrawable =
        flatBox(
            context = context,
            fillColor = if (focused) focusFill else surface,
            radiusDp = radiusDp,
            strokeColor = if (focused) focusRing else border,
            strokeDp = if (focused) 2f else 1f,
        )

    fun rowBg(context: Context, focused: Boolean, radiusDp: Float = 9f): GradientDrawable =
        flatBox(
            context = context,
            fillColor = if (focused) focusFill else Color.TRANSPARENT,
            radiusDp = radiusDp,
            strokeColor = if (focused) borderStrong else Color.TRANSPARENT,
            strokeDp = 1f,
        )

    fun svg(context: Context, resId: Int, color: Int = ink): Drawable? =
        ContextCompat.getDrawable(context, resId)?.mutate()?.also { it.setTint(color) }

    fun iconView(context: Context, resId: Int, sizeDp: Int, color: Int = ink): ImageView =
        ImageView(context).apply {
            setImageResource(resId)
            imageTintList = ColorStateList.valueOf(color)
            scaleType = ImageView.ScaleType.FIT_CENTER
            val px = dp(context, sizeDp)
            layoutParams = android.widget.LinearLayout.LayoutParams(px, px)
        }

    // Platform metadata
    const val SECTION_RECENTS = "__RECENTS__"
    const val SECTION_FAVORITES = "__FAVORITES__"
    const val SECTION_ALL = "__ALL__"
    const val SECTION_APPS = "__APPS__"

    fun platformDisplayName(key: String): String = when (key) {
        SECTION_RECENTS -> "Recents"
        SECTION_FAVORITES -> "Favorites"
        SECTION_ALL -> "All Games"
        SECTION_APPS -> "Android"
        Systems.GBA -> "GBA"
        Systems.GB -> "Game Boy"
        Systems.GBC -> "GB Color"
        Systems.NES -> "NES"
        Systems.SNES -> "SNES"
        Systems.MD -> "Mega Drive"
        Systems.SMS -> "Master System"
        Systems.GG -> "Game Gear"
        Systems.NGP -> "NG Pocket"
        Systems.WS -> "WonderSwan"
        Systems.LYNX -> "Lynx"
        Systems.POKEMINI -> "Pokémon mini"
        Systems.PICO8 -> "PICO-8"
        Systems.NEOGEO -> "Neo Geo"
        Systems.PCE -> "PC Engine"
        else -> key
    }

    fun platformShortName(key: String): String = when (key) {
        SECTION_RECENTS -> "Recents"
        SECTION_FAVORITES -> "Favorites"
        SECTION_ALL -> "All"
        SECTION_APPS -> "Apps"
        Systems.MD -> "MD"
        Systems.SMS -> "SMS"
        Systems.GG -> "GG"
        Systems.NGP -> "NGP"
        Systems.WS -> "WS"
        Systems.POKEMINI -> "Mini"
        Systems.NEOGEO -> "Neo Geo"
        Systems.PCE -> "PCE"
        else -> platformDisplayName(key)
    }

    fun platformIcon(key: String): Int = when (key) {
        SECTION_RECENTS -> R.drawable.ic_ui_clock
        SECTION_FAVORITES -> R.drawable.ic_ui_star
        SECTION_ALL -> R.drawable.ic_ui_layers
        SECTION_APPS -> R.drawable.ic_ui_apps
        Systems.GBA -> R.drawable.ic_plat_gba
        Systems.GB, Systems.GBC -> R.drawable.ic_plat_gb
        Systems.NES -> R.drawable.ic_plat_nes
        Systems.SNES -> R.drawable.ic_plat_snes
        Systems.MD -> R.drawable.ic_plat_md
        Systems.NEOGEO -> R.drawable.ic_plat_neogeo
        Systems.PCE -> R.drawable.ic_plat_pce
        Systems.PICO8 -> R.drawable.ic_plat_pico8
        else -> R.drawable.ic_plat_generic
    }

    fun platformAccent(key: String): Int = when (key) {
        Systems.GBA -> Color.rgb(0x81, 0x8C, 0xF8)
        Systems.GB -> Color.rgb(0xA3, 0xE6, 0x35)
        Systems.GBC -> Color.rgb(0xFB, 0xBF, 0x24)
        Systems.NES -> Color.rgb(0xF8, 0x71, 0x71)
        Systems.SNES -> Color.rgb(0xA7, 0x8B, 0xFA)
        Systems.MD -> Color.rgb(0x60, 0xA5, 0xFA)
        Systems.SMS, Systems.GG -> Color.rgb(0x2D, 0xD4, 0xBF)
        Systems.NEOGEO -> Color.rgb(0xFB, 0x92, 0x3C)
        Systems.PCE -> Color.rgb(0xF4, 0x72, 0xB6)
        Systems.PICO8 -> Color.rgb(0xFB, 0x71, 0x85)
        SECTION_FAVORITES -> Color.rgb(0xFB, 0xBF, 0x24)
        SECTION_APPS -> Color.rgb(0x34, 0xD3, 0x99)
        else -> accent
    }
}
