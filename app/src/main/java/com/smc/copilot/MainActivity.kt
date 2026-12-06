package com.subham.smccopilot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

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

    var highText by remember { mutableStateOf("2680.0") }
    var lowText by remember { mutableStateOf("2620.0") }
    var capitalText by remember { mutableStateOf("1000.0") }
    var riskPctText by remember { mutableStateOf("1.0") }

    val plan by remember(selectedSymbol, selectedTf, isBullish, highText, lowText, capitalText, riskPctText) {
        derivedStateOf {
            SmcEngine.buildPlan(
                symbol = selectedSymbol,
                timeframe = selectedTf,
                swingHigh = highText.toDoubleOrNull() ?: 2680.0,
                swingLow = lowText.toDoubleOrNull() ?: 2620.0,
                capital = capitalText.toDoubleOrNull() ?: 1000.0,
                riskPercentInput = riskPctText.toDoubleOrNull() ?: 1.0,
                isBullishBias = isBullish
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("SMC AI Co-Pilot (Native Android)", fontSize = 20.sp, fontWeight = FontWeight.Bold)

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
            ) { Text("▲ BUY Bias") }

            Button(
                onClick = { isBullish = false },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!isBullish) Color(0xFF7F1D1D) else Color(0xFF263238)
                )
            ) { Text("▼ SELL Bias") }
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

