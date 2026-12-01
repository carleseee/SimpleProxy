package com.carlese.simpleproxy.app.vpn

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight lifecycle log for the VPN service.
 *
 * It never contains proxy credentials or user traffic: only lifecycle events
 * (start, stop, establish, network changes, errors). It is written to Logcat
 * and to a small file for support.
 */
object VpnEventLog {
    private const val TAG = "SimpleProxyVpn"
    private const val MAX_FILE_BYTES = 128 * 1024L
    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    @Synchronized
    fun log(context: Context?, event: String) {
        val line = "${timeFormat.format(Date())} $event"
        Log.i(TAG, event)
        if (context != null) {
            runCatching {
                val file = File(context.filesDir, "vpn-events.log")
                if (file.length() > MAX_FILE_BYTES) file.delete()
                file.appendText(line + "\n")
            }
        }
    }
}
