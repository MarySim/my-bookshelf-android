package com.example.bookshelf.data

import com.example.bookshelf.domain.Book
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class BookRepository internal constructor(private val api: OpenLibraryApi) {
    suspend fun search(query: String): List<Book> =
        api.search(query).docs.mapNotNull { item ->
            val id = item.key?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = item.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Book(id, title, item.authors.orEmpty(), item.firstPublishYear)
        }.distinctBy { it.id }

    companion object {
        fun create(): BookRepository {
            val api = Retrofit.Builder()
                .baseUrl("https://openlibrary.org/")
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(OpenLibraryApi::class.java)
            return BookRepository(api)
        }
    }
}
