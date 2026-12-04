package com.qoodle.android.ui

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import com.qoodle.android.viewmodel.MoodleViewModel
import kotlinx.coroutines.launch

/**
 * Embedded Moodle web fallback. Tries tool_mobile_get_autologin_key for seamless SSO-less login;
 * otherwise loads the page with the session of the Moodle site if the WebView shares cookies.
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebViewScreen(vm: MoodleViewModel, nav: NavController, url: String, title: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var loadUrl by remember { mutableStateOf(url) }

    // attempt autologin
    LaunchedEffect(url) {
        scope.launch {
            val key = vm.api.autologinKey()
            val k = key?.optString("key", "") ?: ""
            if (k.isNotBlank() && vm.session.site != null) {
                loadUrl = "${vm.session.site}/admin/tool/mobile/autologin.php?key=$k&userid=${vm.me}&wantsurl=" +
                    android.net.Uri.encode(url)
            }
        }
    }

    Scaffold(containerColor = Color.Transparent, topBar = {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            title = { Text(title, maxLines = 1) },
            navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, null) } },
            actions = {
                IconButton(onClick = {
                    ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                }) { Icon(Icons.Filled.OpenInBrowser, null) }
            }
        )
    }) { pad ->
        AndroidView(
            modifier = Modifier.padding(pad).fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webViewClient = WebViewClient()
                }
            },
            update = { webView -> if (webView.url != loadUrl) webView.loadUrl(loadUrl) }
        )
    }
}
