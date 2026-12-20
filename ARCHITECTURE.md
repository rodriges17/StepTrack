# Architektur

Die Compose-Oberfläche verwendet Material 3, Kotlin und Flow. Die Ansichten beobachten die lokale Datenbank. Ein Repository liest über Health Connect aggregierte Schrittwerte, damit sich überlappende Quellen nach deren Prioritäten behandelt werden. Der Datenzugriff bleibt lesend.

## Lokales Modell

Room verwaltet Zeitintervalle, Änderungen am Tagesziel, Sperren gegen Reimport und den letzten erfolgreichen Abgleich. DataStore verwaltet Einstellungen. Die Wochen beginnen montags. UTC-Grenzen und lokale Zuordnung halten wiederholte Stunden bei Zeitumstellungen auseinander.

Ein Abgleich ersetzt betroffene Intervalle und schliesst Lücken. Ein expliziter Nullwert darf eine Korrektur sein. Fehlen Daten, bleiben archivierte Werte erhalten. Der letzte erfolgreiche Stand wird erst nach erfolgreicher Übernahme fortgeschrieben. Der optionale tägliche WorkManager-Auftrag ergänzt den Vordergrundabgleich.

## Auslieferung

Gradle mit Kotlin DSL, automatisierte Tests und Lint prüfen das Android-Projekt. Backup-Schlüssel auf dem Gerät mit Android Keystore schützen. Test- und Release-Artefakte trennen. Die vereinbarten Prüffälle und Auslieferungsphasen stehen in der Spezifikation.

## Implementierung 0.1.0

MainActivity stellt die Compose-Navigation bereit. Room liefert die Tabellen Reading, Goal und Exclusion als lokale Datenbasis. Der Primärschlüssel einer Messung ist der UTC-Beginn in Millisekunden. Das Feld inferred markiert einen aus der Importzeitzone abgeleiteten Offset. Das erste Room-Schema hat Version 1. Es existiert kein automatischer destruktiver Fallback.

Health verwendet die Android-Plattform-API ab API 34. Bei Verlaufszugriff ermittelt eine auf einen Datensatz begrenzte Abfrage den ältesten Zeitstempel. Die Werte stammen aus der Aggregation über 15 Minuten. Sync schreibt sie blockweise in Transaktionen. Ein Mutex koordiniert Import, Löschen und Wiederherstellung. Der Erfolgszeitpunkt ändert sich erst am Ende. Nach einem Fehler können bereits gespeicherte Blöcke erneut gelesen werden.

Domain enthält die Berechnungen. Statistics und Today gruppieren nach gespeichertem lokalem Datum. DataStore enthält die Einstellungen. WorkManager plant tägliche Synchronisation, wöchentliche Sicherung und die optionale Erinnerung. Das Betriebssystem darf diese Aufträge verzögern.

Eine STB-Datei enthält Kennung und Formatversion, zufälliges Salt, IV und authentifizierten Inhalt. PBKDF2-HMAC-SHA256 mit 600’000 Iterationen leitet den AES-256-GCM-Schlüssel ab. Automatische Sicherungen verwenden ein im Android Keystore geschütztes Passwort. Die Zuordnung der automatisch erzeugten Dokumente erfolgt über die gespeicherten URIs. Vor dem Import wird eine separate verschlüsselte Kopie in noBackupFilesDir geschrieben.
