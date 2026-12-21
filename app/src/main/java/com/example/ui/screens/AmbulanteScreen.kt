package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AmbulanteEntity
import com.example.data.model.CategoriaOrla
import com.example.data.model.HeatmapCluster
import com.example.data.model.PingDemandaEntity
import com.example.ui.components.OrlaHeatmapCanvas
import com.example.ui.theme.OrlaInk
import com.example.ui.theme.OrlaInkMuted
import com.example.ui.theme.OrlaNavy
import com.example.ui.theme.OrlaOutline
import com.example.ui.theme.OrlaSurfaceWhite
import com.example.ui.theme.OrlaTeal
import com.example.ui.theme.StatusIrregularRed
import com.example.ui.theme.StatusIrregularRedBg
import com.example.ui.theme.StatusRegularGreen
import com.example.ui.theme.StatusRegularGreenBg
import com.example.util.QrCodeGenerator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmbulanteScreen(
    ambulantes: List<AmbulanteEntity>,
    activeAmbulanteId: String,
    recentPings: List<PingDemandaEntity>,
    userGps: com.example.util.GeoPointResult?,
    buildClusters: (List<PingDemandaEntity>, String?) -> List<HeatmapCluster>,
    onSelectAmbulante: (String) -> Unit,
    onSimularPing: (CategoriaOrla) -> Unit,
    onRequestGps: () -> Unit,
    onPopularDemo: () -> Unit,
    onTrocarPerfil: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val locationLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onRequestGps()
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (com.example.util.LocationHelper.hasLocationPermission(context)) {
            onRequestGps()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var filterOnlyMyCategory by remember { mutableStateOf(false) }
    var selectedCluster by remember { mutableStateOf<HeatmapCluster?>(null) }

    val activeAmbulante = ambulantes.firstOrNull { it.id == activeAmbulanteId } ?: ambulantes.firstOrNull()
    val categoryFilter = if (filterOnlyMyCategory) activeAmbulante?.categoria else null
    val clusters = remember(recentPings, categoryFilter) {
        buildClusters(recentPings, categoryFilter)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Ambulante", style = MaterialTheme.typography.titleLarge)
                        Text(
                            activeAmbulante?.nome_titular ?: "Sem cadastro selecionado",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCDEFF3)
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
                    containerColor = OrlaTeal,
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
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Mapa de Calor", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Filled.Map, contentDescription = null) },
                    modifier = Modifier.testTag("ambulante_tab_heatmap")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Carteirinha", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Filled.Badge, contentDescription = null) },
                    modifier = Modifier.testTag("ambulante_tab_carteirinha")
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Vendor Selector Row
                if (ambulantes.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ambulantes.forEach { amb ->
                            FilterChip(
                                selected = activeAmbulante?.id == amb.id,
                                onClick = { onSelectAmbulante(amb.id) },
                                label = {
                                    Text("${amb.token_qr} • ${amb.categoria}")
                                },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OrlaSurfaceWhite,
                        border = BorderStroke(1.5.dp, OrlaOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "Nenhum ambulante carregado ainda.",
                                style = MaterialTheme.typography.titleMedium,
                                color = OrlaInk
                            )
                            OutlinedButton(onClick = onPopularDemo) {
                                Text("Popular Dados Demo")
                            }
                        }
                    }
                }

                if (selectedTab == 0) {
                    // Heatmap Filter Chips + Simulate Ping action
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !filterOnlyMyCategory,
                                onClick = { filterOnlyMyCategory = false; selectedCluster = null },
                                label = { Text("Todas (${recentPings.size})") },
                                modifier = Modifier.height(48.dp)
                            )
                            activeAmbulante?.let { amb ->
                                FilterChip(
                                    selected = filterOnlyMyCategory,
                                    onClick = { filterOnlyMyCategory = true; selectedCluster = null },
                                    label = { Text(amb.categoria) },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                    }

                    OrlaHeatmapCanvas(
                        clusters = clusters,
                        selectedCluster = selectedCluster,
                        userGps = userGps,
                        onClusterSelected = { selectedCluster = it },
                        onRequestCenterGps = {
                            if (com.example.util.LocationHelper.hasLocationPermission(context)) {
                                onRequestGps()
                            } else {
                                locationLauncher.launch(
                                    arrayOf(
                                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                                        android.Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Janela ativa: últimos 20 min • ${clusters.size} célula(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = OrlaInkMuted
                        )
                        OutlinedButton(
                            onClick = {
                                val cat = CategoriaOrla.fromLabel(activeAmbulante?.categoria)
                                onSimularPing(cat)
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("simular_ping_button")
                        ) {
                            Icon(Icons.Filled.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Simular Ping")
                        }
                    }
                } else if (activeAmbulante != null) {
                    // Tab 2: Digital Badge with ZXing QR Code
                    CarteirinhaDigitalCard(ambulante = activeAmbulante)
                }
            }
        }
    }
}

@Composable
private fun CarteirinhaDigitalCard(ambulante: AmbulanteEntity) {
    val isRegular = ambulante.isRegular()
    val qrBitmap = remember(ambulante.token_qr) {
        QrCodeGenerator.generateBitmap(ambulante.token_qr, 520)
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = OrlaSurfaceWhite,
        border = BorderStroke(2.5.dp, if (isRegular) StatusRegularGreen else StatusIrregularRed),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isRegular) StatusRegularGreen else StatusIrregularRed,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (isRegular) Icons.Filled.VerifiedUser else Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = OrlaSurfaceWhite
                        )
                        Text(
                            text = if (isRegular) "LICENÇA REGULAR" else "LICENÇA IRREGULAR",
                            style = MaterialTheme.typography.titleMedium,
                            color = OrlaSurfaceWhite
                        )
                    }
                    Text(
                        text = ambulante.token_qr,
                        style = MaterialTheme.typography.labelMedium,
                        color = OrlaSurfaceWhite
                    )
                }
            }

            // QR Code Bitmap
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(2.dp, OrlaOutline),
                modifier = Modifier.size(210.dp)
            ) {
                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "QR Code ${ambulante.token_qr}",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(ambulante.token_qr, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }

            Text(
                text = ambulante.nome_titular,
                style = MaterialTheme.typography.headlineMedium,
                color = OrlaInk,
                textAlign = TextAlign.Center
            )
            Text(
                text = "${ambulante.categoria} • ${ambulante.balneario_permitido}",
                style = MaterialTheme.typography.bodyLarge,
                color = OrlaInkMuted,
                textAlign = TextAlign.Center
            )

            // Validity & Sanitary Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InfoBox(
                    label = "Validade",
                    value = ambulante.validade_licenca,
                    accent = if (ambulante.isValidadeVigente()) StatusRegularGreen else StatusIrregularRed,
                    modifier = Modifier.weight(1f)
                )
                InfoBox(
                    label = "Vigilância",
                    value = if (ambulante.vigilancia_sanitaria_ok) "OK" else "Pendente",
                    accent = if (ambulante.vigilancia_sanitaria_ok) StatusRegularGreen else StatusIrregularRed,
                    modifier = Modifier.weight(1f)
                )
            }

            // Helpers list
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isRegular) StatusRegularGreenBg else StatusIrregularRedBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.People, contentDescription = null, tint = OrlaNavy, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Ajudantes Autorizados (máx. 2)",
                            style = MaterialTheme.typography.labelLarge,
                            color = OrlaNavy
                        )
                    }
                    val helpers = ambulante.ajudantesList()
                    if (helpers.isEmpty()) {
                        Text("Nenhum ajudante cadastrado.", style = MaterialTheme.typography.bodyMedium, color = OrlaInkMuted)
                    } else {
                        helpers.forEach { h ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusRegularGreen, modifier = Modifier.size(16.dp))
                                Text(h, style = MaterialTheme.typography.bodyMedium, color = OrlaInk, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF3F7F8),
        border = BorderStroke(1.dp, OrlaOutline)
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = OrlaInkMuted)
            Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}
