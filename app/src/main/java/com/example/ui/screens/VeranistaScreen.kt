package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Icecream
import androidx.compose.material.icons.filled.LocalBar
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AmbulanteEntity
import com.example.data.model.CategoriaOrla
import com.example.data.model.OrlaConstants
import com.example.ui.components.QrScannerPanel
import com.example.ui.theme.OrlaInk
import com.example.ui.theme.OrlaInkMuted
import com.example.ui.theme.OrlaNavy
import com.example.ui.theme.OrlaOutline
import com.example.ui.theme.OrlaSun
import com.example.ui.theme.OrlaSunContainer
import com.example.ui.theme.OrlaSurfaceWhite
import com.example.ui.theme.StatusIrregularRed
import com.example.ui.theme.StatusIrregularRedBg
import com.example.ui.theme.StatusRegularGreen
import com.example.ui.theme.StatusRegularGreenBg
import com.example.util.LocationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VeranistaScreen(
    cooldownUntilMs: Long,
    nowMs: Long,
    publicScanResult: AmbulanteEntity?,
    publicScanNotFound: String?,
    onEnviarPing: (CategoriaOrla, String) -> Unit,
    onConsultarQr: (String) -> Unit,
    onLimparQr: () -> Unit,
    onAbrirLogin: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var referencia by remember { mutableStateOf("") }
    var pendingCategoria by remember { mutableStateOf<CategoriaOrla?>(null) }

    val remainingMs = (cooldownUntilMs - nowMs).coerceAtLeast(0L)
    val inCooldown = remainingMs > 0L
    val mins = (remainingMs / 1000L) / 60L
    val secs = (remainingMs / 1000L) % 60L
    val progress = if (inCooldown) (remainingMs.toFloat() / OrlaConstants.COOLDOWN_MS.toFloat()).coerceIn(0f, 1f) else 0f

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        pendingCategoria?.let { cat ->
            onEnviarPing(cat, referencia)
            referencia = ""
            pendingCategoria = null
        }
    }

    fun triggerPing(cat: CategoriaOrla) {
        if (LocationHelper.hasLocationPermission(context)) {
            onEnviarPing(cat, referencia)
            referencia = ""
        } else {
            pendingCategoria = cat
            locationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Orla Digital", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Veranista • Matinhos/PR",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD5EAF2)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = OrlaNavy,
                    titleContentColor = OrlaSurfaceWhite
                )
            )
        },
        floatingActionButton = {
            androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = onAbrirLogin,
                containerColor = OrlaNavy,
                contentColor = OrlaSurfaceWhite,
                icon = {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null
                    )
                },
                text = {
                    Text("Login", fontWeight = FontWeight.Bold)
                },
                modifier = Modifier.testTag("veranista_login_fab")
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 600.dp)
                .background(MaterialTheme.colorScheme.background)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Pedir na Areia", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Filled.BeachAccess, contentDescription = null) },
                    modifier = Modifier.testTag("veranista_tab_pedir")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Ler QR Público", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null) },
                    modifier = Modifier.testTag("veranista_tab_qr")
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (selectedTab == 0) {
                    // Cooldown Banner when active
                    if (inCooldown) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = OrlaSunContainer,
                            border = BorderStroke(2.dp, OrlaSun),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Timer, contentDescription = null, tint = OrlaSun)
                                    Text(
                                        text = "Pedido enviado! Próximo em %02d:%02d".format(mins, secs),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = OrlaInk
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(99.dp)),
                                    color = OrlaSun,
                                    trackColor = OrlaSurfaceWhite
                                )
                                Text(
                                    text = "A trava de 15 min evita pedidos duplicados e mantém o mapa de calor preciso.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OrlaInkMuted
                                )
                            }
                        }
                    }

                    // Optional Reference Input
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OrlaSurfaceWhite,
                        border = BorderStroke(1.dp, OrlaOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Onde você está na faixa de areia?",
                                style = MaterialTheme.typography.titleMedium,
                                color = OrlaInk
                            )
                            OutlinedTextField(
                                value = referencia,
                                onValueChange = { if (it.length <= 120) referencia = it },
                                label = { Text("Referência opcional") },
                                placeholder = { Text("Ex.: Guarda-sol azul, perto da guarita 3") },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = OrlaNavy)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("veranista_referencia_input")
                            )
                        }
                    }

                    Text(
                        text = "Toque no que você procura (1 toque):",
                        style = MaterialTheme.typography.titleMedium,
                        color = OrlaInk
                    )

                    // 2x3 1-touch Request Grid
                    val categorias = CategoriaOrla.entries
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        for (rowIndex in 0 until 3) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                for (colIndex in 0 until 2) {
                                    val cat = categorias[rowIndex * 2 + colIndex]
                                    CategoryTile(
                                        categoria = cat,
                                        enabled = !inCooldown,
                                        modifier = Modifier.weight(1f),
                                        onClick = { triggerPing(cat) }
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = OrlaSurfaceWhite,
                        border = BorderStroke(1.dp, OrlaOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Seu pedido aparece por 20 min no mapa de calor dos ambulantes licenciados próximos. Sem login obrigatório para usar no modo local.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OrlaInkMuted,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    // Tab 2: Public QR Scanner
                    Text(
                        text = "Confira a licença do ambulante",
                        style = MaterialTheme.typography.titleLarge,
                        color = OrlaInk
                    )
                    Text(
                        text = "Por privacidade, a leitura pública exibe apenas nome fantasia, setor e selo da Vigilância Sanitária.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OrlaInkMuted
                    )

                    QrScannerPanel(
                        title = "Leitor Público de QR Code",
                        subtitle = "Aponte para o crachá do ambulante ou use um token de teste abaixo.",
                        onTokenDetected = onConsultarQr
                    )

                    // Public Scan Result
                    publicScanResult?.let { amb ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (amb.vigilancia_sanitaria_ok) StatusRegularGreenBg else StatusIrregularRedBg,
                            border = BorderStroke(
                                2.dp,
                                if (amb.vigilancia_sanitaria_ok) StatusRegularGreen else StatusIrregularRed
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (amb.vigilancia_sanitaria_ok) Icons.Filled.VerifiedUser else Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = if (amb.vigilancia_sanitaria_ok) StatusRegularGreen else StatusIrregularRed,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Column {
                                        Text(
                                            text = amb.nomeFantasiaPublico(),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = OrlaInk
                                        )
                                        Text(
                                            text = "Setor: ${amb.balneario_permitido}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = OrlaInkMuted
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (amb.vigilancia_sanitaria_ok) StatusRegularGreen else StatusIrregularRed
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (amb.vigilancia_sanitaria_ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = OrlaSurfaceWhite,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (amb.vigilancia_sanitaria_ok) {
                                                "Vigilância Sanitária: APROVADO"
                                            } else {
                                                "Vigilância Sanitária: PENDENTE"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = OrlaSurfaceWhite
                                        )
                                    }
                                }
                                TextButton(onClick = onLimparQr, modifier = Modifier.align(Alignment.End)) {
                                    Text("Limpar leitura")
                                }
                            }
                        }
                    }

                    publicScanNotFound?.let { token ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = StatusIrregularRedBg,
                            border = BorderStroke(1.5.dp, StatusIrregularRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = StatusIrregularRed)
                                Text(
                                    text = "QR Code \"$token\" não encontrado na base local. Tente Popular Dados Demo na tela inicial.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OrlaInk
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTile(
    categoria: CategoriaOrla,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val (icon, accent, bg) = categoryStyle(categoria)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (enabled) OrlaSurfaceWhite else Color(0xFFECEFEF),
        border = BorderStroke(2.dp, if (enabled) accent else OrlaOutline),
        shadowElevation = if (enabled) 2.dp else 0.dp,
        modifier = modifier
            .height(124.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("ping_cat_${categoria.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (enabled) bg else Color(0xFFE0E5E8)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = categoria.label,
                    tint = if (enabled) accent else OrlaInkMuted,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = categoria.shortLabel,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) OrlaInk else OrlaInkMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun categoryStyle(categoria: CategoriaOrla): Triple<ImageVector, Color, Color> = when (categoria) {
    CategoriaOrla.MILHO_VERDE -> Triple(Icons.Filled.Grass, Color(0xFFB36B00), Color(0xFFFFF1C2))
    CategoriaOrla.PASTEL -> Triple(Icons.Filled.Restaurant, Color(0xFFC2410C), Color(0xFFFFE5D6))
    CategoriaOrla.QUEIJO_COALHO -> Triple(Icons.Filled.LocalFireDepartment, Color(0xFFB45309), Color(0xFFFEF0D5))
    CategoriaOrla.AGUA_DE_COCO -> Triple(Icons.Filled.LocalBar, Color(0xFF0E7490), Color(0xFFCFFAFE))
    CategoriaOrla.PICOLE_ACAI -> Triple(Icons.Filled.Icecream, Color(0xFF7E22CE), Color(0xFFF3E8FF))
    CategoriaOrla.CADEIRA_GUARDA_SOL -> Triple(Icons.Filled.BeachAccess, Color(0xFF063B52), Color(0xFFD6ECF5))
}
