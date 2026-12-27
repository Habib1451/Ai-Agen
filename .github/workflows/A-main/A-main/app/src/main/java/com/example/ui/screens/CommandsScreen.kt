package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

private data class CommandTile(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val useSecondaryAccent: Boolean = false,
    val onAction: () -> Unit
)

@Composable
fun CommandsScreen(
    flashlightOn: Boolean,
    onToggleFlashlight: () -> Unit,
    onReadBattery: () -> Unit,
    onSendCommand: (String) -> Unit,
    onPrefillCommand: (String) -> Unit,
    onBackToChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToChat)

    val commandTiles = remember(flashlightOn) {
        listOf(
            CommandTile(
                id = "cmd_alarm",
                title = "অ্যালার্ম দিন",
                subtitle = "সকাল ৭টায় সেট করুন",
                icon = Icons.Rounded.Alarm,
                onAction = { onSendCommand("আগামীকাল সকাল ৭টায় অ্যালার্ম দাও") }
            ),
            CommandTile(
                id = "cmd_timer",
                title = "টাইমার সেট",
                subtitle = "৫ মিনিটের কাউন্টডাউন",
                icon = Icons.Rounded.Timer,
                onAction = { onSendCommand("৫ মিনিটের টাইমার দাও") }
            ),
            CommandTile(
                id = "cmd_call",
                title = "ফোন কল",
                subtitle = "নম্বর ডায়াল করুন",
                icon = Icons.Rounded.Call,
                useSecondaryAccent = true,
                onAction = { onPrefillCommand("কল করো: ") }
            ),
            CommandTile(
                id = "cmd_sms",
                title = "মেসেজ লিখুন",
                subtitle = "SMS খসড়া তৈরি করুন",
                icon = Icons.Rounded.Sms,
                useSecondaryAccent = true,
                onAction = { onPrefillCommand("মেসেজ পাঠাও: ") }
            ),
            CommandTile(
                id = "cmd_email",
                title = "ইমেইল ড্রাফট",
                subtitle = "যেকোনো ইমেইল লিখিয়ে নিন",
                icon = Icons.Rounded.Email,
                onAction = { onPrefillCommand("একটা ইমেইল লিখে দাও: ") }
            ),
            CommandTile(
                id = "cmd_youtube",
                title = "YouTube খুঁজুন",
                subtitle = "গান বা ভিডিও চালান",
                icon = Icons.Rounded.PlayCircle,
                useSecondaryAccent = true,
                onAction = { onPrefillCommand("YouTube এ খুঁজো: ") }
            ),
            CommandTile(
                id = "cmd_maps",
                title = "ম্যাপ ও লোকেশন",
                subtitle = "রাস্তা বা জায়গা খুঁজুন",
                icon = Icons.Rounded.LocationOn,
                onAction = { onPrefillCommand("ম্যাপে দেখাও: ") }
            ),
            CommandTile(
                id = "cmd_calendar",
                title = "ক্যালেন্ডার ইভেন্ট",
                subtitle = "মিটিং বা প্ল্যান রাখুন",
                icon = Icons.Rounded.Event,
                onAction = { onPrefillCommand("ক্যালেন্ডারে ইভেন্ট যোগ করো: ") }
            ),
            CommandTile(
                id = "cmd_web",
                title = "ওয়েব সার্চ",
                subtitle = "গুগলে তথ্য খুঁজুন",
                icon = Icons.Rounded.Search,
                onAction = { onPrefillCommand("গুগলে খুঁজো: ") }
            ),
            CommandTile(
                id = "cmd_settings",
                title = "ওয়াইফাই সেটিংস",
                subtitle = "দ্রুত নেটওয়ার্ক খুলুন",
                icon = Icons.Rounded.Settings,
                onAction = { onSendCommand("Wi-Fi সেটিংস খোলো") }
            ),
            CommandTile(
                id = "cmd_note",
                title = "দ্রুত নোট",
                subtitle = "কথা বলেই লিখে রাখুন",
                icon = Icons.Rounded.EditNote,
                useSecondaryAccent = true,
                onAction = { onPrefillCommand("নোট রাখো: ") }
            ),
            CommandTile(
                id = "cmd_translate",
                title = "অনুবাদ করুন",
                subtitle = "বাংলা ⇄ ইংরেজি",
                icon = Icons.Rounded.Translate,
                onAction = { onPrefillCommand("ইংরেজিতে অনুবাদ করো: ") }
            )
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.commands_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.commands_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            // Live hardware quick row: Flashlight & Battery
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiveToggleCard(
                        title = if (flashlightOn) "টর্চলাইট চালু" else "টর্চলাইট বন্ধ",
                        subtitle = "ট্যাপ করে বদলান",
                        icon = if (flashlightOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        active = flashlightOn,
                        onClick = onToggleFlashlight,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_flashlight_card")
                    )
                    LiveToggleCard(
                        title = "ব্যাটারি ও সময়",
                        subtitle = "লাইভ তথ্য দেখুন",
                        icon = Icons.Rounded.BatteryChargingFull,
                        active = false,
                        onClick = onReadBattery,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_battery_card")
                    )
                }
            }

            items(commandTiles, key = { it.id }) { tile ->
                val accent = if (tile.useSecondaryAccent) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.primary
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = tile.onAction)
                        .testTag(tile.id)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tile.icon,
                                contentDescription = tile.title,
                                tint = accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tile.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LiveToggleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (active) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = if (active) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val accent = if (active) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(
            width = 1.dp,
            color = if (active) accent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = accent)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = fg,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = fg.copy(alpha = 0.78f),
                    maxLines = 1
                )
            }
        }
    }
}
