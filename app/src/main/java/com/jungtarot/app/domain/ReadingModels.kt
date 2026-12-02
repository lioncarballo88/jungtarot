package com.jungtarot.app.domain

import com.jungtarot.app.data.CardMetadata
import com.jungtarot.app.data.SpreadType

sealed class ReadingError(message: String) : Throwable(message) {
    class InvalidSpreadSize : ReadingError("La selección de cartas no coincide con la tirada.")
    class UnknownCard : ReadingError("Una o más cartas no están disponibles en el mazo.")
    class Backend(message: String) : ReadingError(message)
    class QuotaExhausted : ReadingError(
        "Ya usaste tu lectura gratuita. Suscríbete para seguir consultando el oráculo cuando quieras."
    )
}

data class ReadingRequest(
    val spreadType: SpreadType,
    val cardIds: List<String>,
    val accessToken: String
)

data class TarotReading(
    val response: String,
    val cardDetails: List<CardMetadata>,
    val displayNames: List<String> = cardDetails.map { it.card.name }
)
