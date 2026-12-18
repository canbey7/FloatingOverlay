
package com.floatingoverlay

import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.*

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var panel: LinearLayout? = null
    private var minimized = false

    private val green = Color.rgb(0, 255, 110)
    private val dark = Color.rgb(18, 21, 23)
    private val gray = Color.rgb(35, 40, 42)

    override fun onCreate() {
        super.onCreate()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        createNotification()
        showPanel()
    }

    private fun createNotification() {
        val channelId = "overlay_channel"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Floating Overlay",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val notification = Notification.Builder(this, channelId)
            .setContentTitle("FloatingOverlay")
            .setContentText("Panel çalışıyor")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()

        startForeground(1, notification)
    }

    private fun showPanel() {
        if (panel != null) return

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(3, 3, 3, 3)
            setBackgroundColor(green)
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 10, 10, 10)
            setBackgroundColor(dark)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(5, 5, 5, 5)
            setBackgroundColor(gray)
        }

        val title = TextView(this).apply {
            text = "KYS PANEL"
            textSize = 17f
            setTextColor(green)
            layoutParams = LinearLayout.LayoutParams(
                0,
                45,
                1f
            )
            gravity = Gravity.CENTER_VERTICAL
        }

        val minimize = Button(this).apply {
            text = "−"
            setOnClickListener {
                toggleMinimize()
            }
        }

        val close = Button(this).apply {
            text = "X"
            setOnClickListener {
                stopSelf()
            }
        }

        header.addView(title)
        header.addView(minimize)
        header.addView(close)

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(5, 12, 5, 5)
        }

        fun showTab(name: String) {
            content.removeAllViews()

            val heading = TextView(this).apply {
                text = name
                textSize = 19f
                setTextColor(green)
            }

            content.addView(heading)

            val features = when (name) {
                "Genel" -> listOf(
                    "Durum",
                    "Panel ayarları",
                    "Bilgi"
                )

                "Farmbot" -> listOf(
                    "Aura",
                    "Berserk",
                    "Boss",
                    "Horse",
                    "Loot",
                    "Metin",
                    "Potion"
                )

                else -> listOf(
                    "Level ayarları",
                    "Otomatik kontrol",
                    "Durum"
                )
            }

            features.forEach { feature ->
                val button = Button(this).apply {
                    text = "$feature   KAPALI"

                    setOnClickListener {
                        val active = tag != true
                        tag = active

                        text = "$feature   ${
                            if (active) "AÇIK" else "KAPALI"
                        }"
                    }
                }

                content.addView(
                    button,
                    LinearLayout.LayoutParams(
                        -1,
                        48
                    )
                )
            }
        }

        listOf("Genel", "Farmbot", "LevelBot").forEach { name ->
            val tab = Button(this).apply {
                text = name
                textSize = 10f
                setOnClickListener {
                    showTab(name)
                }
            }

            tabs.addView(
                tab,
                LinearLayout.LayoutParams(
                    0,
                    48,
                    1f
                )
            )
        }

        container.addView(header)
        container.addView(tabs)
        container.addView(content)

        root.addView(container)

        val params = WindowManager.LayoutParams(
            dp(310),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 30
            y = 150
        }

        header.setOnTouchListener(object : View.OnTouchListener {

            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f

            override fun onTouch(
                view: View,
                event: MotionEvent
            ): Boolean {

                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        params.x =
                            startX + (event.rawX - touchX).toInt()

                        params.y =
                            startY + (event.rawY - touchY).toInt()

                        windowManager.updateViewLayout(root, params)
                        return true
                    }
                }

                return false
            }
        })

        panel = root
        windowManager.addView(root, params)

        showTab("Genel")
    }

    private fun toggleMinimize() {
        val root = panel ?: return

        if (root.childCount == 0) return

        val container = root.getChildAt(0) as LinearLayout

        for (i in 1 until container.childCount) {
            val child = container.getChildAt(i)
            child.visibility =
                if (minimized) View.VISIBLE else View.GONE
        }

        minimized = !minimized
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        panel?.let {
            windowManager.removeView(it)
        }

        panel = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
