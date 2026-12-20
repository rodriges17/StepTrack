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
