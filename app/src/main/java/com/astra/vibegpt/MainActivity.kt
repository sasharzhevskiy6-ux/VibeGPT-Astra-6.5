package com.astra.vibegpt

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
            setBackgroundColor(Color.rgb(13, 7, 30))
        }

        val title = TextView(this).apply {
            text = "✦ ASTRA ✦"
            textSize = 34f
            setTextColor(Color.rgb(210, 170, 255))
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "VIBEGPT 6.5\n\nТВОЯ ВСЕЛЕННАЯ ИИ"
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 0)
        }
        val note = TextView(this).apply {
            text = "Добро пожаловать в ASTRA"
            textSize = 14f
            setTextColor(Color.rgb(180, 160, 210))
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 0)
        }
        root.addView(title)
        root.addView(subtitle)
        root.addView(note)
        setContentView(root)
    }
}
