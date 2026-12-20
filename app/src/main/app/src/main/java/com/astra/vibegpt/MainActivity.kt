
package com.astra.vibegpt

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ScrollView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            val layout = LinearLayout(this)
            layout.orientation = LinearLayout.VERTICAL
            layout.gravity = Gravity.CENTER
            layout.setPadding(30, 30, 30, 30)
            layout.setBackgroundColor(Color.rgb(13, 7, 30))

            val title = TextView(this)
            title.text = "✦ ASTRA 6.5 ✦"
            title.textSize = 34f
            title.setTextColor(Color.rgb(190, 130, 255))
            title.gravity = Gravity.CENTER

            val subtitle = TextView(this)
            subtitle.text = "ТВОЯ ВСЕЛЕННАЯ ИИ"
            subtitle.textSize = 17f
            subtitle.setTextColor(Color.WHITE)
            subtitle.gravity = Gravity.CENTER

            layout.addView(title)
            layout.addView(subtitle)

            setContentView(layout)

        } catch (e: Exception) {
            val error = TextView(this)
            error.setTextColor(Color.WHITE)
            error.textSize = 16f
            error.text = "Ошибка ASTRA:\n${e.javaClass.name}\n${e.message}"
            error.setPadding(30, 30, 30, 30)

            setContentView(ScrollView(this).apply {
                setBackgroundColor(Color.BLACK)
                addView(error)
            })
        }
    }
}
