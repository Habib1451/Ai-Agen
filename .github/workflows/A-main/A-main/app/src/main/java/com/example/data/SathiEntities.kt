package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val role: String, // "user" or "assistant"
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val imageUriString: String? = null,
    val actionType: String = ActionType.NONE.wireName,
    val actionTitle: String = "",
    val actionDetail: String = "",
    val actionStatus: String = ActionStatus.NONE.wireName,
    val actionPayloadJson: String = ""
)

@Entity(tableName = "task_items")
data class TaskItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val category: String = TaskCategory.TASK.wireName,
    val dueHint: String = "",
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
