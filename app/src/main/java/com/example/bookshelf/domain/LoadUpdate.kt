package com.example.bookshelf.domain

sealed interface LoadUpdate<out T> {
    data class Cached<T>(val data: T) : LoadUpdate<T>
    data class Fresh<T>(val data: T) : LoadUpdate<T>
    data object Empty : LoadUpdate<Nothing>
    data object Failed : LoadUpdate<Nothing>
}
