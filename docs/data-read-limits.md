# Prefill, Backup-Lesen und große SQLite-Texte

## Reproduzierbare JVM-Messung

`DataReadPerformanceTest` verwendet native Robolectric-SQLite auf API 34 und dieselbe test-only Query-Shadow wie `OverviewPerformanceTest`. Eine Vorlage hat 10/100/501 Prefill-Felder und 10/100/501 historische Sessions, dazu eine neue leere Session. Feld 0 hat in jeder historischen Session einen Record; die anderen Felder nur in der letzten. Insgesamt 19/199/1001 Records. Die Daten haben feste IDs/Werte/Zeitstempel. Die Prefill-Messung umfasst `initialValues()` einschließlich eigener Records, nicht View-Aufbau/Session-Rendering.

Je Fall ein Warm-up und drei Samples. Zeit: `System.nanoTime()`; Allokation: JVM-`ThreadMXBean` des Testthreads (Reflection, weil Androids Compile-Classpath diese JVM-API nicht enthält). Die Allokationszahlen sind **kumulativ**, keine Peak-/Retained-Heap-/Native-CursorWindow-/Gerätespeichermessung. Kein Latenz-/Speicherschwellwert im CI. JDK 26, lokaler Container. JSON-UTF-8-Größen sind vor/nach identisch.

Isoliertes Vorher-/Nachher-Messpaar:

| Felder / Sessions inkl. neuer Session | Fall | Cursor-Abfragen vorher → nachher | Median ms vorher → nachher | JVM-Allokationsbytes vorher → nachher | JSON UTF-8 Bytes |
|---|---|---|---|---|---|
| 10 / 11 | Prefill | 11 → **2** | 8,14 → 1,91 | 83160 → 23776 | – |
| 10 / 11 | Vollbackup | 14 → **4** | 9,23 → 6,45 | 176288 → 103984 | 7356 |
| 10 / 11 | Sessions | 12 → **2** | 9,01 → 2,04 | 136976 → 64672 | 4316 |
| 10 / 11 | Tracker | 2 → **2** | 2,71 → 1,61 | 41440 → 41440 | 3121 |
| 100 / 101 | Prefill | 101 → **2** | 55,35 → 3,97 | 751848 → 123480 | – |
| 100 / 101 | Vollbackup | 104 → **4** | 31,80 → 11,39 | 1428792 → 709112 | 72543 |
| 100 / 101 | Sessions | 102 → **2** | 25,45 → 4,43 | 1236240 → 553344 | 43132 |
| 100 / 101 | Tracker | 2 → **2** | 3,01 → 2,59 | 228896 → 223232 | 29492 |
| 501 / 502 | Prefill | 502 → **3** | 160,92 → 7,73 | 3285056 → 437520 | – |
| 501 / 502 | Vollbackup | 505 → **5** | 38,23 → 15,49 | 6951464 → 3664984 | 366476 |
| 501 / 502 | Sessions | 503 → **3** | 32,83 → 11,91 | 5621672 → 2376720 | 217968 |
| 501 / 502 | Tracker | 2 → **2** | 5,55 → 6,33 | 1314920 → 1268712 | 148589 |

Zahlen schwanken durch JIT/Testinstrumentierung; beispielsweise ist Tracker-Export im größten Messpaar nicht schneller. Query-Budgets und Semantik, nicht Zeiten, sind die Regression-Assertions.

## Minimale Änderungen

- Prefill liest nur aktivierte Felder ohne eigenen Session-Record in 500-ID-Batches (plus ein Tracker-Bind). `GROUP BY fieldId` mit genau einem `MAX(updatedAt)` verwendet SQLite-Bare-Column-Semantik: `valuesJson` stammt aus einer Zeile mit dem maximalen Änderungszeitpunkt. Kein Window-Function-/neue-API-Bedarf. Gleiche Zeitstempel haben wie bisher keine garantierte Tie-Reihenfolge.
- Neuester Record ohne Schlüssel fällt auf den Default zurück, nicht auf einen älteren Record. Explizites Null bleibt Null. Vorhandene Session-Records, auch `{}`/Null, unterdrücken Prefill und Default. Nicht angeforderte/andere Tracker-Felder werden nicht geparst. Tests auf API 23/34 prüfen 501 Felder, Ownership und diese Fälle ohne Writes.
- Export verwendet die vorhandenen Session-Record-Batches, jeweils höchstens 500 Sessions. Nur die aktuelle Batch-Map bleibt zusätzlich zum JSON-Snapshot im Speicher. Feld-/Wertzuordnung, Nulls, Reihenfolge und Zeitstempel bleiben erhalten. Die gesamte JSON-Erzeugung bleibt in derselben Transaktion, bevor der Worker die Zieldatei öffnet/schreibt. Ein nativer Worker-Test exportiert 501 Sessions und benennt während blockierter Dateischreibung ein Feld über den UI-Helper um: die Datei behält den vollständigen alten Snapshot.
- Kein dauerhafter Cache, zusätzlicher Index, Schemawechsel oder neue Dependency. Für einen Vollbackup gilt bei vorhandenen Trackern `3 + ceil(Sessions / 500)`, Session-only `1 + ceil(Sessions / 500)`; leere Sessionlisten benötigen keine Record-Query. Prefill: eine eigene Record-Query plus `ceil(fehlende aktivierte Felder / 500)`.
- Export hält weiterhin das gesamte JSON und die UTF-8-Ausgabebytes im Speicher. Der Repository-Snapshot kann größer als 16 MiB werden; seit dem neunten Durchgang verweigert der Übertragungsworker dann das Schreiben mit verständlichem Hinweis, **bevor** er den Outputstream öffnet. Import und App-Export haben damit dieselbe inklusive 16-MiB-Dateigrenze. Ein kleinerer Übertragungsumfang kann helfen, ist aber keine Aufteilung einer zu großen Session-Historie. Kein Streaming-/Dateiformatumbau; reale Peak-/Gerätemessungen bleiben offen.

## Bestätigte CursorWindow-Grenze und Schreibschutz

Vor dem Fix ließ sich ein String aus 800000 Emojis (3,2 MiB UTF-8, noch unter dem Import-Dateilimit) per `saveRecords()` speichern; `records()` und Vollbackup scheiterten danach mit `SQLiteBlobTooBigException`. Native Robolectric auf API 23/34 reproduziert dies. Das ist kein API-23-Gerätebeleg oder garantierter Grenzwert aller OEMs.

Neue/geänderte Tracker-, Feld- und Record-Zeilen erlauben insgesamt höchstens **1 MiB UTF-8-Textdaten pro SQLite-Zeile**. Die gemeinsame Prüfung zählt alle gespeicherten Textspalten zusammen: z. B. Trackername + Beschreibung, Feldschlüssel + Label + Typ + Default oder Record-Schlüssel + tatsächlich serialisiertes JSON. JSON-Escapes und Emoji-Bytes zählen mit. Numerische Spalten/SQLite-Metadaten haben damit Reserve unter einem typischen 2-MiB-CursorWindow. Die Grenze ist eine konservative App-Regel, kein an jedes Gerät angepasstes CursorWindow-Limit.

Die Prüfung sitzt vor Inserts/Updates bei Session-Saves, Tracker-Neuanlage/-Update/-Duplikation, Record-Key-Migration, Backup/Legacy-/Session-only-Import und den kleinen Seed/Anlegehelfern. Überschreitung meldet de/en/es einen Speicher-/Importfehler; die gesamte laufende Transaktion rollt zurück. Session-Eingaben bleiben im Formular für Korrektur/Retry, Back bleibt bei Savefehler blockiert. Keine InputFilter-Kürzung, automatische Löschung oder Schema-Migration. Bestehende übergroße Altzeilen bleiben unverändert und werden nicht automatisch repariert. Die DB-Lesehelfer können weiterhin scheitern; seit dem neunten Durchgang fangen Home und Tracker-Auswahl/Editor/Session diesen spezifischen `SQLiteBlobTooBigException`-Fall ab. Eine gemeinsame de/en/es-Fehlerkarte bietet Retry; Home-Menü/Tabs bzw. Flow-Zurück bleiben verfügbar. Fehlgeschlagene Flow-Ziele werden für Recreation erhalten, ohne aktive Eingabe-/Save-/Timer-Callbacks. Der Worker meldet denselben verständlichen Hinweis ohne Output-Schreibung. Andere Fehler werden nicht pauschal versteckt. Datenrettung großer Altwerte ist damit noch nicht implementiert.

`LargeTextPersistenceTest` prüft auf API 23/34 exakte Grenze/+1 Byte, Emoji/UTF-8 und JSON-Escaping, kombinierte Textspalten, Lesen/Export/Import/Reopen erlaubter Werte, Rollback nach früheren Rows/Records und fehlgeschlagener Schlüsselverlängerung, Record-ID/Zeitstempel und erfolgreichen Retry. Ein absichtlich roh angelegter übergroßer Altwert bleibt trotz bestätigtem Lesefehler erhalten. `TrackerFlowUiTest` prüft Autosave-Fehler, ungekürzte Eingabe, blockierten Back und Korrektur/Retry.

## Gesamtbackup über 16 MiB – bestätigter Fall und kleinster Schutz

`LargeBackupTransferTest` erzeugt 20 Sessions mit jeweils 850000 ASCII-Bytes in einem Textrecord, innerhalb der Zeilengrenze. Vollbackup: **17006959 UTF-8-Bytes**. Vor dem Fix schrieb der Worker diese Datei erfolgreich, der eigene `readAll()` lehnte sie danach ab. Nach dem Fix gibt es eine de/en/es-Fehlermeldung und keine Output-Schreibung. Die Transfer-Seite weist bereits vor der Dateiauswahl auf die gemeinsame Dateigrenze hin. SAF kann zuvor ein leeres Dokument angelegt haben; der Worker öffnet/trunkiert bei dieser Ablehnung die Zieldatei nicht.

Ein isolierter JVM-Messlauf vorher → nachher: 442,12 → 488,77 ms; alle 5 ms gesampelte Heap-Zunahme 138348408 → 53898696 Bytes; geschriebene Bytes 17006959 → 0. `Runtime.totalMemory() - freeMemory()` umfasst den gesamten JVM-Heap einschließlich anderer Testaktivität/GC, verpasst kurze Spitzen und misst weder Native-CursorWindow noch Geräte-RSS. Die Fixture und bereits zur Reader-Prüfung erzeugten Bytes liegen beim Start schon im Testheap. Das ist **kein zuverlässiger Peak-Vergleich oder Geschwindigkeits-/Speicherversprechen**; im vollständigen Lauf wurden z. B. 455,89 ms / 95186992 Bytes beobachtet. Kein Timing-/Heap-Schwellwert im CI.

Der Test verkleinert anschließend einen Record so, dass das tatsächlich serialisierte Backup mit Emoji genau **16777216 Bytes (16 MiB)** hat: Worker-Export, begrenzter Reader und Session-Import gelingen. Nach dem abgelehnten Auftrag sind kleinerer Tracker-Export und Import ebenfalls wieder möglich. Große Gesamtbestände werden nicht still gekürzt oder umformatiert; wenn auch ein einzelner Modus über 16 MiB liegt, braucht es künftig eine ausdrücklich gewählte Teilbackup-Funktion oder einen belegten Streaming-/Importlimit-Entwurf. Die jetzige Änderung verhindert überraschend unimportierbare Dateien, schafft aber noch keine vollständige Sicherung solcher Bestände.

`DataReadErrorTest` prüft auf API 23/34 unlesbare Alt-Records/Felddefaults bei Activity-Start, Übersicht/Tab, Auswahl, Editor, Session, Retry/Back und Recreation in de/en/es. Settings/About/Transfer bleiben erreichbar; Export meldet den sicheren Hinweis ohne Output. Raw-Längen/Zeitstempel und ursprüngliche Record-Anzahl bleiben erhalten.

## Kleine/weite Layouts

`LayoutSafetyTest` nutzt native Grafik und SQLite auf API 36, doppelte Systemschrift und größte App-Schrift. Die Pixelmaße werden per `measure/layout` gesetzt, Insets simuliert und die Activity im Test neu erstellt; das ist keine echte OS-Rotation oder Prüfung aller größenabhängigen Ressourcen-Konfigurationen. Beide Overview-Tabs, Settings/Transfer/About, Auswahl, vollständig expandierter Editor und Session werden bei 320×480, 640×360 und 1000×700 px mit/ohne simulierte IME (ein Drittel Höhe) und Systemleisten vermessen. Vorher kollabierte der Overview-Listenviewport bei 320×480/160px IME auf 0; Navigation und der FAB konnten Text abschneiden. Header, Filterkarte/Chips und Listbox liegen jetzt in **einem** ScrollView, sodass Kopfbereiche bei Platzmangel mit wegscrollen. Kein Cache/RecyclerView-Umbau.

Die Navigation wächst mit ihren bis zu zweizeiligen Labels. Der FAB berücksichtigt native FontMetrics und hat 8 dp statt 20 dp unteren Abstand, damit er im geprüften kurzen Inhaltsbereich nicht unter seine Texthöhe gekappt wird. Editor-Feld-Anlegen und Typdropdown verwenden Mindesthöhen/Wrap-Content statt fixer Höhen. Gemeinsame Aktions-/Löschdialoge scrollen einschließlich ihrer Aktionen; der Filterdialog behält seinen separaten Footer.

Tests prüfen positiven Viewport, Footer außerhalb der Insets, ungeclippten Button-/Dropdown-/Navtext, Scrollen zum letzten Inhalt, tatsächlichen Scrollancestor der Dialogaktionen, Filter-Footer bei 400×300 sowie Editor-/Session-Navigation, Werte/Feld-/Record-Identität nach kleiner/weiter API-36-Recreation. Das ist keine OS-Orientierungsfreigabe oder universelle Layoutgarantie für beliebig lange Namen/extreme Schrift/noch kleinere Restflächen. Portrait-Sperre bleibt; echte API-23/35/36-/TalkBack-/IME-/Cutout- und Native-Datepicker-Prüfungen bleiben separat offen.

## Wiederholen

```bash
./gradlew testDebugUnitTest --tests 'com.zaelio.app.DataReadPerformanceTest' --tests 'com.zaelio.app.LargeTextPersistenceTest' --tests 'com.zaelio.app.DataReadErrorTest' --tests 'com.zaelio.app.LargeBackupTransferTest' --tests 'com.zaelio.app.LayoutSafetyTest'
```

`DATA_READ_BENCH` steht im XML-/HTML-Testbericht unter `app/build/`. Gesamte Suite zusätzlich mit `./gradlew testDebugUnitTest`; Debug-Build und Lint gemäß AGENTS. Für reale CursorWindow-/TalkBack-/IME-/Speicherprüfungen siehe [device-smoke.md](device-smoke.md).
