package dev.northbeam.model

object RtmpValidation {
    fun validate(label: String, rtmpUrl: String, streamKey: String): String? {
        if (label.isBlank()) return "Destination label is required"
        val url = rtmpUrl.trim()
        if (!url.startsWith("rtmp://") && !url.startsWith("rtmps://")) {
            return "URL must start with rtmp:// or rtmps://"
        }
        if (url.length <= "rtmp://".length) return "Server URL is incomplete"
        if (streamKey.isBlank()) return "Stream key is required"
        return null
    }
}
