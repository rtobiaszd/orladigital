package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.OrlaConstants
import com.example.data.model.PerfilUsuario
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.orlaDataStore: DataStore<Preferences> by preferencesDataStore(name = "orla_prefs")

data class OrlaPrefsState(
    val perfil: PerfilUsuario = PerfilUsuario.NONE,
    val municipioId: String = OrlaConstants.DEFAULT_MUNICIPIO_ID,
    val cooldownUntilMs: Long = 0L,
    val lastSyncMs: Long = 0L,
    val activeAmbulanteId: String = "amb_mat_101"
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val PERFIL = stringPreferencesKey("perfil_usuario")
        val MUNICIPIO_ID = stringPreferencesKey("municipio_id")
        val COOLDOWN_UNTIL = longPreferencesKey("veranista_cooldown_until_ms")
        val LAST_SYNC = longPreferencesKey("fiscal_last_sync_ms")
        val ACTIVE_AMBULANTE = stringPreferencesKey("active_ambulante_id")
    }

    val prefsFlow: Flow<OrlaPrefsState> = context.orlaDataStore.data.map { prefs ->
        val stored = PerfilUsuario.fromKey(prefs[Keys.PERFIL])
        OrlaPrefsState(
            perfil = if (stored == PerfilUsuario.NONE) PerfilUsuario.VERANISTA else stored,
            municipioId = prefs[Keys.MUNICIPIO_ID] ?: OrlaConstants.DEFAULT_MUNICIPIO_ID,
            cooldownUntilMs = prefs[Keys.COOLDOWN_UNTIL] ?: 0L,
            lastSyncMs = prefs[Keys.LAST_SYNC] ?: 0L,
            activeAmbulanteId = prefs[Keys.ACTIVE_AMBULANTE] ?: "amb_mat_101"
        )
    }

    suspend fun setPerfil(perfil: PerfilUsuario) {
        context.orlaDataStore.edit { it[Keys.PERFIL] = perfil.storageKey }
    }

    suspend fun setCooldownUntil(untilMs: Long) {
        context.orlaDataStore.edit { it[Keys.COOLDOWN_UNTIL] = untilMs }
    }

    suspend fun setLastSyncMs(ms: Long) {
        context.orlaDataStore.edit { it[Keys.LAST_SYNC] = ms }
    }

    suspend fun setActiveAmbulanteId(id: String) {
        context.orlaDataStore.edit { it[Keys.ACTIVE_AMBULANTE] = id }
    }
}
