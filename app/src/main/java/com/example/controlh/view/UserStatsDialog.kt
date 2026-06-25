package com.example.controlh.view

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.controlh.data.Horas
import java.util.*

// ── Paleta de colores ─────────────────────────────────────────────────────────
private val ActiveColor    = Color(0xFF4ADE80)  // verde neón
private val InactiveColor  = Color(0xFF475569)  // azul-gris
private val SurfaceColor   = Color(0xFF1E293B)
private val BgColor        = Color(0xFF0F172A)
private val MutedColor     = Color(0xFF94A3B8)

// ── Modelo de datos para las barras ──────────────────────────────────────────
data class ChartBarData(
    val label: String,
    val activeHours: Float,
    val inactiveHours: Float   // derivado de minutosInactivo
)

// ── Cálculos de datos ─────────────────────────────────────────────────────────

private fun sessionActiveHours(h: Horas): Float {
    val start = h.hora_encendido?.time ?: return 0f
    val end   = h.hora_apagado?.time ?: System.currentTimeMillis()
    return (end - start).coerceAtLeast(0L).toFloat() / (1000f * 3600f)
}

/** Horas activas e inactividad acumulada para el día de hoy. */
private fun computeToday(records: List<Horas>): Pair<Float, Float> {
    val calNow = Calendar.getInstance()
    val today = records.filter { h ->
        val enc = h.hora_encendido ?: return@filter false
        val cal = Calendar.getInstance().apply { time = enc }
        cal.get(Calendar.YEAR) == calNow.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == calNow.get(Calendar.DAY_OF_YEAR)
    }
    val active   = today.sumOf { sessionActiveHours(it).toDouble() }.toFloat()
    val inactive = today.sumOf { (it.minutosInactivo ?: 0).toDouble() }.toFloat()
    return Pair(active, inactive)
}

/** Agrega por día de la semana actual (Lun–Dom). */
private fun computeWeekDayData(records: List<Horas>): List<ChartBarData> {
    val labels  = listOf("L", "M", "X", "J", "V", "S", "D")
    val result  = MutableList(7) { i -> ChartBarData(labels[i], 0f, 0f) }
    val calNow  = Calendar.getInstance()
    val nowYear = calNow.get(Calendar.YEAR)
    val nowWeek = calNow.get(Calendar.WEEK_OF_YEAR)

    records.forEach { h ->
        val enc = h.hora_encendido ?: return@forEach
        val cal = Calendar.getInstance().apply { time = enc }
        if (cal.get(Calendar.YEAR) != nowYear || cal.get(Calendar.WEEK_OF_YEAR) != nowWeek) return@forEach

        val index = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY    -> 0
            Calendar.TUESDAY   -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY  -> 3
            Calendar.FRIDAY    -> 4
            Calendar.SATURDAY  -> 5
            Calendar.SUNDAY    -> 6
            else               -> return@forEach
        }
        result[index] = result[index].copy(
            activeHours   = result[index].activeHours   + sessionActiveHours(h),
            inactiveHours = result[index].inactiveHours + (h.minutosInactivo ?: 0) / 60f
        )
    }
    return result
}

/** Agrega por semana del mes actual (S1–S5). */
private fun computeMonthWeekData(records: List<Horas>): List<ChartBarData> {
    val calNow   = Calendar.getInstance()
    val nowYear  = calNow.get(Calendar.YEAR)
    val nowMonth = calNow.get(Calendar.MONTH)
    val result   = MutableList(5) { i -> ChartBarData("S${i + 1}", 0f, 0f) }

    records.forEach { h ->
        val enc = h.hora_encendido ?: return@forEach
        val cal = Calendar.getInstance().apply { time = enc }
        if (cal.get(Calendar.YEAR) != nowYear || cal.get(Calendar.MONTH) != nowMonth) return@forEach

        val weekIdx = ((cal.get(Calendar.DAY_OF_MONTH) - 1) / 7).coerceIn(0, 4)
        result[weekIdx] = result[weekIdx].copy(
            activeHours   = result[weekIdx].activeHours   + sessionActiveHours(h),
            inactiveHours = result[weekIdx].inactiveHours + (h.minutosInactivo ?: 0) / 60f
        )
    }
    val currentWeekIdx = ((calNow.get(Calendar.DAY_OF_MONTH) - 1) / 7).coerceIn(0, 4)
    return result.take(currentWeekIdx + 1)
}

/** Agrega por mes del año actual (Ene–Dic). */
private fun computeYearMonthData(records: List<Horas>): List<ChartBarData> {
    val monthLabels = listOf("E", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
    val nowYear     = Calendar.getInstance().get(Calendar.YEAR)
    val result      = MutableList(12) { i -> ChartBarData(monthLabels[i], 0f, 0f) }

    records.forEach { h ->
        val enc = h.hora_encendido ?: return@forEach
        val cal = Calendar.getInstance().apply { time = enc }
        if (cal.get(Calendar.YEAR) != nowYear) return@forEach

        val monthIdx = cal.get(Calendar.MONTH)
        result[monthIdx] = result[monthIdx].copy(
            activeHours   = result[monthIdx].activeHours   + sessionActiveHours(h),
            inactiveHours = result[monthIdx].inactiveHours + (h.minutosInactivo ?: 0) / 60f
        )
    }
    return result
}

private fun formatTime(date: Date?): String {
    if (date == null) return "--:--"
    val cal = Calendar.getInstance().apply { time = date }
    return String.format("%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
}

// ── Composable principal ──────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserStatsDialog(
    userNickname: String,
    allHistory: List<Horas>,
    onDismiss: () -> Unit
) {
    val userRecords = remember(userNickname, allHistory) {
        allHistory.filter { it.user.equals(userNickname, ignoreCase = true) }
            .sortedByDescending { it.hora_encendido }
    }

    val latestRecord = userRecords.firstOrNull()
    val isOn         = latestRecord?.hora_apagado == null && latestRecord?.hora_encendido != null

    val todayMetrics   = remember(userRecords) { computeToday(userRecords) }
    val weekDayData    = remember(userRecords) { computeWeekDayData(userRecords) }
    val monthWeekData  = remember(userRecords) { computeMonthWeekData(userRecords) }
    val yearMonthData  = remember(userRecords) { computeYearMonthData(userRecords) }

    var selectedTab      by remember { mutableStateOf(0) }
    var selectedBarIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(selectedTab) { selectedBarIndex = null }

    val apps = remember(latestRecord) {
        latestRecord?.listaApps
            ?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }
            ?: emptyList()
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState       = sheetState,
        containerColor   = BgColor,
        contentColor     = Color.White,
        dragHandle = {
            Box(
                modifier           = Modifier.fillMaxWidth(),
                contentAlignment   = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 10.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MutedColor.copy(alpha = 0.35f))
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 40.dp)
        ) {

            // ── Encabezado ────────────────────────────────────────────
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(if (isOn) ActiveColor else MutedColor, CircleShape)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text         = if (isOn) "En Línea" else "Desconectado",
                    fontSize     = 11.sp,
                    color        = if (isOn) ActiveColor else MutedColor,
                    fontWeight   = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }
            Text(
                text       = userNickname,
                style      = MaterialTheme.typography.titleLarge,
                color      = Color.White,
                fontWeight = FontWeight.Bold,
                modifier   = Modifier.padding(top = 3.dp, bottom = 16.dp)
            )

            // ── Métricas de hoy ───────────────────────────────────────
            Row(
                modifier                = Modifier.fillMaxWidth(),
                horizontalArrangement   = Arrangement.spacedBy(12.dp)
            ) {
                TodayMetricCard(
                    label    = "Encendido Hoy",
                    value    = String.format("%.1f", todayMetrics.first),
                    unit     = "horas",
                    color    = ActiveColor,
                    modifier = Modifier.weight(1f)
                )
                TodayMetricCard(
                    label    = "Inactividad Hoy",
                    value    = String.format("%.0f", todayMetrics.second),
                    unit     = "min",
                    color    = MutedColor,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(20.dp))

            // ── Selector de pestaña ───────────────────────────────────
            val tabLabels = listOf("Semana", "Mes", "Año")
            Row(
                modifier              = Modifier
                    .fillMaxWidth()
                    .background(SurfaceColor, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabLabels.forEachIndexed { idx, label ->
                    val isSel = idx == selectedTab
                    Box(
                        modifier         = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSel) Color(0xFF334155) else Color.Transparent)
                            .run {
                                if (isSel) border(1.dp, MutedColor.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                else this
                            }
                            .clickable { selectedTab = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text       = label,
                            fontSize   = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color      = if (isSel) Color.White else MutedColor
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // ── Gráfica de barras apiladas ────────────────────────────
            val chartData = when (selectedTab) {
                0    -> weekDayData
                1    -> monthWeekData
                else -> yearMonthData
            }
            val chartTitle = when (selectedTab) {
                0    -> "Días de la semana actual"
                1    -> "Semanas del mes actual"
                else -> "Meses del año"
            }

            Text(
                text       = chartTitle,
                fontSize   = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color      = Color.White,
                modifier   = Modifier.padding(bottom = 6.dp)
            )

            // Leyenda
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier              = Modifier.padding(bottom = 10.dp)
            ) {
                ChartLegendItem(color = ActiveColor,   label = "Encendido")
                ChartLegendItem(color = InactiveColor, label = "Inactividad")
            }

            // Contenedor de barras
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceColor, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 16.dp)
            ) {
                Column {
                    Row(
                        modifier              = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        horizontalArrangement = Arrangement.spacedBy(
                            if (chartData.size > 8) 3.dp else 6.dp
                        ),
                        verticalAlignment     = Alignment.Bottom
                    ) {
                        chartData.forEachIndexed { idx, bar ->
                            val total      = bar.activeHours + bar.inactiveHours
                            val activeFrac = if (total > 0f) (bar.activeHours / total).coerceIn(0f, 1f) else 0f
                            StackedBarItem(
                                label         = bar.label,
                                activeFraction = activeFrac,
                                isSelected    = selectedBarIndex == idx,
                                onClick       = { selectedBarIndex = if (selectedBarIndex == idx) null else idx },
                                modifier      = Modifier.weight(1f)
                            )
                        }
                    }

                    // Detalle del bar seleccionado
                    val sel = selectedBarIndex?.let { chartData.getOrNull(it) }
                    if (sel != null) {
                        Spacer(Modifier.height(10.dp))
                        Divider(color = MutedColor.copy(alpha = 0.2f), thickness = 0.5.dp)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier              = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment     = Alignment.CenterVertically
                        ) {
                            Text(
                                text       = sel.label,
                                fontSize   = 11.sp,
                                color      = MutedColor,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text     = "${String.format("%.1f", sel.activeHours)}h encendido  •  " +
                                           "${String.format("%.0f", sel.inactiveHours * 60)}min inactivo",
                                fontSize = 11.sp,
                                color    = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // ── Estado de la PC (sin gráfica) ─────────────────────────
            Text(
                text       = "Estado de la PC",
                fontSize   = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color      = Color.White,
                modifier   = Modifier.padding(bottom = 8.dp)
            )
            Row(
                modifier              = Modifier
                    .fillMaxWidth()
                    .background(SurfaceColor, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(if (isOn) ActiveColor else MutedColor, CircleShape)
                )
                Text(
                    text          = if (isOn) "ENCENDIDA" else "APAGADA",
                    fontWeight    = FontWeight.Bold,
                    fontSize      = 13.sp,
                    color         = if (isOn) ActiveColor else MutedColor,
                    letterSpacing = 1.sp
                )
                if (latestRecord?.hora_encendido != null) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        text     = if (isOn) "desde ${formatTime(latestRecord.hora_encendido)}"
                                   else "última: ${formatTime(latestRecord.hora_encendido)}",
                        fontSize = 11.sp,
                        color    = MutedColor
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── Aplicaciones usadas (sin gráfica) ─────────────────────
            Text(
                text       = "Aplicaciones en uso",
                fontSize   = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color      = Color.White,
                modifier   = Modifier.padding(bottom = 8.dp)
            )
            if (apps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceColor, RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text     = "Sin aplicaciones registradas",
                        color    = MutedColor,
                        fontSize = 13.sp
                    )
                }
            } else {
                FlowRow(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement   = Arrangement.spacedBy(8.dp)
                ) {
                    apps.forEach { app -> AppChipStats(app) }
                }
            }
        }
    }
}

// ── Subcomposables ────────────────────────────────────────────────────────────

@Composable
private fun TodayMetricCard(
    label: String,
    value: String,
    unit: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(SurfaceColor, RoundedCornerShape(12.dp))
            .border(1.dp, color.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Column {
            Text(
                text          = label.uppercase(),
                fontSize      = 9.sp,
                color         = MutedColor,
                fontWeight    = FontWeight.SemiBold,
                letterSpacing = 0.6.sp
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment     = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text       = value,
                    fontSize   = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color      = Color.White
                )
                Text(
                    text     = unit,
                    fontSize = 12.sp,
                    color    = MutedColor,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun StackedBarItem(
    label: String,
    activeFraction: Float,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedFrac by animateFloatAsState(
        targetValue    = activeFraction,
        animationSpec  = tween(durationMillis = 450),
        label          = "barAnim"
    )

    Column(
        modifier              = modifier.clickable(onClick = onClick),
        horizontalAlignment   = Alignment.CenterHorizontally,
        verticalArrangement   = Arrangement.Bottom
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                .background(
                    if (isSelected) InactiveColor.copy(alpha = 0.75f)
                    else            InactiveColor.copy(alpha = 0.45f)
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(animatedFrac)
                    .align(Alignment.BottomCenter)
                    .background(
                        if (isSelected) ActiveColor
                        else            ActiveColor.copy(alpha = 0.80f)
                    )
            )
        }
        Text(
            text       = label,
            fontSize   = 9.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color      = if (isSelected) Color.White else MutedColor,
            modifier   = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun ChartLegendItem(color: Color, label: String) {
    Row(
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, RoundedCornerShape(2.dp))
        )
        Text(text = label, fontSize = 10.sp, color = MutedColor)
    }
}

@Composable
private fun AppChipStats(name: String) {
    Surface(
        color  = SurfaceColor,
        shape  = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MutedColor.copy(alpha = 0.22f))
    ) {
        Text(
            text     = name.removeSuffix(".exe"),
            fontSize = 11.sp,
            color    = Color.White.copy(alpha = 0.88f),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

// ── Helpers de compatibilidad (usados en otros módulos) ───────────────────────

fun calculateTotalHours(records: List<Horas>): Double {
    var totalMillis = 0L
    records.forEach { r ->
        val start = r.hora_encendido?.time ?: return@forEach
        val end   = r.hora_apagado?.time ?: System.currentTimeMillis()
        totalMillis += (end - start)
    }
    return totalMillis.toDouble() / (1000.0 * 60 * 60)
}

fun calculateTotalIdle(records: List<Horas>): Double =
    records.sumOf { (it.minutosInactivo ?: 0).toDouble() }