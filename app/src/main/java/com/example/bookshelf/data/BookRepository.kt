package com.example.bookshelf.data

import android.content.Context
import androidx.room.Room
import com.example.bookshelf.domain.Book
import com.example.bookshelf.domain.CatalogGenre
import com.example.bookshelf.domain.SearchCriteria
import kotlinx.coroutines.flow.map
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class BookRepository internal constructor(private val api: OpenLibraryApi, private val dao: BookshelfDao) {
    val shelf = dao.observeShelf().map { rows ->
        rows.map { it.book }
    }

    suspend fun cachedSearch() = dao.readCache()

    suspend fun addToShelf(book: Book) =
        dao.saveToShelf(ShelfEntity(book.id, book))

    suspend fun removeFromShelf(id: String) = dao.removeFromShelf(id)

    suspend fun search(criteria: SearchCriteria): List<Book> {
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
                .addMigrations(ADD_CATALOG_FILTERS)
                .build()
            return BookRepository(api, database.books())
        }
    }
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
