package com.smc.copilot

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.Message
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private data class ChartSymbol(
    val label: String,
    val tvCode: String
)

private data class ChartTf(
    val label: String,
    val tvInterval: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF2563EB),
                    background = Color(0xFF070A0F),
                    surface = Color(0xFF111827)
                )
            ) {
                DirectChartWorkspace()
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun DirectChartWorkspace() {
    val symbols = remember {
        listOf(
            ChartSymbol("XAU/USD", "OANDA%3AXAUUSD"),
            ChartSymbol("NIFTY 50", "NSE%3ANIFTY"),
            ChartSymbol("BTC/USD", "BINANCE%3ABTCUSDT")
        )
    }
    val timeframes = remember {
        listOf(
            ChartTf("4H", "240"),
            ChartTf("1D", "1D"),
            ChartTf("1W", "1W"),
            ChartTf("1M", "1M")
        )
    }

    var activeSymbol by remember { mutableStateOf(symbols[0]) }
    var activeTf by remember { mutableStateOf(timeframes[1]) }
    var showOverlay by remember { mutableStateOf(true) }

    var chartView by remember { mutableStateOf<WebView?>(null) }
    var authPopup by remember { mutableStateOf<WebView?>(null) }

    fun buildChartUrl(sym: ChartSymbol, tf: ChartTf): String {
        return "https://www.tradingview.com/chart/?symbol=${sym.tvCode}&interval=${tf.tvInterval}"
    }

    LaunchedEffect(activeSymbol, activeTf) {
        chartView?.loadUrl(buildChartUrl(activeSymbol, activeTf))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070A0F))
    ) {
        // Top compact bar: Pairs + HTF + Overlay toggle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0D131F))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                symbols.forEach { sym ->
                    val selected = sym == activeSymbol
                    Button(
                        onClick = { activeSymbol = sym },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) Color(0xFF2563EB) else Color(0xFF182234)
                        ),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = sym.label,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                timeframes.forEach { tf ->
                    val selected = tf == activeTf
                    Button(
                        onClick = { activeTf = tf },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) Color(0xFF1D4ED8) else Color(0xFF141C2B)
                        ),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = tf.label,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Button(
                    onClick = { showOverlay = !showOverlay },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (showOverlay) Color(0xFF0F766E) else Color(0xFF1F2937)
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (showOverlay) "Guide ON" else "Guide OFF",
                        color = Color.White,
                        fontSize = 10.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Main Chart Area with on-chart SMC & HTF Swing tools
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color(0xFF070A0F))
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val host = FrameLayout(ctx)
                    val wv = WebView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(true)
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        settings.userAgentString = settings.userAgentString.replace("; wv", "")

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean = false
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?
                            ): Boolean {
                                val popup = WebView(ctx).apply {
                                    layoutParams = FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT
                                    )
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.javaScriptCanOpenWindowsAutomatically = true
                                    settings.userAgentString = settings.userAgentString.replace("; wv", "")
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageFinished(v: WebView?, url: String?) {
                                            if (url != null && url.startsWith("https://www.tradingview.com") && !url.contains("accounts.google.com")) {
                                                host.removeView(this@apply)
                                                authPopup = null
                                                reload()
                                            }
                                        }
                                    }
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onCloseWindow(window: WebView?) {
                                            host.removeView(window)
                                            authPopup = null
                                            reload()
                                        }
                                    }
                                }
                                authPopup = popup
                                host.addView(popup)
                                val transport = resultMsg?.obj as? WebView.WebViewTransport
                                transport?.webView = popup
                                resultMsg?.sendToTarget()
                                return true
                            }
                        }

                        loadUrl(buildChartUrl(activeSymbol, activeTf))
                    }
                    chartView = wv
                    host.addView(wv)
                    host
                }
            )

            // On-chart HTF Swing & SMC overlay strip at bottom of chart
            if (showOverlay && authPopup == null) {
                Surface(
                    color = Color(0xD90E1525),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "${activeSymbol.label} (${activeTf.label}) • HTF Swing 1000–2000+ Pips • Max 1% Risk",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "BUY: HTF Discount/POI se Opposite High/Liquidity tak | SELL: HTF Premium/POI se Opposite Low tak",
                            color = Color(0xFF93C5FD),
                            fontSize = 10.sp
                        )
                        Text(
                            text = "EXIT: Target/Structure shift par • Koi 100% pakki guarantee nahi",
                            color = Color(0xFFFDE68A),
                            fontSize = 10.sp
                        )
                    }
                }
            }

            if (authPopup != null) {
                Button(
                    onClick = {
                        authPopup?.let { p ->
                            (p.parent as? FrameLayout)?.removeView(p)
                            p.destroy()
                        }
                        authPopup = null
                        chartView?.reload()
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Login बंद करें", fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
