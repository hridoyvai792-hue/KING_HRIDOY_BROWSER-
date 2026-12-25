package com.mchridoy.browser

import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

object PanelSessionManager {
    private const val TAG = "PanelSessionManager"

    // Desktop Chrome User-Agent so Messenger serves full desktop calling controls
    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Safari/537.36"

    val PANEL_PROFILE_NAMES = listOf(
        "profile_id_1",
        "profile_id_2",
        "profile_id_3",
        "profile_id_4",
        "profile_id_5"
    )

    val isMultiProfileSupported: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    /**
     * Binds an isolated Chromium profile (cookies, localStorage, IndexedDB, ServiceWorkers)
     * to this panel's WebView when Android WebView 119+ MULTI_PROFILE is supported.
     *
     * Limitation: On older Android WebView builds without MULTI_PROFILE, all WebViews
     * share a single Chromium storage jar inside the same app process.
     */
    fun attachProfile(webView: WebView, panelIndex: Int): Boolean {
        val profileName = PANEL_PROFILE_NAMES.getOrElse(panelIndex) { "profile_id_${panelIndex + 1}" }
        return if (isMultiProfileSupported) {
            try {
                WebViewCompat.setProfile(webView, profileName)
                true
            } catch (e: Throwable) {
                Log.w(TAG, "Failed to attach profile $profileName, falling back to default", e)
                false
            }
        } else {
            Log.i(
                TAG,
                "WebView MULTI_PROFILE unavailable. Update Android System WebView (119+) for full per-panel isolation."
            )
            false
        }
    }

    /**
     * Clears cookies, WebStorage, and cache for all 4 panels.
     */
    fun clearAllSessions(webViews: List<WebView>, onComplete: () -> Unit) {
        if (isMultiProfileSupported) {
            val store = ProfileStore.getInstance()
            PANEL_PROFILE_NAMES.forEach { name ->
                try {
                    val profile = store.getOrCreateProfile(name)
                    profile.cookieManager.removeAllCookies(null)
                    profile.cookieManager.flush()
                    profile.webStorage.deleteAllData()
                } catch (e: Throwable) {
                    Log.w(TAG, "Error clearing profile $name", e)
                }
            }
        } else {
            // Fallback for older WebView sharing one global cookie store
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }

        webViews.forEach { wv ->
            wv.clearCache(true)
            wv.clearHistory()
            wv.clearFormData()
        }

        onComplete()
    }

    /**
     * Heuristic DOM script to start or auto-join a group Voice/Video call inside Messenger Desktop Web.
     * Supports both "Start call" (first panel) and "Join call" / "Answer" (subsequent panels),
     * plus a cancellable follow-up click for Messenger's secondary pre-join confirmation dialog.
     */
    fun buildCallScript(callType: CallType): String {
        val startKeywords = if (callType == CallType.VIDEO) {
            """["start a video call", "video call", "video chat"]"""
        } else {
            """["start a voice call", "voice call", "audio call", "call"]"""
        }
        return """
            (function() {
              try {
                if (window.__kingHridoyJoinTimer) {
                  clearTimeout(window.__kingHridoyJoinTimer);
                  window.__kingHridoyJoinTimer = null;
                }
                var joinTargets = ["join call", "join now", "rejoin call", "rejoin", "answer call", "answer", "accept"];
                var startTargets = $startKeywords;

                function findAndClick(targets, excluded) {
                  var buttons = Array.from(document.querySelectorAll('div[role="button"], button, a[role="button"]'));
                  for (var i = 0; i < buttons.length; i++) {
                    var el = buttons[i];
                    var label = (el.getAttribute('aria-label') || el.innerText || '').toLowerCase().trim();
                    if (!label) continue;
                    var blocked = false;
                    for (var x = 0; x < excluded.length; x++) {
                      if (label.indexOf(excluded[x]) !== -1) { blocked = true; break; }
                    }
                    if (blocked) continue;
                    for (var j = 0; j < targets.length; j++) {
                      if (label.indexOf(targets[j]) !== -1) {
                        el.click();
                        return label;
                      }
                    }
                  }
                  return null;
                }

                // Prefer joining an active group call first, otherwise start a new call
                var hit = findAndClick(joinTargets, ["end", "leave", "decline", "missed", "group"]);
                if (!hit) {
                  hit = findAndClick(startTargets, ["end", "leave", "missed", "decline"]);
                }

                // Follow-up auto-confirm for Messenger's secondary "Join call" preview modal
                window.__kingHridoyJoinTimer = setTimeout(function() {
                  findAndClick(["join call", "join now", "start call", "continue"], ["end", "leave", "decline", "cancel"]);
                  window.__kingHridoyJoinTimer = null;
                }, 1200);

                return hit ? ('TRIGGERED:' + hit) : 'NOT_FOUND';
              } catch (e) {
                return 'ERROR:' + e.message;
              }
            })();
        """.trimIndent()
    }

    /**
     * Heuristic DOM script to hang up or leave an active group call across all panels immediately.
     */
    fun buildEndCallScript(): String = """
        (function() {
          try {
            if (window.__kingHridoyJoinTimer) {
              clearTimeout(window.__kingHridoyJoinTimer);
              window.__kingHridoyJoinTimer = null;
            }
            var targets = ["end call", "leave call", "hang up", "disconnect", "decline", "leave"];
            var buttons = Array.from(document.querySelectorAll('div[role="button"], button, a[role="button"]'));
            var clicked = 0;
            for (var i = 0; i < buttons.length; i++) {
              var label = (buttons[i].getAttribute('aria-label') || buttons[i].innerText || '').toLowerCase().trim();
              if (!label) continue;
              for (var j = 0; j < targets.length; j++) {
                if (label.indexOf(targets[j]) !== -1 && label.indexOf('leave group') === -1 && label.indexOf('leave chat') === -1) {
                  buttons[i].click();
                  clicked++;
                  break;
                }
              }
            }
            if (window.__mcHridoyStreams && Array.isArray(window.__mcHridoyStreams)) {
              window.__mcHridoyStreams.forEach(function(stream) {
                stream.getTracks().forEach(function(track) { track.stop(); });
              });
              window.__mcHridoyStreams = [];
            }
            return clicked > 0 ? ('ENDED:' + clicked) : 'TRACKS_STOPPED';
          } catch (e) {
            return 'ERROR:' + e.message;
          }
        })();
    """.trimIndent()

    /**
     * Toggles microphone tracks in active WebRTC streams AND clicks Messenger's mute button if present.
     */
    fun buildMicMuteScript(micEnabled: Boolean): String {
        val enabledJs = if (micEnabled) "true" else "false"
        return """
            (function() {
              try {
                // Attempt direct track toggle if exposed via patched getUserMedia hook
                if (window.__mcHridoyStreams && Array.isArray(window.__mcHridoyStreams)) {
                  window.__mcHridoyStreams.forEach(function(stream) {
                    stream.getAudioTracks().forEach(function(track) { track.enabled = $enabledJs; });
                  });
                }
                var targets = $enabledJs ? ["unmute", "turn on microphone"] : ["mute microphone", "mute", "turn off microphone"];
                var buttons = Array.from(document.querySelectorAll('div[role="button"], button'));
                for (var i = 0; i < buttons.length; i++) {
                  var label = (buttons[i].getAttribute('aria-label') || '').toLowerCase().trim();
                  for (var j = 0; j < targets.length; j++) {
                    if (label.indexOf(targets[j]) !== -1) {
                      buttons[i].click();
                      return 'MIC_BUTTON:' + label;
                    }
                  }
                }
                return 'MIC_SET:' + $enabledJs;
              } catch (e) {
                return 'ERROR:' + e.message;
              }
            })();
        """.trimIndent()
    }

    /**
     * Lightweight WebRTC stream tracker injected on page start so MIC ON/OFF can control audio tracks directly.
     */
    val STREAM_HOOK_SCRIPT: String = """
        (function() {
          if (window.__mcHridoyHooked) return;
          window.__mcHridoyHooked = true;
          window.__mcHridoyStreams = [];
          if (navigator.mediaDevices && navigator.mediaDevices.getUserMedia) {
            var orig = navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);
            navigator.mediaDevices.getUserMedia = function(constraints) {
              return orig(constraints).then(function(stream) {
                window.__mcHridoyStreams.push(stream);
                return stream;
              });
            };
          }
        })();
    """.trimIndent()
}
