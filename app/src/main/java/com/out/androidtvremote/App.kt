package com.out.androidtvremote

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import com.connectsdk.discovery.DiscoveryManager
import com.connectsdk.discovery.provider.CastDiscoveryProvider
import com.connectsdk.service.CastService
import com.out.androidtvremote.androidLib.AndroidRemoteTv
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber


class App : Application() {
    var TAG = "ATV${App::class.java.simpleName}"
    var discoveryManager: DiscoveryManager? = null
    var androidRemoteTv: AndroidRemoteTv? = null
        get() = field
        set(value) {
            field = value
        }

    // IME state
    var lastImeText: String = ""
    var lastFieldCounter: Int = -1
    var onImeShowCallback: ((String, Int) -> Unit)? = null

    /** Called by every TV connection listener when a text field on the TV gets focus. */
    fun onTvImeShow(text: String, fieldCounter: Int) {
        lastImeText = text
        lastFieldCounter = fieldCounter
        onImeShowCallback?.invoke(text, fieldCounter)
    }


    companion object {
        var app: App? = null
        var previousTime: Long = 0
        var currentTime: Long = 0
    }

    lateinit var sharedPreferences: SharedPreferences


    override fun onCreate() {
        super.onCreate()
        app = this

        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        // ── Theme Application ──────────────────────────────────
        val defaultPrefs = getSharedPreferences(packageName + "_preferences", Context.MODE_PRIVATE)
        val themePref = defaultPrefs.getString("app_theme", "system")
        when (themePref) {
            "light" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            "dark" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            else -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }

        sharedPreferences = getSharedPreferences("MyPreferences", Context.MODE_PRIVATE)
        
        // Initialize DiscoveryManager on background thread to optimize startup
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            DiscoveryManager.init(applicationContext)
            discoveryManagerSetup()
        }
    }



    fun discoveryManagerSetup() {
        Log.d(TAG, "connectSDKInit: ")
        discoveryManager = DiscoveryManager.getInstance()
        discoveryManager?.registerDeviceService(CastService::class.java, CastDiscoveryProvider::class.java)
        discoveryManager?.start()
    }

    fun getOrCreateAndroidRemoteTv(): AndroidRemoteTv {
        if (androidRemoteTv == null) {
            androidRemoteTv = AndroidRemoteTv()
        }
        return androidRemoteTv!!
    }
}
