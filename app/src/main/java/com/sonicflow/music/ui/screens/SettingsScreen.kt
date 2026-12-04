package com.sonicflow.music.ui.screens

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonicflow.music.playback.AudioEffectsSettings
import com.sonicflow.music.playback.ChannelBalanceProcessor
import com.sonicflow.music.ui.theme.AccentColor
import com.sonicflow.music.ui.theme.AppThemeMode
import com.sonicflow.music.ui.theme.ThemeOptions
import com.sonicflow.music.ui.theme.description
import com.sonicflow.music.ui.theme.displayName
import com.sonicflow.music.ui.theme.themePreviewColors

@Composable
fun SettingsScreen(
    page: String,
    themeOptions: ThemeOptions,
    smartShuffleDays: Int,
    audioEffects: AudioEffectsSettings,
    audioEffectsStatus: String?,
    channelBalance: Float,
    channelBalanceStatus: String?,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onAccentChange: (AccentColor) -> Unit,
    onSmartShuffleDaysChange: (Int) -> Unit,
    onAudioEffectsChange: (AudioEffectsSettings) -> Unit,
    onChannelBalanceChange: (Float) -> Unit,
    backupOperationMessage: String?,
    restoreConfirmationMessage: String?,
    onExportLibraryBackup: () -> Unit,
    onImportLibraryBackup: () -> Unit,
    onConfirmLibraryRestore: () -> Unit,
    onCancelLibraryRestore: () -> Unit,
    onNavigateCategory: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val title = when (page) {
        "appearance" -> "Appearance"
        "playback" -> "Playback"
        "library" -> "Library"
        "notifications" -> "Notifications"
        "about" -> "About"
        else -> "Settings"
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (page == "overview") {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("SONICFLOW  /  PERSONAL SPACE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("Settings", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text("A few thoughtful choices make this space yours.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SettingsCategoryCard("Appearance", "Themes, accents, and visual style", Icons.Filled.Palette) { onNavigateCategory("appearance") }
            SettingsCategoryCard("Playback", "Sound, balance, and shuffle behavior", Icons.Filled.GraphicEq) { onNavigateCategory("playback") }
            SettingsCategoryCard("Notifications", "System playback controls and notification access", Icons.Filled.Notifications) { onNavigateCategory("notifications") }
            SettingsCategoryCard("Library", "Back up and restore your listening library", Icons.Filled.LibraryMusic) { onNavigateCategory("library") }
            SettingsCategoryCard("About", "Privacy, app information, and credits", Icons.Filled.Info) { onNavigateCategory("about") }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to settings") }
                Column(Modifier.weight(1f)) {
                    Text("SETTINGS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
            }
            when (page) {
                "appearance" -> {
                    Text("Choose a visual world", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            val preview = themePreviewColors(mode, themeOptions.accent)
                            Card(
                                onClick = { onThemeModeChange(mode) },
                                modifier = Modifier.width(158.dp),
                                border = if (themeOptions.mode == mode) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                colors = CardDefaults.cardColors(containerColor = preview.background),
                            ) {
                                Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Box(Modifier.fillMaxWidth().height(64.dp).clip(MaterialTheme.shapes.small).background(preview.surface)) {
                                        Row(Modifier.align(Alignment.BottomStart).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Box(Modifier.width(28.dp).height(5.dp).clip(CircleShape).background(preview.accent))
                                            Box(Modifier.width(15.dp).height(5.dp).clip(CircleShape).background(preview.accent.copy(alpha = .35f)))
                                        }
                                        Text("♫", Modifier.align(Alignment.Center), color = preview.accent, fontSize = 26.sp)
                                    }
                                    Text(mode.displayName(), color = if (mode == AppThemeMode.LIGHT || mode == AppThemeMode.MINIMAL_LIGHT) Color(0xFF1A2017) else Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(mode.description(), color = if (mode == AppThemeMode.LIGHT || mode == AppThemeMode.MINIMAL_LIGHT) Color(0xFF697064) else Color(0xFFA3B0A5), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (themeOptions.mode == AppThemeMode.DYNAMIC) {
                        Text("Colors follow your device wallpaper.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("Accent color", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AccentColor.entries.forEach { accent ->
                                FilterChip(
                                    selected = themeOptions.accent == accent,
                                    onClick = { onAccentChange(accent) },
                                    label = { Text(accent.key.replaceFirstChar(Char::uppercase)) },
                                    leadingIcon = { Box(Modifier.width(10.dp).height(10.dp).clip(CircleShape).background(accent.color)) },
                                )
                            }
                        }
                    }
                }
                "playback" -> {
                    Text("Playback stays on this device. These controls affect the active Media3 session.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Card {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text("Left/right balance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(balanceLabel(channelBalance), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Slider(value = channelBalance, onValueChange = onChannelBalanceChange, valueRange = ChannelBalanceProcessor.MIN_BALANCE..ChannelBalanceProcessor.MAX_BALANCE, steps = 39)
                            channelBalanceStatus?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                    Card {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Audio effects", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("Equalizer, bass boost, and virtualizer. Available effects depend on your device.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = audioEffects.enabled, onCheckedChange = { onAudioEffectsChange(audioEffects.copy(enabled = it)) })
                            }
                            audioEffects.equalizerBandsMillibels.forEachIndexed { index, level ->
                                Text("EQ band ${index + 1} · ${if (level > 0) "+" else ""}${level} mB", style = MaterialTheme.typography.labelMedium)
                                Slider(value = level.toFloat(), onValueChange = { value ->
                                    onAudioEffectsChange(audioEffects.copy(equalizerBandsMillibels = audioEffects.equalizerBandsMillibels.toMutableList().also { it[index] = value.toInt() }))
                                }, valueRange = AudioEffectsSettings.MIN_EQUALIZER_MILLIBELS.toFloat()..AudioEffectsSettings.MAX_EQUALIZER_MILLIBELS.toFloat(), steps = 29, enabled = audioEffects.enabled)
                            }
                            Text("Bass boost · ${audioEffects.bassBoostStrength} / 1000", style = MaterialTheme.typography.labelMedium)
                            Slider(value = audioEffects.bassBoostStrength.toFloat(), onValueChange = { onAudioEffectsChange(audioEffects.copy(bassBoostStrength = it.toInt())) }, valueRange = 0f..AudioEffectsSettings.MAX_EFFECT_STRENGTH.toFloat(), steps = 19, enabled = audioEffects.enabled)
                            Text("Virtualizer · ${audioEffects.virtualizerStrength} / 1000", style = MaterialTheme.typography.labelMedium)
                            Slider(value = audioEffects.virtualizerStrength.toFloat(), onValueChange = { onAudioEffectsChange(audioEffects.copy(virtualizerStrength = it.toInt())) }, valueRange = 0f..AudioEffectsSettings.MAX_EFFECT_STRENGTH.toFloat(), steps = 19, enabled = audioEffects.enabled)
                            audioEffectsStatus?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                    Card {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Smart shuffle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Delay recently played songs in future shuffle cycles. Your current queue is left as-is.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                listOf(1, 3, 7, 14, 30).forEach { days -> FilterChip(selected = smartShuffleDays == days, onClick = { onSmartShuffleDaysChange(days) }, label = { Text("${days}d") }) }
                            }
                            Text("Pure shuffle plays each eligible song once per cycle.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                "library" -> {
                    Text("Your collection and listening history stay local to this device.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Card {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Library backup", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Save or restore favorites, playlists, listening history, folder preferences, metadata edits, and lyrics. Audio files, playback position, and appearance settings are not included.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                Button(onClick = onExportLibraryBackup) { Text("Export backup") }
                                TextButton(onClick = onImportLibraryBackup) { Text("Restore") }
                            }
                            backupOperationMessage?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
                "notifications" -> {
                    val manager = context.getSystemService(NotificationManager::class.java)
                            val playbackChannel = manager?.getNotificationChannel(com.sonicflow.music.playback.PlaybackNotificationChannel.ID)
                            val notificationsAllowed = manager?.areNotificationsEnabled() == true &&
                                (playbackChannel == null || playbackChannel.importance != android.app.NotificationManager.IMPORTANCE_NONE)
                    Card {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text("Playback controls", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "SonicFlow publishes playback controls through Android's media session. Android treats media-session notifications as exempt from the Android 13 notification permission behavior change.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                if (notificationsAllowed) "Playback notifications are enabled in Android settings." else "Android settings currently block playback notifications.",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Button(onClick = {
                                val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    .putExtra(Settings.EXTRA_CHANNEL_ID, com.sonicflow.music.playback.PlaybackNotificationChannel.ID)
                                try {
                                    context.startActivity(intent)
                                } catch (_: ActivityNotFoundException) {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                            .setData(android.net.Uri.parse("package:${context.packageName}")),
                                    )
                                }
                            }) { Text("Open Android notification settings") }
                        }
                    }
                }
                "about" -> {
                    Card {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("SonicFlow", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "Development build"
                            Text("Version $version", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("An offline-first music player for your own collection.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Card {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                Icon(Icons.Filled.PrivacyTip, null, tint = MaterialTheme.colorScheme.primary)
                                Text("Privacy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Text("No account or cloud backend. Library scanning and playback work offline. Optional online lyrics, metadata, and cover lookups happen only when you request them.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (restoreConfirmationMessage != null) {
        AlertDialog(
            onDismissRequest = onCancelLibraryRestore,
            title = { Text("Replace library data?") },
            text = { Text(restoreConfirmationMessage) },
            confirmButton = { Button(onClick = onConfirmLibraryRestore) { Text("Replace data") } },
            dismissButton = { TextButton(onClick = onCancelLibraryRestore) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingsCategoryCard(title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(46.dp).height(46.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.primary.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f).padding(horizontal = 13.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Open $title settings", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun balanceLabel(balance: Float): String = when {
    balance < 0f -> "Favor left · ${(-balance * 100).toInt()}%"
    balance > 0f -> "Favor right · ${(balance * 100).toInt()}%"
    else -> "Centered"
}
