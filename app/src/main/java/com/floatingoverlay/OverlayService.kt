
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

    private var panel: LinearLayout? = null
    private var bubble: TextView? = null

    private var minimized = false
    private var selectedTab = "Genel"

    private lateinit var params: WindowManager.LayoutParams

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
                id,
                "Floating Overlay",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, id)
        } else {
            Notification.Builder(this)
        }

        startForeground(
            1,
            builder
                .setContentTitle("FloatingOverlay")
                .setContentText("Panel aktif")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build()
        )
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    private fun bg(
        color: Int,
        stroke: Int = Color.TRANSPARENT,
        radius: Int = 9
    ) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()

        if (stroke != Color.TRANSPARENT) {
            setStroke(dp(1), stroke)
        }
    }

    private fun makeText(
        value: String,
        size: Float,
        color: Int
    ) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private fun createPanel() {

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(2))
            background = bg(dark, green)
        }

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(9), dp(9), dp(9), dp(9))
            background = bg(dark)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(5), dp(5), dp(5))
            background = bg(card)
        }

        val title = makeText("KYS PANEL", 17f, green).apply {
            gravity = Gravity.CENTER_VERTICAL
        }

        val minimize = makeText("−", 24f, green).apply {
            background = bg(gray)
            setOnClickListener {
                showBubble()
            }
        }

        val close = makeText("×", 24f, Color.RED).apply {
            background = bg(gray)
            setOnClickListener {
                stopSelf()
            }
        }

        header.addView(
            title,
            LinearLayout.LayoutParams(0, dp(44), 1f)
        )

        header.addView(
            minimize,
            LinearLayout.LayoutParams(dp(43), dp(40)).apply {
                marginEnd = dp(5)
            }
        )

        header.addView(
            close,
            LinearLayout.LayoutParams(dp(43), dp(40))
        )

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, dp(8))
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        fun showTab(name: String) {
            selectedTab = name
            tabs.removeAllViews()
            content.removeAllViews()

            listOf("Genel", "Farmbot", "LevelBot").forEach {
                val tab = makeText(
                    it,
                    11f,
                    if (it == name) green else Color.LTGRAY
                ).apply {
                    background = bg(
                        if (it == name) card else dark,
                        if (it == name) green else gray
                    )

                    setOnClickListener {
                        showTab(it)
                    }
                }

                tabs.addView(
                    tab,
                    LinearLayout.LayoutParams(0, dp(43), 1f).apply {
                        marginEnd = dp(4)
                    }
                )
            }

            val heading = makeText(name, 19f, green).apply {
                gravity = Gravity.CENTER_VERTICAL
            }

            content.addView(
                heading,
                LinearLayout.LayoutParams(-1, dp(43))
            )

            val items = when (name) {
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
            }

            items.forEach { item ->

                val feature = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = bg(card, gray)
                    setPadding(dp(3), dp(5), dp(3), dp(5))
                }

                feature.addView(makeText(item.first, 25f, green))
                feature.addView(
                    makeText(item.second, 10f, Color.WHITE)
                )

                feature.setOnClickListener {
                    Toast.makeText(
                        this@OverlayService,
                        "${item.second}: Arayüz prototipi",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                val lp = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(76)
                    columnSpec = GridLayout.spec(
                        GridLayout.UNDEFINED, 1f
                    )
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }

                grid.addView(feature, lp)
            }

            content.addView(grid)
        }

        body.addView(header)
        body.addView(tabs)
        body.addView(content)
        outer.addView(body)

        params = WindowManager.LayoutParams(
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

            override fun onTouch(
                v: View,
                e: MotionEvent
            ): Boolean {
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

        panel = outer
        showTab(selectedTab)
        wm.addView(outer, params)
    }

    // Küçük simgeyi göster
    private fun showBubble() {

        val oldPanel = panel

        if (oldPanel != null && oldPanel.isAttachedToWindow) {
            wm.removeView(oldPanel)
        }

        if (bubble != null && bubble!!.isAttachedToWindow) return

        val icon = makeText("K", 22f, Color.BLACK).apply {
            background = bg(green, Color.WHITE, 50)
            elevation = dp(8).toFloat()
        }

        val bubbleParams = WindowManager.LayoutParams(
            dp(56),
            dp(56),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = params.x
            y = params.y
        }

        icon.setOnTouchListener(object : View.OnTouchListener {

            var sx = 0
            var sy = 0
            var tx = 0f
            var ty = 0f
            var moved = false

            override fun onTouch(
                v: View,
                e: MotionEvent
            ): Boolean {

                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        sx = bubbleParams.x
                        sy = bubbleParams.y
                        tx = e.rawX
                        ty = e.rawY
                        moved = false
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX - tx).toInt()
                        val dy = (e.rawY - ty).toInt()

                        if (kotlin.math.abs(dx) > dp(5) ||
                            kotlin.math.abs(dy) > dp(5)) {
                            moved = true
                        }

                        bubbleParams.x = sx + dx
                        bubbleParams.y = sy + dy

                        wm.updateViewLayout(icon, bubbleParams)
                        return true
                    }

                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            showPanel()
                        }
                        return true
                    }
                }

                return true
            }
        })

        bubble = icon
        wm.addView(icon, bubbleParams)
    }

    // Paneli yeniden göster
    private fun showPanel() {

        val oldBubble = bubble

        if (oldBubble != null && oldBubble.isAttachedToWindow) {
            wm.removeView(oldBubble)
        }

        bubble = null

        val currentPanel = panel

        if (currentPanel != null && !currentPanel.isAttachedToWindow) {
            wm.addView(currentPanel, params)
        }
    }

    override fun onDestroy() {

        panel?.let {
            if (it.isAttachedToWindow) wm.removeView(it)
        }

        bubble?.let {
            if (it.isAttachedToWindow) wm.removeView(it)
        }

        panel = null
        bubble = null

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
