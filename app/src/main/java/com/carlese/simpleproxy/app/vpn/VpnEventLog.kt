package com.carlese.simpleproxy.app.vpn

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight in-app event log for the VPN service.
 *
 * It never contains proxy credentials or user traffic: only lifecycle events
 * (start, stop, establish, network changes, errors). It is kept in memory for
 * the Diagnostics screen and appended to a small file so it survives a restart.
 */
object VpnEventLog {
    private const val TAG = "SimpleProxyVpn"
    private const val MAX_LINES = 400
    private const val MAX_FILE_BYTES = 128 * 1024L
    private val lines = ArrayDeque<String>()
    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    @Synchronized
    fun log(context: Context?, event: String) {
        val line = "${timeFormat.format(Date())} $event"
        Log.i(TAG, event)
        lines.addLast(line)
        while (lines.size > MAX_LINES) lines.removeFirst()
        if (context != null) {
            runCatching {
                val file = File(context.filesDir, "vpn-events.log")
                if (file.length() > MAX_FILE_BYTES) file.delete()
                file.appendText(line + "\n")
            }
        }
    }

    @Synchronized
    fun dump(context: Context? = null): String {
        if (context != null) {
            val fileLines = runCatching {
                File(context.filesDir, "vpn-events.log").readLines()
            }.getOrDefault(emptyList())
            if (fileLines.isNotEmpty()) {
                return fileLines.takeLast(MAX_LINES).joinToString("\n")
            }
        }
        return lines.joinToString("\n")
    }

    @Synchronized
    fun clear() = lines.clear()
}
