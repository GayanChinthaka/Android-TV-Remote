package com.out.androidtvremote.utils

import android.content.Context
import android.content.SharedPreferences
import android.text.TextUtils
import android.view.LayoutInflater
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.button.MaterialButton
import com.out.androidtvremote.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class CustomQuickApp(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val link: String
) {
    /** Converts package name or URL into standard Android TV launch link */
    fun getLaunchUrl(): String {
        val trimmed = link.trim()
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("market://", ignoreCase = true) ||
            trimmed.startsWith("android-app://", ignoreCase = true) -> trimmed
            // Standard package name (e.g. com.google.android.youtube.tv)
            isValidPackageName(trimmed) -> "market://launch?id=$trimmed"
            else -> trimmed
        }
    }

    companion object {
        fun isValidPackageName(pkg: String): Boolean {
            val regex = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")
            return regex.matches(pkg.trim())
        }

        fun isValidLinkOrPackage(input: String): Boolean {
            val trimmed = input.trim()
            if (trimmed.isEmpty()) return false
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("market://", ignoreCase = true) ||
                trimmed.startsWith("android-app://", ignoreCase = true)) {
                return true
            }
            return isValidPackageName(trimmed)
        }
    }
}

object QuickAccessApps {
    const val PREF_QUICK_ACCESS = "quick_access_apps"
    const val PREF_CUSTOM_APPS_JSON = "custom_quick_apps_json"
    const val MAX_APPS = 3

    // Preset suggestions for convenience (User can still enter ANY custom package/link)
    val PRESET_SUGGESTIONS: List<Pair<String, String>> = listOf(
        "SmartTube" to "com.teamsmart.videomanager.tv",
        "YouTube" to "com.google.android.youtube.tv",
        "Netflix" to "com.netflix.ninja",
        "Prime Video" to "com.amazon.amazonvideo.livingroom",
        "Spotify" to "com.spotify.tv.android",
        "Disney+" to "com.disney.disneyplus",
        "VLC" to "org.videolan.vlc",
        "Plex" to "com.plexapp.android",
        "Kodi" to "org.xbmc.kodi"
    )

    fun getApps(prefs: SharedPreferences): List<CustomQuickApp> {
        val jsonStr = prefs.getString(PREF_CUSTOM_APPS_JSON, null) ?: return emptyList()
        return try {
            val jsonArray = JSONArray(jsonStr)
            val list = mutableListOf<CustomQuickApp>()
            for (i in 0 until jsonArray.length().coerceAtMost(MAX_APPS)) {
                val obj = jsonArray.getJSONObject(i)
                val id = obj.optString("id", UUID.randomUUID().toString())
                val name = obj.getString("name")
                val link = obj.getString("link")
                list.add(CustomQuickApp(id, name, link))
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveApps(prefs: SharedPreferences, apps: List<CustomQuickApp>) {
        val limited = apps.take(MAX_APPS)
        val jsonArray = JSONArray()
        for (app in limited) {
            val obj = JSONObject().apply {
                put("id", app.id)
                put("name", app.name)
                put("link", app.link)
            }
            jsonArray.put(obj)
        }
        prefs.edit().putString(PREF_CUSTOM_APPS_JSON, jsonArray.toString()).apply()
    }

    fun addApp(prefs: SharedPreferences, app: CustomQuickApp): Boolean {
        val current = getApps(prefs).toMutableList()
        if (current.size >= MAX_APPS) return false
        current.add(app)
        saveApps(prefs, current)
        return true
    }

    fun deleteApp(prefs: SharedPreferences, appId: String) {
        val current = getApps(prefs).filter { it.id != appId }
        saveApps(prefs, current)
    }

    /**
     * Show dialog to add or edit a custom quick app with full validation and test on TV.
     */
    fun showAddAppDialog(
        context: Context,
        prefs: SharedPreferences,
        appToEdit: CustomQuickApp? = null,
        onSendTestLink: ((String) -> Unit)?,
        onSaved: () -> Unit
    ) {
        val existingApps = getApps(prefs)
        if (appToEdit == null && existingApps.size >= MAX_APPS) {
            Toast.makeText(context, "Maximum 3 quick apps allowed. Delete one first.", Toast.LENGTH_SHORT).show()
            return
        }

        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_add_custom_app, null)
        val tilName = dialogView.findViewById<TextInputLayout>(R.id.til_app_name)
        val etName = dialogView.findViewById<TextInputEditText>(R.id.et_app_name)
        val tilLink = dialogView.findViewById<TextInputLayout>(R.id.til_app_link)
        val etLink = dialogView.findViewById<TextInputEditText>(R.id.et_app_link)
        val chipGroupPresets = dialogView.findViewById<ChipGroup>(R.id.chip_group_presets)
        val btnTest = dialogView.findViewById<MaterialButton>(R.id.btn_test_on_tv)
        val btnCancel = dialogView.findViewById<MaterialButton>(R.id.btn_cancel_add)
        val btnSave = dialogView.findViewById<MaterialButton>(R.id.btn_save_add)

        if (appToEdit != null) {
            etName.setText(appToEdit.name)
            etLink.setText(appToEdit.link)
        }

        // Populate preset suggestions chips
        PRESET_SUGGESTIONS.forEach { (presetName, presetPkg) ->
            val chip = Chip(context).apply {
                text = presetName
                isClickable = true
                isCheckable = false
                setOnClickListener {
                    etName.setText(presetName)
                    etLink.setText(presetPkg)
                    tilName.error = null
                    tilLink.error = null
                }
            }
            chipGroupPresets.addView(chip)
        }

        val dialog = MaterialAlertDialogBuilder(context)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        btnTest.setOnClickListener {
            val link = etLink.text?.toString()?.trim() ?: ""
            if (!CustomQuickApp.isValidLinkOrPackage(link)) {
                tilLink.error = "Enter a valid package name or link to test"
                return@setOnClickListener
            }
            tilLink.error = null
            val dummyApp = CustomQuickApp(name = "Test", link = link)
            if (onSendTestLink != null) {
                onSendTestLink(dummyApp.getLaunchUrl())
                Toast.makeText(context, "Testing on TV: ${dummyApp.getLaunchUrl()}", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "TV not connected. Connect TV to test.", Toast.LENGTH_SHORT).show()
            }
        }

        btnSave.setOnClickListener {
            val name = etName.text?.toString()?.trim() ?: ""
            val link = etLink.text?.toString()?.trim() ?: ""

            var hasError = false

            // Validate Name
            if (name.isEmpty()) {
                tilName.error = "App name is required"
                hasError = true
            } else if (name.length > 20) {
                tilName.error = "Max 20 characters allowed"
                hasError = true
            } else if (existingApps.any { it.id != appToEdit?.id && it.name.equals(name, ignoreCase = true) }) {
                tilName.error = "An app with this name already exists"
                hasError = true
            } else {
                tilName.error = null
            }

            // Validate Link / Package
            if (link.isEmpty()) {
                tilLink.error = "Package name or link is required"
                hasError = true
            } else if (!CustomQuickApp.isValidLinkOrPackage(link)) {
                tilLink.error = "Invalid format. e.g. com.example.app or https://..."
                hasError = true
            } else {
                tilLink.error = null
            }

            if (hasError) return@setOnClickListener

            val updatedApp = CustomQuickApp(
                id = appToEdit?.id ?: UUID.randomUUID().toString(),
                name = name,
                link = link
            )

            if (appToEdit != null) {
                val updatedList = existingApps.map { if (it.id == appToEdit.id) updatedApp else it }
                saveApps(prefs, updatedList)
            } else {
                addApp(prefs, updatedApp)
            }

            dialog.dismiss()
            onSaved()
            Toast.makeText(context, "Saved '$name'", Toast.LENGTH_SHORT).show()
        }

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }
}
