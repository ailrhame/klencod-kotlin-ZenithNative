package com.zenith.nativeapp.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "knowledge", indices = [Index(value = ["question"], unique = true)])
data class KnowledgeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val question: String,
    val answer: String,
    val source: String = "default",
    val usageCount: Int = 0
)

@Entity(tableName = "messages", indices = [Index("timestamp")])
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val pinned: Boolean = false,
    val liked: Boolean? = null
)

data class ChatStats(
    val totalQuestions: Int = 0,
    val totalLikes: Int = 0,
    val totalDislikes: Int = 0,
    val unansweredCount: Int = 0
)

data class BackupPayload(
    val version: Int = 4,
    val exportedAt: Long = System.currentTimeMillis(),
    val knowledge: List<KnowledgeEntity> = emptyList(),
    val messages: List<MessageEntity> = emptyList(),
    val preferences: Map<String, String> = emptyMap(),
    val unanswered: List<String> = emptyList()
)

data class ThemePalette(
    val background: Long,
    val backgroundSecondary: Long,
    val panel: Long,
    val surface: Long,
    val surfaceSecondary: Long,
    val primary: Long,
    val secondary: Long,
    val accent: Long,
    val text: Long,
    val textDim: Long,
    val textMuted: Long,
    val botBubble: Long,
    val danger: Long,
    val success: Long,
    val warning: Long
)
