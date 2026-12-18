package com.example.bookshelf.ui

import android.database.sqlite.SQLiteException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bookshelf.data.BookRepository
import com.example.bookshelf.domain.Book
import com.example.bookshelf.domain.SearchCriteria
import com.google.gson.JsonParseException
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class SearchUiState(
    val criteria: SearchCriteria = SearchCriteria(),
    val shownCriteria: SearchCriteria? = null,
    val books: List<Book> = emptyList(),
    val loading: Boolean = true,
    val error: Boolean = false,
)

class SearchViewModel(private val repository: BookRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(SearchUiState())
    val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val cached = repository.cachedSearch()
                if (cached == null) {
                    mutableState.value = SearchUiState(loading = false)
                } else {
                    mutableState.value = SearchUiState(
                        criteria = cached.criteria,
                        shownCriteria = cached.criteria.takeIf { cached.books != null },
                        books = cached.books.orEmpty(),
                    )
                    refresh(cached.criteria)
                }
            } catch (_: SQLiteException) {
                mutableState.value = SearchUiState(loading = false, error = true)
            }
        }
    }

    fun onCriteriaChanged(criteria: SearchCriteria) {
        if (!state.value.loading) {
            mutableState.value = state.value.copy(criteria = criteria, error = false)
        }
    }

    fun onSearch() {
        val draft = state.value.criteria
        val criteria = draft.copy(query = draft.query.trim())
        if (!criteria.canSearch || state.value.loading) return

        mutableState.value = state.value.copy(criteria = criteria, loading = true, error = false)
        viewModelScope.launch { refresh(criteria) }
    }

    private suspend fun refresh(criteria: SearchCriteria) {
        try {
            val books = repository.search(criteria)
            mutableState.value = SearchUiState(criteria, criteria, books, loading = false)
        } catch (_: IOException) {
            showFailure()
        } catch (_: HttpException) {
            showFailure()
        } catch (_: JsonParseException) {
            showFailure()
        } catch (_: SQLiteException) {
            showFailure()
        }
    }

    private fun showFailure() {
        mutableState.value = state.value.copy(loading = false, error = true)
    }
}
