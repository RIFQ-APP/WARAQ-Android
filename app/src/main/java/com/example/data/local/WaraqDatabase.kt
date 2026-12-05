package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FolderEntity::class,
        DocumentEntity::class,
        PageAnnotationEntity::class,
        DocumentVersionEntity::class,
        BookmarkEntity::class,
        StudyNoteEntity::class,
        FlashcardEntity::class,
        PageTextCacheEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class WaraqDatabase : RoomDatabase() {
    abstract fun waraqDao(): WaraqDao

    companion object {
        @Volatile
        private var INSTANCE: WaraqDatabase? = null

        fun getInstance(context: Context): WaraqDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WaraqDatabase::class.java,
                    "waraq_workspace.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
