package com.mchridoy.browser

import android.Manifest
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.mchridoy.browser.databinding.BottomSheetSettingsBinding
import java.util.Locale

class SettingsBottomSheetFragment : BottomSheetDialogFragment() {

    private var _binding: BottomSheetSettingsBinding? = null
    private val binding get() = _binding!!

    private val mainActivity: MainActivity
        get() = requireActivity() as MainActivity

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val prefs = mainActivity.getCurrentPreferences()

        // Language selector (English / বাংলা)
        if (prefs.language == AppLanguage.BENGALI) {
            binding.toggleLanguage.check(R.id.btnLangBn)
        } else {
            binding.toggleLanguage.check(R.id.btnLangEn)
        }

        // Call Type selector (Voice Call / Video Call)
        if (prefs.callType == CallType.VIDEO) {
            binding.toggleCallType.check(R.id.btnCallVideo)
        } else {
            binding.toggleCallType.check(R.id.btnCallVoice)
        }

        // Stagger delay slider (default 0.5s)
        binding.sliderStagger.value = prefs.callAllStaggerSeconds.coerceIn(0.1f, 3.0f)
        binding.tvStaggerValue.text = String.format(Locale.US, "%.1fs", binding.sliderStagger.value)
        binding.sliderStagger.addOnChangeListener { _, value, _ ->
            binding.tvStaggerValue.text = String.format(Locale.US, "%.1fs", value)
        }

        // Switches
        // Desktop Web Mode is always forced ON on app launch
        binding.switchDesktopMode.isChecked = true
        binding.switchDesktopMode.isEnabled = false
        binding.switchKeepScreenOn.isChecked = prefs.keepScreenOn

        // Start URL and optional background photo slot
        binding.etStartUrl.setText(prefs.defaultStartUrl)
        binding.etBgPhotoUrl.setText(prefs.backgroundImageUrl)
        binding.sliderBgOpacity.value = prefs.backgroundOpacity.coerceIn(0f, 0.6f)

        refreshPermissionStatus()

        binding.btnRequestPermissions.setOnClickListener {
            mainActivity.requestMediaPermissions()
        }

        binding.btnClearSessions.setOnClickListener {
            mainActivity.clearAllSessions()
            dismiss()
        }

        binding.btnSaveSettings.setOnClickListener {
            val updated = prefs.copy(
                language = if (binding.toggleLanguage.checkedButtonId == R.id.btnLangBn) {
                    AppLanguage.BENGALI
                } else {
                    AppLanguage.ENGLISH
                },
                callType = if (binding.toggleCallType.checkedButtonId == R.id.btnCallVideo) {
                    CallType.VIDEO
                } else {
                    CallType.VOICE
                },
                callAllStaggerSeconds = binding.sliderStagger.value,
                desktopWebMode = true,
                keepScreenOn = binding.switchKeepScreenOn.isChecked,
                defaultStartUrl = binding.etStartUrl.text?.toString()?.trim()
                    ?.takeIf { it.isNotEmpty() } ?: BrowserPreferences.DEFAULT_URL,
                backgroundImageUrl = binding.etBgPhotoUrl.text?.toString()?.trim() ?: "",
                backgroundOpacity = binding.sliderBgOpacity.value
            )
            mainActivity.applyUpdatedSettings(updated)
            dismiss()
        }
    }

    fun refreshPermissionStatus() {
        val ctx = context ?: return
        val micOk = mainActivity.hasPermission(Manifest.permission.RECORD_AUDIO)
        val camOk = mainActivity.hasPermission(Manifest.permission.CAMERA)

        binding.tvMicStatus.text = getString(if (micOk) R.string.status_granted else R.string.status_denied)
        binding.tvMicStatus.setTextColor(
            ContextCompat.getColor(ctx, if (micOk) R.color.emerald_accent else R.color.coral_accent)
        )

        binding.tvCamStatus.text = getString(if (camOk) R.string.status_granted else R.string.status_denied)
        binding.tvCamStatus.setTextColor(
            ContextCompat.getColor(ctx, if (camOk) R.color.emerald_accent else R.color.coral_accent)
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "SettingsBottomSheetFragment"
        fun newInstance() = SettingsBottomSheetFragment()
    }
}
