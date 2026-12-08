package com.tivitrack.app.domain.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

object DateUtils {
    private val spanishLocale = Locale.forLanguageTag("es-MX")
    private val spanishFullFormatter = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", spanishLocale)

    fun parseIsoDate(isoDate: String?): LocalDate? {
        if (isoDate.isNullOrBlank()) return null
        return try {
            LocalDate.parse(isoDate.trim())
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun isDateInFuture(isoDate: String?): Boolean {
        val parsed = parseIsoDate(isoDate) ?: return false
        return parsed.isAfter(LocalDate.now())
    }

    fun isEpisodeAired(airDate: String?): Boolean {
        val parsed = parseIsoDate(airDate) ?: return false
        return !parsed.isAfter(LocalDate.now())
    }

    fun formatFullSpanishDate(isoDate: String?): String? {
        val parsed = parseIsoDate(isoDate) ?: return null
        return parsed.format(spanishFullFormatter)
    }

    fun extractYear(isoDate: String?): String? =
        isoDate?.takeIf { it.length >= 4 }?.substring(0, 4)
}
