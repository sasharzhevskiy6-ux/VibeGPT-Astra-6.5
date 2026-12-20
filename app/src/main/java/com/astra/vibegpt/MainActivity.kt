package com.astra.vibegpt

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.*
import android.text.InputType
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val purple = Color.rgb(190, 145, 255)
    private val bg = Color.rgb(13, 7, 30)
    private val messages = JSONArray()
    private lateinit var chat: LinearLayout
    private lateinit var input: EditText
    private lateinit var status: TextView
    private val executor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showChat()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun showChat() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(16), dp(14), dp(16), dp(12))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "✦ ASTRA  ·  VIBEGPT 6.5"
            textSize = 20f
            setTextColor(purple)
            typeface = Typeface.DEFAULT_BOLD
        }
        val settings = Button(this).apply {
            text = "⚙"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(65, 35, 100))
            setOnClickListener { showSettings() }
        }
        header.addView(brand, LinearLayout.LayoutParams(0, dp(52), 1f))
        header.addView(settings, LinearLayout.LayoutParams(dp(52), dp(48)))
        root.addView(header)

        status = TextView(this).apply {
            text = if (apiKey().isBlank()) "Добавь бесплатный API-ключ Gemini в настройках, чтобы начать" else "Твоя вселенная ИИ"
            textSize = 12f
            setTextColor(Color.LTGRAY)
            setPadding(0, 0, 0, dp(10))
        }
        root.addView(status)

        val scroll = ScrollView(this).apply { isFillViewport = true }
        chat = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM
            setPadding(0, dp(8), 0, dp(12))
        }
        scroll.addView(chat)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        if (messages.length() == 0) addBubble("Привет! Я ASTRA. Напиши мне, и мы начнём.", false)

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        input = EditText(this).apply {
            hint = "Напиши сообщение..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 16f
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setBackgroundColor(Color.rgb(39, 25, 58))
            imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEND) { sendMessage(); true } else false
            }
        }
        val send = Button(this).apply {
            text = "➤"
            textSize = 20f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(105, 55, 160))
            setOnClickListener { sendMessage() }
        }
        composer.addView(input, LinearLayout.LayoutParams(0, dp(54), 1f))
        composer.addView(send, LinearLayout.LayoutParams(dp(58), dp(54)))
        root.addView(composer)
        setContentView(root)
    }

    private fun addBubble(text: String, user: Boolean) {
        val bubble = TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(11), dp(14), dp(11))
            setBackgroundColor(if (user) Color.rgb(76, 43, 112) else Color.rgb(37, 27, 53))
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (user) Gravity.END else Gravity.START
            setPadding(0, dp(5), 0, dp(5))
            addView(bubble, LinearLayout.LayoutParams(-2, -2).apply { width = (resources.displayMetrics.widthPixels * 0.78f).toInt() })
        }
        chat.addView(row)
    }

    private fun sendMessage() {
        val prompt = input.text.toString().trim()
        if (prompt.isEmpty()) return
        if (apiKey().isBlank()) {
            Toast.makeText(this, "Сначала добавь API-ключ Grok в ⚙", Toast.LENGTH_LONG).show()
            showSettings()
            return
        }
        input.setText("")
        addBubble(prompt, true)
        val userMsg = JSONObject().put("role", "user").put("content", prompt)
        messages.put(userMsg)
        status.text = "ASTRA думает..."
        input.isEnabled = false
        executor.execute {
            try {
                val encodedKey = java.net.URLEncoder.encode(apiKey(), "UTF-8")
                val connection = (URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=$encodedKey").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 60000
                    setRequestProperty("Content-Type", "application/json")
                    doOutput = true
                }
                val contents = JSONArray()
                for (i in 0 until messages.length()) {
                    val item = messages.getJSONObject(i)
                    val role = if (item.optString("role") == "assistant") "model" else "user"
                    val parts = JSONArray().put(JSONObject().put("text", item.optString("content")))
                    contents.put(JSONObject().put("role", role).put("parts", parts))
                }
                val body = JSONObject()
                    .put("contents", contents)
                    .put("generationConfig", JSONObject().put("temperature", 0.7))
                OutputStreamWriter(connection.outputStream).use { it.write(body.toString()) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val response = stream.bufferedReader().use { it.readText() }
                if (code !in 200..299) throw Exception("API $code: " + response.take(300))
                val answer = JSONObject(response).getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
                messages.put(JSONObject().put("role", "assistant").put("content", answer))
                runOnUiThread {
                    addBubble(answer, false)
                    status.text = "На связи · Gemini"
                    input.isEnabled = true
                }
                connection.disconnect()
            } catch (e: Exception) {
                if (messages.length() > 0) messages.remove(messages.length() - 1)
                runOnUiThread {
                    addBubble("Не удалось получить ответ: ${e.message ?: "проверь интернет и API-ключ"}", false)
                    status.text = "Ошибка соединения"
                    input.isEnabled = true
                }
            }
        }
    }

    private fun apiKey(): String = getSharedPreferences("astra", MODE_PRIVATE).getString("gemini_key", "") ?: ""

    private fun showSettings() {
        val field = EditText(this).apply {
            hint = "Вставь API-ключ Google Gemini"
            setText(apiKey())
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle("Настройки ASTRA")
            .setMessage("Ключ хранится локально на этом телефоне. Не отправляй его в чат и не публикуй.")
            .setView(field)
            .setPositiveButton("Сохранить") { _, _ ->
                getSharedPreferences("astra", MODE_PRIVATE).edit().putString("gemini_key", field.text.toString().trim()).apply()
                status.text = if (apiKey().isBlank()) "Добавь API-ключ Grok" else "Ключ сохранён · можно писать"
                Toast.makeText(this, "Сохранено", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }
}
