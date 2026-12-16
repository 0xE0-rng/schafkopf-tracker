# Schreiber 🃏

Ein Schafkopf-Schreiber für den Stammtisch: Spiele aufzeichnen, Punktestände
führen, am Ende fair abrechnen — komplett offline, ohne Konto, ohne Server.

## Features

- **Sessions & Spiele**: Sauspiel, Wenz, Geier, Solo, Sie und Ramsch (inkl.
  Durchmarsch, Jungfrau, Klopfen und Contra-Varianten)
- **Konfigurierbare Regelsätze**: Spieltypen, Basiswerte, Laufende, Schneider/
  Schwarz-Boni und freie Modifikatoren (Kontra, Re, Tout, …) mit eigenem Icon,
  Multiplikator oder Bonus — auch als YAML exportierbar
- **5+ Spieler**: automatische Geber-Rotation mit Aussitzen-Vorschlag,
  Spieler können während der Session ein- und aussteigen
- **Abrechnung**: Zahlungsvorschläge per Gläubiger/Schuldner-Matching,
  optional in Cent/Euro statt Punkten
- **Statistiken**: Punkteverlauf pro Spieler, beste/schlechteste Spiele,
  Sieg/Niederlagen-Bilanz
- **CSV-Export/-Import**: Sessions als CSV teilen oder wieder einlesen
- **Geräte-Sync**: Sessions per WebRTC direkt zwischen zwei Geräten
  abgleichen — Kopplung per QR-Code oder Copy/Paste, kein Server nötig

## Tech

Kotlin Multiplatform + Compose Multiplatform (Android primär; iOS/wasmJs als
Stubs), SQLDelight, Koin. Geräte-Sync über WebRTC-DataChannels
(manuelles Signaling, STUN-only).

## Build

```bash
./gradlew :composeApp:assembleDebug   # APK: composeApp/build/outputs/apk/debug/
./gradlew :composeApp:testDebugUnitTest
```

Installation per ADB: `adb install -r composeApp-debug.apk`

## Releases

Fertige APKs liegen unter [Releases](https://github.com/0xE0-rng/schafkopf-tracker/releases).
