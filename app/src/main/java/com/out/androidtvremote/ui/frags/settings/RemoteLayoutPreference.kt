package com.out.androidtvremote.ui.frags.settings

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import androidx.preference.Preference
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.out.androidtvremote.R

class RemoteLayoutPreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    companion object {
        const val PREF_KEY = "default_remote_layout"
        const val LAYOUT_TOUCHPAD = "touchpad"
        const val LAYOUT_DPAD = "dpad"
        const val DEFAULT_LAYOUT = LAYOUT_DPAD
    }

    init {
        // Title only — summary set in onAttached() once sharedPreferences is available
        title = "Default Remote Layout"
    }

    /**
     * Called after the preference is attached to its SharedPreferences store.
     * This is the earliest point where sharedPreferences is non-null, so we
     * read the saved value here to display the correct summary on every app launch.
     */
    override fun onAttached() {
        super.onAttached()
        summary = getLayoutSummary()
    }

    override fun onClick() {
        val currentLayout = getSavedLayout()
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_remote_layout, null)
        val toggleGroup = dialogView.findViewById<MaterialButtonToggleGroup>(R.id.remoteLayoutToggleGroup)

        val checkedId = if (currentLayout == LAYOUT_TOUCHPAD) R.id.btnLayoutTouchpad else R.id.btnLayoutDPad
        toggleGroup.check(checkedId)

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle("Default Remote Layout")
            .setMessage("Choose the default pad for controlling the TV")
            .setView(dialogView)
            .setPositiveButton("Apply") { _, _ ->
                val newLayout = if (toggleGroup.checkedButtonId == R.id.btnLayoutTouchpad) LAYOUT_TOUCHPAD else LAYOUT_DPAD
                if (getSavedLayout() != newLayout) {
                    sharedPreferences?.edit()?.putString(key, newLayout)?.apply()
                    summary = getLayoutSummary()
                    notifyChanged()
                }
            }
            .setNegativeButton("Cancel", null)
            .create()

        dialog.show()
    }

    private fun getSavedLayout(): String =
        sharedPreferences?.getString(key, DEFAULT_LAYOUT) ?: DEFAULT_LAYOUT

    private fun getLayoutSummary(): String =
        if (getSavedLayout() == LAYOUT_TOUCHPAD) "Touchpad" else "D-Pad"
}
