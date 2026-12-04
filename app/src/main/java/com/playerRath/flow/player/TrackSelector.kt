package com.playerRath.flow.player

import `is`.xyz.mpv.MPVLib
import kotlinx.coroutines.delay

/**
 * Multi-pass smart audio and subtitle track selector (adapted from REX-Player TrackSelector.kt).
 */
class TrackSelector {
    data class TrackChoice(
        val title: String = "",
        val lang: String = "",
        val isOff: Boolean = false,
    )

    private data class InternalTrack(
        val id: Int,
        val type: String,
        val lang: String,
        val title: String,
        val isDefault: Boolean,
        val forced: Boolean,
        val hearing: Boolean,
        val external: Boolean,
        val image: Boolean,
    )

    companion object {
        var rememberedAudioChoice: TrackChoice? = null
            private set
        var rememberedSubtitleChoice: TrackChoice? = null
            private set

        fun rememberAudioTrack(title: String?, lang: String?) {
            rememberedAudioChoice = TrackChoice(
                title = (title ?: "").lowercase().trim(),
                lang = (lang ?: "").lowercase().trim(),
                isOff = false,
            )
        }

        fun rememberSubtitleTrack(title: String?, lang: String?, isOff: Boolean) {
            rememberedSubtitleChoice = TrackChoice(
                title = (title ?: "").lowercase().trim(),
                lang = (lang ?: "").lowercase().trim(),
                isOff = isOff,
            )
        }
    }

    suspend fun onFileLoaded() {
        var attempts = 0
        while (attempts < 15) {
            val count = runCatching { MPVLib.getPropertyInt("track-list/count") ?: 0 }.getOrDefault(0)
            if (count > 0) break
            delay(40)
            attempts++
        }
        val trackCount = runCatching { MPVLib.getPropertyInt("track-list/count") ?: 0 }.getOrDefault(0)
        if (trackCount <= 0) return

        val tracks = readTracks(trackCount)
        val hasVideo = tracks.any { it.type == "video" && !it.image }
        if (!hasVideo) return

        selectAudio(tracks.filter { it.type == "audio" })
        selectSubtitle(tracks.filter { it.type == "sub" })
    }

    private fun readTracks(count: Int): List<InternalTrack> {
        val list = mutableListOf<InternalTrack>()
        for (i in 0 until count) {
            val id = runCatching { MPVLib.getPropertyInt("track-list/$i/id") }.getOrNull() ?: continue
            val type = runCatching { MPVLib.getPropertyString("track-list/$i/type") }.getOrNull() ?: continue
            list.add(
                InternalTrack(
                    id = id,
                    type = type,
                    lang = runCatching { MPVLib.getPropertyString("track-list/$i/lang") }.getOrNull().orEmpty().lowercase(),
                    title = runCatching { MPVLib.getPropertyString("track-list/$i/title") }.getOrNull().orEmpty().lowercase(),
                    isDefault = runCatching { MPVLib.getPropertyBoolean("track-list/$i/default") }.getOrNull() ?: false,
                    forced = runCatching { MPVLib.getPropertyBoolean("track-list/$i/forced") }.getOrNull() ?: false,
                    hearing = runCatching { MPVLib.getPropertyBoolean("track-list/$i/hearing-impaired") }.getOrNull() ?: false,
                    external = runCatching { MPVLib.getPropertyBoolean("track-list/$i/external") }.getOrNull() ?: false,
                    image = (runCatching { MPVLib.getPropertyBoolean("track-list/$i/image") }.getOrNull() ?: false) ||
                        (runCatching { MPVLib.getPropertyBoolean("track-list/$i/albumart") }.getOrNull() ?: false),
                ),
            )
        }
        return list
    }

    private fun selectAudio(audioTracks: List<InternalTrack>) {
        if (audioTracks.isEmpty()) return
        rememberedAudioChoice?.let { choice ->
            findMatching(audioTracks, choice)?.let {
                runCatching { MPVLib.setPropertyInt("aid", it.id) }
                return
            }
        }
        val ignored = listOf("commentary", "description", "adh")
        val preferred = audioTracks.firstOrNull { track ->
            track.isDefault && ignored.none { track.title.contains(it) }
        } ?: audioTracks.firstOrNull { track ->
            ignored.none { track.title.contains(it) }
        } ?: audioTracks.first()
        runCatching { MPVLib.setPropertyInt("aid", preferred.id) }
    }

    private fun selectSubtitle(subTracks: List<InternalTrack>) {
        if (subTracks.isEmpty()) return
        val remembered = rememberedSubtitleChoice
        if (remembered != null) {
            if (remembered.isOff) {
                runCatching { MPVLib.setPropertyString("sid", "no") }
                return
            }
            findMatching(subTracks, remembered)?.let {
                runCatching { MPVLib.setPropertyInt("sid", it.id) }
                return
            }
        }
        val external = subTracks.firstOrNull { it.external }
        if (external != null) {
            runCatching { MPVLib.setPropertyInt("sid", external.id) }
            return
        }
        val cleanDefault = subTracks.firstOrNull { it.isDefault && !it.forced }
            ?: subTracks.firstOrNull { !it.forced && !it.hearing }
        if (cleanDefault != null) {
            runCatching { MPVLib.setPropertyInt("sid", cleanDefault.id) }
        }
    }

    private fun findMatching(tracks: List<InternalTrack>, choice: TrackChoice): InternalTrack? {
        if (choice.isOff) return null
        if (choice.title.isNotEmpty() && choice.lang.isNotEmpty()) {
            tracks.firstOrNull {
                it.title == choice.title && (it.lang == choice.lang || it.lang.startsWith(choice.lang))
            }?.let { return it }
        }
        if (choice.title.isNotEmpty()) {
            tracks.firstOrNull { it.title == choice.title }?.let { return it }
        }
        if (choice.lang.isNotEmpty()) {
            tracks.firstOrNull { it.lang == choice.lang || it.lang.startsWith(choice.lang) }?.let { return it }
        }
        return null
    }
}
