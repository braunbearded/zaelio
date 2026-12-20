# Übersichten: SQL-Abfragen und JVM-Diagnose

## Umfang

`OverviewPerformanceTest` läuft auf Robolectric API 34 mit nativer SQLite. Eine ausschließlich im Test installierte `rawQueryWithFactory`-Shadow zählt die App-Cursor-Abfragen und leitet sie unverändert an Android/SQLite weiter. Interne Connection-PRAGMAs, Transaktionsoperationen und CursorWindow-Refills sind keine separat gezählten Abfragen.

Fixtures: 10 Tracker / 100 Sessions / 400 Records und 100 / 1000 / 4000, je vier Felder, feste IDs/Zeitstempel und explizite manuelle Reihenfolge. Gemessen werden Tracker-Lesen und beide Home-Ansichten mit View-Aufbau plus manuellem `measure`/`layout` bei 320 × 640 Pixeln. Je Fall ein Warm-up und drei Samples, Median mit `System.nanoTime()`. Kein Draw-/GPU-/Framerate-Test; Legacy-Robolectric-Textmessung ersetzt keine Geräte-Typografie. JDK 26 / lokaler Container, keine Aussage über reale Android-Geschwindigkeit.

## Vorher/Nachher

Ein isoliertes Messpaar vor/nach der Änderung, gleiche Fixture und Umgebung:

| Tracker / Sessions | Fall | Cursor-Abfragen vorher → nachher | JVM-Median ms vorher → nachher |
|---|---|---|---|
| 10 / 100 | Tracker lesen | 21 → **2** | 12,33 → 3,02 |
| 10 / 100 | Sessions aufbauen/layouten | 122 → **4** | 540,25 → 465,61 |
| 10 / 100 | Tracker aufbauen/layouten | 22 → **3** | 51,58 → 63,00 |
| 100 / 1000 | Tracker lesen | 201 → **2** | 43,68 → 4,46 |
| 100 / 1000 | Sessions aufbauen/layouten | 1202 → **5** | 1668,15 → 1340,15 |
| 100 / 1000 | Tracker aufbauen/layouten | 202 → **3** | 158,35 → 129,11 |

Die Abfragezahlen sind deterministische Regression-Budgets, die Zeiten nur Diagnose. Beispielsweise war das kleine Tracker-Layout im Messpaar nicht schneller. Weitere Läufe/JIT-Warm-up schwanken deutlich (im vollständigen Testlauf etwa 1243 ms für die große Session-Ansicht); keine Prozent-/Latenzgarantie und keine Timing-Schwellen im CI.

## Änderung und Grenzen

- `TrackingDatabase.trackers()` liest Tracker nach `overviewOrder,id` und alle Felder nach `trackerId,sortOrder,id` in zwei Queries (nur eine bei leerer Tracker-Tabelle). Gemeinsame Row-Mapper erhalten alle Metadaten wie im Einzel-Leseweg; leere Templates bleiben sichtbar.
- Home lädt nur die **nach Filter/Sortierung sichtbaren** Session-Records, in höchstens 500 IDs pro Query. Das bleibt unter dem API-23-SQLite-Limit von 999 Bind-Variablen. Leere Session-Auswahl braucht keine Record-Query; Sessions ohne Records haben leere Maps.
- Ein nicht leerer Session-Render braucht `3 + ceil(sichtbare Sessions / 500)` Cursor-Abfragen, Tracker-Render drei. Vorschauen verwenden die fertigen Maps statt einer Query pro Karte. Keine dauerhaften Caches, keine Schreiboperationen oder Änderung manueller Reihenfolgen/IDs/Werte/Zeitstempel.
- Native `EXPLAIN QUERY PLAN` bestätigt für Session-Record-IN-Abfragen den bestehenden `sqlite_autoindex_field_records_1` aus `UNIQUE(sessionId,fieldId)`. Kein zusätzlicher Index und keine Schemaerhöhung; v9 bleibt unverändert.
- Seit dem neunten Durchgang scrollen Header, Filterkarte/Chips und Listbox zusammen im selben ScrollView, damit kleine Höhen/große Schrift/IME den Listenviewport nicht auf 0 reduzieren. Die Tabelle oben bleibt das historische isolierte Messpaar der Query-Optimierung; heutige Layoutzeiten können davon abweichen, Query-Budgets gelten weiterhin.
- Alle Karten werden weiterhin gleichzeitig in einem `ScrollView` aufgebaut. View-/Text-Layout bleibt bei großen Beständen teuer; ein Renderer-Umbau braucht erst reale Geräte-/Speichermessung, nicht nur weniger SQL-Queries.

Regressionen vergleichen Bulk-/Einzel-Tracker inklusive leerer Templates/Sortier-Ties/Null-Metadaten, 501 ausgewählte Sessions auf API 23/34 mit IDs über 32 Bit, leeren/ausgeblendeten Sessions, expliziten Nullwerten und stabilen Record-IDs/Zeitstempeln. Gefilterte Vorschauen, manuelle Reihenfolge und vollständiger Daten-Snapshot bleiben auch nach DB-Neuöffnung gleich.

## Wiederholen

```bash
./gradlew testDebugUnitTest --tests 'com.zaelio.app.OverviewPerformanceTest' --rerun-tasks
```

Diagnosezeilen `OVERVIEW_BENCH` stehen in `app/build/test-results/testDebugUnitTest/TEST-com.zaelio.app.OverviewPerformanceTest.xml` (`system-out`) und im HTML-Testbericht. Volle Suite zusätzlich mit `./gradlew testDebugUnitTest` prüfen. Für echte Geräteprüfungen siehe [device-smoke.md](device-smoke.md).

Keine F-Droid-Verifikation, Release-/Toolchain-/Signing-Änderung oder neue Abhängigkeit Teil dieser Messung.
