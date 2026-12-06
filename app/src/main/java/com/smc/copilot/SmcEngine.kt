package com.smc.copilot

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class TimeframeRule(val label: String) {
    H4("4H"),
    D1("Daily (1D)"),
    W1("Weekly (1W)"),
    M1("Monthly (1M)")
}

enum class TradeDirection(val arrow: String, val title: String) {
    BUY("▲ BUY", "Bullish Bias • Discount / OTE Zone"),
    SELL("▼ SELL", "Bearish Bias • Premium / OTE Zone")
}

data class SmcTradePlan(
    val symbol: String,
    val timeframe: TimeframeRule,
    val direction: TradeDirection,
    val swingHigh: Double,
    val swingLow: Double,
    val equilibrium: Double,
    val oteMin: Double,
    val oteMax: Double,
    val entryPrice: Double,
    val stopLossWithBuffer: Double,
    val targetTpMin1to3: Double,
    val maxRiskAmount: Double,
    val disciplineNote: String
)

object SmcEngine {

    fun buildPlan(
        symbol: String,
        timeframe: TimeframeRule,
        swingHigh: Double,
        swingLow: Double,
        capital: Double,
        riskPercentInput: Double,
        isBullishBias: Boolean
    ): SmcTradePlan {
        val safeHigh = max(swingHigh, swingLow + 0.01)
        val safeLow = min(swingLow, safeHigh - 0.01)
        val range = safeHigh - safeLow

        val eq = safeLow + range * 0.5
        val firstOte = if (isBullishBias) safeHigh - range * 0.786 else safeLow + range * 0.786
        val secondOte = if (isBullishBias) safeHigh - range * 0.618 else safeLow + range * 0.618
        val oteMin = min(firstOte, secondOte)
        val oteMax = max(firstOte, secondOte)

        val entry = (oteMin + oteMax) / 2.0
        val buffer = range * 0.04

        val sl = if (isBullishBias) safeLow - buffer else safeHigh + buffer
        val riskPerUnit = max(0.01, abs(entry - sl))
        val tp = if (isBullishBias) entry + (riskPerUnit * 3.0) else entry - (riskPerUnit * 3.0)

        val allowedRiskPct = riskPercentInput.coerceIn(0.1, 1.0)
        val maxRiskAmt = (max(0.0, capital) * allowedRiskPct) / 100.0

        val direction = if (isBullishBias) TradeDirection.BUY else TradeDirection.SELL
        val note = "HTF (${timeframe.label}) • Max ${allowedRiskPct}% Risk • CPI/FOMC/NFP में ट्रेड नहीं • कोई टिप्स/शॉर्टकट नहीं"

        return SmcTradePlan(
            symbol = symbol,
            timeframe = timeframe,
            direction = direction,
            swingHigh = safeHigh,
            swingLow = safeLow,
            equilibrium = eq,
            oteMin = oteMin,
            oteMax = oteMax,
            entryPrice = entry,
            stopLossWithBuffer = sl,
            targetTpMin1to3 = tp,
            maxRiskAmount = maxRiskAmt,
            disciplineNote = note
        )
    }
}
