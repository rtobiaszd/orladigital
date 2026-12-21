package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.HeatmapCluster
import com.example.data.model.OrlaConstants
import com.example.ui.theme.HeatOrange
import com.example.ui.theme.HeatRed
import com.example.ui.theme.HeatYellow
import com.example.ui.theme.MapBoardwalk
import com.example.ui.theme.MapFoam
import com.example.ui.theme.MapOceanDeep
import com.example.ui.theme.MapOceanShallow
import com.example.ui.theme.MapPark
import com.example.ui.theme.MapSand
import com.example.ui.theme.MapUrban
import com.example.ui.theme.OrlaInk
import com.example.ui.theme.OrlaNavy
import com.example.ui.theme.OrlaOutline
import com.example.ui.theme.OrlaSurfaceWhite
import kotlin.math.hypot

/**
 * Interactive offline-capable geo-projected coastal heatmap of Matinhos/PR (-25.8185, -48.5322).
 * Groups recent pings into ~80m cells and renders translucent circles with centered counters:
 * Yellow = 1 request, Orange = 2-3 requests, Red = 4+ requests.
 */
@Composable
fun OrlaHeatmapCanvas(
    clusters: List<HeatmapCluster>,
    selectedCluster: HeatmapCluster?,
    onClusterSelected: (HeatmapCluster?) -> Unit,
    modifier: Modifier = Modifier
) {
    var zoom by remember { mutableFloatStateOf(1.15f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var lastSize by remember { mutableStateOf(Pair(1f, 1f)) }

    // Reference center: Matinhos/PR coastline
    val centerLat = OrlaConstants.DEFAULT_LAT
    val centerLng = OrlaConstants.DEFAULT_LNG
    val baseSpanLat = 0.0085 // ~940m visible height at zoom 1
    val baseSpanLng = 0.0095 // ~940m visible width at zoom 1

    fun projectToScreen(lat: Double, lng: Double, width: Float, height: Float): Offset {
        val normX = ((lng - centerLng) / baseSpanLng).toFloat()
        val normY = ((centerLat - lat) / baseSpanLat).toFloat()
        val scale = minOf(width, height) * zoom
        return Offset(
            x = width / 2f + panX + normX * scale,
            y = height / 2f + panY + normY * scale
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(330.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MapOceanDeep)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            zoom = (zoom * gestureZoom).coerceIn(0.6f, 3.2f)
                            panX = (panX + pan.x).coerceIn(-600f, 600f)
                            panY = (panY + pan.y).coerceIn(-600f, 600f)
                        }
                    }
                    .pointerInput(clusters, zoom, panX, panY) {
                        detectTapGestures { tapOffset ->
                            val (w, h) = lastSize
                            val hit = clusters.firstOrNull { cluster ->
                                val pos = projectToScreen(cluster.lat, cluster.lng, w, h)
                                hypot((tapOffset.x - pos.x).toDouble(), (tapOffset.y - pos.y).toDouble()) <= 56.0
                            }
                            onClusterSelected(hit)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                lastSize = Pair(w, h)

                // 1. Ocean gradient background
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(MapSand, MapOceanShallow, MapOceanDeep),
                        startX = w * 0.48f,
                        endX = w
                    )
                )

                // 2. Urban / Green coastal land strip (West side of Matinhos/PR)
                val coastXTop = projectToScreen(centerLat + 0.008, centerLng - 0.0001, w, h).x
                val coastXMid = projectToScreen(centerLat, centerLng + 0.0003, w, h).x
                val coastXBot = projectToScreen(centerLat - 0.008, centerLng - 0.0009, w, h).x

                val urbanPath = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(coastXTop - 72f * zoom, 0f)
                    cubicTo(
                        coastXTop - 52f * zoom, h * 0.3f,
                        coastXMid - 58f * zoom, h * 0.6f,
                        coastXBot - 78f * zoom, h
                    )
                    lineTo(0f, h)
                    close()
                }
                drawPath(urbanPath, color = MapUrban)

                // Subtle restinga / park blocks
                val parkY = projectToScreen(centerLat - 0.001, centerLng, w, h).y
                drawCircle(
                    color = MapPark.copy(alpha = 0.7f),
                    radius = 52f * zoom,
                    center = Offset(coastXMid - 140f * zoom, parkY - 40f * zoom)
                )
                drawCircle(
                    color = MapPark.copy(alpha = 0.6f),
                    radius = 40f * zoom,
                    center = Offset(coastXMid - 125f * zoom, parkY + 90f * zoom)
                )

                // 3. Golden Beach Sand strip
                val sandPath = Path().apply {
                    moveTo(coastXTop - 58f * zoom, 0f)
                    lineTo(coastXTop + 26f * zoom, 0f)
                    cubicTo(
                        coastXTop + 44f * zoom, h * 0.32f,
                        coastXMid + 34f * zoom, h * 0.65f,
                        coastXBot + 16f * zoom, h
                    )
                    lineTo(coastXBot - 68f * zoom, h)
                    cubicTo(
                        coastXMid - 48f * zoom, h * 0.65f,
                        coastXTop - 42f * zoom, h * 0.32f,
                        coastXTop - 58f * zoom, 0f
                    )
                    close()
                }
                drawPath(sandPath, color = MapSand)

                // 4. Calçadão / Boardwalk avenue line
                val boardwalkPath = Path().apply {
                    moveTo(coastXTop - 58f * zoom, 0f)
                    cubicTo(
                        coastXTop - 42f * zoom, h * 0.32f,
                        coastXMid - 48f * zoom, h * 0.65f,
                        coastXBot - 68f * zoom, h
                    )
                }
                drawPath(
                    boardwalkPath,
                    color = MapBoardwalk,
                    style = Stroke(width = 10f * zoom, cap = StrokeCap.Round)
                )

                // 5. White surf foam edge
                val foamPath = Path().apply {
                    moveTo(coastXTop + 26f * zoom, 0f)
                    cubicTo(
                        coastXTop + 44f * zoom, h * 0.32f,
                        coastXMid + 34f * zoom, h * 0.65f,
                        coastXBot + 16f * zoom, h
                    )
                }
                drawPath(
                    foamPath,
                    color = MapFoam.copy(alpha = 0.85f),
                    style = Stroke(width = 9f * zoom, cap = StrokeCap.Round)
                )

                // 6. Subtle 80m grid lines on sand zone for orientation
                val gridStep = (OrlaConstants.CELL_SIZE_LAT_DEG / baseSpanLat).toFloat() * minOf(w, h) * zoom
                if (gridStep >= 18f) {
                    val gridColor = Color(0x22063B52)
                    var y = (h / 2f + panY) % gridStep
                    while (y < h) {
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                        y += gridStep
                    }
                    var x = (w / 2f + panX) % gridStep
                    while (x < w) {
                        drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                        x += gridStep
                    }
                }

                // 7. Landmark labels (Balneários Matinhos/PR)
                val labelPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#0A3244")
                    textSize = (24f * zoom.coerceIn(0.85f, 1.3f))
                    isFakeBoldText = true
                    isAntiAlias = true
                }
                val landmarks = listOf(
                    Triple("Caiobá • Posto 3", -25.8185, -48.5322),
                    Triple("Praia Brava", -25.8206, -48.5338),
                    Triple("Bal. Flamingo", -25.8162, -48.5318)
                )
                landmarks.forEach { (name, lat, lng) ->
                    val pt = projectToScreen(lat, lng, w, h)
                    drawContext.canvas.nativeCanvas.drawText(name, pt.x - 160f * zoom, pt.y + 8f, labelPaint)
                }

                // 8. Draw 80m Heatmap translucent Circles + centered counters
                val countPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.WHITE
                    textAlign = android.graphics.Paint.Align.CENTER
                    textSize = 30f
                    isFakeBoldText = true
                    isAntiAlias = true
                }

                clusters.forEach { cluster ->
                    val center = projectToScreen(cluster.lat, cluster.lng, w, h)
                    val baseColor = when {
                        cluster.count >= 4 -> HeatRed
                        cluster.count >= 2 -> HeatOrange
                        else -> HeatYellow
                    }
                    val radiusPx = (when {
                        cluster.count >= 4 -> 50f
                        cluster.count >= 2 -> 42f
                        else -> 34f
                    }) * zoom.coerceIn(0.85f, 1.45f)

                    // Outer translucent heat halo (~80m zone)
                    drawCircle(
                        color = baseColor.copy(alpha = 0.28f),
                        radius = radiusPx * 1.45f,
                        center = center
                    )
                    // Main circle fill
                    drawCircle(
                        color = baseColor.copy(alpha = 0.68f),
                        radius = radiusPx,
                        center = center
                    )
                    // Selection highlight or crisp border
                    val isSelected = selectedCluster?.cellKey == cluster.cellKey
                    drawCircle(
                        color = if (isSelected) OrlaNavy else Color.White,
                        radius = radiusPx,
                        center = center,
                        style = Stroke(width = if (isSelected) 6f else 3f)
                    )
                    // Solid center pill for counter legibility under bright sun
                    drawCircle(
                        color = if (cluster.count == 1) Color(0xFF9C6B00) else baseColor,
                        radius = 20f,
                        center = center
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        cluster.count.toString(),
                        center.x,
                        center.y + 10f,
                        countPaint
                    )
                }
            }

            // Top-left coordinate pill
            Surface(
                color = OrlaSurfaceWhite.copy(alpha = 0.94f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, OrlaOutline),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = OrlaNavy,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Matinhos/PR • Células ~80m",
                        style = MaterialTheme.typography.labelSmall,
                        color = OrlaInk
                    )
                }
            }

            // Right-side Zoom + Recenter controls (48dp touch targets)
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = OrlaSurfaceWhite,
                    shadowElevation = 2.dp
                ) {
                    IconButton(
                        onClick = { zoom = (zoom * 1.25f).coerceAtMost(3.2f) },
                        modifier = Modifier.testTag("map_zoom_in")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Aproximar mapa", tint = OrlaNavy)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = OrlaSurfaceWhite,
                    shadowElevation = 2.dp
                ) {
                    IconButton(
                        onClick = { zoom = (zoom / 1.25f).coerceAtLeast(0.6f) },
                        modifier = Modifier.testTag("map_zoom_out")
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Afastar mapa", tint = OrlaNavy)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = OrlaSurfaceWhite,
                    shadowElevation = 2.dp
                ) {
                    IconButton(
                        onClick = { zoom = 1.15f; panX = 0f; panY = 0f },
                        modifier = Modifier.testTag("map_recenter")
                    ) {
                        Icon(Icons.Filled.MyLocation, contentDescription = "Centralizar mapa", tint = OrlaNavy)
                    }
                }
            }

            // Bottom legend bar
            Surface(
                color = OrlaSurfaceWhite.copy(alpha = 0.96f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, OrlaOutline),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(HeatYellow, "1 pedido")
                    LegendDot(HeatOrange, "2–3 pedidos")
                    LegendDot(HeatRed, "4+ pedidos")
                }
            }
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
                            text = "%.4f, %.4f".format(cluster.lat, cluster.lng),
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
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = OrlaInk
        )
    }
}
