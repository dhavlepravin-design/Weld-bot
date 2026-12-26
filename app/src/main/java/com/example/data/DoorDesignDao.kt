package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DoorDesignDao {
    @Query("SELECT * FROM door_designs ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<DoorDesignEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(design: DoorDesignEntity): Long

    @Query("DELETE FROM door_designs WHERE id = :id")
    suspend fun deleteById(id: Long)
}
