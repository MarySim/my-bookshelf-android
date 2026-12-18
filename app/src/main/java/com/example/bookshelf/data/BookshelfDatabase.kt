package com.example.bookshelf.data

import androidx.room.Dao
import androidx.room.ColumnInfo
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.bookshelf.domain.Book
import com.example.bookshelf.domain.CachedSearch
import com.example.bookshelf.domain.CatalogGenre
import com.example.bookshelf.domain.PublicationPeriod
import com.example.bookshelf.domain.ReadingStatus
import com.example.bookshelf.domain.SearchCriteria
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

@Entity(tableName = "cached_books")
internal data class CachedBookEntity(
    @PrimaryKey val bookId: String,
    @Embedded val book: Book,
    val position: Int,
)

@Entity(tableName = "last_search")
internal data class SearchEntity(
    @PrimaryKey val id: Int = 0,
    val query: String,
    // Legacy value kept to read older cached searches without changing the shelf database.
    @ColumnInfo(defaultValue = "''") val topic: String = "",
    val catalogCategory: CatalogGenre?,
    val yearFrom: Int?,
    val yearTo: Int?,
)

@Entity(tableName = "shelf")
internal data class ShelfEntity(
    @PrimaryKey val bookId: String,
    @Embedded val book: Book,
    // Keep the old nullable column so existing shelves remain readable.
    @ColumnInfo(name = "category") val legacyCategory: String? = null,
    @ColumnInfo(defaultValue = "'WANT_TO_READ'")
    val readingStatus: ReadingStatus = ReadingStatus.WANT_TO_READ,
)

@Entity(tableName = "book_details")
internal data class BookDetailsEntity(
    @PrimaryKey val bookId: String,
    @Embedded val book: Book,
    val description: String?,
)

internal class AuthorConverters {
    @TypeConverter
    fun encodeAuthors(authors: List<String>): String = JSONArray(authors).toString()

    @TypeConverter
    fun decodeAuthors(encoded: String): List<String> {
        val array = JSONArray(encoded)
        return List(array.length()) { index -> array.getString(index) }
    }
}

@Dao
internal abstract class BookshelfDao {
    @Query("SELECT * FROM last_search WHERE id = 0")
    abstract suspend fun readLastQuery(): SearchEntity?

    @Query("SELECT * FROM cached_books ORDER BY position")
    abstract suspend fun readCachedBooks(): List<CachedBookEntity>

    @Query("DELETE FROM cached_books")
    abstract suspend fun clearCachedBooks()

    @Upsert
    abstract suspend fun writeCachedBooks(books: List<CachedBookEntity>)

    @Upsert
    abstract suspend fun writeLastQuery(search: SearchEntity)

    @Query("""
        UPDATE shelf
        SET catalogTopics = (
            SELECT catalogTopics FROM cached_books WHERE cached_books.bookId = shelf.bookId
        )
        WHERE bookId IN (SELECT bookId FROM cached_books WHERE catalogTopics IS NOT NULL)
    """)
    abstract suspend fun refreshShelfGenresFromCache()

    @Transaction
    open suspend fun readCache(): CachedSearch? {
        val search = readLastQuery() ?: return null
        val criteria = SearchCriteria(
            search.query,
            search.catalogCategory,
            PublicationPeriod(search.yearFrom, search.yearTo),
        )
        if (!criteria.canSearch) return null
        val sameFilters = search.topic.isBlank() && criteria.category == search.catalogCategory
        return CachedSearch(criteria, if (sameFilters) readCachedBooks().map { it.book } else null)
    }

    @Transaction
    open suspend fun replaceCache(criteria: SearchCriteria, books: List<Book>) {
        clearCachedBooks()
        writeCachedBooks(books.mapIndexed { index, book -> CachedBookEntity(book.id, book, index) })
        refreshShelfGenresFromCache()
        writeLastQuery(
            SearchEntity(
                query = criteria.query,
                catalogCategory = criteria.category,
                yearFrom = criteria.period.from,
                yearTo = criteria.period.to,
            ),
        )
    }

    @Query("SELECT * FROM shelf ORDER BY title COLLATE NOCASE, bookId")
    abstract fun observeShelf(): Flow<List<ShelfEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun saveToShelf(entry: ShelfEntity)

    @Query("DELETE FROM shelf WHERE bookId = :id")
    abstract suspend fun removeFromShelf(id: String)

    @Query("UPDATE shelf SET readingStatus = :status WHERE bookId = :id")
    abstract suspend fun updateReadingStatus(id: String, status: ReadingStatus)

    @Query("SELECT * FROM book_details WHERE bookId = :id")
    abstract suspend fun readBookDetails(id: String): BookDetailsEntity?

    @Query("SELECT id, title, authors, firstPublishYear, catalogTopics FROM shelf WHERE bookId = :id")
    abstract suspend fun readShelfBook(id: String): Book?

    @Query("SELECT id, title, authors, firstPublishYear, catalogTopics FROM cached_books WHERE bookId = :id")
    abstract suspend fun readCachedBook(id: String): Book?

    @Upsert
    abstract suspend fun saveBookDetails(details: BookDetailsEntity)
}

@Database(
    entities = [CachedBookEntity::class, SearchEntity::class, ShelfEntity::class, BookDetailsEntity::class],
    version = 4,
)
@TypeConverters(AuthorConverters::class)
internal abstract class BookshelfDatabase : RoomDatabase() {
    abstract fun books(): BookshelfDao
}

internal val ADD_CATALOG_FILTERS = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE cached_books ADD COLUMN catalogTopics TEXT")
        db.execSQL("ALTER TABLE shelf ADD COLUMN catalogTopics TEXT")
        db.execSQL("ALTER TABLE last_search ADD COLUMN topic TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE last_search ADD COLUMN catalogCategory TEXT")
        db.execSQL("ALTER TABLE last_search ADD COLUMN yearFrom INTEGER")
        db.execSQL("ALTER TABLE last_search ADD COLUMN yearTo INTEGER")
    }
}

internal val ADD_READING_STATUS = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE shelf ADD COLUMN readingStatus TEXT NOT NULL DEFAULT 'WANT_TO_READ'")
    }
}

internal val ADD_BOOK_DETAILS = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS book_details (
                bookId TEXT NOT NULL PRIMARY KEY,
                description TEXT,
                id TEXT NOT NULL,
                title TEXT NOT NULL,
                authors TEXT NOT NULL,
                firstPublishYear INTEGER,
                catalogTopics TEXT
            )
        """.trimIndent())
    }
}
