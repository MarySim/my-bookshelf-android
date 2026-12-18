package com.example.bookshelf.data

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.Room
import com.example.bookshelf.domain.Book
import com.example.bookshelf.domain.BookDetails
import com.example.bookshelf.domain.CachedSearch
import com.example.bookshelf.domain.CatalogGenre
import com.example.bookshelf.domain.LoadUpdate
import com.example.bookshelf.domain.ReadingStatus
import com.example.bookshelf.domain.SearchCriteria
import com.example.bookshelf.domain.ShelfBook
import com.example.bookshelf.domain.openLibraryWorkId
import com.google.gson.JsonElement
import com.google.gson.JsonParseException
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class BookRepository internal constructor(private val api: OpenLibraryApi, private val dao: BookshelfDao) {
    val shelf = dao.observeShelf().map { rows ->
        rows.map { ShelfBook(it.book, it.readingStatus) }
    }

    // Emit stored results first, then refresh them from the API.
    fun loadSearch(criteria: SearchCriteria? = null): Flow<LoadUpdate<CachedSearch>> =
        flow<LoadUpdate<CachedSearch>> {
            val cached = dao.readCache()
            val requested = criteria ?: cached?.criteria
            if (requested == null) {
                emit(LoadUpdate.Empty)
                return@flow
            }
            if (cached != null && cached.criteria == requested) emit(LoadUpdate.Cached(cached))
            emit(LoadUpdate.Fresh(CachedSearch(requested, search(requested))))
        }.handleLoadErrors()

    suspend fun addToShelf(book: Book) =
        dao.saveToShelf(ShelfEntity(book.id, book))

    suspend fun removeFromShelf(id: String) = dao.removeFromShelf(id)

    suspend fun updateReadingStatus(id: String, status: ReadingStatus) =
        dao.updateReadingStatus(id, status)

    fun loadDetails(id: String): Flow<LoadUpdate<BookDetails>> =
        flow<LoadUpdate<BookDetails>> {
            val cached = cachedDetails(id)
            if (cached != null) emit(LoadUpdate.Cached(cached))
            emit(LoadUpdate.Fresh(refreshDetails(id, cached)))
        }.handleLoadErrors()

    private suspend fun cachedDetails(id: String): BookDetails? {
        val saved = dao.readBookDetails(id)
        val book = dao.readShelfBook(id) ?: dao.readCachedBook(id) ?: saved?.book ?: return null
        return BookDetails(book, saved?.description, descriptionLoaded = saved != null)
    }

    private suspend fun refreshDetails(id: String, cached: BookDetails?): BookDetails {
        val workId = id.openLibraryWorkId ?: throw IOException("Invalid Open Library work ID")
        val work = api.work(workId)
        val book = cached?.book ?: Book(id, work.title ?: throw IOException("Book title unavailable"), emptyList(), null)
        val description = work.description.descriptionText() ?: cached?.description
        dao.saveBookDetails(BookDetailsEntity(id, book, description))
        return BookDetails(book, description, descriptionLoaded = true)
    }

    private suspend fun search(criteria: SearchCriteria): List<Book> {
        val books = api.search(criteria.toCatalogQuery()).docs.mapNotNull { item ->
            val id = item.key?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = item.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val topics = CatalogGenre.fromSubjects(item.subjects.orEmpty())?.subject
            Book(id, title, item.authors.orEmpty(), item.firstPublishYear, topics)
        }.distinctBy { it.id }
        dao.replaceCache(criteria, books)
        return books
    }

    companion object {
        @Volatile private var instance: BookRepository? = null

        fun get(context: Context): BookRepository = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

        private fun create(context: Context): BookRepository {
            val api = Retrofit.Builder()
                .baseUrl("https://openlibrary.org/")
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(OpenLibraryApi::class.java)
            val database = Room.databaseBuilder(context, BookshelfDatabase::class.java, "bookshelf.db")
                .addMigrations(ADD_CATALOG_FILTERS, ADD_READING_STATUS, ADD_BOOK_DETAILS)
                .build()
            return BookRepository(api, database.books())
        }
    }
}

private fun <T> Flow<LoadUpdate<T>>.handleLoadErrors(): Flow<LoadUpdate<T>> = catch { error ->
    when (error) {
        is IOException, is HttpException, is JsonParseException, is SQLiteException ->
            emit(LoadUpdate.Failed)
        else -> throw error
    }
}

private fun JsonElement?.descriptionText(): String? {
    val value = when {
        this == null || isJsonNull -> null
        isJsonObject -> asJsonObject.get("value")
        else -> this
    }
    return value?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
        ?.asString?.trim()?.takeIf { it.isNotEmpty() }
}

private fun SearchCriteria.toCatalogQuery(): String = buildList {
    if (query.isNotBlank()) {
        val words = query.split(Regex("\\s+")).joinToString(" ") { word ->
            when (word) {
                "AND", "OR", "NOT" -> word.lowercase()
                else -> buildString {
                    for (character in word) {
                        if (character in "+-!(){}[]^\"~*?:\\/|&") append('\\')
                        append(character)
                    }
                }
            }
        }
        add("($words)")
    }
    category?.let { add("subject_key:${it.subjectKey}") }
    if (period.from != null || period.to != null) {
        add("first_publish_year:[${period.from ?: "*"} TO ${period.to ?: "*"}]")
    }
}.joinToString(" AND ")
