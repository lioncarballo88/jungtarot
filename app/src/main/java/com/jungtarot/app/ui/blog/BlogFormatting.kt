package com.jungtarot.app.ui.blog

import java.text.SimpleDateFormat
import java.util.Locale

private val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
private val outputFormat = SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-ES"))

internal fun formatPublishedDate(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    return runCatching { inputFormat.parse(iso.take(19)) }
        .getOrNull()
        ?.let { outputFormat.format(it) }
}
