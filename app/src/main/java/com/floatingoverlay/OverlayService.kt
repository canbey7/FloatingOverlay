
package com.floatingoverlay

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.*
import android.view.animation.DecelerateInterpolator
import android.widget.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var prefs: android.content.SharedPreferences

    private var panel: LinearLayout? = null
    private var bubble: TextView? = null

    private var panelParams: WindowManager.LayoutParams? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var selectedTab = "Genel"

    private val tabs = listOf("Genel", "Farmbot", "LevelBot", "Ayarlar")

    private var lastX = 0
    private var lastY = 0
    private var startX = 0
    private var startY = 0

    private var movingBubble = false

    override fun onCreate() {
        super.onCreate()

        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences("overlay_settings", MODE_PRIVATE)

        createNotification()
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

    private fun screenWidth(): Int =
        resources.displayMetrics.widthPixels

    private fun screenHeight(): Int =
        resources.displayMetrics.heightPixels

    private fun clampPanel(params: WindowManager.LayoutParams) {
        val view = panel
        val width = view?.width?.takeIf { it > 0 } ?: params.width
        val height = view?.height?.takeIf { it > 0 } ?: dp(450)

        params.x = params.x.coerceIn(
            0,
            max(0, screenWidth() - width)
        )

        params.y = params.y.coerceIn(
            0,
            max(0, screenHeight() - height)
        )
    }

    private fun clampBubble(params: WindowManager.LayoutParams) {
        params.x = params.x.coerceIn(
            0,
            max(0, screenWidth() - dp(55))
        )

        params.y = params.y.coerceIn(
            0,
            max(0, screenHeight() - dp(55))
        )
    }

    private fun createNotification() {
        val channelId = "floating_overlay_channel"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Floating Overlay",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
                .setContentTitle("FloatingOverlay")
                .setContentText("Yüzen panel çalışıyor")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("FloatingOverlay")
                .setContentText("Yüzen panel çalışıyor")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build()
        }

        startForeground(1, notification)
    }

    private fun makeBackground(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.rgb(0, 210, 100))
        }
    }

    private fun makeText(
        value: String,
        size: Float = 14f
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
    }

    private fun makeButton(
        value: String,
        action: () -> Unit
    ): Button {
        return Button(this).apply {
            text = value
            setTextColor(Color.WHITE)
            isAllCaps = false
            setBackgroundColor(Color.rgb(35, 48, 42))
            setOnClickListener { action() }
        }
    }

    private fun showPanel() {
        removeBubble()
        removePanel()

        val width = prefs.getInt("panel_width", 290)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(10))
            background = makeBackground(Color.rgb(20, 25, 23))
            alpha = 0f
            scaleX = 0.92f
            scaleY = 0.92f
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = makeText("FLOATING OVERLAY", 15f)
        title.setTypeface(null, Typeface.BOLD)

        header.addView(
            title,
            LinearLayout.LayoutParams(0, dp(45), 1f)
        )

        header.addView(
            makeButton("−") { showBubble() },
            LinearLayout.LayoutParams(dp(45), dp(42))
        )

        header.addView(
            makeButton("X") { stopSelf() },
            LinearLayout.LayoutParams(dp(45), dp(42))
        )

        header.setOnTouchListener { _, event ->
            movePanel(event)
        }

        root.addView(header)

        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        tabs.forEach { tab ->
            tabRow.addView(
                makeButton(tab) {
                    selectedTab = tab
                    showTab()
                },
                LinearLayout.LayoutParams(0, dp(45), 1f)
            )
        }

        root.addView(tabRow)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            tag = "content"
            setPadding(0, dp(8), 0, 0)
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
            x = prefs.getInt("panel_x", dp(50))
            y = prefs.getInt("panel_y", dp(150))
        }

        panel = root
        clampPanel(panelParams!!)

        wm.addView(root, panelParams)

        root.post {
            panelParams?.let {
                clampPanel(it)
                wm.updateViewLayout(root, it)
            }

            root.animate()
                .alpha(prefs.getInt("panel_alpha", 95) / 100f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(220)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        showTab()
    }

    private fun showTab() {
        val root = panel ?: return
        val content = root.findViewWithTag<LinearLayout>("content") ?: return

        content.removeAllViews()

        when (selectedTab) {
            "Genel" -> {
                content.addView(makeText("Genel Kontrol", 16f))
                addFeature(content, "Bilgi")
                addFeature(content, "Durum")
                addFeature(content, "Hakkında")
            }

            "Farmbot" -> {
                content.addView(makeText("Farmbot Arayüzü", 16f))
                addFeature(content, "Başlat")
                addFeature(content, "Durdur")
                addFeature(content, "Ayarlar")
            }

            "LevelBot" -> {
                content.addView(makeText("LevelBot Arayüzü", 16f))
                addFeature(content, "Başlat")
                addFeature(content, "Durdur")
                addFeature(content, "Ayarlar")
            }

            "Ayarlar" -> showSettings(content)
        }
    }

    private fun addFeature(parent: LinearLayout, name: String) {
        parent.addView(
            makeButton(name) {
                Toast.makeText(
                    this,
                    "Arayüz prototipi: $name",
                    Toast.LENGTH_SHORT
                ).show()
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(45)
            ).apply {
                bottomMargin = dp(5)
            }
        )
    }

    private fun showSettings(parent: LinearLayout) {
        parent.addView(makeText("Panel Boyutu"))

        val sizeBar = SeekBar(this).apply {
            max = 250
            progress = (prefs.getInt("panel_width", 290) - 220)
                .coerceIn(0, 250)

            setOnSeekBarChangeListener(object :
                SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    val width = 220 + progress
                    prefs.edit().putInt("panel_width", width).apply()

                    panelParams?.let {
                        it.width = dp(width)
                        panel?.let { view ->
                            clampPanel(it)
                            wm.updateViewLayout(view, it)
                        }
                    }
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }

        parent.addView(sizeBar)
        parent.addView(makeText("Saydamlık"))

        val alphaBar = SeekBar(this).apply {
            max = 100
            progress = prefs.getInt("panel_alpha", 95)

            setOnSeekBarChangeListener(object :
                SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    val value = progress.coerceAtLeast(20)
                    prefs.edit().putInt("panel_alpha", value).apply()
                    panel?.alpha = value / 100f
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }

        parent.addView(alphaBar)

        parent.addView(makeText("Profil Yönetimi", 16f))

        for (i in 1..3) {
            val profile = i

            parent.addView(
                makeButton("Profil $profile Kaydet") {
                    saveProfile(profile)
                }
            )

            parent.addView(
                makeButton("Profil $profile Yükle") {
                    loadProfile(profile)
                }
            )
        }

        parent.addView(
            makeButton("Varsayılan Ayarlara Dön") {
                prefs.edit()
                    .putInt("panel_width", 290)
                    .putInt("panel_alpha", 95)
                    .putInt("panel_x", dp(50))
                    .putInt("panel_y", dp(150))
                    .apply()

                showPanel()

                Toast.makeText(
                    this,
                    "Varsayılan ayarlar yüklendi",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    private fun saveProfile(number: Int) {
        val editor = prefs.edit()
        val prefix = "profile_$number"

        editor.putInt(
            "${prefix}_width",
            prefs.getInt("panel_width", 290)
        )

        editor.putInt(
            "${prefix}_alpha",
            prefs.getInt("panel_alpha", 95)
        )

        editor.putInt(
            "${prefix}_x",
            panelParams?.x ?: dp(50)
        )

        editor.putInt(
            "${prefix}_y",
            panelParams?.y ?: dp(150)
        )

        editor.apply()

        Toast.makeText(
            this,
            "Profil $number kaydedildi",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun loadProfile(number: Int) {
        val prefix = "profile_$number"

        if (!prefs.contains("${prefix}_width")) {
            Toast.makeText(
                this,
                "Bu profil henüz kaydedilmedi",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        prefs.edit()
            .putInt("panel_width", prefs.getInt("${prefix}_width", 290))
            .putInt("panel_alpha", prefs.getInt("${prefix}_alpha", 95))
            .putInt("panel_x", prefs.getInt("${prefix}_x", dp(50)))
            .putInt("panel_y", prefs.getInt("${prefix}_y", dp(150)))
            .apply()

        showPanel()

        Toast.makeText(
            this,
            "Profil $number yüklendi",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun movePanel(event: MotionEvent): Boolean {
        val params = panelParams ?: return false

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.rawX.toInt()
                lastY = event.rawY.toInt()
                startX = params.x
                startY = params.y
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                params.x = startX + event.rawX.toInt() - lastX
                params.y = startY + event.rawY.toInt() - lastY

                clampPanel(params)

                panel?.let {
                    wm.updateViewLayout(it, params)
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
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.rgb(0, 150, 75))
                cornerRadius = dp(50).toFloat()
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
            x = prefs.getInt("panel_x", dp(50))
            y = prefs.getInt("panel_y", dp(150))
        }

        var downX = 0
        var downY = 0
        var originX = 0
        var originY = 0

        icon.setOnTouchListener { _, event ->
            val params = bubbleParams
                ?: return@setOnTouchListener false

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX.toInt()
                    downY = event.rawY.toInt()
                    originX = params.x
                    originY = params.y
                    movingBubble = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX.toInt() - downX
                    val dy = event.rawY.toInt() - downY

                    if (abs(dx) > dp(5) || abs(dy) > dp(5)) {
                        movingBubble = true
                    }

                    params.x = originX + dx
                    params.y = originY + dy

                    clampBubble(params)
                    wm.updateViewLayout(icon, params)
                    true
                }

                MotionEvent.ACTION_UP -> {
                    prefs.edit()
                        .putInt("panel_x", params.x)
                        .putInt("panel_y", params.y)
                        .apply()

                    if (!movingBubble) {
                        showPanel()
                    }
                    true
                }

                else -> true
            }
        }

        bubble = icon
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
            ?.withEndAction {
                removePanel()
            }
            ?.start()
    }

    private fun removePanel() {
        panel?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {}
        }
        panel = null
    }

    private fun removeBubble() {
        bubble?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {}
        }
        bubble = null
    }

    override fun onDestroy() {
        removePanel()
        removeBubble()
        super.onDestroy()
    }
}
