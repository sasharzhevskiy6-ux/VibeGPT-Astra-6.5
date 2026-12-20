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
            text = value; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }

    private fun base(title: String, subtitle: String? = null): LinearLayout {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(10))
            setBackgroundColor(bg)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val logo = TextView(this).apply {
            text = "✦"; textSize = 23f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(133, 77, 255), Color.rgb(255, 83, 190))).apply { cornerRadius = dp(15).toFloat() }
        }
        val brandRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        brandRow.addView(logo, LinearLayout.LayoutParams(dp(42), dp(42)))
        brandRow.addView(text("ASTRA", 24f, white, true).apply { setPadding(dp(10), 0, 0, 0) })
        brand.addView(brandRow)
        if (subtitle != null) brand.addView(text(subtitle, 11f, muted))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val gear = Button(this).apply {
            text = "⚙"; textSize = 18f; setTextColor(white)
            background = rounded(panel2, 16)
            setOnClickListener { showSettings() }
        }
        header.addView(gear, LinearLayout.LayoutParams(dp(48), dp(44)))
        root.addView(header)
        root.addView(text(title, 24f, white, true).apply {
            setPadding(0, dp(18), 0, dp(3))
        })
        setContentView(root)
        return root
    }

    private fun addNav() {
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }
        val items = listOf("⌂\nГлавная" to "home", "✧\nЧат" to "chat",
            "▦\nИнструменты" to "tools", "◷\nИстория" to "history", "◉\nПрофиль" to "profile")
        items.forEach { (label, page) ->
            val selected = currentPage == page
            val item = TextView(this).apply {
                text = label; gravity = Gravity.CENTER; textSize = 10f
                setTextColor(if (selected) purple else muted)
                setPadding(dp(2), dp(8), dp(2), dp(8))
                setOnClickListener { when(page) {
                    "home" -> showHome(); "chat" -> showChat(); "tools" -> showTools()
                    "history" -> showHistory(); "profile" -> showProfile()
                } }
            }
            nav.addView(item, LinearLayout.LayoutParams(0, dp(54), 1f))
        }
        root.addView(nav)
    }

    private fun addCard(parent: LinearLayout, title: String, desc: String, accent: Int = purple, action: () -> Unit) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = rounded(panel, 20, Color.rgb(55, 43, 76))
            isClickable = true; isFocusable = true; setOnClickListener { action() }
        }
        card.addView(text(title, 17f, accent, true))
        card.addView(text(desc, 12f, muted).apply { setPadding(0, dp(5), 0, 0) })
        parent.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(11) })
    }

    private fun showHome() {
        currentPage = "home"
        base("Твоя вселенная ИИ", "ТВОЙ ПЕРСОНАЛЬНЫЙ ИИ-ПРОСТРАНСТВО")
        val scrollHome = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, dp(8)) }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(20), dp(25), dp(20), dp(25))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(65, 35, 111), Color.rgb(29, 19, 53), Color.rgb(19, 16, 34))).apply { cornerRadius = dp(24).toFloat() }
        }
        hero.addView(text("✦", 34f, purple, true))
        hero.addView(text("Добро пожаловать в ASTRA", 20f, white, true))
        hero.addView(text("Технологии. Идеи. Твоя вселенная.", 12f, muted).apply { setPadding(0, dp(6), 0, 0) })
        content.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) })
        content.addView(text("БЫСТРЫЙ ДОСТУП", 11f, muted, true).apply { setPadding(2, dp(4), 0, dp(10)) })
        addCard(content, "✧  Начать общение", "Персональный ИИ-помощник ASTRA", purple) { showChat() }
        addCard(content, "▦  Инструменты", "Учёба, код, тексты и идеи", Color.rgb(115, 205, 255)) { showTools() }
        addCard(content, "🎨  Генератор изображений", "Создавай картинки по текстовому описанию", pink) { showImageStudio() }
        addCard(content, "◈  ASTRA AFTER DARK · 18+", "Отдельное пространство для взрослых", pink) { showAfterDark() }
        addCard(content, "◷  История диалогов", "Вернись к своим предыдущим беседам", Color.rgb(140, 220, 180)) { showHistory() }
        scrollHome.addView(content)
        root.addView(scrollHome, LinearLayout.LayoutParams(-1, 0, 1f))
        addNav()
    }

    private fun showChat() {
        currentPage = "chat"
        base(if (adultMode) "ASTRA AFTER DARK" else "Твой ИИ-чат", if (adultMode) "ПРИВАТНЫЙ РЕЖИМ · 18+" else "GROQ AI · GPT-OSS 120B")
        status = text(if (apiKey().isBlank()) "Добавь ключ Groq в настройках, чтобы начать" else "● ASTRA готова к работе", 11f, muted)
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
        if (apiKey().isBlank()) { showSettings(); Toast.makeText(this, "Сначала добавь API-ключ", Toast.LENGTH_LONG).show(); return }
        input.setText(""); history.add("user" to prompt); saveHistory(); addBubble("user", prompt); setBusy(true)
        status.text = "ASTRA думает…"
        thread {
            try {
                val answer = askGroq()
                runOnUiThread { history.add("assistant" to answer); saveHistory(); addBubble("assistant", answer); status.text = "● ASTRA · режим глубокого анализа"; setBusy(false) }
            } catch (e: Exception) {
                runOnUiThread { addBubble("assistant", "Не удалось получить ответ: ${e.message ?: "ошибка подключения"}"); status.text = "Проверь подключение и API-ключ"; setBusy(false) }
            }
        }
    }

    private fun setBusy(value: Boolean) { send.isEnabled = !value; input.isEnabled = !value; send.alpha = if (value) .5f else 1f }
    private fun apiKey() = prefs.getString("groq_key", "") ?: ""

    private fun askGroq(): String {
        val url = URL("https://api.groq.com/openai/v1/chat/completions")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 20000; readTimeout = 60000; doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer " + apiKey())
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
        base("Генератор изображений", "🎨 TEXT-TO-IMAGE · ASTRA CREATIVE")
        val sc = ScrollView(this)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, dp(12))
        }
        body.addView(text("Опиши, что нужно нарисовать", 16f, white, true))
        body.addView(text("Например: футуристический поезд в фиолетовом космосе, кинематографичный свет, высокая детализация.", 12f, muted).apply {
            setPadding(0, dp(6), 0, dp(10))
        })
        val prompt = EditText(this).apply {
            hint = "Что нарисовать? Опиши сцену подробно…"
            setHintTextColor(muted); setTextColor(white); textSize = 14f
            minLines = 4; maxLines = 7; gravity = Gravity.TOP
            setPadding(dp(13), dp(12), dp(13), dp(12))
            background = rounded(panel2, 16)
        }
        body.addView(prompt, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        val generate = Button(this).apply {
            text = "✦  Создать изображение"
            setTextColor(Color.WHITE); background = rounded(Color.rgb(112, 65, 190), 16)
        }
        body.addView(generate, LinearLayout.LayoutParams(-1, dp(50)))
        val info = text("Бесплатный режим: примерно одно изображение в 45 секунд на IP. Доступность и допустимость запросов определяет сервис генерации.", 11f, muted)
        body.addView(info.apply { setPadding(0, dp(8), 0, dp(10)) })
        val preview = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = rounded(panel, 16)
            visibility = View.GONE
        }
        body.addView(preview, LinearLayout.LayoutParams(-1, dp(360)))
        val resultText = text("", 12f, muted)
        body.addView(resultText.apply { setPadding(0, dp(8), 0, 0) })
        generate.setOnClickListener {
            val description = prompt.text.toString().trim()
            if (description.isBlank()) {
                Toast.makeText(this, "Сначала опиши изображение", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            generate.isEnabled = false
            generate.text = "Создаю изображение…"
            resultText.text = "ASTRA отправила запрос генератору. Это может занять некоторое время."
            preview.visibility = View.GONE
            thread {
                try {
                    val encoded = Uri.encode(description)
                    val url = URL("https://image.pollinations.ai/prompt/$encoded?width=768&height=768")
                    val connection = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 30000
                        readTimeout = 120000
                        setRequestProperty("Accept", "image/*")
                    }
                    val code = connection.responseCode
                    if (code !in 200..299) {
                        val detail = try { connection.errorStream?.bufferedReader()?.use { it.readText() } } catch (_: Exception) { null }
                        throw Exception(detail?.take(250) ?: "HTTP $code")
                    }
                    val bytes = connection.inputStream.use { it.readBytes() }
                    connection.disconnect()
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: throw Exception("Сервис вернул файл, который не удалось открыть как изображение")
                    runOnUiThread {
                        preview.setImageBitmap(bitmap)
                        preview.visibility = View.VISIBLE
                        resultText.text = "Готово ✦"
                        generate.isEnabled = true
                        generate.text = "✦  Создать ещё"
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        resultText.text = "Не получилось создать изображение: ${e.message ?: "ошибка сети"}. Попробуй позже."
                        generate.isEnabled = true
                        generate.text = "✦  Повторить"
                    }
                }
            }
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
        body.addView(text("ASTRA VibeGPT 6.5\nТвоя вселенная ИИ", 12f, muted).apply { setPadding(dp(5), dp(20), 0, 0) })
        sc.addView(body); root.addView(sc, LinearLayout.LayoutParams(-1, 0, 1f)); addNav()
    }

    private fun showSettings() {
        val field = EditText(this).apply {
            hint = "Вставь API-ключ Groq"; setText(apiKey())
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0)
            addView(text("Модель: GPT-OSS 120B · Groq\nГлубокое рассуждение: HIGH\nИстория диалогов сохраняется на телефоне. Ключ хранится локально — не публикуй APK с личным ключом.", 13f, muted))
            addView(field)
        }
        AlertDialog.Builder(this).setTitle("Настройки ASTRA").setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                prefs.edit().putString("groq_key", field.text.toString().trim()).apply()
                Toast.makeText(this, "Настройки сохранены", Toast.LENGTH_SHORT).show()
                if (currentPage == "chat") status.text = if (apiKey().isBlank()) "Добавь API-ключ" else "● ASTRA · Groq подключён"
            }
            .setNeutralButton("Получить ключ Groq") { _, _ ->
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.groq.com/keys"))) } catch (_: Exception) {}
            }.setNegativeButton("Закрыть", null).show()
    }
}
