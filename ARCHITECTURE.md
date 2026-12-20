# Geplante Architektur

Die Compose-Oberfläche verwendet Material 3, Kotlin und Flow. Die Ansichten beobachten die lokale Datenbank. Ein Repository liest über Health Connect aggregierte Schrittwerte, damit sich überlappende Quellen nach deren Prioritäten behandelt werden. Der Datenzugriff bleibt lesend.

## Lokales Modell

Room verwaltet Zeitintervalle, Änderungen am Tagesziel, Sperren gegen Reimport und den letzten erfolgreichen Abgleich. DataStore verwaltet Einstellungen. Die Wochen beginnen montags. UTC-Grenzen und lokale Zuordnung halten wiederholte Stunden bei Zeitumstellungen auseinander.

Ein Abgleich ersetzt betroffene Intervalle und schliesst Lücken. Ein expliziter Nullwert darf eine Korrektur sein. Fehlen Daten, bleiben archivierte Werte erhalten. Der letzte erfolgreiche Stand wird erst nach erfolgreicher Übernahme fortgeschrieben. Der optionale tägliche WorkManager-Auftrag ergänzt den Vordergrundabgleich.

## Auslieferung

Gradle mit Kotlin DSL, automatisierte Tests und Lint sind für die native Implementierung vorgesehen. Backup-Schlüssel auf dem Gerät mit Android Keystore schützen. Test- und Release-Artefakte trennen. Die vereinbarten Prüffälle und Auslieferungsphasen stehen in der Spezifikation.
