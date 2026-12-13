// WebView host for Zerodha's login page; captures the request_token redirect.
// Part of Kitewatch. See ARCHITECTURE.md for how the pieces fit together.
package com.mukheshv.kitewatch.mobile

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.mukheshv.kitewatch.kite.KiteApi

/** Hosts Kite's login page and catches the redirect carrying the request_token. */
class LoginActivity : Activity() {

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val apiKey = intent.getStringExtra(EXTRA_API_KEY) ?: return finish()

        val web = WebView(this).apply {
            fitsSystemWindows = true
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                    intercept(request.url)

                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                    if (intercept(Uri.parse(url))) view.stopLoading()
                }
            }
        }
        setContentView(web)
        web.loadUrl(KiteApi.loginUrl(apiKey))
    }

    private fun intercept(url: Uri): Boolean {
        if (!url.toString().startsWith(KiteApi.REDIRECT_URL)) return false
        val token = url.getQueryParameter("request_token")
        if (url.getQueryParameter("status") == "success" && token != null) {
            setResult(RESULT_OK, Intent().putExtra(EXTRA_REQUEST_TOKEN, token))
        }
        finish()
        return true
    }

    companion object {
        const val EXTRA_API_KEY = "api_key"
        const val EXTRA_REQUEST_TOKEN = "request_token"
    }
}
