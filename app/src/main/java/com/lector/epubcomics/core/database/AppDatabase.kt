package com.lector.epubcomics.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lector.epubcomics.core.model.BookFormat
import com.lector.epubcomics.core.model.ContentCategory

class Converters {
    @TypeConverter
    fun fromBookFormat(value: BookFormat): String = value.name

    @TypeConverter
    fun toBookFormat(value: String): BookFormat = BookFormat.valueOf(value)

    @TypeConverter
    fun fromContentCategory(value: ContentCategory?): String? = value?.name

    @TypeConverter
    fun toContentCategory(value: String?): ContentCategory? = value?.let { ContentCategory.valueOf(it) }
}

@Database(
    entities = [
        AuthorizedFolderEntity::class,
        BookEntity::class,
        BookmarkEntity::class,
        HighlightEntity::class,
        DailyReadingEntity::class
    ],
    version = 7,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun authorizedFolderDao(): AuthorizedFolderDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun highlightDao(): HighlightDao
    abstract fun dailyReadingDao(): DailyReadingDao

    companion object {
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN synopsis TEXT")
                db.execSQL("ALTER TABLE books ADD COLUMN isPrivate INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS daily_reading (" +
                        "dateKey TEXT NOT NULL PRIMARY KEY, " +
                        "minutes INTEGER NOT NULL)"
                )
            }
        }
    }
}
