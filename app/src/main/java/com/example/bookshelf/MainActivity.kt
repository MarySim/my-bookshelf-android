package com.example.bookshelf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.bookshelf.data.BookRepository
import com.example.bookshelf.domain.Book
import com.example.bookshelf.ui.SearchResult
import com.example.bookshelf.ui.SearchUiState
import com.example.bookshelf.ui.SearchViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val factory = viewModelFactory { initializer { SearchViewModel(BookRepository.create()) } }
        setContent {
            val searchModel: SearchViewModel = viewModel(factory = factory)
            val state by searchModel.state.collectAsStateWithLifecycle()
            MaterialTheme {
                Scaffold { padding ->
                    SearchScreen(
                        state,
                        searchModel::onQueryChanged,
                        searchModel::onSearch,
                        Modifier.padding(padding),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchScreen(
    state: SearchUiState,
    onQueryChanged: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
        val loading = state.result == SearchResult.Loading
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChanged,
            label = { Text(stringResource(R.string.search_label)) },
            singleLine = true,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = onSearch, enabled = state.query.isNotBlank() && !loading) {
            Text(stringResource(if (state.result == SearchResult.Failed) R.string.retry else R.string.search))
        }
        when (val result = state.result) {
            SearchResult.Idle -> Text(stringResource(R.string.search_intro))
            SearchResult.Loading -> CircularProgressIndicator()
            SearchResult.Failed -> Text(stringResource(R.string.search_error))
            is SearchResult.Loaded -> {
                if (result.books.isEmpty()) {
                    Text(stringResource(R.string.search_empty))
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(result.books, key = { it.id }) { book -> BookCard(book) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookCard(book: Book) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(book.title, style = MaterialTheme.typography.titleMedium)
            if (book.authors.isNotEmpty()) Text(book.authors.joinToString())
            book.firstPublishYear?.let { Text(stringResource(R.string.publication_year, it)) }
        }
    }
}
