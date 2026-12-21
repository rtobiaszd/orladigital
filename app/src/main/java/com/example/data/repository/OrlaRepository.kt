package com.example.data.repository

import android.content.Context
import com.example.data.local.OrlaDao
import com.example.data.local.OrlaDatabase
import com.example.data.local.UserPreferences
import com.example.data.model.AmbulanteEntity
import com.example.data.model.CategoriaOrla
import com.example.data.model.LogFiscalizacaoEntity
import com.example.data.model.OrlaConstants
import com.example.data.model.PingDemandaEntity
import com.example.data.model.StatusFiscalizacao
import com.example.data.model.ValidacaoQrResult
import com.example.data.remote.OrlaFirestoreRepository
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class OrlaRepository(
    private val dao: OrlaDao,
    private val prefs: UserPreferences,
    private val remote: OrlaFirestoreRepository
) {
    constructor(context: Context) : this(
        dao = OrlaDatabase.getInstance(context).orlaDao(),
        prefs = UserPreferences(context.applicationContext),
        remote = OrlaFirestoreRepository(context.applicationContext)
    )

    val preferencesFlow = prefs.prefsFlow

    fun observeAmbulantes(municipioId: String): Flow<List<AmbulanteEntity>> =
        dao.observeAmbulantes(municipioId)

    fun observeRecentPings(municipioId: String, nowMs: Long = System.currentTimeMillis()): Flow<List<PingDemandaEntity>> =
        dao.observeRecentPings(municipioId, nowMs - OrlaConstants.HEATMAP_WINDOW_MS)

    fun observeLogs(municipioId: String): Flow<List<LogFiscalizacaoEntity>> =
        dao.observeLogs(municipioId)

    suspend fun findAmbulanteByToken(tokenQr: String): AmbulanteEntity? =
        dao.findAmbulanteByToken(tokenQr.trim())

    suspend fun validarQrOffline(tokenQr: String): ValidacaoQrResult {
        val normalized = tokenQr.trim()
        val found = dao.findAmbulanteByToken(normalized)
            ?: return ValidacaoQrResult.Irregular(
                tokenQr = normalized,
                ambulante = null,
                motivos = listOf("QR Code não encontrado na base municipal offline")
            )
        val motivos = found.motivosBloqueio()
        return if (motivos.isEmpty()) {
            ValidacaoQrResult.Regular(found)
        } else {
            ValidacaoQrResult.Irregular(
                tokenQr = found.token_qr,
                ambulante = found,
                motivos = motivos
            )
        }
    }

    suspend fun enviarPingDemanda(
        municipioId: String,
        categoria: CategoriaOrla,
        referencia: String,
        lat: Double,
        lng: Double,
        userUid: String?,
        applyCooldown: Boolean = true
    ): Result<Boolean> {
        val now = System.currentTimeMillis()
        val id = "ping_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val ping = PingDemandaEntity(
            id = id,
            municipio_id = municipioId,
            categoria = categoria.label,
            referencia = referencia.trim().take(140),
            lat = lat,
            lng = lng,
            criado_em_ms = now,
            user_uid = userUid ?: "local_veranista",
            synced = false
        )
        dao.upsertPing(ping)
        if (applyCooldown) {
            prefs.setCooldownUntil(now + OrlaConstants.COOLDOWN_MS)
        }

        var syncedToCloud = false
        if (remote.isAuthenticated()) {
            val res = remote.pushPing(ping)
            if (res.isSuccess) {
                dao.markPingSynced(ping.id)
                syncedToCloud = true
            }
        }
        return Result.success(syncedToCloud)
    }

    suspend fun registrarAbordagem(
        municipioId: String,
        ambulanteId: String,
        tokenQr: String,
        status: StatusFiscalizacao,
        observacao: String,
        lat: Double,
        lng: Double,
        fiscalUid: String?
    ): LogFiscalizacaoEntity {
        val id = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val log = LogFiscalizacaoEntity(
            id = id,
            municipio_id = municipioId,
            ambulante_id = ambulanteId.ifBlank { "nao_cadastrado" },
            token_qr = tokenQr.ifBlank { "DESCONHECIDO" },
            fiscal_uid = fiscalUid ?: "local_fiscal",
            status = status.name,
            observacao = observacao.trim().take(400),
            lat = lat,
            lng = lng,
            criado_em_ms = System.currentTimeMillis(),
            synced = false
        )
        dao.upsertLog(log)
        return log
    }

    suspend fun syncPendingLogsToFirestore(): Int {
        if (!remote.isAuthenticated()) return 0
        val pending = dao.getPendingLogs()
        var syncedCount = 0
        for (log in pending) {
            val result = remote.pushLog(log)
            if (result.isSuccess) {
                dao.markLogSynced(log.id)
                syncedCount++
            }
        }
        return syncedCount
    }

    suspend fun syncFromCloud(municipioId: String): Result<String> {
        if (!remote.isAuthenticated()) {
            return Result.failure(IllegalStateException("Entre com Google para sincronizar com a nuvem."))
        }
        val ambResult = remote.fetchAmbulantes(municipioId)
        val pingsResult = remote.fetchRecentPings(
            municipioId,
            System.currentTimeMillis() - OrlaConstants.HEATMAP_WINDOW_MS
        )
        var ambCount = 0
        ambResult.getOrNull()?.let { list ->
            if (list.isNotEmpty()) dao.upsertAmbulantes(list)
            ambCount = list.size
        }
        var pingCount = 0
        pingsResult.getOrNull()?.let { list ->
            if (list.isNotEmpty()) dao.upsertPings(list)
            pingCount = list.size
        }
        val logsSynced = syncPendingLogsToFirestore()
        prefs.setLastSyncMs(System.currentTimeMillis())

        val msg = "$ambCount ambulantes, $pingCount pings e $logsSynced logs sincronizados."
        return Result.success(msg)
    }

    /**
     * Popula dados demo em Matinhos/PR (-25.8185, -48.5322):
     * - 2 ambulantes (1 regular, 1 vencido)
     * - 3 pings recentes na faixa de areia
     * Persiste no Room local e também no Firestore caso o usuário esteja autenticado.
     */
    suspend fun popularDadosDemo(
        municipioId: String = OrlaConstants.DEFAULT_MUNICIPIO_ID,
        currentUid: String?
    ): Result<Boolean> {
        val now = System.currentTimeMillis()
        val uid = currentUid ?: "local_demo"

        val demoAmbulantes = listOf(
            AmbulanteEntity(
                id = "amb_mat_101",
                municipio_id = municipioId,
                token_qr = "QR-MAT-101",
                nome_titular = "Carlos Eduardo Mendes",
                cpf = "123.456.789-01",
                categoria = CategoriaOrla.AGUA_DE_COCO.label,
                balneario_permitido = "Balneário Caiobá • Posto 3",
                licenca_mensal_ativa = true,
                validade_licenca = "2027-03-31",
                vigilancia_sanitaria_ok = true,
                ajudante_1 = "Mariana Mendes",
                ajudante_2 = "Lucas Pereira",
                owner_uid = uid,
                atualizado_em_ms = now
            ),
            AmbulanteEntity(
                id = "amb_mat_102",
                municipio_id = municipioId,
                token_qr = "QR-MAT-102",
                nome_titular = "Roberto Silva Santos",
                cpf = "987.654.321-09",
                categoria = CategoriaOrla.PASTEL.label,
                balneario_permitido = "Praia Brava • Setor Sul",
                licenca_mensal_ativa = false,
                validade_licenca = "2025-11-15",
                vigilancia_sanitaria_ok = false,
                ajudante_1 = "Diego Santos",
                ajudante_2 = "",
                owner_uid = uid,
                atualizado_em_ms = now
            )
        )

        val demoPings = listOf(
            PingDemandaEntity(
                id = "ping_demo_mat_1",
                municipio_id = municipioId,
                categoria = CategoriaOrla.AGUA_DE_COCO.label,
                referencia = "Guarda-sol azul perto da guarita 3",
                lat = -25.8185,
                lng = -48.5322,
                criado_em_ms = now - 3 * 60_000L,
                user_uid = uid,
                synced = false
            ),
            PingDemandaEntity(
                id = "ping_demo_mat_2",
                municipio_id = municipioId,
                categoria = CategoriaOrla.AGUA_DE_COCO.label,
                referencia = "Cadeira listrada em frente ao quiosque",
                lat = -25.8186,
                lng = -48.5320,
                criado_em_ms = now - 6 * 60_000L,
                user_uid = uid,
                synced = false
            ),
            PingDemandaEntity(
                id = "ping_demo_mat_3",
                municipio_id = municipioId,
                categoria = CategoriaOrla.MILHO_VERDE.label,
                referencia = "Barraca verde próximo às duchas",
                lat = -25.8201,
                lng = -48.5335,
                criado_em_ms = now - 9 * 60_000L,
                user_uid = uid,
                synced = false
            )
        )

        dao.upsertAmbulantes(demoAmbulantes)
        dao.upsertPings(demoPings)
        prefs.setActiveAmbulanteId("amb_mat_101")
        prefs.setLastSyncMs(now)

        var cloudSynced = false
        if (remote.isAuthenticated()) {
            var allOk = true
            demoAmbulantes.forEach { amb ->
                if (remote.upsertAmbulante(amb).isFailure) allOk = false
            }
            demoPings.forEach { ping ->
                if (remote.pushPing(ping).isSuccess) dao.markPingSynced(ping.id) else allOk = false
            }
            cloudSynced = allOk
        }
        return Result.success(cloudSynced)
    }
}
