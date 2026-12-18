
package com.floatingoverlay

import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.*

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private var root: LinearLayout? = null
    private var minimized = false

    private val green = Color.rgb(0, 255, 125)
    private val dark = Color.rgb(12, 15, 17)
    private val card = Color.rgb(25, 30, 33)
    private val gray = Color.rgb(55, 62, 68)

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        notification()
        createPanel()
    }

    private fun notification() {
        val id = "floating_channel"

        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                id, "Floating Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val n = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, id)
        } else {
            Notification.Builder(this)
        }.setContentTitle("FloatingOverlay")
            .setContentText("Panel aktif")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()

        startForeground(1, n)
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    private fun background(
        color: Int,
        stroke: Int = Color.TRANSPARENT
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(9).toFloat()
            if (stroke != Color.TRANSPARENT) {
                setStroke(dp(1), stroke)
            }
        }
    }

    private fun text(
        value: String,
        size: Float,
        color: Int
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }

    private fun createPanel() {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(2))
            background = background(dark, green)
        }

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(9), dp(9), dp(9), dp(9))
            background = background(dark)
        }

        // HEADER
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(5), dp(5), dp(5))
            background = background(card)
        }

        val title = text("KYS PANEL", 17f, green)
        title.gravity = Gravity.CENTER_VERTICAL

        val minimize = text("−", 24f, green).apply {
            background = background(gray)
        }

        val close = text("×", 24f, Color.RED).apply {
            background = background(gray)
        }

        header.addView(title,
            LinearLayout.LayoutParams(0, dp(44), 1f))
        header.addView(minimize,
            LinearLayout.LayoutParams(dp(43), dp(40)).apply {
                marginEnd = dp(5)
            })
        header.addView(close,
            LinearLayout.LayoutParams(dp(43), dp(40)))

        // TABS
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, dp(8))
        }

        // CONTENT
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val tabNames = listOf("Genel", "Farmbot", "LevelBot")

        fun showTab(selected: String) {
            tabs.removeAllViews()
            content.removeAllViews()

            tabNames.forEach { name ->
                val selectedTab = name == selected

                val tab = text(
                    name,
                    11f,
                    if (selectedTab) green else Color.LTGRAY
                ).apply {
                    background = background(
                        if (selectedTab) card else dark,
                        if (selectedTab) green else gray
                    )
                    setOnClickListener {
                        showTab(name)
                    }
                }

                tabs.addView(
                    tab,
                    LinearLayout.LayoutParams(
                        0, dp(43), 1f
                    ).apply {
                        marginEnd = dp(4)
                    }
                )
            }

            val heading = text(selected, 19f, green)
            heading.gravity = Gravity.CENTER_VERTICAL

            content.addView(
                heading,
                LinearLayout.LayoutParams(-1, dp(43))
            )

            val items = when (selected) {
                "Genel" -> listOf(
                    "⚙" to "Ayarlar",
                    "↻" to "Yenile",
                    "◉" to "Görünüm"
                )

                "Farmbot" -> listOf(
                    "✉" to "Loot",
                    "♨" to "Aura",
                    "⚔" to "Berserk",
                    "♞" to "Horse",
                    "◆" to "Boss",
                    "▦" to "Metin",
                    "✚" to "Potion"
                )

                else -> listOf(
                    "↑" to "Level",
                    "◷" to "Zaman",
                    "⚙" to "Ayarlar"
                )
            }

            val grid = GridLayout(this).apply {
                columnCount = 3
                useDefaultMargins = false
            }

            items.forEach { item ->
                val feature = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = background(card, gray)
                    setPadding(dp(3), dp(5), dp(3), dp(5))
                }

                val icon = text(item.first, 25f, green)
                val label = text(item.second, 10f, Color.WHITE)

                feature.addView(icon)
                feature.addView(label)

                feature.setOnClickListener {
                    Toast.makeText(
                        this@OverlayService,
                        "${item.second}: Arayüz prototipi",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                val params = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(76)
                    columnSpec = GridLayout.spec(
                        GridLayout.UNDEFINED, 1f
                    )
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }

                grid.addView(feature, params)
            }

            content.addView(grid)
        }

        body.addView(header)
        body.addView(tabs)
        body.addView(content)
        outer.addView(body)

        val params = WindowManager.LayoutParams(
            dp(310),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(15)
            y = dp(120)
        }

        header.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0
            var sy = 0
            var tx = 0f
            var ty = 0f

            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        sx = params.x
                        sy = params.y
                        tx = e.rawX
                        ty = e.rawY
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        params.x = sx + (e.rawX - tx).toInt()
                        params.y = sy + (e.rawY - ty).toInt()
                        wm.updateViewLayout(outer, params)
                        return true
                    }
                }
                return false
            }
        })

        minimize.setOnClickListener {
            minimized = !minimized
            tabs.visibility =
                if (minimized) View.GONE else View.VISIBLE
            content.visibility =
                if (minimized) View.GONE else View.VISIBLE
        }

        close.setOnClickListener {
            stopSelf()
        }

        root = outer
        wm.addView(outer, params)

        showTab("Genel")
    }

    override fun onDestroy() {
        root?.let {
            if (it.isAttachedToWindow) {
                wm.removeView(it)
            }
        }
        root = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
