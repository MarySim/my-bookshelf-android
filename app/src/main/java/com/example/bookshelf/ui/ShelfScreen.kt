package com.example.bookshelf.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.bookshelf.BookCard
import com.example.bookshelf.R
import com.example.bookshelf.domain.CatalogGenre

@Composable
internal fun ShelfScreen(
    state: ShelfUiState,
    onCategoryFilterChanged: (CatalogGenre?) -> Unit,
    onRemove: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GenreFilter(state.categoryFilter, onSelected = onCategoryFilterChanged)
        if (state.loading) CircularProgressIndicator()
        if (state.storageError) Text(stringResource(R.string.shelf_storage_error))
        val visibleBooks = state.visibleBooks
        if (!state.loading && !state.storageError && visibleBooks.isEmpty()) {
            Text(stringResource(if (state.books.isEmpty()) R.string.shelf_empty else R.string.shelf_filter_empty))
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(visibleBooks, key = { it.id }) { book ->
                BookCard(book, showCatalogCategory = true) {
                    TextButton(onClick = { onRemove(book.id) }) {
                        Text(stringResource(R.string.shelf_remove))
                    }
                }
            }
        }
    }
}

