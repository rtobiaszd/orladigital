package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.ui.theme.OrlaSurfaceWhite
import com.example.ui.theme.OrlaTeal
import com.example.util.GeoPointResult
import org.json.JSONArray
import org.json.JSONObject

private class OrlaMapJsBridge(
    private val onSelectCell: (String) -> Unit,
    private val onMapReady: () -> Unit
) {
    @JavascriptInterface
    fun onClusterClick(cellKey: String) {
        onSelectCell(cellKey)
    }

    @JavascriptInterface
    fun notifyReady() {
        onMapReady()
    }
}

/**
 * Interactive OpenStreetMap + Leaflet.js demand heatmap displaying real GPS location
 * and 80m demand clusters with translucent circles (Yellow = 1, Orange = 2-3, Red = 4+).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OrlaHeatmapCanvas(
    clusters: List<HeatmapCluster>,
    selectedCluster: HeatmapCluster?,
    userGps: GeoPointResult?,
    onClusterSelected: (HeatmapCluster?) -> Unit,
    onRequestCenterGps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isMapReady by remember { mutableStateOf(false) }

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

    val initialLat = userGps?.lat ?: clusters.firstOrNull()?.lat ?: OrlaConstants.DEFAULT_LAT
    val initialLng = userGps?.lng ?: clusters.firstOrNull()?.lng ?: OrlaConstants.DEFAULT_LNG

    val leafletHtml = remember {
        buildLeafletHtml(initialLat, initialLng)
    }

    // Push updated clusters & real GPS coordinates to Leaflet whenever data changes
    LaunchedEffect(isMapReady, clustersJson, userGps) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!isMapReady) return@LaunchedEffect
        val gpsLat = userGps?.lat ?: OrlaConstants.DEFAULT_LAT
        val gpsLng = userGps?.lng ?: OrlaConstants.DEFAULT_LNG
        val isReal = userGps?.isRealGps ?: false
        val safeJson = JSONObject.quote(clustersJson)
        wv.evaluateJavascript(
            "window.updateOrlaMap && window.updateOrlaMap($safeJson, $gpsLat, $gpsLng, $isReal);",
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
                .height(360.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFFE5EFF2))
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.setSupportZoom(false)
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean = true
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
                                }
                            ),
                            "OrlaBridge"
                        )
                        loadDataWithBaseURL(
                            "https://openstreetmap.org",
                            leafletHtml,
                            "text/html",
                            "UTF-8",
                            null
                        )
                        webViewRef = this
                    }
                }
            )

            // Top-left OSM + GPS status pill
            Surface(
                color = OrlaSurfaceWhite.copy(alpha = 0.95f),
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
                        tint = if (userGps?.isRealGps == true) Color(0xFF087F3D) else OrlaNavy,
                        modifier = Modifier.size(16.dp)
                    )
                    val gpsLabel = if (userGps?.isRealGps == true) {
                        "OSM • GPS Real Ativo"
                    } else {
                        "OpenStreetMap • Matinhos/PR"
                    }
                    Text(
                        text = gpsLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = OrlaInk
                    )
                }
            }

            // Right-side center on real GPS button (48dp touch target)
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
                        val targetLat = userGps?.lat ?: OrlaConstants.DEFAULT_LAT
                        val targetLng = userGps?.lng ?: OrlaConstants.DEFAULT_LNG
                        webViewRef?.evaluateJavascript(
                            "window.centerOrlaMap && window.centerOrlaMap($targetLat, $targetLng, 17);",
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
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp, start = 10.dp, end = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(HeatYellow, "1 pedido")
                    LegendDot(HeatOrange, "2–3")
                    LegendDot(HeatRed, "4+")
                    LegendDot(Color(0xFF0E7490), "Meu GPS")
                }
            }
        }

        // Real GPS coordinate readout
        userGps?.let { gps ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (gps.isRealGps) {
                    "Posição GPS real: %.5f, %.5f (Leaflet + OpenStreetMap)".format(gps.lat, gps.lng)
                } else {
                    "Posição base: %.5f, %.5f • Toque no alvo para ativar GPS real".format(gps.lat, gps.lng)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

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
                .size(11.dp)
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

private fun buildLeafletHtml(lat: Double, lng: Double): String = """
<!DOCTYPE html>
<html lang="pt-BR">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
  <style>
    html, body, #map { height: 100%; width: 100%; margin: 0; padding: 0; background: #e5eff2; }
    .leaflet-control-attribution { font-size: 9px !important; background: rgba(255,255,255,0.85) !important; }
    .cluster-pill {
      display: flex; align-items: center; justify-content: center;
      width: 34px; height: 34px; border-radius: 999px;
      color: #ffffff; font-family: sans-serif; font-weight: 800; font-size: 14px;
      border: 2.5px solid #ffffff; box-shadow: 0 2px 6px rgba(0,0,0,0.35);
    }
    .gps-pulse {
      width: 18px; height: 18px; border-radius: 999px;
      background: #0e7490; border: 3px solid #ffffff;
      box-shadow: 0 0 0 6px rgba(14,116,144,0.28);
    }
  </style>
</head>
<body>
  <div id="map"></div>
  <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
  <script>
    (function() {
      var map = L.map('map', { zoomControl: false }).setView([$lat, $lng], 16);
      L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 19,
        attribution: '&copy; OpenStreetMap'
      }).addTo(map);
      L.control.zoom({ position: 'bottomright' }).addTo(map);

      var clusterLayer = L.layerGroup().addTo(map);
      var gpsMarker = null;
      var gpsCircle = null;

      window.centerOrlaMap = function(tLat, tLng, zoom) {
        map.setView([tLat, tLng], zoom || 17, { animate: true });
      };

      window.updateOrlaMap = function(jsonStr, gpsLat, gpsLng, isRealGps) {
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

        if (gpsMarker) map.removeLayer(gpsMarker);
        if (gpsCircle) map.removeLayer(gpsCircle);
        if (isRealGps) {
          gpsCircle = L.circle([gpsLat, gpsLng], {
            radius: 28, color: '#0e7490', weight: 1.5, fillColor: '#0e7490', fillOpacity: 0.14
          }).addTo(map);
          gpsMarker = L.marker([gpsLat, gpsLng], {
            icon: L.divIcon({
              className: '',
              html: '<div class="gps-pulse"></div>',
              iconSize: [18, 18],
              iconAnchor: [9, 9]
            })
          }).bindPopup('Sua posição GPS real').addTo(map);
        }
      };

      if (window.OrlaBridge) window.OrlaBridge.notifyReady();
    })();
  </script>
</body>
</html>
""".trimIndent()
