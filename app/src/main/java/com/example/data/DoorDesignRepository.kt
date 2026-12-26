package com.example.data

import com.example.model.DoorConfig
import kotlinx.coroutines.flow.Flow

class DoorDesignRepository(
    private val dao: DoorDesignDao,
) {
    val savedDesigns: Flow<List<DoorDesignEntity>> = dao.observeAll()

    suspend fun saveDesign(name: String, config: DoorConfig): Long =
        dao.insert(DoorDesignEntity.fromDoorConfig(name, config))

    suspend fun deleteDesign(id: Long) = dao.deleteById(id)
}
