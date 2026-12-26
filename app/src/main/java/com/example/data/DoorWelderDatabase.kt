package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [DoorDesignEntity::class], version = 1, exportSchema = false)
abstract class DoorWelderDatabase : RoomDatabase() {
    abstract fun doorDesignDao(): DoorDesignDao

    companion object {
        @Volatile
        private var instance: DoorWelderDatabase? = null

        fun getInstance(context: Context): DoorWelderDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DoorWelderDatabase::class.java,
                    "door_welder.db",
                ).build().also { instance = it }
            }
    }
}
