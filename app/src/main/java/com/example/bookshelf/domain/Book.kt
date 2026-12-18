package com.example.bookshelf.domain

data class Book(
    val id: String,
    val title: String,
    val authors: List<String>,
    val firstPublishYear: Int?,
    val catalogTopics: String? = null,
)

enum class ReadingStatus {
    WANT_TO_READ,
    READING,
    READ,
}

data class ShelfBook(
    val book: Book,
    val status: ReadingStatus,
)

data class BookDetails(
    val book: Book,
    val description: String? = null,
    val descriptionLoaded: Boolean = false,
)

internal val String.openLibraryWorkId: String?
    get() = removePrefix("/works/").takeIf { it.matches(Regex("OL[0-9]+W")) }

data class PublicationPeriod(val from: Int? = null, val to: Int? = null)

data class SearchCriteria(
    val query: String = "",
    val category: CatalogGenre? = null,
    val period: PublicationPeriod = PublicationPeriod(),
) {
    val canSearch: Boolean
        get() = query.isNotBlank() || category != null ||
            period.from != null || period.to != null
}

data class CachedSearch(val criteria: SearchCriteria, val books: List<Book>?)
