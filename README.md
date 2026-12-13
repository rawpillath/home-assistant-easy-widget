# Home Assistant Easy Widget

An independent Android home-screen widget for Home Assistant. Control lights, switches and compatible roller shutters directly from your home screen. This is not an official Home Assistant app.

**[Download the APK](https://github.com/rawpillath/home-assistant-easy-widget/releases/latest)** · [F-Droid-compatible repository](F-Droid.md) · [Privacy](PRIVACY.md)

![Illustration showing a living-room page and shutter controls with fictional devices](Widget-Preview.png)

*Illustration with sample devices, not a live-system screenshot.*

- Starts with one vertically scrolling page for all devices. Add named pages with the small **+**, choose and sort devices, and see the page title in the widget.
- Swipe sideways between named pages in the app. In the home-screen widget, use the wide arrows.
- The layout is always vertical, with a lightly translucent widget background.
- Switch lights on and off; control supported shutters with Open, Stop, Close and 25/50/75% closed presets. For continuous adjustment, drag the shutter tile inside the app.
- After a shutter command, the app and widget briefly check the reported position without sending another command. The fill shows 100% once Home Assistant reports closed.
- Android 8 or later. Some launchers vary in widget behavior: if taps don't work in the scrolling list, try **Settings → Widget pages → Widget scrolling: Off**.
- Connect to your own Home Assistant instance with your own long-lived access token. No account on our side, no analytics, and no credentials supplied. Use HTTPS for remote connections.
- GitHub APK: check the SHA-256 asset in the release. A private test build uses a different signing key and cannot be updated in place by this public APK. If you have the test build, save any setup details you need before uninstalling it.
- Android source: open this directory in Android Studio (SDK 36, JDK 17), or run `gradle :app:assembleRelease` with a compatible local Gradle version. To test command mapping and build a test APK with the Android SDK, see `scripts/BuildTestApk.sh`. Test signing is separate.
- License: [MIT](LICENSE).

## Deutsch

Ein inoffizielles Android-Widget für Home Assistant. Schalte Lampen und Schalter direkt am Startbildschirm. Kompatible Rollos kannst du dort öffnen, stoppen, schließen oder auf 25, 50 oder 75 Prozent geschlossen stellen. In der App ziehst du den Regler stufenlos. Standardmäßig gibt es eine vertikale Seite mit allen Geräten und ein leicht transparentes Widget. Über **+** kannst du benannte Seiten hinzufügen und Geräte zuordnen. In der App wechselst du per Wischgeste, im Startbildschirm-Widget über die breiten Pfeile. Nach einem Fahrbefehl wird die vom Server gemeldete Rollo-Position weiter abgefragt; bei „geschlossen“ zeigt die Anzeige 100 %.

**[APK herunterladen](https://github.com/rawpillath/home-assistant-easy-widget/releases/latest)** · Android 8 oder neuer. Falls dein Startbildschirm Tasten im scrollbaren Widget nicht annimmt, nutze **Einstellungen → Widget-Seiten → Widget scrollen: Aus**.

Die App verbindet sich direkt mit deinem eigenen Home Assistant. Du brauchst einen eigenen langlebigen Zugriffstoken; es sind keine Zugangsdaten enthalten. Kein Tracking. Die öffentliche APK ist anders signiert als der private Testbuild. Wer den Testbuild installiert hat, muss ihn für die öffentliche APK erst deinstallieren; dabei gehen lokale Einstellungen verloren.

Die Abbildung verwendet ausschließlich Beispieldaten. Ein Google-Play-Link wird ergänzt, sobald es eine bestätigte Veröffentlichung gibt.
