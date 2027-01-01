package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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

@Composable
fun MatchSummaryShareDialog(
    match: CricketMatch,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var options by remember { mutableStateOf(SharePosterOptions()) }
    var showCustomize by remember { mutableStateOf(true) }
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
        AppLanguage.BENGALI -> "শেয়ার করুন"
        AppLanguage.HINDI -> "शेयर करें"
        AppLanguage.URDU -> "شیئر کریں"
        AppLanguage.ENGLISH -> "Share Image"
    }
    val saveBtnLabel = when (strings.language) {
        AppLanguage.BENGALI -> "সেভ ইমেজ"
        AppLanguage.HINDI -> "सेव इमेज"
        AppLanguage.URDU -> "محفوظ کریں"
        AppLanguage.ENGLISH -> "Save Image"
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
                .padding(horizontal = 14.dp, vertical = 18.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = titleText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { showCustomize = !showCustomize }, modifier = Modifier.testTag("toggle_poster_customize_btn")) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Customize poster")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.close)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 380.dp),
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
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }
                }

                if (showCustomize) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Theme Style", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PosterTheme.entries.forEach { theme ->
                                    FilterChip(
                                        selected = options.theme == theme,
                                        onClick = { options = options.copy(theme = theme) },
                                        label = { Text(theme.label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("poster_theme_${theme.name}")
                                    )
                                }
                            }

                            Text("Size & Sections", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PosterRatio.entries.forEach { ratio ->
                                    FilterChip(
                                        selected = options.ratio == ratio,
                                        onClick = { options = options.copy(ratio = ratio) },
                                        label = { Text(ratio.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                FilterChip(
                                    selected = options.showMvp,
                                    onClick = { options = options.copy(showMvp = !options.showMvp) },
                                    label = { Text("MVP", style = MaterialTheme.typography.labelSmall) }
                                )
                                FilterChip(
                                    selected = options.showTopBatters,
                                    onClick = { options = options.copy(showTopBatters = !options.showTopBatters) },
                                    label = { Text("Batters", style = MaterialTheme.typography.labelSmall) }
                                )
                                FilterChip(
                                    selected = options.showTopBowlers,
                                    onClick = { options = options.copy(showTopBowlers = !options.showTopBowlers) },
                                    label = { Text("Bowlers", style = MaterialTheme.typography.labelSmall) }
                                )
                                FilterChip(
                                    selected = options.showStatsStrip,
                                    onClick = { options = options.copy(showStatsStrip = !options.showStatsStrip) },
                                    label = { Text("Stats", style = MaterialTheme.typography.labelSmall) }
                                )
                                FilterChip(
                                    selected = options.showVenueAndToss,
                                    onClick = { options = options.copy(showVenueAndToss = !options.showVenueAndToss) },
                                    label = { Text("Venue/Toss", style = MaterialTheme.typography.labelSmall) }
                                )
                            }

                            OutlinedTextField(
                                value = options.customTagline,
                                onValueChange = { options = options.copy(customTagline = it.take(48)) },
                                label = { Text("Custom Tagline (optional)") },
                                placeholder = { Text("e.g. Weekend Cup Final") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("poster_tagline_input")
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                        Spacer(Modifier.width(6.dp))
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
                        modifier = Modifier.weight(1f).testTag("share_summary_image_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(shareBtnLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }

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
                    modifier = Modifier.fillMaxWidth().testTag("export_scorecard_pdf_button")
                ) {
                    Text("Export Full Scorecard (PDF)", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
