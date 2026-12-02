package com.jungtarot.app.domain

import com.jungtarot.app.data.TarotRepository

class ReadingEngine(
    private val repository: TarotRepository,
    private val aiService: ReadingApiService = ReadingApiService()
) {
    suspend fun run(request: ReadingRequest): Result<TarotReading> {
        if (request.cardIds.size != request.spreadType.cardCount) {
            return Result.failure(ReadingError.InvalidSpreadSize())
        }
        val metadata = repository.getCardMetadata(request.cardIds)
        if (metadata.size != request.cardIds.size) {
            return Result.failure(ReadingError.UnknownCard())
        }
        return when (val result = aiService.generateReading(request.spreadType, request.cardIds, request.accessToken)) {
            is ReadingResult.Success -> Result.success(
                TarotReading(
                    response = result.text,
                    cardDetails = metadata,
                    displayNames = metadata.map { repository.spanishNames[it.card.id] ?: it.card.name }
                )
            )
            is ReadingResult.Failure -> Result.failure(ReadingError.Backend(result.message))
            ReadingResult.QuotaExhausted -> Result.failure(ReadingError.QuotaExhausted())
        }
    }
}
