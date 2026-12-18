
package com.floatingoverlay

import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.*
import android.view.animation.DecelerateInterpolator
import android.widget.*
import kotlin.math.abs
import kotlin.math.max

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var prefs: android.content.SharedPreferences

    private var panel: LinearLayout? = null
    private var bubble: TextView? = null

    private var panelParams: WindowManager.LayoutParams? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var selectedTab = "Genel"

    private val tabs = listOf(
        "⌂\nGenel",
        "⚔\nFarmbot",
        "📈\nLevelBot",
        "⚙\nAyarlar"
    )

    private var downX = 0
    private var downY = 0
    private var startX = 0
    private var startY = 0

    override fun onCreate() {
        super.onCreate()

        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences("overlay_settings", MODE_PRIVATE)

        createNotification()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            !Settings.canDrawOverlays(this)
        ) {
            Toast.makeText(
                this,
                "Panel için ekran üstü izni gerekli",
                Toast.LENGTH_LONG
            ).show()
            stopSelf()
            return
        }

        showPanel()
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
        params.x = params.x.coerceIn(
            0,
            max(0, screenWidth() - width)
        )

        params.y = params.y.coerceIn(
            0,
            max(0, screenHeight() - height)
        )
    }

    private fun createNotification() {
        val channelId = "floating_overlay_channel"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "FloatingOverlay",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val notification = Notification.Builder(this, channelId)
            .setContentTitle("BurMe Gaming Panel")
            .setContentText("Yüzen panel çalışıyor")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()

        startForeground(1, notification)
    }

    private fun cardBackground(
        color: Int = Color.rgb(15, 19, 17),
        radius: Int = 12
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), Color.rgb(0, 220, 75))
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
        active: Boolean = false,
        action: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(dp(5), dp(8), dp(5), dp(8))

            background = cardBackground(
                if (active) Color.rgb(0, 105, 35)
                else Color.rgb(28, 31, 29)
            )

            setOnClickListener {
                action()
            }
        }
    }

    private fun showPanel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            !Settings.canDrawOverlays(this)
        ) {
            Toast.makeText(
                this,
                "Ekran üstü izni verilmemiş",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        removeBubble()
        removePanel()

        val width = prefs.getInt("panel_width", 330)
            .coerceIn(220, 470)

        val alpha = prefs.getInt("panel_alpha", 95)
            .coerceIn(20, 100) / 100f

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = cardBackground(
                Color.rgb(8, 12, 10),
                18
            )
            this.alpha = 0f
            scaleX = 0.92f
            scaleY = 0.92f
        }

        // HEADER

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBackground(
                Color.rgb(12, 25, 16)
            )
        }

        val logo = text(
            "K",
            35f,
            Color.rgb(0, 255, 70)
        )

        logo.setTypeface(null, Typeface.BOLD)

        // Logo yalnızca header içine ekleniyor.
        header.addView(
            logo,
            LinearLayout.LayoutParams(dp(65), dp(65))
        )

        val branding = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val brand = text("BurMe", 25f, Color.WHITE)
        brand.setTypeface(null, Typeface.BOLD)
        brand.gravity = Gravity.START

        val subtitle = text(
            "METIN2 GAMING PANEL • V1.5",
            10f,
            Color.rgb(0, 235, 75)
        )

        subtitle.gravity = Gravity.START

        branding.addView(brand)
        branding.addView(subtitle)

        header.addView(
            branding,
            LinearLayout.LayoutParams(0, dp(65), 1f)
        )

        header.addView(
            button("−") {
                showBubble()
            },
            LinearLayout.LayoutParams(dp(42), dp(45))
        )

        header.addView(
            button("X") {
                stopSelf()
            },
            LinearLayout.LayoutParams(dp(42), dp(45))
        )

        // Sürükleme yalnızca marka alanında yapılır.
        branding.setOnTouchListener { _, event ->
            movePanel(event)
        }

        root.addView(header)

        // TABS

        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
        }

        tabs.forEach { tab ->
            val name = tab.substringAfter("\n")

            tabRow.addView(
                button(
                    tab,
                    selectedTab == name
                ) {
                    selectedTab = name
                    showTab()
                },
                LinearLayout.LayoutParams(
                    0,
                    dp(58),
                    1f
                ).apply {
                    marginEnd = dp(3)
                }
            )
        }

        root.addView(tabRow)

        // CONTENT

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            tag = "content"
            setPadding(0, dp(5), 0, 0)
        }

        root.addView(content)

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

        clamp(
            panelParams!!,
            dp(width),
            dp(550)
        )

        try {
            wm.addView(root, panelParams)
        } catch (e: Exception) {
            panel = null

            Toast.makeText(
                this,
                "Panel eklenemedi: ${e.message}",
                Toast.LENGTH_LONG
            ).show()

            return
        }

        root.post {
            panelParams?.let { params ->
                if (panel === root) {
                    clamp(params, root.width, root.height)

                    try {
                        wm.updateViewLayout(root, params)
                    } catch (_: Exception) {
                    }
                }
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
    }

    private fun showTab() {
        val content = panel?.findViewWithTag<LinearLayout>("content")
            ?: return

        content.animate()
            .alpha(0f)
            .translationX(dp(15).toFloat())
            .setDuration(100)
            .withEndAction {
                content.removeAllViews()

                when (selectedTab) {
                    "Genel" -> showGeneral(content)
                    "Farmbot" -> showPrototype(content, "Farmbot")
                    "LevelBot" -> showPrototype(content, "LevelBot")
                    "Ayarlar" -> showSettings(content)
                }

                content.alpha = 0f
                content.translationX = -dp(15).toFloat()

                content.animate()
                    .alpha(1f)
                    .translationX(0f)
                    .setDuration(180)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
            .start()
    }

    private fun showGeneral(parent: LinearLayout) {
        parent.addView(
            text(
                "◈  GENEL KONTROL",
                17f,
                Color.rgb(0, 255, 75)
            )
        )

        val status = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = cardBackground()
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }

        status.addView(
            text(
                "●  PANEL HAZIR",
                18f,
                Color.rgb(0, 255, 75)
            )
        )

        status.addView(
            text("Arayüz prototipi aktif", 12f)
        )

        parent.addView(
            status,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(90)
            )
        )

        parent.addView(
            text(
                "KONTROL MERKEZİ",
                13f,
                Color.rgb(0, 235, 75)
            )
        )

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        controls.addView(
            button("▶  Başlat") {
                showMessage("Arayüz prototipi")
            },
            LinearLayout.LayoutParams(0, dp(55), 1f)
        )

        controls.addView(
            button("Ⅱ  Durdur") {
                showMessage("Arayüz prototipi")
            },
            LinearLayout.LayoutParams(0, dp(55), 1f)
        )

        parent.addView(controls)

        parent.addView(
            text("BurMe Gaming Panel • V1.5", 11f)
        )
    }

    private fun showPrototype(
        parent: LinearLayout,
        name: String
    ) {
        parent.addView(
            text(
                "⚔  $name",
                19f,
                Color.rgb(0, 255, 75)
            )
        )

        parent.addView(
            text("$name arayüz prototipi", 13f)
        )

        parent.addView(
            button("▶  Başlat") {
                showMessage("Bu özellik henüz prototip")
            }
        )

        parent.addView(
            button("Ⅱ  Durdur") {
                showMessage("Bu özellik henüz prototip")
            }
        )
    }

    private fun showSettings(parent: LinearLayout) {
        parent.addView(
            text(
                "⚙  PANEL AYARLARI",
                17f,
                Color.rgb(0, 255, 75)
            )
        )

        parent.addView(text("Panel boyutu"))

        val size = SeekBar(this).apply {
            max = 250

            progress = (
                prefs.getInt("panel_width", 330) - 220
            ).coerceIn(0, 250)

            setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {

                    override fun onProgressChanged(
                        seekBar: SeekBar?,
                        progress: Int,
                        fromUser: Boolean
                    ) {
                        if (!fromUser) return

                        val value = 220 + progress

                        prefs.edit()
                            .putInt("panel_width", value)
                            .apply()

                        panelParams?.let { params ->
                            params.width = dp(value)

                            panel?.let { view ->
                                clamp(
                                    params,
                                    view.width,
                                    view.height
                                )

                                try {
                                    wm.updateViewLayout(view, params)
                                } catch (_: Exception) {
                                }
                            }
                        }
                    }

                    override fun onStartTrackingTouch(
                        seekBar: SeekBar?
                    ) {
                    }

                    override fun onStopTrackingTouch(
                        seekBar: SeekBar?
                    ) {
                    }
                }
            )
        }

        parent.addView(size)

        parent.addView(text("Saydamlık"))

        val transparency = SeekBar(this).apply {
            max = 100
            progress = prefs.getInt("panel_alpha", 95)

            setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {

                    override fun onProgressChanged(
                        seekBar: SeekBar?,
                        progress: Int,
                        fromUser: Boolean
                    ) {
                        if (!fromUser) return

                        val value = progress.coerceAtLeast(20)

                        prefs.edit()
                            .putInt("panel_alpha", value)
                            .apply()

                        panel?.alpha = value / 100f
                    }

                    override fun onStartTrackingTouch(
                        seekBar: SeekBar?
                    ) {
                    }

                    override fun onStopTrackingTouch(
                        seekBar: SeekBar?
                    ) {
                    }
                }
            )
        }

        parent.addView(transparency)

        parent.addView(
            text(
                "PROFİL YÖNETİMİ",
                15f,
                Color.rgb(0, 255, 75)
            )
        )

        for (number in 1..3) {
            parent.addView(
                button("Profil $number Kaydet") {
                    saveProfile(number)
                }
            )

            parent.addView(
                button("Profil $number Yükle") {
                    loadProfile(number)
                }
            )
        }

        parent.addView(
            button("Varsayılan Ayarlara Dön") {
                prefs.edit()
                    .putInt("panel_width", 330)
                    .putInt("panel_alpha", 95)
                    .putInt("panel_x", dp(20))
                    .putInt("panel_y", dp(100))
                    .apply()

                showPanel()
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
            .apply()

        showMessage("Profil $number kaydedildi")
    }

    private fun loadProfile(number: Int) {
        val prefix = "profile_$number"

        if (!prefs.contains("${prefix}_width")) {
            showMessage("Profil henüz kaydedilmedi")
            return
        }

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
                } catch (_: Exception) {
                }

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
            setTextColor(Color.rgb(0, 255, 70))
            setTypeface(null, Typeface.BOLD)

            background = GradientDrawable().apply {
                setColor(Color.rgb(5, 25, 12))
                cornerRadius = dp(50).toFloat()
                setStroke(dp(2), Color.rgb(0, 255, 70))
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
                    } catch (_: Exception) {
                    }

                    true
                }

                MotionEvent.ACTION_UP -> {
                    prefs.edit()
                        .putInt("panel_x", params.x)
                        .putInt("panel_y", params.y)
                        .apply()

                    if (!moved) {
                        showPanel()
                    }

                    true
                }

                else -> true
            }
        }

        bubble = icon

        try {
            wm.addView(icon, bubbleParams)
        } catch (e: Exception) {
            bubble = null
            showMessage("Simge eklenemedi")
            return
        }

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
            ?.withEndAction {
                removePanel()
            }
            ?.start()
    }

    private fun showMessage(message: String) {
        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun removePanel() {
        panel?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {
            }
        }

        panel = null
        panelParams = null
    }

    private fun removeBubble() {
        bubble?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {
            }
        }

        bubble = null
        bubbleParams = null
    }

    override fun onDestroy() {
        removePanel()
        removeBubble()

        stopForeground(STOP_FOREGROUND_REMOVE)

        super.onDestroy()
    }
}
