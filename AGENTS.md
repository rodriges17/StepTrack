# Entwicklung von StepTrack

- Vor einer Änderung betroffene Q-Nummern in der Spezifikation prüfen. Abweichungen als Entscheidung dokumentieren.
- Änderungen über develop vorbereiten. Erst auf ausdrückliche Freigabe nach main übernehmen und eine Release-APK publizieren.
- Kotlin, Compose, Room und zentrale de-CH-Texte verwenden. Die Offline-Funktion erhalten.
- Keine personenbezogenen Daten, Schlüssel oder lokalen Exporte einchecken. Nur synthetische Testdaten verwenden.
- Vor Auslieferung Build, automatisierte Tests, Lint, Manifest, Signatur, Version, Migration und Download prüfen. Fehlende Prüfungen benennen.
- README, Architektur, Datenschutz und Changelog aktuell halten. Keine separaten Markdown-Dateien für erledigte Einzelaufgaben erstellen.
