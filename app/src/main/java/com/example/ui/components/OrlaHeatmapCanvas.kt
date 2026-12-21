package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.HeatmapCluster
import com.example.ui.theme.HeatOrange
import com.example.ui.theme.HeatRed
import com.example.ui.theme.HeatYellow
import com.example.ui.theme.OrlaInk
import com.example.ui.theme.OrlaNavy
import com.example.ui.theme.OrlaOutline
import com.example.ui.theme.OrlaSun
import com.example.ui.theme.OrlaSunContainer
import com.example.ui.theme.OrlaSurfaceWhite
import com.example.ui.theme.OrlaTeal
import com.example.ui.theme.StatusRegularGreen
import com.example.util.GeoPointResult
import com.example.util.GpsStatus
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

private const val LOCAL_MAP_HOST = "appassets.orladigital.app"
private const val LOCAL_MAP_URL = "https://$LOCAL_MAP_HOST/map.html"

private class NestedScrollWebView(context: Context) : WebView(context) {
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.onTouchEvent(event)
    }
}

private class OrlaMapJsBridge(
    private val onSelectCell: (String) -> Unit,
    private val onMapReady: () -> Unit,
    private val onFirstTileLoaded: () -> Unit,
    private val onError: (String) -> Unit
) {
    @JavascriptInterface
    fun onClusterClick(cellKey: String) = onSelectCell(cellKey)

    @JavascriptInterface
    fun notifyReady() = onMapReady()

    @JavascriptInterface
    fun notifyTileLoaded() = onFirstTileLoaded()

    @JavascriptInterface
    fun notifyError(message: String) = onError(message)
}

private fun serveLocalLeafletAsset(context: Context, url: String): WebResourceResponse? {
    val cleanPath = url.substringBefore("?").substringBefore("#")
    val (assetPath, mimeType) = when {
        cleanPath == LOCAL_MAP_URL -> "leaflet/map.html" to "text/html"
        cleanPath == "https://$LOCAL_MAP_HOST/leaflet.js" -> "leaflet/leaflet.js" to "application/javascript"
        cleanPath == "https://$LOCAL_MAP_HOST/leaflet.css" -> "leaflet/leaflet.css" to "text/css"
        else -> return null
    }
    return runCatching {
        val stream = context.assets.open(assetPath)
        WebResourceResponse(mimeType, "UTF-8", stream)
    }.getOrNull()
}

private fun isValidCoordinate(gps: GeoPointResult?): Boolean {
    if (gps == null) return false
    return !(abs(gps.lat) < 0.01 && abs(gps.lng) < 0.01)
}

/**
 * Interactive OpenStreetMap / CartoDB + bundled Leaflet 1.9.4 map served cleanly from local assets
 * via shouldInterceptRequest (no inline 160KB strings, no forced hardware layer clipping issues).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OrlaHeatmapCanvas(
    clusters: List<HeatmapCluster>,
    selectedCluster: HeatmapCluster?,
    userGps: GeoPointResult?,
    gpsStatus: GpsStatus,
    onClusterSelected: (HeatmapCluster?) -> Unit,
    onRequestCenterGps: () -> Unit,
    modifier: Modifier = Modifier,
    mapHeight: Dp = 320.dp,
    showHeatmapLegend: Boolean = true
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isMapReady by remember { mutableStateOf(false) }
    var hasLoadedTiles by remember { mutableStateOf(false) }
    var errorDetail by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    val validGps = if (isValidCoordinate(userGps)) userGps else null

    val clustersRef = remember { mutableStateOf(clusters) }
    clustersRef.value = clusters

    val clustersJson = remember(clusters) {
        JSONArray().apply {
            clusters.forEach { c ->
                put(
                    JSONObject().apply {
                        put("key", c.cellKey)
                        put("lat", c.lat)
                        put("lng", c.lng)
                        put("count", c.count)
                        put(
                            "summary",
                            c.categorias.entries.joinToString(" • ") { "${it.key}: ${it.value}" }
                        )
                    }
                )
            }
        }.toString()
    }

    // Push updated clusters & real GPS coordinates whenever ready or updated
    LaunchedEffect(isMapReady, clustersJson, validGps, reloadNonce) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!isMapReady) return@LaunchedEffect
        val hasGps = validGps != null
        val gpsLat = validGps?.lat ?: 0.0
        val gpsLng = validGps?.lng ?: 0.0
        val acc = validGps?.accuracyMeters ?: 20f
        val safeJson = JSONObject.quote(clustersJson)
        wv.evaluateJavascript(
            "window.updateOrlaMap && window.updateOrlaMap($safeJson, $hasGps, $gpsLat, $gpsLng, $acc);",
            null
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(mapHeight)
                .border(1.5.dp, OrlaOutline, RoundedCornerShape(14.dp))
                .clipToBounds()
                .background(Color(0xFFEEF2F4))
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    NestedScrollWebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(AndroidColor.parseColor("#EEF2F4"))
                        // Do NOT force LAYER_TYPE_HARDWARE inside Compose — breaks rendering in emulators
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false

                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadsImagesAutomatically = true
                        settings.blockNetworkImage = false
                        settings.blockNetworkLoads = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        settings.userAgentString = "${settings.userAgentString} OrlaDigital/1.0"

                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean = true
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val url = request?.url?.toString() ?: return null
                                return serveLocalLeafletAsset(ctx, url)
                                    ?: super.shouldInterceptRequest(view, request)
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val host = request?.url?.host
                                return host != LOCAL_MAP_HOST
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                view?.evaluateJavascript(
                                    "window.invalidateOrlaSize && window.invalidateOrlaSize();",
                                    null
                                )
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    post {
                                        errorDetail = error?.description?.toString()
                                            ?: "Erro ao abrir o mapa."
                                    }
                                }
                            }
                        }

                        addJavascriptInterface(
                            OrlaMapJsBridge(
                                onSelectCell = { key ->
                                    post {
                                        val match = clustersRef.value.firstOrNull { it.cellKey == key }
                                        onClusterSelected(match)
                                    }
                                },
                                onMapReady = {
                                    post { isMapReady = true }
                                },
                                onFirstTileLoaded = {
                                    post {
                                        hasLoadedTiles = true
                                        errorDetail = null
                                    }
                                },
                                onError = { msg ->
                                    post {
                                        if (!hasLoadedTiles) {
                                            errorDetail = msg
                                        }
                                    }
                                }
                            ),
                            "OrlaBridge"
                        )

                        loadUrl(LOCAL_MAP_URL)
                        webViewRef = this
                    }
                },
                update = { wv ->
                    val lastNonce = wv.tag as? Int
                    if (lastNonce != null && lastNonce != reloadNonce) {
                        isMapReady = false
                        hasLoadedTiles = false
                        errorDetail = null
                        wv.loadUrl(LOCAL_MAP_URL)
                    }
                    wv.tag = reloadNonce
                }
            )

            // Loading badge until the very first tile actually renders
            if (!hasLoadedTiles && errorDetail == null) {
                Surface(
                    color = OrlaSurfaceWhite.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OrlaOutline),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.5.dp,
                            color = OrlaNavy
                        )
                        Text(
                            text = "Carregando mapa...",
                            style = MaterialTheme.typography.labelMedium,
                            color = OrlaInk
                        )
                    }
                }
            }

            // Explicit error banner showing exact reason + retry button
            errorDetail?.let { reason ->
                if (!hasLoadedTiles) {
                    Surface(
                        color = OrlaSunContainer,
                        border = BorderStroke(1.5.dp, OrlaSun),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = OrlaSun
                            )
                            Text(
                                text = reason,
                                style = MaterialTheme.typography.bodyMedium,
                                color = OrlaInk,
                                textAlign = TextAlign.Center
                            )
                            TextButton(
                                onClick = {
                                    errorDetail = null
                                    reloadNonce++
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = OrlaNavy),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("map_retry_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Recarregar Mapa", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Top-left live GPS status pill
            val statusText = when (gpsStatus) {
                GpsStatus.ACTIVE -> {
                    val acc = validGps?.accuracyMeters?.toInt()
                    if (validGps == null) "Aguardando GPS..."
                    else if (acc != null && acc > 0) "GPS real (±${acc}m)" else "GPS real ativo"
                }
                GpsStatus.SEARCHING -> "Buscando seu GPS..."
                GpsStatus.PERMISSION_REQUIRED -> "Permita o GPS"
                GpsStatus.GPS_DISABLED -> "GPS desligado"
                GpsStatus.UNAVAILABLE -> "Sem sinal GPS"
                GpsStatus.INITIALIZING -> "Iniciando GPS..."
            }
            val dotColor = when (gpsStatus) {
                GpsStatus.ACTIVE -> if (validGps != null) StatusRegularGreen else OrlaTeal
                GpsStatus.SEARCHING, GpsStatus.INITIALIZING -> OrlaTeal
                GpsStatus.PERMISSION_REQUIRED, GpsStatus.GPS_DISABLED, GpsStatus.UNAVAILABLE -> OrlaSun
            }

            Surface(
                color = OrlaSurfaceWhite.copy(alpha = 0.96f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, OrlaOutline),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = dotColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = OrlaInk,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Top-right recenter / request real GPS button (48dp touch target)
            Surface(
                shape = CircleShape,
                color = OrlaSurfaceWhite,
                shadowElevation = 3.dp,
                border = BorderStroke(1.dp, OrlaNavy.copy(alpha = 0.35f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                IconButton(
                    onClick = {
                        onRequestCenterGps()
                        val target = validGps ?: return@IconButton
                        webViewRef?.evaluateJavascript(
                            "window.centerOrlaMap && window.centerOrlaMap(${target.lat}, ${target.lng}, 16);",
                            null
                        )
                    },
                    modifier = Modifier.testTag("map_recenter_gps")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MyLocation,
                        contentDescription = "Centralizar no meu GPS real",
                        tint = OrlaTeal
                    )
                }
            }

            // Bottom legend bar
            Surface(
                color = OrlaSurfaceWhite.copy(alpha = 0.96f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, OrlaOutline),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 10.dp, start = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(Color(0xFF0E7490), "Você")
                    if (showHeatmapLegend) {
                        LegendDot(HeatYellow, "1")
                        LegendDot(HeatOrange, "2–3")
                        LegendDot(HeatRed, "4+")
                    } else if (clusters.isNotEmpty()) {
                        LegendDot(HeatOrange, "Pedidos")
                    }
                }
            }
        }

        // Coordinate readout under map
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (validGps != null) {
                "Sua posição GPS: %.5f, %.5f".format(validGps.lat, validGps.lng)
            } else {
                when (gpsStatus) {
                    GpsStatus.PERMISSION_REQUIRED -> "Toque em \"Ativar GPS\" ou no alvo do mapa para mostrar sua posição real."
                    GpsStatus.GPS_DISABLED -> "Ligue a localização do aparelho para exibir sua posição no mapa."
                    GpsStatus.UNAVAILABLE -> "Sem sinal GPS no momento. Vá a um local aberto e toque no alvo."
                    else -> "Obtendo sua posição GPS real..."
                }
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Selected cluster detail card
        selectedCluster?.let { cluster ->
            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = OrlaSurfaceWhite,
                border = BorderStroke(1.5.dp, OrlaNavy)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${cluster.count} pedido(s) neste setor (~80m)",
                            style = MaterialTheme.typography.titleMedium,
                            color = OrlaNavy
                        )
                        Text(
                            text = "%.5f, %.5f".format(cluster.lat, cluster.lng),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = cluster.categorias.entries.joinToString(" • ") { "${it.key}: ${it.value}" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = OrlaInk
                    )
                    if (cluster.referencias.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Referências: ${cluster.referencias.joinToString(" | ")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = OrlaInk
        )
    }
}
