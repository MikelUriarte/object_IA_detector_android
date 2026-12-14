package com.example.aiobjectdetector

import android.content.Context
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(
    name = "app_settings"
)

class SettingsManager(
    private val context: Context
) {

    companion object {
        private val CONFIDENCE_KEY =
            floatPreferencesKey("confidence_threshold")

        private val FPS_KEY =
            intPreferencesKey("inference_fps")
    }

    suspend fun saveSettings(
        confidenceThreshold: Float,
        inferenceFps: Int
    ) {
        context.dataStore.edit { preferences ->

            preferences[CONFIDENCE_KEY] =
                confidenceThreshold

            preferences[FPS_KEY] =
                inferenceFps
        }
    }

    suspend fun loadSettings(): Pair<Float, Int> {

        val preferences =
            context.dataStore.data.first()

        val confidence =
            preferences[CONFIDENCE_KEY]
                ?: 0.70f

        val fps =
            preferences[FPS_KEY]
                ?: 10

        return Pair(
            confidence,
            fps
        )
    }
}