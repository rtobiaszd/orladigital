package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AmbulanteEntity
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
import com.example.util.GeoPointResult
import com.example.util.GpsStatus
import com.example.util.LocationHelper
import com.example.util.QrCodeGenerator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmbulanteScreen(
    ambulantes: List<AmbulanteEntity>,
    activeAmbulanteId: String,
    recentPings: List<PingDemandaEntity>,
    userGps: GeoPointResult?,
    gpsStatus: GpsStatus,
    isBusy: Boolean,
    buildClusters: (List<PingDemandaEntity>, String?) -> List<HeatmapCluster>,
    onSelectAmbulante: (String) -> Unit,
    onRequestGps: () -> Unit,
    onSincronizarAgora: () -> Unit,
    onTrocarPerfil: () -> Unit
) {
    val context = LocalContext.current
    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> onRequestGps() }

    LaunchedEffect(Unit) {
        if (LocationHelper.hasLocationPermission(context)) {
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
                            activeAmbulante?.nome_titular ?: "Aguardando sincronização",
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
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Nenhum cadastro carregado ainda.",
                                style = MaterialTheme.typography.titleMedium,
                                color = OrlaInk
                            )
                            Text(
                                "Conecte sua conta Google em Login e sincronize para carregar os ambulantes cadastrados no Firestore.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OrlaInkMuted,
                                textAlign = TextAlign.Center
                            )
                            OutlinedButton(
                                onClick = onSincronizarAgora,
                                enabled = !isBusy,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sincronizar com Firestore")
                            }
                        }
                    }
                }

                if (selectedTab == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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

                    OrlaHeatmapCanvas(
                        clusters = clusters,
                        selectedCluster = selectedCluster,
                        userGps = userGps,
                        gpsStatus = gpsStatus,
                        onClusterSelected = { selectedCluster = it },
                        onRequestCenterGps = {
                            if (LocationHelper.hasLocationPermission(context)) {
                                onRequestGps()
                            } else {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        mapHeight = 360.dp,
                        showHeatmapLegend = true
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
                            onClick = onSincronizarAgora,
                            enabled = !isBusy,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sync_heatmap_button")
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sincronizar")
                        }
                    }
                } else if (activeAmbulante != null) {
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
