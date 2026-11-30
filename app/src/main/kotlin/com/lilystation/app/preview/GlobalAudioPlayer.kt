package com.lilystation.app.preview

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.lilystation.app.util.LilyDiagnostics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Immutable
data class GlobalAudioState(
    val file: File? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val isPlaying: Boolean = false,
    val isReady: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMsg: String? = null,
)

/**
 * App-scoped persistent audio player powered by Media3 [ExoPlayer] (single source of truth)
 * so audio continues smoothly across mini bar, full player, tabs, or gallery views without desync.
 */
object GlobalAudioPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(GlobalAudioState())
    val state: StateFlow<GlobalAudioState> = _state.asStateFlow()

    private var player: ExoPlayer? = null

    /**
     * Attaches to an already-loaded track if [file] matches, preserving live playback & position;
     * otherwise loads and starts [file].
     */
    fun attachOrPlay(context: Context, file: File) {
        if (!file.isFile) return
        val current = _state.value.file
        if (current?.absolutePath == file.absolutePath && player != null && _state.value.errorMsg == null) {
            refreshProgress()
            return
        }
        play(context, file)
    }

    fun play(context: Context, file: File) {
        if (!file.isFile) return
        val appCtx = context.applicationContext
        val p = ensurePlayer(appCtx)
        val resolvedUri = ThumbnailCache.uriForPath(file.absolutePath) ?: Uri.fromFile(file)
        LilyDiagnostics.log("Audio", "Play ${file.name}")
        _state.update {
            GlobalAudioState(
                file = file,
                title = file.nameWithoutExtension,
                artist = "",
                album = "",
                isPlaying = true,
                isReady = false,
                positionMs = 0L,
                durationMs = 0L,
                errorMsg = null,
            )
        }
        p.setMediaItem(MediaItem.fromUri(resolvedUri))
        p.prepare()
        p.playWhenReady = true

        scope.launch {
            val meta = withContext(Dispatchers.IO) { readAudioMeta(file) }
            if (_state.value.file?.absolutePath == file.absolutePath && meta != null) {
                _state.update { cur ->
                    cur.copy(
                        title = meta.title ?: cur.title,
                        artist = meta.artist.orEmpty(),
                        album = meta.album.orEmpty(),
                        durationMs = if (cur.durationMs > 0L) cur.durationMs else meta.durationMs,
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        val p = player ?: return
        if (p.isPlaying) {
            p.pause()
        } else {
            if (p.playbackState == Player.STATE_ENDED) p.seekTo(0L)
            p.play()
        }
        refreshProgress()
    }

    fun pause() {
        val p = player ?: return
        if (p.isPlaying) {
            p.pause()
            refreshProgress()
        }
    }

    fun seekDelta(deltaMs: Long) {
        val p = player ?: return
        val cur = p.currentPosition.coerceAtLeast(0L)
        seekTo(cur + deltaMs)
    }

    fun seekTo(positionMs: Long) {
        val p = player ?: return
        val maxDur = p.duration.coerceAtLeast(_state.value.durationMs).coerceAtLeast(0L)
        val clamped = positionMs.coerceIn(0L, maxDur.coerceAtLeast(0L))
        p.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun refreshProgress() {
        val p = player ?: return
        if (_state.value.file == null) return
        _state.update { cur ->
            val dur = p.duration.coerceAtLeast(cur.durationMs)
            val pos = p.currentPosition.coerceAtLeast(0L).let {
                if (dur > 0L) it.coerceAtMost(dur) else it
            }
            cur.copy(
                positionMs = pos,
                durationMs = dur,
                isPlaying = p.isPlaying,
                isReady = cur.isReady || p.playbackState == Player.STATE_READY || p.playbackState == Player.STATE_ENDED,
            )
        }
    }

    fun stopAndClear() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        _state.value = GlobalAudioState()
    }

    private fun ensurePlayer(appContext: Context): ExoPlayer {
        player?.let { return it }
        return ExoPlayer.Builder(appContext)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.update { it.copy(isPlaying = isPlaying) }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            _state.update {
                                it.copy(
                                    isReady = true,
                                    durationMs = duration.coerceAtLeast(it.durationMs),
                                    errorMsg = null,
                                )
                            }
                        } else if (playbackState == Player.STATE_ENDED) {
                            _state.update {
                                it.copy(
                                    isReady = true,
                                    isPlaying = false,
                                    positionMs = duration.coerceAtLeast(it.durationMs),
                                )
                            }
                        }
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
                })
                player = this
            }
    }

    private data class AudioTrackMeta(
        val title: String?,
        val artist: String?,
        val album: String?,
        val durationMs: Long,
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
            AudioTrackMeta(title = title, artist = artist, album = album, durationMs = dur)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}

@Composable
fun PersistentMiniAudioBar(
    state: GlobalAudioState,
    onTogglePlayPause: () -> Unit,
    onOpenFull: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val file = state.file ?: return
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        onClick = onOpenFull,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.86f),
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
            .padding(horizontal = 14.dp),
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
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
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
                        "Playing in background"
                    }
                    val metaLine = if (state.artist.isNotBlank()) "${state.artist} · $timeLabel" else timeLabel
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
