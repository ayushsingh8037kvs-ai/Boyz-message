package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        ContactEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        StatusUpdateEntity::class,
        CommunityEntity::class,
        CallLogEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AajDatabase : RoomDatabase() {
    abstract fun aajDao(): AajDao

    companion object {
        @Volatile
        private var INSTANCE: AajDatabase? = null

        fun getInstance(context: Context): AajDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AajDatabase::class.java,
                    "aaj_chat_secure.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
