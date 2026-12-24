package com.lector.epubcomics.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.lector.epubcomics.core.model.ContentCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY COALESCE(lastReadAt, addedAt) DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :bookId")
    suspend fun getById(bookId: String): BookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(book: BookEntity)

    @Query("UPDATE books SET progressPercent = :progress, currentPage = :page, locatorJson = :locatorJson, lastReadAt = :timestamp WHERE id = :bookId")
    suspend fun updateProgress(
        bookId: String,
        progress: Float,
        page: Int,
        locatorJson: String?,
        timestamp: Long
    )

    @Query("UPDATE books SET progressPercent = :progress, currentPage = :page, totalPages = :totalPages, locatorJson = :locatorJson, lastReadAt = :timestamp WHERE id = :bookId")
    suspend fun updatePageProgress(
        bookId: String,
        progress: Float,
        page: Int,
        totalPages: Int,
        locatorJson: String?,
        timestamp: Long
    )

    @Query("UPDATE books SET title = :title, author = :author, rating = :rating WHERE id = :bookId")
    suspend fun updateMetadata(bookId: String, title: String, author: String?, rating: Int)

    @Query("UPDATE books SET title = :title, author = :author, rating = :rating, coverPath = :coverPath WHERE id = :bookId")
    suspend fun updateMetadataWithCover(bookId: String, title: String, author: String?, rating: Int, coverPath: String?)

    @Query("UPDATE books SET title = :title, author = :author, series = :series, category = :category, synopsis = :synopsis, rating = :rating, coverPath = :coverPath WHERE id = :bookId")
    suspend fun updateFullMetadata(
        bookId: String,
        title: String,
        author: String?,
        series: String?,
        category: ContentCategory,
        synopsis: String?,
        rating: Int,
        coverPath: String?
    )

    @Query("UPDATE books SET isPrivate = :isPrivate WHERE id = :bookId")
    suspend fun updatePrivate(bookId: String, isPrivate: Boolean)

    @Query("UPDATE books SET isPrivate = :isPrivate WHERE COALESCE(folderName, 'Sin carpeta') = :folderName AND category = :category")
    suspend fun updateCollectionPrivate(folderName: String, category: ContentCategory, isPrivate: Boolean)

    @Query("UPDATE books SET folderName = :folderName WHERE id = :bookId")
    suspend fun updateFolderName(bookId: String, folderName: String?)

    @Query("UPDATE books SET coverPath = :coverPath WHERE id = :bookId")
    suspend fun updateCoverPath(bookId: String, coverPath: String?)

    @Query("UPDATE books SET folderName = :newName WHERE COALESCE(folderName, 'Sin carpeta') = :oldName AND category = :category")
    suspend fun renameCollection(oldName: String, newName: String, category: ContentCategory)

    @Query("UPDATE books SET progressPercent = 1.0, lastReadAt = :timestamp WHERE id = :bookId")
    suspend fun markFinished(bookId: String, timestamp: Long)

    @Query("UPDATE books SET progressPercent = 0.0, currentPage = 0, locatorJson = NULL, lastReadAt = NULL WHERE id = :bookId")
    suspend fun markUnread(bookId: String)

    @Query("UPDATE books SET tags = :tags WHERE id = :bookId")
    suspend fun updateTags(bookId: String, tags: String)

    @Query("UPDATE books SET progressPercent = 1.0, lastReadAt = :timestamp WHERE folderName = :folderName AND category = :category")
    suspend fun markCollectionFinished(folderName: String, category: ContentCategory, timestamp: Long)

    @Query("UPDATE books SET progressPercent = 0.0, currentPage = 0, locatorJson = NULL, lastReadAt = NULL WHERE folderName = :folderName AND category = :category")
    suspend fun markCollectionUnread(folderName: String, category: ContentCategory)

    @Query("SELECT * FROM books WHERE folderName = :folderName AND category = :category")
    suspend fun getBooksInFolder(folderName: String, category: ContentCategory): List<BookEntity>

    @Query("SELECT * FROM books ORDER BY COALESCE(lastReadAt, addedAt) DESC LIMIT 1")
    suspend fun getMostRecentBook(): BookEntity?

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteById(bookId: String)
}

@Dao
interface AuthorizedFolderDao {
    @Query("SELECT * FROM authorized_folders ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<AuthorizedFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: AuthorizedFolderEntity)

    @Query("DELETE FROM authorized_folders WHERE treeUri = :treeUri")
    suspend fun delete(treeUri: String)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    suspend fun getAll(): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY createdAt DESC")
    fun observeForBook(bookId: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :bookmarkId")
    suspend fun delete(bookmarkId: Long)
}

@Dao
interface HighlightDao {
    @Query("SELECT * FROM highlights ORDER BY createdAt DESC")
    suspend fun getAll(): List<HighlightEntity>

    @Query("SELECT * FROM highlights ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights WHERE bookId = :bookId ORDER BY createdAt DESC")
    fun observeForBook(bookId: String): Flow<List<HighlightEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(highlight: HighlightEntity): Long

    @Query("DELETE FROM highlights WHERE id = :highlightId")
    suspend fun delete(highlightId: Long)
}

@Dao
interface DailyReadingDao {
    @Query("SELECT * FROM daily_reading ORDER BY dateKey ASC")
    fun observeAll(): Flow<List<DailyReadingEntity>>

    @Query("SELECT * FROM daily_reading WHERE dateKey = :dateKey")
    suspend fun getByDate(dateKey: String): DailyReadingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DailyReadingEntity)

    suspend fun addMinutes(dateKey: String, deltaMinutes: Int) {
        if (deltaMinutes <= 0) return
        val existing = getByDate(dateKey)
        upsert(DailyReadingEntity(dateKey = dateKey, minutes = (existing?.minutes ?: 0) + deltaMinutes))
    }
}
