package com.example.data

import com.example.data.local.ChatMessageEntity
import com.example.data.local.MayaDao
import com.example.data.local.MemoryNoteEntity
import com.example.data.local.TaskLogEntity
import kotlinx.coroutines.flow.Flow

class MayaRepository(private val dao: MayaDao) {

    val messages: Flow<List<ChatMessageEntity>> = dao.observeMessages()
    val memories: Flow<List<MemoryNoteEntity>> = dao.observeMemories()
    val taskLogs: Flow<List<TaskLogEntity>> = dao.observeTaskLogs()

    suspend fun getRecentMessages(limit: Int = 14): List<ChatMessageEntity> =
        dao.getRecentMessages(limit).reversed()

    suspend fun addMessage(
        role: String,
        content: String,
        actionSummary: String = "",
        isOffline: Boolean = false,
        isError: Boolean = false
    ): Long = dao.insertMessage(
        ChatMessageEntity(
            role = role,
            content = content,
            actionSummary = actionSummary,
            isOffline = isOffline,
            isError = isError
        )
    )

    suspend fun addMemory(
        category: String,
        title: String,
        content: String
    ): Long = dao.insertMemory(
        MemoryNoteEntity(
            category = category,
            title = title.trim(),
            content = content.trim()
        )
    )

    suspend fun toggleTaskCompleted(note: MemoryNoteEntity) {
        dao.updateMemory(note.copy(isCompleted = !note.isCompleted))
    }

    suspend fun deleteMemory(id: Long) {
        dao.deleteMemoryById(id)
    }

    suspend fun logTask(command: String, stepsSummary: String, status: String) {
        dao.insertTaskLog(
            TaskLogEntity(
                command = command,
                stepsSummary = stepsSummary,
                status = status
            )
        )
    }

    suspend fun buildMemoryContext(): String {
        val items = dao.getTopMemories(limit = 16)
        if (items.isEmpty()) return "No saved long-term memories yet."
        return items.joinToString("\n") { item ->
            val doneTag = if (item.category == "TASK" && item.isCompleted) " (done)" else ""
            "- [${item.category}$doneTag] ${item.title}: ${item.content}"
        }
    }

    suspend fun clearAllChatHistory() {
        dao.clearMessages()
    }

    suspend fun clearAllMemoriesAndLogs() {
        dao.clearMemories()
        dao.clearTaskLogs()
    }

    suspend fun clearEverything() {
        dao.clearMessages()
        dao.clearMemories()
        dao.clearTaskLogs()
    }
}
