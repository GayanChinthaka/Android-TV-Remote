package com.out.androidtvremote.utils

/** An app that a button on the remote opens on the TV by sending it [link]. */
data class QuickApp(val name: String, val link: String)

object QuickAccessApps {
    /** The quick access buttons, in the order the remote shows them. */
    val APPS = listOf(
        QuickApp("MixFlix", "com.pokerlanka.mixflix://open"),
        QuickApp("MixTube", "com.pokerlanka.mixtube://open"),
        QuickApp("Dialog Play", "app://open"),
    )
}
