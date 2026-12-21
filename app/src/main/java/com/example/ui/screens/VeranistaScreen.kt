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
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.model.GrupoPedido
import com.example.data.model.HeatmapCluster
import com.example.data.model.OrlaConstants
import com.example.data.model.PingDemandaEntity
import com.example.ui.components.OrlaHeatmapCanvas
import com.example.ui.components.QrScannerPanel
import com.example.ui.theme.OrlaInk
import com.example.ui.theme.OrlaInkMuted
import com.example.ui.theme.OrlaNavy
import com.example.ui.theme.OrlaOutline
import com.example.ui.theme.OrlaSun
import com.example.ui.theme.OrlaSunContainer
import com.example.ui.theme.OrlaSurfaceWhite
import com.example.ui.theme.OrlaTeal
import com.example.ui.theme.StatusIrregularRed
import com.example.ui.theme.StatusIrregularRedBg
import com.example.ui.theme.StatusRegularGreen
import com.example.ui.theme.StatusRegularGreenBg
import com.example.util.GeoPointResult
import com.example.util.GpsStatus
import com.example.util.LocationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VeranistaScreen(
    cooldownUntilMs: Long,
    nowMs: Long,
    recentPings: List<PingDemandaEntity>,
    userGps: GeoPointResult?,
    gpsStatus: GpsStatus,
    buildClusters: (List<PingDemandaEntity>, String?) -> List<HeatmapCluster>,
    publicScanResult: AmbulanteEntity?,
    publicScanNotFound: String?,
    onRequestGps: () -> Unit,
    onEnviarPing: (CategoriaOrla, String) -> Unit,
    onConsultarQr: (String) -> Unit,
    onLimparQr: () -> Unit,
    onAbrirLogin: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var referencia by remember { mutableStateOf("") }
    var pendingCategoria by remember { mutableStateOf<CategoriaOrla?>(null) }
    var selectedCluster by remember { mutableStateOf<HeatmapCluster?>(null) }
    var hasAutoRequestedPermission by remember { mutableStateOf(false) }

    val clusters = remember(recentPings, nowMs / 30_000L) {
        buildClusters(recentPings, null)
    }

    val remainingMs = (cooldownUntilMs - nowMs).coerceAtLeast(0L)
    val inCooldown = remainingMs > 0L
    val mins = (remainingMs / 1000L) / 60L
    val secs = (remainingMs / 1000L) % 60L
    val progress = if (inCooldown) (remainingMs.toFloat() / OrlaConstants.COOLDOWN_MS.toFloat()).coerceIn(0f, 1f) else 0f

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.any { it }
        if (granted) {
            onRequestGps()
            pendingCategoria?.let { cat ->
                onEnviarPing(cat, referencia)
                referencia = ""
                pendingCategoria = null
            }
        } else {
            pendingCategoria = null
            onRequestGps()
        }
    }

    // Check / request real GPS permission when opening Veranista map
    LaunchedEffect(Unit) {
        if (LocationHelper.hasLocationPermission(context)) {
            onRequestGps()
        } else if (!hasAutoRequestedPermission) {
            hasAutoRequestedPermission = true
            locationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    fun requestGpsOrPermission() {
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
                            "Veranista • Mapa e Pedidos ao Vivo",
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
            ExtendedFloatingActionButton(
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
                    text = { Text("Mapa & Pedidos", fontWeight = FontWeight.Bold) },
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
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedTab == 0) {
                    // Live OpenStreetMap + Leaflet map centered on user's real GPS
                    OrlaHeatmapCanvas(
                        clusters = clusters,
                        selectedCluster = selectedCluster,
                        userGps = userGps,
                        gpsStatus = gpsStatus,
                        onClusterSelected = { selectedCluster = it },
                        onRequestCenterGps = { requestGpsOrPermission() },
                        mapHeight = 290.dp,
                        showHeatmapLegend = false
                    )

                    // Direct prompt if GPS permission is still required or disabled
                    if (gpsStatus == GpsStatus.PERMISSION_REQUIRED || gpsStatus == GpsStatus.GPS_DISABLED) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = OrlaSunContainer,
                            border = BorderStroke(1.5.dp, OrlaSun),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (gpsStatus == GpsStatus.PERMISSION_REQUIRED) {
                                        "Permita o GPS para mostrar sua posição real no mapa."
                                    } else {
                                        "Ative a localização do celular para enviar pedidos."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OrlaInk,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { requestGpsOrPermission() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = OrlaNavy,
                                        contentColor = OrlaSurfaceWhite
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("veranista_enable_gps_button")
                                ) {
                                    Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ativar GPS")
                                }
                            }
                        }
                    }

                    // Cooldown Banner when active
                    if (inCooldown) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = OrlaSunContainer,
                            border = BorderStroke(2.dp, OrlaSun),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Timer, contentDescription = null, tint = OrlaSun)
                                    Text(
                                        text = "Pedido ativo! Próximo em %02d:%02d".format(mins, secs),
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
                            }
                        }
                    }

                    // Optional Reference Input
                    OutlinedTextField(
                        value = referencia,
                        onValueChange = { if (it.length <= 120) referencia = it },
                        label = { Text("Referência opcional (onde você está)") },
                        placeholder = { Text("Ex.: Guarda-sol azul, perto da guarita 3") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = OrlaNavy)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("veranista_referencia_input")
                    )

                    // Grouped Quick-Call Sections (Comida, Bebida, Gelados & Praia)
                    GrupoSectionHeader(
                        icon = Icons.Filled.Restaurant,
                        title = GrupoPedido.COMIDA.titulo,
                        accent = Color(0xFFC2410C)
                    )
                    val comidas = CategoriaOrla.entries.filter { it.grupo == GrupoPedido.COMIDA }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        comidas.forEach { cat ->
                            CompactCategoryTile(
                                categoria = cat,
                                enabled = !inCooldown,
                                modifier = Modifier.weight(1f),
                                onClick = { triggerPing(cat) }
                            )
                        }
                    }

                    GrupoSectionHeader(
                        icon = Icons.Filled.LocalBar,
                        title = GrupoPedido.BEBIDA.titulo,
                        accent = OrlaTeal
                    )
                    val bebidas = CategoriaOrla.entries.filter { it.grupo == GrupoPedido.BEBIDA }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        bebidas.forEach { cat ->
                            WideCategoryTile(
                                categoria = cat,
                                subtitle = "Enviar alerta com sua posição GPS para ambulantes de bebida",
                                enabled = !inCooldown,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { triggerPing(cat) }
                            )
                        }
                    }

                    GrupoSectionHeader(
                        icon = Icons.Filled.BeachAccess,
                        title = GrupoPedido.PRAIA.titulo,
                        accent = OrlaNavy
                    )
                    val praia = CategoriaOrla.entries.filter { it.grupo == GrupoPedido.PRAIA }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        praia.forEach { cat ->
                            CompactCategoryTile(
                                categoria = cat,
                                enabled = !inCooldown,
                                modifier = Modifier.weight(1f),
                                onClick = { triggerPing(cat) }
                            )
                        }
                    }
                } else {
                    // Tab 2: Public QR Scanner (real CameraX + ML Kit)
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
                        subtitle = "Aponte a câmera para o crachá do ambulante ou digite o código abaixo.",
                        onTokenDetected = onConsultarQr
                    )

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
                                    text = "QR Code \"$token\" não encontrado. Peça ao fiscal ou à equipe para sincronizar a base em Login.",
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
private fun GrupoSectionHeader(icon: ImageVector, title: String, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = OrlaInk,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CompactCategoryTile(
    categoria: CategoriaOrla,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val (icon, accent, bg) = categoryStyle(categoria)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (enabled) OrlaSurfaceWhite else Color(0xFFECEFEF),
        border = BorderStroke(1.8.dp, if (enabled) accent else OrlaOutline),
        shadowElevation = if (enabled) 2.dp else 0.dp,
        modifier = modifier
            .height(98.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("ping_cat_${categoria.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (enabled) bg else Color(0xFFE0E5E8)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = categoria.label,
                    tint = if (enabled) accent else OrlaInkMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = categoria.shortLabel,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) OrlaInk else OrlaInkMuted,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun WideCategoryTile(
    categoria: CategoriaOrla,
    subtitle: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val (icon, accent, bg) = categoryStyle(categoria)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (enabled) OrlaSurfaceWhite else Color(0xFFECEFEF),
        border = BorderStroke(1.8.dp, if (enabled) accent else OrlaOutline),
        shadowElevation = if (enabled) 2.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("ping_cat_${categoria.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = categoria.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) OrlaInk else OrlaInkMuted,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = OrlaInkMuted
                )
            }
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
