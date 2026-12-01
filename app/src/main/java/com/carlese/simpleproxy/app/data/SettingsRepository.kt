package com.carlese.simpleproxy.app.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import com.carlese.simpleproxy.app.ui.theme.AppAccentColor
import com.carlese.simpleproxy.app.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class AppLanguage {
    IT, EN, FR, DE, ES, RU, ZH, JA, PL;

    companion object {
        fun fromLocale(locale: Locale = Locale.getDefault()): AppLanguage =
            when (locale.language.lowercase()) {
                "it" -> IT
                "en" -> EN
                "fr" -> FR
                "de" -> DE
                "es" -> ES
                "ru" -> RU
                "zh" -> ZH
                "ja" -> JA
                "pl" -> PL
                else -> EN
            }
    }
}

enum class SplitTunnelMode { EXCLUDE, INCLUDE }

@Immutable
data class AppSettings(
    val language: AppLanguage = AppLanguage.fromLocale(),
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val accentColor: AppAccentColor = AppAccentColor.BLUE,
    val amoledPureBlack: Boolean = false,
    val dnsOption: AppDnsOption = AppDnsOption.PROXY,
    val customDns: String = "",
    val autoStart: Boolean = false,
    val autoReconnect: Boolean = true,
    val persistentNotification: Boolean = true,
    val autoSyncOnStart: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val splitTunnelMode: SplitTunnelMode = SplitTunnelMode.EXCLUDE,
    val excludedApps: Set<String> = emptySet(),
    val blockIpv6: Boolean = true,
    val blockQuic: Boolean = false,
    val leakAlerts: Boolean = true,
    val activeProfileId: String? = null,
    val lastSyncTime: String? = null
)

class SettingsRepository private constructor(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("simpleproxy_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    @Synchronized
    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        if (next == _settings.value) return
        _settings.value = next
        save(next)
    }

    private fun load(): AppSettings {
        val defaultLang = AppLanguage.fromLocale()
        val lang = prefs.getString("language", null)
            ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: defaultLang
        val theme = prefs.getString("theme_mode", null)
            ?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() } ?: AppThemeMode.SYSTEM
        val accent = prefs.getString("accent_color", null)
            ?.let { runCatching { AppAccentColor.valueOf(it) }.getOrNull() } ?: AppAccentColor.BLUE
        val storedDns = prefs.getString("dns_option", null)
            ?.let { runCatching { AppDnsOption.valueOf(it) }.getOrNull() } ?: AppDnsOption.PROXY
        val migrateDnsDefault = !prefs.getBoolean("dns_proxy_default_v1", false)
        val migrateIpv6Block = !prefs.getBoolean("ipv6_block_default_v2", false)
        val dns = if (migrateDnsDefault && storedDns == AppDnsOption.SYSTEM) {
            AppDnsOption.PROXY
        } else {
            storedDns
        }
        val storedSplitMode = prefs.getString("split_tunnel_mode", null)
            ?.let { runCatching { SplitTunnelMode.valueOf(it) }.getOrNull() } ?: SplitTunnelMode.EXCLUDE
        val storedExcluded = prefs.getStringSet("excluded_apps", null)?.toSet() ?: emptySet()
        // 1.0.3 applies the new defaults once to existing installs: an
        // include-list VPN is switched to the safe exclude mode, and IPv6
        // stays outside the tunnel unless the user enables it again.
        val legacyDefaultsKeys = prefs.all.keys.filter { it.endsWith("_proxy_defaults_v1") }
        val migrateDefaults = !prefs.getBoolean("tunnel_defaults_v1", false) &&
            legacyDefaultsKeys.none { prefs.all[it] == true }
        val splitMode = if (migrateDefaults && storedSplitMode == SplitTunnelMode.INCLUDE) {
            SplitTunnelMode.EXCLUDE
        } else {
            storedSplitMode
        }
        val excluded = if (migrateDefaults && storedSplitMode == SplitTunnelMode.INCLUDE) {
            emptySet()
        } else {
            storedExcluded
        }

        val settings = AppSettings(
            language = lang,
            themeMode = theme,
            accentColor = accent,
            amoledPureBlack = prefs.getBoolean("amoled_pure_black", false),
            dnsOption = dns,
            customDns = prefs.getString("custom_dns", "") ?: "",
            autoStart = prefs.getBoolean("auto_start", false),
            autoReconnect = prefs.getBoolean("auto_reconnect", true),
            persistentNotification = prefs.getBoolean("persistent_notification", true),
            autoSyncOnStart = prefs.getBoolean("auto_sync_on_start", true),
            autoCheckUpdates = prefs.getBoolean("auto_check_updates", true),
            splitTunnelMode = splitMode,
            excludedApps = excluded,
            blockIpv6 = if (migrateIpv6Block) true else prefs.getBoolean("block_ipv6", true),
            blockQuic = prefs.getBoolean("block_quic", false),
            leakAlerts = prefs.getBoolean("leak_alerts", true),
            activeProfileId = prefs.getString("active_profile_id", null),
            lastSyncTime = prefs.getString("last_sync_time", null)
        )
        if (migrateDefaults) {
            prefs.edit {
                putString("split_tunnel_mode", settings.splitTunnelMode.name)
                putStringSet("excluded_apps", HashSet(settings.excludedApps))
                putBoolean("block_ipv6", settings.blockIpv6)
            }
        }
        if (!prefs.getBoolean("tunnel_defaults_v1", false) || legacyDefaultsKeys.isNotEmpty()) {
            prefs.edit {
                putBoolean("tunnel_defaults_v1", true)
                legacyDefaultsKeys.forEach { remove(it) }
            }
        }
        if (migrateDnsDefault) {
            prefs.edit {
                putBoolean("dns_proxy_default_v1", true)
                putString("dns_option", settings.dnsOption.name)
            }
        }
        if (migrateIpv6Block) {
            prefs.edit {
                putBoolean("ipv6_block_default_v2", true)
                putBoolean("block_ipv6", settings.blockIpv6)
            }
        }
        return settings
    }

    private fun save(s: AppSettings) {
        prefs.edit {
            putString("language", s.language.name)
            putString("theme_mode", s.themeMode.name)
            putString("accent_color", s.accentColor.name)
            putBoolean("amoled_pure_black", s.amoledPureBlack)
            putString("dns_option", s.dnsOption.name)
            putString("custom_dns", s.customDns)
            putBoolean("auto_start", s.autoStart)
            putBoolean("auto_reconnect", s.autoReconnect)
            putBoolean("persistent_notification", s.persistentNotification)
            putBoolean("auto_sync_on_start", s.autoSyncOnStart)
            putBoolean("auto_check_updates", s.autoCheckUpdates)
            putString("split_tunnel_mode", s.splitTunnelMode.name)
            putStringSet("excluded_apps", HashSet(s.excludedApps))
            putBoolean("block_ipv6", s.blockIpv6)
            putBoolean("block_quic", s.blockQuic)
            putBoolean("leak_alerts", s.leakAlerts)
            putString("active_profile_id", s.activeProfileId)
            putString("last_sync_time", s.lastSyncTime)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: SettingsRepository? = null

        fun getInstance(context: Context): SettingsRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SettingsRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
