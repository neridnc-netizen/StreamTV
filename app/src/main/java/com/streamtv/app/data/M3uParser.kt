package com.streamtv.app.data

import com.streamtv.app.model.Channel
import java.security.MessageDigest
import java.text.Normalizer

object M3uParser {
    fun parse(text: String, sourceName: String = ""): List<Channel> {
        val result = mutableListOf<Channel>()
        var name: String? = null
        var logo: String? = null
        var group = "Outros"
        var tvgId: String? = null
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                name = line.substringAfter(',').trim().ifBlank { "Canal sem nome" }
                logo = attr(line, "tvg-logo")
                group = attr(line, "group-title") ?: "Outros"
                tvgId = attr(line, "tvg-id")
            } else if (line.isNotEmpty() && !line.startsWith("#") && name != null) {
                val channelName = name!!
                val identity = tvgId?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: normalize(channelName)
                result += Channel(id = sha256(identity), name = channelName, url = line, logo = logo,
                    group = group, tvgId = tvgId, sourceName = sourceName,
                    sourceNames = if (sourceName.isBlank()) emptySet() else setOf(sourceName))
                name = null; logo = null; group = "Outros"; tvgId = null
            }
        }
        return result
    }
    private fun attr(line: String, key: String): String? {
        val regex = Regex("(?:^|\\s)${Regex.escape(key)}=\\\"([^\\\"]*)\\\"", RegexOption.IGNORE_CASE)
        return regex.find(line)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }
    private fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").lowercase()
        .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), "")
        .replace(Regex("[^a-z0-9]+"), " ").trim()
    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}
