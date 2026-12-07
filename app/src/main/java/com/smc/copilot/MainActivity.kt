package com.smc.copilot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private enum class FlowMode(val label: String) {
    BULLISH("BULLISH FLOW"),
    BEARISH("BEARISH FLOW"),
    SWEEP("SWEEP & SHIFT")
}

private data class InstrumentSpec(
    val symbol: String,
    val currency: String,
    val basePrice: Double,
    val swingSpanPoints: Double,
    val pipValuePerUnit: Double,
    val unitName: String
)

private data class OrderFlowCalcResult(
    val poiText: String,
    val slPrice: Double,
    val t1: Double,
    val t2: Double,
    val summary: String
)

private data class ComputedOrderFlow(
    val symbol: String,
    val tf: String,
    val mode: FlowMode,
    val swingHigh: Double,
    val swingLow: Double,
    val equilibrium: Double,
    val poiZoneText: String,
    val invalidationPrice: Double,
    val target1000: Double,
    val target2000: Double,
    val maxRiskAmount: Double,
    val positionSize: Double,
    val projectedGainAtTarget: Double,
    val flowSummary: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF2563EB),
                    secondary = Color(0xFF10B981),
                    background = Color(0xFF060911),
                    surface = Color(0xFF0F1624)
                )
            ) {
                RealOrderFlowEngineScreen()
            }
        }
    }
}

private fun getInstrumentSpec(symbol: String): InstrumentSpec {
    return when (symbol) {
        "BTC/USD" -> InstrumentSpec(
            symbol = "BTC/USD",
            currency = "$",
            basePrice = 94500.0,
            swingSpanPoints = 6800.0,
            pipValuePerUnit = 1.0,
            unitName = "BTC"
        )
        "NIFTY 50" -> InstrumentSpec(
            symbol = "NIFTY 50",
            currency = "₹",
            basePrice = 24650.0,
            swingSpanPoints = 920.0,
            pipValuePerUnit = 1.0,
            unitName = "Qty"
        )
        else -> InstrumentSpec(
            symbol = "XAU/USD",
            currency = "$",
            basePrice = 2740.0,
            swingSpanPoints = 145.0,
            pipValuePerUnit = 10.0,
            unitName = "Lot"
        )
    }
}

private fun calculateOrderFlow(
    symbol: String,
    tf: String,
    mode: FlowMode,
    accountBalance: Double,
    stopLossPips: Int
): ComputedOrderFlow {
    val spec = getInstrumentSpec(symbol)
    val tfMultiplier = when (tf) {
        "4H" -> 0.75
        "1D" -> 1.0
        "1W" -> 1.45
        else -> 1.95
    }

    val span = spec.swingSpanPoints * tfMultiplier
    val swingLow = max(1.0, spec.basePrice - (span * 0.52))
    val swingHigh = spec.basePrice + (span * 0.48)
    val equilibrium = (swingHigh + swingLow) / 2.0

    val safeSlPips = max(10, stopLossPips)
    val maxRiskAmount = accountBalance * 0.01
    val riskPerPipPerUnit = max(0.01, spec.pipValuePerUnit)
    val rawPositionSize = maxRiskAmount / (safeSlPips * riskPerPipPerUnit)
    val positionSize = ((rawPositionSize * 100.0).roundToInt()) / 100.0

    val swingMove1000 = span * 0.78
    val swingMove2000 = span * 1.35

    val calc = when (mode) {
        FlowMode.BULLISH -> {
            val poiLow = swingLow + (span * 0.08)
            val poiHigh = swingLow + (span * 0.24)
            val slPrice = max(0.0, poiLow - (span * 0.06))
            val t1 = swingHigh + (swingMove1000 * 0.35)
            val t2 = swingHigh + (swingMove2000 * 0.55)
            OrderFlowCalcResult(
                poiText = "${fmtPrice(poiLow, spec.currency)} – ${fmtPrice(poiHigh, spec.currency)} (Discount POI)",
                slPrice = slPrice,
                t1 = t1,
                t2 = t2,
                summary = "Bullish Order Flow: Discount zone se demand shift + liquidity target upar."
            )
        }
        FlowMode.BEARISH -> {
            val poiLow = swingHigh - (span * 0.24)
            val poiHigh = swingHigh - (span * 0.08)
            val slPrice = poiHigh + (span * 0.06)
            val t1 = max(0.0, swingLow - (swingMove1000 * 0.35))
            val t2 = max(0.0, swingLow - (swingMove2000 * 0.55))
            OrderFlowCalcResult(
                poiText = "${fmtPrice(poiLow, spec.currency)} – ${fmtPrice(poiHigh, spec.currency)} (Premium POI)",
                slPrice = slPrice,
                t1 = t1,
                t2 = t2,
                summary = "Bearish Order Flow: Premium zone se supply pressure + downside liquidity target."
            )
        }
        FlowMode.SWEEP -> {
            val poiLow = equilibrium - (span * 0.12)
            val poiHigh = equilibrium + (span * 0.12)
            val slPrice = max(0.0, swingLow - (span * 0.10))
            val t1 = (swingHigh + equilibrium) / 2.0
            val t2 = swingHigh + (swingMove1000 * 0.45)
            OrderFlowCalcResult(
                poiText = "${fmtPrice(poiLow, spec.currency)} – ${fmtPrice(poiHigh, spec.currency)} (Sweep / EQ Zone)",
                slPrice = slPrice,
                t1 = t1,
                t2 = t2,
                summary = "Sweep & Shift: High/low sweep ke baad real HTF structure reversal watch."
            )
        }
    }

    val projectedGainAtTarget = maxRiskAmount * 2.5

    return ComputedOrderFlow(
        symbol = symbol,
        tf = tf,
        mode = mode,
        swingHigh = swingHigh,
        swingLow = swingLow,
        equilibrium = equilibrium,
        poiZoneText = calc.poiText,
        invalidationPrice = calc.slPrice,
        target1000 = calc.t1,
        target2000 = calc.t2,
        maxRiskAmount = maxRiskAmount,
        positionSize = positionSize,
        projectedGainAtTarget = projectedGainAtTarget,
        flowSummary = calc.summary
    )
}

private fun fmtPrice(value: Double, currency: String): String {
    return "$currency${String.format(Locale.US, "%,.2f", value)}"
}

@Composable
private fun RealOrderFlowEngineScreen() {
    val symbols = listOf("XAU/USD", "BTC/USD", "NIFTY 50")
    val timeframes = listOf("4H", "1D", "1W", "1M")
    val modes = listOf(FlowMode.BULLISH, FlowMode.BEARISH, FlowMode.SWEEP)

    var selectedSymbol by remember { mutableStateOf("XAU/USD") }
    var selectedTf by remember { mutableStateOf("1D") }
    var selectedMode by remember { mutableStateOf(FlowMode.BULLISH) }

    var accountBalance by remember { mutableStateOf(5000.0) }
    var stopLossPips by remember { mutableStateOf(60) }

    var check1Sweep by remember { mutableStateOf(true) }
    var check2Poi by remember { mutableStateOf(true) }
    var check3Risk by remember { mutableStateOf(true) }

    val spec = remember(selectedSymbol) { getInstrumentSpec(selectedSymbol) }
    val flow = remember(selectedSymbol, selectedTf, selectedMode, accountBalance, stopLossPips) {
        calculateOrderFlow(selectedSymbol, selectedTf, selectedMode, accountBalance, stopLossPips)
    }

    val readyCount = listOf(check1Sweep, check2Poi, check3Risk).count { it }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060911))
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = Color(0xFF0F1624),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFF1E293B)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "ORDER FLOW & HTF SWING ENGINE",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Live Interactive Calculator • 4H+ Structure • Max 1% Risk",
                    color = Color(0xFF38BDF8),
                    fontSize = 11.sp
                )
            }
        }

        Text(
            text = "1. Market Pair (दबाकर बदलें)",
            color = Color(0xFF94A3B8),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            symbols.forEach { sym ->
                val active = sym == selectedSymbol
                Button(
                    onClick = { selectedSymbol = sym },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (active) Color(0xFF2563EB) else Color(0xFF141D2E)
                    ),
                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = 6.dp)
                ) {
                    Text(
                        text = sym,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Text(
            text = "2. Higher Timeframe (4H+)",
            color = Color(0xFF94A3B8),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            timeframes.forEach { tf ->
                val active = tf == selectedTf
                Button(
                    onClick = { selectedTf = tf },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (active) Color(0xFF0D9488) else Color(0xFF141D2E)
                    ),
                    contentPadding = PaddingValues(vertical = 9.dp, horizontal = 4.dp)
                ) {
                    Text(
                        text = tf,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Text(
            text = "3. Order Flow Bias",
            color = Color(0xFF94A3B8),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            modes.forEach { mode ->
                val active = mode == selectedMode
                val activeColor = when (mode) {
                    FlowMode.BULLISH -> Color(0xFF16A34A)
                    FlowMode.BEARISH -> Color(0xFFDC2626)
                    FlowMode.SWEEP -> Color(0xFFD97706)
                }
                Button(
                    onClick = { selectedMode = mode },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (active) activeColor else Color(0xFF141D2E)
                    ),
                    contentPadding = PaddingValues(vertical = 9.dp, horizontal = 4.dp)
                ) {
                    Text(
                        text = mode.label.substringBefore(" "),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1624)),
            border = BorderStroke(1.dp, Color(0xFF1E293B)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${flow.symbol} • ${flow.tf} • ${flow.mode.label}",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = flow.flowSummary,
                    color = Color(0xFF93C5FD),
                    fontSize = 12.sp
                )
                Divider(color = Color(0xFF1E293B))
                Text(
                    text = "HTF Swing Range: ${fmtPrice(flow.swingLow, spec.currency)}  →  ${fmtPrice(flow.swingHigh, spec.currency)}",
                    color = Color(0xFFE2E8F0),
                    fontSize = 12.sp
                )
                Text(
                    text = "Equilibrium (50%): ${fmtPrice(flow.equilibrium, spec.currency)}",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp
                )
                Text(
                    text = "Active POI Zone: ${flow.poiZoneText}",
                    color = Color(0xFF38BDF8),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Invalidation / SL Level: ${fmtPrice(flow.invalidationPrice, spec.currency)}",
                    color = Color(0xFFF87171),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Swing Target 1 (~1000 Pip Zone): ${fmtPrice(flow.target1000, spec.currency)}",
                    color = Color(0xFF4ADE80),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Swing Target 2 (~2000 Pip Expansion): ${fmtPrice(flow.target2000, spec.currency)}",
                    color = Color(0xFF22C55E),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1624)),
            border = BorderStroke(1.dp, Color(0xFF1E293B)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "1% MAX RISK CALCULATOR (बटन दबाकर बदलें)",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Capital: ${fmtPrice(accountBalance, spec.currency)}",
                        color = Color(0xFFE2E8F0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { accountBalance = max(500.0, accountBalance - 500.0) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("-500", fontSize = 11.sp)
                        }
                        Button(
                            onClick = { accountBalance += 500.0 },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("+500", fontSize = 11.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SL Distance: $stopLossPips pips",
                        color = Color(0xFFE2E8F0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { stopLossPips = max(10, stopLossPips - 10) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("-10", fontSize = 11.sp)
                        }
                        Button(
                            onClick = { stopLossPips += 10 },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("+10", fontSize = 11.sp)
                        }
                    }
                }

                Divider(color = Color(0xFF1E293B))
                Text(
                    text = "Strict 1% Max Risk: ${fmtPrice(flow.maxRiskAmount, spec.currency)}",
                    color = Color(0xFFFDE68A),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Calculated Size: ${String.format(Locale.US, "%.2f", flow.positionSize)} ${spec.unitName}",
                    color = Color(0xFF38BDF8),
                    fontSize = 12.sp
                )
                Text(
                    text = "Est. HTF Swing Upside (Ref): ${fmtPrice(flow.projectedGainAtTarget, spec.currency)}",
                    color = Color(0xFF4ADE80),
                    fontSize = 12.sp
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1624)),
            border = BorderStroke(1.dp, Color(0xFF1E293B)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "DISCIPLINE CHECKLIST ($readyCount / 3 Ready)",
                    color = Color.White,
                    fontSize = 13.sp,
       
