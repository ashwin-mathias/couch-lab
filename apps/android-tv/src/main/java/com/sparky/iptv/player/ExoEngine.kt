package com.sparky.iptv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.sparky.iptv.data.AppLog
import com.sparky.iptv.data.USER_AGENT
import com.sparky.iptv.ui.components.elapsedMs
import okhttp3.Call
import okhttp3.Connection
import okhttp3.EventListener
import okhttp3.Response
import java.util.concurrent.TimeUnit

/**
 * ExoPlayer behind the shared [PlayerEngine] (3.1; the settings are those of 2.9's PlayerHolder):
 * OkHttp over the app's shared connection pool, playback after 0.5 s of video, 2 s after a stall.
 */
@OptIn(UnstableApi::class)
class ExoEngine(ctx: Context) : PlayerEngine {
    val exo: ExoPlayer
    private val adapters = HashMap<PlayerListener, Player.Listener>()

    // ---------- start timings (3.1.1) ----------
    @Volatile private var openGen = 0
    @Volatile private var openedAt = 0L
    @Volatile private var connectedAt = 0L
    @Volatile private var firstByteAt = 0L

    init {
        val client = com.sparky.iptv.data.Http.base.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .eventListenerFactory { StartListener(openGen) }
            .build()
        val http = OkHttpDataSource.Factory(client).setUserAgent(USER_AGENT)
        val load = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
                DefaultLoadControl.DEFAULT_MAX_BUFFER_MS,
                PlayerHolder.START_BUFFER_MS,
                2_000,
            )
            .build()
        exo = ExoPlayer.Builder(ctx.applicationContext, Renderers(ctx.applicationContext, audioOutput == "decode"))
            .setMediaSourceFactory(DefaultMediaSourceFactory(http))
            .setLoadControl(load)
            .build()
        exo.addAnalyticsListener(AudioWatch())
    }

    // ---------- audio (3.2) ----------
    /**
     * The platform's renderers, plus the FFmpeg audio decoder when the app was built with it
     * (EXTENSION_RENDERER_MODE_ON: used only for formats the device can neither pass through nor decode,
     * such as DTS on the Google TV dongle). The audio sink adds the audio delay and, for "Always decode",
     * says no to every surround bitstream so the renderer decodes it.
     */
    private class Renderers(ctx: Context, private val decodeOnly: Boolean) : DefaultRenderersFactory(ctx) {
        init { setExtensionRendererMode(EXTENSION_RENDERER_MODE_ON) }
        override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink? {
            val base = super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams) ?: return null
            return DelaySink(base, decodeOnly)
        }
    }

    private class DelaySink(sink: AudioSink, private val decodeOnly: Boolean) : ForwardingAudioSink(sink) {
        private fun blocked(f: Format) = decodeOnly && TrackHelper.isSurroundBitstream(f.sampleMimeType)
        override fun supportsFormat(format: Format): Boolean = !blocked(format) && super.supportsFormat(format)
        override fun getFormatSupport(format: Format): Int =
            if (blocked(format)) AudioSink.SINK_FORMAT_UNSUPPORTED else super.getFormatSupport(format)
        /** Video follows this clock: reporting it later than real moves the picture earlier, so the sound plays later. */
        override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
            val p = super.getCurrentPositionUs(sourceEnded)
            if (p == AudioSink.CURRENT_POSITION_NOT_SET) return p
            return (p + audioDelayMs * 1000L).coerceAtLeast(0L)
        }
    }

    /** Notes which audio format plays and whether it's passed through or decoded, and logs each change. */
    private inner class AudioWatch : AnalyticsListener {
        private var mime: String? = null
        private var channels = 0
        private var decoder: String? = null
        override fun onAudioInputFormatChanged(eventTime: AnalyticsListener.EventTime, format: Format, decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?) {
            mime = format.sampleMimeType
            channels = format.channelCount
            report()
        }
        override fun onAudioDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long) {
            decoder = decoderName
            report()
        }
        private fun report() {
            val m = mime ?: return
            val d = decoder ?: return
            val mode = modeOf(d)
            val line = listOfNotNull(TrackHelper.audioFormat(m) ?: m.removePrefix("audio/"), chLabel(channels)).joinToString(" ") + " · " + mode
            currentAudio = line
            currentMode = if (mode.startsWith("passthrough")) "passthrough" else "decoded"
            if (line != lastLogged) { lastLogged = line; AppLog.i("Audio: $line") }
        }
    }


    override var playWhenReady: Boolean
        get() = exo.playWhenReady
        set(v) { exo.playWhenReady = v }
    override val isPlaying get() = exo.isPlaying
    override val playbackState get() = exo.playbackState
    override val currentPosition get() = exo.currentPosition
    override val duration get() = exo.duration.takeIf { it > 0 } ?: 0L
    override val isCurrentMediaItemSeekable get() = exo.isCurrentMediaItemSeekable
    override fun seekTo(ms: Long) = exo.seekTo(ms)

    override fun addListener(l: PlayerListener) {
        val a = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) = l.onPlayerError(toError(error))
            override fun onPlaybackStateChanged(playbackState: Int) = l.onPlaybackStateChanged(playbackState)
            override fun onRenderedFirstFrame() = l.onRenderedFirstFrame()
            override fun onTracksChanged(tracks: Tracks) = l.onTracksChanged()
            override fun onIsPlayingChanged(isPlaying: Boolean) = l.onIsPlayingChanged(isPlaying)
        }
        adapters[l] = a
        exo.addListener(a)
    }

    override fun removeListener(l: PlayerListener) {
        adapters.remove(l)?.let { exo.removeListener(it) }
    }

    /** Notes the first connection and first response of the stream opened as [gen]. */
    private inner class StartListener(private val gen: Int) : EventListener() {
        override fun connectionAcquired(call: Call, connection: Connection) {
            if (gen == openGen && connectedAt == 0L) connectedAt = elapsedMs()
        }
        override fun responseHeadersEnd(call: Call, response: Response) {
            if (gen == openGen && firstByteAt == 0L) firstByteAt = elapsedMs()
        }
    }

    override fun startTimings(): StartTimings? =
        if (openedAt == 0L) null else StartTimings(openedAt, connectedAt, firstByteAt)

    override fun setMedia(url: String, startMs: Long) {
        openGen++
        connectedAt = 0L
        firstByteAt = 0L
        openedAt = elapsedMs()
        val builder = MediaItem.Builder().setUri(url)
        if (url.substringBefore('?').lowercase().endsWith(".m3u8")) builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        val item = builder.build()
        if (startMs > 0) exo.setMediaItem(item, startMs) else exo.setMediaItem(item)
        exo.prepare()
    }

    override fun stop() {
        exo.stop()
        exo.clearMediaItems()
    }

    override fun release() = exo.release()

    // ---------- tracks ----------
    private class Ref(val group: Tracks.Group, val index: Int)

    override fun tracks(type: Int): List<TrackOption> {
        val out = ArrayList<TrackOption>()
        for (g in exo.currentTracks.groups) {
            if (g.type != type) continue
            for (i in 0 until g.length) {
                if (!g.isTrackSupported(i)) continue
                val f = g.getTrackFormat(i)
                out.add(TrackOption(label(f, type, out.size), f.language, g.isTrackSelected(i), Ref(g, i)))
            }
        }
        return out
    }

    override fun select(type: Int, option: TrackOption) {
        val r = option.ref as? Ref ?: return
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(type, false)
            .setOverrideForType(TrackSelectionOverride(r.group.mediaTrackGroup, r.index))
            .build()
    }

    override fun subtitlesOff() {
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    override fun subtitlesShowing(): Boolean =
        !exo.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) &&
            tracks(C.TRACK_TYPE_TEXT).any { it.selected }

    override fun resetTracks() {
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .clearOverrides()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    private fun label(f: Format, type: Int, n: Int) = TrackHelper.label(
        f.language, f.label, f.channelCount, (f.roleFlags and C.ROLE_FLAG_CAPTION) != 0, type, n,
        format = if (type == C.TRACK_TYPE_AUDIO) TrackHelper.audioFormat(f.sampleMimeType) else null,
        mode = if (type == C.TRACK_TYPE_AUDIO && currentAudio != null && f.sampleMimeType != null &&
            TrackHelper.audioFormat(f.sampleMimeType)?.let { currentAudio!!.startsWith(it) } == true) currentMode else null,
    )

    companion object {
        /** Settings → Audio output, read when a player is made ("auto" or "decode"). */
        @Volatile var audioOutput = "auto"
        /** Settings → Audio delay in ms; read on every clock tick, so changes apply at once. */
        @Volatile var audioDelayMs = 0
        /** "Dolby Digital Plus 5.1 · passthrough" for the audio playing now (Diagnostics). */
        @Volatile var currentAudio: String? = null
        @Volatile var currentMode: String? = null
        @Volatile private var lastLogged: String? = null

        fun chLabel(n: Int) = when { n >= 8 -> "7.1"; n >= 6 -> "5.1"; n == 2 -> "stereo"; n == 1 -> "mono"; else -> null }

        /** "passthrough", "decoded (FFmpeg)" or "decoded" from the decoder's name. */
        fun modeOf(decoder: String): String = when {
            decoder.contains("raw", ignoreCase = true) -> "passthrough"
            decoder.contains("ffmpeg", ignoreCase = true) -> "decoded (FFmpeg)"
            else -> "decoded"
        }

        /** True when the app includes the FFmpeg audio decoder and its native library loads. */
        fun ffmpegAvailable(): Boolean = runCatching {
            Class.forName("androidx.media3.decoder.ffmpeg.FfmpegLibrary").getMethod("isAvailable").invoke(null) as Boolean
        }.getOrDefault(false)

        /** The HTTP status the provider returned, if the error came from one. */
        fun httpCode(e: Throwable?): Int? {
            var t: Throwable? = e
            var depth = 0
            while (t != null && depth < 8) {
                if (t is HttpDataSource.InvalidResponseCodeException) return t.responseCode
                t = t.cause
                depth++
            }
            return null
        }

        fun toError(e: PlaybackException): PError {
            val code = httpCode(e)
            val host = com.sparky.iptv.data.NetErrors.unknownHost(e)
            val kind = when {
                code != null -> PError.Kind.HTTP
                host != null -> PError.Kind.NO_SERVER
                e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> PError.Kind.BEHIND_LIVE
                e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> PError.Kind.TIMEOUT
                e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> PError.Kind.CONNECTION
                e.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                    e.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> PError.Kind.DAMAGED
                else -> PError.Kind.OTHER
            }
            return PError(code, e.errorCodeName, kind, host)
        }
    }
}
