package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActionStatus
import com.example.data.ActionType

fun iconForAction(type: ActionType): ImageVector = when (type) {
    ActionType.SET_ALARM -> Icons.Rounded.Alarm
    ActionType.SET_TIMER -> Icons.Rounded.Timer
    ActionType.CALL_NUMBER -> Icons.Rounded.Call
    ActionType.SEND_SMS -> Icons.Rounded.Sms
    ActionType.SEND_EMAIL -> Icons.Rounded.Email
    ActionType.OPEN_URL -> Icons.Rounded.OpenInBrowser
    ActionType.SEARCH_WEB -> Icons.Rounded.Search
    ActionType.SEARCH_YOUTUBE -> Icons.Rounded.PlayCircle
    ActionType.OPEN_MAPS -> Icons.Rounded.LocationOn
    ActionType.ADD_CALENDAR_EVENT -> Icons.Rounded.Event
    ActionType.OPEN_SETTINGS -> Icons.Rounded.Settings
    ActionType.OPEN_APP -> Icons.Rounded.Apps
    ActionType.TOGGLE_FLASHLIGHT -> Icons.Rounded.FlashlightOn
    ActionType.DEVICE_STATUS -> Icons.Rounded.BatteryChargingFull
    ActionType.CREATE_TASK -> Icons.Rounded.TaskAlt
    ActionType.CREATE_NOTE -> Icons.Rounded.EditNote
    ActionType.COPY_TEXT -> Icons.Rounded.ContentCopy
    ActionType.SHARE_TEXT -> Icons.Rounded.Share
    ActionType.NONE -> Icons.Rounded.CheckCircle
}

@Composable
fun ActionExecutionCard(
    actionTypeName: String,
    title: String,
    detail: String,
    statusName: String,
    onRunClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val actionType = ActionType.fromWire(actionTypeName)
    val status = ActionStatus.fromWire(statusName)
    val isFailed = status == ActionStatus.FAILED
    val accent = when {
        isFailed -> MaterialTheme.colorScheme.error
        status == ActionStatus.SAVED -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }
    val containerTint = when {
        isFailed -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        status == ActionStatus.SAVED -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerTint,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFailed) Icons.Rounded.ErrorOutline else iconForAction(actionType),
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title.ifBlank { actionType.wireName },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (detail.isNotBlank()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (!isFailed && actionType != ActionType.DEVICE_STATUS && actionType != ActionType.COPY_TEXT) {
                FilledTonalButton(
                    onClick = onRunClick,
                    modifier = Modifier.testTag("action_card_run_button")
                ) {
                    Text(
                        text = if (actionType == ActionType.CREATE_TASK || actionType == ActionType.CREATE_NOTE) {
                            stringResource(R.string.action_open)
                        } else {
                            stringResource(R.string.action_run)
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
