package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.AmbulanteEntity
import com.example.data.model.AmbulanteRemote
import com.example.data.model.LogFiscalizacaoEntity
import com.example.data.model.PingDemandaEntity
import com.example.data.model.PingDemandaRemote
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class OrlaFirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário não autenticado no Google Sign-In.")

    fun isAuthenticated(): Boolean = !auth.currentUser?.uid.isNullOrBlank()

    suspend fun fetchAmbulantes(municipioId: String): Result<List<AmbulanteEntity>> {
        val path = "ambulantes"
        return try {
            requireUserId()
            val snapshot = db.collection(path)
                .whereEqualTo("municipio_id", municipioId)
                .get()
                .await()
            val items = snapshot.toObjects(
                AmbulanteRemote::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { it.toEntity() }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertAmbulante(item: AmbulanteEntity): Result<Unit> {
        val docPath = "ambulantes/${item.id}"
        return try {
            val uid = requireUserId()
            val rawMap = mutableMapOf<String, Any?>(
                "municipio_id" to item.municipio_id,
                "token_qr" to item.token_qr,
                "nome_titular" to item.nome_titular,
                "cpf" to item.cpf,
                "categoria" to item.categoria,
                "balneario_permitido" to item.balneario_permitido,
                "licenca_mensal_ativa" to item.licenca_mensal_ativa,
                "validade_licenca" to item.validade_licenca,
                "vigilancia_sanitaria_ok" to item.vigilancia_sanitaria_ok,
                "owner_uid" to uid,
                "atualizado_em" to FieldValue.serverTimestamp()
            )
            if (item.ajudante_1.isNotBlank()) rawMap["ajudante_1"] = item.ajudante_1
            if (item.ajudante_2.isNotBlank()) rawMap["ajudante_2"] = item.ajudante_2

            val payload = rawMap.filterValues { it != null }.mapValues { it.value!! }
            db.collection("ambulantes").document(item.id).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchRecentPings(municipioId: String, sinceMs: Long): Result<List<PingDemandaEntity>> {
        val path = "pings_demanda"
        return try {
            requireUserId()
            val snapshot = db.collection(path)
                .whereEqualTo("municipio_id", municipioId)
                .get()
                .await()
            val items = snapshot.toObjects(
                PingDemandaRemote::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { it.toEntity() }
                .filter { it.criado_em_ms >= sinceMs }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun pushPing(ping: PingDemandaEntity): Result<Unit> {
        val docPath = "pings_demanda/${ping.id}"
        return try {
            val uid = requireUserId()
            val rawMap = mutableMapOf<String, Any?>(
                "municipio_id" to ping.municipio_id,
                "categoria" to ping.categoria,
                "lat" to ping.lat,
                "lng" to ping.lng,
                "user_uid" to uid,
                "criado_em_ms" to ping.criado_em_ms,
                "criado_em" to FieldValue.serverTimestamp()
            )
            if (ping.referencia.isNotBlank()) rawMap["referencia"] = ping.referencia.take(140)
            val payload = rawMap.filterValues { it != null }.mapValues { it.value!! }
            db.collection("pings_demanda").document(ping.id).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushLog(log: LogFiscalizacaoEntity): Result<Unit> {
        val docPath = "logs_fiscalizacao/${log.id}"
        return try {
            val uid = requireUserId()
            val rawMap = mutableMapOf<String, Any?>(
                "municipio_id" to log.municipio_id,
                "ambulante_id" to log.ambulante_id,
                "token_qr" to log.token_qr,
                "fiscal_uid" to uid,
                "status" to log.status,
                "lat" to log.lat,
                "lng" to log.lng,
                "criado_em" to FieldValue.serverTimestamp()
            )
            if (log.observacao.isNotBlank()) rawMap["observacao"] = log.observacao.take(400)
            val payload = rawMap.filterValues { it != null }.mapValues { it.value!! }
            db.collection("logs_fiscalizacao").document(log.id).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
