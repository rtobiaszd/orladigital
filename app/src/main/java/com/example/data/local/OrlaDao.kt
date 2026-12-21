package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.AmbulanteEntity
import com.example.data.model.LogFiscalizacaoEntity
import com.example.data.model.PingDemandaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OrlaDao {
    // Ambulantes
    @Query("SELECT * FROM ambulantes WHERE municipio_id = :municipioId ORDER BY nome_titular ASC")
    fun observeAmbulantes(municipioId: String): Flow<List<AmbulanteEntity>>

    @Query("SELECT * FROM ambulantes WHERE UPPER(token_qr) = UPPER(:tokenQr) LIMIT 1")
    suspend fun findAmbulanteByToken(tokenQr: String): AmbulanteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAmbulantes(items: List<AmbulanteEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAmbulante(item: AmbulanteEntity)

    // Pings de demanda (last 20 min filtered in query)
    @Query("SELECT * FROM pings_demanda WHERE municipio_id = :municipioId AND criado_em_ms >= :sinceMs ORDER BY criado_em_ms DESC")
    fun observeRecentPings(municipioId: String, sinceMs: Long): Flow<List<PingDemandaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPings(items: List<PingDemandaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPing(item: PingDemandaEntity)

    @Query("UPDATE pings_demanda SET synced = 1 WHERE id = :id")
    suspend fun markPingSynced(id: String)

    @Query("SELECT * FROM pings_demanda WHERE synced = 0 ORDER BY criado_em_ms ASC")
    suspend fun getPendingPings(): List<PingDemandaEntity>

    // Logs de fiscalização
    @Query("SELECT * FROM logs_fiscalizacao WHERE municipio_id = :municipioId ORDER BY criado_em_ms DESC")
    fun observeLogs(municipioId: String): Flow<List<LogFiscalizacaoEntity>>

    @Query("SELECT * FROM logs_fiscalizacao WHERE synced = 0 ORDER BY criado_em_ms ASC")
    suspend fun getPendingLogs(): List<LogFiscalizacaoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(item: LogFiscalizacaoEntity)

    @Query("UPDATE logs_fiscalizacao SET synced = 1 WHERE id = :id")
    suspend fun markLogSynced(id: String)
}
