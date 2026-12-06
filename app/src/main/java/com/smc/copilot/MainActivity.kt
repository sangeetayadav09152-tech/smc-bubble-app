package com.smc.copilot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

private data class CandleBar(
    val open: Double,
    val close: Double,
    val high: Double,
    val low: Double
)

private fun generateCandles(
    symbol: String,
    tf: TimeframeRule,
    swingHigh: Double,
    swingLow: Double,
    isBullish: Boolean,
    seedKey: Int
): List<CandleBar> {
    val rng = Random(symbol.hashCode() + tf.name.hashCode() + seedKey)
    val safeHigh = max(swingHigh, swingLow + 0.01)
    val safeLow = min(swingLow, safeHigh - 0.01)
    val step = max(0.05, (safeHigh - safeLow) / 14.0)

    var price = if (isBullish) safeLow + (safeHigh - safeLow) * 0.25 else safeHigh - (safeHigh - safeLow) * 0.25
    val list = mutableListOf<CandleBar>()

    for (i in 0 until 24) {
        val drift = if (isBullish) step * 0.14 else -step * 0.14
        val delta = (rng.nextDouble() - 0.48) * step + drift
        val open = price
        val close = max(0.01, open + delta)
        val high = max(open, close) + rng.nextDouble() * step * 0.45
        val low = max(0.01, min(open, close) - rng.nextDouble() * step * 0.45)
        list.add(CandleBar(open, close, high, low))
        price = close
    }
    return list
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SmcAppScreen()
                }
            }
        }
    }
}

@Composable
fun SmcAppScreen() {
    val symbols = listOf("XAU/USD (Gold)", "NIFTY 50", "BTC/USD")
    var selectedSymbol by remember { mutableStateOf(symbols.first()) }
    var selectedTf by remember { mutableStateOf(TimeframeRule.H4) }
    var isBullish by remember { mutableStateOf(true) }
    var chartSeed by remember { mutableIntStateOf(1) }

    var highText by remember { mutableStateOf("2680.0") }
    var lowText by remember { mutableStateOf("2620.0") }
    var capitalText by remember { mutableStateOf("1000.0") }
    var riskPctText by remember { mutableStateOf("1.0") }

    val swingHigh = highText.toDoubleOrNull() ?: 2680.0
    val swingLow = lowText.toDoubleOrNull() ?: 2620.0

    val plan by remember(selectedSymbol, selectedTf, isBullish, swingHigh, swingLow, capitalText, riskPctText) {
        derivedStateOf {
            SmcEngine.buildPlan(
                symbol = selectedSymbol,
                timeframe = selectedTf,
                swingHigh = swingHigh,
                swingLow = swingLow,
                capital = capitalText.toDoubleOrNull() ?: 1000.0,
                riskPercentInput = riskPctText.toDoubleOrNull() ?: 1.0,
                isBullishBias = isBullish
            )
        }
    }

    val candles by remember(selectedSymbol, selectedTf, swingHigh, swingLow, isBullish, chartSeed) {
        derivedStateOf {
            generateCandles(selectedSymbol, selectedTf, swingHigh, swingLow, isBullish, chartSeed)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("SMC Co-Pilot", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Button(onClick = { chartSeed += 1 }) {
                Text("नया चार्ट")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            symbols.forEach { sym ->
                FilterChip(
                    selected = selectedSymbol == sym,
                    onClick = { selectedSymbol = sym },
                    label = { Text(sym) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeframeRule.entries.forEach { tf ->
                FilterChip(
                    selected = selectedTf == tf,
                    onClick = { selectedTf = tf },
                    label = { Text(tf.label) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { isBullish = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isBullish) Color(0xFF1B5E20) else Color(0xFF263238)
                )
            ) { Text("▲ BUY") }

            Button(
                onClick = { isBullish = false },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!isBullish) Color(0xFF7F1D1D) else Color(0xFF263238)
                )
            ) { Text("▼ SELL") }
        }

        // नेटिव चार्ट कैनवास (कैंडल्स + OTE ज़ोन + SL/TP लाइन + BUY/SELL एरो)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .background(Color(0xFF0C111B), RoundedCornerShape(10.dp))
                .padding(8.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val allHighs = candles.maxOfOrNull { it.high } ?: plan.swingHigh
                val allLows = candles.minOfOrNull { it.low } ?: plan.swingLow
                val topPrice = maxOf(allHighs, plan.stopLossWithBuffer, plan.targetTpMin1to3)
                val botPrice = minOf(allLows, plan.stopLossWithBuffer, plan.targetTpMin1to3)
                val span = max(0.01, topPrice - botPrice)

                fun yFor(price: Double): Float {
                    val ratio = ((price - botPrice) / span).toFloat()
                    return size.height - (ratio * size.height)
                }

                // OTE ज़ोन (0.618 - 0.786)
                val yOteTop = yFor(plan.oteMax)
                val yOteBot = yFor(plan.oteMin)
                drawRect(
                    color = Color(0x33D29922),
                    topLeft = Offset(0f, min(yOteTop, yOteBot)),
                    size = Size(size.width, max(6f, abs(yOteBot - yOteTop)))
                )

                // SL लाइन (लाल)
                val ySl = yFor(plan.stopLossWithBuffer)
                drawLine(
                    color = Color(0xFFF85149),
                    start = Offset(0f, ySl),
                    end = Offset(size.width, ySl),
                    strokeWidth = 2.5f
                )

                // TP लाइन (हरा)
                val yTp = yFor(plan.targetTpMin1to3)
                drawLine(
                    color = Color(0xFF3FB950),
                    start = Offset(0f, yTp),
                    end = Offset(size.width, yTp),
                    strokeWidth = 2.5f
                )

                // कैंडल्स (Blue = Bullish, Dark = Bearish)
                val count = max(1, candles.size)
                val stepW = size.width / count
                val bodyW = max(5f, stepW * 0.58f)

                candles.forEachIndexed { index, bar ->
                    val cx = index * stepW + stepW / 2f
                    val bull = bar.close >= bar.open
                    val wickColor = if (bull) Color(0xFF388BFD) else Color(0xFF8B949E)
                    val bodyColor = if (bull) Color(0xFF1F6FEB) else Color(0xFF21262D)

                    drawLine(
                        color = wickColor,
                        start = Offset(cx, yFor(bar.high)),
                        end = Offset(cx, yFor(bar.low)),
                        strokeWidth = 2f
                    )

                    val yTop = yFor(max(bar.open, bar.close))
                    val yBot = yFor(min(bar.open, bar.close))
                    drawRect(
                        color = bodyColor,
                        topLeft = Offset(cx - bodyW / 2f, yTop),
                        size = Size(bodyW, max(3f, yBot - yTop))
                    )
                }

                // BUY या SELL एरो मार्कर
                val arrowX = (count - 3).coerceAtLeast(1) * stepW + stepW / 2f
                val arrowY = yFor(plan.entryPrice)
                val arrowPath = Path().apply {
                    if (isBullish) {
                        moveTo(arrowX, arrowY - 14f)
                        lineTo(arrowX - 13f, arrowY + 10f)
                        lineTo(arrowX + 13f, arrowY + 10f)
                        close()
                    } else {
                        moveTo(arrowX, arrowY + 14f)
                        lineTo(arrowX - 13f, arrowY - 10f)
                        lineTo(arrowX + 13f, arrowY - 10f)
                        close()
                    }
                }
                drawPath(
                    path = arrowPath,
                    color = if (isBullish) Color(0xFF3FB950) else Color(0xFFF85149)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = highText,
                onValueChange = { highText = it },
                label = { Text("Swing High") },
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = lowText,
                onValueChange = { lowText = it },
                label = { Text("Swing Low") },
                modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = capitalText,
                onValueChange = { capitalText = it },
                label = { Text("Capital") },
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = riskPctText,
                onValueChange = { riskPctText = it },
                label = { Text("Risk % (Max 1%)") },
                modifier = Modifier.weight(1f)
            )
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${plan.direction.arrow}  |  ${plan.symbol} (${plan.timeframe.label})",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isBullish) Color(0xFF4ADE80) else Color(0xFFF87171)
                )
                Text(plan.direction.title, fontSize = 13.sp, color = Color.LightGray)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Equilibrium (0.5): ${fmt(plan.equilibrium)}")
                Text("OTE Zone (0.618–0.786): ${fmt(plan.oteMin)} – ${fmt(plan.oteMax)}")
                Text("Entry Level: ${fmt(plan.entryPrice)}", fontWeight = FontWeight.SemiBold)
                Text("SL (with Buffer): ${fmt(plan.stopLossWithBuffer)}", color = Color(0xFFF87171))
                Text("TP / Target (Min 1:3): ${fmt(plan.targetTpMin1to3)}", color = Color(0xFF4ADE80))
                Text("Max Risk (≤1%): ${fmt(plan.maxRiskAmount)}", color = Color(0xFFFBBF24))
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1F242D)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = plan.disciplineNote,
                modifier = Modifier.padding(12.dp),
                fontSize = 12.sp,
                color = Color(0xFFE2E8F0)
            )
        }
    }
}

private fun fmt(value: Double): String = String.format(Locale.US, "%.2f", value)
