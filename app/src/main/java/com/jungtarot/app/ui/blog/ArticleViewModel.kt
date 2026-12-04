package com.jungtarot.app.ui.blog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jungtarot.app.domain.Article
import com.jungtarot.app.domain.BlogApiService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ArticleUiState(
    val isLoading: Boolean = true,
    val article: Article? = null,
    val error: String? = null
)

class ArticleViewModel(
    private val slug: String,
    private val tokenProvider: suspend () -> String? = { null },
    private val service: BlogApiService = BlogApiService()
) : ViewModel() {

    private val _state = MutableStateFlow(ArticleUiState())
    val state: StateFlow<ArticleUiState> = _state

    init {
        load()
    }

    fun load() {
        if (slug.isBlank()) {
            _state.value = ArticleUiState(isLoading = false, error = "No se encontró el artículo.")
            return
        }
        _state.value = _state.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            val token = tokenProvider()
            _state.value = service.fetchArticle(slug, token).fold(
                onSuccess = { ArticleUiState(isLoading = false, article = it) },
                onFailure = {
                    ArticleUiState(
                        isLoading = false,
                        error = "No se pudo cargar el artículo. Revisa tu conexión e inténtalo de nuevo."
                    )
                }
            )
        }
    }
}
