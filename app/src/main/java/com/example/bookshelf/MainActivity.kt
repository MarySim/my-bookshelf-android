package com.example.bookshelf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.bookshelf.data.BookRepository
import com.example.bookshelf.domain.Book
import com.example.bookshelf.domain.CatalogGenre
import com.example.bookshelf.domain.catalogGenre
import com.example.bookshelf.domain.SearchCriteria
import com.example.bookshelf.ui.BookDetailsScreen
import com.example.bookshelf.ui.BookDetailsViewModel
import com.example.bookshelf.ui.SearchFilters
import com.example.bookshelf.ui.SearchUiState
import com.example.bookshelf.ui.SearchViewModel
import com.example.bookshelf.ui.ShelfScreen
import com.example.bookshelf.ui.ShelfViewModel
import kotlinx.serialization.Serializable

@Serializable
private object SearchRoute

@Serializable
private object ShelfRoute

@Serializable
private data class DetailsRoute(val bookId: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = BookRepository.get(applicationContext)
        val factory = viewModelFactory {
            initializer { SearchViewModel(repository) }
            initializer { ShelfViewModel(repository) }
        }
        setContent {
            val searchModel: SearchViewModel = viewModel(factory = factory)
            val shelfModel: ShelfViewModel = viewModel(factory = factory)
            val state by searchModel.state.collectAsStateWithLifecycle()
            val shelf by shelfModel.state.collectAsStateWithLifecycle()
            val navController = rememberNavController()
            val currentEntry by navController.currentBackStackEntryAsState()
            val destination = currentEntry?.destination
            val onShelf = destination?.hasRoute<ShelfRoute>() == true
            val onDetails = destination?.hasRoute<DetailsRoute>() == true
            BookshelfTheme {
                Scaffold { padding ->
                    Column(Modifier.fillMaxSize().padding(padding)) {
                        if (!onDetails) {
                            Text(
                                stringResource(R.string.app_name),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif),
                            )
                            PrimaryTabRow(selectedTabIndex = if (onShelf) 1 else 0) {
                                Tab(selected = !onShelf, onClick = {
                                    if (onShelf) navController.popBackStack<SearchRoute>(
                                        inclusive = false,
                                        saveState = true,
                                    )
                                }, text = { Text(stringResource(R.string.search_tab)) })
                                Tab(selected = onShelf, onClick = {
                                    if (!onShelf) navController.navigate(ShelfRoute) {
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }, text = { Text(stringResource(R.string.shelf_tab)) })
                            }
                        }
                        NavHost(
                            navController = navController,
                            startDestination = SearchRoute,
                            modifier = Modifier.weight(1f),
                            enterTransition = { EnterTransition.None },
                            exitTransition = { ExitTransition.None },
                            popEnterTransition = { EnterTransition.None },
                            popExitTransition = { ExitTransition.None },
                        ) {
                            composable<SearchRoute> {
                                SearchScreen(
                                    state,
                                    shelf.books.map { it.book.id }.toSet(),
                                    shelf.storageError,
                                    searchModel::onCriteriaChanged,
                                    searchModel::onSearch,
                                    { shelfModel.onAdd(it) },
                                    { navController.navigate(DetailsRoute(it.id)) },
                                )
                            }
                            composable<ShelfRoute> {
                                ShelfScreen(
                                    state = shelf,
                                    onCategoryFilterChanged = shelfModel::onCategoryFilterChanged,
                                    onStatusFilterChanged = shelfModel::onStatusFilterChanged,
                                    onStatusChanged = { id, status -> shelfModel.onStatusChanged(id, status) },
                                    onRemove = { shelfModel.onRemove(it) },
                                    onOpen = { navController.navigate(DetailsRoute(it.id)) },
                                )
                            }
                            composable<DetailsRoute> { entry ->
                                val route = entry.toRoute<DetailsRoute>()
                                val detailsModel: BookDetailsViewModel = viewModel(factory = viewModelFactory {
                                    initializer { BookDetailsViewModel(repository, route.bookId) }
                                })
                                val details by detailsModel.state.collectAsStateWithLifecycle()
                                val saved = shelf.books.firstOrNull { it.book.id == route.bookId }
                                BookDetailsScreen(
                                    state = details,
                                    saved = saved,
                                    onClose = { navController.popBackStack() },
                                    onRetry = detailsModel::onRetry,
                                    onAdd = { shelfModel.onAdd(it) },
                                    onStatusChanged = { shelfModel.onStatusChanged(route.bookId, it) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchScreen(
    state: SearchUiState,
    savedIds: Set<String>,
    storageError: Boolean,
    onCriteriaChanged: (SearchCriteria) -> Unit,
    onSearch: () -> Unit,
    onAdd: (Book) -> Unit,
    onOpen: (Book) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val loading = state.loading
        OutlinedTextField(
            value = state.criteria.query,
            onValueChange = { onCriteriaChanged(state.criteria.copy(query = it)) },
            label = { Text(stringResource(R.string.search_label)) },
            singleLine = true,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
        )
        SearchFilters(state.criteria, enabled = !loading, onChanged = onCriteriaChanged)
        Button(onClick = onSearch, enabled = state.criteria.canSearch && !loading) {
            Text(stringResource(if (state.error) R.string.retry else R.string.search))
        }
        if (storageError) Text(stringResource(R.string.shelf_storage_error))
        if (loading) CircularProgressIndicator()
        if (state.error) Text(stringResource(R.string.search_error))
        val shown = state.shownCriteria
        if (shown == null && !loading && !state.error) {
            Text(stringResource(R.string.search_intro))
        }
        if (shown != null) {
            if (state.error || loading || shown != state.criteria) {
                val label = shown.query
                Text(if (label.isBlank()) stringResource(R.string.cached_filters)
                    else stringResource(R.string.cached_query, label))
            }
            if (state.books.isEmpty()) {
                Text(stringResource(R.string.search_empty))
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.books, key = { it.id }) { book ->
                        val onShelf = book.id in savedIds
                        BookCard(book, showCatalogCategory = true, onOpen = { onOpen(book) }) {
                            TextButton(onClick = { onAdd(book) }, enabled = !onShelf) {
                                Text(stringResource(if (onShelf) R.string.shelf_saved else R.string.shelf_add))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BookCard(
    book: Book,
    showCatalogCategory: Boolean = false,
    onOpen: () -> Unit,
    actions: @Composable () -> Unit,
) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(width = 44.dp, height = 60.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(book.title.take(1).uppercase(), style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FontFamily.Serif,
                        ))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(book.title, style = MaterialTheme.typography.titleMedium)
                    if (book.authors.isNotEmpty()) {
                        Text(book.authors.joinToString(), maxLines = 2, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    book.firstPublishYear?.let {
                        Text(stringResource(R.string.publication_year, it), style = MaterialTheme.typography.bodySmall)
                    }
                    if (showCatalogCategory) {
                        val genre = book.catalogGenre
                        Text(
                            stringResource(R.string.category_select, stringResource(genre.label)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            actions()
        }
    }
}

internal val CatalogGenre?.label: Int
    get() = when (this) {
        CatalogGenre.SCIENCE_FICTION -> R.string.genre_science_fiction
        CatalogGenre.FANTASY -> R.string.genre_fantasy
        CatalogGenre.DETECTIVE -> R.string.genre_detective
        CatalogGenre.HISTORICAL_FICTION -> R.string.genre_historical_fiction
        CatalogGenre.ROMANCE -> R.string.genre_romance
        CatalogGenre.HORROR -> R.string.genre_horror
        CatalogGenre.POETRY -> R.string.genre_poetry
        CatalogGenre.BIOGRAPHY -> R.string.search_category_biography
        CatalogGenre.TEXTBOOKS -> R.string.search_category_textbooks
        CatalogGenre.FICTION -> R.string.search_category_fiction
        CatalogGenre.NONFICTION -> R.string.category_nonfiction
        null -> R.string.genre_unknown
    }

private val PaperColors = lightColorScheme(
    primary = Color(0xFF365D4A),
    primaryContainer = Color(0xFFD8EBDD),
    onPrimaryContainer = Color(0xFF16382A),
    background = Color(0xFFFFFBF4),
    surface = Color(0xFFFFFBF4),
    surfaceContainer = Color(0xFFF1EEE5),
)

private val InkColors = darkColorScheme(
    primary = Color(0xFFA8D6BA),
    primaryContainer = Color(0xFF2C493B),
    onPrimaryContainer = Color(0xFFDCF4E3),
)

@Composable
private fun BookshelfTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) InkColors else PaperColors, content = content)
}
