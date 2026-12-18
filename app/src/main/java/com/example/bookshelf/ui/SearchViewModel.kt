package com.example.bookshelf.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bookshelf.data.BookRepository
import com.example.bookshelf.domain.Book
import com.example.bookshelf.domain.LoadUpdate
import com.example.bookshelf.domain.SearchCriteria
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
        load()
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
        load(criteria)
    }

    private fun load(criteria: SearchCriteria? = null) {
        viewModelScope.launch {
            repository.loadSearch(criteria).collect { update ->
                when (update) {
                    is LoadUpdate.Cached -> {
                        val cached = update.data
                        mutableState.value = SearchUiState(
                            criteria = cached.criteria,
                            shownCriteria = cached.criteria.takeIf { cached.books != null },
                            books = cached.books.orEmpty(),
                        )
                    }
                    is LoadUpdate.Fresh -> {
                        val fresh = update.data
                        mutableState.value = SearchUiState(
                            criteria = fresh.criteria,
                            shownCriteria = fresh.criteria,
                            books = fresh.books.orEmpty(),
                            loading = false,
                        )
                    }
                    LoadUpdate.Empty -> mutableState.value = SearchUiState(loading = false)
                    LoadUpdate.Failed -> showFailure()
                }
            }
        }
    }

    private fun showFailure() {
        mutableState.value = state.value.copy(loading = false, error = true)
    }
}
