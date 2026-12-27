package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LockedAppEntity::class,
        CustomBlockedDomainEntity::class,
        ProtectionLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ZenLockDatabase : RoomDatabase() {
    abstract fun zenLockDao(): ZenLockDao

    companion object {
        @Volatile
        private var INSTANCE: ZenLockDatabase? = null

        fun getInstance(context: Context): ZenLockDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZenLockDatabase::class.java,
                    "zenlock_database.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
