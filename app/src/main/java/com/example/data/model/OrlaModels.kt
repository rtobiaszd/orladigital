package com.example.data.model

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object OrlaConstants {
    const val DEFAULT_MUNICIPIO_ID = "matinhos-pr"
    const val DEFAULT_MUNICIPIO_NOME = "Matinhos / PR"
    // Viewport center used strictly before the first real GPS fix arrives
    const val INITIAL_VIEW_LAT = -25.8185
    const val INITIAL_VIEW_LNG = -48.5322
    const val COOLDOWN_MS = 15L * 60L * 1000L // 15 minutes
    const val HEATMAP_WINDOW_MS = 20L * 60L * 1000L // 20 minutes
    const val CELL_SIZE_LAT_DEG = 0.00072 // ~80m north-south
    const val CELL_SIZE_LNG_DEG = 0.00080 // ~80m east-west at -25.8°
}

enum class PerfilUsuario(val storageKey: String, val titulo: String) {
    NONE("none", "Selecionar"),
    VERANISTA("veranista", "Veranista"),
    AMBULANTE("ambulante", "Ambulante"),
    FISCAL("fiscal", "Fiscal Municipal");

    companion object {
        fun fromKey(key: String?): PerfilUsuario =
            entries.firstOrNull { it.storageKey == key } ?: NONE
    }
}

enum class GrupoPedido(val titulo: String) {
    COMIDA("Chamar Comida"),
    BEBIDA("Chamar Bebida"),
    PRAIA("Gelados & Praia")
}

enum class CategoriaOrla(val label: String, val shortLabel: String, val grupo: GrupoPedido) {
    MILHO_VERDE("Milho Verde", "Milho Verde", GrupoPedido.COMIDA),
    PASTEL("Pastel", "Pastel", GrupoPedido.COMIDA),
    QUEIJO_COALHO("Queijo Coalho", "Queijo Coalho", GrupoPedido.COMIDA),
    AGUA_DE_COCO("Água de Coco", "Água de Coco", GrupoPedido.BEBIDA),
    PICOLE_ACAI("Picolé/Açaí", "Picolé / Açaí", GrupoPedido.PRAIA),
    CADEIRA_GUARDA_SOL("Cadeira/Guarda-sol", "Cadeira / Sol", GrupoPedido.PRAIA);

    companion object {
        fun fromLabel(label: String?): CategoriaOrla =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: AGUA_DE_COCO
    }
}

enum class StatusFiscalizacao(val label: String) {
    REGULAR("REGULAR"),
    ADVERTENCIA("ADVERTENCIA"),
    IRREGULAR("IRREGULAR");

    companion object {
        fun fromRaw(raw: String?): StatusFiscalizacao =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: REGULAR
    }
}

// --- Room Offline-First Entities ---

@Entity(tableName = "ambulantes")
data class AmbulanteEntity(
    @PrimaryKey val id: String,
    val municipio_id: String,
    val token_qr: String,
    val nome_titular: String,
    val cpf: String,
    val categoria: String,
    val balneario_permitido: String,
    val licenca_mensal_ativa: Boolean,
    val validade_licenca: String, // ISO YYYY-MM-DD
    val vigilancia_sanitaria_ok: Boolean,
    val ajudante_1: String = "",
    val ajudante_2: String = "",
    val owner_uid: String = "",
    val atualizado_em_ms: Long = System.currentTimeMillis()
) {
    fun cpfMascarado(): String {
        val digits = cpf.filter { it.isDigit() }
        if (digits.length < 11) return "***.***.***-**"
        val p2 = digits.substring(3, 6)
        val p3 = digits.substring(6, 9)
        return "***.$p2.$p3-**"
    }

    fun nomeFantasiaPublico(): String {
        val first = nome_titular.trim().split(" ").firstOrNull().orEmpty()
        return if (first.isNotBlank()) "$categoria • $first" else categoria
    }

    fun isValidadeVigente(hojeIso: String = hojeIsoDate()): Boolean {
        return validade_licenca >= hojeIso
    }

    fun motivosBloqueio(hojeIso: String = hojeIsoDate()): List<String> {
        val motivos = mutableListOf<String>()
        if (!licenca_mensal_ativa) motivos.add("Licença mensal inativa / taxa pendente")
        if (!isValidadeVigente(hojeIso)) motivos.add("Licença vencida em $validade_licenca")
        if (!vigilancia_sanitaria_ok) motivos.add("Vigilância Sanitária pendente ou suspensa")
        return motivos
    }

    fun isRegular(hojeIso: String = hojeIsoDate()): Boolean = motivosBloqueio(hojeIso).isEmpty()

    fun ajudantesList(): List<String> = listOf(ajudante_1, ajudante_2).filter { it.isNotBlank() }
}

@Entity(tableName = "pings_demanda")
data class PingDemandaEntity(
    @PrimaryKey val id: String,
    val municipio_id: String,
    val categoria: String,
    val referencia: String,
    val lat: Double,
    val lng: Double,
    val criado_em_ms: Long,
    val user_uid: String = "",
    val synced: Boolean = false
)

@Entity(tableName = "logs_fiscalizacao")
data class LogFiscalizacaoEntity(
    @PrimaryKey val id: String,
    val municipio_id: String,
    val ambulante_id: String,
    val token_qr: String,
    val fiscal_uid: String,
    val status: String, // "REGULAR" | "ADVERTENCIA" | "IRREGULAR"
    val observacao: String,
    val lat: Double,
    val lng: Double,
    val criado_em_ms: Long,
    val synced: Boolean = false
)

// --- Firestore DTOs (Canonical @Keep @IgnoreExtraProperties @DocumentId, no "id" in write maps) ---

@Keep
@IgnoreExtraProperties
data class AmbulanteRemote(
    @DocumentId val id: String = "",
    val municipio_id: String = OrlaConstants.DEFAULT_MUNICIPIO_ID,
    val token_qr: String = "",
    val nome_titular: String = "",
    val cpf: String = "",
    val categoria: String = "",
    val balneario_permitido: String = "",
    val licenca_mensal_ativa: Boolean = false,
    val validade_licenca: String = "",
    val vigilancia_sanitaria_ok: Boolean = false,
    val ajudante_1: String = "",
    val ajudante_2: String = "",
    val owner_uid: String = "",
    @ServerTimestamp val atualizado_em: Timestamp? = null
) {
    fun toEntity(): AmbulanteEntity = AmbulanteEntity(
        id = id.ifBlank { token_qr },
        municipio_id = municipio_id,
        token_qr = token_qr,
        nome_titular = nome_titular,
        cpf = cpf,
        categoria = categoria,
        balneario_permitido = balneario_permitido,
        licenca_mensal_ativa = licenca_mensal_ativa,
        validade_licenca = validade_licenca,
        vigilancia_sanitaria_ok = vigilancia_sanitaria_ok,
        ajudante_1 = ajudante_1,
        ajudante_2 = ajudante_2,
        owner_uid = owner_uid,
        atualizado_em_ms = atualizado_em?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class PingDemandaRemote(
    @DocumentId val id: String = "",
    val municipio_id: String = OrlaConstants.DEFAULT_MUNICIPIO_ID,
    val categoria: String = "",
    val referencia: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val user_uid: String = "",
    val criado_em_ms: Long = 0L,
    @ServerTimestamp val criado_em: Timestamp? = null
) {
    fun toEntity(): PingDemandaEntity = PingDemandaEntity(
        id = id,
        municipio_id = municipio_id,
        categoria = categoria,
        referencia = referencia,
        lat = lat,
        lng = lng,
        criado_em_ms = if (criado_em_ms > 0L) criado_em_ms else (criado_em?.toDate()?.time ?: System.currentTimeMillis()),
        user_uid = user_uid,
        synced = true
    )
}

@Keep
@IgnoreExtraProperties
data class LogFiscalizacaoRemote(
    @DocumentId val id: String = "",
    val municipio_id: String = OrlaConstants.DEFAULT_MUNICIPIO_ID,
    val ambulante_id: String = "",
    val token_qr: String = "",
    val fiscal_uid: String = "",
    val status: String = StatusFiscalizacao.REGULAR.name,
    val observacao: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    @ServerTimestamp val criado_em: Timestamp? = null
)

// --- Domain Helpers ---

data class HeatmapCluster(
    val cellKey: String,
    val lat: Double,
    val lng: Double,
    val count: Int,
    val categorias: Map<String, Int>,
    val referencias: List<String>
)

sealed interface ValidacaoQrResult {
    data class Regular(val ambulante: AmbulanteEntity) : ValidacaoQrResult
    data class Irregular(
        val tokenQr: String,
        val ambulante: AmbulanteEntity?,
        val motivos: List<String>
    ) : ValidacaoQrResult
}

fun hojeIsoDate(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun formatTimestampShort(ms: Long): String {
    if (ms <= 0L) return "Nunca"
    return SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(ms))
}

fun formatTimeOnly(ms: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
