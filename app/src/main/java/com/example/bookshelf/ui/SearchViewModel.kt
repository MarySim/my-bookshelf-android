package com.example.bookshelf.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bookshelf.data.BookRepository
import com.example.bookshelf.domain.Book
import com.google.gson.JsonParseException
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class SearchUiState(
    val query: String = "",
    val result: SearchResult = SearchResult.Idle,
)

sealed interface SearchResult {
    data object Idle : SearchResult
    data object Loading : SearchResult
    data class Loaded(val books: List<Book>) : SearchResult
    data object Failed : SearchResult
}

class SearchViewModel(private val repository: BookRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(SearchUiState())
    val state = mutableState.asStateFlow()

    fun onQueryChanged(query: String) {
        if (state.value.result != SearchResult.Loading && query != state.value.query) {
            mutableState.value = SearchUiState(query)
        }
    }

    fun onSearch() {
        val query = state.value.query.trim()
        if (query.isEmpty() || state.value.result == SearchResult.Loading) return

        mutableState.value = SearchUiState(query, SearchResult.Loading)
        viewModelScope.launch {
            val result = try {
                SearchResult.Loaded(repository.search(query))
            } catch (_: IOException) {
                SearchResult.Failed
            } catch (_: HttpException) {
                SearchResult.Failed
            } catch (_: JsonParseException) {
                SearchResult.Failed
            }
            mutableState.value = SearchUiState(query, result)
        }
    }
}
