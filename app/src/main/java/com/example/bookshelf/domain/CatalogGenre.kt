package com.example.bookshelf.domain

/** Recognizes catalog subjects that describe a genre, rather than a character or setting. */
enum class CatalogGenre(val subject: String, private vararg val aliases: String) {
    SCIENCE_FICTION("science fiction", "sci-fi"),
    FANTASY("fantasy", "fantasy fiction", "english fantasy fiction", "fantastic fiction"),
    DETECTIVE("mystery and detective stories", "detective and mystery stories", "detective fiction"),
    HISTORICAL_FICTION("historical fiction", "historical novels"),
    ROMANCE("romance fiction", "romance", "romance novels", "love stories"),
    HORROR("horror fiction", "horror", "horror tales"),
    POETRY("poetry", "poems"),
    BIOGRAPHY("biography", "biographies", "autobiography"),
    TEXTBOOKS("textbooks", "textbook"),
    FICTION("fiction", "english fiction", "russian fiction", "novels"),
    NONFICTION("nonfiction", "non-fiction");

    val subjectKey: String
        get() = subject.replace(' ', '_')

    companion object {
        fun fromSubjects(subjects: Iterable<String?>): CatalogGenre? {
            val tags = subjects.mapNotNull { it?.trim()?.lowercase() }.toSet()
            return entries.firstOrNull { it.subject in tags || it.aliases.any(tags::contains) }
        }
    }
}

internal val Book.catalogGenre: CatalogGenre?
    get() = CatalogGenre.fromSubjects(catalogTopics.orEmpty().split(','))
