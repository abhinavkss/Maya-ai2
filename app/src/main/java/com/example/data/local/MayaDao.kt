package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MayaDao {

    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun observeMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMessages(limit: Int = 16): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearMessages()

    @Query("SELECT * FROM memory_notes ORDER BY isCompleted ASC, createdAt DESC")
    fun observeMemories(): Flow<List<MemoryNoteEntity>>

    @Query("SELECT * FROM memory_notes ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getTopMemories(limit: Int = 20): List<MemoryNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(note: MemoryNoteEntity): Long

    @Update
    suspend fun updateMemory(note: MemoryNoteEntity)

    @Query("DELETE FROM memory_notes WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM memory_notes")
    suspend fun clearMemories()

    @Query("SELECT * FROM task_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeTaskLogs(): Flow<List<TaskLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTaskLog(log: TaskLogEntity): Long

    @Query("DELETE FROM task_logs")
    suspend fun clearTaskLogs()
}
