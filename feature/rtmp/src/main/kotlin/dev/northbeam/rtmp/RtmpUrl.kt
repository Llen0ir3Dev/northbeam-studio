package dev.northbeam.rtmp

data class RtmpEndpoint(
    val scheme: String,
    val host: String,
    val port: Int,
    val app: String,
    val streamName: String,
    val tcUrl: String,
) {
    val isTls: Boolean get() = scheme == "rtmps"
}

object RtmpUrl {
    fun parse(url: String, streamKey: String): Result<RtmpEndpoint> = runCatching {
        val trimmed = url.trim()
        val scheme = when {
            trimmed.startsWith("rtmps://") -> "rtmps"
            trimmed.startsWith("rtmp://") -> "rtmp"
            else -> throw IllegalArgumentException("URL must start with rtmp:// or rtmps://")
        }
        val rest = trimmed.removePrefix("$scheme://")
        val authorityAndPath = rest.substringBefore('?', "")
        val slash = authorityAndPath.indexOf('/')
        val authority = if (slash < 0) authorityAndPath else authorityAndPath.substring(0, slash)
        val path = if (slash < 0) "" else authorityAndPath.substring(slash + 1).trim('/')
        require(authority.isNotBlank()) { "Missing server host" }

        val host: String
        val port: Int
        if (authority.startsWith("[")) {
            val close = authority.indexOf(']')
            require(close > 1) { "Invalid IPv6 host" }
            host = authority.substring(1, close)
            port = authority.substringOr(close + 1, defaultPort(scheme))
        } else {
            val colon = authority.lastIndexOf(':')
            if (colon >= 0) {
                host = authority.substring(0, colon)
                port = authority.substring(colon + 1).toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid port")
            } else {
                host = authority
                port = defaultPort(scheme)
            }
        }
        require(host.isNotBlank()) { "Missing server host" }
        require(port in 1..65535) { "Invalid port" }

        val segments = path.split('/').filter { it.isNotEmpty() }
        val app = segments.firstOrNull() ?: throw IllegalArgumentException("Missing RTMP application name")
        val stream = segments.drop(1).joinToString("/").ifBlank { streamKey.trim() }
        require(stream.isNotEmpty()) { "Stream key is required" }
        val tcUrl = "$scheme://$host:$port/$app"
        RtmpEndpoint(scheme, host, port, app, stream, tcUrl)
    }

    private fun defaultPort(scheme: String) = if (scheme == "rtmps") 443 else 1935

    private fun String.substringOr(from: Int, fallback: Int): Int {
        if (from >= length) return fallback
        val part = substring(from).removePrefix(":")
        return part.toIntOrNull() ?: fallback
    }
}
