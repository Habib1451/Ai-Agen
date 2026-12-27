package com.example.data

enum class ActionType(val wireName: String) {
    NONE("NONE"),
    SET_ALARM("SET_ALARM"),
    SET_TIMER("SET_TIMER"),
    CALL_NUMBER("CALL_NUMBER"),
    SEND_SMS("SEND_SMS"),
    SEND_EMAIL("SEND_EMAIL"),
    OPEN_URL("OPEN_URL"),
    SEARCH_WEB("SEARCH_WEB"),
    SEARCH_YOUTUBE("SEARCH_YOUTUBE"),
    OPEN_MAPS("OPEN_MAPS"),
    ADD_CALENDAR_EVENT("ADD_CALENDAR_EVENT"),
    OPEN_SETTINGS("OPEN_SETTINGS"),
    OPEN_APP("OPEN_APP"),
    TOGGLE_FLASHLIGHT("TOGGLE_FLASHLIGHT"),
    DEVICE_STATUS("DEVICE_STATUS"),
    CREATE_TASK("CREATE_TASK"),
    CREATE_NOTE("CREATE_NOTE"),
    COPY_TEXT("COPY_TEXT"),
    SHARE_TEXT("SHARE_TEXT");

    companion object {
        fun fromWire(value: String?): ActionType {
            val normalized = value?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.wireName == normalized } ?: NONE
        }
    }
}

enum class ActionStatus(val wireName: String) {
    NONE("NONE"),
    EXECUTED("EXECUTED"),
    READY("READY"),
    SAVED("SAVED"),
    FAILED("FAILED");

    companion object {
        fun fromWire(value: String?): ActionStatus =
            entries.firstOrNull { it.wireName == value } ?: NONE
    }
}

enum class TaskCategory(val wireName: String) {
    TASK("TASK"),
    NOTE("NOTE");

    companion object {
        fun fromWire(value: String?): TaskCategory =
            entries.firstOrNull { it.wireName == value } ?: TASK
    }
}

data class AssistantAction(
    val type: ActionType = ActionType.NONE,
    val title: String = "",
    val detail: String = "",
    val primaryValue: String = "",
    val secondaryValue: String = "",
    val body: String = "",
    val numberValue: Int? = null,
    val secondNumberValue: Int? = null,
    val flagValue: Boolean? = null
)

data class AssistantAiResponse(
    val reply: String,
    val action: AssistantAction
)

data class ActionExecutionResult(
    val status: ActionStatus,
    val badgeText: String,
    val detailText: String,
    val payloadJson: String = "",
    val createdTaskTitle: String? = null,
    val extraReplyAppend: String? = null
)
