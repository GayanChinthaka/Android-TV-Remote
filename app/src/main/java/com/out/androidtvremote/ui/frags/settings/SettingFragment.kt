package com.out.androidtvremote.ui.frags.settings

import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.out.androidtvremote.App
import com.out.androidtvremote.BuildConfig
import com.out.androidtvremote.R
import com.out.androidtvremote.ui.guide.GuideDialog
import com.out.androidtvremote.utils.AppUpdater
import com.out.androidtvremote.utils.CustomQuickApp
import com.out.androidtvremote.utils.Haptics
import com.out.androidtvremote.utils.QuickAccessApps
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

        findPreference<Preference>(QuickAccessApps.PREF_QUICK_ACCESS)?.setOnPreferenceClickListener {
            showQuickAccessDialog()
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

    private fun showQuickAccessDialog() {
        val prefs = preferenceManager.sharedPreferences ?: return
        val dialogView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_quick_access_apps, null, false)

        val recycler = dialogView.findViewById<RecyclerView>(R.id.quick_access_list)
        val tvEmpty = dialogView.findViewById<TextView>(R.id.tv_empty_state)
        val btnAdd = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btn_add_custom_app)
        val btnClose = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btn_close_dialog)

        recycler.layoutManager = LinearLayoutManager(requireContext())

        var currentApps = QuickAccessApps.getApps(prefs).toMutableList()
        val app = requireActivity().application as App

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(dialogView)
            .create()

        lateinit var adapter: CustomQuickAccessAdapter

        fun refreshList() {
            currentApps = QuickAccessApps.getApps(prefs).toMutableList()
            adapter.updateItems(currentApps)
            if (currentApps.isEmpty()) {
                tvEmpty.visibility = View.VISIBLE
                recycler.visibility = View.GONE
            } else {
                tvEmpty.visibility = View.GONE
                recycler.visibility = View.VISIBLE
            }
            btnAdd.text = "+ Add Quick App (${currentApps.size}/3)"
            btnAdd.isEnabled = currentApps.size < QuickAccessApps.MAX_APPS
            btnAdd.alpha = if (currentApps.size < QuickAccessApps.MAX_APPS) 1.0f else 0.5f
        }

        adapter = CustomQuickAccessAdapter(
            items = currentApps,
            onTest = { customApp ->
                if (app.androidRemoteTv != null) {
                    try {
                        app.androidRemoteTv?.sendAppLink(customApp.getLaunchUrl())
                        android.widget.Toast.makeText(requireContext(), "Testing on TV: ${customApp.name}", android.widget.Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        android.widget.Toast.makeText(requireContext(), "Test error: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                    }
                } else {
                    android.widget.Toast.makeText(requireContext(), "TV not connected. Connect TV to test.", android.widget.Toast.LENGTH_SHORT).show()
                }
            },
            onDelete = { customApp ->
                QuickAccessApps.deleteApp(prefs, customApp.id)
                refreshList()
                android.widget.Toast.makeText(requireContext(), "Deleted '${customApp.name}'", android.widget.Toast.LENGTH_SHORT).show()
            }
        )
        recycler.adapter = adapter
        refreshList()

        btnAdd.setOnClickListener {
            QuickAccessApps.showAddAppDialog(
                context = requireContext(),
                prefs = prefs,
                onSendTestLink = { link ->
                    if (app.androidRemoteTv != null) {
                        try {
                            app.androidRemoteTv?.sendAppLink(link)
                        } catch (e: Exception) {
                            android.util.Log.e("SettingFragment", "Test error: ${e.message}")
                        }
                    } else {
                        context?.let { ctx ->
                            android.widget.Toast.makeText(ctx, "TV not connected. Connect TV to test.", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onSaved = {
                    refreshList()
                }
            )
        }

        btnClose.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        when (key) {
            // Vibrates only when the setting was just turned on, so the user feels it.
            Haptics.PREF_HAPTIC_FEEDBACK -> context?.let { Haptics.keyPress(it) }
            "local_media_server" -> {
                val isEnabled = sharedPreferences?.getBoolean("local_media_server", true) ?: true
                val app = requireActivity().application as App
                if (!isEnabled) {
                    app.stopLocalMediaServer()
                } else {
                    app.ensureLocalMediaServer()
                }
            }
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

    private class CustomQuickAccessAdapter(
        private var items: List<CustomQuickApp>,
        private val onTest: (CustomQuickApp) -> Unit,
        private val onDelete: (CustomQuickApp) -> Unit
    ) : RecyclerView.Adapter<CustomQuickAccessAdapter.ViewHolder>() {

        fun updateItems(newItems: List<CustomQuickApp>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_quick_access_app, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.tvName.text = item.name
            holder.tvLink.text = item.link
            holder.btnTest.setOnClickListener { onTest(item) }
            holder.btnDelete.setOnClickListener { onDelete(item) }
        }

        override fun getItemCount(): Int = items.size

        class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val tvName: TextView = itemView.findViewById(R.id.tv_app_name)
            val tvLink: TextView = itemView.findViewById(R.id.tv_app_link)
            val btnTest: com.google.android.material.button.MaterialButton = itemView.findViewById(R.id.btn_test_app)
            val btnDelete: com.google.android.material.button.MaterialButton = itemView.findViewById(R.id.btn_delete_app)
        }
    }
}
