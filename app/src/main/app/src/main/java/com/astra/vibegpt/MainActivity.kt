package com.astra.vibegpt

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val screen = TextView(this).apply {
            text = "✦ ASTRA 6.5 ✦\n\nТВОЯ ВСЕЛЕННАЯ ИИ\n\nСкоро здесь появится твой ИИ!"
            textSize = 23f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(13, 7, 30))
            setPadding(30, 30, 30, 30)
        }

        setContentView(screen)
    }
}
