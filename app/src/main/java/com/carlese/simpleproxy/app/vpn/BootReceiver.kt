package com.carlese.simpleproxy.app.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.carlese.simpleproxy.app.data.AppUpdateManager
import com.carlese.simpleproxy.app.data.ProxyDatabase
import com.carlese.simpleproxy.app.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        if (action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            AppUpdateManager.cleanupPendingUpdateIfRequested(context)
        }

        val settings = SettingsRepository.getInstance(context).settings.value
        if (!settings.autoStart) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val profiles = ProxyDatabase.getInstance(context).proxyDao().getAllOnce()
                val favorite = profiles.firstOrNull { it.isFavorite }
                val targetId = favorite?.id ?: settings.activeProfileId ?: profiles.firstOrNull()?.id
                // Avvia solo se il permesso VPN di sistema era già stato concesso dall'utente
                if (!targetId.isNullOrBlank() && VpnService.prepare(context) == null) {
                    SimpleProxyVpnService.start(context, targetId)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
