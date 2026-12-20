
package com.astra.vibegpt

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.EditText
import android.widget.Button

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
        subtitle.textSize = 15f
        subtitle.setTextColor(Color.WHITE)
        subtitle.gravity = Gravity.CENTER

        val input = EditText(this)
        input.hint = "Напиши сообщение ASTRA..."
        input.setTextColor(Color.WHITE)
        input.setHintTextColor(Color.LTGRAY)

        val button = Button(this)
        button.text = "ОТПРАВИТЬ"

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(input)
        layout.addView(button)

        setContentView(layout)
    }
}
