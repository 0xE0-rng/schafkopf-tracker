# Changelog

Alle nennenswerten Änderungen an **Schreiber** werden in dieser Datei dokumentiert.

## [0.2.0] - 2026-12-16

### Behobene Fehler (Scoring, Sessions & Datenbank)
- **Session-Erstellung**: Spieler-IDs und -Namen bleiben bei beliebiger Auswahlreihenfolge korrekt zugeordnet (kein Vertauschen von Bilanzen mehr).
- **Spielerfassung (`RecordRoundViewModel`)**: Lädt Session, aktive Spieler, Geber-Sitz und Regelsatz beim Öffnen des Sheets frisch aus der Datenbank — behebt steckengebliebene Geber-Rotation ab 5 Spielern und Bilanzabweichungen nach Spielerausstieg.
- **Doppel-Tippen abgesichert**: Mehrfachtippen auf „Aufzeichnen“ (inkl. Sie), „Session starten“ und CSV-Import legt keine doppelten Runden oder Sessions mehr an.
- **Session bearbeiten (`SessionEditViewModel`)**: Korrekt pro Session gescoped und zurückgesetzt — kein sofortiges Auto-Schließen beim erneuten Öffnen und kein versehentliches Bearbeiten einer vorherigen Session mehr.
- **6+ Spieler**: Nullsummen-Invariante beim Sauspiel abgesichert; bei 6 oder mehr aktiven Spielern werden automatisch alle Aussitzenden gewählt, sodass exakt 4 Spieler am Tisch spielen.
- **Ramsch-Regeln**: Pro-Spieltyp-Einstellungen für Jungfrau und Contra aus dem Regelsatz-Editor werden nun in UI und `ScoreCalculator` korrekt ausgewertet; globales Contra aktualisiert `valuePts` konsistent; Verlierer/Aussitzende können nicht als Jungfrau gewertet werden.
- **Zurück-Navigation im Wizard**: Bereinigt vorherige Ramsch- und Modifikator-Auswahlen zuverlässig beim Zurückgehen oder Wechseln des Aussitzenden.
- **Regelsätze & YAML**: Transaktionales Speichern ohne Foreign-Key-Abstürze (`isDefault` bleibt erhalten, referenzierte Spieltypen werden deaktiviert statt gelöscht, `Re -> Kontra`-Verknüpfung wird beim Seeding, Klonen und YAML-Import erhalten). Strengere YAML- und Eingabevalidierung.
- **Sitzplatz-Vergabe & Live-Updates**: Sitzplätze werden aus allen (auch inaktiven) Session-Spielern berechnet; die Session-Liste aktualisiert Spieler und Punktestände live; Spieler-Umbenennungen aktualisieren auch `session_player.player_name` und erlauben Groß-/Kleinschreibungs-Änderungen.
- **Datenbank-Schema (Migration 9)**: `UNIQUE`-Index auf `session_player(session_id, player_id)`, Sekundärindizes auf häufig abgefragte Fremdschlüssel, atomare Transaktionen und deterministische Sortierung (`played_at DESC, id DESC`).

### Behobene Fehler (Geräte-Sync, CSV & Plattform)
- **WebRTC Geräte-Sync**: Behebt Deadlock auf Gast-Seite (bereits offener DataChannel), blockierenden State-Collector, native Ressourcen-Leaks beim Schließen, fehlendes Backpressure-Handling beim Senden sowie potenzielle Endlosschleife/OOM beim Dekodieren ungültiger Sync-Codes (jetzt auf Hintergrund-Thread). Fügt Retry-Button und Doppel-Submit-Schutz hinzu und synchronisiert abgeschlossene Sessions duplikatfrei per Zeitstempel.
- **CSV Export & Import**: Aussitzende Spieler werden als leere Zellen exportiert statt als `0` (keine verfälschten Runden-/Siegraten-Statistiken nach Sync/Import); RFC-4180-Quoting für Anführungszeichen; Durchmarsch-Erkennung bei Ramsch; auch deaktivierte Spieltypen (z. B. Geier) werden beim Import korrekt zugeordnet; Import läuft atomar in einer Transaktion.
- **Android / Release / Datenschutz**: `proguard-rules.pro` korrigiert (`domain.model` + WebRTC-Observer), `isShrinkResources = true`, `allowBackup="false"`, eingeschränkter `FileProvider`-Pfad (`exports/`) inkl. `ClipData`, robuster CSV-Picker (`OpenDocument`), QR-Scanner-Fehlerfeedback & ML-Kit-Metadaten, Koin-Logger nur in Debug-Builds.

## [0.1.0] - 2026-06-12

- Erste Veröffentlichung des Schafkopf-Schreibers (Sessions, Sauspiel/Wenz/Geier/Solo/Sie/Ramsch, konfigurierbare Regelsätze & Modifikatoren, 5+-Spieler-Rotation, Abrechnung, Statistiken, CSV-Export/-Import, WebRTC Geräte-Sync).
