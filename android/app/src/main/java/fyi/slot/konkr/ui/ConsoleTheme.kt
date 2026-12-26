package fyi.slot.konkr.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.View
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
    private fun rgb(r: Int, g: Int, b: Int): Int = argb(0xFF, r, g, b)
    private fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    @Volatile var currentTheme: ThemeMode = ThemeMode.DARK
        private set
    @Volatile var currentAccentPreset: AccentPreset = AccentPreset.SKY
        private set

    // Dynamic palette tokens: Dark (default) / AMOLED Black / Light
    @Volatile var bg: Int = rgb(0x0E, 0x10, 0x14)
    @Volatile var bgOverlay: Int = argb(0xD8, 0x0B, 0x0D, 0x11)
    @Volatile var surface: Int = rgb(0x16, 0x19, 0x20)
    @Volatile var surfaceElevated: Int = rgb(0x1D, 0x22, 0x2C)
    @Volatile var surfaceHover: Int = rgb(0x23, 0x29, 0x35)
    @Volatile var border: Int = rgb(0x25, 0x2B, 0x37)
    @Volatile var borderStrong: Int = rgb(0x36, 0x3F, 0x50)
    @Volatile var focusFill: Int = rgb(0x20, 0x28, 0x36)
    @Volatile var focusRing: Int = rgb(0xE8, 0xEE, 0xF8)
    @Volatile var accent: Int = rgb(0x38, 0xBD, 0xF8)
    @Volatile var accentDim: Int = rgb(0x16, 0x2E, 0x3D)

    @Volatile var ink: Int = rgb(0xF3, 0xF5, 0xF8)
    @Volatile var cardTitleUnfocused: Int = rgb(0xD8, 0xDF, 0xEA)
    @Volatile var inkSecondary: Int = rgb(0x94, 0xA0, 0xB4)
    @Volatile var inkMuted: Int = rgb(0x62, 0x6E, 0x82)

    @Volatile var success: Int = rgb(0x34, 0xD3, 0x99)
    @Volatile var warning: Int = rgb(0xFB, 0xBF, 0x24)
    @Volatile var danger: Int = rgb(0xF8, 0x71, 0x71)

    fun syncTheme(context: Context) {
        applyTheme(ConsoleStore.themeMode(context), ConsoleStore.accentPreset(context))
    }

    fun applyTheme(mode: ThemeMode, accentPreset: AccentPreset = currentAccentPreset) {
        currentTheme = mode
        currentAccentPreset = accentPreset
        when (mode) {
            ThemeMode.DARK -> {
                bg = rgb(0x0E, 0x10, 0x14)
                bgOverlay = argb(0xD8, 0x0B, 0x0D, 0x11)
                surface = rgb(0x16, 0x19, 0x20)
                surfaceElevated = rgb(0x1D, 0x22, 0x2C)
                surfaceHover = rgb(0x23, 0x29, 0x35)
                border = rgb(0x25, 0x2B, 0x37)
                borderStrong = rgb(0x36, 0x3F, 0x50)
                focusFill = rgb(0x20, 0x28, 0x36)
                focusRing = rgb(0xE8, 0xEE, 0xF8)
                accent = rgb(0x38, 0xBD, 0xF8)
                accentDim = rgb(0x16, 0x2E, 0x3D)
                ink = rgb(0xF3, 0xF5, 0xF8)
                cardTitleUnfocused = rgb(0xD8, 0xDF, 0xEA)
                inkSecondary = rgb(0x94, 0xA0, 0xB4)
                inkMuted = rgb(0x62, 0x6E, 0x82)
                success = rgb(0x34, 0xD3, 0x99)
                warning = rgb(0xFB, 0xBF, 0x24)
                danger = rgb(0xF8, 0x71, 0x71)
            }
            ThemeMode.AMOLED -> {
                bg = rgb(0x00, 0x00, 0x00)
                bgOverlay = argb(0xE6, 0x00, 0x00, 0x00)
                surface = rgb(0x0A, 0x0C, 0x10)
                surfaceElevated = rgb(0x12, 0x16, 0x1E)
                surfaceHover = rgb(0x18, 0x1D, 0x27)
                border = rgb(0x1E, 0x24, 0x30)
                borderStrong = rgb(0x2E, 0x37, 0x48)
                focusFill = rgb(0x14, 0x1B, 0x26)
                focusRing = rgb(0xFF, 0xFF, 0xFF)
                accent = rgb(0x38, 0xBD, 0xF8)
                accentDim = rgb(0x0B, 0x22, 0x30)
                ink = rgb(0xFF, 0xFF, 0xFF)
                cardTitleUnfocused = rgb(0xDC, 0xE3, 0xEE)
                inkSecondary = rgb(0x9C, 0xA8, 0xBC)
                inkMuted = rgb(0x66, 0x73, 0x88)
                success = rgb(0x34, 0xD3, 0x99)
                warning = rgb(0xFB, 0xBF, 0x24)
                danger = rgb(0xF8, 0x71, 0x71)
            }
            ThemeMode.LIGHT -> {
                bg = rgb(0xF4, 0xF6, 0xFA)
                bgOverlay = argb(0xB8, 0x0F, 0x17, 0x2A)
                surface = rgb(0xFF, 0xFF, 0xFF)
                surfaceElevated = rgb(0xE9, 0xEE, 0xF6)
                surfaceHover = rgb(0xDF, 0xE7, 0xF2)
                border = rgb(0xD5, 0xDF, 0xEC)
                borderStrong = rgb(0xB3, 0xC2, 0xD6)
                focusFill = rgb(0xE3, 0xF0, 0xFC)
                focusRing = rgb(0x0F, 0x17, 0x2A)
                accent = rgb(0x02, 0x84, 0xC7)
                accentDim = rgb(0xE0, 0xF2, 0xFE)
                ink = rgb(0x0F, 0x17, 0x2A)
                cardTitleUnfocused = rgb(0x1E, 0x29, 0x3B)
                inkSecondary = rgb(0x47, 0x55, 0x69)
                inkMuted = rgb(0x64, 0x74, 0x8B)
                success = rgb(0x05, 0x96, 0x69)
                warning = rgb(0xD9, 0x77, 0x06)
                danger = rgb(0xDC, 0x26, 0x26)
            }
        }
        val light = mode == ThemeMode.LIGHT
        when (accentPreset) {
            AccentPreset.SKY -> Unit
            AccentPreset.EMERALD -> {
                accent = if (light) rgb(0x05, 0x96, 0x69) else rgb(0x34, 0xD3, 0x99)
                accentDim = if (light) rgb(0xD1, 0xFA, 0xE5) else rgb(0x0E, 0x2E, 0x24)
            }
            AccentPreset.VIOLET -> {
                accent = if (light) rgb(0x7C, 0x3A, 0xED) else rgb(0xA7, 0x8B, 0xFA)
                accentDim = if (light) rgb(0xED, 0xE9, 0xFE) else rgb(0x23, 0x1A, 0x3D)
            }
            AccentPreset.AMBER -> {
                accent = if (light) rgb(0xD9, 0x77, 0x06) else rgb(0xFB, 0xBF, 0x24)
                accentDim = if (light) rgb(0xFE, 0xF3, 0xC7) else rgb(0x33, 0x26, 0x0D)
            }
            AccentPreset.ROSE -> {
                accent = if (light) rgb(0xE1, 0x1D, 0x48) else rgb(0xFB, 0x71, 0x85)
                accentDim = if (light) rgb(0xFF, 0xE4, 0xE6) else rgb(0x35, 0x14, 0x1E)
            }
            AccentPreset.MONO -> {
                accent = if (light) rgb(0x0F, 0x17, 0x2A) else rgb(0xE2, 0xE8, 0xF0)
                accentDim = if (light) rgb(0xE2, 0xE8, 0xF0) else rgb(0x24, 0x2A, 0x34)
            }
        }
    }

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

    fun hapticTick(view: View) {
        if (ConsoleStore.isHapticEnabled(view.context)) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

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
    const val SECTION_COLLECTION_PREFIX = "__COL__:"

    fun platformDisplayName(key: String): String = when {
        key.startsWith(SECTION_COLLECTION_PREFIX) -> key.removePrefix(SECTION_COLLECTION_PREFIX)
        key == SECTION_RECENTS -> "Recents"
        key == SECTION_FAVORITES -> "Favorites"
        key == SECTION_ALL -> "All Games"
        key == SECTION_APPS -> "Android"
        key == Systems.GBA -> "GBA"
        key == Systems.GB -> "Game Boy"
        key == Systems.GBC -> "GB Color"
        key == Systems.NES -> "NES"
        key == Systems.SNES -> "SNES"
        key == Systems.MD -> "Mega Drive"
        key == Systems.SMS -> "Master System"
        key == Systems.GG -> "Game Gear"
        key == Systems.NGP -> "NG Pocket"
        key == Systems.WS -> "WonderSwan"
        key == Systems.LYNX -> "Lynx"
        key == Systems.POKEMINI -> "Pokémon mini"
        key == Systems.PICO8 -> "PICO-8"
        key == Systems.NEOGEO -> "Neo Geo"
        key == Systems.PCE -> "PC Engine"
        key == Systems.PSP -> "PSP (Beta)"
        else -> key
    }

    fun platformShortName(key: String): String = when {
        key.startsWith(SECTION_COLLECTION_PREFIX) -> key.removePrefix(SECTION_COLLECTION_PREFIX)
        key == SECTION_RECENTS -> "Recents"
        key == SECTION_FAVORITES -> "Favorites"
        key == SECTION_ALL -> "All"
        key == SECTION_APPS -> "Apps"
        key == Systems.MD -> "MD"
        key == Systems.SMS -> "SMS"
        key == Systems.GG -> "GG"
        key == Systems.NGP -> "NGP"
        key == Systems.WS -> "WS"
        key == Systems.POKEMINI -> "Mini"
        key == Systems.NEOGEO -> "Neo Geo"
        key == Systems.PCE -> "PCE"
        key == Systems.PSP -> "PSP"
        else -> platformDisplayName(key)
    }

    fun platformIcon(key: String): Int = when {
        key.startsWith(SECTION_COLLECTION_PREFIX) -> R.drawable.ic_ui_layers
        key == SECTION_RECENTS -> R.drawable.ic_ui_clock
        key == SECTION_FAVORITES -> R.drawable.ic_ui_star
        key == SECTION_ALL -> R.drawable.ic_ui_layers
        key == SECTION_APPS -> R.drawable.ic_ui_apps
        key == Systems.GBA -> R.drawable.ic_plat_gba
        key == Systems.GB || key == Systems.GBC -> R.drawable.ic_plat_gb
        key == Systems.NES -> R.drawable.ic_plat_nes
        key == Systems.SNES -> R.drawable.ic_plat_snes
        key == Systems.MD -> R.drawable.ic_plat_md
        key == Systems.NEOGEO -> R.drawable.ic_plat_neogeo
        key == Systems.PCE -> R.drawable.ic_plat_pce
        key == Systems.PICO8 -> R.drawable.ic_plat_pico8
        key == Systems.PSP -> R.drawable.ic_ui_gamepad
        else -> R.drawable.ic_plat_generic
    }

    fun platformAccent(key: String): Int {
        val light = currentTheme == ThemeMode.LIGHT
        return when {
            key == Systems.GBA -> if (light) Color.rgb(0x4F, 0x46, 0xE5) else Color.rgb(0x81, 0x8C, 0xF8)
            key == Systems.GB -> if (light) Color.rgb(0x4D, 0x7C, 0x0F) else Color.rgb(0xA3, 0xE6, 0x35)
            key == Systems.GBC -> if (light) Color.rgb(0xB4, 0x53, 0x09) else Color.rgb(0xFB, 0xBF, 0x24)
            key == Systems.NES -> if (light) Color.rgb(0xDC, 0x26, 0x26) else Color.rgb(0xF8, 0x71, 0x71)
            key == Systems.SNES -> if (light) Color.rgb(0x7C, 0x3A, 0xED) else Color.rgb(0xA7, 0x8B, 0xFA)
            key == Systems.MD -> if (light) Color.rgb(0x25, 0x63, 0xEB) else Color.rgb(0x60, 0xA5, 0xFA)
            key == Systems.SMS || key == Systems.GG -> if (light) Color.rgb(0x0D, 0x94, 0x88) else Color.rgb(0x2D, 0xD4, 0xBF)
            key == Systems.NEOGEO -> if (light) Color.rgb(0xEA, 0x58, 0x0C) else Color.rgb(0xFB, 0x92, 0x3C)
            key == Systems.PCE -> if (light) Color.rgb(0xDB, 0x27, 0x77) else Color.rgb(0xF4, 0x72, 0xB6)
            key == Systems.PSP -> if (light) Color.rgb(0x4F, 0x46, 0xE5) else Color.rgb(0x81, 0x8C, 0xF8)
            key == Systems.PICO8 -> if (light) Color.rgb(0xE1, 0x1D, 0x48) else Color.rgb(0xFB, 0x71, 0x85)
            key == SECTION_FAVORITES -> if (light) Color.rgb(0xD9, 0x77, 0x06) else Color.rgb(0xFB, 0xBF, 0x24)
            key == SECTION_APPS -> if (light) Color.rgb(0x05, 0x96, 0x69) else Color.rgb(0x34, 0xD3, 0x99)
            else -> accent
        }
    }
}
