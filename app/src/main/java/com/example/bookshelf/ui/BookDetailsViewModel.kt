package com.example.bookshelf.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bookshelf.data.BookRepository
import com.example.bookshelf.domain.BookDetails
import com.example.bookshelf.domain.LoadUpdate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class BookDetailsUiState(
    val details: BookDetails? = null,
    val loading: Boolean = true,
    val error: Boolean = false,
)

internal class BookDetailsViewModel(
    private val repository: BookRepository,
    private val bookId: String,
) : ViewModel() {
    private val mutableState = MutableStateFlow(BookDetailsUiState())
    val state = mutableState.asStateFlow()

    init {
        load()
    }

    fun onRetry() {
        if (!state.value.loading) load()
    }

    private fun load() {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(loading = true, error = false)
            repository.loadDetails(bookId).collect { update ->
                when (update) {
                    is LoadUpdate.Cached -> mutableState.value = BookDetailsUiState(update.data)
                    is LoadUpdate.Fresh -> mutableState.value = BookDetailsUiState(update.data, loading = false)
                    LoadUpdate.Empty -> mutableState.value = BookDetailsUiState(loading = false)
                    LoadUpdate.Failed -> showFailure()
                }
            }
        }
    }

    private fun showFailure() {
        mutableState.value = mutableState.value.copy(loading = false, error = true)
    }
}
