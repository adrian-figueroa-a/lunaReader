package com.lector.epubcomics.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.lector.epubcomics.core.model.BookFormat
import com.lector.epubcomics.core.model.ContentCategory

@Entity(tableName = "authorized_folders")
data class AuthorizedFolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val defaultCategory: ContentCategory? = null,
    val addedAt: Long
)

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val uri: String,
    val title: String,
    val author: String?,
    val format: BookFormat,
    val category: ContentCategory = ContentCategory.BOOK,
    val coverPath: String?,
    val folderName: String? = null,
    val series: String? = null,
    val synopsis: String? = null,
    val isPrivate: Boolean = false,
    val rating: Int = 0,
    val tags: String = "",
    val progressPercent: Float = 0f,
    val currentPage: Int = 0,
    val totalPages: Int = 0,
    val locatorJson: String? = null,
    val lastReadAt: Long? = null,
    val addedAt: Long
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("bookId")]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: String,
    val label: String,
    val pageNumber: Int?,
    val locatorJson: String?,
    val createdAt: Long
)

@Entity(
    tableName = "highlights",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("bookId")]
)
data class HighlightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: String,
    val selectedText: String,
    val note: String? = null,
    val colorArgb: Int,
    val locatorJson: String,
    val createdAt: Long
)

@Entity(tableName = "daily_reading")
data class DailyReadingEntity(
    @PrimaryKey val dateKey: String, // ISO YYYY-MM-DD
    val minutes: Int
)
