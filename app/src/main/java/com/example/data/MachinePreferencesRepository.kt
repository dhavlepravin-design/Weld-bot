package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.DimensionUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.machinePrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "door_welder_prefs",
)

data class MachinePreferences(
    val unit: DimensionUnit = DimensionUnit.MM,
    val calXStepsPerMm: Double = 80.0,
    val filterTargetOnly: Boolean = true,
)

class MachinePreferencesRepository(
    private val context: Context,
) {
    private val unitKey = stringPreferencesKey("dimension_unit")
    private val calXKey = doublePreferencesKey("cal_x_steps_per_mm")
    private val filterTargetKey = booleanPreferencesKey("filter_target_only")

    val preferences: Flow<MachinePreferences> = context.machinePrefsDataStore.data.map { prefs ->
        val unitName = prefs[unitKey] ?: DimensionUnit.MM.name
        val unit = DimensionUnit.entries.firstOrNull { it.name == unitName } ?: DimensionUnit.MM
        MachinePreferences(
            unit = unit,
            calXStepsPerMm = prefs[calXKey] ?: 80.0,
            filterTargetOnly = prefs[filterTargetKey] ?: true,
        )
    }

    suspend fun setUnit(unit: DimensionUnit) {
        context.machinePrefsDataStore.edit { it[unitKey] = unit.name }
    }

    suspend fun setCalXStepsPerMm(steps: Double) {
        context.machinePrefsDataStore.edit { it[calXKey] = steps }
    }

    suspend fun setFilterTargetOnly(targetOnly: Boolean) {
        context.machinePrefsDataStore.edit { it[filterTargetKey] = targetOnly }
    }
}
