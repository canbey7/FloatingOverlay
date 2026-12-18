
package com.floatingoverlay

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import android.view.Gravity

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(30, 30, 30, 30)
            setBackgroundColor(Color.rgb(18, 20, 22))
        }

        val title = TextView(this).apply {
            text = "FLOATING OVERLAY"
            textSize = 25f
            setTextColor(Color.GREEN)
            gravity = Gravity.CENTER
        }

        val button = Button(this).apply {
            text = "PANELİ BAŞLAT"
            setOnClickListener {
                startOverlay()
            }
        }

        layout.addView(title)
        layout.addView(button)

        setContentView(layout)
    }

    private fun startOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        }

        val serviceIntent = Intent(this, OverlayService::class.java)

        startForegroundService(serviceIntent)
    }

    override fun onResume() {
        super.onResume()
    }
}
