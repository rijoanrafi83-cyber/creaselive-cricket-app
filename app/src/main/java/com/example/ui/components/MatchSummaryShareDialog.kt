package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.model.CricketMatch
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.LocalAppStrings
import com.example.util.MatchSummaryImageGenerator
import com.example.util.PosterRatio
import com.example.util.PosterTheme
import com.example.util.SharePosterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TAGLINE_PRESETS = listOf(
    "Final",
    "Champions!",
    "Match Result",
    "Thriller Finish",
    "League Match"
)

private fun themePreviewBrush(theme: PosterTheme): Brush = when (theme) {
    PosterTheme.BROADCAST_DARK -> Brush.linearGradient(listOf(Color(0xFF050D14), Color(0xFF0D2832), Color(0xFF10B981)))
    PosterTheme.EDITORIAL_LIGHT -> Brush.linearGradient(listOf(Color(0xFFF7F9F8), Color(0xFFE2ECE8), Color(0xFF0F6E56)))
    PosterTheme.TEAM_DUEL -> Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF0B1622), Color(0xFFF59E0B)))
    PosterTheme.ROYAL_GOLD -> Brush.linearGradient(listOf(Color(0xFF1B160C), Color(0xFF78350F), Color(0xFFFBBF24)))
}

@Composable
fun MatchSummaryShareDialog(
    match: CricketMatch,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var options by remember { mutableStateOf(SharePosterOptions()) }
    var activeEditorTab by remember { mutableIntStateOf(0) } // 0=Style, 1=Sections, 2=Branding
    var bitmap by remember(match.id, match.updatedAt, match.snapshotJson) { mutableStateOf<Bitmap?>(null) }
    var isWorking by remember { mutableStateOf(false) }

    LaunchedEffect(match.id, match.updatedAt, match.snapshotJson, options) {
        bitmap = withContext(Dispatchers.Default) {
            MatchSummaryImageGenerator.generateBitmap(context, match, options)
        }
    }

    val titleText = when (strings.language) {
        AppLanguage.BENGALI -> "ম্যাচ সামারি পোস্টার"
        AppLanguage.HINDI -> "मैच समरी पोस्टर"
        AppLanguage.URDU -> "میچ سمری پوسٹر"
        AppLanguage.ENGLISH -> "Match Summary Poster"
    }
    val shareBtnLabel = when (strings.language) {
        AppLanguage.BENGALI -> "শেয়ার"
        AppLanguage.HINDI -> "शेयर"
        AppLanguage.URDU -> "شیئر"
        AppLanguage.ENGLISH -> "Share"
    }
    val saveBtnLabel = when (strings.language) {
        AppLanguage.BENGALI -> "সেভ"
        AppLanguage.HINDI -> "सेव"
        AppLanguage.URDU -> "محفوظ"
        AppLanguage.ENGLISH -> "Save"
    }
    val savedToast = when (strings.language) {
        AppLanguage.BENGALI -> "গ্যালারিতে সেভ হয়েছে (Pictures/CreaseLive)"
        AppLanguage.HINDI -> "गैलरी में सेव हो गया (Pictures/CreaseLive)"
        AppLanguage.URDU -> "گیلری میں محفوظ ہو گیا (Pictures/CreaseLive)"
        AppLanguage.ENGLISH -> "Saved to Pictures/CreaseLive"
    }

    fun performSave(bmp: Bitmap) {
        if (isWorking) return
        isWorking = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                MatchSummaryImageGenerator.saveImageToGallery(context, match, bmp)
            }
            isWorking = false
            Toast.makeText(context, if (ok) savedToast else "Could not save image", Toast.LENGTH_SHORT).show()
        }
    }

    val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            bitmap?.let { performSave(it) }
        } else {
            Toast.makeText(context, "Storage permission denied. Unable to save to gallery.", Toast.LENGTH_LONG).show()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header with Reset + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = titleText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${options.theme.label} • ${if (options.ratio == PosterRatio.SQUARE) "1080×1080" else "1080×1350"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { options = SharePosterOptions() },
                            modifier = Modifier.testTag("poster_reset_btn")
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset poster options")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.close)
                        }
                    }
                }

                // Scrollable middle: Live preview + Organized tabbed editor
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 180.dp, max = 300.dp)
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = bitmap
                            if (bmp == null) {
                                CircularProgressIndicator()
                            } else {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Generated match summary poster",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                        }
                    }

                    // Clean 3-tab customization switcher
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                Triple(0, "Style", Icons.Rounded.Palette),
                                Triple(1, "Sections", Icons.Rounded.ViewAgenda),
                                Triple(2, "Text", Icons.Rounded.TextFields)
                            ).forEach { (idx, label, icon) ->
                                val selected = activeEditorTab == idx
                                Surface(
                                    onClick = { activeEditorTab = idx },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                    modifier = Modifier.weight(1f).testTag("poster_editor_tab_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (activeEditorTab) {
                                0 -> {
                                    // 2x2 Theme visual grid
                                    Text(
                                        "Theme",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    PosterTheme.entries.chunked(2).forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            pair.forEach { theme ->
                                                val selected = options.theme == theme
                                                Surface(
                                                    onClick = { options = options.copy(theme = theme) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface,
                                                    border = BorderStroke(
                                                        width = if (selected) 1.5.dp else 1.dp,
                                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                                    ),
                                                    modifier = Modifier.weight(1f).testTag("poster_theme_${theme.name}")
                                                ) {
                                                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(22.dp)
                                                                .clip(RoundedCornerShape(7.dp))
                                                                .background(themePreviewBrush(theme))
                                                        )
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                theme.label,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (selected) {
                                                                Icon(
                                                                    Icons.Rounded.CheckCircle,
                                                                    contentDescription = "Selected",
                                                                    tint = MaterialTheme.colorScheme.primary,
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        "Aspect Ratio",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        PosterRatio.entries.forEach { ratio ->
                                            val selected = options.ratio == ratio
                                            Surface(
                                                onClick = { options = options.copy(ratio = ratio) },
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(
                                                    width = if (selected) 1.5.dp else 1.dp,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                                ),
                                                modifier = Modifier.weight(1f).testTag("poster_ratio_${ratio.name}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Rounded.AspectRatio, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Column {
                                                        Text(ratio.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                        Text(
                                                            if (ratio == PosterRatio.SQUARE) "1080×1080 • Post" else "1080×1350 • Story",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                1 -> {
                                    // Quick Layout Presets
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilterChip(
                                            selected = options.showVenueAndToss && options.showMvp && options.showTopBatters && options.showTopBowlers && options.showStatsStrip,
                                            onClick = {
                                                options = options.copy(
                                                    showVenueAndToss = true,
                                                    showMvp = true,
                                                    showTopBatters = true,
                                                    showTopBowlers = true,
                                                    showStatsStrip = true
                                                )
                                            },
                                            label = { Text("Full Card", style = MaterialTheme.typography.labelSmall) }
                                        )
                                        FilterChip(
                                            selected = !options.showVenueAndToss && options.showMvp && options.showTopBatters && options.showTopBowlers && !options.showStatsStrip,
                                            onClick = {
                                                options = options.copy(
                                                    showVenueAndToss = false,
                                                    showMvp = true,
                                                    showTopBatters = true,
                                                    showTopBowlers = true,
                                                    showStatsStrip = false
                                                )
                                            },
                                            label = { Text("Compact", style = MaterialTheme.typography.labelSmall) }
                                        )
                                        FilterChip(
                                            selected = !options.showVenueAndToss && !options.showMvp && !options.showTopBatters && !options.showTopBowlers && !options.showStatsStrip,
                                            onClick = {
                                                options = options.copy(
                                                    showVenueAndToss = false,
                                                    showMvp = false,
                                                    showTopBatters = false,
                                                    showTopBowlers = false,
                                                    showStatsStrip = false
                                                )
                                            },
                                            label = { Text("Score Only", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }

                                    PosterToggleRow(
                                        icon = Icons.Rounded.LocationOn,
                                        title = "Venue & Toss",
                                        subtitle = "Stadium name and toss summary",
                                        checked = options.showVenueAndToss,
                                        onCheckedChange = { options = options.copy(showVenueAndToss = it) }
                                    )
                                    PosterToggleRow(
                                        icon = Icons.Rounded.EmojiEvents,
                                        title = "Player of the Match",
                                        subtitle = "MVP highlight badge & points",
                                        checked = options.showMvp,
                                        onCheckedChange = { options = options.copy(showMvp = it) }
                                    )
                                    PosterToggleRow(
                                        icon = Icons.Rounded.SportsCricket,
                                        title = "Top Batters",
                                        subtitle = "Leading scorers from both innings",
                                        checked = options.showTopBatters,
                                        onCheckedChange = { options = options.copy(showTopBatters = it) }
                                    )
                                    PosterToggleRow(
                                        icon = Icons.Rounded.Assessment,
                                        title = "Top Bowlers",
                                        subtitle = "Best bowling figures & economy",
                                        checked = options.showTopBowlers,
                                        onCheckedChange = { options = options.copy(showTopBowlers = it) }
                                    )
                                    PosterToggleRow(
                                        icon = Icons.Rounded.ViewAgenda,
                                        title = "Stats Strip",
                                        subtitle = "Fours, sixes, run rate & extras",
                                        checked = options.showStatsStrip,
                                        onCheckedChange = { options = options.copy(showStatsStrip = it) }
                                    )
                                }

                                2 -> {
                                    OutlinedTextField(
                                        value = options.customTagline,
                                        onValueChange = { options = options.copy(customTagline = it.take(48)) },
                                        label = { Text("Custom Tagline") },
                                        placeholder = { Text("e.g. Weekend Cup Final") },
                                        supportingText = { Text("${options.customTagline.length}/48 characters") },
                                        trailingIcon = if (options.customTagline.isNotEmpty()) {
                                            {
                                                IconButton(onClick = { options = options.copy(customTagline = "") }) {
                                                    Icon(Icons.Rounded.Close, contentDescription = "Clear tagline", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        } else null,
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("poster_tagline_input")
                                    )
                                    Text(
                                        "Quick Presets",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TAGLINE_PRESETS.forEach { preset ->
                                            FilterChip(
                                                selected = options.customTagline.equals(preset, ignoreCase = true),
                                                onClick = { options = options.copy(customTagline = preset) },
                                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Pinned bottom action bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isWorking) return@OutlinedButton
                            isWorking = true
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    com.example.util.MatchScorecardPdfGenerator.shareScorecardPdf(context, match)
                                }
                                isWorking = false
                                if (!ok) Toast.makeText(context, "Could not export scorecard PDF", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = !isWorking,
                        modifier = Modifier.testTag("export_scorecard_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Export PDF", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            val bmp = bitmap ?: return@OutlinedButton
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                            ) {
                                legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            } else {
                                performSave(bmp)
                            }
                        },
                        enabled = bitmap != null && !isWorking,
                        modifier = Modifier.weight(1f).testTag("save_summary_image_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(saveBtnLabel, style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = {
                            val bmp = bitmap ?: return@Button
                            if (isWorking) return@Button
                            isWorking = true
                            scope.launch {
                                val intent = withContext(Dispatchers.IO) {
                                    MatchSummaryImageGenerator.prepareShareIntent(context, match, bmp)
                                }
                                isWorking = false
                                if (intent != null) {
                                    try {
                                        context.startActivity(Intent.createChooser(intent, "Share Match Summary Image"))
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "Could not share image", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    Toast.makeText(context, "Could not share image", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = bitmap != null && !isWorking,
                        modifier = Modifier.weight(1.1f).testTag("share_summary_image_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(shareBtnLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(
                        if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
