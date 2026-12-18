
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
import kotlin.math.abs

class OverlayService : Service() {

    private lateinit var wm: WindowManager

    private var panel: LinearLayout? = null
    private var bubble: TextView? = null

    private var selectedTab = "Genel"

    private lateinit var panelParams: WindowManager.LayoutParams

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
        val channelId = "floating_channel"

        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                channelId,
                "Floating Overlay",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, channelId)
        } else {
            Notification.Builder(this)
        }

        val notification = builder
            .setContentTitle("FloatingOverlay")
            .setContentText("Panel aktif")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()

        startForeground(1, notification)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun makeBackground(
        color: Int,
        stroke: Int = Color.TRANSPARENT,
        radius: Int = 9
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()

            if (stroke != Color.TRANSPARENT) {
                setStroke(dp(1), stroke)
            }
        }
    }

    private fun makeText(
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

    // ANA PANEL
    private fun createPanel() {

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(2))
            background = makeBackground(dark, green)
        }

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(9), dp(9), dp(9), dp(9))
            background = makeBackground(dark)
        }

        // HEADER
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(5), dp(5), dp(5))
            background = makeBackground(card)
        }

        val title = makeText("KYS PANEL", 17f, green).apply {
            gravity = Gravity.CENTER_VERTICAL
        }

        val minimize = makeText("−", 24f, green).apply {
            background = makeBackground(gray)
            setOnClickListener {
                showBubble()
            }
        }

        val close = makeText("×", 24f, Color.RED).apply {
            background = makeBackground(gray)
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

        // SEKME ALANI
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, dp(8))
        }

        // İÇERİK ALANI
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        fun showTab(name: String) {

            selectedTab = name

            tabs.removeAllViews()
            content.removeAllViews()

            val tabNames = listOf(
                "Genel",
                "Farmbot",
                "LevelBot"
            )

            tabNames.forEach { tabName ->

                val tab = makeText(
                    tabName,
                    11f,
                    if (tabName == name) green else Color.LTGRAY
                ).apply {

                    background = makeBackground(
                        if (tabName == name) card else dark,
                        if (tabName == name) green else gray
                    )

                    setOnClickListener {
                        showTab(tabName)
                    }
                }

                tabs.addView(
                    tab,
                    LinearLayout.LayoutParams(
                        0,
                        dp(43),
                        1f
                    ).apply {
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
                    background = makeBackground(card, gray)
                    setPadding(dp(3), dp(5), dp(3), dp(5))
                }

                feature.addView(
                    makeText(item.first, 25f, green)
                )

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

                val gridParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(76)

                    columnSpec = GridLayout.spec(
                        GridLayout.UNDEFINED,
                        1f
                    )

                    setMargins(
                        dp(3),
                        dp(3),
                        dp(3),
                        dp(3)
                    )
                }

                grid.addView(feature, gridParams)
            }

            content.addView(grid)
        }

        body.addView(header)
        body.addView(tabs)
        body.addView(content)

        outer.addView(body)

        panelParams = WindowManager.LayoutParams(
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

        // PANELİ SÜRÜKLE
        header.setOnTouchListener(
            object : View.OnTouchListener {

                var startX = 0
                var startY = 0
                var touchX = 0f
                var touchY = 0f

                override fun onTouch(
                    view: View,
                    event: MotionEvent
                ): Boolean {

                    when (event.action) {

                        MotionEvent.ACTION_DOWN -> {
                            startX = panelParams.x
                            startY = panelParams.y

                            touchX = event.rawX
                            touchY = event.rawY

                            return true
                        }

                        MotionEvent.ACTION_MOVE -> {

                            panelParams.x =
                                startX + (event.rawX - touchX).toInt()

                            panelParams.y =
                                startY + (event.rawY - touchY).toInt()

                            wm.updateViewLayout(
                                outer,
                                panelParams
                            )

                            return true
                        }
                    }

                    return false
                }
            }
        )

        panel = outer

        showTab(selectedTab)

        wm.addView(outer, panelParams)
    }

    // KÜÇÜK YÜZEN SİMGE
    private fun showBubble() {

        val oldPanel = panel ?: return

        if (!oldPanel.isAttachedToWindow) return

        wm.removeView(oldPanel)

        if (bubble?.isAttachedToWindow == true) return

        val icon = makeText(
            "K",
            22f,
            Color.BLACK
        ).apply {
            background = makeBackground(
                green,
                Color.WHITE,
                50
            )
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
            x = panelParams.x
            y = panelParams.y
        }

        // SİMGEYİ SÜRÜKLE VEYA DOKUN
        icon.setOnTouchListener(
            object : View.OnTouchListener {

                var startX = 0
                var startY = 0
                var touchX = 0f
                var touchY = 0f
                var moved = false

                override fun onTouch(
                    view: View,
                    event: MotionEvent
                ): Boolean {

                    when (event.action) {

                        MotionEvent.ACTION_DOWN -> {
                            startX = bubbleParams.x
                            startY = bubbleParams.y

                            touchX = event.rawX
                            touchY = event.rawY

                            moved = false

                            return true
                        }

                        MotionEvent.ACTION_MOVE -> {

                            val dx =
                                (event.rawX - touchX).toInt()

                            val dy =
                                (event.rawY - touchY).toInt()

                            if (
                                abs(dx) > dp(5) ||
                                abs(dy) > dp(5)
                            ) {
                                moved = true
                            }

                            bubbleParams.x = startX + dx
                            bubbleParams.y = startY + dy

                            wm.updateViewLayout(
                                icon,
                                bubbleParams
                            )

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
            }
        )

        bubble = icon

        wm.addView(icon, bubbleParams)
    }

    // PANELİ YENİDEN AÇ
    private fun showPanel() {

        val oldBubble = bubble

        if (oldBubble != null) {
            if (oldBubble.isAttachedToWindow) {
                wm.removeView(oldBubble)
            }
        }

        bubble = null

        val currentPanel = panel ?: return

        if (!currentPanel.isAttachedToWindow) {
            wm.addView(currentPanel, panelParams)
        }
    }

    override fun onDestroy() {

        panel?.let {
            if (it.isAttachedToWindow) {
                wm.removeView(it)
            }
        }

        bubble?.let {
            if (it.isAttachedToWindow) {
                wm.removeView(it)
            }
        }

        panel = null
        bubble = null

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
