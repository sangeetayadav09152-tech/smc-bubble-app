package com.smc.copilot

import android.annotation.SuppressLint
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import androidx.compose.ui.viewinterop.AndroidView

private data class MarketPair(
    val label: String,
    val tvSymbolParam: String
)

private data class HigherTf(
    val label: String,
    val tvParam: String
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
                SmcChartTargetScreen(
                    onOpenBubble = {
                        startService(Intent(this, BubbleService::class.java))
                    }
                )
            }
        }
    }
}

private fun isDeviceOnline(webView: WebView): Boolean {
    val cm = webView.context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SmcChartTargetScreen(onOpenBubble: () -> Unit) {
    val pairs = remember {
        listOf(
            MarketPair("XAU/USD", "OANDA%3AXAUUSD"),
            MarketPair("NIFTY 50", "NSE%3ANIFTY"),
            MarketPair("BTC/USD", "BINANCE%3ABTCUSDT")
        )
    }
    val tfs = remember {
        listOf(
            HigherTf("4H", "240"),
            HigherTf("1D", "1D"),
            HigherTf("1W", "1W"),
            HigherTf("1M", "1M")
        )
    }

    var selectedPair by remember { mutableStateOf(pairs[0]) }
    var selectedTf by remember { mutableStateOf(tfs[1]) } // Default 1D for big HTF swings
    var isOnline by remember { mutableStateOf(true) }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var popupWebView by remember { mutableStateOf<WebView?>(null) }

    fun tvUrl(pair: MarketPair, tf: HigherTf): String {
        return "https://www.tradingview.com/chart/?symbol=${pair.tvSymbolParam}&interval=${tf.tvParam}"
    }

    LaunchedEffect(selectedPair, selectedTf) {
        webViewRef?.let { wv ->
            isOnline = isDeviceOnline(wv)
            wv.loadUrl(tvUrl(selectedPair, selectedTf))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F17))
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "SMC Chart • HTF Swing Target",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = if (isOnline) "● Online • Google Login Ready" else "● Offline (इंटरनेट चालू करें)",
                    color = if (isOnline) Color(0xFF22C55E) else Color(0xFFEF4444),
                    fontSize = 11.sp
                )
            }
            Button(
                onClick = onOpenBubble,
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text("Bubble", fontSize = 12.sp, maxLines = 1, softWrap = false)
            }
        }

        // Pair selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            pairs.forEach { p ->
                FilterChip(
                    selected = p == selectedPair,
                    onClick = { selectedPair = p },
                    label = { Text(p.label, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                )
            }
        }

        // Higher Timeframes (4H, 1D, 1W, 1M)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tfs.forEach { tf ->
                FilterChip(
                    selected = tf == selectedTf,
                    onClick = { selectedTf = tf },
                    modifier = Modifier.weight(1f),
                    label = { Text(tf.label, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                )
            }
        }

        // Main TradingView Chart first
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(430.dp)
                .background(Color(0xFF111827), RoundedCornerShape(14.dp))
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val container = FrameLayout(ctx)
                    val mainWv = WebView(ctx).apply {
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
                        settings.userAgentString = settings.userAgentString
                            .replace("; wv", "")

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                return false
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                view?.let { isOnline = isDeviceOnline(it) }
                            }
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
                                    settings.userAgentString = settings.userAgentString
                                        .replace("; wv", "")
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageFinished(v: WebView?, url: String?) {
                                            if (url != null && url.startsWith("https://www.tradingview.com") && !url.contains("accounts.google.com")) {
                                                container.removeView(this@apply)
                                                popupWebView = null
                                                mainWv.reload()
                                            }
                                        }
                                    }
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onCloseWindow(window: WebView?) {
                                            container.removeView(window)
                                            popupWebView = null
                                            mainWv.reload()
                                        }
                                    }
                                }
                                popupWebView = popup
                                container.addView(popup)
                                val transport = resultMsg?.obj as? WebView.WebViewTransport
                                transport?.webView = popup
                                resultMsg?.sendToTarget()
                                return true
                            }
                        }

                        isOnline = isDeviceOnline(this)
                        loadUrl(tvUrl(selectedPair, selectedTf))
                    }
                    webViewRef = mainWv
                    container.addView(mainWv)
                    container
                }
            )

            if (popupWebView != null) {
                Button(
                    onClick = {
                        popupWebView?.let { p ->
                            (p.parent as? FrameLayout)?.removeView(p)
                            p.destroy()
                        }
                        popupWebView = null
                        webViewRef?.reload()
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

        // Clean HTF Swing Target Reference Card (No manual BUY/SELL toggle, no checklist)
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${selectedPair.label} • ${selectedTf.label} Big Swing Target Guide",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = "▲ BUY Swing Target: HTF Discount / Low POI se upar Opposite High / Liquidity Zone tak (1000–2000+ pips ke liye 4H/1D/1W swing structure dekhein).",
                    color = Color(0xFF4ADE80),
                    fontSize = 12.sp
                )
                Text(
                    text = "▼ SELL Swing Target: HTF Premium / High POI se neeche Opposite Low / Liquidity Zone tak.",
                    color = Color(0xFFF87171),
                    fontSize = 12.sp
                )
                Text(
                    text = "EXIT: Target zone reach hone ya structure break par • Max 1% risk • Koi pakki guarantee nahi.",
                    color = Color(0xFFFDE68A),
                    fontSize = 12.sp
                )
            }
        }
    }
}
