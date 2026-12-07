package com.lilystation.app.preview

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.lilystation.app.util.LilyDiagnostics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
data class GlobalAudioState(
    val file: File? = null,
    val queue: List<File> = emptyList(),
    val currentIndex: Int = 0,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val qualitySpec: String = "",
    val artworkBitmap: ImageBitmap? = null,
    val artworkTintArgb: Int? = null,
    val isPlaying: Boolean = false,
    val isReady: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val sleepTimerEndMs: Long? = null,
    val sleepAfterCurrentTrack: Boolean = false,
    val errorMsg: String? = null,
)

/**
 * App-scoped persistent audio controller backed by [LilyAudioPlaybackService] (Media3 [MediaSessionService])
 * with graceful fallback to a local [ExoPlayer] if session binding fails.
 */
object GlobalAudioPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(GlobalAudioState())
    val state: StateFlow<GlobalAudioState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var fallbackPlayer: ExoPlayer? = null
    private var appContextRef: Context? = null
    private var pendingQueueRequest: Pair<List<File>, Int>? = null
    private var loadTrackJob: Job? = null
    private var metaTrackJob: Job? = null
    private var queueMetaJob: Job? = null
    private var sleepTimerJob: Job? = null

    private fun activePlayer(): Player? = mediaController ?: fallbackPlayer

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val p = activePlayer() ?: return
            if (playbackState == Player.STATE_READY) {
                _state.update {
                    it.copy(
                        isReady = true,
                        durationMs = p.duration.coerceAtLeast(it.durationMs),
                        errorMsg = null,
                    )
                }
            } else if (playbackState == Player.STATE_ENDED) {
                if (_state.value.sleepAfterCurrentTrack) {
                    p.pause()
                    _state.update {
                        it.copy(
                            isReady = true,
                            isPlaying = false,
                            sleepAfterCurrentTrack = false,
                            positionMs = p.duration.coerceAtLeast(it.durationMs),
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            isReady = true,
                            isPlaying = false,
                            positionMs = p.duration.coerceAtLeast(it.durationMs),
                        )
                    }
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val p = activePlayer() ?: return
            val queue = _state.value.queue
            if (queue.isEmpty()) return
            val idx = p.currentMediaItemIndex.coerceIn(0, queue.lastIndex)
            val newFile = queue[idx]
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && _state.value.sleepAfterCurrentTrack) {
                p.pause()
                _state.update {
                    it.copy(
                        isPlaying = false,
                        sleepAfterCurrentTrack = false,
                    )
                }
            }
            if (_state.value.file?.absolutePath != newFile.absolutePath || _state.value.currentIndex != idx) {
                _state.update {
                    it.copy(
                        file = newFile,
                        currentIndex = idx,
                        title = newFile.nameWithoutExtension,
                        artist = "",
                        album = "",
                        qualitySpec = "",
                        artworkBitmap = null,
                        artworkTintArgb = null,
                        positionMs = p.currentPosition.coerceAtLeast(0L),
                        durationMs = p.duration.coerceAtLeast(0L),
                        errorMsg = null,
                    )
                }
                loadTrackMetadataAsync(newFile)
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _state.update { it.copy(repeatMode = repeatMode) }
        }

        override fun onPlayerError(error: PlaybackException) {
            LilyDiagnostics.log("AudioError", "${error.errorCodeName}: ${error.message}")
            _state.update {
                it.copy(
                    isPlaying = false,
                    errorMsg = error.localizedMessage ?: "Unable to play audio stream",
                )
            }
        }
    }

    /**
     * Attaches cleanly to an active track or starts playback with [queue].
     */
    fun attachOrPlay(context: Context, file: File, queue: List<File> = emptyList()) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        val effectiveQueue = normalizeQueue(file, queue)
        val startIdx = effectiveQueue.indexOfFirst { it.absolutePath == file.absolutePath }.coerceAtLeast(0)
        val current = _state.value
        val active = activePlayer()
        if (current.file?.absolutePath == file.absolutePath && active != null && current.errorMsg == null) {
            val currentPaths = current.queue.map { it.absolutePath }
            val nextPaths = effectiveQueue.map { it.absolutePath }
            if (effectiveQueue.size > 1 && nextPaths != currentPaths) {
                if (current.queue.size <= 1) {
                    val beforeItems = effectiveQueue.subList(0, startIdx).map { buildMediaItem(it, null) }
                    val afterItems = effectiveQueue.subList(startIdx + 1, effectiveQueue.size).map { buildMediaItem(it, null) }
                    if (beforeItems.isNotEmpty()) active.addMediaItems(0, beforeItems)
                    if (afterItems.isNotEmpty()) active.addMediaItems(afterItems)
                    _state.update { it.copy(queue = effectiveQueue, currentIndex = startIdx) }
                    populateRemainingQueueMetadata(active, effectiveQueue, startIdx)
                } else {
                    playQueue(appCtx, effectiveQueue, startIdx)
                    return
                }
            }
            refreshProgress()
            return
        }
        playQueue(appCtx, effectiveQueue, startIdx)
    }

    fun play(context: Context, file: File) {
        playQueue(context, listOf(file), 0)
    }

    fun playQueue(context: Context, files: List<File>, startIndex: Int = 0) {
        if (files.isEmpty()) return
        val appCtx = context.applicationContext
        appContextRef = appCtx
        val targetCandidate = files[startIndex.coerceIn(0, files.lastIndex)]

        loadTrackJob?.cancel()
        metaTrackJob?.cancel()
        queueMetaJob?.cancel()

        loadTrackJob = scope.launch {
            val valid = withContext(Dispatchers.IO) { files.filter { it.isFile } }
            if (valid.isEmpty()) return@launch
            val resolvedIdx = valid.indexOfFirst { it.absolutePath == targetCandidate.absolutePath }
                .let { if (it >= 0) it else startIndex.coerceIn(0, valid.lastIndex) }
            val target = valid[resolvedIdx]

            LilyDiagnostics.log("Audio", "Play ${target.name} (${resolvedIdx + 1}/${valid.size})")

            _state.update {
                it.copy(
                    file = target,
                    queue = valid,
                    currentIndex = resolvedIdx,
                    title = target.nameWithoutExtension,
                    artist = "",
                    album = "",
                    qualitySpec = target.extension.uppercase(Locale.ROOT),
                    artworkBitmap = null,
                    artworkTintArgb = null,
                    isPlaying = true,
                    isReady = false,
                    positionMs = 0L,
                    durationMs = 0L,
                    errorMsg = null,
                )
            }

            ensurePlayerAndStart(appCtx, valid, resolvedIdx)
        }
    }

    private fun ensurePlayerAndStart(appCtx: Context, queue: List<File>, startIndex: Int) {
        appContextRef = appCtx
        val existing = activePlayer()
        if (existing != null) {
            startPlaybackOnPlayer(existing, queue, startIndex)
            return
        }
        pendingQueueRequest = queue to startIndex
        if (controllerFuture != null) return

        val token = SessionToken(appCtx, ComponentName(appCtx, LilyAudioPlaybackService::class.java))
        val future = MediaController.Builder(appCtx, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    val pending = pendingQueueRequest
                    pendingQueueRequest = null
                    if (pending != null) {
                        startPlaybackOnPlayer(controller, pending.first, pending.second)
                    }
                } catch (err: Throwable) {
                    LilyDiagnostics.log("Audio", "MediaController fallback: ${err.message}")
                    controllerFuture = null
                    val local = ensureFallbackPlayer(appCtx)
                    val pending = pendingQueueRequest
                    pendingQueueRequest = null
                    if (pending != null) {
                        startPlaybackOnPlayer(local, pending.first, pending.second)
                    }
                }
            },
            ContextCompat.getMainExecutor(appCtx),
        )
    }

    private fun ensureFallbackPlayer(appCtx: Context): ExoPlayer {
        fallbackPlayer?.let { return it }
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        return ExoPlayer.Builder(appCtx)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                addListener(playerListener)
                fallbackPlayer = this
            }
    }

    private fun startPlaybackOnPlayer(player: Player, queue: List<File>, startIndex: Int) {
        loadTrackJob?.cancel()
        queueMetaJob?.cancel()
        loadTrackJob = scope.launch {
            val target = queue[startIndex]
            val startMeta = withContext(Dispatchers.IO) { readAudioMeta(target) }
            val mediaItems = queue.mapIndexed { index, f ->
                buildMediaItem(f, if (index == startIndex) startMeta else null)
            }

            if (startMeta != null && _state.value.file?.absolutePath == target.absolutePath) {
                _state.update { cur ->
                    cur.copy(
                        title = startMeta.title ?: cur.title,
                        artist = startMeta.artist.orEmpty(),
                        album = startMeta.album.orEmpty(),
                        qualitySpec = startMeta.qualitySpec,
                        artworkBitmap = startMeta.artworkBitmap,
                        artworkTintArgb = startMeta.tintArgb,
                        durationMs = if (cur.durationMs > 0L) cur.durationMs else startMeta.durationMs,
                    )
                }
            }

            player.setMediaItems(mediaItems, startIndex, 0L)
            player.prepare()
            player.play()

            populateRemainingQueueMetadata(player, queue, startIndex)
        }
    }

    private fun populateRemainingQueueMetadata(player: Player, queue: List<File>, skipIndex: Int) {
        if (queue.size <= 1) return
        queueMetaJob?.cancel()
        queueMetaJob = scope.launch {
            for (i in queue.indices) {
                if (!isActive) break
                if (i == skipIndex) continue
                val f = queue[i]
                val meta = withContext(Dispatchers.IO) { readAudioMeta(f) } ?: continue
                if (!isActive) break
                if (i < player.mediaItemCount && player.getMediaItemAt(i).mediaId == f.absolutePath) {
                    player.replaceMediaItem(i, buildMediaItem(f, meta))
                }
            }
        }
    }

    private fun buildMediaItem(file: File, meta: AudioTrackMeta?): MediaItem {
        val uri = ThumbnailCache.uriForPath(file.absolutePath) ?: Uri.fromFile(file)
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(meta?.title ?: file.nameWithoutExtension)
        if (meta != null) {
            meta.artist?.let { metaBuilder.setArtist(it) }
            meta.album?.let { metaBuilder.setAlbumTitle(it) }
            meta.notificationArtworkJpeg?.let { bytes ->
                metaBuilder.setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }
        }
        return MediaItem.Builder()
            .setMediaId(file.absolutePath)
            .setUri(uri)
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    private fun loadTrackMetadataAsync(file: File) {
        metaTrackJob?.cancel()
        metaTrackJob = scope.launch {
            val meta = withContext(Dispatchers.IO) { readAudioMeta(file) }
            if (meta != null && _state.value.file?.absolutePath == file.absolutePath) {
                _state.update { cur ->
                    cur.copy(
                        title = meta.title ?: cur.title,
                        artist = meta.artist.orEmpty(),
                        album = meta.album.orEmpty(),
                        qualitySpec = meta.qualitySpec,
                        artworkBitmap = meta.artworkBitmap,
                        artworkTintArgb = meta.tintArgb,
                        durationMs = if (cur.durationMs > 0L) cur.durationMs else meta.durationMs,
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        val p = activePlayer() ?: return
        if (p.isPlaying) {
            p.pause()
        } else {
            if (p.playbackState == Player.STATE_ENDED) p.seekTo(0L)
            p.play()
        }
        refreshProgress()
    }

    fun pause() {
        val p = activePlayer() ?: return
        if (p.isPlaying) {
            p.pause()
            refreshProgress()
        }
    }

    fun skipToNext() {
        val p = activePlayer() ?: return
        if (p.hasNextMediaItem()) {
            p.seekToNextMediaItem()
            p.play()
            refreshProgress()
        } else if (_state.value.queue.size > 1) {
            p.seekTo(0, 0L)
            p.play()
            refreshProgress()
        }
    }

    fun skipToPrevious() {
        val p = activePlayer() ?: return
        if (p.currentPosition > 4_000L) {
            p.seekTo(0L)
        } else if (p.hasPreviousMediaItem()) {
            p.seekToPreviousMediaItem()
            p.play()
        } else if (_state.value.queue.size > 1) {
            p.seekTo(_state.value.queue.lastIndex, 0L)
            p.play()
        } else {
            p.seekTo(0L)
        }
        refreshProgress()
    }

    fun skipToIndex(index: Int) {
        val p = activePlayer() ?: return
        val queue = _state.value.queue
        if (index !in queue.indices) return
        if (index == p.currentMediaItemIndex && p.mediaItemCount == queue.size) return
        p.seekTo(index, 0L)
        p.play()
        refreshProgress()
    }

    fun toggleShuffle() {
        val p = activePlayer() ?: return
        val next = !p.shuffleModeEnabled
        p.shuffleModeEnabled = next
        _state.update { it.copy(shuffleEnabled = next) }
    }

    fun cycleRepeatMode() {
        val p = activePlayer() ?: return
        val next = when (p.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        p.repeatMode = next
        _state.update { it.copy(repeatMode = next) }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes != null && minutes > 0) {
            val delayMs = minutes * 60_000L
            val endMs = System.currentTimeMillis() + delayMs
            _state.update {
                it.copy(
                    sleepTimerEndMs = endMs,
                    sleepAfterCurrentTrack = false,
                )
            }
            sleepTimerJob = scope.launch {
                delay(delayMs)
                activePlayer()?.pause()
                _state.update { it.copy(sleepTimerEndMs = null, isPlaying = false) }
            }
        } else {
            _state.update {
                it.copy(
                    sleepTimerEndMs = null,
                    sleepAfterCurrentTrack = false,
                )
            }
        }
    }

    fun setSleepAfterCurrentTrack(enabled: Boolean) {
        if (enabled) {
            sleepTimerJob?.cancel()
            sleepTimerJob = null
        }
        _state.update {
            it.copy(
                sleepAfterCurrentTrack = enabled,
                sleepTimerEndMs = if (enabled) null else it.sleepTimerEndMs,
            )
        }
    }

    fun seekDelta(deltaMs: Long) {
        val p = activePlayer() ?: return
        val cur = p.currentPosition.coerceAtLeast(0L)
        seekTo(cur + deltaMs)
    }

    fun seekTo(positionMs: Long) {
        val p = activePlayer() ?: return
        val maxDur = p.duration.coerceAtLeast(_state.value.durationMs).coerceAtLeast(0L)
        val clamped = positionMs.coerceIn(0L, maxDur.coerceAtLeast(0L))
        p.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun refreshProgress() {
        val p = activePlayer() ?: return
        if (_state.value.file == null) return

        val timerEnd = _state.value.sleepTimerEndMs
        if (timerEnd != null && System.currentTimeMillis() >= timerEnd) {
            p.pause()
            _state.update { it.copy(sleepTimerEndMs = null, isPlaying = false) }
        }

        _state.update { cur ->
            val dur = p.duration.coerceAtLeast(cur.durationMs)
            val pos = p.currentPosition.coerceAtLeast(0L).let {
                if (dur > 0L) it.coerceAtMost(dur) else it
            }
            val queue = cur.queue
            val idx = if (queue.isNotEmpty()) p.currentMediaItemIndex.coerceIn(0, queue.lastIndex) else 0
            cur.copy(
                currentIndex = idx,
                positionMs = pos,
                durationMs = dur,
                isPlaying = p.isPlaying,
                isReady = cur.isReady || p.playbackState == Player.STATE_READY || p.playbackState == Player.STATE_ENDED,
            )
        }
    }

    fun stopAndClear() {
        loadTrackJob?.cancel()
        metaTrackJob?.cancel()
        queueMetaJob?.cancel()
        sleepTimerJob?.cancel()
        loadTrackJob = null
        metaTrackJob = null
        queueMetaJob = null
        sleepTimerJob = null
        pendingQueueRequest = null

        runCatching {
            mediaController?.let { controller ->
                controller.removeListener(playerListener)
                controller.stop()
                controller.clearMediaItems()
            }
        }
        mediaController = null
        controllerFuture?.let { future ->
            runCatching { MediaController.releaseFuture(future) }
        }
        controllerFuture = null

        runCatching {
            fallbackPlayer?.let { local ->
                local.removeListener(playerListener)
                local.stop()
                local.release()
            }
        }
        fallbackPlayer = null

        appContextRef?.let { ctx ->
            runCatching { ctx.stopService(Intent(ctx, LilyAudioPlaybackService::class.java)) }
        }
        _state.value = GlobalAudioState()
    }

    private fun normalizeQueue(target: File, rawQueue: List<File>): List<File> {
        val valid = rawQueue.distinctBy { it.absolutePath }
        return if (valid.any { it.absolutePath == target.absolutePath }) valid else listOf(target)
    }

    private data class AudioTrackMeta(
        val title: String?,
        val artist: String?,
        val album: String?,
        val durationMs: Long,
        val qualitySpec: String,
        val artworkBitmap: ImageBitmap?,
        val notificationArtworkJpeg: ByteArray?,
        val tintArgb: Int?,
    )

    private fun readAudioMeta(file: File): AudioTrackMeta? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() }
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val bitrateKbps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toLongOrNull()?.let { (it / 1000L).toInt() }
            val sampleRateHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
            } else {
                null
            }

            val extLabel = file.extension.uppercase(Locale.ROOT).ifBlank { "AUDIO" }
            val specParts = buildList {
                add(extLabel)
                if (bitrateKbps != null && bitrateKbps > 0) add("${bitrateKbps} kbps")
                if (sampleRateHz != null && sampleRateHz > 0) {
                    val khz = sampleRateHz / 1000.0
                    val khzLabel = if (khz % 1.0 == 0.0) {
                        "${khz.toInt()} kHz"
                    } else {
                        String.format(Locale.US, "%.1f kHz", khz)
                    }
                    add(khzLabel)
                }
            }
            val qualitySpec = specParts.joinToString(" · ")

            var artworkBitmap: ImageBitmap? = null
            var jpegBytes: ByteArray? = null
            var tintArgb: Int? = null
            val rawArt = retriever.embeddedPicture
            if (rawArt != null && rawArt.isNotEmpty()) {
                val decoded = decodeSampledArtwork(rawArt, maxPx = 384)
                if (decoded != null) {
                    artworkBitmap = decoded.asImageBitmap()
                    tintArgb = extractAverageTint(decoded)
                    val baos = ByteArrayOutputStream()
                    decoded.compress(Bitmap.CompressFormat.JPEG, 80, baos)
                    val compressed = baos.toByteArray()
                    if (compressed.size <= 64 * 1024) {
                        jpegBytes = compressed
                    }
                }
            }

            AudioTrackMeta(
                title = title,
                artist = artist,
                album = album,
                durationMs = dur,
                qualitySpec = qualitySpec,
                artworkBitmap = artworkBitmap,
                notificationArtworkJpeg = jpegBytes,
                tintArgb = tintArgb,
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeSampledArtwork(raw: ByteArray, maxPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxPx * 2 || bounds.outHeight / sample > maxPx * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(raw, 0, raw.size, opts)
    }

    private fun extractAverageTint(bmp: Bitmap): Int? {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return null
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0
        val stepX = (w / 6).coerceAtLeast(1)
        val stepY = (h / 6).coerceAtLeast(1)
        var y = stepY / 2
        while (y < h) {
            var x = stepX / 2
            while (x < w) {
                val px = bmp.getPixel(x, y)
                rSum += (px shr 16) and 0xFF
                gSum += (px shr 8) and 0xFF
                bSum += px and 0xFF
                count++
                x += stepX
            }
            y += stepY
        }
        if (count == 0) return null
        val r = (rSum / count).toInt().coerceIn(0, 255)
        val g = (gSum / count).toInt().coerceIn(0, 255)
        val b = (bSum / count).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}

@Composable
fun PersistentMiniAudioBar(
    state: GlobalAudioState,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit = { GlobalAudioPlayer.skipToNext() },
    onSkipPrevious: () -> Unit = { GlobalAudioPlayer.skipToPrevious() },
    onOpenFull: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val file = state.file ?: return
    val scope = rememberCoroutineScope()
    val swipeOffsetX = remember { Animatable(0f) }
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val hasQueue = state.queue.size > 1

    Surface(
        onClick = onOpenFull,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.36f),
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
                ),
            ),
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .offset { IntOffset(swipeOffsetX.value.roundToInt(), 0) }
            .pointerInput(hasQueue) {
                if (!hasQueue) return@pointerInput
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            val clamped = (swipeOffsetX.value + dragAmount).coerceIn(-140f, 140f)
                            swipeOffsetX.snapTo(clamped)
                        }
                    },
                    onDragEnd = {
                        val offset = swipeOffsetX.value
                        if (offset < -64f) {
                            onSkipNext()
                        } else if (offset > 64f) {
                            onSkipPrevious()
                        }
                        scope.launch { swipeOffsetX.animateTo(0f) }
                    },
                    onDragCancel = {
                        scope.launch { swipeOffsetX.animateTo(0f) }
                    },
                )
            },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = if (state.artworkBitmap != null) RoundedCornerShape(10.dp) else CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(38.dp),
                ) {
                    val art = state.artworkBitmap
                    if (art != null) {
                        Image(
                            bitmap = art,
                            contentDescription = state.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.title.ifBlank { file.name },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val timeLabel = if (state.durationMs > 0L) {
                        "${formatMiniTime(state.positionMs)} / ${formatMiniTime(state.durationMs)}"
                    } else {
                        "Playing"
                    }
                    val queueHint = if (hasQueue) " · ${state.currentIndex + 1}/${state.queue.size}" else ""
                    val metaLine = buildString {
                        if (state.artist.isNotBlank()) append("${state.artist} · ")
                        append(timeLabel)
                        append(queueHint)
                    }
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause audio" else "Play audio",
                    )
                }
                if (hasQueue) {
                    IconButton(onClick = onSkipNext, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next track",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Stop mini player",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

private fun formatMiniTime(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    val m = sec / 60L
    val s = sec % 60L
    return String.format(Locale.US, "%d:%02d", m, s)
}
