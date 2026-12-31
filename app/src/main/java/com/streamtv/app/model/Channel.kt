package com.streamtv.app.model

data class Channel(
    val id: String,
    val name: String,
    val url: String,
    val logo: String? = null,
    val group: String = "Outros",
    val tvgId: String? = null,
    val sourceName: String = "",
    val sourceNames: Set<String> = if (sourceName.isBlank()) emptySet() else setOf(sourceName),
    val alternativeUrls: List<String> = emptyList()
) {
    val sourceCount: Int get() = sourceNames.size
}
