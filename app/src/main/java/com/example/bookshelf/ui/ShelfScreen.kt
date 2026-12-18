package com.example.bookshelf.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bookshelf.BookCard
import com.example.bookshelf.R
import com.example.bookshelf.domain.Book
import com.example.bookshelf.domain.CatalogGenre
import com.example.bookshelf.domain.ReadingStatus

@Composable
internal fun ShelfScreen(
    state: ShelfUiState,
    onCategoryFilterChanged: (CatalogGenre?) -> Unit,
    onStatusFilterChanged: (ReadingStatus?) -> Unit,
    onStatusChanged: (String, ReadingStatus) -> Unit,
    onRemove: (String) -> Unit,
    onOpen: (Book) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GenreFilter(state.categoryFilter, onSelected = onCategoryFilterChanged)
        ReadingStatusFilter(state.statusFilter, onStatusFilterChanged)
        if (state.loading) CircularProgressIndicator()
        if (state.storageError) Text(stringResource(R.string.shelf_storage_error))
        val visibleBooks = state.visibleBooks
        if (!state.loading && !state.storageError && visibleBooks.isEmpty()) {
            Text(stringResource(if (state.books.isEmpty()) R.string.shelf_empty else R.string.shelf_filter_empty))
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(visibleBooks, key = { it.book.id }) { entry ->
                BookCard(entry.book, showCatalogCategory = true, onOpen = { onOpen(entry.book) }) {
                    ReadingStatusPicker(entry.status) { onStatusChanged(entry.book.id, it) }
                    TextButton(onClick = { onRemove(entry.book.id) }) {
                        Text(stringResource(R.string.shelf_remove))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingStatusFilter(
    selected: ReadingStatus?,
    onSelected: (ReadingStatus?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        GenreYearField(
            title = stringResource(R.string.shelf_status_filter),
            value = stringResource(selected?.label ?: R.string.shelf_status_all),
            onClick = { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shelf_status_all)) },
                onClick = {
                    expanded = false
                    onSelected(null)
                },
            )
            ReadingStatusOptions {
                expanded = false
                onSelected(it)
            }
        }
    }
}

@Composable
internal fun ReadingStatusPicker(status: ReadingStatus, onSelected: (ReadingStatus) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) {
            Text(
                stringResource(R.string.shelf_status_value, stringResource(status.label)),
                fontWeight = FontWeight.Bold,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ReadingStatusOptions {
                expanded = false
                onSelected(it)
            }
        }
    }
}

@Composable
private fun ReadingStatusOptions(onSelected: (ReadingStatus) -> Unit) {
    ReadingStatus.entries.forEach { status ->
        DropdownMenuItem(
            text = { Text(stringResource(status.label)) },
            onClick = { onSelected(status) },
        )
    }
}

private val ReadingStatus.label: Int
    get() = when (this) {
        ReadingStatus.WANT_TO_READ -> R.string.status_want_to_read
        ReadingStatus.READING -> R.string.status_reading
        ReadingStatus.READ -> R.string.status_read
    }

