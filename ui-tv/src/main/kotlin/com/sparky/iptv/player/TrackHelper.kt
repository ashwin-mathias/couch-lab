package com.sparky.iptv.player

/** Lists and switches audio / subtitle tracks on the shared player (3.1: through the engine). */
object TrackHelper {
    fun options(player: PlayerEngine, type: Int): List<TrackOption> = player.tracks(type)

    fun subtitlesOn(player: PlayerEngine): Boolean = player.subtitlesShowing()

    fun select(player: PlayerEngine, type: Int, option: TrackOption) = player.select(type, option)

    fun subtitlesOff(player: PlayerEngine) = player.subtitlesOff()

    fun reset(player: PlayerEngine) = player.resetTracks()

    /**
     * Re-applies a remembered choice (by language) once the stream's tracks are known.
     * Returns true if anything was applied.
     */
    fun applyRemembered(player: PlayerEngine, audioLang: String?, textLang: String?): Boolean {
        var applied = false
        if (audioLang != null) {
            options(player, TrackType.AUDIO).firstOrNull { it.language == audioLang }?.let {
                if (!it.selected) select(player, TrackType.AUDIO, it)
                applied = true
            }
        }
        if (textLang != null && textLang != "off") {
            options(player, TrackType.TEXT).firstOrNull { it.language == textLang }?.let {
                if (!it.selected) select(player, TrackType.TEXT, it)
                applied = true
            }
        }
        return applied
    }

    /** "English · 5.1", "Spanish · CC", or "Audio 2" when nothing is known (shared by every engine). */
    /** "Dolby Digital Plus", "DTS"… for an audio MIME type; null for unknown or plain formats (3.2). */
    fun audioFormat(mime: String?, codecs: String? = null): String? = when (mime?.lowercase()) {
        "audio/ac3" -> "Dolby Digital"
        "audio/eac3" -> "Dolby Digital Plus"
        "audio/eac3-joc" -> "Dolby Digital Plus · Atmos"
        "audio/ac4" -> "Dolby AC-4"
        "audio/true-hd" -> "Dolby TrueHD"
        "audio/vnd.dts" -> "DTS"
        "audio/vnd.dts.hd", "audio/vnd.dts.hd;profile=lbr" -> "DTS-HD"
        "audio/vnd.dts.uhd;profile=p2" -> "DTS:X"
        "audio/mp4a-latm" -> "AAC"
        "audio/mpeg", "audio/mpeg-l2" -> "MPEG"
        "audio/opus" -> "Opus"
        "audio/flac" -> "FLAC"
        else -> null
    }

    /** True for formats a receiver can take as they are (passthrough), 3.2. */
    fun isSurroundBitstream(mime: String?): Boolean =
        mime?.lowercase()?.let { it.startsWith("audio/ac3") || it.startsWith("audio/eac3") || it.startsWith("audio/vnd.dts") || it == "audio/true-hd" || it == "audio/ac4" } == true

    fun label(language: String?, extra: String?, channels: Int, caption: Boolean, type: Int, n: Int, format: String? = null, mode: String? = null): String {
        val lang = language?.takeIf { it.isNotBlank() && it != "und" }?.let { code ->
            java.util.Locale.forLanguageTag(code).displayLanguage.takeIf { it.isNotBlank() && it != code } ?: code.uppercase()
        }
        val parts = mutableListOf<String>()
        if (lang != null) parts.add(lang)
        extra?.takeIf { it.isNotBlank() && !it.equals(lang, ignoreCase = true) }?.let { parts.add(it) }
        if (type == TrackType.AUDIO) {
            format?.let { parts.add(it) }
            when {
                channels >= 8 -> parts.add("7.1")
                channels >= 6 -> parts.add("5.1")
                channels == 2 -> parts.add("Stereo")
                channels == 1 -> parts.add("Mono")
            }
        }
        if (type == TrackType.TEXT && caption) parts.add("CC")
        if (type == TrackType.AUDIO && mode != null && parts.isNotEmpty()) parts.add(mode)
        return parts.joinToString(" · ").ifBlank { (if (type == TrackType.AUDIO) "Audio " else "Subtitles ") + (n + 1) }
    }
}
