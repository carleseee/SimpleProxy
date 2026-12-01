package com.carlese.simpleproxy.app.vpn

import android.util.Log

/**
 * Lightweight lifecycle log for the VPN service.
 *
 * It never contains proxy credentials or user traffic: only lifecycle events
 * (start, stop, establish, network changes, errors). It is written to Logcat
 * only; no file is kept on the device.
 */
object VpnEventLog {
    private const val TAG = "SimpleProxyVpn"

    fun log(event: String) {
        Log.i(TAG, event)
    }
}
