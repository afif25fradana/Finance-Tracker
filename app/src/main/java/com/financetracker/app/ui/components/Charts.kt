package com.financetracker.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.financetracker.app.ui.dashboard.CashflowPoint
import com.financetracker.app.ui.theme.InterFontFamily
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisGuidelineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnModel
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerPadding
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.ColumnCartesianLayerMarkerTarget
import com.patrykandpatrick.vico.compose.cartesian.marker.DefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.LineCartesianLayerMarkerTarget
import com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Insets
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import kotlin.math.roundToLong

private val monthLabelsKey = ExtraStore.Key<List<String>>()

private val indexFormatter = CartesianValueFormatter { context, value, _ ->
  context.model.extraStore[monthLabelsKey].getOrNull(value.toInt()) ?: ""
}

private val yAxisValueFormatter = CartesianValueFormatter { _, value, _ ->
  formatRupiahCompact(value.roundToLong())
}

@Composable
fun LegendDot(color: Color, label: String, modifier: Modifier = Modifier) {
  Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier
        .size(8.dp)
        .clip(CircleShape)
        .background(color)
    )
    Spacer(modifier = Modifier.width(5.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}

@Composable
private fun rememberWarmPocketMarker(): CartesianMarker {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val labelBackground = rememberShapeComponent(
    fill = Fill(colorScheme.surface),
    shape = RoundedCornerShape(10.dp),
    strokeFill = Fill(colorScheme.outlineVariant),
    strokeThickness = 1.dp
  )
  val label = rememberTextComponent(
    style = TextStyle(
      color = colorScheme.onSurface,
      fontFamily = InterFontFamily,
      fontSize = 11.sp,
      fontWeight = FontWeight.SemiBold,
      textAlign = TextAlign.Center,
      fontFeatureSettings = "tnum"
    ),
    padding = Insets(8.dp, 4.dp),
    background = labelBackground
  )
  val guideline = rememberAxisGuidelineComponent(fill = Fill(financeColors.divider))
  val valueFormatter = remember {
    DefaultCartesianMarker.ValueFormatter { _, targets ->
      targets
        .flatMap { target ->
          when (target) {
            is ColumnCartesianLayerMarkerTarget -> target.columns.map { it.entry.y.roundToLong() }
            is LineCartesianLayerMarkerTarget -> target.points.map { it.entry.y.roundToLong() }
            else -> emptyList()
          }
        }
        .joinToString(" / ") { formatRupiah(it) }
    }
  }
  return rememberDefaultCartesianMarker(
    label = label,
    valueFormatter = valueFormatter,
    guideline = guideline
  )
}

@Composable
fun CashflowChart(
  data: List<CashflowPoint>,
  modelProducer: CartesianChartModelProducer,
  modifier: Modifier = Modifier
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val months = data.map { it.label }

  LaunchedEffect(data, modelProducer) {
    modelProducer.runTransaction {
      columnModel {
        series(x = List(data.size) { it }, y = data.map { it.income.toFloat() }, key = "income")
        series(x = List(data.size) { it }, y = data.map { it.expense.toFloat() }, key = "expense")
      }
      extras { it[monthLabelsKey] = months }
    }
  }

  val axisTextStyle = remember(colorScheme.onSurfaceVariant, financeColors.isDark) {
    TextStyle(
      color = colorScheme.onSurfaceVariant,
      fontFamily = InterFontFamily,
      fontSize = 11.sp,
      fontFeatureSettings = "tnum"
    )
  }
  val columnShape = remember { RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp) }
  val incomeColumn = rememberLineComponent(
    fill = Fill(financeColors.income),
    thickness = 10.dp,
    shape = columnShape
  )
  val expenseColumn = rememberLineComponent(
    fill = Fill(financeColors.expense),
    thickness = 10.dp,
    shape = columnShape
  )
  val columnProvider = remember(incomeColumn, expenseColumn, financeColors.income, financeColors.expense) {
    ColumnCartesianLayer.ColumnProvider.series(incomeColumn, expenseColumn)
  }
  val mergeMode = remember {
    { _: ExtraStore -> ColumnCartesianLayer.MergeMode.Grouped(columnSpacing = 4.dp) }
  }
  val layer = rememberColumnCartesianLayer(
    columnProvider = columnProvider,
    mergeMode = mergeMode
  )
  val marker = rememberWarmPocketMarker()
  val startAxis = VerticalAxis.rememberStart(
    valueFormatter = yAxisValueFormatter,
    label = rememberAxisLabelComponent(style = axisTextStyle),
    guideline = rememberAxisGuidelineComponent(fill = Fill(financeColors.divider))
  )
  val bottomAxis = HorizontalAxis.rememberBottom(
    valueFormatter = indexFormatter,
    label = rememberAxisLabelComponent(style = axisTextStyle),
    guideline = null
  )

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "Arus kas 5 bulan",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = colorScheme.onBackground
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        LegendDot(color = financeColors.income, label = "Masuk")
        LegendDot(color = financeColors.expense, label = "Keluar")
      }
    }
    Spacer(modifier = Modifier.height(12.dp))
    CartesianChartHost(
      chart = rememberCartesianChart(
        layer,
        startAxis = startAxis,
        bottomAxis = bottomAxis,
        marker = marker,
        layerPadding = { CartesianLayerPadding(unscalableEnd = 12.dp) }
      ),
      modelProducer = modelProducer,
      scrollState = rememberVicoScrollState(scrollEnabled = false),
      modifier = Modifier
        .fillMaxWidth()
        .height(164.dp)
    )
  }
}

@Composable
fun TrendLineChart(
  data: List<CashflowPoint>,
  modelProducer: CartesianChartModelProducer,
  modifier: Modifier = Modifier
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val months = data.map { it.label }

  LaunchedEffect(data, modelProducer) {
    modelProducer.runTransaction {
      lineModel {
        series(x = List(data.size) { it }, y = data.map { it.expense.toFloat() }, key = "expense")
      }
      extras { it[monthLabelsKey] = months }
    }
  }

  val axisTextStyle = remember(colorScheme.onSurfaceVariant, financeColors.isDark) {
    TextStyle(
      color = colorScheme.onSurfaceVariant,
      fontFamily = InterFontFamily,
      fontSize = 11.sp,
      fontFeatureSettings = "tnum"
    )
  }
  val expenseColor = financeColors.expense
  val areaGradient = remember(expenseColor, financeColors.isDark) {
    Brush.verticalGradient(
      colors = listOf(
        expenseColor.copy(alpha = if (financeColors.isDark) 0.28f else 0.22f),
        Color.Transparent
      )
    )
  }
  val line = LineCartesianLayer.rememberLine(
    fill = LineCartesianLayer.LineFill.single(Fill(expenseColor)),
    stroke = LineCartesianLayer.LineStroke.Continuous(thickness = 2.5.dp),
    areaFill = LineCartesianLayer.AreaFill.single(Fill(areaGradient)),
    interpolator = LineCartesianLayer.Interpolator.catmullRom()
  )
  val lineProvider = remember(line, expenseColor, financeColors.isDark) {
    LineCartesianLayer.LineProvider.series(line)
  }
  val layer = rememberLineCartesianLayer(lineProvider = lineProvider)
  val marker = rememberWarmPocketMarker()
  val startAxis = VerticalAxis.rememberStart(
    valueFormatter = yAxisValueFormatter,
    label = rememberAxisLabelComponent(style = axisTextStyle),
    guideline = rememberAxisGuidelineComponent(fill = Fill(financeColors.divider))
  )
  val bottomAxis = HorizontalAxis.rememberBottom(
    valueFormatter = indexFormatter,
    label = rememberAxisLabelComponent(style = axisTextStyle),
    guideline = null
  )

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "Tren pengeluaran",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = colorScheme.onBackground
      )
      LegendDot(color = expenseColor, label = "Pengeluaran")
    }
    Spacer(modifier = Modifier.height(12.dp))
    CartesianChartHost(
      chart = rememberCartesianChart(
        layer,
        startAxis = startAxis,
        bottomAxis = bottomAxis,
        marker = marker
      ),
      modelProducer = modelProducer,
      scrollState = rememberVicoScrollState(scrollEnabled = false),
      modifier = Modifier
        .fillMaxWidth()
        .height(152.dp)
    )
  }
}
