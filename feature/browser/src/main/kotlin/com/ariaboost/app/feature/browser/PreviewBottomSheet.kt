package com.ariaboost.app.feature.browser

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ariaboost.app.common.ui.R as UiR
import com.ariaboost.app.component.browser.UrlFormatter
import com.ariaboost.app.component.browser.WebViewConfigurator
import com.ariaboost.app.component.browser.WebViewPool
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.BrowserDarkMode
import com.ariaboost.app.component.settings.UrlBoxDisplayMode

/**
 * Isolated link preview bottom sheet with its own temporary WebView that is
 * completely destroyed on dismiss to prevent memory leaks.
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreviewBottomSheet(
    originalUrl: String,
    settings: AppSettings,
    isSystemDark: Boolean,
    bypassInterceptors: Boolean = false,
    onOpenInTab: (String) -> Unit,
    onMagnetHandoff: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var currentUrl by remember(originalUrl) { mutableStateOf(originalUrl) }
    var darkOverride by remember { mutableStateOf<Boolean?>(null) }

    val previewWebView = remember {
        WebView(context).apply {
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val url = request.url?.toString().orEmpty()
                    if (url.startsWith("magnet:", ignoreCase = true)) {
                        onMagnetHandoff(url)
                        return true
                    }
                    return false
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    currentUrl = url.orEmpty().ifBlank { currentUrl }
                }
            }
            val effectiveDark = darkOverride ?: (settings.browserDarkMode == BrowserDarkMode.ALWAYS_ON || (settings.browserDarkMode == BrowserDarkMode.FOLLOW_THEME && isSystemDark))
            WebViewConfigurator.applySettings(
                webView = this,
                settings = settings,
                isSystemDarkTheme = effectiveDark,
                isIncognito = true,
                isDesktopMode = false,
            )
            loadUrl(originalUrl)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            WebViewPool.destroyQuietly(previewWebView)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(onClick = { if (previewWebView.canGoBack()) previewWebView.goBack() }) {
                    Icon(painterResource(UiR.drawable.ic_arrow_back), contentDescription = "Back")
                }
                IconButton(onClick = { if (previewWebView.canGoForward()) previewWebView.goForward() }) {
                    Icon(painterResource(UiR.drawable.ic_arrow_up), contentDescription = "Forward")
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    val formatted = if (settings.browserOldPreviewUrlStyle) {
                        currentUrl
                    } else {
                        UrlFormatter.formatForDisplay(currentUrl, "", UrlBoxDisplayMode.DOMAIN_NO_WWW)
                    }
                    Text(
                        text = formatted,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (bypassInterceptors) {
                        Text(
                            text = "Preview without filters",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                IconButton(
                    onClick = {
                        val next = !(darkOverride ?: isSystemDark)
                        darkOverride = next
                        WebViewConfigurator.applySettings(
                            webView = previewWebView,
                            settings = settings.copy(
                                browserDarkMode = if (next) BrowserDarkMode.ALWAYS_ON else BrowserDarkMode.ALWAYS_OFF,
                            ),
                            isSystemDarkTheme = next,
                            isIncognito = true,
                            isDesktopMode = false,
                        )
                    },
                ) {
                    Icon(painterResource(UiR.drawable.ic_info), contentDescription = "Toggle dark mode")
                }
                TextButton(onClick = { onOpenInTab(currentUrl); onDismiss() }) {
                    Text("Open")
                }
            }
            HorizontalDivider()
            AndroidView(
                factory = { previewWebView },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(480.dp),
            )
        }
    }
}
