package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.model.CricketMatch
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.LocalAppStrings
import com.example.util.MatchSummaryImageGenerator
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
    var bitmap by remember(match.id, match.updatedAt, match.snapshotJson) { mutableStateOf<Bitmap?>(null) }
    var isWorking by remember { mutableStateOf(false) }

    LaunchedEffect(match.id, match.updatedAt, match.snapshotJson) {
        bitmap = withContext(Dispatchers.Default) {
            MatchSummaryImageGenerator.generateBitmap(context, match)
        }
    }

    val titleText = when (strings.language) {
        AppLanguage.BENGALI -> "ম্যাচ সামারি ইমেজ"
        AppLanguage.HINDI -> "मैच समरी इमेज"
        AppLanguage.URDU -> "میچ سمری امیج"
        AppLanguage.ENGLISH -> "Match Summary Image"
    }
    val shareBtnLabel = when (strings.language) {
        AppLanguage.BENGALI -> "ইমেজ শেয়ার করুন"
        AppLanguage.HINDI -> "इमेज शेयर करें"
        AppLanguage.URDU -> "امیج شیئر کریں"
        AppLanguage.ENGLISH -> "Share Image"
    }
    val saveBtnLabel = when (strings.language) {
        AppLanguage.BENGALI -> "গ্যালারিতে সেভ"
        AppLanguage.HINDI -> "गैलरी में सेव"
        AppLanguage.URDU -> "گیلری میں محفوظ"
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
            Toast.makeText(
                context,
                if (ok) savedToast else "Could not save image",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            bitmap?.let { performSave(it) }
        } else {
            Toast.makeText(
                context,
                "Storage permission denied. Unable to save to gallery.",
                Toast.LENGTH_LONG
            ).show()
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
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 500.dp)
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = bitmap
                    if (bmp == null) {
                        CircularProgressIndicator()
                    } else {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Generated match summary poster",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                        )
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
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                                ) != PackageManager.PERMISSION_GRANTED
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
                            if (!ok) {
                                Toast.makeText(context, "Could not export scorecard PDF", Toast.LENGTH_SHORT).show()
                            }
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
