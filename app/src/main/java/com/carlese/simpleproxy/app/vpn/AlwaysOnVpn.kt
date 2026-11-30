package com.carlese.simpleproxy.app.vpn

import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * State of Android's "Always-on VPN" configuration for this device.
 *
 * When the user enables always-on VPN (especially together with
 * "Block connections without VPN"), the system - not the app - decides
 * whether traffic is allowed. Disconnecting the VPN from the app can
 * therefore leave the device without connectivity until Android brings
 * the tunnel back or the setting is turned off.
 */
data class AlwaysOnVpnState(
    val appPackage: String?,
    val lockdown: Boolean
) {
    fun isThisApp(context: Context): Boolean = appPackage == context.packageName
}

fun readAlwaysOnVpn(context: Context): AlwaysOnVpnState = runCatching {
    val resolver = context.contentResolver
    AlwaysOnVpnState(
        appPackage = Settings.Secure.getString(resolver, "always_on_vpn_app"),
        lockdown = Settings.Secure.getInt(resolver, "always_on_vpn_lockdown", 0) == 1
    )
}.getOrDefault(AlwaysOnVpnState(null, false))

fun openVpnSettings(context: Context) {
    val vpnIntent = Intent(Settings.ACTION_VPN_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(vpnIntent) }.isFailure) {
        val fallback = Intent(Settings.ACTION_WIRELESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(fallback) }
    }
}
