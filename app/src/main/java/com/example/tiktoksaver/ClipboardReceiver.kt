package com.example.tiktoksaver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ClipboardReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.example.tiktoksaver.CAPTURE_CLIPBOARD") {
            return
        }

        val text = intent.getStringExtra("clipboard_text")
            ?: intent.data?.getQueryParameter("text")
            ?: intent.dataString
            ?: return

        val url = LinkStore.extract(text) ?: return

        LinkStore(context).add(url)
    }
}
