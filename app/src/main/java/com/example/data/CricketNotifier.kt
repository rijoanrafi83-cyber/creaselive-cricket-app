package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.MilestoneAlert
import com.example.ui.localization.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.LinkedHashMap
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class CricketNotifier(context: Context) {

    private val appContext = context.applicationContext
    private val nextId = AtomicInteger(1001)

    init {
        createChannel()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Wickets & Match Milestones",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Live cricket alerts for wickets, half-centuries, centuries, hat-tricks, and match results."
                enableVibration(true)
            }
            val manager = appContext.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun postAlert(alert: MilestoneAlert): Boolean {
        if (!hasNotificationPermission()) return false
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(alert.title)
            .setContentText(alert.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setColor(if (alert.isWicket) 0xFFEF4444.toInt() else 0xFF10B981.toInt())
            .build()

        return try {
            NotificationManagerCompat.from(appContext).notify(nextId.incrementAndGet(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    companion object {
        const val CHANNEL_ID = "cricket_alerts_channel"
    }
}

private data class CachedAudio(
    val bytes: ByteArray,
    val mimeType: String,
    val sampleRate: Int = 24000,
    val channels: Int = 1,
    val bitsPerSample: Int = 16
)

private data class ParsedPcm(
    val pcmBytes: ByteArray,
    val sampleRate: Int,
    val channels: Int,
    val bitsPerSample: Int
)

/**
 * Low-latency natural cricket broadcast voice powered by streaming Gemini 3.1 Flash TTS
 * via Firebase AI Logic. Audio starts playing as soon as the first PCM chunk arrives,
 * with smooth AudioTrack buffering, LRU replay cache, and offline-only device TTS fallback.
 */
class CommentarySpeaker(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var ttsReady = false
    private var tts: TextToSpeech? = null
    private var currentLanguage: AppLanguage = AppLanguage.ENGLISH
    @Volatile
    private var pendingLocalSpeech: Pair<String, AppLanguage>? = null

    private var activeJob: Job? = null
    private var activeTrack: AudioTrack? = null
    private var activeMediaPlayer: MediaPlayer? = null
    private var activeTempFile: File? = null
    private val audioLock = Any()

    private val warmedUp = AtomicBoolean(false)
    @Volatile
    private var quotaCooldownUntilMs: Long = 0L
    private var lastQuotaNoticeMs: Long = 0L
    private var lastOfflineNoticeMs: Long = 0L

    /** Optional callback for surfacing real backend/App Check/network voice errors to UI. */
    @Volatile
    var onError: ((String) -> Unit)? = null

    private val audioCache = object : LinkedHashMap<String, CachedAudio>(CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedAudio>?): Boolean {
            return size > CACHE_SIZE
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private val geminiTtsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = GEMINI_TTS_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice(BROADCAST_VOICE_NAME))
            }
        )
    }

    init {
        initLocalFallbackTts()
    }

    /**
     * Pre-initializes the TTS model client and fetches/caches the App Check token quietly
     * so the very first live delivery speaks with minimal cold-start delay (uses zero Gemini quota).
     */
    fun warmUp() {
        if (!warmedUp.compareAndSet(false, true)) return
        scope.launch {
            try {
                if (FirebaseApp.getApps(appContext).isEmpty()) return@launch
                geminiTtsModel // trigger lazy initialization off main thread
                FirebaseAppCheck.getInstance().getAppCheckToken(false)
            } catch (e: Exception) {
                Log.d(TAG, "Voice warm-up skipped: ${e.message}")
            }
        }
    }

    private fun initLocalFallbackTts() {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    applyLocalLocale(currentLanguage)
                    tts?.setSpeechRate(0.94f)
                    tts?.setPitch(1.0f)
                    ttsReady = true
                    val pending = pendingLocalSpeech
                    pendingLocalSpeech = null
                    if (pending != null) {
                        speakWithLocalTts(pending.first, pending.second)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Local fallback TTS unavailable", e)
        }
    }

    fun setLanguage(language: AppLanguage) {
        currentLanguage = language
        if (ttsReady) {
            applyLocalLocale(language)
        }
    }

    private fun applyLocalLocale(language: AppLanguage) {
        val engine = tts ?: return
        val primary = engine.setLanguage(language.locale)
        var resolvedLocale = language.locale
        if (primary == TextToSpeech.LANG_MISSING_DATA || primary == TextToSpeech.LANG_NOT_SUPPORTED) {
            val fallback = when (language) {
                AppLanguage.BENGALI -> Locale.Builder().setLanguage("bn").setRegion("IN").build()
                AppLanguage.HINDI -> Locale.Builder().setLanguage("hi").build()
                AppLanguage.URDU -> Locale.Builder().setLanguage("ur").build()
                AppLanguage.ENGLISH -> Locale.ENGLISH
            }
            val fbStatus = engine.setLanguage(fallback)
            resolvedLocale = if (fbStatus == TextToSpeech.LANG_MISSING_DATA || fbStatus == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.ENGLISH)
                Locale.ENGLISH
            } else {
                fallback
            }
        }
        selectBestLocalVoice(engine, resolvedLocale)
    }

    private fun selectBestLocalVoice(engine: TextToSpeech, targetLocale: Locale) {
        try {
            val matching = engine.voices.orEmpty().filter { v ->
                v.locale.language.equals(targetLocale.language, ignoreCase = true) &&
                    !v.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
            }
            val best = matching.maxWithOrNull(
                compareBy<android.speech.tts.Voice>(
                    { it.locale.country.equals(targetLocale.country, ignoreCase = true) },
                    { it.quality },
                    { it.isNetworkConnectionRequired }
                )
            )
            if (best != null) {
                engine.voice = best
            }
        } catch (e: Exception) {
            Log.d(TAG, "Best local voice selection skipped: ${e.message}")
        }
    }

    fun speak(text: String, language: AppLanguage = currentLanguage) {
        if (text.isBlank()) return
        if (language != currentLanguage) setLanguage(language)

        val cleaned = formatForNaturalSpeech(text, language)
        val cacheKey = "${language.code}|$cleaned"

        stop()

        activeJob = scope.launch {
            try {
                // 1. Instant replay from cache (0ms latency, 0 API quota).
                val cached = synchronized(audioCache) { audioCache[cacheKey] }
                if (cached != null) {
                    if (isActive) {
                        playCachedAudio(cached)
                    }
                    return@launch
                }

                // 2. Respect temporary cooldown after HTTP 429 / QuotaExceededException so
                // commentary plays immediately via device voice instead of failing silently.
                if (System.currentTimeMillis() < quotaCooldownUntilMs) {
                    speakWithLocalTts(cleaned, language)
                    return@launch
                }

                // 3. Small debounce so rapid taps/corrections don't waste RPM quota.
                delay(REQUEST_DEBOUNCE_MS)
                if (!isActive) return@launch

                val streamed = streamSynthesizeAndPlay(cleaned, language)
                if (streamed != null) {
                    synchronized(audioCache) { audioCache[cacheKey] = streamed }
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.w(TAG, "Gemini TTS timed out; falling back to device voice", e)
                    notifyOfflineFallbackOnce(language)
                    speakWithLocalTts(cleaned, language)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                when {
                    isQuotaExceededError(e) -> {
                        Log.w(TAG, "Gemini TTS quota exceeded; cooling down and using device voice", e)
                        quotaCooldownUntilMs = System.currentTimeMillis() + QUOTA_COOLDOWN_MS
                        notifyQuotaFallbackOnce(language)
                        speakWithLocalTts(cleaned, language)
                    }
                    isOfflineNetworkError(e) -> {
                        Log.w(TAG, "Network unavailable for Gemini TTS; using device voice fallback", e)
                        notifyOfflineFallbackOnce(language)
                        speakWithLocalTts(cleaned, language)
                    }
                    else -> {
                        // Never mask configuration / App Check (403) / invalid request (400) errors.
                        Log.e(TAG, "Gemini natural voice synthesis failed", e)
                        val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "AI voice commentary failed."
                        onError?.invoke(msg)
                    }
                }
            }
        }
    }

    /**
     * Streams audio directly from Gemini TTS into AudioTrack so speech begins immediately
     * when the first chunk arrives instead of waiting for the whole sentence to finish.
     */
    private suspend fun streamSynthesizeAndPlay(script: String, language: AppLanguage): CachedAudio? {
        val prompt = buildBroadcastPrompt(script, language)
        val ctx = currentCoroutineContext()
        val cacheBuffer = ByteArrayOutputStream(64 * 1024)
        val prebuffer = ByteArrayOutputStream(16 * 1024)

        var firstChunkHandled = false
        var isCompressed = false
        var compressedExt = ".mp3"
        var detectedMime = "audio/L16;codec=pcm;rate=24000"
        var sampleRate = 24000
        var channels = 1
        var bitsPerSample = 16
        var bytesPerSample = 2
        var prebufferTarget = 5760 // ~120ms at 24kHz mono 16-bit
        var leftoverByte: Byte? = null

        var track: AudioTrack? = null
        var totalFramesWritten = 0L
        val gotAnyAudio = AtomicBoolean(false)
        val firstChunkTimedOut = AtomicBoolean(false)
        val startMs = System.currentTimeMillis()
        val myJob = ctx[kotlinx.coroutines.Job]

        fun ensureTrackStarted(): AudioTrack {
            track?.let { return it }
            val channelMask = if (channels == 2) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
            val encoding = if (bitsPerSample == 8) AudioFormat.ENCODING_PCM_8BIT else AudioFormat.ENCODING_PCM_16BIT
            val minBuf = AudioTrack.getMinBufferSize(sampleRate, channelMask, encoding).coerceAtLeast(4096)
            val oneSecondBuf = sampleRate * channels * bytesPerSample
            val bufferSize = maxOf(minBuf * 4, oneSecondBuf)

            val created = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(encoding)
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelMask)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferSize)
                .build()

            synchronized(audioLock) {
                if (!ctx.isActive) {
                    created.release()
                    throw CancellationException("Speaker stopped before playback")
                }
                releaseActiveAudioLocked()
                activeTrack = created
            }
            created.play()
            track = created
            return created
        }

        fun writePcmBytes(raw: ByteArray) {
            if (raw.isEmpty()) return
            // Guard 16-bit PCM byte alignment across chunk boundaries to prevent static.
            val aligned: ByteArray = if (bytesPerSample == 2) {
                val combined = if (leftoverByte != null) {
                    ByteArray(raw.size + 1).also {
                        it[0] = leftoverByte!!
                        System.arraycopy(raw, 0, it, 1, raw.size)
                        leftoverByte = null
                    }
                } else {
                    raw
                }
                if (combined.size % 2 == 1) {
                    leftoverByte = combined[combined.lastIndex]
                    combined.copyOf(combined.size - 1)
                } else {
                    combined
                }
            } else {
                raw
            }
            if (aligned.isEmpty()) return

            cacheBuffer.write(aligned)
            val active = track
            if (active == null) {
                prebuffer.write(aligned)
                if (prebuffer.size() >= prebufferTarget) {
                    val readyBytes = prebuffer.toByteArray()
                    prebuffer.reset()
                    val t = ensureTrackStarted()
                    writeAllToTrack(t, readyBytes)
                    totalFramesWritten += readyBytes.size / (channels * bytesPerSample)
                }
            } else {
                writeAllToTrack(active, aligned)
                totalFramesWritten += aligned.size / (channels * bytesPerSample)
            }
        }

        try {
            withTimeout(STREAM_TOTAL_TIMEOUT_MS) {
                val firstChunkJob = scope.launch {
                    delay(FIRST_CHUNK_TIMEOUT_MS)
                    if (!gotAnyAudio.get()) {
                        firstChunkTimedOut.set(true)
                        myJob?.cancel(CancellationException("Timed out waiting for first TTS audio chunk"))
                    }
                }
                try {
                    geminiTtsModel.generateContentStream(prompt).collect { chunk ->
                        if (!ctx.isActive) return@collect
                        val parts = chunk.candidates
                            .asSequence()
                            .flatMap { it.content.parts.asSequence() }
                            .filterIsInstance<InlineDataPart>()
                            .filter { part ->
                                part.inlineData.isNotEmpty() &&
                                    (part.mimeType.startsWith("audio/", ignoreCase = true) || part.mimeType.isBlank())
                            }

                        for (part in parts) {
                            if (gotAnyAudio.compareAndSet(false, true)) {
                                firstChunkJob.cancel()
                                val ttfaMs = System.currentTimeMillis() - startMs
                                Log.d(TAG, "First TTS audio chunk arrived in ${ttfaMs}ms")
                            }

                            var bytes = part.inlineData
                            if (!firstChunkHandled) {
                                firstChunkHandled = true
                                detectedMime = part.mimeType.ifBlank { "audio/L16;codec=pcm;rate=24000" }
                                val lower = detectedMime.lowercase(Locale.US)
                                isCompressed = lower.contains("mp3") || lower.contains("mpeg") ||
                                    lower.contains("ogg") || lower.contains("aac") ||
                                    lower.contains("mp4") || lower.contains("webm") ||
                                    lower.contains("flac")

                                if (isCompressed) {
                                    compressedExt = when {
                                        lower.contains("ogg") -> ".ogg"
                                        lower.contains("mp4") || lower.contains("aac") -> ".m4a"
                                        lower.contains("flac") -> ".flac"
                                        else -> ".mp3"
                                    }
                                } else {
                                    val parsed = parsePcmOrWav(bytes, detectedMime)
                                    sampleRate = parsed.sampleRate
                                    channels = parsed.channels
                                    bitsPerSample = parsed.bitsPerSample
                                    bytesPerSample = if (bitsPerSample == 8) 1 else 2
                                    prebufferTarget = (sampleRate * channels * bytesPerSample * PREBUFFER_MS) / 1000
                                    bytes = parsed.pcmBytes
                                }
                            }

                            if (isCompressed) {
                                cacheBuffer.write(bytes)
                            } else {
                                writePcmBytes(bytes)
                            }
                        }
                    }
                } finally {
                    firstChunkJob.cancel()
                }
            }

            if (!gotAnyAudio.get()) {
                throw IllegalStateException("Gemini TTS returned no audio data.")
            }

            val fullBytes = cacheBuffer.toByteArray()
            if (isCompressed) {
                playCompressedWithMediaPlayer(fullBytes, compressedExt)
                return CachedAudio(fullBytes, detectedMime, sampleRate, channels, bitsPerSample)
            }

            // Flush any short trailing prebuffer (e.g., very brief clip shorter than prebufferTarget)
            if (prebuffer.size() > 0 && ctx.isActive) {
                val tailBytes = prebuffer.toByteArray()
                prebuffer.reset()
                val t = ensureTrackStarted()
                writeAllToTrack(t, tailBytes)
                totalFramesWritten += tailBytes.size / (channels * bytesPerSample)
            }

            val playingTrack = track
            if (playingTrack != null && totalFramesWritten > 0 && ctx.isActive) {
                val expectedRemainingMs = ((totalFramesWritten - playingTrack.playbackHeadPosition.toLong())
                    .coerceAtLeast(0L) * 1000L) / sampleRate
                val tailDeadline = System.currentTimeMillis() + expectedRemainingMs + 700L
                while (ctx.isActive &&
                    playingTrack.playbackHeadPosition.toLong() < totalFramesWritten &&
                    System.currentTimeMillis() < tailDeadline
                ) {
                    delay(35L)
                }
            }

            return if (fullBytes.isNotEmpty()) {
                CachedAudio(fullBytes, detectedMime, sampleRate, channels, bitsPerSample)
            } else {
                null
            }
        } catch (e: CancellationException) {
            if (firstChunkTimedOut.get()) {
                throw IOException("Timed out waiting for first TTS audio chunk", e)
            }
            throw e
        } finally {
            track?.let { t ->
                synchronized(audioLock) {
                    if (activeTrack === t) {
                        releaseTrackSafely(t)
                        activeTrack = null
                    }
                }
            }
        }
    }

    private fun writeAllToTrack(track: AudioTrack, bytes: ByteArray) {
        var offset = 0
        while (offset < bytes.size) {
            val written = track.write(bytes, offset, bytes.size - offset)
            if (written <= 0) break
            offset += written
        }
    }

    private suspend fun playCachedAudio(cached: CachedAudio) {
        val lowerMime = cached.mimeType.lowercase(Locale.US)
        val isCompressed = lowerMime.contains("mp3") || lowerMime.contains("mpeg") ||
            lowerMime.contains("ogg") || lowerMime.contains("aac") ||
            lowerMime.contains("mp4") || lowerMime.contains("webm") ||
            lowerMime.contains("flac")

        if (isCompressed) {
            val ext = when {
                lowerMime.contains("ogg") -> ".ogg"
                lowerMime.contains("mp4") || lowerMime.contains("aac") -> ".m4a"
                lowerMime.contains("flac") -> ".flac"
                else -> ".mp3"
            }
            playCompressedWithMediaPlayer(cached.bytes, ext)
        } else {
            playStaticPcm(
                ParsedPcm(
                    pcmBytes = cached.bytes,
                    sampleRate = cached.sampleRate,
                    channels = cached.channels,
                    bitsPerSample = cached.bitsPerSample
                )
            )
        }
    }

    private suspend fun playStaticPcm(parsed: ParsedPcm) {
        val pcm = parsed.pcmBytes
        if (pcm.isEmpty()) return

        val channelMask = if (parsed.channels == 2) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
        val encoding = if (parsed.bitsPerSample == 8) AudioFormat.ENCODING_PCM_8BIT else AudioFormat.ENCODING_PCM_16BIT
        val bytesPerSample = if (encoding == AudioFormat.ENCODING_PCM_8BIT) 1 else 2
        val totalFrames = pcm.size / (parsed.channels * bytesPerSample)
        if (totalFrames <= 0) return

        val minBuf = AudioTrack.getMinBufferSize(parsed.sampleRate, channelMask, encoding).coerceAtLeast(4096)
        val useStatic = pcm.size <= MAX_STATIC_PCM_BYTES
        val bufferSize = if (useStatic) pcm.size else maxOf(minBuf * 4, 32768)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(encoding)
                    .setSampleRate(parsed.sampleRate)
                    .setChannelMask(channelMask)
                    .build()
            )
            .setTransferMode(if (useStatic) AudioTrack.MODE_STATIC else AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bufferSize)
            .build()

        synchronized(audioLock) {
            releaseActiveAudioLocked()
            activeTrack = track
        }

        try {
            if (useStatic) {
                track.write(pcm, 0, pcm.size)
                track.play()
            } else {
                track.play()
                writeAllToTrack(track, pcm)
            }
            val expectedDurationMs = (totalFrames * 1000L) / parsed.sampleRate
            val deadline = System.currentTimeMillis() + expectedDurationMs + 700L
            while (currentCoroutineContext().isActive &&
                track.playbackHeadPosition.toLong() < totalFrames &&
                System.currentTimeMillis() < deadline
            ) {
                delay(35L)
            }
        } finally {
            synchronized(audioLock) {
                if (activeTrack === track) {
                    releaseTrackSafely(track)
                    activeTrack = null
                }
            }
        }
    }

    private fun buildBroadcastPrompt(script: String, language: AppLanguage): String {
        val isExcited = script.contains("SIX", ignoreCase = true) ||
            script.contains("FOUR", ignoreCase = true) ||
            script.contains("ছক্কা") || script.contains("চার!") ||
            script.contains("छक्का") || script.contains("चौका") ||
            script.contains("چھکا") || script.contains("چوکا") ||
            script.contains("OUT!", ignoreCase = true) || script.contains("WICKET", ignoreCase = true) ||
            script.contains("আউট") || script.contains("উইকেট") || script.contains("বোল্ড") ||
            script.contains("बोल्ड") || script.contains("بولڈ")

        val langName = when (language) {
            AppLanguage.BENGALI -> "Bengali"
            AppLanguage.HINDI -> "Hindi"
            AppLanguage.URDU -> "Urdu"
            AppLanguage.ENGLISH -> "English"
        }
        val mood = if (isExcited) "excited" else "calm, warm"
        // Keep directive ultra-short to minimize time-to-first-audio while steering natural tone.
        return "Live $langName cricket commentator, $mood. Read only:\n$script"
    }

    private fun isQuotaExceededError(e: Exception): Boolean {
        if (e is QuotaExceededException) return true
        val causeChain = generateSequence<Throwable>(e) { it.cause }
        if (causeChain.any { it is QuotaExceededException }) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in msg || "403" in msg || "401" in msg || "400" in msg) return false
            return "429" in msg ||
                "quota" in msg ||
                "resource_exhausted" in msg ||
                "resource exhausted" in msg ||
                "rate limit" in msg ||
                "too many requests" in msg
        }
        return false
    }

    private fun isOfflineNetworkError(e: Exception): Boolean {
        if (e is IOException) return true
        val causeChain = generateSequence<Throwable>(e) { it.cause }
        if (causeChain.any { it is IOException }) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in msg || "403" in msg || "401" in msg || "400" in msg) return false
            return "unavailable" in msg || "network" in msg || "timeout" in msg || "503" in msg || "504" in msg
        }
        return false
    }

    private fun notifyQuotaFallbackOnce(language: AppLanguage) {
        val now = System.currentTimeMillis()
        if (now - lastQuotaNoticeMs < QUOTA_COOLDOWN_MS) return
        lastQuotaNoticeMs = now
        val msg = when (language) {
            AppLanguage.BENGALI -> "AI ভয়েসের সীমা শেষ হওয়ায় এখন ফোনের ভয়েসে কমেন্ট্রি চলছে (১ মিনিট পর আবার চেষ্টা করবে)।"
            AppLanguage.HINDI -> "AI आवाज़ की सीमा पूरी होने से अभी फ़ोन की आवाज़ चल रही है।"
            AppLanguage.URDU -> "AI آواز کی حد پوری ہونے پر اب فون کی آواز چل رہی ہے۔"
            AppLanguage.ENGLISH -> "AI voice limit reached — using device voice for 60s so commentary continues."
        }
        onError?.invoke(msg)
    }

    private fun notifyOfflineFallbackOnce(language: AppLanguage) {
        val now = System.currentTimeMillis()
        if (now - lastOfflineNoticeMs < 30_000L) return
        lastOfflineNoticeMs = now
        val msg = when (language) {
            AppLanguage.BENGALI -> "ইন্টারনেট ধীর/বন্ধ থাকায় ফোনের ভয়েস ব্যবহার হচ্ছে।"
            AppLanguage.HINDI -> "इंटरनेट धीमा/बंद होने से फ़ोन की आवाज़ चल रही है।"
            AppLanguage.URDU -> "انٹرنیٹ سست/بند ہونے پر فون کی آواز استعمال ہو رہی ہے۔"
            AppLanguage.ENGLISH -> "Slow/offline network — using device voice."
        }
        onError?.invoke(msg)
    }

    private fun speakWithLocalTts(cleaned: String, language: AppLanguage) {
        if (!ttsReady) {
            pendingLocalSpeech = cleaned to language
            return
        }
        mainHandler.post {
            if (!ttsReady) {
                pendingLocalSpeech = cleaned to language
                return@post
            }
            applyLocalLocale(language)
            tts?.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "ball_${System.currentTimeMillis()}")
        }
    }

    private fun parsePcmOrWav(bytes: ByteArray, mimeType: String): ParsedPcm {
        if (bytes.size >= 44 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'A'.code.toByte() &&
            bytes[10] == 'V'.code.toByte() && bytes[11] == 'E'.code.toByte()
        ) {
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            var pos = 12
            var sampleRate = 24000
            var channels = 1
            var bitsPerSample = 16
            var dataOffset = 44
            var dataSize = bytes.size - 44

            while (pos + 8 <= bytes.size) {
                val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
                val chunkSize = buf.getInt(pos + 4).coerceAtLeast(0)
                val bodyStart = pos + 8
                if (chunkId == "fmt " && bodyStart + 16 <= bytes.size) {
                    channels = buf.getShort(bodyStart + 2).toInt().coerceIn(1, 2)
                    sampleRate = buf.getInt(bodyStart + 4).coerceIn(8000, 48000)
                    bitsPerSample = buf.getShort(bodyStart + 14).toInt()
                } else if (chunkId == "data") {
                    dataOffset = bodyStart
                    dataSize = chunkSize.coerceAtMost(bytes.size - bodyStart)
                    break
                }
                val padded = if (chunkSize % 2 == 1) chunkSize + 1 else chunkSize
                pos = bodyStart + padded
            }

            val pcm = if (dataOffset < bytes.size && dataSize > 0) {
                bytes.copyOfRange(dataOffset, dataOffset + dataSize)
            } else {
                bytes.copyOfRange(44, bytes.size)
            }
            return ParsedPcm(pcm, sampleRate, channels, bitsPerSample)
        }

        val rateMatch = Regex("""rate\s*=\s*(\d+)""", RegexOption.IGNORE_CASE).find(mimeType)
        val sampleRate = rateMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(8000, 48000) ?: 24000
        return ParsedPcm(
            pcmBytes = bytes,
            sampleRate = sampleRate,
            channels = 1,
            bitsPerSample = 16
        )
    }

    private suspend fun playCompressedWithMediaPlayer(bytes: ByteArray, ext: String) {
        val tempFile = File.createTempFile("commentary_", ext, appContext.cacheDir)
        tempFile.writeBytes(bytes)

        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            setDataSource(tempFile.absolutePath)
            prepare()
        }

        synchronized(audioLock) {
            releaseActiveAudioLocked()
            activeMediaPlayer = player
            activeTempFile = tempFile
        }

        try {
            player.start()
            while (currentCoroutineContext().isActive && player.isPlaying) {
                delay(45L)
            }
        } finally {
            synchronized(audioLock) {
                if (activeMediaPlayer === player) {
                    releasePlayerSafely(player)
                    activeMediaPlayer = null
                }
                if (activeTempFile === tempFile) {
                    tempFile.delete()
                    activeTempFile = null
                }
            }
        }
    }

    private fun releaseTrackSafely(track: AudioTrack) {
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
        } catch (_: IllegalStateException) {
        }
        try {
            track.release()
        } catch (_: Exception) {
        }
    }

    private fun releasePlayerSafely(player: MediaPlayer) {
        try {
            if (player.isPlaying) player.stop()
        } catch (_: IllegalStateException) {
        }
        try {
            player.release()
        } catch (_: Exception) {
        }
    }

    private fun releaseActiveAudioLocked() {
        activeTrack?.let {
            releaseTrackSafely(it)
            activeTrack = null
        }
        activeMediaPlayer?.let {
            releasePlayerSafely(it)
            activeMediaPlayer = null
        }
        activeTempFile?.let {
            try {
                it.delete()
            } catch (_: Exception) {
            }
            activeTempFile = null
        }
    }

    private fun formatForNaturalSpeech(raw: String, language: AppLanguage): String {
        var text = raw
            .replace("[FREE HIT]", "Free hit.")
            .replace("[ফ্রি হিট]", "ফ্রি হিট।")
            .replace("[फ्री हिट]", "फ्री हिट।")
            .replace("[فری ہٹ]", "فری ہٹ۔")
            .replace(" — ", ", ")
            .replace("সিঙ্গেল/রান", "রান")
            .replace("-এর", " এর")
            .replace("-কে", " কে")
            .replace("MCC নিয়ম", "ক্রিকেটের নিয়ম")

        val plusWord = when (language) {
            AppLanguage.BENGALI -> " এবং "
            AppLanguage.HINDI -> " और "
            AppLanguage.URDU -> " اور "
            AppLanguage.ENGLISH -> " plus "
        }
        text = text.replace(" + ", plusWord)

        val scoreRegex = Regex("""([0-9০-৯]+)\s*/\s*([0-9০-৯]+)""")
        text = scoreRegex.replace(text) { match ->
            val runs = match.groupValues[1]
            val wktsRaw = match.groupValues[2]
            val wkts = wktsRaw
                .replace('০', '0').replace('১', '1').replace('২', '2')
                .replace('৩', '3').replace('৪', '4').replace('৫', '5')
                .replace('৬', '6').replace('৭', '7').replace('৮', '8')
                .replace('৯', '9')
                .toIntOrNull() ?: -1
            when (language) {
                AppLanguage.BENGALI -> when (wkts) {
                    0 -> "বিনা উইকেটে $runs রান"
                    10 -> "অলআউট হয়ে $runs রান"
                    else -> "$wktsRaw উইকেটে $runs রান"
                }
                AppLanguage.HINDI -> when (wkts) {
                    0 -> "बिना किसी नुकसान के $runs रन"
                    10 -> "ऑल आउट $runs रन"
                    else -> "$wktsRaw विकेट पर $runs रन"
                }
                AppLanguage.URDU -> when (wkts) {
                    0 -> "بغیر کسی نقصان کے $runs رنز"
                    10 -> "آل آؤٹ $runs رنز"
                    else -> "$wktsRaw وکٹ پر $runs رنز"
                }
                AppLanguage.ENGLISH -> when (wkts) {
                    0 -> "$runs for no loss"
                    10 -> "$runs all out"
                    else -> "$runs for $wktsRaw"
                }
            }
        }

        text = expandLegacyDismissalCodes(text, language)
        text = text.replace("/", " ")
        return text.trim()
    }

    private fun expandLegacyDismissalCodes(raw: String, language: AppLanguage): String {
        var text = raw
        val caughtAndBowledRegex = Regex("""\bc\s*&\s*b\s+([^!.,।۔()]+)""", RegexOption.IGNORE_CASE)
        val caughtBowledRegex = Regex("""\bc\s+([^!.,।۔()]+?)\s+b\s+([^!.,।۔()]+)""", RegexOption.IGNORE_CASE)
        val stumpedRegex = Regex("""\bst\s+([^!.,।۔()]+?)\s+b\s+([^!.,।۔()]+)""", RegexOption.IGNORE_CASE)
        val lbwRegex = Regex("""\blbw\s+b\s+([^!.,।۔()]+)""", RegexOption.IGNORE_CASE)
        val hitWicketRegex = Regex("""\bhit\s+wicket\s+b\s+([^!.,।۔()]+)""", RegexOption.IGNORE_CASE)
        val bowledRegex = Regex("""\bb\s+([^!.,।۔()]+)""")

        text = caughtAndBowledRegex.replace(text) { m ->
            val bw = m.groupValues[1].trim()
            when (language) {
                AppLanguage.BENGALI -> "নিজেই দুর্দান্ত ক্যাচ ধরলেন $bw"
                AppLanguage.HINDI -> "खुद ही शानदार कैच पकड़ा $bw ने"
                AppLanguage.URDU -> "خود ہی شاندار کیچ پکڑا $bw نے"
                AppLanguage.ENGLISH -> "caught and bowled by $bw"
            }
        }
        text = caughtBowledRegex.replace(text) { m ->
            val f = m.groupValues[1].trim()
            val bw = m.groupValues[2].trim()
            when (language) {
                AppLanguage.BENGALI -> "$bw এর বলে দারুণ একটা ক্যাচ ধরলেন $f"
                AppLanguage.HINDI -> "$bw की गेंद पर $f ने शानदार कैच पकड़ा"
                AppLanguage.URDU -> "$bw کی گیند پر $f نے شاندار کیچ پکڑا"
                AppLanguage.ENGLISH -> "caught by $f off the bowling of $bw"
            }
        }
        text = stumpedRegex.replace(text) { m ->
            val f = m.groupValues[1].trim()
            val bw = m.groupValues[2].trim()
            when (language) {
                AppLanguage.BENGALI -> "$bw এর বলে দারুণ স্টাম্পিং করলেন $f"
                AppLanguage.HINDI -> "$bw की गेंद पर $f ने स्टंप आउट किया"
                AppLanguage.URDU -> "$bw کی گیند پر $f نے اسٹمپ آؤٹ کیا"
                AppLanguage.ENGLISH -> "stumped by $f off the bowling of $bw"
            }
        }
        text = lbwRegex.replace(text) { m ->
            val bw = m.groupValues[1].trim()
            when (language) {
                AppLanguage.BENGALI -> "এলবিডব্লিউ করলেন $bw"
                AppLanguage.HINDI -> "एलबीडब्ल्यू किया $bw ने"
                AppLanguage.URDU -> "ایل بی ڈبلیو کیا $bw نے"
                AppLanguage.ENGLISH -> "LBW, bowled by $bw"
            }
        }
        text = hitWicketRegex.replace(text) { m ->
            val bw = m.groupValues[1].trim()
            when (language) {
                AppLanguage.BENGALI -> "হিট উইকেট, বোলার $bw"
                AppLanguage.HINDI -> "हिट विकेट, गेंदबाज़ $bw"
                AppLanguage.URDU -> "ہٹ وکٹ، بولر $bw"
                AppLanguage.ENGLISH -> "hit wicket off $bw"
            }
        }
        text = bowledRegex.replace(text) { m ->
            val bw = m.groupValues[1].trim()
            when (language) {
                AppLanguage.BENGALI -> "বোল্ড বাই $bw"
                AppLanguage.HINDI -> "बोल्ड बाय $bw"
                AppLanguage.URDU -> "بولڈ بائی $bw"
                AppLanguage.ENGLISH -> "bowled by $bw"
            }
        }
        return text
    }

    fun stop() {
        pendingLocalSpeech = null
        mainHandler.removeCallbacksAndMessages(null)
        activeJob?.cancel()
        activeJob = null
        synchronized(audioLock) {
            releaseActiveAudioLocked()
        }
        tts?.stop()
    }

    fun shutdown() {
        onError = null
        stop()
        scope.cancel()
        synchronized(audioCache) {
            audioCache.clear()
        }
        tts?.shutdown()
        tts = null
    }

    companion object {
        private const val TAG = "CommentarySpeaker"
        private const val GEMINI_TTS_MODEL = "gemini-3.1-flash-tts-preview"
        private const val BROADCAST_VOICE_NAME = "Charon"
        private const val FIRST_CHUNK_TIMEOUT_MS = 6_000L
        private const val STREAM_TOTAL_TIMEOUT_MS = 25_000L
        private const val REQUEST_DEBOUNCE_MS = 280L
        private const val QUOTA_COOLDOWN_MS = 60_000L
        private const val PREBUFFER_MS = 120
        private const val CACHE_SIZE = 48
        private const val MAX_STATIC_PCM_BYTES = 512 * 1024
    }
}
