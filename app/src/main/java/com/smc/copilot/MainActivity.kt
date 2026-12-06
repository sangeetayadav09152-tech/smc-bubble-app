package com.smc.copilot

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Locale

private data class SymbolOption(
    val label: String,
    val tvSymbol: String
)

private data class TfOption(
    val label: String,
    val tvInterval: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF3B82F6),
                    background = Color(0xFF0B0F17),
                    surface = Color(0xFF111827)
                )
            ) {
                SmcTradingViewScreen(
                    onOpenBubble = {
                        startService(Intent(this, BubbleService::class.java))
                    }
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SmcTradingViewScreen(onOpenBubble: () -> Unit) {
    val symbols = remember {
        listOf(
            SymbolOption("XAU/USD (Gold)", "OANDA:XAUUSD"),
            SymbolOption("NIFTY 50", "NSE:NIFTY"),
            SymbolOption("BTC/USD", "BINANCE:BTCUSDT")
        )
    }
    val timeframes = remember {
        listOf(
            TfOption("4H", "240"),
            TfOption("Daily (1D)", "1D"),
            TfOption("Weekly (1W)", "1W"),
            TfOption("Monthly (1M)", "1M")
        )
    }

    var selectedSymbol by remember { mutableStateOf(symbols[0]) }
    var selectedTf by remember { mutableStateOf(timeframes[0]) }
    var direction by remember { mutableStateOf("BUY") } // "BUY" or "SELL"

    // SMC rules checklist (arrow appears ONLY when all rules are complete)
    var liquiditySwept by remember { mutableStateOf(false) }
    var poiAndZoneReady by remember { mutableStateOf(false) }
    var noHighImpactNews by remember { mutableStateOf(true) }
    var ownAnalysisNoTips by remember { mutableStateOf(true) }

    var swingHighText by remember { mutableStateOf("2680.0") }
    var swingLowText by remember { mutableStateOf("2620.0") }
    var capitalText by remember { mutableStateOf("1000.0") }
    var riskPercentText by remember { mutableStateOf("1.0") }

    val allRulesMet = liquiditySwept && poiAndZoneReady && noHighImpactNews && ownAnalysisNoTips

    val swingHigh = swingHighText.toDoubleOrNull() ?: 2680.0
    val swingLow = swingLowText.toDoubleOrNull() ?: 2620.0
    val highVal = maxOf(swingHigh, swingLow + 0.01)
    val lowVal = minOf(swingLow, highVal - 0.01)
    val eq = (highVal + lowVal) / 2.0
    val capital = capitalText.toDoubleOrNull() ?: 1000.0
    val riskPct = (riskPercentText.toDoubleOrNull() ?: 1.0).coerceIn(0.1, 1.0)
    val maxRiskAmount = capital * (riskPct / 100.0)

    val entryPrice = if (direction == "BUY") {
        lowVal + (highVal - lowVal) * 0.25
    } else {
        highVal - (highVal - lowVal) * 0.25
    }
    val slPrice = if (direction == "BUY") {
        lowVal - (highVal - lowVal) * 0.05
    } else {
        highVal + (highVal - lowVal) * 0.05
    }
    val tpPrice = if (direction == "BUY") {
        entryPrice + kotlin.math.abs(entryPrice - slPrice) * 3.0
    } else {
        entryPrice - kotlin.math.abs(slPrice - entryPrice) * 3.0
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun buildTvHtml(symbol: String, interval: String): String {
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <style>
                html, body, #tv_chart { margin: 0; padding: 0; width: 100%; height: 100%; background-color: #0B0F17; overflow: hidden; }
              </style>
            </head>
            <body>
              <div id="tv_chart"></div>
              <script type="text/javascript" src="https://s3.tradingview.com/tv.js"></script>
              <script type="text/javascript">
                new TradingView.widget({
                  "autosize": true,
                  "symbol": "$symbol",
                  "interval": "$interval",
                  "timezone": "Asia/Kolkata",
                  "theme": "dark",
                  "style": "1",
                  "locale": "in",
                  "toolbar_bg": "#0B0F17",
                  "enable_publishing": false,
                  "allow_symbol_change": true,
                  "container_id": "tv_chart"
                });
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    LaunchedEffect(selectedSymbol, selectedTf) {
        webViewRef?.loadDataWithBaseURL(
            "https://www.tradingview.com",
            buildTvHtml(selectedSymbol.tvSymbol, selectedTf.tvInterval),
            "text/html",
            "UTF-8",
            null
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F17))
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SMC Co-Pilot • TradingView",
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Button(
                onClick = onOpenBubble,
                shape = RoundedCornerShape(20.dp)
            ) {
                Text("Bubble", fontSize = 12.sp, maxLines = 1, softWrap = false)
            }
        }

        // Symbols row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            symbols.forEach { sym ->
                val active = sym == selectedSymbol
                FilterChip(
                    selected = active,
                    onClick = { selectedSymbol = sym },
                    label = {
                        Text(
                            text = sym.label,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                )
            }
        }

        // Higher Timeframes (4H, 1D, 1W, 1M) - single line labels so text never wraps vertically
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            timeframes.forEach { tf ->
                val active = tf == selectedTf
                FilterChip(
                    selected = active,
                    onClick = { selectedTf = tf },
                    modifier = Modifier.weight(1f),
                    label = {
                        Text(
                            text = if (tf.label == "Monthly (1M)") "1M" else if (tf.label == "Weekly (1W)") "1W" else if (tf.label == "Daily (1D)") "1D" else "4H",
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                )
            }
        }

        // Direction selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { direction = "BUY" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (direction == "BUY") Color(0xFF16A34A) else Color(0xFF1F2937)
                )
            ) {
                Text("▲ BUY SETUP", color = Color.White, maxLines = 1, softWrap = false)
            }
            Button(
                onClick = { direction = "SELL" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (direction == "SELL") Color(0xFFDC2626) else Color(0xFF1F2937)
                )
            ) {
                Text("▼ SELL SETUP", color = Color.White, maxLines = 1, softWrap = false)
            }
        }

        // Live TradingView Chart
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(Color(0xFF111827), RoundedCornerShape(14.dp))
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        webViewClient = WebViewClient()
                        loadDataWithBaseURL(
                            "https://www.tradingview.com",
                            buildTvHtml(selectedSymbol.tvSymbol, selectedTf.tvInterval),
                            "text/html",
                            "UTF-8",
                            null
                        )
                        webViewRef = this
                    }
                }
            )
        }

        // SMC Arrow Gate Banner: Arrow appears ONLY after ALL rules are complete
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (allRulesMet) {
                    val arrowColor = if (direction == "BUY") Color(0xFF22C55E) else Color(0xFFEF4444)
                    Canvas(modifier = Modifier.size(54.dp)) {
                        val w = size.width
                        val h = size.height
                        val path = Path()
                        if (direction == "BUY") {
                            // Upward BUY arrow
                            path.moveTo(w * 0.5f, h * 0.12f)
                            path.lineTo(w * 0.85f, h * 0.52f)
                            path.lineTo(w * 0.64f, h * 0.52f)
                            path.lineTo(w * 0.64f, h * 0.88f)
                            path.lineTo(w * 0.36f, h * 0.88f)
                            path.lineTo(w * 0.36f, h * 0.52f)
                            path.lineTo(w * 0.15f, h * 0.52f)
                            path.close()
                        } else {
                            // Downward SELL arrow
                            path.moveTo(w * 0.5f, h * 0.88f)
                            path.lineTo(w * 0.85f, h * 0.48f)
                            path.lineTo(w * 0.64f, h * 0.48f)
                            path.lineTo(w * 0.64f, h * 0.12f)
                            path.lineTo(w * 0.36f, h * 0.12f)
                            path.lineTo(w * 0.36f, h * 0.48f)
                            path.lineTo(w * 0.15f, h * 0.48f)
                            path.close()
                        }
                        drawPath(path = path, color = arrowColor)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (direction == "BUY") "▲ BUY ARROW ACTIVE (सारे SMC नियम पूरे)" else "▼ SELL ARROW ACTIVE (सारे SMC नियम पूरे)",
                            color = arrowColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Entry: ${String.format(Locale.US, "%.2f", entryPrice)} | SL: ${String.format(Locale.US, "%.2f", slPrice)} | TP: ${String.format(Locale.US, "%.2f", tpPrice)}",
                            color = Color(0xFFE5E7EB),
                            fontSize = 12.sp
                        )
                    }
                } else {
                    Text(
                        text = "⏸ NO ARROW YET — पहले सभी SMC नियम पूरे करें (Liquidity Sweep + POI/Order Block + News Filter + Own Analysis)",
                        color = Color(0xFFFBBF24),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // SMC Rules Checklist
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "SMC नियम चेकलिस्ट (सब पूरे होने पर ही एरो आएगा)",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                RuleRow("1. Liquidity Sweep पूरा हुआ (${selectedTf.label})", liquiditySwept) { liquiditySwept = it }
                RuleRow("2. POI / Order Block + सही Zone मिला", poiAndZoneReady) { poiAndZoneReady = it }
                RuleRow("3. CPI / FOMC / NFP हाई-इम्पैक्ट न्यूज़ नहीं है", noHighImpactNews) { noHighImpactNews = it }
                RuleRow("4. खुद का एनालिसिस (कोई टिप्स/शॉर्टकट नहीं)", ownAnalysisNoTips) { ownAnalysisNoTips = it }
            }
        }

        // Levels & Risk inputs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = swingHighText,
                onValueChange = { swingHighText = it },
                label = { Text("Swing High") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = swingLowText,
                onValueChange = { swingLowText = it },
                label = { Text("Swing Low") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = capitalText,
                onValueChange = { capitalText = it },
                label = { Text("Capital") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = riskPercentText,
                onValueChange = { riskPercentText = it },
                label = { Text("Risk % (Max 1%)") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }

        Text(
            text = "Eq (0.5): ${String.format(Locale.US, "%.2f", eq)} • Max Risk (≤1%): ${String.format(Locale.US, "%.2f", maxRiskAmount)}",
            color = Color(0xFF9CA3AF),
            fontSize = 12.sp
        )
    }
}

@Composable
private fun RuleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = Color(0xFFE5E7EB),
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
