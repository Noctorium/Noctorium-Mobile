package app.noctorium.android.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.MotionEvent
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.noctorium.core.AppState
import app.noctorium.language.t
import app.noctorium.lyrics.isLyricsPage
import app.noctorium.lyrics.TIDY_LYRICS_PAGE
import app.noctorium.lyrics.isPartOfLyricsPage
import java.io.ByteArrayInputStream

/** The page a source keeps its lyrics on, among the lyrics: the real one, which goes nowhere else by itself. */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
internal fun LyricsPageHere(url: String?, source: String, state: AppState) {
    var web by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    BackHandler(enabled = canGoBack) { web?.goBack() }
    LaunchedEffect(web, url) {
        if (url != null) {
            failed = false
            web?.loadUrl(url)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(source, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            SkinnedTextButton({ (web?.url?.takeIf(::isLyricsPage) ?: url)?.let(state::openExternalUrl) }) { Text(t("Open in browser"), fontSize = 11.sp) }
            IconButton({ state.showLyricsPageHere(false) }, Modifier.size(36.dp)) { Icon(Glyph.CLOSE.image, t("Close"), Modifier.size(18.dp)) }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        // A finger on the page scrolls the page, rather than pulling the player down.
                        setOnTouchListener { view, event ->
                            if (event.actionMasked == MotionEvent.ACTION_DOWN) view.parent?.requestDisallowInterceptTouchEvent(true)
                            false
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val to = request.url.toString()
                                if (!request.isForMainFrame || isLyricsPage(to)) return false
                                if (request.hasGesture()) state.openExternalUrl(to)
                                return true
                            }

                            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                                if (isPartOfLyricsPage(request.url.toString())) null else WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

                            override fun onPageFinished(view: WebView, url: String?) = view.evaluateJavascript(TIDY_LYRICS_PAGE, null)

                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) { canGoBack = view.canGoBack() }

                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) { canGoBack = view.canGoBack() }

                            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                if (request.isForMainFrame) failed = true
                            }
                        }
                        web = this
                    }
                },
                onRelease = { it.destroy() },
            )
            when {
                failed -> Column(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(t("The page could not be opened."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    SkinnedTextButton({ failed = false; url?.let { web?.loadUrl(it) } }) { Text(t("Try again")) }
                }
                url == null -> CircularProgressIndicator(Modifier.size(34.dp), strokeWidth = 3.dp)
            }
        }
    }
}