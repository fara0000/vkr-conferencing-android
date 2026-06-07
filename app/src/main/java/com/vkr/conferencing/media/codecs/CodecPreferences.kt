package com.vkr.conferencing.media.codecs

enum class AudioCodec { OPUS, G722 }
enum class VideoCodec { H264, VP8, VP9, AV1 }

data class CodecPreferences(val audio: AudioCodec, val video: VideoCodec) {
    companion object {
        /** §1.9 — Opus + H.264. */
        val DEFAULT = CodecPreferences(AudioCodec.OPUS, VideoCodec.H264)
    }
}
