package com.mchridoy.browser

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import coil.load
import coil.transform.CircleCropTransformation
import com.mchridoy.browser.databinding.ActivityMainBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var appSettings: AppSettings
    private lateinit var audioRouting: AudioRoutingHelper
    private lateinit var preferences: BrowserPreferences
    private lateinit var panels: List<BrowserPanelController>
    private lateinit var ledSyncController: LedSyncController
    private val fairyBulbs = mutableListOf<android.view.View>()

    private var staggerJob: Job? = null
    private var titleAnimator: android.animation.ValueAnimator? = null

    private val mediaPermissions = arrayOf(
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.CAMERA
    )

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true || hasPermission(Manifest.permission.RECORD_AUDIO)
        val camGranted = results[Manifest.permission.CAMERA] == true || hasPermission(Manifest.permission.CAMERA)
        val msg = if (micGranted && camGranted) {
            "Microphone & Camera granted"
        } else {
            "Grant Microphone/Camera for WebRTC calls"
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        supportFragmentManager.findFragmentByTag(SettingsBottomSheetFragment.TAG)
            ?.let { (it as? SettingsBottomSheetFragment)?.refreshPermissionStatus() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        appSettings = AppSettings(this)
        audioRouting = AudioRoutingHelper(this)
        // Always start in Desktop Web Mode by default
        preferences = appSettings.load().copy(desktopWebMode = true)

        applyKeepScreenOn(preferences.keepScreenOn)
        applyBackgroundPhoto(preferences.backgroundImageUrl, preferences.backgroundOpacity)
        audioRouting.setSpeakerphone(preferences.speakerOn)

        // Load profile photo as a circle beside the title
        binding.ivProfileHeader.load(R.drawable.hridoy_photo) {
            transformations(CircleCropTransformation())
        }

        val localizedCtx = LocaleHelper.localizedContext(this, preferences.language)

        panels = listOf(
            BrowserPanelController(0, binding.panel1, ::hasAllMediaPermissions, ::requestMediaPermissions, { preferences.callType }) { _, _ -> },
            BrowserPanelController(1, binding.panel2, ::hasAllMediaPermissions, ::requestMediaPermissions, { preferences.callType }) { _, _ -> },
            BrowserPanelController(2, binding.panel3, ::hasAllMediaPermissions, ::requestMediaPermissions, { preferences.callType }) { _, _ -> },
            BrowserPanelController(3, binding.panel4, ::hasAllMediaPermissions, ::requestMediaPermissions, { preferences.callType }) { _, _ -> },
            BrowserPanelController(4, binding.panel5, ::hasAllMediaPermissions, ::requestMediaPermissions, { preferences.callType }) { _, _ -> }
        )

        panels.forEach {
            it.setup(preferences, localizedCtx)
            it.applyDesktopMode(true)
        }
        populateFairyLightStrips(count = 16)

        // Single centralized controller keeps all 5 panels & fairy bulb strips synchronized
        ledSyncController = LedSyncController { phase ->
            panels.forEach { it.applyLedPhase(phase) }
            val bulbRes = when (phase) {
                LedPhase.RED_ON -> R.drawable.led_red_on
                LedPhase.BLUE_ON -> R.drawable.led_blue_on
                LedPhase.OFF_AFTER_RED,
                LedPhase.OFF_AFTER_BLUE -> R.drawable.led_off
            }
            fairyBulbs.forEach { it.setBackgroundResource(bulbRes) }
        }

        wireBottomControlBar()
        refreshControlLabels()
        applyColorfulHeaderTitle()
    }

    private fun applyColorfulHeaderTitle() {
        val tv = binding.tvAppTitle
        tv.post {
            val width = tv.paint.measureText(tv.text.toString()).coerceAtLeast(1f)
            val colors = intArrayOf(
                android.graphics.Color.parseColor("#FF3B5C"),
                android.graphics.Color.parseColor("#FFD166"),
                android.graphics.Color.parseColor("#34D399"),
                android.graphics.Color.parseColor("#22D3EE"),
                android.graphics.Color.parseColor("#60A5FA"),
                android.graphics.Color.parseColor("#E879F9"),
                android.graphics.Color.parseColor("#FF3B5C")
            )
            val shader = android.graphics.LinearGradient(
                0f, 0f, width, 0f,
                colors,
                null,
                android.graphics.Shader.TileMode.REPEAT
            )
            val matrix = android.graphics.Matrix()
            tv.paint.shader = shader
            tv.invalidate()

            titleAnimator?.cancel()
            titleAnimator = android.animation.ValueAnimator.ofFloat(0f, width).apply {
                duration = 3600L
                repeatCount = android.animation.ValueAnimator.INFINITE
                interpolator = android.view.animation.LinearInterpolator()
                addUpdateListener { anim ->
                    matrix.setTranslate(anim.animatedValue as Float, 0f)
                    shader.setLocalMatrix(matrix)
                    tv.invalidate()
                }
                start()
            }
        }
    }

    private fun populateFairyLightStrips(count: Int) {
        val density = resources.displayMetrics.density
        val sizePx = (9f * density).toInt()
        listOf(binding.ledStripTop, binding.ledStripBottom).forEach { strip ->
            strip.removeAllViews()
            repeat(count) { i ->
                val bulb = android.view.View(this).apply {
                    layoutParams = android.widget.LinearLayout.LayoutParams(sizePx, sizePx)
                    setBackgroundResource(R.drawable.led_off)
                }
                fairyBulbs.add(bulb)
                strip.addView(bulb)
                if (i < count - 1) {
                    val spacer = android.view.View(this).apply {
                        layoutParams = android.widget.LinearLayout.LayoutParams(0, 1, 1f)
                    }
                    strip.addView(spacer)
                }
            }
        }
    }

    private fun wireBottomControlBar() {
        binding.btnAutoSync.setOnClickListener {
            preferences = preferences.copy(autoSync = !preferences.autoSync)
            appSettings.save(preferences)
            if (preferences.autoSync) {
                panels.forEach { it.loadUrl(preferences.defaultStartUrl) }
            }
            refreshControlLabels()
        }

        binding.btnSpeaker.setOnClickListener {
            preferences = preferences.copy(speakerOn = !preferences.speakerOn)
            appSettings.save(preferences)
            audioRouting.setSpeakerphone(preferences.speakerOn)
            refreshControlLabels()
        }

        binding.btnSettings.setOnClickListener {
            SettingsBottomSheetFragment.newInstance()
                .show(supportFragmentManager, SettingsBottomSheetFragment.TAG)
        }

        binding.btnCallAll.setOnClickListener {
            triggerCallAll()
        }

        binding.btnEndAll.setOnClickListener {
            staggerJob?.cancel()
            panels.forEach { it.endCall() }
        }
    }

    private fun triggerCallAll() {
        staggerJob?.cancel()
        val delayMs = preferences.staggerDelayMs
        staggerJob = lifecycleScope.launch {
            panels.forEachIndexed { index, panel ->
                panel.startCall(preferences.callType)
                if (index < panels.lastIndex) {
                    delay(delayMs)
                }
            }
        }
    }

    fun applyUpdatedSettings(updated: BrowserPreferences, reloadUrls: Boolean = false) {
        val prevDesktop = preferences.desktopWebMode
        val prevUrl = preferences.defaultStartUrl
        preferences = updated
        appSettings.save(updated)

        applyKeepScreenOn(updated.keepScreenOn)
        applyBackgroundPhoto(updated.backgroundImageUrl, updated.backgroundOpacity)

        if (prevDesktop != updated.desktopWebMode) {
            panels.forEach {
                it.applyDesktopMode(updated.desktopWebMode)
                it.reload()
            }
        }
        if (reloadUrls || prevUrl != updated.defaultStartUrl) {
            panels.forEach { it.loadUrl(updated.defaultStartUrl) }
        }
        refreshControlLabels()
    }

    fun clearAllSessions() {
        staggerJob?.cancel()
        PanelSessionManager.clearAllSessions(panels.map { it.webView }) {
            panels.forEach {
                it.endCall()
                it.loadUrl(preferences.defaultStartUrl)
            }
            val localizedCtx = LocaleHelper.localizedContext(this, preferences.language)
            Toast.makeText(
                this,
                localizedCtx.getString(R.string.toast_sessions_cleared),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun getCurrentPreferences(): BrowserPreferences = preferences

    fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun hasAllMediaPermissions(): Boolean =
        mediaPermissions.all { hasPermission(it) }

    fun requestMediaPermissions() {
        permissionLauncher.launch(mediaPermissions)
    }

    private fun applyKeepScreenOn(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun applyBackgroundPhoto(url: String, opacity: Float) {
        if (url.isBlank() || opacity <= 0f) {
            binding.ivCustomBackground.setImageDrawable(null)
            binding.ivCustomBackground.alpha = 0f
            return
        }
        binding.ivCustomBackground.alpha = opacity
        binding.ivCustomBackground.load(url) {
            crossfade(true)
            error(R.drawable.bg_app_atmosphere)
        }
    }

    private fun refreshControlLabels() {
        val ctx = LocaleHelper.localizedContext(this, preferences.language)
        binding.tvAppTitle.text = ctx.getString(R.string.app_name)
        binding.btnAutoSync.text = ctx.getString(
            if (preferences.autoSync) R.string.btn_auto_sync else R.string.btn_auto_sync_off
        )
        binding.btnAutoSync.alpha = if (preferences.autoSync) 1f else 0.72f
        binding.btnSpeaker.text = ctx.getString(
            if (preferences.speakerOn) R.string.btn_speaker_on else R.string.btn_speaker
        )
        binding.btnSettings.text = ctx.getString(R.string.btn_settings)
        binding.btnCallAll.text = ctx.getString(R.string.btn_call_all)
        binding.btnEndAll.text = ctx.getString(R.string.btn_end_all)
        panels.forEach { it.updateStrings(ctx) }
    }

    override fun onResume() {
        super.onResume()
        ledSyncController.start()
        binding.neonStrobeBorder.startAnimation()
        binding.starSparkleOverlay.startAnimation()
    }

    override fun onPause() {
        ledSyncController.stop()
        binding.neonStrobeBorder.stopAnimation()
        binding.starSparkleOverlay.stopAnimation()
        super.onPause()
    }

    override fun onDestroy() {
        staggerJob?.cancel()
        titleAnimator?.cancel()
        titleAnimator = null
        ledSyncController.release()
        audioRouting.release()
        panels.forEach { it.destroy() }
        super.onDestroy()
    }
}
