package com.zenith.nativeapp.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.InputStream

private val Context.zenithStore by preferencesDataStore(name = "zenith_preferences")

class ZenithRepository(private val context: Context, private val dao: ZenithDao) {
    private val gson = Gson()
    private val client = HttpClient(Android)
    val messages: Flow<List<MessageEntity>> = dao.observeMessages()
    val knowledge: Flow<List<KnowledgeEntity>> = dao.observeKnowledge()
    val pinned: Flow<List<MessageEntity>> = dao.observePinned()

    suspend fun addMessage(sender: String, text: String) = dao.insertMessage(
        MessageEntity(sender = sender, text = text)
    )
    suspend fun togglePin(message: MessageEntity) = dao.updateMessage(message.copy(pinned = !message.pinned))
    suspend fun setFeedback(id: Long, liked: Boolean) = dao.setFeedback(id, liked)
    suspend fun deleteMessage(id: Long) = dao.deleteMessage(id)
    suspend fun clearMessages() = dao.clearMessages()
    suspend fun clearKnowledge() = dao.clearKnowledge()
    suspend fun insertUsage(item: KnowledgeEntity) = dao.updateKnowledge(item.copy(usageCount = item.usageCount + 1))
    suspend fun allMessages() = dao.allMessages()
    suspend fun allKnowledge() = dao.allKnowledge()
    suspend fun teach(question: String, answer: String) {
        val old = dao.allKnowledge().firstOrNull { normalize(it.question) == normalize(question) }
        if (old == null) dao.insertKnowledge(KnowledgeEntity(question = question.trim(), answer = answer.trim(), source = "chat"))
        else dao.updateKnowledge(old.copy(answer = answer.trim()))
    }

    suspend fun importText(text: String, source: String): Int {
        val regex = Regex("سؤال:\\s*([\\s\\S]*?)\\s*جواب:\\s*([\\s\\S]*?)(?=سؤال:|$)")
        val entries = regex.findAll(text).mapNotNull { match ->
            val q = match.groupValues[1].trim()
            val a = match.groupValues[2].trim()
            if (q.isNotBlank() && a.isNotBlank()) KnowledgeEntity(question = q, answer = a, source = source) else null
        }.toList()
        if (entries.isNotEmpty()) dao.insertKnowledge(entries)
        return entries.size
    }

    suspend fun extractPdf(input: InputStream): String = withContext(Dispatchers.IO) {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(input).use { document ->
            com.tom_roush.pdfbox.text.PDFTextStripper().getText(document)
        }
    }

    suspend fun savePref(key: String, value: String) {
        context.zenithStore.edit { it[stringPreferencesKey(key)] = value }
    }
    suspend fun clearPrefs() { context.zenithStore.edit { it.clear() } }
    suspend fun getPref(key: String, fallback: String = ""): String =
        context.zenithStore.data.map { it[stringPreferencesKey(key)] ?: fallback }.first()
    suspend fun allPrefs(): Map<String, String> = context.zenithStore.data.first().asMap()
        .mapKeys { it.key.name }.mapValues { it.value.toString() }

    suspend fun exportBackup(unanswered: List<String> = emptyList()): String {
        val payload = BackupPayload(
            knowledge = dao.allKnowledge(),
            messages = dao.allMessages(),
            preferences = allPrefs(),
            unanswered = unanswered
        )
        return gson.toJson(payload)
    }

    suspend fun importBackup(json: String): List<String> {
        val type = object : TypeToken<BackupPayload>() {}.type
        val payload = gson.fromJson<BackupPayload>(json, type)
        require(payload.version in 1..4) { "إصدار النسخة الاحتياطية غير مدعوم" }
        dao.clearKnowledge(); dao.clearMessages()
        dao.insertKnowledge(payload.knowledge.map { it.copy(id = 0) })
        dao.insertMessages(payload.messages.map { it.copy(id = 0) })
        for ((key, value) in payload.preferences) savePref(key, value)
        return payload.unanswered
    }

    suspend fun translateArabic(text: String, target: String = "en"): String = withContext(Dispatchers.IO) {
        require(text.isNotBlank()) { "النص فارغ" }
        val response = client.get("https://api.mymemory.translated.net/get") {
            parameter("q", text)
            parameter("langpair", "ar|$target")
        }.bodyAsText()
        JSONObject(response).optJSONObject("responseData")?.optString("translatedText")
            ?.takeIf { it.isNotBlank() } ?: "لم يرجع مزود الترجمة نتيجة"
    }

    fun close() { client.close() }

    private fun normalize(value: String) = value
        .replace(Regex("[\\u064B-\\u0652\\u0670ـ]"), "")
        .replace(Regex("[أإآٱ]"), "ا").replace('ة', 'ه').replace('ى', 'ي')
        .replace(Regex("[!؟?.,،؛;:\"'()\\[\\]{}«»]+"), " ")
        .replace(Regex("\\s+"), " ").trim().lowercase()
}
