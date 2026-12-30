# Changelog

## 2.0.0

- Complete Material 3 Expressive redesign with three tabs: Home, Diagnostics and Settings.
- New floating phone navigation dock and persistent Android TV / tablet navigation rail with deterministic D-pad focus.
- New Home screen with expressive connection button, active profile chip and redesigned profile cards.
- Profile actions: swipe right to delete with Undo, swipe left to edit, long-press for the context menu, long-press + drag to reorder and a single favorite/default profile.
- Favorite flag and manual sort order are persisted locally (Room v2 migration) and synced end-to-end encrypted through Firestore.
- Redesigned add/edit proxy sheet on phones and full-screen editor on Android TV / large screens with D-pad field traversal, quick URI import and all fields visible without scrolling on TV.
- New Split Shield launcher icon, monochrome icon, in-app brand mark, notification icon and Android TV banner.
- Redesigned Diagnostics dashboard with overall status, latency gauge, proxy/device IP cards and test rows; the connection test is available only while the VPN is connected.
- Redesigned Security screen with Always-on VPN status card and icon-based protection switches.
- Redesigned Settings with compact grouped cards, section labels and consistent brand mark.
- Android TV improvements: instant page switching, faster start-up, essential release build, focus rings, dedicated tab focus, focus kept on the primary account action (Sign in / Sync) while syncing, context menu focus on the first action instead of the sheet handle, and direct D-pad access to favorite/menu actions on profile cards.
- Connectivity fixes: smarter DNS fallback (DoH/DoT), DNS cache no longer caches temporary failures and preserves 0x20 query casing, stricter SOCKS5 UDP DNS probe validation, immediate profile switch while connected and longer tunnel connect timeout.
- Accessibility: dynamic favorite/remove-favorite labels in all 9 languages and consistent D-pad focus handling.
- Ko-fi support button now reads “Dona su Ko-Fi” / “Donate on Ko-Fi” (localized in all 9 languages).

## 1.0.7

- Update checks now run periodically in the background, even while the app stays open for days.
- Automatic checks are rescheduled when the setting changes and still respect the 6-hour throttle.
- The last successful check is stored only after a completed network response, so temporary offline or DNS errors no longer suppress retries for six hours.
- An update found by the background worker is cached and restored when the app returns to the foreground.
- On Android 13+, the app asks for notification permission when an update is available, so the update notice can be shown.

## 1.0.6

- Complete translations for all 9 supported languages: Italian, English, French, German, Spanish, Russian, Chinese, Japanese and Polish.
- Removed the legacy diagnostic log file; the app now logs only to Logcat.
- Internal cleanup: removed dead IPv6 configuration code and unused strings.

## 1.0.5

- Fixed the Security subtitle: replaced the "Kill switch" reference with "Always-on VPN", matching the feature actually shown in the screen.

## 1.0.4

- New "Proxy" DNS mode: DNS queries are sent through the tunnel and the proxy. It is now the default.
- "System/Private DNS" remains available; when selected, the app warns that a strict Private DNS can fail or bypass the proxy if port 853 is blocked.
- Installations still on the old System default switch to Proxy DNS once; the choice can be changed in Options.
- Fixed IPv6 blocking: the option now truly blocks IPv6 instead of routing it into the tunnel, which could break DNS and cause connection resets.
- IPv6 blocking is on by default. When on, IPv6 is rejected immediately; when off, IPv6 can bypass the proxy and Diagnostics shows it.
- Existing installations enable IPv6 blocking once; it can be disabled in Security.
- Improved spacing between text and switches in Security.

## 1.0.3

- Tunnel now uses this configuration: MTU 1500, IPv4-only by default and no forced underlying network.
- Fixed intermittent DNS failures and Chrome "connection reset" errors while the VPN was connected.
- Disconnecting now always tears down the tunnel and removes the VPN notification; no reboot is needed.
- The app disconnects automatically if the proxy is unreachable or the tunnel does not carry traffic (fail-open).
- IPv6 blocking is now opt-in in Security (off by default).
- Removed the temporary debug controls from Diagnostics.
- On the first launch after updating from 1.0.2, "Include selected apps" is switched to the safe "Exclude selected apps" mode and IPv6 blocking is turned off, matching the new defaults. You can re-enable both in Options and Security.

## 1.0.2

- New Security screen: Always-on VPN status with a shortcut to Android settings, IPv6 blocking, QUIC/UDP blocking and leak alerts.
- New Connection diagnostics: real IP through the proxy, device IP, latency, DNS, IPv6 and UDP/QUIC status, with a basic leak warning and a WebRTC browser test shortcut.
- Options reordered: Security, DNS, Split tunneling and Diagnostics are now separate blocks with their own icon.
- Home screen shows a green/red indicator next to Connected/Disconnected.
- Security and Diagnostics are centered and width-capped on large screens and Android TV.

## 1.0.1

- Fixed Google Sign-In on Android TV devices by falling back to the classic Google Sign-In flow when Credential Manager is cancelled or unavailable.
- Improved the split tunneling dialog on Android TV: the window now expands to the full screen, giving the app list much more vertical space.
- Restored compatibility with Google Play Services builds that still provide the classic GoogleSignIn API.

## 1.0.0

- Initial public release.
- SOCKS5, SOCKS4/SOCKS4a, HTTP and HTTPS proxy support, including TCP and UDP.
- Zero-knowledge End-to-End Encrypted profile sync via Firebase and Google Drive.
- Split tunneling with All / User / System filters, system app badges, shared-UID grouping and Select all / Deselect all.
- "Include only selected" keeps all other apps, including OS background traffic, outside the VPN.
- Custom DNS with DoH / DNS-over-TCP fallback.
- Android TV support, Quick Settings tile, auto-start and auto-reconnect.
- In-app update checker with APK download to Downloads and installer integration.
- Available in Italian, English, French, German, Spanish, Russian, Chinese, Japanese and Polish.
