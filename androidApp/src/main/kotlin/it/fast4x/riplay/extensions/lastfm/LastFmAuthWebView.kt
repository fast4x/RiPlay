package it.fast4x.riplay.extensions.lastfm

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import it.fast4x.riplay.LocalPlayerAwareWindowInsets
import it.fast4x.riplay.utils.AuxiliaryWebViewRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber

@Composable
fun LastFmAuthWebView(
    authUrl: String,
    scope: CoroutineScope,
    onAuthApproved: () -> Unit,
) {
    AndroidView(
        modifier = Modifier
            .windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
            .fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                AuxiliaryWebViewRegistry.register(this)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true

                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)

                        val title = view?.title ?: ""

                        Timber.d("LastFmAuthWebView: onPageFinished title: $title")

                        if (title.contains("authenticated", ignoreCase = true)
                            && title.contains("Last.fm", ignoreCase = true)) {

                            scope.launch {
                                onAuthApproved()
                            }
                        }
                    }

                }
            }
        },
        update = { webView ->
            webView.loadUrl(authUrl)
        }
    )
}