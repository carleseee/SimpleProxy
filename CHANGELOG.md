# Changelog

## 1.0.3

- Tunnel now uses the same proven configuration as Super Proxy: MTU 1500, IPv4-only by default and no forced underlying network.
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
