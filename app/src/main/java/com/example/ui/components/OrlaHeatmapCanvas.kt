package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.MotionEvent
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.HeatmapCluster
import com.example.data.model.OrlaConstants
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
    private val onTilesFailed: () -> Unit
) {
    @JavascriptInterface
    fun onClusterClick(cellKey: String) = onSelectCell(cellKey)

    @JavascriptInterface
    fun notifyReady() = onMapReady()

    @JavascriptInterface
    fun notifyTileLoaded() = onFirstTileLoaded()

    @JavascriptInterface
    fun notifyTilesFailed() = onTilesFailed()
}

private fun loadBundledLeafletHtml(
    context: Context,
    initialLat: Double,
    initialLng: Double,
    initialZoom: Int
): String {
    val css = runCatching {
        context.assets.open("leaflet/leaflet.css").bufferedReader().use { it.readText() }
    }.getOrDefault("")
    val js = runCatching {
        context.assets.open("leaflet/leaflet.js").bufferedReader().use { it.readText() }
    }.getOrDefault("")

    return """
<!DOCTYPE html>
<html lang="pt-BR">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <style>$css</style>
  <style>
    html, body, #map {
      height: 100%; width: 100%; margin: 0; padding: 0;
      background: #dcebf0;
      overflow: hidden;
      -webkit-user-select: none;
      user-select: none;
    }
    .leaflet-control-attribution {
      font-size: 9px !important;
      background: rgba(255,255,255,0.88) !important;
      padding: 1px 4px !important;
    }
    .leaflet-control-zoom {
      margin-bottom: 44px !important;
      margin-right: 10px !important;
    }
    .cluster-pill {
      display: flex; align-items: center; justify-content: center;
      width: 34px; height: 34px; border-radius: 999px;
      color: #ffffff; font-family: sans-serif; font-weight: 800; font-size: 14px;
      border: 2.5px solid #ffffff; box-shadow: 0 2px 6px rgba(0,0,0,0.35);
    }
    .gps-pulse-wrap {
      position: relative; width: 22px; height: 22px;
      display: flex; align-items: center; justify-content: center;
    }
    .gps-pulse-ring {
      position: absolute; width: 32px; height: 32px; border-radius: 999px;
      background: rgba(14, 116, 144, 0.25);
      animation: orlaPulse 1.8s ease-out infinite;
    }
    .gps-pulse-dot {
      position: relative; width: 16px; height: 16px; border-radius: 999px;
      background: #0e7490; border: 3px solid #ffffff;
      box-shadow: 0 2px 6px rgba(0,0,0,0.35);
    }
    @keyframes orlaPulse {
      0% { transform: scale(0.7); opacity: 0.9; }
      100% { transform: scale(1.65); opacity: 0; }
    }
  </style>
</head>
<body>
  <div id="map"></div>
  <script>$js</script>
  <script>
    (function() {
      if (typeof L === 'undefined') {
        if (window.OrlaBridge) window.OrlaBridge.notifyTilesFailed();
        return;
      }

      var map = L.map('map', {
        zoomControl: false,
        tap: true,
        touchZoom: true,
        dragging: true
      }).setView([$initialLat, $initialLng], $initialZoom);

      L.control.zoom({ position: 'bottomright' }).addTo(map);

      var tileLoadedCount = 0;
      var tileErrorCount = 0;
      var usingFallback = false;

      var primaryLayer = L.tileLayer('https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png', {
        subdomains: 'abcd',
        maxZoom: 20,
        attribution: '&copy; OSM &copy; CARTO'
      });

      var fallbackLayer = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 19,
        attribution: '&copy; OpenStreetMap'
      });

      function onLoaded() {
        tileLoadedCount++;
        if (tileLoadedCount === 1 && window.OrlaBridge) {
          window.OrlaBridge.notifyTileLoaded();
        }
      }

      function onPrimaryError() {
        tileErrorCount++;
        if (!usingFallback && tileLoadedCount === 0 && tileErrorCount >= 2) {
          usingFallback = true;
          map.removeLayer(primaryLayer);
          fallbackLayer.on('tileload', onLoaded);
          fallbackLayer.on('tileerror', function() {
            if (tileLoadedCount === 0 && window.OrlaBridge) {
              window.OrlaBridge.notifyTilesFailed();
            }
          });
          fallbackLayer.addTo(map);
        }
      }

      primaryLayer.on('tileload', onLoaded);
      primaryLayer.on('tileerror', onPrimaryError);
      primaryLayer.addTo(map);

      var clusterLayer = L.layerGroup().addTo(map);
      var gpsMarker = null;
      var gpsCircle = null;
      var hasAutoCenteredOnRealGps = false;

      window.invalidateOrlaSize = function() {
        setTimeout(function() { map.invalidateSize(true); }, 100);
        setTimeout(function() { map.invalidateSize(true); }, 350);
      };

      window.centerOrlaMap = function(tLat, tLng, zoom) {
        map.invalidateSize(false);
        map.setView([tLat, tLng], zoom || 17, { animate: true });
      };

      window.updateOrlaMap = function(jsonStr, hasGps, gpsLat, gpsLng, accuracyM) {
        clusterLayer.clearLayers();
        var items = [];
        try { items = JSON.parse(jsonStr || '[]'); } catch(e) {}

        items.forEach(function(c) {
          var color = c.count >= 4 ? '#D62828' : (c.count >= 2 ? '#F26419' : '#B88600');
          var fill = c.count >= 4 ? '#D62828' : (c.count >= 2 ? '#F26419' : '#F5B700');

          L.circle([c.lat, c.lng], {
            radius: 45,
            color: '#ffffff',
            weight: 2,
            fillColor: fill,
            fillOpacity: 0.42
          }).on('click', function() {
            if (window.OrlaBridge) window.OrlaBridge.onClusterClick(c.key);
          }).addTo(clusterLayer);

          var icon = L.divIcon({
            className: '',
            html: '<div class="cluster-pill" style="background:' + color + '">' + c.count + '</div>',
            iconSize: [34, 34],
            iconAnchor: [17, 17]
          });
          L.marker([c.lat, c.lng], { icon: icon })
            .on('click', function() {
              if (window.OrlaBridge) window.OrlaBridge.onClusterClick(c.key);
            })
            .addTo(clusterLayer);
        });

        if (gpsMarker) { map.removeLayer(gpsMarker); gpsMarker = null; }
        if (gpsCircle) { map.removeLayer(gpsCircle); gpsCircle = null; }

        if (hasGps) {
          var radius = Math.max(12, Math.min(accuracyM || 20, 120));
          gpsCircle = L.circle([gpsLat, gpsLng], {
            radius: radius,
            color: '#0e7490',
            weight: 1.5,
            fillColor: '#0e7490',
            fillOpacity: 0.14
          }).addTo(map);

          gpsMarker = L.marker([gpsLat, gpsLng], {
            icon: L.divIcon({
              className: '',
              html: '<div class="gps-pulse-wrap"><div class="gps-pulse-ring"></div><div class="gps-pulse-dot"></div></div>',
              iconSize: [22, 22],
              iconAnchor: [11, 11]
            })
          }).bindPopup('Você está aqui (GPS real)').addTo(map);

          if (!hasAutoCenteredOnRealGps) {
            hasAutoCenteredOnRealGps = true;
            map.setView([gpsLat, gpsLng], 17, { animate: false });
          }
        }
      };

      // Force layout measurements so WebView never renders blank tiles
      window.invalidateOrlaSize();
      setTimeout(function() {
        if (tileLoadedCount === 0 && window.OrlaBridge) {
          window.OrlaBridge.notifyTilesFailed();
        }
      }, 9000);

      if (window.OrlaBridge) window.OrlaBridge.notifyReady();
    })();
  </script>
</body>
</html>
    """.trimIndent()
}

/**
 * Interactive offline-bundled Leaflet.js + OpenStreetMap/CartoDB map showing real GPS position
 * and live 80m demand clusters with zero CDN dependency for the mapping engine.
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
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isMapReady by remember { mutableStateOf(false) }
    var hasLoadedTiles by remember { mutableStateOf(false) }
    var tileError by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableIntStateOf(0) }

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

    val initialLat = userGps?.lat ?: clusters.firstOrNull()?.lat ?: OrlaConstants.INITIAL_VIEW_LAT
    val initialLng = userGps?.lng ?: clusters.firstOrNull()?.lng ?: OrlaConstants.INITIAL_VIEW_LNG
    val initialZoom = if (userGps != null) 17 else 15

    val leafletHtml = remember(reloadNonce) {
        loadBundledLeafletHtml(context, initialLat, initialLng, initialZoom)
    }

    // Push updated clusters & real GPS coordinates whenever ready or updated
    LaunchedEffect(isMapReady, clustersJson, userGps, reloadNonce) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!isMapReady) return@LaunchedEffect
        val hasGps = userGps != null
        val gpsLat = userGps?.lat ?: initialLat
        val gpsLng = userGps?.lng ?: initialLng
        val acc = userGps?.accuracyMeters ?: 20f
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
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFFDCEBF0))
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    NestedScrollWebView(ctx).apply {
                        setBackgroundColor(AndroidColor.parseColor("#DCEBF0"))
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        settings.userAgentString = "${settings.userAgentString} OrlaDigital/1.0"

                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean = true
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean = true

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
                                    post { tileError = true }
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
                                        tileError = false
                                    }
                                },
                                onTilesFailed = {
                                    post {
                                        if (!hasLoadedTiles) tileError = true
                                    }
                                }
                            ),
                            "OrlaBridge"
                        )

                        loadDataWithBaseURL(
                            "https://orladigital.app/",
                            leafletHtml,
                            "text/html",
                            "UTF-8",
                            null
                        )
                        webViewRef = this
                    }
                },
                update = { wv ->
                    val lastNonce = wv.tag as? Int
                    if (lastNonce != null && lastNonce != reloadNonce) {
                        isMapReady = false
                        hasLoadedTiles = false
                        tileError = false
                        wv.loadDataWithBaseURL(
                            "https://orladigital.app/",
                            leafletHtml,
                            "text/html",
                            "UTF-8",
                            null
                        )
                    }
                    wv.tag = reloadNonce
                }
            )

            // Subtle loading indicator while first tile downloads
            if (!hasLoadedTiles && !tileError) {
                Surface(
                    color = OrlaSurfaceWhite.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(14.dp),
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

            // Explicit offline / tile error retry banner
            if (tileError && !hasLoadedTiles) {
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
                            text = "Sem acesso aos tiles do mapa. Verifique sua conexão.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OrlaInk
                        )
                        TextButton(
                            onClick = { reloadNonce++ },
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

            // Top-left live GPS status pill
            val statusText = when (gpsStatus) {
                GpsStatus.ACTIVE -> {
                    val acc = userGps?.accuracyMeters?.toInt()
                    if (acc != null && acc > 0) "GPS real ativo (±${acc}m)" else "GPS real ativo"
                }
                GpsStatus.SEARCHING -> "Buscando seu GPS..."
                GpsStatus.PERMISSION_REQUIRED -> "Permita o GPS"
                GpsStatus.GPS_DISABLED -> "GPS desligado"
                GpsStatus.UNAVAILABLE -> "Sinal GPS indisponível"
                GpsStatus.INITIALIZING -> "Iniciando GPS..."
            }
            val dotColor = when (gpsStatus) {
                GpsStatus.ACTIVE -> StatusRegularGreen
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
                        val target = userGps ?: return@IconButton
                        webViewRef?.evaluateJavascript(
                            "window.centerOrlaMap && window.centerOrlaMap(${target.lat}, ${target.lng}, 17);",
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

        // Honest coordinate readout under map
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (userGps != null) {
                "Sua posição GPS: %.5f, %.5f".format(userGps.lat, userGps.lng)
            } else {
                when (gpsStatus) {
                    GpsStatus.PERMISSION_REQUIRED -> "Toque em \"Ativar GPS\" ou no alvo do mapa para mostrar sua posição real."
                    GpsStatus.GPS_DISABLED -> "Ligue a localização do aparelho para exibir sua posição no mapa."
                    GpsStatus.UNAVAILABLE -> "Sem sinal GPS no momento. Vá a um local aberto e toque no alvo para tentar novamente."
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
