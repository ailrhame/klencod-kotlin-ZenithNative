package com.zenith.nativeapp.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zenith.nativeapp.data.ChatStats
import com.zenith.nativeapp.data.KnowledgeEntity
import com.zenith.nativeapp.data.MessageEntity
import com.zenith.nativeapp.data.ZenithDatabase
import com.zenith.nativeapp.data.ZenithRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.max

 data class ZenithUiState(
    val messages: List<MessageEntity> = emptyList(),
    val knowledge: List<KnowledgeEntity> = emptyList(),
    val pinned: List<MessageEntity> = emptyList(),
    val theme: String = "night",
    val accent: String = "default",
    val font: String = "cairo",
    val fontSize: String = "medium",
    val fontWeight: String = "700",
    val lineHeight: String = "1.55",
    val bubble: String = "normal",
    val animation: String = "fadeInMsg",
    val characterName: String = "زوجه علاوي",
    val characterAge: Int = 18,
    val characterIndex: Int = 0,
    val xp: Int = 0,
    val level: Int = 1,
    val coins: Int = 0,
    val unlimitedCoins: Boolean = false,
    val stats: ChatStats = ChatStats(),
    val unanswered: List<String> = emptyList(),
    val query: String = "",
    val sheet: String? = null,
    val typing: Boolean = false,
    val onboarding: Boolean = true,
    val weather: String = "off",
    val reverseAlignment: Boolean = false,
    val nrsEnabled: Boolean = false,
    val nrsIndex: Int = 0,
    val toast: String? = null,
    val pendingQuestion: String? = null,
    val gameMode: String? = null,
    val gameAnswer: String? = null,
    val stealthMode: Boolean = false,
    val userMemory: Map<String, String> = emptyMap(),
    val backgroundUri: String? = null
)

class ZenithViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ZenithRepository(application, ZenithDatabase.get(application).dao())
    private val _state = MutableStateFlow(ZenithUiState())
    val state: StateFlow<ZenithUiState> = _state.asStateFlow()
    private var lastTopicKeywords: List<String> = emptyList()
    private val frequencies = linkedMapOf<String, Int>()
    private var sending = false
    private var initialSeedDone = false

    init {
        viewModelScope.launch {
            repository.messages.collect { list -> _state.update { it.copy(messages = list) } }
        }
        viewModelScope.launch {
            repository.knowledge.collect { list ->
                _state.update { it.copy(knowledge = list) }
                if (!initialSeedDone) {
                    initialSeedDone = true
                    if (list.isEmpty()) {
                        repository.teach("من أنت", "أنا ${_state.value.characterName}، أتحدث معك وأتعلم من ملفاتك.")
                        repository.teach("كم عمرك", "عمري ليس مهماً، المهم أنني هنا لمساعدتك.")
                        repository.teach("كيف الحال", "بخير، شكراً لسؤالك! كيف حالك أنت اليوم؟")
                    }
                }
            }
        }
        viewModelScope.launch {
            repository.pinned.collect { list -> _state.update { it.copy(pinned = list) } }
        }
        viewModelScope.launch {
            val defaults = mapOf(
                "theme" to "night", "accent" to "default", "font" to "cairo",
                "fontSize" to "medium", "fontWeight" to "700", "lineHeight" to "1.55",
                "bubble" to "normal", "animation" to "fadeInMsg", "characterName" to "زوجه علاوي",
                "characterAge" to "18", "characterIndex" to "0", "xp" to "0", "level" to "1",
                "coins" to "0", "onboarding" to "0", "weather" to "off", "reverseAlignment" to "false",
                "totalQuestions" to "0", "totalLikes" to "0", "totalDislikes" to "0", "unanswered" to "[]"
            )
            val background = repository.getPref("backgroundUri", "")
            _state.update { it.copy(backgroundUri = background.ifBlank { null }) }
            val memoryJson = repository.getPref("userMemory", "{}")
            val restoredMemory = runCatching {
                val json = org.json.JSONObject(memoryJson)
                json.keys().asSequence().associateWith { json.optString(it) }
            }.getOrDefault(emptyMap())
            _state.update { it.copy(userMemory = restoredMemory) }
            defaults.forEach { (key, fallback) ->
                val value = repository.getPref(key, fallback)
                _state.update { old -> when (key) {
                    "theme" -> old.copy(theme = value)
                    "accent" -> old.copy(accent = value)
                    "font" -> old.copy(font = value)
                    "fontSize" -> old.copy(fontSize = value)
                    "fontWeight" -> old.copy(fontWeight = value)
                    "lineHeight" -> old.copy(lineHeight = value)
                    "bubble" -> old.copy(bubble = value)
                    "animation" -> old.copy(animation = value)
                    "characterName" -> old.copy(characterName = value)
                    "characterAge" -> old.copy(characterAge = value.toIntOrNull() ?: 18)
                    "characterIndex" -> old.copy(characterIndex = value.toIntOrNull() ?: 0)
                    "xp" -> old.copy(xp = value.toIntOrNull() ?: 0)
                    "level" -> old.copy(level = value.toIntOrNull() ?: 1)
                    "coins" -> old.copy(coins = value.toIntOrNull() ?: 0)
                    "onboarding" -> old.copy(onboarding = value != "1")
                    "weather" -> old.copy(weather = value)
                    "reverseAlignment" -> old.copy(reverseAlignment = value.toBoolean())
                    "totalQuestions" -> old.copy(stats = old.stats.copy(totalQuestions = value.toIntOrNull() ?: 0))
                    "totalLikes" -> old.copy(stats = old.stats.copy(totalLikes = value.toIntOrNull() ?: 0))
                    "totalDislikes" -> old.copy(stats = old.stats.copy(totalDislikes = value.toIntOrNull() ?: 0))
                    "unanswered" -> old.copy(unanswered = runCatching { com.google.gson.Gson().fromJson(value, Array<String>::class.java).toList() }.getOrDefault(emptyList()))
                    else -> old
                } }
            }
        }
    }

    private fun persist(key: String, value: String) { viewModelScope.launch { repository.savePref(key, value) } }
    fun toast(message: String) { _state.update { it.copy(toast = message) } }
    fun consumeToast() { _state.update { it.copy(toast = null) } }
    fun openSheet(name: String?) { _state.update { it.copy(sheet = name) } }
    fun setQuery(value: String) { _state.update { it.copy(query = value) } }
    fun finishOnboarding() {
        _state.update { it.copy(onboarding = false) }; persist("onboarding", "1")
        viewModelScope.launch {
            if (repository.allMessages().isEmpty()) addMessage("bot", "مرحباً! أنا ${_state.value.characterName} 🌸\nاكتب السلام عليكم أو اسألني أي سؤال.\nيمكنك استيراد ملفات المعرفة من الإعدادات ← الذاكرة.")
        }
    }
    fun applyTheme(value: String) { _state.update { it.copy(theme = value) }; persist("theme", value) }
    fun applyAccent(value: String) { _state.update { it.copy(accent = value) }; persist("accent", value) }
    fun applyFont(value: String) { _state.update { it.copy(font = value) }; persist("font", value) }
    fun setFontSize(value: String) { _state.update { it.copy(fontSize = value) }; persist("fontSize", value) }
    fun setFontWeight(value: String) { _state.update { it.copy(fontWeight = value) }; persist("fontWeight", value) }
    fun setLineHeight(value: String) { _state.update { it.copy(lineHeight = value) }; persist("lineHeight", value) }
    fun setBubble(value: String) { _state.update { it.copy(bubble = value) }; persist("bubble", value) }
    fun setAnimation(value: String) { _state.update { it.copy(animation = value) }; persist("animation", value) }
    fun setCharacterName(value: String) { if (value.isNotBlank()) { _state.update { it.copy(characterName = value.trim()) }; persist("characterName", value.trim()) } }
    fun setCharacterAge(value: Int) { _state.update { it.copy(characterAge = value.coerceIn(1, 999)) }; persist("characterAge", value.toString()) }
    fun setCharacter(index: Int) { _state.update { it.copy(characterIndex = index.coerceIn(0, 49)) }; persist("characterIndex", index.toString()) }
    fun setWeather(value: String) { _state.update { it.copy(weather = value) }; persist("weather", value) }
    fun toggleAlignment() { val value = !_state.value.reverseAlignment; _state.update { it.copy(reverseAlignment = value) }; persist("reverseAlignment", value.toString()) }
    fun toggleNrs() { val next = !_state.value.nrsEnabled; _state.update { it.copy(nrsEnabled = next) }; toast(if (next) "تم تفعيل NRS" else "تم إيقاف NRS") }
    fun nextNrs() { _state.update { it.copy(nrsIndex = (it.nrsIndex + 1) % 8) } }
    fun selectNrs(index: Int) { _state.update { it.copy(nrsIndex = index.coerceIn(0, 7)) } }
    fun toggleStealth() { _state.update { it.copy(stealthMode = !it.stealthMode, sheet = null) } }
    fun setBackgroundUri(uri: String) { _state.update { it.copy(backgroundUri = uri) }; persist("backgroundUri", uri) }
    fun clearBackground() { _state.update { it.copy(backgroundUri = null) }; persist("backgroundUri", "") }

    fun sendMessage(raw: String) {
        val message = raw.trim()
        if (message.isEmpty() || sending) return
        sending = true
        viewModelScope.launch {
            try {
                val s = _state.value
                if (message == "N5CR4") {
                    _state.update { it.copy(unlimitedCoins = true) }
                    addMessage("bot", "🔓 تم تفعيل العملات اللانهائية!")
                    return@launch
                }
                if (message.equals("NRS", true)) { toggleNrs(); return@launch }
                when (message.lowercase()) {
                    "إحصائيات", "stats" -> { openSheet("stats"); return@launch }
                    "حفظ الذكرى" -> { saveConversationAsKnowledge(); return@launch }
                    "لغز" -> { addMessage("bot", randomRiddle()); return@launch }
                    "نكتة", "طقطقة" -> { addMessage("bot", randomJoke()); return@launch }
                    "شعر" -> { addMessage("bot", randomPoem()); return@launch }
                }
                val pending = s.pendingQuestion
                if (pending != null) {
                    if (message in listOf("تجاهل", "لا", "إلغاء", "cancel", "skip")) {
                        _state.update { it.copy(pendingQuestion = null) }
                        addMessage("bot", "تمام، تجاوزتها 👍")
                    } else {
                        repository.teach(pending, message)
                        _state.update { it.copy(pendingQuestion = null) }
                        addMessage("bot", "✅ تم حفظ الإجابة ضمن قاعدة المعرفة!")
                        addXp(15)
                    }
                    return@launch
                }
                if (handleSettingsCommand(message)) return@launch
                val game = _state.value.gameAnswer
                if (game != null) {
                    if (normalize(message).contains(normalize(game))) {
                        addMessage("bot", "🎉 إجابة صحيحة! (الجواب: $game)")
                        addCoins(10); addXp(20)
                        _state.update { it.copy(gameMode = null, gameAnswer = null) }
                    } else addMessage("bot", "❌ إجابة خاطئة، حاول مرة أخرى!")
                    return@launch
                }
                addMessage("user", message)
                _state.update { it.copy(typing = true, stats = it.stats.copy(totalQuestions = it.stats.totalQuestions + 1)) }
                val sentiment = sentiment(message)
                delay(450)
                val reply = getReply(message)
                delay(minOf(1_600L, max(350L, reply.length * 10L)))
                _state.update { it.copy(typing = false) }
                addMessage("bot", reply)
                persist("totalQuestions", _state.value.stats.totalQuestions.toString())
                persist("unanswered", com.google.gson.Gson().toJson(_state.value.unanswered))
            } finally { sending = false }
        }
    }

    private suspend fun addMessage(sender: String, text: String) { repository.addMessage(sender, text) }
    fun postBotMessage(text: String) { viewModelScope.launch { addMessage("bot", text) } }
    suspend fun importText(text: String, source: String): Int = repository.importText(text, source)
    suspend fun extractPdf(stream: java.io.InputStream) = repository.extractPdf(stream)
    suspend fun exportBackup(): String = repository.exportBackup(_state.value.unanswered)
    fun exportUnansweredText(): String = _state.value.unanswered.joinToString("\n")
    fun exportStatsText(): String = buildString {
        appendLine("ZENITH v4 — الإحصائيات")
        appendLine("الأسئلة: ${_state.value.stats.totalQuestions}")
        appendLine("الإعجابات: ${_state.value.stats.totalLikes}")
        appendLine("عدم الإعجاب: ${_state.value.stats.totalDislikes}")
        appendLine("عناصر الذاكرة: ${_state.value.knowledge.size}")
        appendLine("الأسئلة بلا جواب: ${_state.value.unanswered.size}")
        appendLine("XP: ${_state.value.xp} | Level: ${_state.value.level} | Coins: ${_state.value.coins}")
    }
    fun resetAll() {
        viewModelScope.launch {
            repository.clearMessages(); repository.clearKnowledge(); repository.clearPrefs()
            _state.value = ZenithUiState(onboarding = true)
            initialSeedDone = true
            toast("تمت إعادة ضبط ZENITH")
        }
    }
    suspend fun importBackup(json: String) {
        val unanswered = repository.importBackup(json)
        _state.update { it.copy(unanswered = unanswered) }
        toast("تمت استعادة النسخة الاحتياطية")
    }
    suspend fun translate(text: String): String = repository.translateArabic(text)
    fun pin(message: MessageEntity) { viewModelScope.launch { repository.togglePin(message) } }
    fun deleteMessage(id: Long) { viewModelScope.launch { repository.deleteMessage(id) } }
    fun clearChat() { viewModelScope.launch { repository.clearMessages(); toast("تم مسح المحادثة") } }
    fun clearMemory() { viewModelScope.launch { repository.clearKnowledge(); toast("تم مسح قاعدة المعرفة") } }
    fun clearUnanswered() { _state.update { it.copy(unanswered = emptyList(), stats = it.stats.copy(unansweredCount = 0)) }; persist("unanswered", "[]"); toast("تم مسح سجل الأسئلة بلا جواب") }
    fun saveConversationAsKnowledge() {
        viewModelScope.launch {
            val lines = repository.allMessages().takeLast(20).joinToString("\n") { "${it.sender}: ${it.text}" }
            repository.teach("ملخص المحادثة ${System.currentTimeMillis()}", lines)
            toast("تم حفظ المحادثة كذكرى")
        }
    }
    fun addXp(amount: Int) {
        val newXp = _state.value.xp + amount
        val newLevel = max(1, newXp / 100 + 1)
        _state.update { it.copy(xp = newXp, level = newLevel) }
        persist("xp", newXp.toString()); persist("level", newLevel.toString())
    }
    fun addCoins(amount: Int) {
        if (_state.value.unlimitedCoins) return
        val value = _state.value.coins + amount
        _state.update { it.copy(coins = value) }; persist("coins", value.toString())
    }
    fun feedback(message: MessageEntity, liked: Boolean) {
        viewModelScope.launch {
            repository.setFeedback(message.id, liked)
            val old = _state.value.stats
            val next = old.copy(totalLikes = old.totalLikes + if (liked) 1 else 0, totalDislikes = old.totalDislikes + if (liked) 0 else 1)
            _state.update { it.copy(stats = next) }
            persist("totalLikes", next.totalLikes.toString())
            persist("totalDislikes", next.totalDislikes.toString())
            toast(if (liked) "شكراً على التقييم 👍" else "تم تسجيل التقييم")
        }
    }
    fun startGame(mode: String) {
        val items = _state.value.knowledge
        if (mode == "quiz" && items.size < 5) { toast("الذاكرة صغيرة — أضف خمسة أسئلة على الأقل"); return }
        if (mode == "guess") {
            val character = listOf("ناروتو", "ساكورا", "لوفي", "زورو", "غوكو", "فيجيتا", "إيرين", "ليفاي", "تانجيرو", "نيزوكو").random()
            _state.update { it.copy(gameMode = mode, gameAnswer = character, sheet = null) }
            addCoins(2)
            viewModelScope.launch { addMessage("bot", "🎭 خمن الشخصية! شخصية أنمي معروفة، قوية ولديها قصة مليئة بالمغامرات. من تكون؟") }
            return
        }
        val chosen = items.randomOrNull() ?: run { toast("أضف أسئلة إلى الذاكرة أولاً"); return }
        _state.update { it.copy(gameMode = mode, gameAnswer = chosen.answer, sheet = null) }
        addCoins(2)
        viewModelScope.launch { addMessage("bot", "🎮 أجب عن السؤال:\n${chosen.question}") }
    }
    fun startSpeedChallenge() {
        if (_state.value.knowledge.size < 5) { toast("الذاكرة صغيرة — أضف خمسة أسئلة على الأقل"); return }
        val chosen = _state.value.knowledge.randomOrNull() ?: run { toast("الذاكرة فارغة"); return }
        _state.update { it.copy(gameMode = "challenge", gameAnswer = chosen.answer, sheet = null) }
        viewModelScope.launch { addMessage("bot", "⚡ تحدي السرعة! لديك 10 ثوانٍ:\n${chosen.question}") }
        viewModelScope.launch { delay(10_000); if (_state.value.gameMode == "challenge") { addMessage("bot", "⏰ انتهى الوقت! الإجابة: ${chosen.answer}"); _state.update { it.copy(gameMode = null, gameAnswer = null) } } }
    }

    private fun handleSettingsCommand(text: String): Boolean {
        val t = normalize(text)
        when {
            "حجم صغير" in t -> setFontSize("small")
            "حجم كبير" in t -> setFontSize("large")
            "حجم وسط" in t -> setFontSize("medium")
            "ثيم وردي" in t || "الوضع الوردي" in t -> applyTheme("sunset")
            "ثيم ازرق" in t || "الوضع الازرق" in t -> applyTheme("midnight")
            "ثيم مظلم" in t || "الوضع المظلم" in t -> applyTheme("night")
            "ثيم عادي" in t -> applyTheme("day")
            "فقاعات مربعة" in t -> setBubble("square")
            "فقاعات دائرية" in t -> setBubble("round")
            "فقاعات عادية" in t -> setBubble("normal")
            t.startsWith("اسمي ") -> setCharacterName(text.substringAfter(' ').trim())
            "عكس الجهة" in t || "قلب الجهة" in t -> toggleAlignment()
            "ثيم عشوائي" in t || "لون عشوائي" in t -> applyTheme(listOf("night", "day", "midnight", "forest", "sunset", "ocean", "mono", "sakura", "cyberpunk", "coffee").filter { it != _state.value.theme }.random())
            else -> return false
        }
        return true
    }

    private data class ReplyCandidate(val item: KnowledgeEntity, val score: Double)
    private fun getReply(question: String): String {
        val q = normalize(question)
        val self = when {
            listOf("وش اسمك", "ما اسمك", "شو اسمك", "اسمك", "من انت", "من انتي", "مين انت", "مين انتي").any { it in q } -> "اسمي ${_state.value.characterName}! 😊"
            listOf("كم عمرك", "وش عمرك", "عمرك كم").any { it in q } -> "عمري ${_state.value.characterAge} سنة يا فضولي! 😄"
            else -> null
        }
        if (self != null) return self
        val greeting = when {
            listOf("السلام عليكم", "سلام عليكم", "مرحبا", "اهلا", "هلا", "صباح الخير", "مساء الخير", "هاي").any { q.startsWith(normalize(it)) } -> listOf("وعليكم السلام ورحمة الله وبركاته! 😊", "أهلاً وسهلاً فيك! كيف أقدر أساعدك اليوم؟ 🌸", "هلا بيك! شلونك اليوم؟").random()
            listOf("مع السلامه", "باي", "وداعا", "تصبح على خير").any { q.startsWith(normalize(it)) } -> "مع السلامة! 🌙 ارجع لي بسرعة!"
            listOf("شكرا", "شكرا لك", "يعطيك العافيه", "thank you").any { q.startsWith(normalize(it)) } -> "العفو! 💖 أنا موجودة دائماً لأجلك."
            else -> null
        }
        if (greeting != null) return greeting
        val currentMemory = _state.value.userMemory.toMutableMap()
        if (("امسح معلوماتي" in q || "احذف معلوماتي" in q || "مسح كل معلوماتي" in q)) {
            saveUserMemory(emptyMap())
            return "تم مسح جميع معلوماتك الشخصية من ذاكرتي. 🗑️"
        }
        if ("انس اني احب" in q && currentMemory.containsKey("favorite_color")) {
            currentMemory.remove("favorite_color")
            saveUserMemory(currentMemory)
            return "حسناً، نسيت لونك المفضل."
        }
        if ("ماذا تعرف عني" in q || "معلوماتك عني" in q || "ذاكرتي" in q) {
            if (currentMemory.isEmpty()) return "لا أعرف شيئاً عنك بعد. أخبرني عن نفسك!"
            return buildString {
                append("إليك ما أعرفه عنك: 📝\n")
                currentMemory["user_name"]?.let { append("👤 اسمك: $it\n") }
                currentMemory["favorite_color"]?.let { append("🎨 لونك المفضل: $it\n") }
                currentMemory["city"]?.let { append("🌍 مدينتك: $it\n") }
            }
        }
        if ("احب اللون" in q || "لوني المفضل" in q) {
            val color = question.substringAfter("اللون", "").trim().split(' ').firstOrNull().orEmpty()
            if (color.isNotBlank()) { currentMemory["favorite_color"] = color; saveUserMemory(currentMemory); return "جميل! سأحفظ أن لونك المفضل هو $color في ذاكرتي. 🎨" }
        }
        if ("اسمي" in q || "اتصل بي" in q) {
            val name = question.substringAfter("اسمي", question.substringAfter("اتصل بي", "")).trim()
            if (name.isNotBlank()) { currentMemory["user_name"] = name; saveUserMemory(currentMemory); return "تشرفت بمعرفتك يا $name! سأتذكر اسمك. 😊" }
        }
        if ("انا من" in q || "اسكن في" in q || "اعيش في" in q) {
            val city = question.substringAfter("انا من", question.substringAfter("اسكن في", question.substringAfter("اعيش في", ""))).trim()
            if (city.isNotBlank()) { currentMemory["city"] = city; saveUserMemory(currentMemory); return "رائع! سأتذكر أنك من $city. 🌍" }
        }
        val memory = _state.value.knowledge
        if (memory.isEmpty()) return "عذراً، لا توجد بيانات في الذاكرة. افتح الإعدادات ← الذاكرة وأضف ملفاتك."
        val exact = memory.firstOrNull { normalize(it.question) == q }
        if (exact != null) return exact.answer
        val partial = memory.map { ReplyCandidate(it, when {
            normalize(it.question).contains(q) -> q.length.toDouble() / normalize(it.question).length.coerceAtLeast(1)
            q.contains(normalize(it.question)) -> normalize(it.question).length.toDouble() / q.length.coerceAtLeast(1)
            else -> 0.0
        }) }.filter { it.score >= 0.4 }.maxByOrNull { it.score }
        if (partial != null) { lastTopicKeywords = keywords(partial.item.question); return partial.item.answer }
        val own = keywords(question)
        val ranked = memory.map { item ->
            val words = keywords(item.question)
            val overlap = own.count { w -> words.any { candidate -> candidate == w || similar(w, candidate) } }
            val score = if (own.isEmpty()) 0.0 else overlap.toDouble() / own.size
            ReplyCandidate(item, score)
        }.sortedByDescending { it.score }
        val best = ranked.firstOrNull()
        if (best != null && best.score >= 0.6) {
            lastTopicKeywords = keywords(best.item.question)
            viewModelScope.launch { repository.insertUsage(best.item) }
            return best.item.answer
        }
        val suggestions = ranked.filter { it.score >= 0.25 }.take(3).map { it.item.question }
        if (suggestions.isNotEmpty()) return "ما فهمت سؤالك بالضبط 🤔\nهل تقصد:\n${suggestions.joinToString("\n") { "• $it" }}"
        if ("شعر" in q) return randomPoem()
        if ("نكتة" in q) return randomJoke()
        if ("لغز" in q) return randomRiddle()
        _state.update { it.copy(pendingQuestion = question, unanswered = it.unanswered + question, stats = it.stats.copy(unansweredCount = it.stats.unansweredCount + 1)) }
        return "آسف، ما عندي جواب لهذا السؤال 🤔 علّمني الجواب الصحيح وسأحفظه في قاعدة المعرفة. اكتب (تجاهل) للتجاوز."
    }

    private fun saveUserMemory(memory: Map<String, String>) {
        _state.update { it.copy(userMemory = memory) }
        persist("userMemory", org.json.JSONObject(memory).toString())
    }

    private fun normalize(value: String) = value.lowercase()
        .replace(Regex("[\\u064B-\\u0652\\u0670ـ]"), "")
        .replace(Regex("[أإآٱ]"), "ا").replace('ة', 'ه').replace('ى', 'ي')
        .replace(Regex("[!؟?.,،؛;:\"'()\\[\\]{}«»]+"), " ")
        .replace(Regex("\\s+"), " ").trim()
    private fun keywords(value: String) = normalize(value).split(' ').filter { it.length > 1 && it !in setOf("هل", "ما", "هو", "هي", "من", "في", "على", "هذا", "كيف", "عندك", "عندي", "ليش", "كل", "نفس", "ابي", "بدي") }
    private fun similar(a: String, b: String): Boolean = a == b || (minOf(a.length, b.length) >= 4 && levenshtein(a, b) <= 1)
    private fun levenshtein(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val current = IntArray(b.length + 1); current[0] = i + 1
            for (j in b.indices) current[j + 1] = minOf(current[j] + 1, previous[j + 1] + 1, previous[j] + if (a[i] == b[j]) 0 else 1)
            previous = current
        }
        return previous[b.length]
    }
    private fun sentiment(text: String): Int {
        val q = normalize(text)
        val happy = listOf("سعيد", "فرحان", "بخير", "كويس", "تمام", "ممتاز", "الحمدلله", "رائع", "جميل", "حب")
        val sad = listOf("حزين", "تعبان", "زعلان", "متضايق", "محبط", "مكتئب", "بكيت", "وحيد")
        val angry = listOf("غضبان", "زعل", "عصبي", "مستفز", "جننتني", "كرهت", "سيء")
        return (if (happy.any { it in q }) 2 else 0) - (if (sad.any { it in q }) 2 else 0) - (if (angry.any { it in q }) 3 else 0)
    }
    private fun randomJoke() = listOf("مرة واحد اشترى ساعة، رجعها لأن الوقت ما عجبَه 😂", "واحد سأل الكمبيوتر: ليش بطيء؟ قاله: عندي ضغط ملفات 😅").random()
    private fun randomRiddle() = listOf("شيء كلما أخذت منه كبر، ما هو؟\nالجواب: الحفرة.", "له أسنان ولا يعض، ما هو؟\nالجواب: المشط.").random()
    private fun randomPoem() = "يا صاحِ لا تيأسْ إذا ضاقتْ بنا\nفالفجرُ يولدُ من عميقِ ظلامِ"

    override fun onCleared() { repository.close(); super.onCleared() }
}
