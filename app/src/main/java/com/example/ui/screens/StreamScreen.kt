package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.BallEvent
import com.example.data.model.CricketMatch
import com.example.data.model.MatchStatus
import com.example.domain.CricketEngine
import com.example.ui.components.BallPill
import com.example.ui.components.CurrentOverStrip
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.MatchSummaryShareDialog
import com.example.ui.components.WinProbabilityBar
import com.example.ui.localization.LocalAppStrings
import com.example.ui.theme.BroadcastGold
import com.example.ui.viewmodel.UiState

@Composable
fun StreamScreen(
    match: CricketMatch?,
    ballsState: UiState<List<BallEvent>>,
    ttsEnabled: Boolean,
    onToggleTts: () -> Unit,
    onUpdateStreamUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isPlayingVideo by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_stadium_stream)
    } else null

    val streamUrl = match?.streamUrl.orEmpty()
    val hasValidStreamUrl = streamUrl.startsWith("https://")
    var streamErrorMessage by remember(streamUrl) { mutableStateOf<String?>(null) }
    val snap = match?.snapshot
    val inn = snap?.activeInnings
    val keyBalls = ((ballsState as? UiState.Success)?.data ?: emptyList())
        .filter { it.wicket || it.runsBat >= 4L || it.milestoneTag.isNotBlank() }
        .take(12)

    DisposableEffect(lifecycleOwner, isPlayingVideo) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> videoViewRef?.pause()
                Lifecycle.Event.ON_RESUME -> if (isPlayingVideo && hasValidStreamUrl) videoViewRef?.start()
                Lifecycle.Event.ON_DESTROY -> videoViewRef?.stopPlayback()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(isPlayingVideo, hasValidStreamUrl) {
        onDispose {
            videoViewRef?.stopPlayback()
            videoViewRef = null
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Video / Live Broadcast Player
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF060B0E)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                ) {
                    if (isPlayingVideo && hasValidStreamUrl) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
                                    tag = streamUrl
                                    setVideoURI(Uri.parse(streamUrl))
                                    setOnPreparedListener { mp ->
                                        streamErrorMessage = null
                                        mp.isLooping = false
                                        start()
                                    }
                                    setOnErrorListener { _, _, _ ->
                                        isPlayingVideo = false
                                        streamErrorMessage = "Unable to play stream. Check the HTTPS MP4/HLS link and your connection."
                                        true
                                    }
                                    videoViewRef = this
                                }
                            },
                            update = { view ->
                                // Reload cleanly if streamUrl changes while already playing
                                if ((view.tag as? String) != streamUrl) {
                                    view.stopPlayback()
                                    view.tag = streamUrl
                                    view.setVideoURI(Uri.parse(streamUrl))
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = R.drawable.img_stadium_stream,
                            contentDescription = "Live cricket stadium broadcast view",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color(0x660A1116),
                                        0.55f to Color(0x330A1116),
                                        1.0f to Color(0xEE0A1116)
                                    )
                                )
                        )
                    }

                    // Top live indicator + actions
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LivePulseBadge(
                            label = if (isPlayingVideo && hasValidStreamUrl) "ON AIR • STREAM" else "LIVE • BROADCAST"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (match != null) {
                                Surface(
                                    color = Color(0x990A1116),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    IconButton(
                                        onClick = { showShareDialog = true },
                                        modifier = Modifier.testTag("stream_share_button")
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = "Share live broadcast", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                            Surface(
                                color = Color(0x990A1116),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                IconButton(
                                    onClick = { showUrlDialog = true },
                                    enabled = match != null,
                                    modifier = Modifier.testTag("edit_stream_url_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Link,
                                        contentDescription = "Configure stream URL",
                                        tint = if (match != null) Color.White else Color.White.copy(alpha = 0.4f)
                                    )
                                }
                            }
                        }
                    }

                    // Play center control for live stream
                    if (hasValidStreamUrl && !isPlayingVideo) {
                        Surface(
                            onClick = {
                                streamErrorMessage = null
                                isPlayingVideo = true
                            },
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play stream", tint = MaterialTheme.colorScheme.onPrimary)
                                Text(strings.watchLiveFeed, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Picture-in-Stream broadcast mini-scoreboard bug
                    if (match != null && inn != null) {
                        Surface(
                            color = Color(0xDD0B141B),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = inn.battingCode,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${inn.runs}/${inn.wickets}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White
                                )
                                Text(
                                    text = "(${inn.oversText})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFB5C7D5)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Match context pills (honest metadata instead of non-functional camera switchers)
        if (match != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Text(
                            text = match.formatEnum.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Text(
                            text = match.statusEnum.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    if (match.venue.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(99.dp)
                        ) {
                            Text(
                                text = match.venue,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Live Broadcast Match Radar (keeps Stream tab alive even without external video URL)
        if (match != null && inn != null) {
            item {
                val winProb = remember(match, inn.runs, inn.wickets, inn.legalBalls) {
                    CricketEngine.winProbabilityBatting(match, inn)
                }
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Radar, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(strings.broadcastRadar, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        WinProbabilityBar(
                            battingCode = inn.battingCode,
                            bowlingCode = inn.bowlingCode,
                            battingProbability = winProb
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.striker, style = MaterialTheme.typography.labelSmall, color = BroadcastGold)
                                val strikerStar = if (!inn.striker.isOut && match.statusEnum != MatchStatus.COMPLETED) "*" else ""
                                Text(
                                    text = "${inn.striker.name}$strikerStar",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${inn.striker.runs} (${inn.striker.balls}) • SR ${"%.0f".format(inn.striker.strikeRate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text(strings.bowler, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = inn.currentBowler.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${inn.currentBowler.wickets}/${inn.currentBowler.runsConceded} (${inn.currentBowler.oversText} ov)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        CurrentOverStrip(
                            overNumber = inn.legalBalls / 6,
                            labels = inn.currentOverLabels,
                            overRuns = inn.currentOverTotalRuns
                        )
                        Text(
                            text = "DRS Left: ${inn.battingCode} ${inn.drsRemainingBatting} • ${inn.bowlingCode} ${inn.drsRemainingBowling}" +
                                if (snap.pitchCondition.isNotBlank()) "  |  ${snap.pitchCondition}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Stream controls & Live Audio Commentary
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (ttsEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(strings.liveAudioCommentary, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    strings.audioCommentarySub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(checked = ttsEnabled, onCheckedChange = { onToggleTts() })
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showUrlDialog = true },
                            enabled = match != null,
                            modifier = Modifier.weight(1f).testTag("connect_stream_url_button")
                        ) {
                            Icon(Icons.Rounded.Tv, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (hasValidStreamUrl) strings.changeFeedUrl else strings.connectLiveStream)
                        }
                        if (isPlayingVideo && hasValidStreamUrl) {
                            OutlinedButton(onClick = { isPlayingVideo = false }) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.stop)
                            }
                        }
                    }

                    if (streamErrorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = streamErrorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else if (streamUrl.startsWith("http://")) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Insecure HTTP links are blocked for security. Please use an HTTPS stream URL.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Text(
                        text = if (hasValidStreamUrl) "Connected: $streamUrl"
                        else "Tip: Paste any HTTPS .mp4 or .m3u8 live match stream URL to play directly with the live scoreboard overlay.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Key Highlights Ticker
        item {
            Text(strings.keyMoments, style = MaterialTheme.typography.headlineMedium)
        }

        if (keyBalls.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.keyMomentsEmpty,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(keyBalls, key = { it.id.ifBlank { "hl_${it.sequence}" } }) { ball ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BallPill(ball.displayLabel)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "OV ${ball.overDisplay} • ${ball.bowlerName} to ${ball.batterName}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = ball.commentary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    if (showUrlDialog) {
        var inputUrl by remember(streamUrl) { mutableStateOf(streamUrl) }
        val trimmedInput = inputUrl.trim()
        val isUrlInvalid = trimmedInput.isNotEmpty() && !trimmedInput.startsWith("https://")
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            title = { Text("Connect Live Stream URL", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter a public HTTPS MP4 or HLS (.m3u8) live cricket broadcast URL.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = inputUrl,
                        onValueChange = { inputUrl = it },
                        label = { Text("Stream URL") },
                        placeholder = { Text("https://example.com/live/match.m3u8") },
                        isError = isUrlInvalid,
                        supportingText = if (isUrlInvalid) {
                            { Text("Only https:// stream URLs are supported (http:// is blocked).") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = { TextButton(onClick = { showUrlDialog = false }) { Text(strings.cancel) } },
            confirmButton = {
                Button(
                    onClick = {
                        streamErrorMessage = null
                        onUpdateStreamUrl(trimmedInput)
                        isPlayingVideo = trimmedInput.startsWith("https://")
                        showUrlDialog = false
                    },
                    enabled = !isUrlInvalid
                ) {
                    Text(strings.save)
                }
            }
        )
    }

    if (showShareDialog && match != null) {
        MatchSummaryShareDialog(
            match = match,
            onDismiss = { showShareDialog = false }
        )
    }
}
