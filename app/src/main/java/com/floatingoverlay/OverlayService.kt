
package com.floatingoverlay

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.*
import android.view.animation.DecelerateInterpolator
import android.widget.*
import kotlin.math.abs
import kotlin.math.max

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var prefs: android.content.SharedPreferences

    private val handler = Handler(Looper.getMainLooper())

    private var panel: LinearLayout? = null
    private var bubble: TextView? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var selectedTab = "Genel"
    private var themeIndex = 0

    private val themes = listOf(
        intArrayOf(0, 255, 70),
        intArrayOf(0, 170, 255),
        intArrayOf(190, 80, 255)
    )

    private val accent: Int
        get() {
            val c = themes[themeIndex.coerceIn(0, 2)]
            return Color.rgb(c[0], c[1], c[2])
        }

    private var serviceStartedAt = 0L

    private var stopwatchRunning = false
    private var stopwatchStartedAt = 0L
    private var stopwatchElapsed = 0L

    private var sessionRunning = false
    private var sessionStartedAt = 0L
    private var sessionElapsed = 0L

    private var reminderRunnable: Runnable? = null

    private var statusText: TextView? = null
    private var uptimeText: TextView? = null
    private var stopwatchText: TextView? = null
    private var sessionText: TextView? = null

    private var downX = 0
    private var downY = 0
    private var startX = 0
    private var startY = 0

    private val tabs = listOf(
        "⌂\nGenel",
        "⚔\nFarmbot",
        "📈\nLevelBot",
        "⚙\nAyarlar",
        "◷\nAraçlar"
    )

    private val updateRunnable = object : Runnable {
        override fun run() {
            updateLiveTexts()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()

        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences("overlay_settings", MODE_PRIVATE)

        themeIndex = prefs.getInt("theme_index", 0).coerceIn(0, 2)
        serviceStartedAt = SystemClock.elapsedRealtime()

        if (!Settings.canDrawOverlays(this)) {
            showMessage("Diğer uygulamaların üzerinde gösterme izni gerekli")
            stopSelf()
            return
        }

        createNotification()
        showPanel()
        handler.post(updateRunnable)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int = START_STICKY

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun screenWidth() =
        resources.displayMetrics.widthPixels

    private fun screenHeight() =
        resources.displayMetrics.heightPixels

    private fun clamp(
        params: WindowManager.LayoutParams,
        width: Int,
        height: Int
    ) {
        params.x = params.x.coerceIn(0, max(0, screenWidth() - width))
        params.y = params.y.coerceIn(0, max(0, screenHeight() - height))
    }

    private fun createNotification() {
        val channelId = "floating_overlay_channel"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "BurMe Gaming Panel",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, channelId)
                .setContentTitle("BurMe Gaming Panel")
                .setContentText("Yüzen panel çalışıyor")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("BurMe Gaming Panel")
                .setContentText("Yüzen panel çalışıyor")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build()
        }

        startForeground(1, notification)
    }

    private fun cardBackground(
        color: Int = Color.rgb(15, 19, 17),
        radius: Int = 12
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), accent)
        }
    }

    private fun text(
        value: String,
        size: Float = 14f,
        color: Int = Color.WHITE
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
    }

    private fun button(
        value: String,
        action: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(dp(6), dp(10), dp(6), dp(10))
            background = cardBackground(Color.rgb(28, 31, 29))
            setOnClickListener { action() }
        }
    }

    private fun formatTime(milliseconds: Long): String {
        val totalSeconds = (milliseconds / 1000).coerceAtLeast(0)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60

        return String.format(
            "%02d:%02d:%02d",
            hours,
            minutes,
            seconds
        )
    }

    private fun currentStopwatchTime(): Long {
        return stopwatchElapsed +
            if (stopwatchRunning) {
                SystemClock.elapsedRealtime() - stopwatchStartedAt
            } else 0L
    }

    private fun currentSessionTime(): Long {
        return sessionElapsed +
            if (sessionRunning) {
                SystemClock.elapsedRealtime() - sessionStartedAt
            } else 0L
    }

    private fun updateLiveTexts() {
        val uptime = SystemClock.elapsedRealtime() - serviceStartedAt

        uptimeText?.text = formatTime(uptime)
        stopwatchText?.text = formatTime(currentStopwatchTime())
        sessionText?.text = formatTime(currentSessionTime())

        statusText?.text = if (panel != null) {
            "● PANEL AKTİF"
        } else {
            "● PANEL KÜÇÜLTÜLDÜ"
        }
    }

    private fun showPanel() {
        if (!Settings.canDrawOverlays(this)) {
            showMessage("Panel izni bulunamadı")
            return
        }

        removeBubble()
        removePanel()

        val width = prefs.getInt("panel_width", 330)
        val alpha = prefs.getInt("panel_alpha", 95) / 100f

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = cardBackground(Color.rgb(8, 12, 10), 18)
            this.alpha = 0f
            scaleX = 0.94f
            scaleY = 0.94f
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBackground(Color.rgb(12, 25, 16))
        }

        val logo = text("K", 35f, accent)
        logo.setTypeface(null, Typeface.BOLD)

        header.addView(logo, LinearLayout.LayoutParams(dp(55), dp(60)))

        val branding = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val brand = text("BurMe", 24f, Color.WHITE)
        brand.setTypeface(null, Typeface.BOLD)
        brand.gravity = Gravity.START

        val subtitle = text("GAMING PANEL  •  V2.0", 10f, accent)
        subtitle.gravity = Gravity.START

        branding.addView(brand)
        branding.addView(subtitle)

        header.addView(
            branding,
            LinearLayout.LayoutParams(0, dp(60), 1f)
        )

        header.addView(
            button("−") { showBubble() },
            LinearLayout.LayoutParams(dp(38), dp(45))
        )

        header.addView(
            button("X") { stopSelf() },
            LinearLayout.LayoutParams(dp(38), dp(45))
        )

        branding.setOnTouchListener { _, event ->
            movePanel(event)
        }

        root.addView(header)

        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
        }

        tabs.forEach { tab ->
            val name = tab.substringAfter("\n")

            tabRow.addView(
                button(tab) {
                    selectedTab = name
                    showTab()
                }.apply {
                    background = cardBackground(
                        if (selectedTab == name) {
                            Color.rgb(0, 75, 30)
                        } else {
                            Color.rgb(28, 31, 29)
                        }
                    )
                },
                LinearLayout.LayoutParams(0, dp(55), 1f).apply {
                    marginEnd = dp(2)
                }
            )
        }

        root.addView(tabRow)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            tag = "content"
            setPadding(0, dp(5), 0, dp(5))
        }

        scroll.addView(content)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(390)
            )
        )

        panelParams = WindowManager.LayoutParams(
            dp(width),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("panel_x", dp(20))
            y = prefs.getInt("panel_y", dp(100))
        }

        panel = root

        try {
            clamp(panelParams!!, dp(width), dp(550))
            wm.addView(root, panelParams)

            root.post {
                panelParams?.let {
                    clamp(it, root.width, root.height)
                    wm.updateViewLayout(root, it)
                }

                root.animate()
                    .alpha(alpha)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(220)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }

            showTab()
            updateLiveTexts()
        } catch (e: Exception) {
            panel = null
            showMessage("Panel açılamadı: ${e.message}")
        }
    }

    private fun showTab() {
        val content = panel?.findViewWithTag<LinearLayout>("content")
            ?: return

        content.animate()
            .alpha(0f)
            .setDuration(100)
            .withEndAction {
                content.removeAllViews()

                when (selectedTab) {
                    "Genel" -> showGeneral(content)
                    "Araçlar" -> showTools(content)
                    "Ayarlar" -> showSettings(content)
                    "Farmbot" -> showPrototype(content, "Farmbot")
                    "LevelBot" -> showPrototype(content, "LevelBot")
                }

                content.alpha = 1f
                updateLiveTexts()
            }
            .start()
    }

    private fun addSection(
        parent: LinearLayout,
        title: String
    ) {
        parent.addView(
            text(title, 16f, accent)
        )
    }

    private fun showGeneral(parent: LinearLayout) {
        addSection(parent, "◈  GENEL KONTROL")

        val status = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = cardBackground()
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }

        statusText = text("● PANEL AKTİF", 17f, accent)
        uptimeText = text("00:00:00", 23f, Color.WHITE)

        status.addView(statusText)
        status.addView(text("Panel çalışma süresi", 11f))
        status.addView(uptimeText)

        parent.addView(
            status,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(120)
            )
        )

        addSection(parent, "HIZLI ERİŞİM")

        parent.addView(
            button("◷  Araçlar sekmesini aç") {
                selectedTab = "Araçlar"
                showTab()
            }
        )

        parent.addView(
            button("⚙  Ayarları aç") {
                selectedTab = "Ayarlar"
                showTab()
            }
        )

        parent.addView(
            button("K  Paneli küçült") {
                showBubble()
            }
        )

        parent.addView(
            text("BurMe Gaming Panel • V2.0", 11f)
        )
    }

    private fun showTools(parent: LinearLayout) {
        addSection(parent, "◷  ARAÇLAR")

        parent.addView(text("KRONOMETRE", 13f, accent))

        stopwatchText = text("00:00:00", 27f, Color.WHITE)

        parent.addView(
            stopwatchText!!,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(65)
            )
        )

        val watchButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        watchButtons.addView(
            button("Başlat / Duraklat") {
                if (stopwatchRunning) {
                    stopwatchElapsed = currentStopwatchTime()
                    stopwatchRunning = false
                } else {
                    stopwatchStartedAt = SystemClock.elapsedRealtime()
                    stopwatchRunning = true
                }
                updateLiveTexts()
            },
            LinearLayout.LayoutParams(0, dp(48), 1f)
        )

        watchButtons.addView(
            button("Sıfırla") {
                stopwatchRunning = false
                stopwatchElapsed = 0L
                updateLiveTexts()
            },
            LinearLayout.LayoutParams(0, dp(48), 1f)
        )

        parent.addView(watchButtons)

        addSection(parent, "OTURUM SAYACI")

        sessionText = text("00:00:00", 27f, Color.WHITE)

        parent.addView(
            sessionText!!,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(65)
            )
        )

        parent.addView(
            button("Oturumu başlat") {
                if (!sessionRunning) {
                    sessionStartedAt = SystemClock.elapsedRealtime()
                    sessionRunning = true
                    showMessage("Oturum başlatıldı")
                }
                updateLiveTexts()
            }
        )

        parent.addView(
            button("Oturumu duraklat") {
                if (sessionRunning) {
                    sessionElapsed = currentSessionTime()
                    sessionRunning = false
                    showMessage("Oturum duraklatıldı")
                }
                updateLiveTexts()
            }
        )

        parent.addView(
            button("Oturum sayacını sıfırla") {
                sessionRunning = false
                sessionElapsed = 0L
                updateLiveTexts()
            }
        )

        addSection(parent, "HATIRLATICI")

        parent.addView(
            text("Kaç dakika sonra bildirim gelsin?")
        )

        val minutesInput = EditText(this).apply {
            hint = "Dakika gir (1-1440)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            background = cardBackground()
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }

        parent.addView(minutesInput)

        parent.addView(
            button("Hatırlatıcı kur") {
                val minutes = minutesInput.text.toString().toLongOrNull()

                if (minutes == null || minutes !in 1..1440) {
                    showMessage("1 ile 1440 arasında dakika gir")
                } else {
                    cancelReminder()

                    val message = "BurMe hatırlatıcısı: Süre doldu"

                    reminderRunnable = Runnable {
                        showMessage(message)
                        reminderRunnable = null
                    }

                    handler.postDelayed(
                        reminderRunnable!!,
                        minutes * 60_000L
                    )

                    showMessage("$minutes dakika sonra hatırlatılacaksın")
                }
            }
        )

        parent.addView(
            button("Hatırlatıcıyı iptal et") {
                cancelReminder()
                showMessage("Hatırlatıcı iptal edildi")
            }
        )
    }

    private fun cancelReminder() {
        reminderRunnable?.let {
            handler.removeCallbacks(it)
        }
        reminderRunnable = null
    }

    private fun showSettings(parent: LinearLayout) {
        addSection(parent, "⚙  PANEL AYARLARI")

        parent.addView(text("Panel genişliği"))

        val size = SeekBar(this).apply {
            max = 250
            progress = (
                prefs.getInt("panel_width", 330) - 220
            ).coerceIn(0, 250)

            setOnSeekBarChangeListener(object :
                SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    if (!fromUser) return

                    val value = 220 + progress
                    prefs.edit().putInt("panel_width", value).apply()

                    panelParams?.let { params ->
                        params.width = dp(value)
                        panel?.let { view ->
                            clamp(params, dp(value), view.height)
                            try {
                                wm.updateViewLayout(view, params)
                            } catch (_: Exception) {}
                        }
                    }
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }

        parent.addView(size)

        parent.addView(text("Panel şeffaflığı"))

        val transparency = SeekBar(this).apply {
            max = 80
            progress = (
                prefs.getInt("panel_alpha", 95) - 20
            ).coerceIn(0, 80)

            setOnSeekBarChangeListener(object :
                SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    if (!fromUser) return

                    val value = 20 + progress
                    prefs.edit().putInt("panel_alpha", value).apply()
                    panel?.alpha = value / 100f
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }

        parent.addView(transparency)

        addSection(parent, "TEMA")

        parent.addView(
            button("Temayı değiştir") {
                themeIndex = (themeIndex + 1) % themes.size
                prefs.edit().putInt("theme_index", themeIndex).apply()
                showPanel()
                showMessage("Tema değiştirildi")
            }
        )

        parent.addView(
            text(
                when (themeIndex) {
                    0 -> "Mevcut tema: Neon Yeşil"
                    1 -> "Mevcut tema: Elektrik Mavi"
                    else -> "Mevcut tema: Mor"
                },
                12f,
                accent
            )
        )

        addSection(parent, "PROFİL YÖNETİMİ")

        for (number in 1..3) {
            parent.addView(
                button("Profil $number kaydet") {
                    saveProfile(number)
                }
            )

            parent.addView(
                button("Profil $number yükle") {
                    loadProfile(number)
                }
            )
        }

        parent.addView(
            button("Varsayılan ayarlara dön") {
                prefs.edit()
                    .putInt("panel_width", 330)
                    .putInt("panel_alpha", 95)
                    .putInt("panel_x", dp(20))
                    .putInt("panel_y", dp(100))
                    .putInt("theme_index", 0)
                    .apply()

                themeIndex = 0
                showPanel()
                showMessage("Varsayılan ayarlar yüklendi")
            }
        )
    }

    private fun showPrototype(
        parent: LinearLayout,
        name: String
    ) {
        addSection(parent, "⚔  $name")

        parent.addView(
            text("$name arayüz prototipi", 13f)
        )

        parent.addView(
            text(
                "Bu sekme şu anda yalnızca tasarım amaçlıdır.",
                12f
            )
        )

        parent.addView(
            button("Bilgi") {
                showMessage("$name: Görsel prototip")
            }
        )
    }

    private fun saveProfile(number: Int) {
        val prefix = "profile_$number"

        prefs.edit()
            .putInt(
                "${prefix}_width",
                prefs.getInt("panel_width", 330)
            )
            .putInt(
                "${prefix}_alpha",
                prefs.getInt("panel_alpha", 95)
            )
            .putInt(
                "${prefix}_x",
                panelParams?.x ?: dp(20)
            )
            .putInt(
                "${prefix}_y",
                panelParams?.y ?: dp(100)
            )
            .putInt(
                "${prefix}_theme",
                themeIndex
            )
            .apply()

        showMessage("Profil $number kaydedildi")
    }

    private fun loadProfile(number: Int) {
        val prefix = "profile_$number"

        if (!prefs.contains("${prefix}_width")) {
            showMessage("Bu profil henüz kaydedilmedi")
            return
        }

        themeIndex = prefs.getInt("${prefix}_theme", 0)
            .coerceIn(0, 2)

        prefs.edit()
            .putInt(
                "panel_width",
                prefs.getInt("${prefix}_width", 330)
            )
            .putInt(
                "panel_alpha",
                prefs.getInt("${prefix}_alpha", 95)
            )
            .putInt(
                "panel_x",
                prefs.getInt("${prefix}_x", dp(20))
            )
            .putInt(
                "panel_y",
                prefs.getInt("${prefix}_y", dp(100))
            )
            .putInt("theme_index", themeIndex)
            .apply()

        showPanel()
        showMessage("Profil $number yüklendi")
    }

    private fun movePanel(event: MotionEvent): Boolean {
        val params = panelParams ?: return false

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX.toInt()
                downY = event.rawY.toInt()
                startX = params.x
                startY = params.y
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                params.x = startX + event.rawX.toInt() - downX
                params.y = startY + event.rawY.toInt() - downY

                val view = panel ?: return false
                clamp(params, view.width, view.height)

                try {
                    wm.updateViewLayout(view, params)
                } catch (_: Exception) {}

                return true
            }

            MotionEvent.ACTION_UP -> {
                savePosition()
                return true
            }
        }

        return false
    }

    private fun savePosition() {
        panelParams?.let {
            prefs.edit()
                .putInt("panel_x", it.x)
                .putInt("panel_y", it.y)
                .apply()
        }
    }

    private fun showBubble() {
        savePosition()
        removeBubble()

        val icon = TextView(this).apply {
            text = "K"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(accent)
            setTypeface(null, Typeface.BOLD)

            background = GradientDrawable().apply {
                setColor(Color.rgb(5, 25, 12))
                cornerRadius = dp(50).toFloat()
                setStroke(dp(2), accent)
            }

            alpha = 0f
            scaleX = 0.7f
            scaleY = 0.7f
        }

        bubbleParams = WindowManager.LayoutParams(
            dp(55),
            dp(55),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("panel_x", dp(20))
            y = prefs.getInt("panel_y", dp(100))
        }

        var touchX = 0
        var touchY = 0
        var originX = 0
        var originY = 0
        var moved = false

        icon.setOnTouchListener { _, event ->
            val params = bubbleParams
                ?: return@setOnTouchListener false

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    touchX = event.rawX.toInt()
                    touchY = event.rawY.toInt()
                    originX = params.x
                    originY = params.y
                    moved = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX.toInt() - touchX
                    val dy = event.rawY.toInt() - touchY

                    if (abs(dx) > dp(5) || abs(dy) > dp(5)) {
                        moved = true
                    }

                    params.x = originX + dx
                    params.y = originY + dy

                    clamp(params, dp(55), dp(55))

                    try {
                        wm.updateViewLayout(icon, params)
                    } catch (_: Exception) {}

                    true
                }

                MotionEvent.ACTION_UP -> {
                    prefs.edit()
                        .putInt("panel_x", params.x)
                        .putInt("panel_y", params.y)
                        .apply()

                    if (!moved) showPanel()
                    true
                }

                else -> true
            }
        }

        bubble = icon

        try {
            wm.addView(icon, bubbleParams)

            icon.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180)
                .start()

            panel?.animate()
                ?.alpha(0f)
                ?.scaleX(0.9f)
                ?.scaleY(0.9f)
                ?.setDuration(150)
                ?.withEndAction { removePanel() }
                ?.start()
        } catch (e: Exception) {
            bubble = null
            showMessage("Yüzen simge açılamadı")
        }
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun removePanel() {
        panel?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {}
        }

        panel = null
        panelParams = null
    }

    private fun removeBubble() {
        bubble?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {}
        }

        bubble = null
        bubbleParams = null
    }

    override fun onDestroy() {
        handler.removeCallbacks(updateRunnable)
        cancelReminder()
        removePanel()
        removeBubble()
        super.onDestroy()
    }
}
