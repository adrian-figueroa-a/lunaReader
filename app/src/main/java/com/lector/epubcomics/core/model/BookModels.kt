package com.lector.epubcomics.core.model

enum class BookFormat {
    EPUB,
    PDF,
    CBR,
    CBZ,
    TXT,
    FB2,
    HTML
}

enum class ContentCategory(val label: String) {
    BOOK("Libro"),
    COMIC("Cómic"),
    MANGA("Manga")
}

data class BookItem(
    val id: String,
    val uri: String,
    val title: String,
    val author: String?,
    val format: BookFormat,
    val category: ContentCategory,
    val coverPath: String?,
    val folderName: String? = null,
    val series: String? = null,
    val synopsis: String? = null,
    val isPrivate: Boolean = false,
    val rating: Int = 0, // 0..5 estrellas
    val tags: List<String> = emptyList(),
    val progressPercent: Float,
    val currentPage: Int,
    val totalPages: Int,
    val locatorJson: String?,
    val lastReadAt: Long?,
    val addedAt: Long
)

data class AuthorizedFolder(
    val treeUri: String,
    val displayName: String,
    val defaultCategory: ContentCategory? = null,
    val addedAt: Long
)
