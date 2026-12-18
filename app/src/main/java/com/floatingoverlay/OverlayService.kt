
package com.floatingoverlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: android.content.SharedPreferences

    private var panel: LinearLayout? = null
    private var bubble: TextView? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var selectedTab = "Genel"

    private val tabs = listOf("Genel", "Farmbot", "LevelBot", "Ayarlar")

    override fun onCreate() {
        super.onCreate()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences("overlay_settings", Context.MODE_PRIVATE)

        createNotification()
        showPanel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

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

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun background(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), Color.rgb(0, 210, 100))
        }
    }

    private fun makeText(
        value: String,
        size: Float = 14f,
        color: Int = Color.WHITE
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
    }

    private fun makeButton(value: String, action: () -> Unit): Button {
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
        val alpha = prefs.getInt("panel_alpha", 95) / 100f

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(10))
            background = background(Color.rgb(20, 25, 23), 14)
            this.alpha = alpha
        }

        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
        }

        val title = makeText("FLOATING OVERLAY", 15f)
        title.setTypeface(null, Typeface.BOLD)
        header.addView(
            title,
            LinearLayout.LayoutParams(0, dp(45), 1f)
        )

        val minimize = makeButton("−") { showBubble() }
        header.addView(minimize, LinearLayout.LayoutParams(dp(45), dp(42)))

        val close = makeButton("X") {
            stopSelf()
        }
        header.addView(close, LinearLayout.LayoutParams(dp(45), dp(42)))

        header.setOnTouchListener { _, event ->
            movePanel(event)
        }

        root.addView(header)

        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        tabs.forEach { tab ->
            val button = makeButton(tab) {
                selectedTab = tab
                showTab()
            }

            tabRow.addView(
                button,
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
            x = prefs.getInt("panel_x", 50)
            y = prefs.getInt("panel_y", 150)
        }

        panel = root
        windowManager.addView(root, panelParams)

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

            "Ayarlar" -> {
                showSettings(content)
            }
        }
    }

    private fun addFeature(parent: LinearLayout, name: String) {
        val button = makeButton(name) {
            Toast.makeText(
                this,
                "Arayüz prototipi: $name",
                Toast.LENGTH_SHORT
            ).show()
        }

        parent.addView(
            button,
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

            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    val newWidth = 220 + progress
                    prefs.edit().putInt("panel_width", newWidth).apply()

                    panelParams?.let {
                        it.width = dp(newWidth)
                        panel?.let { view ->
                            windowManager.updateViewLayout(view, it)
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

            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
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

        parent.addView(makeText("Konum"))

        parent.addView(
            makeButton("Konumu Sıfırla") {
                prefs.edit()
                    .putInt("panel_x", 50)
                    .putInt("panel_y", 150)
                    .apply()

                panelParams?.let {
                    it.x = dp(50)
                    it.y = dp(150)
                    panel?.let { view ->
                        windowManager.updateViewLayout(view, it)
                    }
                }
            }
        )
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

                panel?.let {
                    windowManager.updateViewLayout(it, params)
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                prefs.edit()
                    .putInt("panel_x", params.x)
                    .putInt("panel_y", params.y)
                    .apply()
                return true
            }
        }

        return false
    }

    private var lastX = 0
    private var lastY = 0
    private var startX = 0
    private var startY = 0

    private fun showBubble() {
        val params = panelParams

        params?.let {
            prefs.edit()
                .putInt("panel_x", it.x)
                .putInt("panel_y", it.y)
                .apply()
        }

        removePanel()
        removeBubble()

        val icon = TextView(this).apply {
            text = "K"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = background(Color.rgb(0, 150, 75), 50)
        }

        bubbleParams = WindowManager.LayoutParams(
            dp(55),
            dp(55),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("panel_x", 50)
            y = prefs.getInt("panel_y", 150)
        }

        var downX = 0
        var downY = 0
        var startBubbleX = 0
        var startBubbleY = 0

        icon.setOnTouchListener { _, event ->
            val p = bubbleParams ?: return@setOnTouchListener false

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX.toInt()
                    downY = event.rawY.toInt()
                    startBubbleX = p.x
                    startBubbleY = p.y
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    p.x = startBubbleX + event.rawX.toInt() - downX
                    p.y = startBubbleY + event.rawY.toInt() - downY
                    windowManager.updateViewLayout(icon, p)
                    true
                }

                MotionEvent.ACTION_UP -> {
                    val dx = event.rawX.toInt() - downX
                    val dy = event.rawY.toInt() - downY

                    prefs.edit()
                        .putInt("panel_x", p.x)
                        .putInt("panel_y", p.y)
                        .apply()

                    if (kotlin.math.abs(dx) < dp(10) &&
                        kotlin.math.abs(dy) < dp(10)
                    ) {
                        showPanel()
                    }
                    true
                }

                else -> true
            }
        }

        bubble = icon
        windowManager.addView(icon, bubbleParams)
    }

    private fun removePanel() {
        panel?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {}
        }
        panel = null
    }

    private fun removeBubble() {
        bubble?.let {
            try {
                windowManager.removeView(it)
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
