package com.example.bookshelf.data

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query

internal interface OpenLibraryApi {
    @Headers("User-Agent: Bookshelf/1.0 (Android student project)")
    @GET("search.json")
    suspend fun search(
        @Query("q") query: String,
        @Query("fields") fields: String = "key,title,author_name,first_publish_year,subject",
        @Query("limit") limit: Int = 20,
    ): BookSearchResponse
}

internal data class BookSearchResponse(val docs: List<BookDto>)

internal data class BookDto(
    val key: String?,
    val title: String?,
    @SerializedName("author_name") val authors: List<String>?,
    @SerializedName("first_publish_year") val firstPublishYear: Int?,
    @SerializedName("subject") val subjects: List<String?>?,
)
