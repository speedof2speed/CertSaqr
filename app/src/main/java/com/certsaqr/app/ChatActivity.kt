package com.certsaqr.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity

/** Live chat in its own WebView, limited to tawk.to pages. */
class ChatActivity : ComponentActivity() {
    private fun isChat(u: Uri) = u.scheme == "https" && u.host == "tawk.to"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = Uri.parse(intent.getStringExtra("url").orEmpty())
        if (!isChat(url)) {
            finish()
            return
        }
        val web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.fitsSystemWindows = true
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (isChat(request.url)) return false
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, request.url))
                } catch (ignored: ActivityNotFoundException) {
                    // no app can open this link
                }
                return true
            }
        }
        setContentView(web)
        web.loadUrl(url.toString())
    }
}
