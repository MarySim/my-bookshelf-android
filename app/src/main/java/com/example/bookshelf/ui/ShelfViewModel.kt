package com.example.bookshelf.ui

import android.database.sqlite.SQLiteException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bookshelf.data.BookRepository
import com.example.bookshelf.domain.Book
import com.example.bookshelf.domain.CatalogGenre
import com.example.bookshelf.domain.ReadingStatus
import com.example.bookshelf.domain.ShelfBook
import com.example.bookshelf.domain.catalogGenre
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class ShelfUiState(
    val books: List<ShelfBook> = emptyList(),
    val categoryFilter: CatalogGenre? = null,
    val statusFilter: ReadingStatus? = null,
    val loading: Boolean = true,
    val storageError: Boolean = false,
) {
    val visibleBooks: List<ShelfBook>
        get() = books.filter {
            (categoryFilter == null || it.book.catalogGenre == categoryFilter) &&
                (statusFilter == null || it.status == statusFilter)
        }
}

internal class ShelfViewModel(private val repository: BookRepository) : ViewModel() {
    private val categoryFilter = MutableStateFlow<CatalogGenre?>(null)
    private val statusFilter = MutableStateFlow<ReadingStatus?>(null)
    private val storageError = MutableStateFlow(false)

    val state = combine(
        repository.shelf.catch { error ->
            if (error !is SQLiteException) throw error
            storageError.value = true
            emit(emptyList())
        },
        categoryFilter,
        statusFilter,
        storageError,
    ) { books, selectedGenre, selectedStatus, failed ->
        ShelfUiState(books, selectedGenre, selectedStatus, loading = false, storageError = failed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ShelfUiState())

    fun onCategoryFilterChanged(category: CatalogGenre?) {
        categoryFilter.value = category
    }

    fun onStatusFilterChanged(status: ReadingStatus?) {
        statusFilter.value = status
    }

    fun onStatusChanged(id: String, status: ReadingStatus) =
        write { repository.updateReadingStatus(id, status) }

    fun onAdd(book: Book) = write { repository.addToShelf(book) }

    fun onRemove(id: String) = write { repository.removeFromShelf(id) }

    private fun write(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
                storageError.value = false
            } catch (_: SQLiteException) {
                storageError.value = true
            }
        }
    }
}
