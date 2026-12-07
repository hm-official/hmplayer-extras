package com.hm.hmplayer

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory

/**
 * HMPlayer ইঞ্জিন = ExoPlayer (Media3) + FFmpeg ফলব্যাক।
 *
 * কাজের নিয়ম:
 * 1. কন্টেইনার পার্স করে ExoPlayer-এর নিজস্ব Extractor (MP4, MKV, AVI, TS...)
 * 2. ডিকোড: আগে MediaCodec (হার্ডওয়্যার); ফোন না পারলে FFmpeg (সফটওয়্যার)
 *    যেমন AC3/DTS/APE/ALAC অডিও, WMV/MPEG-4 Part 2 ভিডিও
 */
@OptIn(UnstableApi::class)
class HMPlayer private constructor(
    val player: ExoPlayer,
    private val trackSelector: DefaultTrackSelector,
) {

    data class TrackInfo(val groupIndex: Int, val label: String, val selected: Boolean)

    var onError: ((PlaybackException) -> Unit)? = null
    var onEnded: (() -> Unit)? = null

    /** extras মডিউল এটা সেট করে; null ফেরত দিলে সাধারণ ExoPlayer পথ চলে */
    var sourceResolver: ((String) -> androidx.media3.exoplayer.source.MediaSource?)? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) { onError?.invoke(error) }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) onEnded?.invoke()
            }
        })
    }

    // ---- প্লেব্যাক ----
    fun play(uri: String, startPositionMs: Long = 0L) {
        val custom = sourceResolver?.invoke(uri)
        if (custom != null) {
            player.setMediaSource(custom, startPositionMs)
        } else {
            player.setMediaItem(MediaItem.fromUri(Uri.parse(uri)), startPositionMs)
        }
        player.prepare()
        player.play()
    }

    fun playList(uris: List<String>, startIndex: Int = 0) {
        player.setMediaItems(uris.map { MediaItem.fromUri(it) }, startIndex, 0L)
        player.prepare()
        player.play()
    }

    fun pause() = player.pause()
    fun resume() = player.play()
    fun seekTo(ms: Long) = player.seekTo(ms)
    fun seekBy(deltaMs: Long) = player.seekTo((player.currentPosition + deltaMs).coerceAtLeast(0))
    fun setSpeed(speed: Float) = player.setPlaybackSpeed(speed)
    fun setVolume(v: Float) { player.volume = v.coerceIn(0f, 1f) }
    val isPlaying get() = player.isPlaying
    val position get() = player.currentPosition
    val duration get() = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L

    // ---- অডিও / সাবটাইটেল ট্র্যাক ----
    fun audioTracks() = tracksOf(C.TRACK_TYPE_AUDIO)
    fun subtitleTracks() = tracksOf(C.TRACK_TYPE_TEXT)

    fun selectAudio(groupIndex: Int) = select(C.TRACK_TYPE_AUDIO, groupIndex)
    fun selectSubtitle(groupIndex: Int) = select(C.TRACK_TYPE_TEXT, groupIndex)

    fun disableSubtitles() {
        trackSelector.parameters = trackSelector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
    }

    private fun tracksOf(type: Int): List<TrackInfo> =
        player.currentTracks.groups
            .withIndex()
            .filter { it.value.type == type }
            .map { (i, g) ->
                val f = g.mediaTrackGroup.getFormat(0)
                val name = listOfNotNull(f.label, f.language, f.sampleMimeType).firstOrNull() ?: "Track ${i + 1}"
                TrackInfo(i, name, g.isSelected)
            }

    private fun select(type: Int, groupIndex: Int) {
        val group: Tracks.Group = player.currentTracks.groups.getOrNull(groupIndex) ?: return
        trackSelector.parameters = trackSelector.buildUponParameters()
            .setTrackTypeDisabled(type, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .build()
    }

    fun release() = player.release()

    companion object {
        fun create(context: Context, config: HMPlayerConfig = HMPlayerConfig()): HMPlayer {
            val app = context.applicationContext

            // ExoPlayer-এ নেই এমন ফরম্যাট FFmpeg থেকে আসে
            val renderers = NextRenderersFactory(app).apply {
                setExtensionRendererMode(
                    when {
                        !config.enableFfmpeg -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
                        config.hardwareFirst -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON      // MediaCodec আগে, FFmpeg ফলব্যাক
                        else -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER                  // FFmpeg আগে
                    }
                )
                setEnableDecoderFallback(true) // ডিকোডার ফেইল করলে পরেরটা চেষ্টা
            }

            val extractors = DefaultExtractorsFactory().apply {
                setConstantBitrateSeekingEnabled(config.constantBitrateSeeking)
            }

            val trackSelector = DefaultTrackSelector(app).apply {
                val b = buildUponParameters()
                config.preferredAudioLanguage?.let { b.setPreferredAudioLanguage(it) }
                config.preferredSubtitleLanguage?.let { b.setPreferredTextLanguage(it) }
                parameters = b.build()
            }

            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(config.minBufferMs, config.maxBufferMs, 1_500, 3_000)
                .build()

            val exo = ExoPlayer.Builder(app, renderers)
                .setMediaSourceFactory(DefaultMediaSourceFactory(app, extractors))
                .setTrackSelector(trackSelector)
                .setLoadControl(loadControl)
                .build()

            return HMPlayer(exo, trackSelector)
        }
    }
}
