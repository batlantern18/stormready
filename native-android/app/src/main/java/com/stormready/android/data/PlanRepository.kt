package com.stormready.android.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.planStore by preferencesDataStore(name = "stormready_plan")

class PlanRepository(private val context: Context) {
  private val planKey = stringPreferencesKey("plan.v1")
  private val json = Json { ignoreUnknownKeys = true }

  val plan: Flow<Plan> = context.planStore.data
    .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
    .map { prefs -> prefs[planKey]?.let { runCatching { json.decodeFromString<Plan>(it) }.getOrNull() } ?: Plan() }

  suspend fun save(plan: Plan) {
    context.planStore.edit { prefs ->
      prefs[planKey] = json.encodeToString(Plan.serializer(), plan.copy(updatedAt = System.currentTimeMillis()))
    }
  }
}
