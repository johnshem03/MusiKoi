package com.ukoi.musikoi.domain.model

data class LyricLine(
    val timestampMs: Long?,
    val text: String,
    val isSynced: Boolean = timestampMs != null
)
