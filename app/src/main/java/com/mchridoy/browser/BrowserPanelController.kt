package com.mchridoy.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.ContextCompat
import com.mchridoy.browser.databinding.ItemBrowserPanelBinding

class BrowserPanelController(
    private val panelIndex: Int,
    private val binding: ItemBrowserPanelBinding,
    private val hasMediaPermissions: () -> Boolean,
    private val onRequestMediaPermissions: () -> Unit,
    private val getCallType: () -> CallType,
    private val onPanelCallStateChanged: (Int, Boolean) -> Unit
) {
    val webView: WebView = binding.panelWebView
    val panelLabel: String = "ID ${panelIndex + 1}"

    var isMicOn: Boolean = true
        private set

    var isInCall: Boolean = false
        private set

    private var defaultUserAgent: String = ""
    private var isolatedProfileAttached: Boolean = false
    private var currentCtx: android.content.Context? = null

    @SuppressLint("SetJavaScriptEnabled")
    fun setup(settings: BrowserPreferences, localizedCtx: android.content.Context) {
        binding.tvPanelId.text = panelLabel
        defaultUserAgent = webView.settings.userAgentString ?: ""

        // Attach dedicated Chromium profile (ID 1–4) before configuring WebView
        isolatedProfileAttached = PanelSessionManager.attachProfile(webView, panelIndex)

        webView.setBackgroundColor(Color.parseColor("#081020"))
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            applyDesktopMode(settings.desktopWebMode)
        }

        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                binding.progressBar.visibility = View.VISIBLE
                view?.evaluateJavascript(PanelSessionManager.STREAM_HOOK_SCRIPT, null)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                binding.progressBar.visibility = View.GONE
                view?.evaluateJavascript(PanelSessionManager.STREAM_HOOK_SCRIPT, null)
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                if (!hasMediaPermissions()) {
                    onRequestMediaPermissions()
                    request.deny()
                    return
                }
                val allowed = request.resources.filter { res ->
                    res == PermissionRequest.RESOURCE_AUDIO_CAPTURE ||
                        res == PermissionRequest.RESOURCE_VIDEO_CAPTURE
                }.toTypedArray()

                if (allowed.isNotEmpty()) {
                    request.grant(allowed)
                } else {
                    request.deny()
                }
            }
        }

        binding.btnCall.setOnClickListener {
            if (isInCall) {
                endCall()
            } else {
                startCall(getCallType())
            }
        }

        binding.btnMic.setOnClickListener {
            toggleMic()
        }

        binding.btnReload.setOnClickListener {
            reload()
        }

        updateStrings(localizedCtx)
        loadUrl(settings.defaultStartUrl)
    }

    fun applyDesktopMode(enabled: Boolean) {
        webView.settings.apply {
            userAgentString = if (enabled) PanelSessionManager.DESKTOP_USER_AGENT else defaultUserAgent
            loadWithOverviewMode = enabled
            useWideViewPort = enabled
        }
    }

    fun updateStrings(localizedCtx: android.content.Context) {
        currentCtx = localizedCtx
        binding.btnCall.text = localizedCtx.getString(
            if (isInCall) R.string.btn_end else R.string.btn_call
        )
        binding.btnMic.text = localizedCtx.getString(
            if (isMicOn) R.string.btn_mic_on else R.string.btn_mic_off
        )
        binding.btnMic.setBackgroundResource(
            if (isMicOn) R.drawable.btn_mic_on else R.drawable.btn_mic_off
        )
        binding.btnCall.setBackgroundResource(
            if (isInCall) R.drawable.btn_end_all else R.drawable.btn_call_panel
        )
        binding.btnMic.setTextColor(
            ContextCompat.getColor(binding.root.context, R.color.white)
        )
    }

    fun loadUrl(url: String) {
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) {
            url
        } else {
            "https://$url"
        }
        webView.loadUrl(normalized)
    }

    fun reload() {
        webView.reload()
    }

    fun startCall(callType: CallType) {
        isInCall = true
        webView.evaluateJavascript(PanelSessionManager.buildCallScript(callType), null)
        updateStrings(currentCtx ?: binding.root.context)
        onPanelCallStateChanged(panelIndex, true)
    }

    fun endCall() {
        isInCall = false
        webView.evaluateJavascript(PanelSessionManager.buildEndCallScript(), null)
        updateStrings(currentCtx ?: binding.root.context)
        onPanelCallStateChanged(panelIndex, false)
    }

    fun toggleMic() {
        isMicOn = !isMicOn
        webView.evaluateJavascript(PanelSessionManager.buildMicMuteScript(isMicOn), null)
        updateStrings(currentCtx ?: binding.root.context)
    }

    fun applyLedPhase(phase: LedPhase) {
        when (phase) {
            LedPhase.RED_ON -> {
                binding.viewLedRed.setBackgroundResource(R.drawable.led_red_on)
                binding.viewLedBlue.setBackgroundResource(R.drawable.led_off)
                binding.root.setBackgroundResource(R.drawable.bg_panel_glass_red)
            }
            LedPhase.BLUE_ON -> {
                binding.viewLedRed.setBackgroundResource(R.drawable.led_off)
                binding.viewLedBlue.setBackgroundResource(R.drawable.led_blue_on)
                binding.root.setBackgroundResource(R.drawable.bg_panel_glass_blue)
            }
            LedPhase.OFF_AFTER_RED,
            LedPhase.OFF_AFTER_BLUE -> {
                binding.viewLedRed.setBackgroundResource(R.drawable.led_off)
                binding.viewLedBlue.setBackgroundResource(R.drawable.led_off)
                binding.root.setBackgroundResource(R.drawable.bg_panel_glass)
            }
        }
    }

    fun destroy() {
        webView.stopLoading()
        webView.loadUrl("about:blank")
        webView.removeAllViews()
        webView.destroy()
    }
}
