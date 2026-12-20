# StepTrack

StepTrack ist eine lokale Android-App für Schritte aus Health Connect. Die Ansicht «Heute» zeigt den Fortschritt zum persönlichen Ziel. Statistiken und Kalender erschliessen die lokale Historie.

## Projektstand

Die [Anforderungsspezifikation](docs/StepTrack-Anforderungsspezifikation.pdf) beschreibt den Zielumfang. Der bisherige PoC bestätigte am Pixel 8a den Lesezugriff. Die Entwicklung erfolgt schrittweise.

- Zielplattform ab Android 14, Referenzgerät Pixel 8a mit Android 17
- Application-ID `ch.rodriges17.steptrack`, erste Version `0.1.0`
- `main` für freigegebene Stände und `develop` für die Entwicklung
- UI-Prototyp im separaten Branch `prototype/ui`. Dort die HTML-Datei herunterladen und lokal im Browser öffnen. Es werden Beispieldaten verwendet.

## Projektunterlagen

[Architektur](ARCHITECTURE.md), [Datenschutz](PRIVACY.md), [Entwicklungsregeln](AGENTS.md) und [Änderungen](CHANGELOG.md).

## Lokaler Test

Mit JDK 17 oder 21, Android SDK 35 und Build Tools 35.0.0 im Projektordner
`./gradlew assembleDebug testDebugUnitTest lintDebug` ausführen.
Das Pixel 8a mit USB-Debugging verbinden. Mit `./gradlew installDebug connectedDebugAndroidTest` installieren und die Oberfläche testen.
Alternativ `app/build/outputs/apk/debug/app-debug.apk` aufs Gerät kopieren und öffnen.
Im Flugmodus StepTrack neben dem bisherigen PoC starten. Name, Icon und «Heute» kontrollieren.
Test- und Release-Schlüssel unterscheiden sich. Vor einem Wechsel Testdaten sichern.

## GitHub Actions

«Android» prüft develop und Pull Requests. Im manuellen Lauf liefert «test» das APK-Artefakt nach grünen Prüfungen. ZIP entpacken und wie oben installieren. «negative» erzwingt einen Fehler ohne Artefakt. Vor «release» das Environment release auf main einschränken, unabhängige Freigabe verlangen und dort SIGNING_STORE_BASE64, SIGNING_ALIAS, SIGNING_STORE_PASSWORD und SIGNING_KEY_PASSWORD hinterlegen. Den dauerhaften Schlüssel separat sichern. Nur nach ausdrücklicher Freigabe auf main ausführen. Die signierte APK bleibt ein Workflow-Artefakt.

## Verwendung im Teststand 0.1.0

1. Öffne «Heute». Erlaube den Lesezugriff auf Schritte und speichere ein positives Tagesziel. Du kannst die Einrichtung auch ohne Leserecht abschliessen oder eine vorhandene Sicherung öffnen.
2. Tippe auf das Datum für den Kalender. Wische über die Wochenleiste und tippe auf einen Tag. Der Ring öffnet die Tageslinie. Ziehe über das Diagramm, um das Intervall zu lesen.
3. Unter «Statistiken» wechselst du zwischen Tag, Woche, Monat, Jahr und Gesamt. Die Beschriftung unter einem ausgewählten Balken öffnet das Detail. «Zurück» führt zur vorherigen Ansicht.
4. Unter «Einstellungen» änderst du Darstellung, Ziele, optionale Freigaben und Mitteilungen. Die Diagnose nennt den letzten Abgleich. Ein Strich steht für fehlende Daten.
5. Wähle für CSV einen Zeitraum und eine Auflösung. CSV ist unverschlüsselt. Verwende für eine Wiederherstellung die passwortgeschützte STB-Datei. Prüfe die Vorschau, bevor du zusammenführst oder ersetzt.

## Geräteabnahme

Für ein Update beide APKs mit demselben Testschlüssel bauen. Zuerst den älteren Stand installieren, synthetische Schrittdaten importieren, das Ziel und die Darstellung ändern. Danach mit `adb install -r` die neue APK über die bestehende Installation installieren. Werte, Zielhistorie und Darstellung vergleichen. Anschliessend mit einem separaten Testprofil die Neuinstallation prüfen. Das Löschen der App entfernt lokale Daten.

Für den Abgleich in Health Connect denselben Zeitraum und die Quellenpriorität prüfen. Zugriff entziehen, die App erneut öffnen, das lokale Archiv kontrollieren und die Freigabe wieder erteilen. Für die Wochensicherung einen Testordner verwenden und nach der sechsten erfolgreichen Sicherung die fünf jüngsten Dateien sowie eine unveränderte manuelle Datei prüfen.
