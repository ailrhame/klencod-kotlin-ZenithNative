package com.zenith.nativeapp.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ZenithDao {
    @Query("SELECT * FROM knowledge ORDER BY id")
    fun observeKnowledge(): Flow<List<KnowledgeEntity>>

    @Query("SELECT * FROM knowledge ORDER BY id")
    suspend fun allKnowledge(): List<KnowledgeEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertKnowledge(items: List<KnowledgeEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKnowledge(item: KnowledgeEntity): Long

    @Update
    suspend fun updateKnowledge(item: KnowledgeEntity)

    @Query("DELETE FROM knowledge")
    suspend fun clearKnowledge()

    @Query("SELECT * FROM messages ORDER BY timestamp, id")
    fun observeMessages(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages ORDER BY timestamp, id")
    suspend fun allMessages(): List<MessageEntity>

    @Insert
    suspend fun insertMessage(message: MessageEntity): Long

    @Insert
    suspend fun insertMessages(messages: List<MessageEntity>)

    @Update
    suspend fun updateMessage(message: MessageEntity)

    @Query("UPDATE messages SET liked = :liked WHERE id = :id")
    suspend fun setFeedback(id: Long, liked: Boolean)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteMessage(id: Long)

    @Query("DELETE FROM messages")
    suspend fun clearMessages()

    @Query("SELECT * FROM messages WHERE pinned = 1 ORDER BY timestamp DESC")
    fun observePinned(): Flow<List<MessageEntity>>
}
