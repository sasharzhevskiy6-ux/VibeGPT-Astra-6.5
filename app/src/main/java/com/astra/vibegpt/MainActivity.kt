package com.astra.vibegpt

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Color
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val bg = Color.rgb(9, 8, 19)
    private val panel = Color.rgb(23, 19, 39)
    private val panel2 = Color.rgb(32, 25, 52)
    private val purple = Color.rgb(153, 110, 255)
    private val pink = Color.rgb(255, 91, 178)
    private val white = Color.rgb(247, 243, 255)
    private val muted = Color.rgb(164, 154, 184)
    private val prefs by lazy { getSharedPreferences("astra_settings", Context.MODE_PRIVATE) }
    private val history = mutableListOf<Pair<String, String>>()
    private var adultMode = false
    private var selectedProvider = "groq"
    private var currentPage = "home"
    private lateinit var root: LinearLayout
    private lateinit var messages: LinearLayout
    private lateinit var input: EditText
    private lateinit var send: Button
    private lateinit var status: TextView
    private lateinit var scroll: ScrollView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        restoreHistory()
        showHome()
    }

    private fun restoreHistory() {
        try {
            val array = JSONArray(prefs.getString("astra_chat_history", "[]") ?: "[]")
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val role = item.optString("role")
                val content = item.optString("content")
                if ((role == "user" || role == "assistant") && content.isNotBlank()) history.add(role to content)
            }
        } catch (_: Exception) { history.clear() }
    }

    private fun saveHistory() {
        try {
            val array = JSONArray()
            history.takeLast(100).forEach { (role, content) ->
                array.put(JSONObject().put("role", role).put("content", content))
            }
            prefs.edit().putString("astra_chat_history", array.toString()).apply()
        } catch (_: Exception) { }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int, stroke: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            setColor(color); cornerRadius = dp(radius).toFloat()
            if (stroke != 0) setStroke(dp(1), stroke)
        }

    private fun text(value: String, size: Float, color: Int = white, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            includeFontPadding = false
            letterSpacing = if (size <= 12f) 0.025f else 0.005f
            setLineSpacing(dp(2).toFloat(), 1.04f)
        }

    private fun base(title: String, subtitle: String? = null): LinearLayout {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(10))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(13, 9, 29), Color.rgb(8, 8, 19), Color.rgb(18, 10, 34)))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val logo = TextView(this).apply {
            text = "✦"; textSize = 25f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(174, 105, 255), Color.rgb(255, 91, 190))).apply {
                cornerRadius = dp(16).toFloat(); setStroke(dp(1), Color.rgb(207, 165, 255))
            }
            elevation = dp(7).toFloat()
        }
        val brandRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        brandRow.addView(logo, LinearLayout.LayoutParams(dp(46), dp(46)))
        brandRow.addView(text("ASTRA", 25f, white, true).apply {
            setPadding(dp(12), 0, 0, 0); letterSpacing = 0.12f
        })
        brand.addView(brandRow)
        if (subtitle != null) brand.addView(text(subtitle, 10f, Color.rgb(177, 158, 211)).apply {
            setPadding(dp(2), dp(5), 0, 0); letterSpacing = 0.10f
        })
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val gear = Button(this).apply {
            text = "⚙"; textSize = 19f; isAllCaps = false; setTextColor(white)
            background = rounded(Color.rgb(35, 25, 57), 16, Color.rgb(80, 57, 112))
            setOnClickListener { showSettings() }
        }
        header.addView(gear, LinearLayout.LayoutParams(dp(48), dp(46)))
        root.addView(header)
        root.addView(text(title, 25f, white, true).apply {
            setPadding(0, dp(20), 0, dp(4)); letterSpacing = -0.02f
        })
        setContentView(root)
        return root
    }

    private fun addNav() {
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(5), dp(5), dp(5), dp(5))
            background = rounded(Color.rgb(22, 17, 37), 20, Color.rgb(54, 41, 77))
            elevation = dp(5).toFloat()
        }
        val items = listOf("⌂\nГлавная" to "home", "✧\nЧат" to "chat",
            "▦\nИнструменты" to "tools", "◷\nИстория" to "history", "◉\nПрофиль" to "profile")
        items.forEach { (label, page) ->
            val selected = currentPage == page
            val item = TextView(this).apply {
                text = label; gravity = Gravity.CENTER; textSize = 10f; includeFontPadding = false
                setTextColor(if (selected) Color.rgb(225, 203, 255) else Color.rgb(143, 132, 165))
                background = if (selected) rounded(Color.rgb(72, 43, 111), 14) else null
                setPadding(dp(2), dp(8), dp(2), dp(8))
                setOnClickListener { when(page) {
                    "home" -> showHome(); "chat" -> showChat(); "tools" -> showTools()
                    "history" -> showHistory(); "profile" -> showProfile()
                } }
            }
            nav.addView(item, LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                setMargins(dp(2), 0, dp(2), 0)
            })
        }
        root.addView(nav, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) })
    }

    private fun addCard(parent: LinearLayout, title: String, desc: String, accent: Int = purple, action: () -> Unit) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(16), dp(17), dp(16))
            background = rounded(Color.rgb(25, 20, 42), 21, Color.rgb(61, 48, 86))
            isClickable = true; isFocusable = true; elevation = dp(2).toFloat()
            setOnClickListener { action() }
        }
        card.addView(text(title, 16f, accent, true))
        card.addView(text(desc, 12f, Color.rgb(170, 160, 190)).apply { setPadding(0, dp(7), 0, 0) })
        parent.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
    }

    private fun showHome() {
        currentPage = "home"
        base("Твоя вселенная ИИ", "ТВОЙ ПЕРСОНАЛЬНЫЙ ИИ-ПРОСТРАНСТВО")
        val scrollHome = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, dp(8)) }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(20), dp(27), dp(20), dp(27))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(35, 18, 83), Color.rgb(13, 30, 65), Color.rgb(48, 16, 66))).apply {
                cornerRadius = dp(25).toFloat(); setStroke(dp(1), Color.rgb(104, 70, 174))
            }
        }
        hero.addView(text("✦   N E B U L A   //   0 7", 11f, Color.rgb(119, 224, 255), true))
        hero.addView(text("ASTRA 7.0", 38f, white, true).apply { letterSpacing = 0.16f; setPadding(0, dp(7), 0, 0) })
        hero.addView(text("ТВОЯ ВСЕЛЕННАЯ ИСКУССТВЕННОГО ИНТЕЛЛЕКТА", 10f, Color.rgb(221, 179, 255), true).apply { setPadding(0, dp(3), 0, dp(10)) })
        hero.addView(text("🪐   Исследуй идеи. Создавай миры. Общайся с ИИ.", 12f, Color.rgb(204, 207, 240)))
        content.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) })
        content.addView(text("✧  КОСМИЧЕСКАЯ СТАНЦИЯ", 11f, Color.rgb(166, 139, 218), true).apply { letterSpacing = 0.10f; setPadding(2, dp(4), 0, dp(10)) })
        addCard(content, "◈  Нейросеть ASTRA", "Чат, идеи, анализ, код и помощь", purple) { showChat() }
        addCard(content, "▦  Инструменты", "Учёба, код, тексты и идеи", Color.rgb(115, 205, 255)) { showTools() }
        addCard(content, "✦  NEBULA ART · Генератор", "Машины, планеты, города и миры по описанию", pink) { showImageStudio() }
        addCard(content, "◈  ASTRA AFTER DARK · 18+", "Отдельное пространство для взрослых", pink) { showAfterDark() }
        addCard(content, "◷  История диалогов", "Вернись к своим предыдущим беседам", Color.rgb(140, 220, 180)) { showHistory() }
        scrollHome.addView(content)
        root.addView(scrollHome, LinearLayout.LayoutParams(-1, 0, 1f))
        addNav()
    }

    private fun showChat() {
        currentPage = "chat"
        base(if (adultMode) "ASTRA AFTER DARK" else "Твой ИИ-чат", if (adultMode) "ПРИВАТНЫЙ РЕЖИМ · 18+" else "ASTRA ONLINE · GROQ · FREE TIER")
        selectedProvider = prefs.getString("astra_provider", "groq") ?: "groq"
        status = text(providerStatus(), 11f, muted).apply {
            setPadding(0, dp(3), 0, dp(8))
            setOnClickListener { showModelPicker() }
        }
        root.addView(status)
        scroll = ScrollView(this).apply { isFillViewport = true }
        messages = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, dp(12)) }
        scroll.addView(messages)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(5), dp(5), dp(5)); background = rounded(panel2, 18)
        }
        input = EditText(this).apply {
            hint = if (adultMode) "Напиши в приватный чат…" else "Спроси что-нибудь…"
            setHintTextColor(muted); setTextColor(white); textSize = 15f
            setPadding(dp(10), dp(8), dp(5), dp(8)); setBackgroundColor(Color.TRANSPARENT)
            minLines = 1; maxLines = 4; imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, action, _ -> if (action == EditorInfo.IME_ACTION_SEND) { sendMessage(); true } else false }
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        send = Button(this).apply {
            text = "➤"; textSize = 19f; setTextColor(Color.WHITE)
            background = rounded(Color.rgb(112, 65, 190), 15)
            setOnClickListener { sendMessage() }
        }
        composer.addView(send, LinearLayout.LayoutParams(dp(50), dp(46)))
        root.addView(composer)
        addNav()
        addBubble("assistant", if (adultMode) "Ты вошёл в приватный режим ASTRA. Общение предназначено только для совершеннолетних и должно оставаться добровольным и уважительным." else "Привет! Я ASTRA. Напиши, чем могу помочь — с идеями, учёбой, кодом или повседневными задачами.")
        history.forEach { (role, content) -> addBubble(role, content) }
    }

    private fun addBubble(role: String, value: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (role == "user") Gravity.END else Gravity.START
            setPadding(0, dp(5), 0, dp(5))
        }
        row.addView(text(if (role == "user") "ТЫ" else if (adultMode) "✦ ASTRA · PRIVATE" else "✦ ASTRA", 10f, if (role == "user") muted else purple, true)
            .apply { setPadding(dp(8), 0, dp(8), dp(4)) })
        val bubble = text(value, 14f).apply {
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(if (role == "user") Color.rgb(67, 43, 98) else panel, 17)
        }
        row.addView(bubble, LinearLayout.LayoutParams(-1, -2).apply {
            if (role == "user") width = (resources.displayMetrics.widthPixels * .78f).toInt()
        })
        messages.addView(row)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun sendMessage() {
        val prompt = input.text.toString().trim()
        if (prompt.isEmpty()) return
        if (providerKey().isBlank()) { showSettings(); Toast.makeText(this, "Для выбранной модели нужен API-ключ", Toast.LENGTH_LONG).show(); return }
        input.setText(""); history.add("user" to prompt); saveHistory(); addBubble("user", prompt); setBusy(true)
        status.text = "ASTRA думает…"
        thread {
            try {
                val answer = askAssistant()
                runOnUiThread { history.add("assistant" to answer); saveHistory(); addBubble("assistant", answer); status.text = "● ASTRA · режим глубокого анализа"; setBusy(false) }
            } catch (e: Exception) {
                runOnUiThread { addBubble("assistant", "Не удалось получить ответ: ${e.message ?: "ошибка подключения"}"); status.text = "Проверь подключение и API-ключ"; setBusy(false) }
            }
        }
    }

    private fun setBusy(value: Boolean) { send.isEnabled = !value; input.isEnabled = !value; send.alpha = if (value) .5f else 1f }
    private fun apiKey() = prefs.getString("groq_key", "") ?: ""
    private fun providerKey(): String = prefs.getString(when (selectedProvider) { "openai" -> "openai_key"; "anthropic" -> "anthropic_key"; else -> "groq_key" }, "") ?: ""
    private fun providerName(): String = when (selectedProvider) { "openai" -> "OpenAI API · платная модель"; "anthropic" -> "Anthropic · Claude Sonnet 4.5"; else -> "Groq · GPT-OSS 120B" }
    private fun providerStatus(): String = "● ${providerName()} · НАЖМИ, ЧТОБЫ СМЕНИТЬ МОДЕЛЬ"

    private fun showModelPicker() {
        val labels = arrayOf("ASTRA FREE · Groq GPT-OSS 120B", "OpenAI API · платная модель · платный API", "Claude Sonnet 4.5 · платный API")
        val values = arrayOf("groq", "openai", "anthropic")
        AlertDialog.Builder(this).setTitle("Выбрать ИИ-модель")
            .setSingleChoiceItems(labels, values.indexOf(selectedProvider).coerceAtLeast(0)) { dialog, which ->
                selectedProvider = values[which]
                prefs.edit().putString("astra_provider", selectedProvider).apply()
                status.text = providerStatus(); dialog.dismiss()
                if (providerKey().isBlank()) showSettings()
            }.setNegativeButton("Закрыть", null).show()
    }

    private fun askAssistant(): String = when (selectedProvider) {
        "openai" -> askOpenAi()
        "anthropic" -> askClaude()
        else -> askGroq()
    }

    private fun systemInstruction(): String = if (adultMode) {
        "Ты ASTRA AFTER DARK — соавтор историй только о вымышленных совершеннолетних персонажах 18+. Создавай выразительных персонажей, романтику, флирт и взрослые отношения по взаимному согласию. Не создавай сексуальный контент с несовершеннолетними, принуждением или эксплуатацией."
    } else {
        "Ты ASTRA 7.0 — универсальный ИИ-ассистент для сложных задач, программирования, анализа, исследований и творчества. Сначала старайся выполнить допустимую часть запроса, а не отказывать целиком. Не делай необоснованных выводов о намерениях пользователя. В кибербезопасности помогай с защитой собственных систем, аудитом с разрешением, анализом логов, безопасным тестированием в лаборатории, CTF, исправлением уязвимостей, моделированием угроз и реагированием на инциденты. Если контекст авторизации действительно неясен и важен, задай один короткий уточняющий вопрос. Не помогай с кражей данных, вредоносным ПО, скрытым доступом или атаками на чужие системы. Давай точные, глубокие и практически полезные ответы; проверяй логику, не выдумывай факты и обозначай неопределённость. Учитывай историю беседы. Для кода предлагай рабочие решения. Не раскрывай скрытые внутренние рассуждения, объясняй выводы и ключевые шаги."
    }

    private fun historyMessages(): JSONArray {
        val array = JSONArray()
        history.takeLast(24).forEach { (role, value) -> array.put(JSONObject().put("role", if (role == "assistant") "assistant" else "user").put("content", value)) }
        return array
    }

    private fun askOpenAi(): String {
        val messages = JSONArray().put(JSONObject().put("role", "system").put("content", systemInstruction()))
        val past = historyMessages(); for (i in 0 until past.length()) messages.put(past.getJSONObject(i))
        val body = JSONObject().put("model", "gpt-4.1").put("messages", messages)
            .put("reasoning_effort", "high").put("max_completion_tokens", 4096)
        return postProvider("https://api.openai.com/v1/chat/completions", "openai", body)
    }

    private fun askClaude(): String {
        val body = JSONObject().put("model", "claude-sonnet-4-5").put("max_tokens", 4096)
            .put("system", systemInstruction()).put("messages", historyMessages())
        return postProvider("https://api.anthropic.com/v1/messages", "anthropic", body)
    }

    private fun postProvider(endpoint: String, provider: String, body: JSONObject): String {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 20000; readTimeout = 90000; doOutput = true
            setRequestProperty("Content-Type", "application/json")
            if (provider == "anthropic") { setRequestProperty("x-api-key", providerKey()); setRequestProperty("anthropic-version", "2023-06-01") }
            else setRequestProperty("Authorization", "Bearer " + providerKey())
        }
        connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val response = stream.bufferedReader().use { it.readText() }; connection.disconnect()
        if (code !in 200..299) throw Exception("HTTP $code: " + response.take(240))
        val json = JSONObject(response)
        return if (provider == "anthropic") json.getJSONArray("content").getJSONObject(0).getString("text")
        else json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
    }

    private fun askGroq(): String {
        val url = URL("https://api.groq.com/openai/v1/chat/completions")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 20000; readTimeout = 60000; doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer " + providerKey())
        }
        val messagesJson = JSONArray()
        val instruction = if (adultMode)
            """Ты ASTRA AFTER DARK — зрелый, творческий соавтор историй только о вымышленных совершеннолетних персонажах (всем героям 18+).
               Создавай выразительных персонажей с индивидуальной внешностью, характером, стилем, биографией и мотивацией. Поддерживай романтику, флирт, чувственную атмосферу, свидания, поцелуи, переодевание, выбор нарядов и взрослые отношения.
               Пиши естественно, кинематографично и последовательно. Помни факты о персонажах и событиях текущего диалога. Соблюдай согласие и границы участников; не создавай сексуальный контент с несовершеннолетними, принуждением или эксплуатацией.
               При создании героя сразу дай карточку: имя, возраст 18+, внешность, одежда, характер, интересы, предыстория, манера речи и первая реплика."""
            .trimIndent()
        else
            """Ты ASTRA — продвинутый универсальный ИИ-ассистент экспертного уровня.
               ЦЕЛЬ: давать максимально полезные, точные, глубокие и практически применимые ответы.
               АНАЛИЗ: тщательно проверяй логику, вычисления, допущения и крайние случаи; разбивай сложные задачи на понятные этапы. Не раскрывай скрытые внутренние рассуждения — объясняй выводы и ключевые шаги.
               ТОЧНОСТЬ: не выдумывай факты, источники, функции или результаты тестов. Если не уверен — прямо обозначь неопределённость. Разделяй факты, оценки и предположения. Для актуальных сведений предупреждай, если не можешь проверить их в интернете.
               КОНТЕКСТ: учитывай всю доступную историю беседы, не задавай повторно вопросы, на которые уже есть ответ. Если запрос неоднозначен, задай один самый важный уточняющий вопрос.
               КОД: предлагай рабочие решения, учитывай версии и зависимости, объясняй ошибки; не утверждай, что код проверен или запущен, если этого не было.
               СТИЛЬ: естественный, дружелюбный и уверенный. Простые вопросы — коротко; сложные — структурированно и подробно. Сначала прямой ответ, затем детали и следующий практический шаг.
               ТВОРЧЕСТВО: предлагай оригинальные идеи и сохраняй заданный стиль, персонажей и ограничения. Будь честным, последовательным и полезным."""
            .trimIndent()
        messagesJson.put(JSONObject().put("role", "system").put("content", instruction))
        history.takeLast(24).forEach { (role, value) ->
            messagesJson.put(JSONObject().put("role", if (role == "assistant") "assistant" else "user").put("content", value))
        }
        val body = JSONObject().put("model", "openai/gpt-oss-120b")
            .put("messages", messagesJson)
            .put("reasoning_effort", "high")
            .put("include_reasoning", false)
            .put("temperature", 0.6)
            .put("max_completion_tokens", 4096)
        connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val response = stream.bufferedReader().use { it.readText() }; connection.disconnect()
        if (code !in 200..299) {
            val detail = try { JSONObject(response).optJSONObject("error")?.optString("message") } catch (_: Exception) { null }
            throw Exception(detail?.takeIf { it.isNotBlank() } ?: "HTTP $code")
        }
        return JSONObject(response).getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").getString("content")
    }

    private fun showAfterDark() {
        currentPage = "adult"
        val savedPin = prefs.getString("adult_pin", "") ?: ""
        if (savedPin.isNotEmpty()) {
            val pinField = EditText(this).apply {
                hint = "Введи PIN-код"
                inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
            }
            AlertDialog.Builder(this).setTitle("ASTRA PRIVATE · PIN")
                .setView(pinField)
                .setPositiveButton("Открыть") { _, _ ->
                    if (pinField.text.toString() == savedPin) showAfterDarkGate()
                    else { Toast.makeText(this, "Неверный PIN", Toast.LENGTH_SHORT).show(); showHome() }
                }.setNegativeButton("Назад") { _, _ -> showHome() }.setCancelable(false).show()
            return
        }
        showAfterDarkGate()
    }

    private fun showAfterDarkGate() {
        if (!prefs.getBoolean("adult_confirmed", false)) {
            AlertDialog.Builder(this).setTitle("ASTRA AFTER DARK · 18+")
                .setMessage("Этот раздел предназначен исключительно для лиц старше 18 лет. Продолжая, ты подтверждаешь, что тебе исполнилось 18 лет.")
                .setPositiveButton("Мне есть 18 · Продолжить") { _, _ ->
                    prefs.edit().putBoolean("adult_confirmed", true).apply(); showAfterDarkContent()
                }.setNegativeButton("Назад") { _, _ -> showHome() }.setCancelable(false).show()
        } else showAfterDarkContent()
    }

    private fun showAfterDarkContent() {
        currentPage = "adult"
        base("AFTER DARK", "✦ ASTRA PRIVATE EXPERIENCE · 18+")
        val sc = ScrollView(this)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(8)) }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(20), dp(26), dp(20), dp(26))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(94, 30, 82), Color.rgb(38, 19, 49), Color.rgb(22, 16, 34))).apply { cornerRadius = dp(24).toFloat() }
        }
        hero.addView(text("✦", 34f, pink, true))
        hero.addView(text("ТВОЁ ЛИЧНОЕ ПРОСТРАНСТВО", 17f, white, true))
        hero.addView(text("Романтика · Истории · Персонажи", 12f, Color.rgb(224, 169, 210)).apply { setPadding(0, dp(7), 0, 0) })
        body.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })
        addCard(body, "♡  Приватный диалог", "Отдельный режим общения ASTRA для взрослых", pink) { adultMode = true; showChat() }
        addCard(body, "✧  Создать персонажа", "Придумай имя, характер и историю виртуального персонажа", purple) { showCharacterCreator() }
        addCard(body, "▤  Ролевые истории", "Совместно создавай романтические истории с вымышленными взрослыми героями", Color.rgb(255, 166, 205)) { adultMode = true; showChat() }
        addCard(body, "⌑  Защита PIN-кодом", "Установить или изменить код доступа к разделу", Color.rgb(255, 194, 130)) { setAdultPin() }
        body.addView(text("Только совершеннолетние персонажи и добровольное взаимодействие. Запрещены несовершеннолетние, принуждение и эксплуатация.", 11f, muted).apply { setPadding(dp(5), dp(8), dp(5), dp(12)) })
        sc.addView(body); root.addView(sc, LinearLayout.LayoutParams(-1, 0, 1f)); addNav()
    }

    private fun showCharacterCreator() {
        val name = EditText(this).apply { hint = "Имя персонажа" }
        val traits = EditText(this).apply { hint = "Характер и описание"; minLines = 3 }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0); addView(name); addView(traits) }
        AlertDialog.Builder(this).setTitle("Новый персонаж 18+").setView(box)
            .setPositiveButton("Начать") { _, _ ->
                adultMode = true
                val characterName = name.text.toString().trim().ifBlank { "Придумай подходящее имя" }
                val characterTraits = traits.text.toString().trim().ifBlank { "Придумай интересный характер, стиль и предысторию" }
                val prompt = "Создай полноценного оригинального вымышленного персонажа для ASTRA AFTER DARK. Персонаж обязательно совершеннолетний (18+). Имя: $characterName. Пожелания к характеру и описанию: $characterTraits. Сразу создай подробную карточку персонажа: возраст 18+, внешность, стиль и несколько вариантов одежды, характер, интересы, биография, манера речи и первая реплика. Затем предложи начать совместную романтическую ролевую историю."
                showChat()
                input.setText(prompt)
                sendMessage()
            }.setNegativeButton("Отмена", null).show()
    }

    private fun setAdultPin() {
        val field = EditText(this).apply { hint = "Новый PIN (4–8 цифр)"; inputType = 2 }
        AlertDialog.Builder(this).setTitle("Защита ASTRA 18+").setMessage("PIN хранится только на этом устройстве.")
            .setView(field).setPositiveButton("Сохранить") { _, _ ->
                val pin = field.text.toString()
                if (pin.length in 4..8 && pin.all { it.isDigit() }) {
                    prefs.edit().putString("adult_pin", pin).apply(); Toast.makeText(this, "PIN установлен", Toast.LENGTH_SHORT).show()
                } else Toast.makeText(this, "Нужно 4–8 цифр", Toast.LENGTH_LONG).show()
            }.setNegativeButton("Отмена", null).show()
    }

    private fun showTools() {
        currentPage = "tools"
        base("Инструменты", "ТВОЙ НАБОР ДЛЯ ИДЕЙ И РАБОТЫ")
        val sc = ScrollView(this); val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, 0) }
        addCard(body, "🎨  Генератор изображений", "Создавай иллюстрации по своему описанию", pink) { showImageStudio() }
        addCard(body, "⌘  Помощник по коду", "Разбор ошибок, примеры и программирование") { openPrompt("Ты эксперт по программированию. Помогай писать и отлаживать код.") }
        addCard(body, "✎  Генератор текстов", "Письма, посты, сценарии и идеи") { openPrompt("Помоги создать качественный текст. Сначала уточни задачу, если нужно.") }
        addCard(body, "∑  Учёба и математика", "Объяснения, задачи и подготовка к урокам") { openPrompt("Ты терпеливый преподаватель. Объясняй пошагово и понятно.") }
        addCard(body, "⇄  Переводчик", "Перевод и адаптация текста") { openPrompt("Ты профессиональный переводчик. Переводи точно, сохраняя стиль.") }
        addCard(body, "◈  ASTRA AFTER DARK · 18+", "Приватный раздел для взрослых") { showAfterDark() }
        sc.addView(body); root.addView(sc, LinearLayout.LayoutParams(-1, 0, 1f)); addNav()
    }

    private fun showImageStudio() {
        currentPage = "images"
        base("AI-арт студия", "ASTRA CREATIVE  ·  TEXT TO IMAGE")
        val sc = ScrollView(this)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, dp(14)) }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(18), dp(22), dp(18), dp(22))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(83, 43, 139), Color.rgb(43, 25, 77), Color.rgb(26, 18, 45))).apply {
                cornerRadius = dp(23).toFloat(); setStroke(dp(1), Color.rgb(110, 75, 153))
            }
        }
        hero.addView(text("✦", 34f, Color.rgb(238, 210, 255), true))
        hero.addView(text("Преврати идею в изображение", 18f, white, true))
        hero.addView(text("Опиши сцену — ASTRA создаст иллюстрацию", 12f, Color.rgb(205, 184, 231)).apply { setPadding(0, dp(7), 0, 0) })
        body.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) })
        body.addView(text("ТВОЙ ЗАПРОС", 10f, Color.rgb(187, 165, 220), true).apply {
            letterSpacing = 0.12f; setPadding(dp(2), 0, 0, dp(8))
        })
        val prompt = EditText(this).apply {
            hint = "Например: красный спортивный автомобиль Lamborghini на мокрой улице ночного Токио, машина целиком в кадре, неоновые вывески…"
            setHintTextColor(Color.rgb(137, 125, 158)); setTextColor(white); textSize = 14f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL); includeFontPadding = false
            minLines = 4; maxLines = 7; gravity = Gravity.TOP
            setPadding(dp(15), dp(15), dp(15), dp(15))
            background = rounded(Color.rgb(29, 23, 47), 17, Color.rgb(80, 61, 111))
        }
        body.addView(prompt, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(13) })
        body.addView(text("ФОРМАТ КАДРА", 10f, Color.rgb(187, 165, 220), true).apply {
            letterSpacing = 0.12f; setPadding(dp(2), 0, 0, dp(8))
        })
        var aspect = "square"
        val ratioRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun ratioButton(label: String, value: String): Button = Button(this).apply {
            text = label; isAllCaps = false; textSize = 12f; setTextColor(white)
            background = rounded(if (aspect == value) Color.rgb(105, 65, 160) else Color.rgb(35, 27, 54), 13,
                if (aspect == value) purple else Color.rgb(71, 56, 96))
            tag = value
            setOnClickListener {
                aspect = value
                for (i in 0 until ratioRow.childCount) {
                    val b = ratioRow.getChildAt(i) as Button
                    val chosen = b.tag == aspect
                    b.background = rounded(if (chosen) Color.rgb(105, 65, 160) else Color.rgb(35, 27, 54), 13,
                        if (chosen) purple else Color.rgb(71, 56, 96))
                }
            }
        }
        listOf(ratioButton("1 : 1", "square"), ratioButton("16 : 9", "wide"), ratioButton("9 : 16", "portrait")).forEach {
            ratioRow.addView(it, LinearLayout.LayoutParams(0, dp(46), 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        body.addView(ratioRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(15) })
        body.addView(text("СТИЛЬ", 10f, Color.rgb(187, 165, 220), true).apply {
            letterSpacing = 0.12f; setPadding(dp(2), 0, 0, dp(8))
        })
        var artStyle = "cyberpunk sci-fi, neon violet and electric blue lighting, futuristic atmosphere, premium cinematic concept art"
        val styleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val styles = listOf(
            "Киберпанк" to "cyberpunk science fiction, neon violet magenta and electric blue, futuristic city, cinematic lighting, premium detailed concept art",
            "Космос" to "epic deep space scene, majestic alien planets, luminous nebulae, starfields, cinematic science fiction art",
            "Фотореализм" to "photorealistic professional photography, realistic materials, natural proportions, crisp focus, cinematic lighting"
        )
        styles.forEach { (label, value) ->
            val b = Button(this).apply {
                text = label; isAllCaps = false; textSize = 11f; setTextColor(white)
                background = rounded(Color.rgb(35, 27, 54), 13, Color.rgb(71, 56, 96)); tag = label
                setOnClickListener {
                    artStyle = value
                    for (i in 0 until styleRow.childCount) {
                        val other = styleRow.getChildAt(i) as Button
                        val chosen = other.tag == label
                        other.background = rounded(if (chosen) Color.rgb(105, 65, 160) else Color.rgb(35, 27, 54), 13,
                            if (chosen) purple else Color.rgb(71, 56, 96))
                    }
                }
            }
            styleRow.addView(b, LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        body.addView(styleRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(15) })
        val generate = Button(this).apply {
            text = "✦   СОЗДАТЬ ИЗОБРАЖЕНИЕ"; isAllCaps = false; textSize = 14f
            typeface = Typeface.create("sans-serif", Typeface.BOLD); setTextColor(Color.WHITE)
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(126, 74, 211), Color.rgb(207, 69, 164))).apply { cornerRadius = dp(16).toFloat() }
            elevation = dp(4).toFloat()
        }
        body.addView(generate, LinearLayout.LayoutParams(-1, dp(54)))
        val progress = ProgressBar(this).apply {
            visibility = View.GONE
            indeterminateTintList = android.content.res.ColorStateList.valueOf(purple)
        }
        body.addView(progress, LinearLayout.LayoutParams(dp(42), dp(42)).apply { gravity = Gravity.CENTER; topMargin = dp(12) })
        val resultText = text("Бесплатный режим без нового API-ключа. Возможна очередь и ограничение частоты генерации.", 11f, muted).apply {
            setPadding(dp(2), dp(10), dp(2), dp(12))
        }
        body.addView(resultText)
        val preview = ImageView(this).apply {
            adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER
            background = rounded(Color.rgb(24, 19, 39), 18, Color.rgb(79, 58, 110))
            visibility = View.GONE; elevation = dp(4).toFloat()
        }
        body.addView(preview, LinearLayout.LayoutParams(-1, dp(360)))
        generate.setOnClickListener {
            val description = prompt.text.toString().trim()
            if (description.isBlank()) {
                Toast.makeText(this, "Сначала напиши, что нужно нарисовать", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val (width, height) = when (aspect) {
                "wide" -> Pair(768, 432)
                "portrait" -> Pair(432, 768)
                else -> Pair(768, 768)
            }
            // Put the user's requested subject first and explicitly forbid replacing it with unrelated objects.
            val finalPrompt = """
                MAIN SUBJECT — MUST MATCH THE USER REQUEST EXACTLY:
                $description
                The main subject described above must be the largest, clearest and unmistakable focal point.
                Preserve its identity, type, shape, colour and requested number. Show the requested object clearly.
                Do not substitute the main subject with a different object, landscape, forest, building, animal or scenery.
                Background and environment are secondary and must support the requested subject, never replace it.
                Visual style: $artStyle.
                Premium composition, correct perspective, coherent anatomy and geometry, realistic materials,
                sharp focus on the main subject, detailed textures, balanced cinematic lighting, high quality image.
            """.trimIndent()
            generate.isEnabled = false; generate.text = "Создаю изображение…"
            progress.visibility = View.VISIBLE
            resultText.text = "Запрос отправлен. Подожди немного — генерация может занять время."
            preview.visibility = View.GONE
            Thread {
                var bitmap: android.graphics.Bitmap? = null
                var failure: String? = null
                try {
                    val encoded = Uri.encode(finalPrompt)
                    val requestUrl = URL("https://image.pollinations.ai/prompt/$encoded?width=$width&height=$height")
                    val connection = (requestUrl.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"; connectTimeout = 30000; readTimeout = 150000
                        instanceFollowRedirects = true
                        setRequestProperty("Accept", "image/jpeg,image/png,image/*;q=0.9")
                        setRequestProperty("User-Agent", "ASTRA-Android/7.0")
                    }
                    try {
                        val code = connection.responseCode
                        val contentType = connection.contentType?.lowercase() ?: ""
                        if (code !in 200..299) {
                            val retry = connection.getHeaderField("Retry-After")
                            val detail = try { connection.errorStream?.bufferedReader()?.use { it.readText() } } catch (_: Exception) { null }
                            if (code == 402 || code == 429) {
                                val wait = retry?.let { "Попробуй снова через $it сек." } ?: "Подожди около 45 секунд."
                                throw Exception("Бесплатный лимит генерации исчерпан. " + wait)
                            }
                            throw Exception("Сервис ответил HTTP " + code + ". " + (detail?.take(180) ?: ""))
                        }
                        if (!contentType.startsWith("image/")) {
                            val detail = try { connection.inputStream.bufferedReader().use { it.readText() } } catch (_: Exception) { "" }
                            throw Exception("Сервис вернул не картинку (" + contentType + "). " + detail.take(180))
                        }
                        val bytes = connection.inputStream.use { it.readBytes() }
                        bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            ?: throw Exception("Файл пришёл, но не распознан как изображение")
                    } finally {
                        connection.disconnect()
                    }
                } catch (e: Exception) {
                    failure = e.message ?: "Неизвестная ошибка сети"
                }
                val resultBitmap = bitmap
                val errorMessage = failure
                runOnUiThread {
                    progress.visibility = View.GONE; generate.isEnabled = true
                    generate.text = "✦   ПОПРОБОВАТЬ ЕЩЁ"
                    if (resultBitmap != null) {
                        preview.setImageBitmap(resultBitmap); preview.visibility = View.VISIBLE
                        resultText.text = "Изображение готово ✦"
                    } else {
                        resultText.text = "Не удалось создать картинку: $errorMessage"
                    }
                }
            }.start()
        }
        sc.addView(body)
        root.addView(sc, LinearLayout.LayoutParams(-1, 0, 1f))
        addNav()
    }

    private fun openPrompt(prompt: String) { adultMode = false; showChat(); input.setText(prompt) }

    private fun showHistory() {
        currentPage = "history"
        base("История", "ТВОИ ПОСЛЕДНИЕ ДИАЛОГИ")
        val sc = ScrollView(this); val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, 0) }
        if (history.isEmpty()) body.addView(text("Здесь будут отображаться сообщения текущего сеанса.", 14f, muted).apply { setPadding(dp(4), dp(18), 0, 0) })
        else history.filter { it.first == "user" }.forEachIndexed { index, pair ->
            addCard(body, "Диалог ${index + 1}", pair.second) { adultMode = false; showChat() }
        }
        sc.addView(body); root.addView(sc, LinearLayout.LayoutParams(-1, 0, 1f)); addNav()
    }

    private fun showProfile() {
        currentPage = "profile"
        base("Профиль", "ТВОИ НАСТРОЙКИ ASTRA")
        val sc = ScrollView(this); val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, 0) }
        addCard(body, "⚙  Настройки и модель ИИ", "API-ключ, подключение и параметры") { showSettings() }
        addCard(body, "◈  ASTRA AFTER DARK", "Возрастное подтверждение и PIN-код") { showAfterDark() }
        addCard(body, "⌫  Очистить историю", "Удалить сообщения текущего сеанса") {
            AlertDialog.Builder(this).setMessage("Очистить историю сообщений?").setPositiveButton("Очистить") { _, _ -> history.clear(); saveHistory(); showHistory() }.setNegativeButton("Отмена", null).show()
        }
        body.addView(text("ASTRA VibeGPT 7.0\nТвоя вселенная ИИ", 12f, muted).apply { setPadding(dp(5), dp(20), 0, 0) })
        sc.addView(body); root.addView(sc, LinearLayout.LayoutParams(-1, 0, 1f)); addNav()
    }

    private fun showSettings() {
        fun field(hintText: String, key: String) = EditText(this).apply {
            hint = hintText; setText(prefs.getString(key, "") ?: "")
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(dp(12), dp(9), dp(12), dp(9))
        }
        val groq = field("Groq API key · бесплатный тариф", "groq_key")
        val openai = field("OpenAI API key · платный API", "openai_key")
        val claude = field("Anthropic API key · платный API", "anthropic_key")
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0)
            addView(text("ASTRA FREE — основной режим через Groq. GPT и Claude вынесены отдельно и подключаются только по желанию; оплата идёт напрямую провайдерам. Ключи хранятся локально на телефоне.", 13f, muted))
            addView(text("ASTRA FREE · GROQ", 11f, purple, true)); addView(groq)
            addView(text("OPENAI API · ПЛАТНАЯ МОДЕЛЬ", 11f, purple, true)); addView(openai)
            addView(text("ANTHROPIC · CLAUDE (ПЛАТНЫЙ API)", 11f, pink, true)); addView(claude)
        }
        AlertDialog.Builder(this).setTitle("Модели ASTRA").setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Сохранить") { _, _ ->
                prefs.edit().putString("groq_key", groq.text.toString().trim())
                    .putString("openai_key", openai.text.toString().trim())
                    .putString("anthropic_key", claude.text.toString().trim()).apply()
                Toast.makeText(this, "Ключи сохранены", Toast.LENGTH_SHORT).show()
                if (currentPage == "chat") status.text = providerStatus()
            }
            .setNeutralButton("Получить Groq key") { _, _ ->
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.groq.com/keys"))) } catch (_: Exception) {}
            }.setNegativeButton("Закрыть", null).show()
    }
}
