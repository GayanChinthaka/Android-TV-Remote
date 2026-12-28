package com.out.androidtvremote.ui.frags.settings

import android.content.SharedPreferences
import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.out.androidtvremote.BuildConfig
import com.out.androidtvremote.R
import com.out.androidtvremote.ui.guide.GuideDialog
import com.out.androidtvremote.utils.AppUpdater
import com.out.androidtvremote.utils.Haptics
import com.out.androidtvremote.utils.UpdateCheckResult
import kotlinx.coroutines.launch

class SettingsFragment : PreferenceFragmentCompat(),
    SharedPreferences.OnSharedPreferenceChangeListener {



    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
    }

    @Deprecated("Deprecated in Java")
    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)
        menu.clear()
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.preferences_settings, rootKey)

        findPreference<Preference>("connect_guide")?.setOnPreferenceClickListener {
            showGuide()
            true
        }

        findPreference<Preference>(AppUpdater.PREF_CHECK_FOR_UPDATES)?.setOnPreferenceClickListener { pref ->
            checkForUpdates(pref)
            true
        }

        findPreference<Preference>("app_version")?.summary = BuildConfig.VERSION_NAME
    }

    override fun onResume() {
        super.onResume()
        preferenceScreen.sharedPreferences
            ?.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onPause() {
        super.onPause()
        preferenceScreen.sharedPreferences
            ?.unregisterOnSharedPreferenceChangeListener(this)
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        when (key) {
            // Vibrates only when the setting was just turned on, so the user feels it.
            Haptics.PREF_HAPTIC_FEEDBACK -> context?.let { Haptics.keyPress(it) }
            "app_theme" -> {
                val themePref = sharedPreferences?.getString("app_theme", "system") ?: "system"
                when (themePref) {
                    "light" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
                    "dark" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
                    else -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
                }
            }
        }
    }

    private fun checkForUpdates(pref: Preference) {
        pref.isEnabled = false
        pref.summary = "Checking…"
        viewLifecycleOwner.lifecycleScope.launch {
            val result = AppUpdater.check()
            pref.isEnabled = true
            pref.summary = when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    AppUpdater.showUpdateDialog(requireContext(), result.release)
                    "Version ${result.release.version} is available"
                }
                UpdateCheckResult.UpToDate -> "You have the latest version"
                UpdateCheckResult.NoRelease -> "No release is published yet"
                is UpdateCheckResult.Failed -> "Could not check for updates. Check your internet connection and try again."
            }
        }
    }

    private fun showGuide() {
        GuideDialog(requireContext()).show()
    }
}
