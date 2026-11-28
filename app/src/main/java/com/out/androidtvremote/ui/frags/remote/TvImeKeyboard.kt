package com.out.androidtvremote.ui.frags.remote

import android.util.Log
import com.out.androidtvremote.androidLib.AndroidRemoteTv
import com.out.androidtvremote.androidLib.remote.Remotemessage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Sends what the user types on the phone to the focused text field on the TV.
 *
 * The TV is looked up on every send, so typing works even when the TV connected
 * after this object was created, or reconnected since.
 * All sends run on one thread, so the TV gets them in the order they were typed.
 */
class TvImeKeyboard(
    private val tvProvider: () -> AndroidRemoteTv?
) {
    private val sender: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "TvImeKeyboard")
    }

    // Text the TV field holds, as far as we know. Only touched on the main thread.
    private var lastText = ""

    /** Sets the known TV field text without sending anything, e.g. when a new field gets focus. */
    fun resetTo(text: String) {
        lastText = text
    }

    /**
     * Sends the change from the last known text to [newText]:
     * deletes the characters after the common prefix, then inserts the rest.
     */
    fun syncText(newText: String) {
        val old = lastText
        if (old == newText) return
        lastText = newText

        val prefix = old.commonPrefixWith(newText).length
        val deletes = old.length - prefix
        val inserted = newText.substring(prefix)
        repeat(deletes) { sendBackspace() }
        if (inserted.isNotEmpty()) sendText(inserted)
    }

    fun sendText(text: String) {
        if (text.isEmpty()) return
        send("sendText") { it.sendText(text, 0, 0) }
    }

    fun sendBackspace() {
        send("sendBackspace") {
            it.sendCommand(
                Remotemessage.RemoteKeyCode.KEYCODE_DEL,
                Remotemessage.RemoteDirection.SHORT
            )
        }
    }

    fun sendEnter() {
        send("sendEnter") { it.sendImeEnter() }
    }

    fun close() {
        sender.shutdown()
    }

    private fun send(tag: String, action: (AndroidRemoteTv) -> Unit) {
        if (sender.isShutdown) return
        sender.execute {
            val tv = tvProvider()
            if (tv == null) {
                Log.w(TAG, "$tag skipped: not connected to a TV")
                return@execute
            }
            try {
                action(tv)
            } catch (e: Exception) {
                Log.e(TAG, "$tag failed: ${e.message}")
            }
        }
    }

    private companion object {
        const val TAG = "TvKeyboard"
    }
}
