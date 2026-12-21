package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.LogFiscalizacaoEntity
import com.example.data.model.StatusFiscalizacao
import com.example.data.model.ValidacaoQrResult
import com.example.data.model.formatTimeOnly
import com.example.data.model.formatTimestampShort
import com.example.ui.components.QrScannerPanel
import com.example.ui.theme.OrlaInk
import com.example.ui.theme.OrlaInkMuted
import com.example.ui.theme.OrlaNavy
import com.example.ui.theme.OrlaOutline
import com.example.ui.theme.OrlaSurfaceWhite
import com.example.ui.theme.StatusIrregularRed
import com.example.ui.theme.StatusIrregularRedDark
import com.example.ui.theme.StatusRegularGreen
import com.example.ui.theme.StatusRegularGreenDark
import com.example.ui.theme.StatusWarningOrange

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FiscalScreen(
    ambulantesCount: Int,
    lastSyncMs: Long,
    logs: List<LogFiscalizacaoEntity>,
    scanResult: ValidacaoQrResult?,
    isBusy: Boolean,
    onValidarQr: (String) -> Unit,
    onLimparResultado: () -> Unit,
    onRegistrarAbordagem: (ambulanteId: String, tokenQr: String, status: StatusFiscalizacao, observacao: String) -> Unit,
    onSincronizarAgora: () -> Unit,
    onTrocarPerfil: () -> Unit
) {
    // Full-screen Green (Regular) or Red (Irregular) validation overlay for instant sunlight readability!
    when (scanResult) {
        is ValidacaoQrResult.Regular -> {
            FullScreenValidacaoVerde(
                result = scanResult,
                onDismiss = onLimparResultado,
                onSalvarLog = { status, obs ->
                    onRegistrarAbordagem(scanResult.ambulante.id, scanResult.ambulante.token_qr, status, obs)
                }
            )
            return
        }
        is ValidacaoQrResult.Irregular -> {
            FullScreenValidacaoVermelha(
                result = scanResult,
                onDismiss = onLimparResultado,
                onSalvarLog = { status, obs ->
                    onRegistrarAbordagem(
                        scanResult.ambulante?.id ?: "nao_cadastrado",
                        scanResult.tokenQr,
                        status,
                        obs
                    )
                }
            )
            return
        }
        null -> Unit
    }

    val pendingCount = logs.count { !it.synced }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Fiscal Municipal", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Modo Offline-First • Room + WorkManager",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD5EAF2)
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = onTrocarPerfil,
                        colors = ButtonDefaults.textButtonColors(contentColor = OrlaSurfaceWhite),
                        modifier = Modifier.testTag("trocar_perfil_button")
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Perfil")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = OrlaNavy,
                    titleContentColor = OrlaSurfaceWhite
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 600.dp)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Offline Cache Status Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = OrlaSurfaceWhite,
                border = BorderStroke(1.5.dp, OrlaNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Storage, contentDescription = null, tint = OrlaNavy)
                            Column {
                                Text("Base Offline (Room)", style = MaterialTheme.typography.titleMedium, color = OrlaInk)
                                Text(
                                    "$ambulantesCount em cache • Sync: ${formatTimestampShort(lastSyncMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OrlaInkMuted
                                )
                            }
                        }
                        if (pendingCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = StatusWarningOrange
                            ) {
                                Text(
                                    text = "$pendingCount pendente(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OrlaSurfaceWhite,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onSincronizarAgora,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("fiscal_sync_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = OrlaSurfaceWhite,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Sincronizar Ambulantes e Enviar Logs")
                    }
                }
            }

            // CameraX + ML Kit Scanner
            Text(
                text = "Validar Crachá QR Code Offline",
                style = MaterialTheme.typography.titleLarge,
                color = OrlaInk
            )
            QrScannerPanel(
                title = "Scanner Offline do Fiscal",
                subtitle = "CameraX + ML Kit valida em milissegundos usando o Room local.",
                onTokenDetected = onValidarQr
            )

            // Recent Inspection Logs
            Text(
                text = "Últimas Abordagens (${logs.size})",
                style = MaterialTheme.typography.titleMedium,
                color = OrlaInk
            )
            if (logs.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = OrlaSurfaceWhite,
                    border = BorderStroke(1.dp, OrlaOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Nenhuma abordagem registrada ainda. Valide um QR Code acima para gerar o primeiro registro com GPS.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OrlaInkMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                logs.take(10).forEach { log ->
                    LogItemCard(log)
                }
            }
        }
    }
}

@Composable
private fun FullScreenValidacaoVerde(
    result: ValidacaoQrResult.Regular,
    onDismiss: () -> Unit,
    onSalvarLog: (StatusFiscalizacao, String) -> Unit
) {
    val amb = result.ambulante
    var obs by remember { mutableStateOf("Abordagem regular: crachá e higiene conferidos.") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StatusRegularGreen)
            .padding(horizontal = 20.dp, vertical = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                    modifier = Modifier.testTag("close_validation_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Voltar")
                }
            }

            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Regular",
                    tint = StatusRegularGreen,
                    modifier = Modifier.size(62.dp)
                )
            }

            Text(
                text = "REGULAR",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White
            )
            Text(
                text = amb.nome_titular,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailRow("CPF (Mascarado)", amb.cpfMascarado())
                    DetailRow("Token QR", amb.token_qr)
                    DetailRow("Categoria", amb.categoria)
                    DetailRow("Setor", amb.balneario_permitido)
                    DetailRow("Validade", amb.validade_licenca)
                    DetailRow("Vigilância Sanitária", "APROVADA (OK)")

                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.People, contentDescription = null, tint = StatusRegularGreenDark, modifier = Modifier.size(18.dp))
                        Text("Ajudantes Autorizados:", style = MaterialTheme.typography.labelLarge, color = OrlaInk)
                    }
                    val helpers = amb.ajudantesList()
                    if (helpers.isEmpty()) {
                        Text("Somente o titular autorizado.", style = MaterialTheme.typography.bodyMedium, color = OrlaInkMuted)
                    } else {
                        helpers.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = OrlaInk, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }

            OutlinedTextField(
                value = obs,
                onValueChange = { obs = it },
                label = { Text("Observação da abordagem") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = StatusRegularGreenDark,
                    unfocusedBorderColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onSalvarLog(StatusFiscalizacao.REGULAR, obs) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = StatusRegularGreenDark
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("log_regular_button")
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Registrar Regular", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { onSalvarLog(StatusFiscalizacao.ADVERTENCIA, obs) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusWarningOrange,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("log_advertencia_button")
                ) {
                    Text("Advertir", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun FullScreenValidacaoVermelha(
    result: ValidacaoQrResult.Irregular,
    onDismiss: () -> Unit,
    onSalvarLog: (StatusFiscalizacao, String) -> Unit
) {
    var statusEscolhido by remember { mutableStateOf(StatusFiscalizacao.IRREGULAR) }
    var obs by remember { mutableStateOf(result.motivos.joinToString("; ")) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StatusIrregularRed)
            .padding(horizontal = 20.dp, vertical = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                    modifier = Modifier.testTag("close_validation_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Voltar")
                }
            }

            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Block,
                    contentDescription = "Irregular",
                    tint = StatusIrregularRed,
                    modifier = Modifier.size(62.dp)
                )
            }

            Text(
                text = "IRREGULAR",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White
            )
            Text(
                text = result.ambulante?.nome_titular ?: "Token ${result.tokenQr}",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Motivo(s) do bloqueio:",
                        style = MaterialTheme.typography.titleMedium,
                        color = StatusIrregularRedDark
                    )
                    result.motivos.forEach { motivo ->
                        Text(
                            text = "• $motivo",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = OrlaInk
                        )
                    }
                    result.ambulante?.let { amb ->
                        Spacer(Modifier.height(4.dp))
                        DetailRow("CPF (Mascarado)", amb.cpfMascarado())
                        DetailRow("Setor", amb.balneario_permitido)
                        DetailRow("Validade", amb.validade_licenca)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = statusEscolhido == StatusFiscalizacao.IRREGULAR,
                    onClick = { statusEscolhido = StatusFiscalizacao.IRREGULAR },
                    label = { Text("IRREGULAR") },
                    modifier = Modifier.height(48.dp)
                )
                FilterChip(
                    selected = statusEscolhido == StatusFiscalizacao.ADVERTENCIA,
                    onClick = { statusEscolhido = StatusFiscalizacao.ADVERTENCIA },
                    label = { Text("ADVERTÊNCIA") },
                    modifier = Modifier.height(48.dp)
                )
            }

            OutlinedTextField(
                value = obs,
                onValueChange = { obs = it },
                label = { Text("Relato da ocorrência") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = StatusIrregularRedDark,
                    unfocusedBorderColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { onSalvarLog(statusEscolhido, obs) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = StatusIrregularRedDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("log_irregular_button")
            ) {
                Text("Registrar Ocorrência com GPS", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = OrlaInkMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = OrlaInk)
    }
}

@Composable
private fun LogItemCard(log: LogFiscalizacaoEntity) {
    val badgeColor = when (StatusFiscalizacao.fromRaw(log.status)) {
        StatusFiscalizacao.REGULAR -> StatusRegularGreen
        StatusFiscalizacao.ADVERTENCIA -> StatusWarningOrange
        StatusFiscalizacao.IRREGULAR -> StatusIrregularRed
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = OrlaSurfaceWhite,
        border = BorderStroke(1.dp, OrlaOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(shape = RoundedCornerShape(8.dp), color = badgeColor) {
                Text(
                    text = log.status,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${log.token_qr} • ${formatTimeOnly(log.criado_em_ms)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = OrlaInk
                )
                if (log.observacao.isNotBlank()) {
                    Text(log.observacao, style = MaterialTheme.typography.bodyMedium, color = OrlaInkMuted, maxLines = 2)
                }
            }
            Icon(
                imageVector = if (log.synced) Icons.Filled.CloudDone else Icons.Filled.CloudUpload,
                contentDescription = if (log.synced) "Sincronizado" else "Pendente",
                tint = if (log.synced) StatusRegularGreen else StatusWarningOrange,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
