package com.jungtarot.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jungtarot.app.data.SpreadType
import com.jungtarot.app.data.TarotCard
import com.jungtarot.app.data.TarotRepository
import com.jungtarot.app.domain.ReadingApiService
import com.jungtarot.app.domain.ReadingEngine
import com.jungtarot.app.domain.ReadingRequest
import com.jungtarot.app.domain.TarotReading
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed class HomeEvent {
    object ReadingReady : HomeEvent()
    data class Error(val message: String) : HomeEvent()
}

data class HomeUiState(
    val spreadType: SpreadType = SpreadType.LA_CRUZ,
    val selectedCards: List<TarotCard> = emptyList(),
    val deckOrder: List<TarotCard> = emptyList(),
    val isLoading: Boolean = false,
    val event: HomeEvent? = null
) {
    val canRunReading: Boolean = selectedCards.size == spreadType.cardCount
}

class HomeViewModel(
    private val repository: TarotRepository = TarotRepository(),
    tokenProvider: suspend () -> String? = { null }
) : ViewModel() {
    private val readingEngine = ReadingEngine(repository, ReadingApiService(tokenProvider = tokenProvider))

    private val _state = MutableStateFlow(HomeUiState(deckOrder = repository.getAllCards().shuffled()))
    val state: StateFlow<HomeUiState> = _state

    private val _currentReading = MutableStateFlow<TarotReading?>(null)
    val currentReading: StateFlow<TarotReading?> = _currentReading

    val catalog: List<TarotCard> by lazy { repository.getAllCards() }

    fun onSpreadSelected(spread: SpreadType) {
        _state.value = _state.value.copy(
            spreadType = spread,
            selectedCards = emptyList(),
            deckOrder = catalog.shuffled(),
            event = null
        )
    }

    fun onCardSelected(cardId: String) {
        val target = catalog.firstOrNull { it.id == cardId } ?: return
        val current = _state.value
        if (current.selectedCards.any { it.id == cardId }) return
        if (current.selectedCards.size >= current.spreadType.cardCount) return
        _state.value = current.copy(selectedCards = current.selectedCards + target, event = null)
    }

    fun onCardRemoved(cardId: String) {
        _state.value = _state.value.copy(
            selectedCards = _state.value.selectedCards.filterNot { it.id == cardId },
            event = null
        )
    }

    fun onRandomSelection() {
        val count = _state.value.spreadType.cardCount
        val random = catalog.shuffled().take(count)
        _state.value = _state.value.copy(selectedCards = random, event = null)
    }

    fun onShuffleDeck() {
        _state.value = _state.value.copy(deckOrder = catalog.shuffled())
    }

    fun onResetDeck() {
        _state.value = _state.value.copy(
            selectedCards = emptyList(),
            deckOrder = catalog.shuffled(),
            event = null
        )
    }

    fun onReadingConsumed() { _state.value = _state.value.copy(event = null) }

    fun runReading(accessToken: String) {
        val snapshot = _state.value
        if (!snapshot.canRunReading || snapshot.isLoading) return
        _state.value = snapshot.copy(isLoading = true, event = null)
        viewModelScope.launch {
            try {
                val result = readingEngine.run(
                    ReadingRequest(
                        spreadType = snapshot.spreadType,
                        cardIds = snapshot.selectedCards.map { it.id },
                        accessToken = accessToken
                    )
                )
                val error = result.exceptionOrNull()
                _state.value = if (error != null) {
                    snapshot.copy(isLoading = false, event = HomeEvent.Error(error.message ?: "Se produjo un error"))
                } else {
                    result.getOrThrow().let { reading ->
                        _currentReading.value = reading
                        snapshot.copy(isLoading = false, event = HomeEvent.ReadingReady)
                    }
                }
            } catch (e: Exception) {
                // Never leave isLoading stuck if something unexpected escapes the engine
                _state.value = snapshot.copy(
                    isLoading = false,
                    event = HomeEvent.Error(e.message ?: "Se produjo un error inesperado")
                )
            }
        }
    }
}
