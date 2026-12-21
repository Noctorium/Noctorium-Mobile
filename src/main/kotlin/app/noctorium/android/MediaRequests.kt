package app.noctorium.android

import java.net.URI

/**
 * What a request the player makes to [host] adds to its own headers: for a YouTube song asked for [whole], a range
 * from its start. YouTube sends a request without a range at about twice the speed it plays, and one with a range at once;
 * Media3 sends none when it starts from the top. Every other service is asked exactly as it always has been.
 */
internal fun mediaRequestHeaders(host: String?, whole: Boolean = false): Map<String, String> = when {
    whole && host?.endsWith(".googlevideo.com") == true -> mapOf("Range" to "bytes=0-")
    else -> emptyMap()
}

/** The host of an address, or null for something that is not one. */
internal fun hostOf(address: String): String? = runCatching { URI(address).host }.getOrNull()
