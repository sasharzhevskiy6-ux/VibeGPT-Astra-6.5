package com.astra.vibegpt

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.content.Context
import android.content.res.ColorStateList
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val bg = Color.rgb(10, 7, 24)
    private val panel = Color.rgb(25, 18, 45)
    private val purple = Color.rgb(185, 137, 255)
    private val white = Color.rgb(245, 241, 255)
    private val prefs by lazy { getSharedPreferences("astra_settings", Context.MODE_PRIVATE) }
    private val history = mutableListOf<Pair<String, String>>()
    private lateinit var messages: LinearLayout
    private lateinit var input: EditText
    private lateinit var send: Button
    private lateinit var status: TextView
    private lateinit var scroll: ScrollView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showChat()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun showChat() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "✦ ASTRA"
            textSize = 25f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(purple)
        }
        header.addView(brand, LinearLayout.LayoutParams(0, dp(52), 1f))
        val settings = Button(this).apply {
            text = "⚙"
            textSize = 18f
            setTextColor(white)
            backgroundTintList = ColorStateList.valueOf(panel)
            setOnClickListener { showSettings() }
        }
        header.addView(settings, LinearLayout.LayoutParams(dp(52), dp(44)))
        root.addView(header)

        status = TextView(this).apply {
            text = if (apiKey().isBlank()) "Собственный чат ASTRA · добавь API-ключ в настройках" else "ASTRA · готова к работе"
            textSize = 12f
            setTextColor(Color.LTGRAY)
            setPadding(0, 0, 0, dp(8))
        }
        root.addView(status)

        scroll = ScrollView(this).apply { isFillViewport = true }
        messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(8), dp(2), dp(12))
        }
        scroll.addView(messages)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(5), dp(4), dp(5))
            background = rounded(panel, dp(18))
        }
        input = EditText(this).apply {
            hint = "Напиши ASTRA…"
            setHintTextColor(Color.GRAY)
            setTextColor(white)
            textSize = 16f
            setPadding(dp(10), dp(8), dp(6), dp(8))
            setBackgroundColor(Color.TRANSPARENT)
            minLines = 1
            maxLines = 4
            imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEND) { sendMessage(); true } else false
            }
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        send = Button(this).apply {
            text = "➤"
            textSize = 20f
            setTextColor(Color.WHITE)
            backgroundTintList = ColorStateList.valueOf(Color.rgb(112, 65, 190))
            setOnClickListener { sendMessage() }
        }
        composer.addView(send, LinearLayout.LayoutParams(dp(52), dp(48)))
        root.addView(composer)
        setContentView(root)

        addBubble("assistant", "Привет! Я ASTRA — твой ИИ-помощник. Это отдельный интерфейс приложения, не сайт ChatGPT. Чтобы получать ответы, открой ⚙ и добавь ключ Google AI Studio.")
    }

    private fun rounded(color: Int, radius: Int) = android.graphics.drawable.GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun addBubble(role: String, text: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (role == "user") Gravity.END else Gravity.START
            setPadding(dp(2), dp(5), dp(2), dp(5))
        }
        val label = TextView(this).apply {
            this.text = if (role == "user") "ТЫ" else "✦ ASTRA"
            textSize = 10f
            setTextColor(if (role == "user") Color.LTGRAY else purple)
            setPadding(dp(10), 0, dp(10), dp(4))
        }
        val bubble = TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(white)
            setPadding(dp(13), dp(11), dp(13), dp(11))
            background = rounded(if (role == "user") Color.rgb(69, 43, 105) else panel, dp(16))
        }
        row.addView(label)
        row.addView(bubble, LinearLayout.LayoutParams(-1, -2).apply {
            if (role == "user") width = (resources.displayMetrics.widthPixels * 0.82f).toInt()
        })
        messages.addView(row)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun sendMessage() {
        val prompt = input.text.toString().trim()
        if (prompt.isEmpty()) return
        if (apiKey().isBlank()) {
            showSettings()
            Toast.makeText(this, "Сначала добавь API-ключ", Toast.LENGTH_LONG).show()
            return
        }
        input.setText("")
        history.add("user" to prompt)
        addBubble("user", prompt)
        setBusy(true)
        status.text = "ASTRA думает…"
        thread {
            try {
                val answer = askGemini(prompt)
                runOnUiThread {
                    history.add("assistant" to answer)
                    addBubble("assistant", answer)
                    status.text = "ASTRA · подключена"
                    setBusy(false)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    val message = e.message ?: "Неизвестная ошибка"
                    addBubble("assistant", "Не удалось получить ответ: $message")
                    status.text = "Ошибка подключения"
                    setBusy(false)
                }
            }
        }
    }

    private fun setBusy(busy: Boolean) {
        send.isEnabled = !busy
        input.isEnabled = !busy
        send.alpha = if (busy) 0.5f else 1f
    }

    private fun apiKey() = prefs.getString("gemini_key", "") ?: ""

    private fun askGemini(prompt: String): String {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + apiKey())
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 60000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        val contents = JSONArray()
        val recent = history.takeLast(12)
        for ((role, text) in recent) {
            contents.put(JSONObject()
                .put("role", if (role == "assistant") "model" else "user")
                .put("parts", JSONArray().put(JSONObject().put("text", text))))
        }
        val body = JSONObject().put("contents", contents)
        connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val response = stream.bufferedReader().use { it.readText() }
        connection.disconnect()
        if (code !in 200..299) {
            val detail = try { JSONObject(response).optJSONObject("error")?.optString("message") } catch (_: Exception) { null }
            throw Exception(detail ?: "HTTP $code")
        }
        val json = JSONObject(response)
        return json.getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
    }

    private fun showSettings() {
        val field = EditText(this).apply {
            hint = "Вставь ключ Google AI Studio"
            setText(apiKey())
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(TextView(this@MainActivity).apply {
                text = "Ключ хранится локально на телефоне. Получить бесплатный ключ можно в Google AI Studio."
                setTextColor(white)
                textSize = 14f
            })
            addView(field)
        }
        AlertDialog.Builder(this)
            .setTitle("Настройки ASTRA")
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                prefs.edit().putString("gemini_key", field.text.toString().trim()).apply()
                status.text = if (apiKey().isBlank()) "Добавь API-ключ для начала чата" else "ASTRA · ключ сохранён"
                Toast.makeText(this, "Настройки сохранены", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Получить ключ") { _, _ ->
                try { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://aistudio.google.com/apikey"))) } catch (_: Exception) {}
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
}
