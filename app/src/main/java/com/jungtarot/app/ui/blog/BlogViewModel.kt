package com.jungtarot.app.ui.blog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jungtarot.app.domain.Article
import com.jungtarot.app.domain.BlogApiService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class BlogUiState(
    val isLoading: Boolean = true,
    val articles: List<Article> = emptyList(),
    val error: String? = null
)

class BlogViewModel(
    private val tokenProvider: suspend () -> String? = { null },
    private val service: BlogApiService = BlogApiService()
) : ViewModel() {

    private val _state = MutableStateFlow(BlogUiState())
    val state: StateFlow<BlogUiState> = _state

    init {
        load()
    }

    fun load() {
        _state.value = _state.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            val token = tokenProvider()
            _state.value = service.fetchArticles(token).fold(
                onSuccess = { BlogUiState(isLoading = false, articles = it) },
                onFailure = {
                    BlogUiState(
                        isLoading = false,
                        error = "No se pudo cargar el blog. Revisa tu conexión e inténtalo de nuevo."
                    )
                }
            )
        }
    }
}
