package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddChart
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppPreferences
import com.example.data.model.BattingStyle
import com.example.data.model.BowlingStyle
import com.example.data.model.CareerBadge
import com.example.data.model.PlayerRole
import com.example.data.model.ThemePreference
import com.example.data.model.UserProfile
import com.example.domain.CricketEngine
import com.example.ui.components.EditProfileDialog
import com.example.ui.components.LogPersonalStatDialog
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.LocalAppStrings
import com.example.ui.theme.BroadcastGold
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    email: String?,
    isGuestMode: Boolean,
    profileState: UiState<UserProfile?>,
    preferences: AppPreferences,
    onUpdateProfile: (String, PlayerRole, BattingStyle, BowlingStyle, String) -> Unit,
    onLogStat: (Int, Int, Boolean, Int, Int, Int, Int, Int) -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onSetAppLanguage: (AppLanguage) -> Unit,
    onSetCommentaryLanguage: (AppLanguage) -> Unit,
    onSetNotifyWickets: (Boolean) -> Unit,
    onSetNotifyMilestones: (Boolean) -> Unit,
    onSetNotifyBoundaries: (Boolean) -> Unit,
    onSetNotifyOvers: (Boolean) -> Unit,
    onSetHaptics: (Boolean) -> Unit,
    onSendTestAlert: () -> Unit,
    onOpenRules: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onExportBackup: ((onReady: (String) -> Unit) -> Unit)? = null,
    onImportBackup: ((rawJson: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }
    var showLogStatDialog by remember { mutableStateOf(false) }
    var pendingBackupJson by remember { mutableStateOf<String?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val payload = pendingBackupJson
        pendingBackupJson = null
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "Backup saved successfully", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Failed to write backup file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && onImportBackup != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) onImportBackup(text)
            }.onFailure {
                Toast.makeText(context, "Could not read backup file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onSendTestAlert()
        } else {
            android.widget.Toast.makeText(
                context,
                "Notification permission denied. Enable it in Settings.",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_profile_banner)
    } else null

    val profile = (profileState as? UiState.Success)?.data
    val badges = remember(profile) { CareerBadge.compute(profile) }
    val unlockedCount = remember(badges) { badges.count { it.unlocked } }

    fun shareCareerCard(p: UserProfile) {
        val text = CricketEngine.formatPlayerShareCard(p)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${p.displayName} Career Card")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share Career Card"))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile Header Banner
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, Color(0x55476072)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = R.drawable.img_profile_banner,
                        contentDescription = "Cricket player analytics banner",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color(0x440A1116),
                                    1f to Color(0xEE0A1116)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Person,
                                        contentDescription = "Player avatar",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = profile?.displayName ?: "Cricket Player",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color(0xFFECF3F8)
                                    )
                                    Text(
                                        text = "${PlayerRole.safeValueOf(profile?.playerRole).label} • ${BattingStyle.safeValueOf(profile?.battingStyle).label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (isGuestMode) strings.localGuestMode else (email ?: strings.cloudSynced),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFB3C5D3)
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (profile != null) {
                                    IconButton(
                                        onClick = { shareCareerCard(profile) },
                                        modifier = Modifier.testTag("share_profile_card_button")
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = "Share career card", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                                IconButton(
                                    onClick = { showEditDialog = true },
                                    enabled = profile != null,
                                    modifier = Modifier.testTag("edit_profile_button")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = strings.editProfile, tint = Color.White)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { showLogStatDialog = true },
                                enabled = profile != null,
                                modifier = Modifier.weight(1f).testTag("log_stat_button")
                            ) {
                                Icon(Icons.Rounded.AddChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.logMatchStats)
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isGuestMode) strings.exitGuestMode else strings.signOut)
                            }
                        }
                    }
                }
            }
        }

        // Optional In-App Google Sign-In Card when in Guest Mode
        if (isGuestMode) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.guestBannerTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(strings.guestBannerSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f))
                        Button(
                            onClick = onSignInWithGoogle,
                            modifier = Modifier.fillMaxWidth().testTag("profile_google_sign_in_button")
                        ) {
                            Text(strings.signInWithGoogle, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Personal Batting & Bowling Career Stats
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(strings.careerStats, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiTile(strings.matches, "${profile?.matchesPlayed ?: 0}", Modifier.weight(1f))
                        KpiTile(strings.runs.uppercase(), "${profile?.careerRuns ?: 0}", Modifier.weight(1f))
                        KpiTile(strings.best, "${profile?.highestScore ?: 0}", Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiTile(strings.batAvg, profile?.battingAverage?.let { "%.1f".format(it) } ?: "—", Modifier.weight(1f))
                        KpiTile(strings.strikeRate, "%.1f".format(profile?.battingStrikeRate ?: 0.0), Modifier.weight(1f))
                        KpiTile("50s / 100s", "${profile?.fifties ?: 0} / ${profile?.hundreds ?: 0}", Modifier.weight(1f))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiTile(strings.wickets, "${profile?.careerWickets ?: 0}", Modifier.weight(1f))
                        KpiTile(strings.economy, "%.2f".format(profile?.bowlingEconomy ?: 0.0), Modifier.weight(1f))
                        KpiTile(strings.fiveWktHauls, "${profile?.fiveWicketHauls ?: 0}", Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiTile(strings.overs, profile?.oversBowledText ?: "0.0", Modifier.weight(1f))
                        KpiTile("4s / 6s", "${profile?.careerFours ?: 0} / ${profile?.careerSixes ?: 0}", Modifier.weight(1f))
                        KpiTile(strings.bowlAvg, "%.1f".format(profile?.bowlingAverage ?: 0.0), Modifier.weight(1f))
                    }
                }
            }
        }

        // Achievements & Career Badges Showcase
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = BroadcastGold)
                            Text(strings.careerBadges, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            color = BroadcastGold.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(99.dp)
                        ) {
                            Text(
                                text = "$unlockedCount / ${badges.size} ${strings.unlocked}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BroadcastGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        maxItemsInEachRow = 2
                    ) {
                        badges.forEach { badge ->
                            val bg = if (badge.unlocked) BroadcastGold.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh
                            val stroke = if (badge.unlocked) BroadcastGold.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                            Surface(
                                color = bg,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .border(1.dp, stroke, RoundedCornerShape(14.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (badge.unlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = if (badge.unlocked) BroadcastGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = badge.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (badge.unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = badge.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Language & Commentary Settings
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.languageSettings, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(strings.appLanguageLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = preferences.appLanguage == lang,
                                onClick = { onSetAppLanguage(lang) },
                                label = { Text("${lang.nativeLabel} (${lang.englishLabel})", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("app_lang_${lang.code}")
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(strings.commentaryLanguageLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(strings.commentaryLanguageSub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = preferences.commentaryLanguage == lang,
                                onClick = { onSetCommentaryLanguage(lang) },
                                label = { Text(lang.nativeLabel, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("comm_lang_${lang.code}")
                            )
                        }
                    }
                }
            }
        }

        // Theme / Dark Mode Switcher
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text(strings.displayTheme, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemePreference.entries.forEachIndexed { idx, pref ->
                            SegmentedButton(
                                selected = preferences.themePreference == pref,
                                onClick = { onSetTheme(pref) },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = ThemePreference.entries.size),
                                label = { Text(pref.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
            }
        }

        // Notification & Alert Preferences
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.alertsNotifications, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSendTestAlert()
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("test_notification_button")
                        ) {
                            Text(strings.testAlert, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    PrefSwitchRow(strings.notifyWicketsTitle, strings.notifyWicketsSub, preferences.notifyWickets, onSetNotifyWickets)
                    PrefSwitchRow(strings.notifyMilestonesTitle, strings.notifyMilestonesSub, preferences.notifyMilestones, onSetNotifyMilestones)
                    PrefSwitchRow(strings.notifyBoundariesTitle, strings.notifyBoundariesSub, preferences.notifyBoundaries, onSetNotifyBoundaries)
                    PrefSwitchRow(strings.notifyOversTitle, strings.notifyOversSub, preferences.notifyOvers, onSetNotifyOvers)
                    PrefSwitchRow(strings.hapticsTitle, strings.hapticsSub, preferences.hapticsEnabled, onSetHaptics)
                }
            }
        }

        // Offline Backup & Restore Card
        if (onExportBackup != null || onImportBackup != null) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Offline Backup & Restore",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Export all matches, ball logs, and career stats as a portable JSON file compatible with CreaseLive Android and iPhone Web.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (onExportBackup != null) {
                                OutlinedButton(
                                    onClick = {
                                        onExportBackup { json ->
                                            pendingBackupJson = json
                                            val ts = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.US).format(java.util.Date())
                                            exportBackupLauncher.launch("creaselive_backup_$ts.json")
                                        }
                                    },
                                    modifier = Modifier.weight(1f).testTag("profile_export_backup_button")
                                ) {
                                    Text("Export JSON", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (onImportBackup != null) {
                                OutlinedButton(
                                    onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain")) },
                                    modifier = Modifier.weight(1f).testTag("profile_import_backup_button")
                                ) {
                                    Text("Restore JSON", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // International Rules Reference Link
        item {
            OutlinedButton(
                onClick = onOpenRules,
                modifier = Modifier.fillMaxWidth().testTag("profile_mcc_rules_button")
            ) {
                Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.viewMccRules)
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    if (showEditDialog && profile != null) {
        EditProfileDialog(
            profile = profile,
            onDismiss = { showEditDialog = false },
            onSave = { name, role, bat, bowl, fav ->
                showEditDialog = false
                onUpdateProfile(name, role, bat, bowl, fav)
            }
        )
    }

    if (showLogStatDialog) {
        LogPersonalStatDialog(
            onDismiss = { showLogStatDialog = false },
            onLog = { r, b, out, f4, f6, w, bb, rc ->
                showLogStatDialog = false
                onLogStat(r, b, out, f4, f6, w, bb, rc)
            }
        )
    }
}

@Composable
private fun KpiTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PrefSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
