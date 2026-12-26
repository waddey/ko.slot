package fyi.slot.konkr.ui

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import fyi.slot.konkr.MainActivity
import fyi.slot.konkr.R
import fyi.slot.konkr.RomLibrary
import fyi.slot.konkr.Systems
import fyi.slot.konkr.input.ConsoleAction
import fyi.slot.konkr.input.ConsoleKeyEngine
import fyi.slot.konkr.input.KeyMapperOverlay
import fyi.slot.konkr.ui.ConsoleTheme.dp
import fyi.slot.konkr.ui.ConsoleTheme.sdp
import fyi.slot.konkr.ui.ConsoleTheme.styleBody
import fyi.slot.konkr.ui.ConsoleTheme.styleLabel
import fyi.slot.konkr.ui.ConsoleTheme.styleTitle
import fyi.slot.konkr.ui.ConsoleTheme.ButtonRole
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Primary Minimal Flat Dark console home screen — 100% pure Kotlin Views,
 * all-SVG VectorDrawables, zero OpenGL, zero idle polling loop.
 */
internal class ConsoleShellView(
    context: Context,
    private val keyEngine: ConsoleKeyEngine,
    private val versionName: String,
    private val onLaunchRom: (entry: RomLibrary.IndexEntry, fresh: Boolean) -> Unit,
    private val onFocusRom: (uri: String) -> Unit = {},
    private val onLaunchApp: (packageName: String) -> Unit,
    private val onSelectCore: (uri: String, core: String) -> Unit,
    private val onHideGame: (uri: String) -> Unit,
    private val onConfirmHideGame: (title: String, onConfirmed: () -> Unit) -> Unit = { _, go -> go() },
    private val onRestoreHiddenGames: () -> Unit = {},
    private val onRemoveDuplicateRoms: () -> Unit = {},
    private val onThemeChangedExternal: () -> Unit = {},
    private val onTogglePlatform: (platformKey: String, hideNow: Boolean) -> Unit,
    private val onPickRomFolder: () -> Unit,
    private val onPickBiosFolder: () -> Unit,
    private val onRefreshLibrary: () -> Unit,
    private val onPickSaveFolder: () -> Unit,
    private val onPickStateFolder: () -> Unit,
    private val onCheckUpdates: () -> Unit,
    private val onInstallUpdate: () -> Unit = {},
    private val onOpenRa: () -> Unit,
    private val onShowCredits: () -> Unit = {},
    private val onExportBackup: () -> Unit = {},
    private val onImportBackup: () -> Unit = {},
    private val onFetchCovers: () -> Unit = {},
    private val onResetPlaytime: () -> Unit = {},
    private val onManageCollections: (uri: String, title: String, onDone: () -> Unit) -> Unit = { _, _, done -> done() },
    private val onCreateCollection: (onDone: () -> Unit) -> Unit = { done -> done() },
    private val onEmulationPrefsChanged: () -> Unit = {},
    private val onSleepTimerChanged: () -> Unit = {},
    private val activeSleepLabel: () -> String = { "" },
    private val onShowHardwareReport: () -> Unit = {},
) : FrameLayout(context) {

    data class DisplayItem(
        val id: String,
        val title: String,
        val platform: String,
        val isApp: Boolean,
        val rom: RomLibrary.IndexEntry? = null,
        val packageName: String? = null,
    )

    private val artCache = ConsoleArtCache(context)
    private var allRoms: List<RomLibrary.IndexEntry> = emptyList()
    private var awaitingInitialLibrary: Boolean = context
        .getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
        .getString(MainActivity.ROM_ROOT, null) != null
    private var romsByUri: Map<String, RomLibrary.IndexEntry> = emptyMap()
    private var romsByGameKey: Map<String, RomLibrary.IndexEntry> = emptyMap()
    private var androidApps: List<DisplayItem> = emptyList()
    private var favorites: LinkedHashSet<String> = ConsoleStore.loadFavorites(context.filesDir)
    private var recents: List<String> = ConsoleStore.loadRecents(context.filesDir)
    private var collections: LinkedHashMap<String, LinkedHashSet<String>> = CollectionsStore.loadAll(context.filesDir)
    private var playtime: Map<String, PlaytimeStore.Entry> = PlaytimeStore.loadAll(context.filesDir)
    private val lastPosBySection = HashMap<String, Int>()
    private val hiddenSystems: MutableSet<String> = LinkedHashSet()

    private var sections: List<String> = emptyList()
    private var activeSection = 0
    private var shownItems: List<DisplayItem> = emptyList()
    private var selectedPos = 0
    private var searchQuery = ""
    private var searchVisible = false
    private var cols: Int = 5

    // Views
    private val countPill = TextView(context)
    private val sectionTitle = TextView(context)
    private val scanBadge = TextView(context)
    private val brandMark: ImageView
    private val searchBtn: ImageView
    private val settingsBtn: ImageView
    private val searchBarIcon: ImageView
    private val searchCloseBtn: ImageView
    private val emptyIcon: ImageView
    private val wifiIcon: ImageView
    private val btIcon: ImageView
    private val battIcon = BatteryIconView(context)
    private val battText = TextView(context)
    private val clockText = TextView(context)
    private var lastBattPct: Int = -1
    private var lastBattCharging: Boolean = false
    private val stripScroll = HorizontalScrollView(context)
    private val stripRow = LinearLayout(context)
    private val searchBar = LinearLayout(context)
    private val searchInput = EditText(context)
    private val legend = LinearLayout(context)
    private val grid: GridView
    private val emptyBox = LinearLayout(context)
    private val emptyTitle = TextView(context)
    private val emptySubtitle = TextView(context)
    private val emptyBtn = TextView(context)
    private val letterHud = LinearLayout(context)
    private val letterHudChar = TextView(context)
    private val letterHudMeta = TextView(context)
    private val letterHudHide = Runnable {
        letterHud.animate().alpha(0f).setDuration(180L).withEndAction {
            letterHud.visibility = View.GONE
        }.start()
    }
    private val adapter = GridAdapter()

    // Active modal overlay (ActionSheet / Settings / KeyMapper)
    private var actionSheet: GameActionSheet? = null
    private var settingsOverlay: ConsoleSettingsOverlay? = null
    private var keyMapperOverlay: KeyMapperOverlay? = null
    private var updateStatusCode: Int = 0
    private var updateStatusText: String = ""
    private var updateProgressPct: Int = -1
    private var systemReceiverRegistered = false

    private var clockFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private var lastClock24h = true
    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            runCatching {
                if (intent.action == Intent.ACTION_BATTERY_CHANGED) updateBattery(intent)
                updateClockAndWifi()
            }
        }
    }

    private fun computeCols(): Int {
        val override = ConsoleStore.gridColsOverride(context)
        if (override in 2..6) return override
        val widthDp = context.resources.displayMetrics.widthPixels / context.resources.displayMetrics.density
        val eff = widthDp / ConsoleTheme.uiScale
        return when {
            eff >= 900f -> 5
            eff >= 620f -> 4
            eff >= 420f -> 3
            else -> 2
        }
    }

    init {
        ConsoleTheme.syncTheme(context)
        ConsoleTheme.syncScale(context)
        setBackgroundColor(ConsoleTheme.bg)
        isFocusable = true
        isFocusableInTouchMode = true
        cols = computeCols()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 18), dp(context, 12), dp(context, 18), dp(context, 8))
        }
        addView(root, LayoutParams(-1, -1))

        // --- Top Status Bar ---
        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brandMark = ConsoleTheme.iconView(context, R.drawable.ic_slot_mark, 22, ConsoleTheme.accent)
        topBar.addView(brandMark)
        sectionTitle.apply {
            text = "ko.slot"
            styleTitle(18f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(context, 9), 0, dp(context, 8), 0)
        }
        topBar.addView(sectionTitle)
        countPill.apply {
            text = "0"
            styleLabel(10.5f, ConsoleTheme.inkSecondary, tabular = true)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.surface, ConsoleTheme.border, 1f)
            setPadding(dp(context, 9), dp(context, 3), dp(context, 9), dp(context, 3))
        }
        topBar.addView(countPill)

        scanBadge.apply {
            visibility = View.GONE
            styleLabel(10.5f, ConsoleTheme.accent, tabular = true)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.accentDim, ConsoleTheme.accent, 1f)
            setPadding(dp(context, 10), dp(context, 3), dp(context, 10), dp(context, 3))
        }
        topBar.addView(scanBadge, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(context, 10) })

        topBar.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))

        // Quick Search SVG button (36dp touch target for kids & adults)
        searchBtn = ConsoleTheme.iconView(context, R.drawable.ic_ui_search, 18, ConsoleTheme.inkSecondary).apply {
            setPadding(dp(context, 9), dp(context, 9), dp(context, 9), dp(context, 9))
            setOnClickListener { toggleSearch() }
        }
        topBar.addView(searchBtn, LinearLayout.LayoutParams(dp(context, 36), dp(context, 36)).apply { rightMargin = dp(context, 4) })

        // Quick Settings SVG button (36dp touch target for kids & adults)
        settingsBtn = ConsoleTheme.iconView(context, R.drawable.ic_ui_settings, 18, ConsoleTheme.inkSecondary).apply {
            setPadding(dp(context, 9), dp(context, 9), dp(context, 9), dp(context, 9))
            setOnClickListener {
                if (ConsoleStore.isKidSafeMode(context)) {
                    fyi.slot.konkr.SlotToast.makeText(
                        context,
                        "Kid-Safe Mode: Hold START (1.5s) for Settings",
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    openSettings()
                }
            }
        }
        topBar.addView(settingsBtn, LinearLayout.LayoutParams(dp(context, 36), dp(context, 36)).apply { rightMargin = dp(context, 8) })

        wifiIcon = ConsoleTheme.iconView(context, R.drawable.ic_ui_wifi, 16, ConsoleTheme.inkSecondary)
        topBar.addView(wifiIcon, LinearLayout.LayoutParams(dp(context, 16), dp(context, 16)).apply { rightMargin = dp(context, 8) })

        btIcon = ConsoleTheme.iconView(context, R.drawable.ic_ui_bluetooth, 16, ConsoleTheme.inkSecondary)
        topBar.addView(btIcon, LinearLayout.LayoutParams(dp(context, 16), dp(context, 16)).apply { rightMargin = dp(context, 10) })

        topBar.addView(battIcon, LinearLayout.LayoutParams(dp(context, 22), dp(context, 13)).apply { rightMargin = dp(context, 5) })

        battText.apply {
            text = "--%"
            styleLabel(11f, ConsoleTheme.inkSecondary, tabular = true)
        }
        topBar.addView(battText, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 12) })
        applyStatusBarPrefs()

        clockText.apply {
            text = clockFmt.format(Date())
            styleLabel(12f, ConsoleTheme.ink, tabular = true)
        }
        topBar.addView(clockText)
        root.addView(topBar, LinearLayout.LayoutParams(-1, dp(context, 38)))

        // --- Platform Filter Strip ---
        stripScroll.apply {
            isHorizontalScrollBarEnabled = false
            stripRow.orientation = LinearLayout.HORIZONTAL
            stripRow.gravity = Gravity.CENTER_VERTICAL
            addView(stripRow)
        }
        root.addView(stripScroll, LinearLayout.LayoutParams(-1, dp(context, 40)).apply { topMargin = dp(context, 6) })

        // --- Collapsible Search Bar ---
        searchBar.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 10f, ConsoleTheme.borderStrong, 1f)
            setPadding(dp(context, 12), dp(context, 6), dp(context, 10), dp(context, 6))
        }
        searchBarIcon = ConsoleTheme.iconView(context, R.drawable.ic_ui_search, 16, ConsoleTheme.accent)
        searchBar.addView(searchBarIcon)
        searchInput.apply {
            hint = "Filter games by title…"
            setHintTextColor(ConsoleTheme.inkMuted)
            setTextColor(ConsoleTheme.ink)
            typeface = ConsoleTheme.medium()
            textSize = 13.5f
            background = null
            isSingleLine = true
            isFocusable = false
            isFocusableInTouchMode = false
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setPadding(dp(context, 10), dp(context, 2), dp(context, 10), dp(context, 2))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    searchQuery = s?.toString().orEmpty().trim()
                    selectedPos = 0
                    applyFilter()
                }
            })
            setOnEditorActionListener { _, actionId, event ->
                val isEnter = event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN
                if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE || isEnter) {
                    hideKeyboard()
                    true
                } else false
            }
        }
        searchBar.addView(searchInput, LinearLayout.LayoutParams(0, -2, 1f))
        searchCloseBtn = ConsoleTheme.iconView(context, R.drawable.ic_ui_close, 16, ConsoleTheme.inkSecondary).apply {
            setOnClickListener {
                searchInput.setText("")
                toggleSearch(false)
            }
        }
        searchBar.addView(searchCloseBtn)
        root.addView(searchBar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 6) })

        // --- Content Area (Grid + Empty State) ---
        val contentFrame = FrameLayout(context)
        grid = GridView(context).apply {
            numColumns = cols
            horizontalSpacing = dp(context, 12)
            verticalSpacing = dp(context, 12)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            selector = ColorDrawable(Color.TRANSPARENT)
            isFocusable = false
            isFocusableInTouchMode = false
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(dp(context, 2), dp(context, 8), dp(context, 2), dp(context, 14))
            adapter = this@ConsoleShellView.adapter
            setOnItemClickListener { _, _, position, _ ->
                selectedPos = position
                this@ConsoleShellView.adapter.notifyDataSetChanged()
                launchSelected(fresh = false)
            }
            setOnItemLongClickListener { _, _, position, _ ->
                selectedPos = position
                this@ConsoleShellView.adapter.notifyDataSetChanged()
                openActionSheet()
                true
            }
        }
        contentFrame.addView(grid, LayoutParams(-1, -1))

        emptyBox.apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 16f, ConsoleTheme.border, 1f)
            setPadding(dp(context, 32), dp(context, 28), dp(context, 32), dp(context, 28))
        }
        emptyIcon = ConsoleTheme.iconView(context, R.drawable.ic_ui_folder, 38, ConsoleTheme.accent)
        emptyBox.addView(emptyIcon)
        emptyTitle.apply {
            text = "No games here yet"
            styleTitle(17f)
            setPadding(0, dp(context, 12), 0, dp(context, 4))
        }
        emptyBox.addView(emptyTitle)
        emptySubtitle.apply {
            text = "Choose your ROM folder to populate your library."
            styleLabel(12f, ConsoleTheme.inkSecondary)
            gravity = Gravity.CENTER
        }
        emptyBox.addView(emptySubtitle)
        emptyBtn.apply {
            text = "Choose ROM Folder"
            styleBody(13f, ConsoleTheme.bg, bold = true)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.focusRing)
            setPadding(dp(context, 18), dp(context, 9), dp(context, 18), dp(context, 9))
            setOnClickListener { onPickRomFolder() }
        }
        emptyBox.addView(emptyBtn, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(context, 16) })
        contentFrame.addView(emptyBox, LayoutParams(dp(context, 380), -2, Gravity.CENTER))

        root.addView(contentFrame, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(context, 4) })

        // --- Bottom Dynamic SVG Legend Bar ---
        legend.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 2), dp(context, 4), dp(context, 2), 0)
        }
        rebuildLegend()
        root.addView(legend, LinearLayout.LayoutParams(-1, sdp(context, 30)))

        // Quick Letter-Jump HUD Pill (shown briefly on R2 jump)
        letterHud.apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            alpha = 0f
            isClickable = false
            isFocusable = false
            background = ConsoleTheme.flatBox(context, ConsoleTheme.bgOverlay, 20f, ConsoleTheme.accent, 1.5f)
            setPadding(dp(context, 28), dp(context, 18), dp(context, 28), dp(context, 16))
        }
        letterHudChar.apply {
            text = "A"
            styleTitle(50f, ConsoleTheme.accent)
            gravity = Gravity.CENTER
        }
        letterHudMeta.apply {
            text = "1 / 1"
            styleLabel(11f, ConsoleTheme.inkSecondary, tabular = true)
            gravity = Gravity.CENTER
        }
        letterHud.addView(letterHudChar)
        letterHud.addView(letterHudMeta)
        addView(letterHud, LayoutParams(dp(context, 118), dp(context, 118), Gravity.CENTER))

        rebuildSections()
        applyFilter()
        updateClockAndWifi()
    }

    fun rebuildLegend() {
        legend.visibility = if (ConsoleStore.showLegendBar(context)) View.VISIBLE else View.GONE
        legend.removeAllViews()
        if (legend.visibility != View.VISIBLE) return
        val iconPx = sdp(context, 17)
        fun addHint(role: ButtonRole, label: String) {
            val iv = ImageView(context).apply {
                setImageResource(ConsoleTheme.buttonIcon(context, role))
                imageTintList = android.content.res.ColorStateList.valueOf(ConsoleTheme.inkSecondary)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            legend.addView(iv, LinearLayout.LayoutParams(iconPx, iconPx))
            legend.addView(TextView(context).apply {
                text = label
                styleLabel(10.5f, ConsoleTheme.inkSecondary)
                setPadding(dp(context, 5), 0, dp(context, 14), 0)
            })
        }
        addHint(ButtonRole.CONFIRM, "Play")
        addHint(ButtonRole.OPTIONS, "Options")
        addHint(ButtonRole.FAVORITE, "Favorite")
        addHint(ButtonRole.L1, "Platform")
        addHint(ButtonRole.L2, "Search")
        addHint(ButtonRole.R2, "A–Z")
        legend.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        addHint(ButtonRole.START, "Menu")
    }

    fun onControllersChanged() {
        post {
            rebuildLegend()
            settingsOverlay?.refreshControllers()
            keyMapperOverlay?.refreshControllers()
        }
    }

    fun applyDisplayScale() {
        ConsoleTheme.syncScale(context)
        cols = computeCols()
        grid.numColumns = cols
        sectionTitle.styleTitle(18f)
        countPill.styleLabel(10.5f, ConsoleTheme.inkSecondary, tabular = true)
        scanBadge.styleLabel(10.5f, ConsoleTheme.accent, tabular = true)
        battText.styleLabel(11f, ConsoleTheme.inkSecondary, tabular = true)
        clockText.styleLabel(12f, ConsoleTheme.ink, tabular = true)
        (legend.layoutParams as? LinearLayout.LayoutParams)?.height = sdp(context, 30)
        rebuildStrip()
        rebuildLegend()
        adapter.notifyDataSetChanged()
        ensureSelectedVisible()
        requestLayout()
    }

    fun applyTheme() {
        ConsoleTheme.syncTheme(context)
        setBackgroundColor(ConsoleTheme.bg)
        val accentTint = android.content.res.ColorStateList.valueOf(ConsoleTheme.accent)
        val secTint = android.content.res.ColorStateList.valueOf(ConsoleTheme.inkSecondary)
        brandMark.imageTintList = accentTint
        sectionTitle.setTextColor(ConsoleTheme.ink)
        countPill.setTextColor(ConsoleTheme.inkSecondary)
        countPill.background = ConsoleTheme.pillBg(context, ConsoleTheme.surface, ConsoleTheme.border, 1f)
        scanBadge.setTextColor(ConsoleTheme.accent)
        scanBadge.background = ConsoleTheme.pillBg(context, ConsoleTheme.accentDim, ConsoleTheme.accent, 1f)
        searchBtn.imageTintList = secTint
        settingsBtn.imageTintList = secTint
        searchBar.background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 10f, ConsoleTheme.borderStrong, 1f)
        searchBarIcon.imageTintList = accentTint
        searchCloseBtn.imageTintList = secTint
        searchInput.setTextColor(ConsoleTheme.ink)
        searchInput.setHintTextColor(ConsoleTheme.inkMuted)
        emptyBox.background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 16f, ConsoleTheme.border, 1f)
        emptyIcon.imageTintList = accentTint
        emptyTitle.setTextColor(ConsoleTheme.ink)
        emptySubtitle.setTextColor(ConsoleTheme.inkSecondary)
        emptyBtn.setTextColor(ConsoleTheme.bg)
        emptyBtn.background = ConsoleTheme.pillBg(context, ConsoleTheme.focusRing)
        letterHud.background = ConsoleTheme.flatBox(context, ConsoleTheme.bgOverlay, 20f, ConsoleTheme.accent, 1.5f)
        letterHudChar.setTextColor(ConsoleTheme.accent)
        letterHudMeta.setTextColor(ConsoleTheme.inkSecondary)
        battIcon.refreshTheme()
        battText.setTextColor(
            when {
                lastBattCharging -> ConsoleTheme.success
                lastBattPct in 0..15 -> ConsoleTheme.danger
                lastBattPct in 16..30 -> ConsoleTheme.warning
                else -> ConsoleTheme.inkSecondary
            }
        )
        clockText.setTextColor(ConsoleTheme.ink)
        applyStatusBarPrefs()
        updateClockAndWifi()
        rebuildStrip()
        rebuildLegend()
        adapter.notifyDataSetChanged()
    }

    fun openSearchFromExternal() = toggleSearch(true)

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        resumeSystemMonitors()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(letterHudHide)
        pauseSystemMonitors()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val nextCols = computeCols()
        if (nextCols != cols) {
            cols = nextCols
            grid.numColumns = cols
            adapter.notifyDataSetChanged()
        }
    }

    fun resumeSystemMonitors() {
        if (!systemReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(Intent.ACTION_TIME_TICK)
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            }
            val sticky = runCatching { context.registerReceiver(systemReceiver, filter) }.getOrNull()
            systemReceiverRegistered = true
            if (sticky != null) updateBattery(sticky)
        }
        applyStatusBarPrefs()
        updateClockAndWifi()
    }

    fun applyStatusBarPrefs() {
        val showWifi = ConsoleStore.showWifiIcon(context)
        val showBt = ConsoleStore.showBluetoothIcon(context)
        val battMode = ConsoleStore.batteryDisplayMode(context)
        val showBattIcon = battMode == BatteryDisplayMode.BOTH || battMode == BatteryDisplayMode.ICON
        val showBattPct = battMode == BatteryDisplayMode.BOTH || battMode == BatteryDisplayMode.PERCENT

        wifiIcon.visibility = if (showWifi) View.VISIBLE else View.GONE
        btIcon.visibility = if (showBt) View.VISIBLE else View.GONE
        battIcon.visibility = if (showBattIcon) View.VISIBLE else View.GONE
        battText.visibility = if (showBattPct) View.VISIBLE else View.GONE

        (battIcon.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
            lp.rightMargin = dp(context, if (showBattPct) 5 else 12)
            battIcon.layoutParams = lp
        }
        (wifiIcon.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
            lp.rightMargin = dp(context, if (showBt) 8 else 10)
            wifiIcon.layoutParams = lp
        }
    }

    fun pauseSystemMonitors() {
        if (systemReceiverRegistered) {
            runCatching { context.unregisterReceiver(systemReceiver) }
            systemReceiverRegistered = false
        }
    }

    fun trimArtCache(clearAll: Boolean) {
        artCache.trimToMemory(clearAll)
    }

    fun isSearchFocused(): Boolean = searchVisible && searchInput.hasFocus()
    fun hasModalOpen(): Boolean = actionSheet != null || settingsOverlay != null || keyMapperOverlay != null

    fun setHiddenSystems(keys: Set<String>) {
        hiddenSystems.clear()
        keys.forEach { hiddenSystems.add(it.lowercase(Locale.ROOT)) }
        rebuildSections()
        applyFilter()
    }

    fun currentRoms(): List<RomLibrary.IndexEntry> = allRoms

    fun markInitialLibraryLoaded() {
        if (awaitingInitialLibrary) {
            awaitingInitialLibrary = false
            applyFilter()
        }
    }

    fun setGames(entries: List<RomLibrary.IndexEntry>) {
        awaitingInitialLibrary = false
        allRoms = entries.sortedBy { it.displayTitle.ifBlank { it.title }.lowercase(Locale.ROOT) }
        romsByUri = allRoms.associateBy { it.uri }
        val byKey = HashMap<String, RomLibrary.IndexEntry>(allRoms.size)
        for (e in allRoms) {
            runCatching { fyi.slot.konkr.GameKeys.name(e.uri) }.getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?.let { byKey.putIfAbsent(it, e) }
        }
        romsByGameKey = byKey
        rebuildSections()
        applyFilter()
    }

    fun loadAndroidAppsAsync() {
        Thread({
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = runCatching { pm.queryIntentActivities(intent, 0) }.getOrDefault(emptyList())
            val selfPkg = context.packageName
            val list = resolved
                .filter { it.activityInfo.packageName != selfPkg }
                .map {
                    val pkg = it.activityInfo.packageName
                    DisplayItem(
                        id = "android://$pkg",
                        title = it.loadLabel(pm).toString(),
                        platform = ConsoleTheme.SECTION_APPS,
                        isApp = true,
                        packageName = pkg,
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.title.lowercase(Locale.ROOT) }
            post {
                androidApps = list
                rebuildSections()
                if (sections.getOrNull(activeSection) == ConsoleTheme.SECTION_APPS) {
                    applyFilter()
                }
            }
        }, "slot-ui-apps").start()
    }

    fun refreshState() {
        favorites = ConsoleStore.loadFavorites(context.filesDir)
        recents = ConsoleStore.loadRecents(context.filesDir)
        collections = CollectionsStore.loadAll(context.filesDir)
        playtime = PlaytimeStore.loadAll(context.filesDir)
        rebuildSections()
        applyFilter()
    }

    fun setScanProgress(done: Int, total: Int) {
        if (done <= 0 && total <= 0) {
            scanBadge.visibility = View.GONE
            return
        }
        scanBadge.visibility = View.VISIBLE
        scanBadge.text = if (total > 0) "Scanning $done/$total" else "Found $done…"
    }

    fun setUpdateStatus(status: Int, available: String) {
        updateStatusCode = status
        updateStatusText = available
        if (status != fyi.slot.konkr.SlotUpdater.DOWNLOADING) {
            updateProgressPct = -1
            if (scanBadge.text.startsWith("Updating")) scanBadge.visibility = View.GONE
        }
        settingsOverlay?.setUpdateStatus(status, available)
        if (status == fyi.slot.konkr.SlotUpdater.DOWNLOADING) {
            settingsOverlay?.setUpdateProgress(updateProgressPct)
        }
    }

    fun setUpdateProgress(percent: Int) {
        updateProgressPct = percent
        settingsOverlay?.setUpdateProgress(percent)
        if (updateStatusCode == fyi.slot.konkr.SlotUpdater.DOWNLOADING) {
            scanBadge.visibility = View.VISIBLE
            scanBadge.text = if (percent in 0..100) "Updating $percent%" else "Updating…"
        }
    }

    fun returnHome() {
        keyMapperOverlay?.let { removeView(it) }
        keyMapperOverlay = null
        settingsOverlay?.let { removeView(it) }
        settingsOverlay = null
        actionSheet?.let { removeView(it) }
        actionSheet = null
        if (searchVisible) {
            searchInput.setText("")
            toggleSearch(false)
        } else {
            hideKeyboard()
        }
        rebuildLegend()
        requestFocus()
    }

    fun clearArtCache() {
        artCache.clear()
        adapter.notifyDataSetChanged()
        if (shownItems.isNotEmpty()) ensureSelectedVisible()
    }

    fun shutdown() {
        artCache.shutdown()
    }

    private fun rebuildSections() {
        val currentKey = sections.getOrNull(activeSection)
        val present = allRoms.map { it.platform }.toSet()
        val list = ArrayList<String>()
        if (recents.isNotEmpty()) list.add(ConsoleTheme.SECTION_RECENTS)
        if (favorites.isNotEmpty()) list.add(ConsoleTheme.SECTION_FAVORITES)
        for (colName in collections.keys) {
            list.add(ConsoleTheme.SECTION_COLLECTION_PREFIX + colName)
        }
        list.add(ConsoleTheme.SECTION_ALL)
        for (p in Systems.PLATFORMS) {
            if (p in present && p.lowercase(Locale.ROOT) !in hiddenSystems) list.add(p)
        }
        if (androidApps.isNotEmpty()) list.add(ConsoleTheme.SECTION_APPS)
        sections = list
        activeSection = currentKey?.let { list.indexOf(it) }?.takeIf { it >= 0 } ?: 0
        rebuildStrip()
    }

    private fun rebuildStrip() {
        stripRow.removeAllViews()
        sections.forEachIndexed { idx, key ->
            val selected = idx == activeSection
            val pill = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = ConsoleTheme.pillBg(
                    context,
                    if (selected) ConsoleTheme.focusRing else ConsoleTheme.surface,
                    if (selected) ConsoleTheme.focusRing else ConsoleTheme.border,
                    1f,
                )
                setPadding(dp(context, 12), dp(context, 6), dp(context, 13), dp(context, 6))
                setOnClickListener {
                    switchSection(idx)
                    haptic()
                }
            }
            val contentColor = if (selected) ConsoleTheme.bg else ConsoleTheme.inkSecondary
            pill.addView(ConsoleTheme.iconView(context, ConsoleTheme.platformIcon(key), 14, contentColor))
            pill.addView(TextView(context).apply {
                text = ConsoleTheme.platformShortName(key)
                styleLabel(11.5f, contentColor)
                setPadding(dp(context, 6), 0, 0, 0)
            })
            stripRow.addView(pill, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 6) })
            if (selected) {
                post {
                    stripScroll.smoothScrollTo((pill.left - dp(context, 48)).coerceAtLeast(0), 0)
                }
            }
        }
    }

    private fun applyFilter() {
        val sec = sections.getOrNull(activeSection) ?: ConsoleTheme.SECTION_ALL
        sectionTitle.text = if (sec == ConsoleTheme.SECTION_ALL) "ko.slot" else ConsoleTheme.platformDisplayName(sec)
        val base: List<DisplayItem> = when {
            sec == ConsoleTheme.SECTION_APPS -> androidApps
            sec == ConsoleTheme.SECTION_RECENTS -> {
                val out = ArrayList<DisplayItem>()
                for (r in recents) {
                    val found = romsByUri[r] ?: romsByGameKey[r]
                        ?: allRoms.firstOrNull {
                            it.filename.isNotEmpty() && r.endsWith(it.filename, ignoreCase = true)
                        }
                    if (found != null && found.platform.lowercase(Locale.ROOT) !in hiddenSystems) {
                        out.add(toItem(found))
                    }
                }
                out
            }
            sec == ConsoleTheme.SECTION_FAVORITES -> allRoms
                .filter { it.platform.lowercase(Locale.ROOT) !in hiddenSystems && ConsoleStore.isFavorite(favorites, it.uri) }
                .map { toItem(it) }
            sec.startsWith(ConsoleTheme.SECTION_COLLECTION_PREFIX) -> {
                val colName = sec.removePrefix(ConsoleTheme.SECTION_COLLECTION_PREFIX)
                val items = collections[colName].orEmpty()
                allRoms.filter {
                    it.platform.lowercase(Locale.ROOT) !in hiddenSystems && CollectionsStore.contains(items, it.uri)
                }.map { toItem(it) }
            }
            sec == ConsoleTheme.SECTION_ALL -> allRoms
                .filter { it.platform.lowercase(Locale.ROOT) !in hiddenSystems }
                .map { toItem(it) }
            else -> allRoms.filter { it.platform == sec }.map { toItem(it) }
        }
        val sortedBase = if (sec == ConsoleTheme.SECTION_RECENTS || sec == ConsoleTheme.SECTION_APPS) base else {
            when (ConsoleStore.sortOrder(context)) {
                SortOrder.TITLE_ASC -> base.sortedBy { it.title.lowercase(Locale.ROOT) }
                SortOrder.TITLE_DESC -> base.sortedByDescending { it.title.lowercase(Locale.ROOT) }
                SortOrder.RECENTLY_PLAYED -> base.sortedWith(
                    compareByDescending<DisplayItem> { PlaytimeStore.get(playtime, it.id)?.lastPlayedMs ?: 0L }
                        .thenBy { it.title.lowercase(Locale.ROOT) }
                )
                SortOrder.MOST_PLAYED -> base.sortedWith(
                    compareByDescending<DisplayItem> { PlaytimeStore.get(playtime, it.id)?.seconds ?: 0L }
                        .thenBy { it.title.lowercase(Locale.ROOT) }
                )
            }
        }
        val q = searchQuery.lowercase(Locale.ROOT)
        shownItems = if (q.isEmpty()) sortedBase else sortedBase.filter { it.title.lowercase(Locale.ROOT).contains(q) }
        countPill.text = shownItems.size.toString()
        selectedPos = selectedPos.coerceIn(0, (shownItems.size - 1).coerceAtLeast(0))

        if (shownItems.isEmpty()) {
            grid.visibility = View.GONE
            emptyBox.visibility = View.VISIBLE
            if (allRoms.isEmpty() && sec != ConsoleTheme.SECTION_APPS) {
                if (awaitingInitialLibrary) {
                    emptyTitle.text = "Loading library…"
                    emptySubtitle.text = "Reading your games…"
                    emptyBtn.visibility = View.GONE
                } else {
                    emptyTitle.text = "No ROM folder selected"
                    emptySubtitle.text = "Choose your games folder to get started."
                    emptyBtn.text = "Press ${ConsoleTheme.confirmGlyphName(context)} to Choose ROM Folder"
                    emptyBtn.visibility = View.VISIBLE
                }
            } else {
                emptyTitle.text = if (q.isNotEmpty()) "No matches for \"$searchQuery\"" else "Nothing here yet"
                emptySubtitle.text = if (q.isNotEmpty()) "Try clearing your search filter." else "Press L1 / R1 to switch platforms."
                emptyBtn.visibility = View.GONE
            }
        } else {
            emptyBox.visibility = View.GONE
            grid.visibility = View.VISIBLE
        }
        adapter.notifyDataSetChanged()
        if (shownItems.isNotEmpty()) ensureSelectedVisible()
    }

    private fun toItem(entry: RomLibrary.IndexEntry): DisplayItem = DisplayItem(
        id = entry.uri,
        title = entry.displayTitle.ifBlank { entry.title }.ifBlank { entry.filename },
        platform = entry.platform,
        isApp = false,
        rom = entry,
    )

    private fun updateBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        if (level >= 0) {
            val pct = (level * 100) / scale
            lastBattPct = pct
            lastBattCharging = charging
            battIcon.update(pct, charging)
            battText.text = "$pct%"
            val color = when {
                charging -> ConsoleTheme.success
                pct <= 15 -> ConsoleTheme.danger
                pct <= 30 -> ConsoleTheme.warning
                else -> ConsoleTheme.inkSecondary
            }
            battText.setTextColor(color)
        }
    }

    private fun updateClockAndWifi() {
        val want24h = ConsoleStore.isClock24h(context)
        if (want24h != lastClock24h) {
            lastClock24h = want24h
            clockFmt = SimpleDateFormat(if (want24h) "HH:mm" else "h:mm a", Locale.getDefault())
        }
        clockText.text = clockFmt.format(Date())
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val wifiConnected = cm?.activeNetwork?.let { net ->
            cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } == true
        wifiIcon.imageTintList = android.content.res.ColorStateList.valueOf(
            if (wifiConnected) ConsoleTheme.inkSecondary else ConsoleTheme.inkMuted
        )
        wifiIcon.alpha = if (wifiConnected) 1f else 0.35f

        val btOn = runCatching {
            (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter?.isEnabled == true
        }.getOrDefault(false)
        btIcon.imageTintList = android.content.res.ColorStateList.valueOf(
            if (btOn) ConsoleTheme.accent else ConsoleTheme.inkMuted
        )
        btIcon.alpha = if (btOn) 1f else 0.35f
    }

    private fun haptic() {
        ConsoleTheme.hapticTick(this)
    }

    private fun toggleSearch(force: Boolean? = null) {
        val next = force ?: !searchVisible
        searchVisible = next
        searchBar.visibility = if (next) View.VISIBLE else View.GONE
        if (next) {
            searchInput.isFocusable = true
            searchInput.isFocusableInTouchMode = true
            searchInput.requestFocus()
            searchInput.post {
                if (searchVisible && searchInput.hasFocus()) {
                    windowInsetsController?.show(WindowInsets.Type.ime())
                    (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                        ?.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
                }
            }
        } else {
            hideKeyboard()
        }
    }

    fun dismissKeyboard() = hideKeyboard()

    private fun hideKeyboard() {
        searchInput.clearFocus()
        searchInput.isFocusable = false
        searchInput.isFocusableInTouchMode = false
        windowInsetsController?.hide(WindowInsets.Type.ime())
        (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
            ?.hideSoftInputFromWindow(searchInput.windowToken ?: windowToken, 0)
        requestFocus()
    }

    private fun switchSection(targetIndex: Int) {
        if (sections.isEmpty()) return
        val clamped = ((targetIndex % sections.size) + sections.size) % sections.size
        sections.getOrNull(activeSection)?.let { curKey ->
            lastPosBySection[curKey] = selectedPos
        }
        activeSection = clamped
        selectedPos = if (ConsoleStore.rememberPlatformFocus(context)) {
            sections.getOrNull(activeSection)?.let { lastPosBySection[it] } ?: 0
        } else 0
        rebuildStrip()
        applyFilter()
    }

    private fun jumpNextLetter() {
        if (shownItems.isEmpty()) return
        val cur = shownItems.getOrNull(selectedPos)?.title?.firstOrNull()?.uppercaseChar() ?: 'A'
        val idx = shownItems.indexOfFirst { it.title.firstOrNull()?.uppercaseChar()?.let { c -> c > cur } == true }
        selectedPos = if (idx >= 0) idx else 0
        haptic()
        adapter.notifyDataSetChanged()
        ensureSelectedVisible()
        val ch = shownItems.getOrNull(selectedPos)?.title?.firstOrNull()?.uppercaseChar()?.toString() ?: "#"
        letterHudChar.text = ch
        letterHudMeta.text = "${selectedPos + 1} / ${shownItems.size}"
        removeCallbacks(letterHudHide)
        letterHud.animate().cancel()
        letterHud.visibility = View.VISIBLE
        letterHud.alpha = 1f
        postDelayed(letterHudHide, 850L)
    }

    private fun launchSelected(fresh: Boolean) {
        hideKeyboard()
        val item = shownItems.getOrNull(selectedPos) ?: run {
            if (allRoms.isEmpty()) onPickRomFolder()
            return
        }
        haptic()
        if (item.isApp) {
            item.packageName?.let { onLaunchApp(it) }
        } else {
            item.rom?.let { onLaunchRom(it, fresh) }
        }
    }

    private fun toggleSelectedFavorite() {
        val item = shownItems.getOrNull(selectedPos) ?: return
        if (item.isApp) return
        val added = ConsoleStore.toggleFavorite(context.filesDir, item.id)
        favorites = ConsoleStore.loadFavorites(context.filesDir)
        haptic()
        rebuildSections()
        applyFilter()
        // Keep selection stable if not on Favorites tab
        if (added && sections.getOrNull(activeSection) == ConsoleTheme.SECTION_FAVORITES) {
            adapter.notifyDataSetChanged()
        }
    }

    private fun openActionSheet() {
        hideKeyboard()
        val item = shownItems.getOrNull(selectedPos) ?: return
        if (actionSheet != null) return
        val ptEntry = if (item.isApp) null else PlaytimeStore.get(playtime, item.id)
        val ptMode = ConsoleStore.playtimeBadgeMode(context)
        val ptText = if (ptEntry != null && ptMode != PlaytimeBadgeMode.OFF) {
            val dur = PlaytimeStore.formatDuration(ptEntry.seconds)
            val ago = PlaytimeStore.formatLastPlayed(ptEntry.lastPlayedMs)
            listOf(dur, ago).filter { it.isNotEmpty() }.joinToString(" · ")
        } else ""
        val colCount = if (item.isApp) 0 else CollectionsStore.collectionsForGame(collections, item.id).size
        val sheet = GameActionSheet(
            context = context,
            title = item.title,
            platform = item.platform,
            isFavorite = ConsoleStore.isFavorite(favorites, item.id),
            currentCore = ConsoleStore.selectedCoreFor(context.filesDir, item.id)
                ?: Systems.row(item.platform)?.cores?.firstOrNull(),
            kidSafe = ConsoleStore.isKidSafeMode(context),
            playtimeSubtitle = ptText,
            collectionCount = colCount,
            onPlay = { fresh -> launchSelected(fresh) },
            onToggleFavorite = {
                val added = ConsoleStore.toggleFavorite(context.filesDir, item.id)
                favorites = ConsoleStore.loadFavorites(context.filesDir)
                rebuildSections()
                applyFilter()
                added
            },
            onManageCollections = if (item.isApp) null else {
                {
                    onManageCollections(item.id, item.title) {
                        collections = CollectionsStore.loadAll(context.filesDir)
                        rebuildSections()
                        applyFilter()
                    }
                }
            },
            onSelectCore = if (item.isApp) null else { core -> onSelectCore(item.id, core) },
            onHide = if (item.isApp) null else {
                {
                    onConfirmHideGame(item.title) {
                        onHideGame(item.id)
                        allRoms = allRoms.filterNot { it.uri == item.id }
                        romsByUri = allRoms.associateBy { it.uri }
                        applyFilter()
                    }
                }
            },
            onClose = {
                actionSheet?.let { removeView(it) }
                actionSheet = null
            },
        )
        actionSheet = sheet
        addView(sheet, LayoutParams(-1, -1))
    }

    fun openSettings() {
        hideKeyboard()
        if (settingsOverlay != null) return
        val overlay = ConsoleSettingsOverlay(
            context = context,
            keyEngine = keyEngine,
            hiddenSystems = hiddenSystems,
            versionName = versionName,
            onPickRomFolder = onPickRomFolder,
            onPickBiosFolder = onPickBiosFolder,
            onRefreshLibrary = onRefreshLibrary,
            onRestoreHiddenGames = onRestoreHiddenGames,
            onRemoveDuplicateRoms = onRemoveDuplicateRoms,
            onPickSaveFolder = onPickSaveFolder,
            onPickStateFolder = onPickStateFolder,
            onTogglePlatform = { key, hideNow ->
                onTogglePlatform(key, hideNow)
                rebuildSections()
                applyFilter()
            },
            onOpenKeyMapper = { openKeyMapper() },
            onDisplayScaleChanged = { applyDisplayScale() },
            onThemeChanged = {
                applyTheme()
                onThemeChangedExternal()
            },
            onUiPrefsChanged = {
                cols = computeCols()
                grid.numColumns = cols
                rebuildLegend()
                applyStatusBarPrefs()
                updateClockAndWifi()
                applyFilter()
                onEmulationPrefsChanged()
            },
            onClearArtCache = { clearArtCache() },
            onCheckUpdates = onCheckUpdates,
            onInstallUpdate = onInstallUpdate,
            onOpenRa = onOpenRa,
            onShowCredits = onShowCredits,
            onExportBackup = onExportBackup,
            onImportBackup = onImportBackup,
            onFetchCovers = onFetchCovers,
            onResetPlaytime = {
                onResetPlaytime()
                playtime = emptyMap()
                applyFilter()
            },
            onCreateCollection = {
                onCreateCollection {
                    collections = CollectionsStore.loadAll(context.filesDir)
                    rebuildSections()
                    applyFilter()
                }
            },
            onEmulationPrefsChanged = onEmulationPrefsChanged,
            onSleepTimerChanged = onSleepTimerChanged,
            activeSleepLabel = activeSleepLabel,
            onShowHardwareReport = onShowHardwareReport,
            onClose = {
                settingsOverlay?.let { removeView(it) }
                settingsOverlay = null
                rebuildLegend()
                adapter.notifyDataSetChanged()
            },
        )
        overlay.setUpdateStatus(updateStatusCode, updateStatusText)
        if (updateStatusCode == fyi.slot.konkr.SlotUpdater.DOWNLOADING) {
            overlay.setUpdateProgress(updateProgressPct)
        }
        settingsOverlay = overlay
        addView(overlay, LayoutParams(-1, -1))
    }

    fun openKeyMapper(initialScope: String = ConsoleKeyEngine.GLOBAL_SCOPE) {
        hideKeyboard()
        if (keyMapperOverlay != null) return
        val overlay = KeyMapperOverlay(
            context = context,
            keyEngine = keyEngine,
            initialScope = initialScope,
            onClose = {
                keyMapperOverlay?.let { removeView(it) }
                keyMapperOverlay = null
            },
        )
        keyMapperOverlay = overlay
        addView(overlay, LayoutParams(-1, -1))
    }

    /** Handle hardware/remapped directional and action inputs while browsing. */
    fun handleKeyCode(keyCode: Int): Boolean {
        if (keyMapperOverlay != null) return true // captured via keyEngine.captureListener
        settingsOverlay?.let { return it.handleKey(keyCode) }
        actionSheet?.let { return it.handleKey(keyCode) }

        if (isSearchFocused()) {
            if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_BUTTON_B) {
                toggleSearch(false)
                return true
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_DPAD_UP ||
                keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_BUTTON_A
            ) {
                hideKeyboard()
                selectedPos = selectedPos.coerceIn(0, (shownItems.size - 1).coerceAtLeast(0))
                adapter.notifyDataSetChanged()
                ensureSelectedVisible()
                return true
            }
            if (keyCode == KeyEvent.KEYCODE_BUTTON_L1 || keyCode == KeyEvent.KEYCODE_BUTTON_R1) {
                hideKeyboard()
                if (sections.isNotEmpty()) {
                    val delta = if (keyCode == KeyEvent.KEYCODE_BUTTON_R1) 1 else -1
                    switchSection(activeSection + delta)
                    haptic()
                }
                return true
            }
            if (keyCode == KeyEvent.KEYCODE_BUTTON_START) {
                hideKeyboard()
                openSettings()
                return true
            }
            return false
        }

        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> moveSelection(-1, 0)
            KeyEvent.KEYCODE_DPAD_RIGHT -> moveSelection(1, 0)
            KeyEvent.KEYCODE_DPAD_UP -> moveSelection(0, -1)
            KeyEvent.KEYCODE_DPAD_DOWN -> moveSelection(0, 1)
            KeyEvent.KEYCODE_BUTTON_SELECT -> toggleSearch()
            else -> return false
        }
        return true
    }

    fun handleAction(action: ConsoleAction): Boolean {
        if (keyMapperOverlay != null) return true
        settingsOverlay?.let {
            val code = when (action) {
                ConsoleAction.CONFIRM -> KeyEvent.KEYCODE_BUTTON_A
                ConsoleAction.BACK -> KeyEvent.KEYCODE_BUTTON_B
                ConsoleAction.PREV_PLATFORM -> KeyEvent.KEYCODE_BUTTON_L1
                ConsoleAction.NEXT_PLATFORM -> KeyEvent.KEYCODE_BUTTON_R1
                ConsoleAction.MENU -> KeyEvent.KEYCODE_BUTTON_START
                else -> return false
            }
            return it.handleKey(code)
        }
        actionSheet?.let {
            val code = when (action) {
                ConsoleAction.CONFIRM -> KeyEvent.KEYCODE_BUTTON_A
                ConsoleAction.BACK, ConsoleAction.OPTIONS -> KeyEvent.KEYCODE_BUTTON_B
                else -> return false
            }
            return it.handleKey(code)
        }
        when (action) {
            ConsoleAction.CONFIRM -> launchSelected(fresh = false)
            ConsoleAction.BACK -> if (searchVisible) toggleSearch(false) else return false
            ConsoleAction.OPTIONS -> openActionSheet()
            ConsoleAction.FAVORITE -> toggleSelectedFavorite()
            ConsoleAction.PREV_PLATFORM -> if (sections.isNotEmpty()) {
                hideKeyboard()
                switchSection(activeSection - 1)
                haptic()
            }
            ConsoleAction.NEXT_PLATFORM -> if (sections.isNotEmpty()) {
                hideKeyboard()
                switchSection(activeSection + 1)
                haptic()
            }
            ConsoleAction.SEARCH -> toggleSearch()
            ConsoleAction.LETTER_JUMP -> jumpNextLetter()
            ConsoleAction.MENU -> openSettings()
            else -> return false
        }
        return true
    }

    private fun moveSelection(dx: Int, dy: Int) {
        if (shownItems.isEmpty()) return
        val raw = selectedPos + dx + dy * cols
        val next = when {
            dy > 0 && selectedPos + cols >= shownItems.size && selectedPos < shownItems.lastIndex ->
                shownItems.lastIndex
            else -> raw.coerceIn(0, shownItems.lastIndex)
        }
        if (next != selectedPos) {
            selectedPos = next
            haptic()
            adapter.notifyDataSetChanged()
            ensureSelectedVisible()
            shownItems.getOrNull(selectedPos)?.takeIf { !it.isApp }?.let { onFocusRom(it.id) }
        }
    }

    private fun ensureSelectedVisible() {
        val target = selectedPos
        if (shownItems.isEmpty() || target < 0 || target >= shownItems.size) return
        grid.post {
            if (!isAttachedToWindow || shownItems.isEmpty() || grid.height <= 0) return@post
            val first = grid.firstVisiblePosition
            val last = grid.lastVisiblePosition
            val padTop = grid.paddingTop + dp(context, 10)
            val padBottom = grid.height - grid.paddingBottom - dp(context, 14)

            if (target < first || target > last) {
                grid.setSelection(target)
                grid.post {
                    val f2 = grid.firstVisiblePosition
                    val child2 = grid.getChildAt(target - f2) ?: return@post
                    when {
                        child2.bottom > padBottom ->
                            grid.smoothScrollBy(child2.bottom - padBottom, 110)
                        child2.top < padTop ->
                            grid.smoothScrollBy(child2.top - padTop, 110)
                    }
                }
                return@post
            }
            val child = grid.getChildAt(target - first) ?: return@post
            when {
                child.bottom > padBottom ->
                    grid.smoothScrollBy(child.bottom - padBottom, 110)
                child.top < padTop ->
                    grid.smoothScrollBy(child.top - padTop, 110)
            }
        }
    }

    private inner class GridAdapter : BaseAdapter() {
        override fun getCount(): Int = shownItems.size
        override fun getItem(position: Int): DisplayItem = shownItems[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val holder: CardHolder
            val card: LinearLayout
            if (convertView == null) {
                card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 9))
                }
                val thumbFrame = FrameLayout(context)
                val art = CoverStageView(context)
                thumbFrame.addView(art, LayoutParams(-1, -1))
                val favStar = ConsoleTheme.iconView(context, R.drawable.ic_ui_star, 14, ConsoleTheme.warning).apply {
                    background = ConsoleTheme.pillBg(context, 0xA80E1014.toInt())
                    setPadding(dp(context, 4), dp(context, 4), dp(context, 4), dp(context, 4))
                }
                thumbFrame.addView(favStar, LayoutParams(dp(context, 22), dp(context, 22), Gravity.TOP or Gravity.END).apply {
                    topMargin = dp(context, 6)
                    rightMargin = dp(context, 6)
                })
                val ptBadge = TextView(context).apply {
                    visibility = View.GONE
                    styleLabel(9.5f, Color.WHITE, tabular = true)
                    background = ConsoleTheme.pillBg(context, 0xB80E1014.toInt())
                    setPadding(dp(context, 6), dp(context, 2), dp(context, 6), dp(context, 2))
                }
                thumbFrame.addView(ptBadge, LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply {
                    bottomMargin = dp(context, 6)
                    leftMargin = dp(context, 6)
                })
                card.addView(thumbFrame, LinearLayout.LayoutParams(-1, sdp(context, 126)))

                val title = TextView(context).apply {
                    styleBody(12.5f, ConsoleTheme.ink, bold = true)
                    maxLines = 2
                    minLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(dp(context, 2), dp(context, 7), dp(context, 2), 0)
                }
                card.addView(title)

                val tag = TextView(context).apply {
                    styleLabel(10f, ConsoleTheme.inkMuted)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(dp(context, 2), dp(context, 2), dp(context, 2), 0)
                }
                card.addView(tag)

                holder = CardHolder(thumbFrame, art, favStar, ptBadge, title, tag)
                card.tag = holder
            } else {
                card = convertView as LinearLayout
                holder = card.tag as CardHolder
            }

            val item = shownItems.getOrNull(position) ?: return card
            val focused = position == selectedPos && !hasModalOpen()
            val curTheme = ConsoleTheme.currentTheme
            val curAccent = ConsoleTheme.currentAccentPreset
            val curScale = ConsoleTheme.uiScale
            if (holder.lastTheme != curTheme || holder.lastAccent != curAccent || holder.lastScale != curScale) {
                holder.art.refreshTheme()
                (holder.thumbFrame.layoutParams as? LinearLayout.LayoutParams)?.height = sdp(context, 126)
                holder.title.styleBody(12.5f, ConsoleTheme.ink, bold = true)
                holder.tag.styleLabel(10f, ConsoleTheme.inkMuted)
                holder.lastTheme = curTheme
                holder.lastAccent = curAccent
                holder.lastScale = curScale
                holder.lastFocused = null
            }
            if (holder.lastFocused != focused) {
                card.background = ConsoleTheme.cardBg(context, focused, 12f)
                holder.lastFocused = focused
            }
            card.animate().cancel()
            val targetScale = if (focused) 1.025f else 1f
            if (card.scaleX != targetScale) {
                card.animate().scaleX(targetScale).scaleY(targetScale).setDuration(90L).start()
            }
            val showTitles = ConsoleStore.showCardTitles(context)
            holder.title.visibility = if (showTitles) View.VISIBLE else View.GONE
            holder.tag.visibility = if (showTitles) View.VISIBLE else View.GONE
            holder.title.text = item.title
            holder.title.setTextColor(if (focused) ConsoleTheme.ink else ConsoleTheme.cardTitleUnfocused)
            val accent = ConsoleTheme.platformAccent(item.platform)
            holder.tag.text = ConsoleTheme.platformShortName(item.platform)
            holder.tag.setTextColor(if (focused) accent else ConsoleTheme.inkMuted)
            holder.favStar.visibility = if (!item.isApp && ConsoleStore.isFavorite(favorites, item.id)) View.VISIBLE else View.GONE
            val showPtCard = !item.isApp && ConsoleStore.playtimeBadgeMode(context) == PlaytimeBadgeMode.CARDS_AND_SHEET
            val durText = if (showPtCard) PlaytimeStore.get(playtime, item.id)?.let { PlaytimeStore.formatDuration(it.seconds) }.orEmpty() else ""
            if (durText.isNotEmpty()) {
                holder.ptBadge.text = durText
                holder.ptBadge.visibility = View.VISIBLE
            } else {
                holder.ptBadge.visibility = View.GONE
            }
            artCache.bind(holder.art, item.id, item.platform, accent)
            return card
        }
    }

    private class CardHolder(
        val thumbFrame: FrameLayout,
        val art: CoverStageView,
        val favStar: ImageView,
        val ptBadge: TextView,
        val title: TextView,
        val tag: TextView,
        var lastFocused: Boolean? = null,
        var lastTheme: ThemeMode? = null,
        var lastAccent: AccentPreset? = null,
        var lastScale: Float = -1f,
    )
}
