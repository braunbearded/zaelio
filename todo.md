# Repository-Analyse und Verbesserungsvorschläge

## Gesamtbewertung

Die App hat eine **gute, überschaubare Basis**: wenige Abhängigkeiten, lokale Speicherung, weitgehend getrennte Zuständigkeiten und brauchbare Regressionstests. Ein kompletter Architekturwechsel wäre unnötig.

Die wichtigsten Verbesserungen betreffen **Datensicherheit, Android-Kompatibilität und tatsächlich wirksame Einstellungen** – erst danach kosmetisches Refactoring.

Geprüft wurden App-Code, Tests, Ressourcen, Gradle-Konfiguration, Release-Scripts, Workflows und Dokumentation. Während der ursprünglichen Analyse wurden keine Repository-Dateien geändert. **Inzwischen wurden neun priorisierte Durchgänge umgesetzt:** `[x]` bedeutet implementiert und geprüft, `[ ]` bleibt offen. Historische Problembeschreibungen/Fundstellen unten erläutern den Anlass, nicht den aktuellen Zustand behobener Punkte.

### Erster Durchgang – umgesetzt

- Lifecycle-Flush und zentrale Abbruch-/Timerverwaltung für Sessions, einschließlich sichtbarer Speicherfehler und erneutem Speicherversuch.
- Activity-Result-Dateiauswahl mit erhaltenem Übertragungsmodus, Tab und Navigation zu gespeicherten Sessions/Trackern.
- Android-6-Core-Library-Desugaring ohne Erhöhung der Mindestversion.
- Gemeinsame Feldvalidierung sowie Backup-Format-/Versionsprüfung, eindeutige Quell-IDs und korrekte Session → Tracker → Feld-Zuordnung; widersprüchliche bekannte Referenzen rollen den Import zurück.
- Stabile Record-IDs/Erstellungszeiten, einheitliche Anlege-Reihenfolge und monotone Timer mit genau einer Tick-Kette.
- 16-MiB-Importlimit, Klartext-Exporthinweis, ausdrückliche Android-Backup-/Geräteübertragungsregeln, kleine Codebereinigungen und korrigierte Dokumentation.

### Zweiter Durchgang – umgesetzt

- Erhaltendes v8→v9-Upgrade mit `fields.decimals`, JSON-/Duplikations-Roundtrip und Default 1 für alte JSON-Dateien. Nicht unterstützte ältere Schemata werden ohne Reset abgelehnt und als Datenbankfehler angezeigt.
- Gemeinsame Komma/Punkt-Zahlenkonvertierung, sichtbare Fehler bei ungültigen/nicht endlichen Werten und exakte 64-Bit-Plus/Minus-Rechnung mit Überlaufprüfung.
- 700-ms-Tracker-Editor-Debounce, erfolgreicher Exit-/Lifecycle-Flush und stabile frisch angelegte Feld-IDs; Speicherfehler schließen den Editor nicht.
- Lifecycle-fester Import-/Export-Worker mit Application-Kontext/eigener DB, festem Auftragsmodus, Mehrfachstart-Sperre, Fortschrittsanzeige, einmaliger Ergebniszustellung und konsistentem Export-Snapshot.
- Gemeinsame WindowInsets für Systemleisten, Cutout und IME auf allen Activity-Screens, getestet mit simulierten Insets auf API 35/36.

### Dritter Durchgang – umgesetzt

- Zentrale `onAccentColor()`-Auswahl nach dem besseren Schwarz/Weiß-Kontrast für gefüllte Buttons, FAB und Auswahl-/Akzent-Chips; themeabhängiger Danger-/Stop-Text. Diese Text-/Füllfarben erreichen in allen acht Akzentfarben und beiden Themes mindestens 4,5:1. Nicht-farbliche Löschhinweise bleiben erhalten.
- Gemeinsame 48/56/64-dp-Mindesthöhen wirken nun auf echte Zahlen-/Timer-Eingaben und deren Buttons. `WRAP_CONTENT` erlaubt Wachstum bei großer Schrift statt Abschneiden. Settings zeigen echte Material-Eingaben mit denselben Größenregeln; Multiline wächst bis 3/6/10 sichtbare Zeilen und bleibt scrollbar.
- Generische Text-/Hint-/Chip-/Appbar-Helfer rendern Daten unverändert; ihre Aufrufer übersetzen UI-Beschriftungen ausdrücklich. Eigene Tracker-/Feldnamen, Beschreibungen und Werte bleiben in de/en/es über Übersicht, Auswahl, Editor, Session und Filter identisch.
- Regressionstests für Palette/Kontrast, Timer-Start/Stop/Reset, sprachunabhängige Nutzerdaten sowie native Grafiktests für Feld-/Vorschaugrößen über alle Feld-/App-Schriftgrößen bei doppelter Systemschrift ergänzt.

### Vierter Durchgang – umgesetzt

- Kontextbezogene Accessibility-Beschreibungen für Öffnen/Menü/FAB, Feld-Expand, Zahlen und Timer in de/en/es; Navigation und Expand-Zustände werden kenntlich gemacht. Eigene Namen bleiben unverändert, Timer-/Expand-Beschreibungen werden live aktualisiert. Tracker-Auswahlpfeile aktivieren nun die Zeile.
- Listenaktionen/Reorder-Handles sind 48 dp breit und mindestens 48 dp hoch, mit wachsender Zeilenhöhe. Checkboxen haben 48-dp-Minima statt fixer 40-dp-Höhen und wachsen bei großer Schrift. Der überlappende Editor-TouchDelegate entfällt zugunsten echter Handle-Flächen; der FAB darf für große Schrift wachsen.
- Gemeinsame native Nach-oben/-unten-Aktionen plus Antipp-/Tastaturmenü am Reorder-Handle. Grenzen und aktuelle Position werden berücksichtigt; Accessibility und Drag nutzen denselben Swap-/Speicherweg, auch im Editor nach Feldlöschung. Gefilterte/anders sortierte Übersichten bleiben ohne Reorder-Controls.
- Beide Gesture-Lint-Warnungen ohne Unterdrückung behoben: normale Taps lösen `performClick()` genau einmal aus, Drag/Cancel/Lösch-Long-Press klicken nicht. Die alte Skip-next-click-Logik ist entfernt, damit der nächste Tap nicht verschluckt wird.
- Ein gemeinsamer read-only PR-Build mit Script-Tests, Android-Tests, Lint und Debug-Build läuft für alle PRs nach `main`, auch Forks. Nur validierte Versionsbranches desselben Repositorys bekommen APK-Artefakt/API-Kommentar; keine doppelten Branch-Builds, Signing-Secrets oder gespeicherten Checkout-Credentials.
- Regressionstests für echte Workflow-Bedingungen/Preview-Shellblock, normale/Fork-/Versions-PRs und ungültige Versionen sowie Accessibility/48-dp-Flächen/ große Schrift/Gestenklicks ergänzt. Beide Workflows mit `actionlint` 1.7.12 samt ShellCheck geprüft; Tool nur unter `/tmp`, keine neue App-Abhängigkeit.

### Fünfter Durchgang – umgesetzt

- Native Material-Komponenten teilen jetzt App-Sprache, Light/Dark- und Akzent-/Surface-/Error-Palette. Die Activity bekommt früh einen passenden Ressourcen-Context; Material-Monatsnamen/Datumsformate erhalten auch die Prozess-Locale. „System“ wird dagegen aus den Application-Geräteressourcen ermittelt, damit eine zuvor gewählte App-Sprache nicht zum falschen System-Fallback wird.
- Sprache/Night-Wechsel erstellen die Activity neu und erhalten Settings-Screen, Übersichtstab und Scrollposition. Akzent-/App-Schriftwechsel behalten den Crossfade und binden native Theme-Attribute neu. Der Datepicker erbt einen gemeinsamen Overlay statt eigener fester Light/Dark-Farben.
- `accentTextColor()` verwendet gemeinsam in Java/XML definierte Light/Dark-Töne für Akzenttext/-Icons auf neutralen/soften Flächen und native Material-Primary-Farben. Für alle acht Akzente werden auf den geprüften Flächen mindestens 4,5:1 erreicht; rohe App-Button-Füllfarben und Schwarz/Weiß-Foregrounds bleiben erhalten.
- Pflichtfelder zeigen außerhalb des einklappbaren Inhalts „Wert fehlt“, „ausgefüllt“ oder bei ungültigen Zahlen „ungültiger Wert“. Leerer/Whitespace-Text, leere Zahlen und Timerstand 0 sind unvollständig; numerische 0 und positive Timerdauern sind gültig. Fehlende Pflichtwerte blockieren weder Autosave, Lifecycle-Flush noch Verlassen. Timerstatus ändert sich nur bei einem Vollständigkeitswechsel, ohne Tick-Saves oder wiederholte Ansagen.
- Alle Sprachressourcen bleiben auch in App Bundles enthalten (`enableSplit = false`), ohne Play-Core-Abhängigkeit oder Downloadbedarf. Die wirksame AGP-Konfiguration wurde mit einem temporären Gradle-Init-Script/Assert verifiziert. Lint 9.3.1 meldet `AppBundleLocaleChanges` trotzdem weiter; beide Groovy-Schreibweisen ändern daran nichts. Dieser zusätzliche Tool-Hinweis bleibt ausdrücklich sichtbar, ohne Suppression/Baseline. APK/F-Droid bleibt der Distributionsweg.
- Native Datepicker-Texte/Monatsnamen, ausgewählte Tages-/Theme-Farben und System-Fallback auf API 23/34, alle Farb-/Surface-Bindings, Settings-Recreation/Scroll und Pflichtfelder/Entwürfe/Timer sind mit Regressionstests geprüft. Keine Schema-, Release-, Commit-, Keystore- oder externe Konfigurationsänderung.

### Sechster Durchgang – umgesetzt

- Release-Vorbereitung startet nur von sauberem `main` ohne staged/unstaged/untracked Änderungen, genau gleich frisch gefetchtem `origin/main`. Tags werden mitgeladen. Zu kleine/zu große Codes und überlange Notizen ändern keine Versionsdateien und erzeugen keinen Branch; nur die konkrete neue Fastlane-Datei wird gestaged.
- Gemeinsamer Versionsparser erkennt genau eine Name-/Code-Definition, positive Android-Int-Codes und historische Groovy-Syntax ohne `=`. Neue Codes müssen über Base/Main, allen bekannten kanonischen Versionstags und dem F-Droid-Stand in Arbeitsbaum **und vertrauenswürdigem Base-Commit** liegen. PR-Preview prüft die exakte PR-Base-SHA, Merge-Release den ersten Parent seines Merge-/Squash-Commits. CLI erfordert ausdrücklich `--base-ref` oder `--metadata-commit`; ein eigener Tag ist nur am identischen HEAD für Retry zulässig.
- Ausführbare Release-Jobs teilen eine repositoryweite Concurrency-Gruppe ohne Abbruch aktiver Releases, auf Job-Ebene (übersprungene Jobs belegen sie nicht). Keine FIFO-Queue: weiterhin nur einen Versions-PR nach dem anderen mergen.
- `--clobber` ist entfernt. Vorhandene APKs werden heruntergeladen und bytegenau verglichen: identisch unverändert behalten, Unterschiede/Abfrage-/Downloadfehler abbrechen. Nur ein fehlendes Asset wird ergänzt. F-Droid-Updates verweigern niedrigere Codes, mehrdeutige Current-Codes und gleiche Codes mit anderen Versionen/Hashes; identische Updates bleiben No-ops.
- Die vier Drawable-Aufrufer nutzen vorhandenes `AppCompatResources.getDrawable()`, ohne neue Dependency oder Tint-Änderung. API-23/34-Regressionen prüfen sichtbare Filter-/Sortier-/Menü-/Navigationsicons und Light/Dark-Tints; alle vier Compat-Lint-Warnungen sind ohne Suppression behoben.
- `docs/device-smoke.md` enthält Vorbereitung, API-23/35/36-Matrix, acht reproduzierbare Accessibility-/Insets-/Locale-/Pflichtfeld-/Lifecycle-Szenarien und Ergebnisvorlage. **Nur vorbereitet, nicht auf Gerät ausgeführt**; `adb devices -l` zeigt weiterhin kein Gerät/Emulator. Screenshots und externer Required-`build`-Status bleiben offen.
- `plan.md` ist mit deutlichem Archiv-Hinweis als nicht bindender historischer Entwurf gekennzeichnet; alter Text bleibt nachvollziehbar erhalten. README, CHANGELOG, AGENTS und F-Droid-Anleitung sind aktualisiert.
- 29 Script-Tests prüfen echte Preview-/Publish-Shellblöcke, temporäre Git-Repositories und gemocktes `gh`, einschließlich frischem/dirty/falschem Main, Codes/Base-/Tag-/Metadatagrenzen, Retry-Konflikten und Fehlern. Keine Publikation/Commits/Pushes im echten Repository; keine App-Versions-/Schema-/Keystore-/externe Signing-Konfigurationsänderung.

### Siebter Durchgang – umgesetzt

- Vor Änderungen N+1-Abfragen mit nativer Robolectric-SQLite reproduzierbar gemessen: bei 100 Trackern / 1000 Sessions 201 Tracker-Lese-, 1202 Session-Render- und 202 Tracker-Render-Abfragen. `OverviewPerformanceTest` nutzt eine Test-Shadow für echte `rawQueryWithFactory`-Aufrufe und diagnostische Warm-up-/Median-Zeiten, ohne Zeit-Schwellen oder Geräteleistungsbehauptung.
- Gemeinsamer Tracker-Leseweg lädt Tracker/Felder in zwei Queries, ohne `readTracker()` pro Zeile. Feld-/Tracker-Metadaten, Reihenfolge und leere Templates bleiben erhalten. Einzel- und Bulk-Lesewege teilen dieselben Cursor-Row-Mapper.
- Session-Vorschauen laden nur gefiltert sichtbare Sessions in 500-ID-Batches (unter API-23-Limit 999), danach keine Query pro Karte. Neue Budgets: bei 10/100 Trackern/Sessions 2/4/3 Queries (Lesen/Session-/Tracker-Render), bei 100/1000 2/5/3. Leere Auswahl braucht keine Record-Query; leere Sessions erhalten leere Maps. Native Query-Plan-Prüfung bestätigt den vorhandenen `UNIQUE(sessionId,fieldId)`-Index; kein neuer Index, Schema bleibt v9.
- `docs/overview-performance.md` dokumentiert Fixture, Vorher-/Nachher-Queries und JVM-Zeiten samt Grenzen: alle Views bleiben im ScrollView, Layout ist weiter teuer; kein Cache-/RecyclerView-Umbau oder Geräte-Speedup behauptet.
- Verwaister Material-Picker nach Activity-Recreation zunächst als Fehler bestätigt, dann zentral in `OverviewFilterUi` behoben: flüchtiger Filter-/Kalenderentwurf wird verworfen, alter Popup/Callback geschlossen, restaurierter Kalender ohne Besitzer entfernt. Angewandte Filter/Sortierung bleiben erhalten; alte Bestätigungen können keinen neu geöffneten Entwurf verändern. Native Lifecycle-API statt neuer Draft-State-Schicht.
- API-23/34-Tests prüfen Von/Bis-Recreation in de/en/es und Light/Dark, beide Tabs, ausgewählten UTC-Tag über lokale DST-Grenze, unveränderte angewandte Optionen und anschließend frischen Picker/Apply. DB-Tests prüfen Bulk-/Einzel-Gleichheit, 501-ID-Chunks/64-Bit-IDs, leere/ausgeblendete Sessions, Nullwerte, Record-IDs/Zeitstempel sowie Snapshots/Vorschauen/Reopen.
- README/CHANGELOG/AGENTS, Smoke-Anleitung und TODO aktualisiert. Reale Gerätechecks/Screenshots weiterhin nicht durchgeführt (`adb devices -l` leer, kein `/dev/kvm`). Keine neue Dependency, App-Version-/Schema-/Release-/Signing-Änderung und keine Commits.
- **F-Droid-Stand-Verifikation auf ausdrücklichen Nutzerwunsch vorerst ausgeschlossen**; keine externe Stand-/Buildserver-/Reproduzierbarkeitsprüfung oder Metadaten-/Hashänderung. Bestehende lokale Release-Guards bleiben unverändert. Punkt 3.4 bleibt ebenfalls zurückgestellt.

### Achter Durchgang – umgesetzt

- Prefill/Export vor Änderungen mit nativer Robolectric-SQLite gemessen: 501 aktivierte Felder und 502 Sessions erzeugten 502 Prefill-, 505 Vollbackup- und 503 Session-only-Queries. Gleiche Fixtures mit Warm-up/Median und kumulativen JVM-Testthread-Allokationen dokumentiert; keine Peak-/Gerätespeicher- oder Latenzbehauptung.
- Prefill fragt nur aktivierte Felder ohne eigenen Record in 500-ID-Batches plus Tracker-Bind ab. SQLite `GROUP BY` mit einzelnem `MAX(updatedAt)` liefert den neuesten Record je Feld ohne neue Window-Function-/API-Abhängigkeit. Null-/Missing-/Default-/Own-Record-Semantik und Tracker-Zuordnung bleiben erhalten; gleiche Zeitstempel haben wie vorher keine garantierte Tie-Reihenfolge. Bei 501 Feldern sinken die Queries auf 3.
- Vollbackup/Session-only-Export verwendet vorhandene 500-Session-Record-Batches und hält zusätzlich zum vollständigen JSON nur die aktuelle Record-Batch. Bei 502 Sessions sinken Queries auf 5/3. Die gesamte JSON-Erzeugung bleibt in derselben Transaktion vor Dateischreibung; Worker-Test mit 501 Sessions und gleichzeitiger UI-Feldumbenennung während blockiertem Output bestätigt unveränderten Snapshot.
- Einen zweiten Fehler zunächst bestätigt: 800000 Emojis (3,2 MiB UTF-8, unter dem Datei-Importlimit) ließen sich speichern, waren danach per CursorWindow nicht mehr lesbar/exportierbar. Native Tests auf API 23/34 reproduzieren `SQLiteBlobTooBigException`; kein realer API-23-Gerätebeleg.
- Gemeinsame Prüfung begrenzt neue/geänderte Tracker-/Feld-/Record-Zeilen auf insgesamt 1 MiB persistierten UTF-8-Text, einschließlich kombinierter Spalten/JSON-Escapes/Record-Schlüssel. Save/Import/Record-Key-Migration werden vor Writes geprüft und rollen bei Überschreitung vollständig zurück; de/en/es-Fehlermeldung, ungekürzte UI-Eingabe und Korrektur/Retry. Keine automatische Kürzung/Löschung oder Änderung übergroßer Altwerte; deren Lesen/Export kann weiter scheitern.
- Exakte Grenze/+1 Byte, Emoji/UTF-8/JSON-Escapes, kombinierte Metadaten, erlaubtes Lesen/Export/Import/Reopen, Rollback nach früheren Writes/Schlüsselverlängerung, Record-ID/Zeitstempel und Save-/Back-/Retry sind geprüft. `docs/data-read-limits.md` enthält Vorher-/Nachher-Queries/Zeit/Allokation sowie die konservative CursorWindow-Regel und verbleibende Grenzen. Kein neuer Cache/Index, Schema-/Version-/Dependency-/Toolchain-/Release-/Signing-/F-Droid-Eingriff und keine Commits.
- README/CHANGELOG/AGENTS, Geräteprüfvorbereitung und TODO aktualisiert. Weiterhin kein Gerät/Emulator (`adb devices -l` leer, kein `/dev/kvm`); keine erfundenen Smoke-Ergebnisse/Screenshots.

### Neunter Durchgang – umgesetzt

- Kleine/weite Layouts vor Änderungen mit nativer Grafik reproduziert: Overview-Viewport bei 320×480/großer Schrift/160px IME auf 0 reduziert, Nav-Label abgeschnitten; im kurzen Querformat zusätzlich FAB-Text wegen verfügbarer Höhe/Bottom-Margin gekappt. Header, Filterkarte/Chips und Listbox scrollen nun gemeinsam. Navigation wächst mit bis zu zwei Labelzeilen; FAB berücksichtigt native FontMetrics und hat 8-dp-Bottom-Abstand. Editor-Anlegebutton/Typdropdown verwenden Wrap-Content/Mindesthöhen; Aktions-/Löschdialoge haben einen echten Scrollancestor, der Filterfooter bleibt separat.
- `LayoutSafetyTest` vermisst beide Übersichten, Settings/Transfer/About, Auswahl, vollständig expandierten Editor und Session auf API 36 bei 320×480, 640×360 und 1000×700 px, größter App-/doppelter Systemschrift, mit/ohne IME/Systemleisten. Positiver Scrollviewport, erreichbarer Footer/letzter Inhalt und ungeschnittene Button-/Dropdown-/Navtexte geprüft. Filterfooter bei 400×300 und Editor-/Session-Werte, Feld-/Record-ID/Erstellungszeit und Navigation nach kleiner/weiter Recreation erhalten. Portrait-Sperre unverändert; kein universeller Layout-/OS-/Gerätebeleg.
- Activity-Startabstürze durch 3-MiB-Alt-Records/Felddefaults auf API 23/34 zunächst bestätigt. Home und Flow-Leseentrypoints behandeln nun genau `SQLiteBlobTooBigException`: gemeinsame de/en/es-Fehlerkarte mit Retry, erhaltene Home-Menü-/Tabnavigation bzw. Flow-Zurück, fehlgeschlagenes Flow-Ziel über Recreation, keine aktiven Form-/Save-/Timer-Callbacks. Worker meldet denselben sicheren Hinweis ohne Output-Schreibung. Tests prüfen Fehler/Retry/Back/Recreation, Settings/About/Transfer sowie erhaltene Raw-Längen/Zeitstempel/Record-Anzahl. Keine automatische Kürzung/Löschung oder Datenrettung.
- Eigenes Vollbackup mit 20 erlaubten 850000-Byte-Textrecords reproduziert: 17006959 UTF-8-Bytes wurden erfolgreich exportiert, vom eigenen 16-MiB-Reader danach abgelehnt. Worker prüft jetzt vor Outputstream-Öffnen/-Schreiben dieselbe inklusive Dateigrenze wie Import; klarer Größen-/Scope-Hinweis vor Dateiauswahl und als de/en/es-Fehler, keine unimportierbare Ausgabe. Eine bereits von SAF angelegte leere Datei kann bleiben. Kleinere Scope-Auswahl nach Fehler funktioniert; keine automatische Aufteilung.
- `LargeBackupTransferTest` reduziert denselben Bestand auf genau 16777216 serialisierte UTF-8-Bytes inklusive Emoji: Export, Reader und Session-Import funktionieren. JVM-Sampling vor/nach dokumentiert: 442,12/488,77 ms und 138348408/53898696 Bytes beobachtete Heap-Zunahme im isolierten Messpaar; Vollsuite z. B. 455,89 ms/95186992 Bytes. **Keine Peak-/Geräte-/Speedup-Garantie**, GC/andere JVM-Aktivität und verpasste kurze Spitzen; vollständiges JSON/Bytes bleiben im Speicher.
- README/CHANGELOG/AGENTS, `docs/data-read-limits.md`, Performance-/Geräteprüfhinweise und TODO aktualisiert. Der alte Overview-Test für eine feststehende Filterkarte wurde auf den bewusst gemeinsamen Scrollbereich angepasst; gleiche Buttonhöhen/Kartenabstände und alle Reorder-/Filter-/Datenregressionen bestehen weiter. 154 Android- und 29 Script-Tests bestanden, Debug-Build/Lint erfolgreich (0 Fehler/4 bestehende Warnungen), `git diff --check` sauber.
- Weiterhin kein Gerät/Emulator (`adb devices -l` leer, kein `/dev/kvm`), keine echten Smoke-Ergebnisse/Screenshots. Kein Cache/RecyclerView-/Streaming-/Formatumbau, keine neue Dependency, Schema-/Version-/Toolchain-/Release-/Signing-/F-Droid-Änderung und keine Commits. Ausnahmen 3.4/9 bleiben ausdrücklich erhalten.

### Zusatzfix 4.1 – umgesetzt

- Wiederkehrende nominale SP-Schriftrollen in `AppUi` gebündelt und in gemeinsamen Widgets sowie Overview/Filter, Editor/Dropdowns, Session und Settings-Chips/-Preview eingesetzt. Bestehende Größen/Stile bleiben unverändert, App-Skalierung genau einmal plus native Android-SP-Skalierung; unterschiedliche Rollen bleiben auch bei gleichem Wert getrennt.
- Native API-23/34-Regression über alle App-Schriftgrößen und normale/doppelte Systemschrift prüft Rollen, tatsächliche Renderer, Session-Controls und Settings-Preview. **156 Android-Tests bestanden**, Debug-Build/Lint erfolgreich (0 Fehler/4 bestehende Warnungen), `git diff --check` sauber. Details und bewusste singuläre Ausnahmen in Abschnitt 4.1; keine anderen offenen Aufgaben umgesetzt.

### Issue #30 – Screenshots aktualisiert (21.12.2026)

- Alle neun bisherigen Dokumentationsbilder mit der laufenden App verglichen und auf API 36 headless/KVM neu aufgenommen; zusätzlich Filterdialog, laufenden Timer und aufgeklapptes Dezimal-Editorfeld ergänzt. Insgesamt zwölf Bilder und zehn bytegleich synchronisierte Fastlane-Kopien. Filterkarte/Trefferzahl/Chip, Pflichtfeldstatus, Settings-Vorschau, Transferhinweise und About-Version sind aktuell. Veröffentlichte Bilder auf den Appbereich (1080 × 1794, ohne Android-Status-/Gestenleiste) pixelgetreu zugeschnitten; App-Fußleisten bleiben erhalten.
- Wiederverwendbare Fake-Daten, alter/neuer Bildbefund, APK-/Image-/Git-Stand, Wiederholung und begrenzter Prüfumfang unter `docs/screenshots/README.md`. Keine App-, Schema-, Release-/Signing- oder F-Droid-Stand-Änderung.
- `testDebugUnitTest --rerun`: **179 bestanden**, 0 Fehler/übersprungen; `assembleDebug` erfolgreich. Im 4-GiB-Container wurde der gleichzeitig laufende Emulator vom OOM-Killer beendet; nach Testende mit 2 GiB Gast-RAM fortgesetzt, Crash-Log leer. Vollständige Geräte-/Accessibility-Matrix bleibt offen.

**Bewusst noch offen:** weitere native Picker-/Extremtext-/Layoutfälle, reale TalkBack-/Tastatur-/Geräte-Smoke-Tests und reale Layout-/Peak-Speichermessungen großer Bestände; Datenrettung übergroßer Altzeilen sowie vollständige Teilbackup-Möglichkeit für Bestände über 16 MiB. Externe GitHub-Branchregeln wurden nicht geändert; der gemeinsame Build-Check muss dort für Merge-Zwang als erforderlich markiert werden. **Punkt 3.4 und F-Droid-Stand-Verifikation (9) sind vorerst auf Nutzerwunsch ausgeklammert**, nicht erledigt. Es wurden keine Releases, Commits, Keystore- oder externen Konfigurationsänderungen vorgenommen.

### Prüfung nach Zusatzfix 4.1 (historisch)

| Prüfung | Ergebnis |
|---|---|
| `./gradlew testDebugUnitTest` | **156 bestanden**, 0 Fehler, 0 übersprungen |
| `./gradlew assembleDebug` | Erfolgreich; `app/build/outputs/apk/debug/zaelio-debug.apk` |
| `./gradlew lintDebug` | **0 Fehler, 4 Warnungen**, keine Baseline/Unterdrückung hinzugefügt |
| `python3 -m unittest discover -s scripts -p 'test_*.py'` | **29 bestanden** im neunten Durchgang; Scripts/Workflows beim Zusatzfix 4.1 unverändert, diesmal nicht erneut ausgeführt |
| `actionlint .github/workflows/tests.yml .github/workflows/release.yml` | Im sechsten Durchgang ohne Beanstandungen (1.7.12 samt ShellCheck); Workflows seither unverändert, diesmal nicht erneut ausgeführt |
| `bash -n scripts/release.sh` / `shellcheck scripts/release.sh` | Im sechsten Durchgang ohne Beanstandungen; Script unverändert, diesmal nicht erneut ausgeführt |
| `git diff --check` | Ohne Beanstandungen |

Verbleibende Lint-Warnungen: neuere Gradle-Version (unter Issue-ID `AndroidGradlePluginVersion`), Portrait-Sperre/Android-16-Orientierung sowie `AppBundleLocaleChanges` trotz verifiziert deaktivierter Sprachsplits (wirksame AGP-Laufzeitproperty `false`; der aktuelle Source-DSL-Detektor erkennt dies nicht). Die beiden Accessibility-Hinweise bei Touch-Gesten und alle vier Drawable-Compat-Hinweise sind behoben. Der Build meldet außerdem bestehende Deprecated-API-/Gradle-Hinweise sowie einen Conscrypt-Native-Access-Hinweis unter dem lokalen JDK 26. Native Material-/Recreation-Tests protokollieren zusätzlich Robolectric-Resource-ID-0-Warnungen ohne Testfehler; keine Unterdrückung, reale Gerätebeurteilung bleibt offen. Keine Unit-Tests wurden übersprungen; `preDebugAndroidTestBuild SKIPPED` bedeutet hier keinen ausgeführten Gerätetest. Der vollständige aktuelle Aufruf `./gradlew testDebugUnitTest lintDebug assembleDebug` einschließlich Zusatzfix 4.1 schloss in 2 min 30 s erfolgreich ab, mit 156 Tests ohne Fehler/übersprungene Tests. Im neunten Durchgang waren Problemtests vor den Fixes bewusst fehlgeschlagen und der alte Header-/Filter-Scrolltest anschließend an das bewusst geänderte Verhalten angepasst worden; das sind keine aktuellen Fehler. WindowInsets wurden automatisiert auf API 35/36 mit simulierten Systemleisten, Cutout, IME und Gesten-/Drei-Tasten-Wechseln geprüft. Android-6- und Android-15/16-Geräte-Smoke-Tests wurden nicht ausgeführt (kein angeschlossenes Gerät/kein laufender Emulator, kein `/dev/kvm`).

### Historische Prüfergebnisse der Analyse

| Prüfung | Ergebnis |
|---|---|
| Android-Tests, erneut ausgeführt | **72 bestanden**, keine übersprungen |
| Release-/Preview-Script-Tests | **12 bestanden** |
| Debug-APK | Erfolgreich gebaut |
| ShellCheck und Shell-Syntax | Ohne Beanstandungen |
| Android Lint | **12 Fehler, 11 Warnungen** |
| Zusätzliche isolierte Prüfungen | **Sieben Problemfälle bestätigt** |

Die zusätzlichen Prüfungen lagen ausschließlich unter `/tmp`. Ein Kontrolltest bestätigte außerdem: SQLite-Schreibfehler rollen die Session-Transaktion korrekt zurück. Diese Ergebnisse beschreiben den zum Analysezeitpunkt geprüften Stand, nicht die spätere Umsetzung dieser Aufgaben.

---

## 1. Hohe Priorität: Stabilität und Datenintegrität

### 1.1 Ungespeicherte Session-Eingaben gehen bei Activity-Zerstörung verloren

**Fundstellen:** `app/src/main/java/com/zaelio/app/MainActivity.java:90`, `app/src/main/java/com/zaelio/app/TrackerFlowUi.java:284`

Session-Eingaben werden nach 700 ms gespeichert. Beim normalen Zurückgehen wird gespeichert; `onDestroy()` entfernt dagegen alle Handler-Callbacks **ohne vorherigen Flush**.

**Bestätigt:** Activity vor Ablauf des Debounce zerstören → Eingabe fehlt anschließend in der Datenbank.

- [x] Session-Speicherung ausdrücklich an den Lifecycle anbinden.
- [x] Änderungen spätestens beim Hintergrundwechsel sichern, nicht erst bei `onDestroy()`.
- [x] Ausstehende Saves und Timer-Callbacks zentral für die aktive Session verwalten.
- [x] Beim Löschen einer Session deren ausstehende Speicherung abbrechen.

**Umsetzung:** `onPause()` und `onDestroy()` flushen vor der Bereinigung. Bereits gespeicherte, unveränderte Felder werden nicht neu geschrieben. Save-Fehler bleiben sichtbar/erneut versuchbar; normales Zurückgehen verlässt die Session erst nach erfolgreichem Flush.

### 1.2 Import-/Export-Modus geht nach Activity-Neustart verloren

**Fundstellen:** `app/src/main/java/com/zaelio/app/MainActivity.java:48`, `app/src/main/java/com/zaelio/app/MainActivity.java:214–251`

`transferMode` lebt nur im Arbeitsspeicher. Während der Android-Dateiauswahl kann die Activity neu erstellt werden.

**Bestätigt:** Modus „Nur Sessions“ wird nach Recreation wieder zu „Vollständiges Backup“.

Dadurch kann das zurückkehrende Ergebnis mit dem **falschen Import-/Export-Verhalten** verarbeitet werden.

- [x] Modus und Navigationszustand speichern/wiederherstellen.
- [x] Dateiauswahl auf die vorhandene AndroidX Activity-Result-API umstellen. Die neue API allein ersetzt dabei nicht die Zustandssicherung.

**Umsetzung:** Bundle-Zustand plus `OpenDocument`/`CreateDocument`; echte Import-/Export-Ergebnisse nach Recreation und Abbruch sind getestet. Noch namenlose neue Editor-Felder werden nicht als Entwürfe persistiert.

### 1.3 Android-6-Kompatibilität ist nicht abgesichert

**Fundstellen:** `app/build.gradle:25`, unter anderem `app/src/main/java/com/zaelio/app/DeleteGestureHelper.java:68`, `app/src/main/java/com/zaelio/app/TrackerFlowUi.java:77`

Die App unterstützt API 23, verwendet aber `java.util.function`-APIs ab API 24 ohne konfigurierte Core-Library-Desugaring-Unterstützung.

**Lint meldet hierzu 12 Fehler.**

- [x] Core-Library-Desugaring aktivieren oder die Mindestversion bewusst erhöhen. Fehler nicht lediglich unterdrücken.

**Umsetzung:** `desugar_jdk_libs:2.1.5`, Java-Quell-/Zielversion 17, weiterhin API 23. Die zwölf bisherigen Lint-Fehler sind beseitigt; ein echter API-23-Gerätetest bleibt offen.

Wichtig: Robolectric läuft auf der JVM. Deshalb können API-23-Tests trotz solcher Android-Laufzeitprobleme erfolgreich sein.

### 1.4 Backup-Import erlaubt falsche Feldzuordnungen

**Fundstellen:** `app/src/main/java/com/zaelio/app/BackupJsonRepository.java:94–184`, `app/src/main/java/com/zaelio/app/TrackingDatabase.java:31–32`

Der Import prüft, ob eine Feld-ID existiert, aber nicht ausreichend, ob das Feld **zum Tracker der Session gehört**.

**Bestätigt:** Eine Session von Tracker A kann einen Record für ein Feld von Tracker B erhalten. Die aktuellen Foreign Keys verhindern das nicht.

- [x] Beim Import die vollständige Beziehung Session → Tracker → Feld prüfen.
- [x] Doppelte Quell-IDs ablehnen, statt Zuordnungstabellen still zu überschreiben.
- [x] Vorhandene Vorgabe beibehalten: unbekannte Referenzen überspringen; widersprüchliche bekannte Referenzen hingegen kontrolliert behandeln.

**Umsetzung:** Vollständiger und Session-only-Import prüfen Feldbesitz und Wertschlüssel. Doppelte Tracker-/Feld-/Session-Quell-IDs sowie bekannte Fremdfelder brechen atomar ab; unbekannte Referenzen werden weiterhin übersprungen.

### 1.5 JSON-Import validiert das Format nicht ausreichend

**Fundstellen:** `app/src/main/java/com/zaelio/app/BackupJsonRepository.java:94`, `app/src/main/java/com/zaelio/app/JsonUtil.java:74`

**Bestätigt:** Ein Backup mit fremdem `type`, `version: 999` und doppelten Feldschlüsseln wird akzeptiert.

Weitere fehlende Prüfungen betreffen beispielsweise Feldtypen, Zahlenwerte und Standardwerte.

- [x] Eine kleine gemeinsame Validierung für Editor und Import einführen:
  - unterstütztes Format und Version;
  - eindeutige, nicht leere Feldschlüssel;
  - erlaubte Feldtypen;
  - gültige und endliche Zahlen;
  - konsistente Referenzen.

Alte einzelne Tracker-JSONs werden weiterhin unterstützt – ausdrücklich anhand von `name` und `fields` ohne Backup-Header, nicht als beliebiger Fallback. Backups erfordern `zaelio-backup`, ganzzahlige Version 1 und Tracker-/Session-Arrays. `JsonUtil` validiert gemeinsame Felddefinitionen, endliche Zahlen/Standardwerte, Flags und ganzzahlige Metadaten; Backup-Records müssen zum bekannten Feld passen.

### 1.6 Schema-Upgrades löschen sämtliche Nutzerdaten

**Fundstelle:** `app/src/main/java/com/zaelio/app/TrackingDatabase.java:37`

`onUpgrade()` löscht alle Tabellen und legt Beispieldaten neu an. Das ist dokumentiert, bleibt für eine veröffentlichte Tracking-App aber ein erhebliches Risiko.

- [x] Vor der nächsten Schema-Erhöhung erhaltende Migrationen einführen und testen.

**Umsetzung:** Schema v9 ergänzt `decimals` in v8 per `ALTER TABLE`; keine Tabellen werden gelöscht oder neu geseedet. Historisches v8-Schema mit eigenen Daten unter `database-fixtures/v8.sql` prüft IDs, Werte/null, Zeitstempel, Feld-/Übersichtsreihenfolge, Sequenzen und Reopen. Andere Upgrade-Pfade (insbesondere <v8) werden ohne Daten-/Versionsänderung abgelehnt; die Activity zeigt statt eines Absturzes einen Datenbankfehler. Zusätzliche ältere Migrationen sind nicht implementiert.

**Besonders wichtig:** Die unten vorgeschlagene Speicherung von Nachkommastellen darf nicht durch eine einfache Versionserhöhung einen vollständigen Datenverlust auslösen.

---

## 2. Konkrete Funktions- und Speicherprobleme

### 2.1 Nachkommastellen werden nicht gespeichert

**Fundstellen:** `app/src/main/java/com/zaelio/app/TrackerFlowUi.java:735`, `app/src/main/java/com/zaelio/app/JsonUtil.java:60–90`, `app/src/main/java/com/zaelio/app/Models.java:25`

Der Editor schreibt `decimals`, Datenbank, Leseweg und Export berücksichtigen es nicht. Nach erneutem Laden bleibt es bei `1`. **Bestätigt.**

- [x] Einstellung vollständig persistieren, exportieren/importieren und mit einem Roundtrip testen. Zuerst die erhaltende Migration aus Punkt 1.6 sicherstellen.

**Umsetzung:** Schema v9, DB-Leseweg, Editor, Duplikation und beide Import-/Exportformate erhalten 0–10 Nachkommastellen. Roundtrips für 0/3/10 inklusive DB-Neuöffnung sind getestet; alte JSONs ohne `decimals` verwenden 1.

### 2.2 Record-ID und Erstellungszeit ändern sich bei jeder Speicherung

**Fundstelle:** `app/src/main/java/com/zaelio/app/TrackingDatabase.java:276–285`

`CONFLICT_REPLACE` ersetzt den Datensatz. **Bestätigt.**

- [x] Bestehende Records aktualisieren; ID und `createdAt` erhalten. Nur `updatedAt` ändern.

**Umsetzung:** Update statt `CONFLICT_REPLACE`, `insertOrThrow()` nur bei fehlender Zeile. Identität, Erstellungszeit und Rollback bei späterem Schreibfehler sind getestet.

### 2.3 Neue Tracker erscheinen nicht zuverlässig oben

**Fundstellen:** `app/src/main/java/com/zaelio/app/TrackerJsonRepository.java:53`, `app/src/main/java/com/zaelio/app/TrackingDatabase.java:55–63`

Editor/Import setzen `overviewOrder` nicht wie der vorhandene Anlegehelfer. **Bestätigt.**

- [x] Dieselbe Reihenfolgelogik für alle Anlegewege verwenden.

**Umsetzung:** Editor, Duplikation und Backup-Import verwenden `nextOverviewOrder()`; auch importierte Sessions stehen vor bestehenden Einträgen. Filter/Sortierung bleiben view-only.

### 2.4 „Pflichtfeld“ wird gespeichert, aber nicht ausgewertet

**Fundstellen:** `app/src/main/java/com/zaelio/app/TrackerFlowUi.java:467`, `app/src/main/java/com/zaelio/app/Models.java:24`

- [x] Bedeutung definieren und sichtbar validieren – oder Option entfernen. Nicht das Speichern unfertiger Entwürfe blockieren.

**Umsetzung:** Die Option bleibt ein Vollständigkeitshinweis, kein Abschluss-/Save-Zwang. `FieldInputUi` zeigt den Pflichtfeldstatus außerhalb des eingeklappten Inhalts in de/en/es. Leerer/Whitespace-Text und leere numerische Eingaben fehlen; numerische 0 ist ausgefüllt. Timerstand 0 fehlt, positive gemessene Dauer ist ausgefüllt. Ungültige Zahlen behalten den Feldfehler und einen ungültig-Status; sie dürfen weiterhin keine gespeicherten Werte überschreiben. Fehlende Pflichtwerte werden normal als Entwurf gespeichert und erlauben Back/Lifecycle-Flush. Live-Region-Text wird bei Timer-Ticks nur bei einem Statuswechsel geändert; keine zusätzliche Dirty-Markierung/DB-Schreibung. Tests prüfen alle Typen/Sprachen, eingeklappte Sichtbarkeit, leere/0/ungültige Werte, Exit, Record-Identität und genau eine Timer-Vollständigkeitsansage ohne Tick-Saves. Keine neue Session-Abschluss-/Read-only-Semantik.

### 2.5 Dezimalkomma wird nicht korrekt verarbeitet

**Fundstellen:** `app/src/main/java/com/zaelio/app/FormatUtil.java:25`, `app/src/main/java/com/zaelio/app/TrackerFlowUi.java:341`, `app/src/main/java/com/zaelio/app/FieldInputUi.java:153`

`Double.parseDouble()` versteht `2,5` nicht; Plus/Minus kann dann mit dem Fallback `0` weiterrechnen.

- [x] Einheitliche, klar definierte Zahlenkonvertierung einführen; ungültige Eingaben am Feld anzeigen statt still umdeuten.

**Umsetzung:** `FormatUtil` akzeptiert Komma oder Punkt als Dezimaltrennzeichen (keine Gruppierung), liefert für numerische Leerwerte `null` und lehnt kaputte/nicht endliche Zahlen ab. Session-Felder zeigen Fehler; Autosave/Exit überschreiben bei ungültiger Eingabe keine gespeicherten Werte. Plus/Minus erhält int64-Präzision und lehnt Überläufe ab.

### 2.6 Timer verwenden die verstellbare Systemzeit

**Fundstellen:** `app/src/main/java/com/zaelio/app/FieldInputUi.java:124, 209`

- [x] Laufzeiten mit `SystemClock.elapsedRealtime()` messen.
- [x] Tick-Callbacks beim Stoppen entfernen; schnelles Stop/Start kann sonst zusätzliche Tick-Ketten entstehen lassen.

**Umsetzung:** Genau ein entfernbarer Callback je Timer; Stop sichert den aktuellen Stand zwischen zwei Ticks. Reset, Session-Löschen, Exit und Zerstörung entfernen Tick-Ketten und Display-Referenzen.

### 2.7 Verlassen des Tracker-Editors berücksichtigt Speicherfehler nicht ausreichend

**Fundstellen:** `app/src/main/java/com/zaelio/app/TrackerFlowUi.java:218–236, 256–263`

Im Tracker-Editor kann ein Speicherfehler angezeigt werden, anschließend erlaubt `editorBack` aber das Verlassen nach bloßer JSON-Validierung.

- [x] Den erfolgreichen Speicherzustand ausdrücklich berücksichtigen.

**Umsetzung:** Dirty-Zustand bleibt bei Fehler erhalten; Back verlässt den Editor erst nach erfolgreichem Save. Pause, Zerstörung und Zustandssicherung flushen ausstehende Editor-Änderungen und übernehmen persistierte IDs. Fehler/Retry und unveränderte Werte sind getestet.

---

## 3. Security und Datenschutz

Die Angriffsfläche ist erfreulich klein: keine Internet-Berechtigung, keine WebViews, keine Accounts und keine Google-Dienste. Aus dem Review ergibt sich **kein Grund, pauschal zusätzliche Security-Frameworks einzubauen**.

### 3.1 Import begrenzen und vom UI-Thread nehmen

**Fundstelle:** `app/src/main/java/com/zaelio/app/MainActivity.java:231–269`

Eine Datei wird unbegrenzt in den Speicher gelesen. Lesen, Parsen und Datenbankimport laufen auf dem Hauptthread.

Eine große oder problematische Datei kann Speicherprobleme beziehungsweise eine nicht reagierende App verursachen.

- [x] Größenlimit und verständliche Fehlermeldung ergänzen: maximal 16 MiB, einschließlich Test für exakt die Grenze und Überschreitung.
- [x] Lesen, Parsen und Datenbankimport vom UI-Thread nehmen. Stream-Ressourcen werden bereits korrekt geschlossen.
- [x] Einzelne zu große SQLite-Textzeilen reproduzieren und neue Writes davor schützen: insgesamt höchstens 1 MiB persistierter UTF-8-Text pro Tracker/Feld/Record, mit JSON-Escapes; gemeinsame Prüfung, atomarer Rollback und ungekürzte UI-Eingabe/Retry. Native API-23/34-Tests, kein Gerätebeleg; Details in `docs/data-read-limits.md`.
- [x] Bereits übergroße Altzeilen ohne automatische Kürzung/Löschung sicher behandeln: Home/Flow fangen den bestätigten CursorWindow-Lesefehler ab, Retry/Back/Navigation bleiben verfügbar; Worker meldet sicheren Exportfehler. Raw-Daten unverändert, native API-23/34-Tests in de/en/es.
- [ ] Datenrettung/gesonderte Sicherung für bereits übergroße Altzeilen vorbereiten; Fehleransicht repariert keine Daten.
- [x] Gesamtbackup über 16 MiB reproduzieren und Worker-Output davor schützen; tatsächlich serialisierte UTF-8-Grenze inklusive genau 16 MiB/Emoji/Import/Retry geprüft. JVM-Heap-Sampling dokumentiert, keine zuverlässige Peak-/Gerätemessung.
- [ ] Vollständige Sicherung zu großer Gesamtbestände durch ausdrücklich gewählte Teilbackups ermöglichen; kleinerer Modus kann helfen, teilt aber eine zu große Session-Historie nicht auf.

**Umsetzung:** `DataTransferViewModel` verarbeitet Import **und Export** auf einem einzigen Worker mit Application-Kontext und eigener DB. Auftragsmodus bleibt fest; Dateiauswahl/Worker erlauben keinen Doppelstart. Ergebnisse überleben Activity-Neuerstellung und schließen zwischenzeitlich geöffnete Formulare nicht. Aktive Transaktionen/Dateischreibungen dürfen nach endgültigem Activity-Ende ohne UI-Referenzen abschließen; Prozessabbruch ist kein dauerhaft gespeicherter Auftrag. Exportfehler können eine unvollständige Zieldatei hinterlassen. Blockierter Stream, UI-Heartbeat, Recreation, Zerstörung, Fehler und Retry sind getestet.

### 3.2 Backup-Regeln ausdrücklich konfigurieren

**Fundstelle:** `app/src/main/AndroidManifest.xml:3`

`allowBackup="false"` ist vorhanden; Lint weist auf fehlende `dataExtractionRules` hin.

- [x] Für Android 12+ Cloud-Backup und Geräteübertragung ausdrücklich regeln.
- [x] Dokumentieren, welche Daten das Gerät verlassen dürfen.

**Umsetzung:** `allowBackup="false"`, `fullBackupContent="false"` und vollständige Ausschlüsse in `res/xml/data_extraction_rules.xml`. Vorgesehene Datenübertragung bleibt ausschließlich der manuell gestartete JSON-Export.

### 3.3 Klartext-Exporte transparent machen

JSON-Backups enthalten Nutzerdaten unverschlüsselt.

- [x] Im Exportbereich kurz darauf hinweisen (Deutsch/Englisch/Spanisch).

Passwortverschlüsselte Backups wären eine optionale Funktion bei tatsächlichem Bedarf – keine Voraussetzung für eine sichere Offline-App.

### 3.4 Release-Key außerhalb des Projektordners aufbewahren — vorerst ausgeklammert

**Status: auf ausdrücklichen Nutzerwunsch zurückgestellt.** Diesen Punkt vorerst nicht umsetzen und nicht in die nächsten Fixes aufnehmen. Keystore-Speicherort/-Dateirechte sowie externe Signing-Secrets/Environment-Regeln bleiben unverändert. Die Empfehlung bleibt als offenes Risiko dokumentiert; die Zurückstellung ist kein Sicherheitsnachweis und hebt das Verbot, Secrets zu committen, nicht auf.

Ein lokaler Release-Keystore liegt im Workspace. Er ist ignoriert und in der verfügbaren Git-Historie nicht als Datei enthalten.

- [ ] Separaten geschützten Speicherort, restriktive Dateirechte und eine sichere Sicherung verwenden.
- [ ] GitHub-Environment-Regeln und tatsächliche Secret-Konfiguration separat überprüfen; diese konnten lokal nicht verifiziert werden.

---

## 4. Einheitliche Schriftgrößen, Farben und Abstände

### 4.1 Schrift-Skalierung ist bereits weitgehend einheitlich

`AppUi.sp()` und `ThemeStore.fontScale()` werden im eigenen UI konsequent verwendet. Das muss nicht neu erfunden werden.

Wiederkehrende **semantische Größen**:

- `16` für Titel und Editor-Eingaben;
- `14` für Body, Buttons, Chips und Checkboxen;
- `18` für Session-Eingaben;
- `20`, `22`, `24` für verschiedene Überschriften.

- [x] Wenige Rollen wie `textBodySp()`, `textInputSp()`, `textTitleSp()` und `textScreenTitleSp()` in `AppUi` bündeln.

**Umsetzung:** Nominale, noch unskalierte SP-Rollen in `AppUi`: Body/Buttons/Chips/Editor-Checkboxen 14, Titel und Editor-Eingaben jeweils 16, Session-Eingaben und Section-Titel jeweils 18, Screen-/Dialogtitel 20, Filtertitel 22, Overview-Titel und Aktionsglyphen jeweils 24. Unterschiedliche semantische Rollen bleiben getrennt, auch bei gleichem Wert. Home/Filter, Editor/Dropdown-Zeilen, Session-Text/Zahlen/Timer und Settings-Chips/-Preview verwenden diese gemeinsamen Werte. `text()`/`tv()` skalieren intern mit `sp()`; direkte `setTextSize()`-Aufrufer verwenden `ui.sp(ui.text…Sp())` genau einmal. Keine Änderung vorhandener Größen, Farben, Gewichte, Nutzertexte oder Android-System-SP-Skalierung. Bewusste singuläre Ausnahmen bleiben erhalten: Meta 13, Nav 11, Feldzähler 12, About-Label 15 und FAB 26; Filter-Checkboxen/-Radios behalten 16 statt Editor-Checkbox-14. Native Grafiktests auf API 23/34 prüfen nominale Rollen, echte Renderer/Session-Controls/Settings-Preview über alle App-Schriftgrößen und Systemschrift 1×/2×, ohne Doppel-Skalierung.

Unterschiedliche Rollen dürfen unterschiedliche Größen haben; nicht jede Schrift auf denselben Wert setzen.

### 4.2 Feldgrößen sind doppelt definiert und wirken uneinheitlich

**Fundstellen:** `app/src/main/java/com/zaelio/app/FieldInputUi.java:232`, `app/src/main/java/com/zaelio/app/ui/SettingsUi.java:137`, `app/src/main/java/com/zaelio/app/ui/AppUi.java:380`

Die Werte `48/56/64` stehen sowohl in Vorschau als auch Session-UI. Die tatsächlichen einzeiligen Eingabefelder bleiben über `outlinedInput()` jedoch bei `rowHeight()`; geändert werden insbesondere die Buttonhöhen.

- [x] Eine gemeinsame Feldhöhenberechnung verwenden und festlegen, welche Controls die Einstellung beeinflusst.

**Umsetzung:** `AppUi.sessionFieldHeight()` liefert Mindesthöhen von 48/56/64 dp für Session-Zahlen-/Timer-Eingaben und deren Plus/Minus-/Start/Stop-/Reset-Buttons. Gemeinsame Outlined-Inputs verwenden `WRAP_CONTENT` statt fixer Höhe; große Schrift darf mehr Platz beanspruchen. Settings verwenden echte Outlined-Eingaben statt abweichender Textboxen. Session-Text bleibt wachsend/scrollbar mit 3/6/10 sichtbaren Zeilen; Editor-Größen bleiben unabhängig. Native Grafiktests prüfen alle Feld-/App-Schriftgrößen mit doppelter Systemschrift, echte Höhen/Vorschaugleichheit und nicht abgeschnittenen Text.

### 4.3 Kontrast braucht themeabhängige Farben

Berechnete Beispiele:

- Weiß auf Orange: **3,56:1**.
- Danger-Text auf dunklem Danger-Hintergrund: **2,27:1**.

Für normalen kleinen Text ist das zu wenig.

- [x] Zentral `onAccentColor()` und eine helle/dunkle `dangerTextColor()` definieren. Nicht überall Weiß beziehungsweise dasselbe dunkle Rot verwenden.

**Umsetzung:** Bereits vorhandenes AndroidX `ColorUtils` wählt den besseren Schwarz/Weiß-Kontrast auf Akzentfüllungen. Primärbuttons, FAB, ausgewählte Zeitraum-/Akzent-Chips und Timer-Start teilen diese Farbe; Danger-Buttons und Timer-Stop verwenden themeabhängigen Danger-Text, auch nach Stop/Reset. Automatisiert geprüft: mindestens 4,5:1 auf diesen Füllungen über alle acht Akzente/Light/Dark sowie tatsächliche Control-Farben. Keine neue Abhängigkeit; Löschfeedback mit Strikethrough/Scale/Alpha bleibt erhalten. Dies ist keine pauschale Kontrastzertifizierung aller übrigen App-/nativen Material-Flächen.

### 4.4 Material-Komponenten folgen nicht vollständig dem gewählten App-Theme

**Fundstellen:** `app/src/main/res/values/styles.xml`, `app/src/main/java/com/zaelio/app/theme/ThemeStore.java`, `app/src/main/java/com/zaelio/app/OverviewFilterUi.java:261`

Die Java-Palette ist dynamisch; XML-Theme und Material-Datepicker haben teilweise feste Farben. Auch die Sprache nativer Material-Texte folgt nicht automatisch der eigenen Übersetzungstabelle.

- [x] App-Sprache und Theme mit den nativen Komponenten synchronisieren, statt immer weitere Einzelkorrekturen einzubauen.

**Umsetzung:** `ThemeStore` konfiguriert locale/night-Context und native Theme-Attribute, `MainActivity` setzt Theme/Material-Format-Locale vor Fragment-Restoration. System-Locale stammt aus Application-Geräteressourcen, nicht der überschriebenen Prozess-Locale; unterstützte System-Region bleibt erhalten, andere Sprachen fallen wie die App auf Englisch zurück. Sprach-/Night-Wechsel verwenden Activity-Recreation mit erhaltenem Settings-Scroll/Tab; Akzent-/Schriftwechsel behalten den Crossfade. Datepicker nutzt einen ererbten Material-Overlay ohne fixe Blau-Palette. Gemeinsame `accent_colors.xml`-Ressourcen liefern helle/dunkle Text-/Material-Primary-Töne für alle acht Akzente; eigene App-Füllfarben bleiben unverändert. Tests auf API 23/34 prüfen reale Material-Abbrechen-Texte, Monatsnamen, selektierte Tagesfarben, native Primary-/Surface-Bindings und System nach expliziter Sprache/Night/Neustart; Farbtests prüfen mindestens 4,5:1 auf neutralen und soften Flächen. Sprachsplits sind ohne Play Core deaktiviert. Nutzertexte bleiben unverändert. Reale Geräteprüfungen stehen weiterhin aus.

---

## 5. Accessibility und moderne Android-Oberfläche

- [x] **Icons sinnvoll beschriften:** Kontextbeschreibungen für `...`/`⋮`, `›`, FAB/Plus/Minus und Expand, einschließlich unveränderter Namen. Timer Start/Stop/Reset und Expand aktualisieren Beschreibungen/Zustände; Navigation meldet den ausgewählten Tab. Labels/Routing sind in de/en/es getestet.
  - Fundstellen: `app/src/main/java/com/zaelio/app/ui/AppUi.java:206, 452, 464`, `app/src/main/java/com/zaelio/app/HomeUi.java:238`.
- [x] **Touch-Flächen überprüfen:** Gemeinsame Listenaktionen/Handles verwenden 48-dp-Breiten und zeilenfüllende Höhen mit mindestens 48 dp; Checkboxen wachsen ab 48 dp statt fixer 40 dp. Der FAB wächst bei großer Schrift. Native Grafiktests prüfen echte Listen-/Editor-Flächen, Checkbox-Wrapping und große Schrift; der bisher überlappende Editor-Handle-TouchDelegate ist entfernt.
- [x] **Sortierung ohne Drag ermöglichen:** `ReorderHelper` ergänzt native Nach-oben/-unten-Aktionen, Positionsbeschreibung und Antipp-/Tastaturmenü mit gültigen Richtungen. Beide Wege verwenden denselben Adjacent-Swap-/Persistenzcallback wie Drag, auch ohne gemessene Höhe. Tests auf API 23/34 prüfen Grenzen, Speicherung/de/en/es/beide Overview-Tabs, keine Controls bei Filter/Sortierung und erhaltene Feld-/Record-Identität im Editor nach Löschung.
- [x] **Touch-/Accessibility-Klick korrekt weiterleiten:** Beide Gesture-Listener rufen bei echten Taps `performClick()` genau einmal auf. Swipe/Cancel/Long-Press/Drag klicken nicht; kein alter Skip-next-click-Zustand bleibt hängen. Regressionstests decken den nächsten Tap und Accessibility-Klick ab; beide bisherigen Lint-Warnungen sind beseitigt.
- [x] **Geräteprüflauf vorbereiten:** `docs/device-smoke.md` dokumentiert Testprofil/Backup, API-23/35/36-Matrix, Fake-Daten, acht Schritte und Ergebnisvorlage; noch keine Durchführung.
- [ ] **TalkBack-/Tastatur-Smoke-Test auf einem realen Gerät:** Fokus nach Reorder, Reihenfolge/Ansagen, Expand, Auswahlpfeile und große Schrift ergänzend prüfen. Die automatisierten AccessibilityNodeInfo-/View-Aktionstests ersetzen diesen Test nicht.
- [x] **System-Inset-Behandlung ergänzen:** Gemeinsamer `AppUi.applyWindowInsets()`-Helfer auf Overview, Settings-Crossfade, Transfer/About, Auswahl, Editor und Session; Status-/Navigationsleisten, Cutout und IME werden ohne doppeltes Padding berücksichtigt. FAB-Listenabstand ist separat berechnet. Automatisierte Screen-/Insetwechsel-Tests laufen auf API 35/36.
- [ ] **System-Inset-Smoke-Tests auf realen Android-15/16-Geräten/Emulatoren:** Gesten-/Drei-Tasten-Navigation, IME, große Schrift und Cutout ergänzend prüfen; simulierte Robolectric-Insetwerte ersetzen keine OS-/Gerätetests.
- [x] **Kleine/weite Layouts automatisiert absichern:** Native API-36-Matrix für acht Hauptscreens, 320×480/640×360/1000×700, größte App-/doppelte Systemschrift, IME/Systemleisten, erreichbare Footer/Scrollinhalte, Dialogaktionen und Editor-/Session-Recreation. Gemeinsamer Overview-Scroll, dynamische Nav-/FAB-/Editor-Höhen und scrollbare Aktions-/Löschdialoge; kein Ersatz für Gerätetests oder beliebig lange Texte.
- [ ] **Native Datepicker/extreme Nutzernamen bei wenig Restfläche ergänzend prüfen:** tatsächliche Material-Kalender, sehr lange Appbar-/Metadatentexte, mehrere Sprachen/Schriftgrößen und IME/kleine Höhen; erst bestätigte Clipping-Fälle beheben.
- [ ] **Portrait-Sperre überdenken:** Android Lint warnt bereits. Vor einer Freigabe anderer Orientierungen zunächst Zustandssicherung und adaptive Layouts verbessern.
- [x] **Filter-/Datepicker-Entwürfe bei Recreation prüfen:** Verwaister Picker ohne Filter-Popup/Draft per Regression bestätigt und durch konsistenten Abbruch behoben. `OverviewFilterUi` besitzt Picker/Eltern-Dialog und Activity-Lifecycle, entfernt restaurierte Waisen und guardet/cleart alte Bestätigungs-Callbacks. Angewandte Optionen bleiben unverändert; frischer Picker/Apply funktioniert. Tests auf API 23/34 mit de/en/es, Light/Dark, beiden Tabs, Von/Bis und lokaler DST-Grenze. Kein neuer Draft-State-Layer, keine Portrait-Freigabe.

---

## 6. Clean Code und toter Code

### 6.1 Keine große Menge offensichtlich toten Codes

Die meisten Klassen und Methoden haben reale Aufrufer. Ein aggressiver Löschlauf ist nicht empfehlenswert.

Konkrete kleine Bereinigungen:

- [x] Ungenutzten `Typeface`-Import in `app/src/main/java/com/zaelio/app/FieldInputUi.java:7` entfernen.
- [x] Ungenutzten `anchor`-Parameter in `HomeUi.showCardMenu()` entfernen.
- [x] Das abgesetzte Semikolon in `HomeUi.formatValue()` bereinigen.
- [ ] Optional: `recordCount()` als Test-Helfer einordnen; die Methode wird nur von Tests verwendet.

### 6.2 Verhalten nicht aus sichtbaren Texten ableiten

**Fundstelle:** `app/src/main/java/com/zaelio/app/ui/AppUi.java:528`

Ob eine Aktion destruktiv ist, wird mit `label.toLowerCase().contains("löschen")` entschieden.

- [x] Destruktivität ausdrücklich übergeben oder einen kleinen `deleteAction()`-Helfer verwenden. Sichtbare Beschriftungen sollten keine Geschäftslogik steuern.

**Umsetzung:** Alle Lösch-Menüeinträge verwenden `deleteAction()`; `action()` ist nicht destruktiv. Regressionstest mit de/en/es prüft das Styling unabhängig vom Label.

### 6.3 Nutzertexte nicht automatisch übersetzen

**Fundstellen:** `app/src/main/java/com/zaelio/app/ui/AppUi.java:72`, `app/src/main/java/com/zaelio/app/TrackerFlowUi.java:591`, `app/src/main/java/com/zaelio/app/HomeUi.java:347`

Auch eigene Tracker-/Feldnamen laufen teilweise durch `ui.t()`. Ein selbst gewählter Name wie „Text“ oder „Standard“ kann dadurch ungewollt übersetzt werden.

- [x] UI-Ressourcentexte von unveränderten Nutzerdaten trennen.
- [ ] Langfristig Android-String-Ressourcen statt der eigenen Übersetzungstabelle verwenden.

**Umsetzung:** Generische `AppUi`-Text-/Titel-/Body-/Meta-, Appbar-, Input-Hint- und Chip-Helfer rendern unverändert. UI-Beschriftungen werden an diesen Aufrufern ausdrücklich mit `ui.t()` übersetzt; semantische Screen-/Section-/Button-/Action-Helfer übersetzen weiterhin ihre UI-Labels. Explizite Übersetzungen von Feldlabels in Overview-Vorschauen/Editor-Summaries sind entfernt. Tests mit „Text“, „Standard“, „Gewicht“ prüfen Namen, Labels, Beschreibung und Werte in Auswahl/Editor/Session sowie Overview/Filter-Chips in de/en/es; Bedienlabels bleiben übersetzt. Keine Umstellung auf Android-String-Ressourcen in diesem Fix.

### 6.4 Große UI-Methoden nur gezielt zerlegen

`app/src/main/java/com/zaelio/app/TrackerFlowUi.java` hat 887 Zeilen und vereint Tracker-Editor, Sessions und Autosave.

- [ ] Beim nächsten Eingriff zunächst wenige zusammenhängende Editor-Bausteine herausziehen.

Kein vorsorgliches Repository-/Service-/Factory-Gerüst und kein verpflichtender Compose- oder MVVM-Umbau.

---

## 7. Performance

### 7.1 Tracker-Autosave schreibt pro Tastendruck

**Fundstelle:** `app/src/main/java/com/zaelio/app/TrackerFlowUi.java:218–243`

Der Name `scheduleSave` suggeriert Scheduling, tatsächlich wird unmittelbar gespeichert. Eine Feldumbenennung kann dabei sämtliche zugehörigen Records migrieren – pro Zeichen.

- [x] Wie bei Sessions debouncen und vor dem Verlassen zuverlässig flushen.

**Umsetzung:** 700-ms-Debounce wird bei Änderungen neu gestartet. Regressionstest zählt genau einen Tracker-Save/eine Record-Key-Migration nach mehreren Tastendrücken. Exit/Lifecycle flushen auch bestätigte Feldlöschungen vor Ende der Animation; alte Screen-Callbacks können keinen neuen Editor speichern. Save-Fehler bleiben wiederholbar; ungültige Schrittweiten/Nachkommastellen erhalten Feldfehler.

### 7.2 Listen laden alles und erzeugen alle Views

**Fundstellen:** `app/src/main/java/com/zaelio/app/HomeUi.java:49–100`, `app/src/main/java/com/zaelio/app/TrackingDatabase.java:89`

Tracker werden mit zusätzlichen Einzelabfragen geladen; Session-Vorschauen laden separat Records. Alle Karten liegen gleichzeitig in einem `ScrollView`.

- [x] Überflüssige Abfragen reduzieren und passende SQLite-Indizes prüfen.
- [x] Große Datenbestände automatisiert messen (Abfragen und JVM-Aufbau/Layout, nicht Geräteleistung).
- [ ] Reale Render-/Scroll-/Speicherleistung großer Bestände messen.
- [ ] Bei spürbaren Problemen auf `RecyclerView` umstellen.

**Umsetzung:** `trackers()` liest Tracker/Felder in zwei Queries statt `1+2T`; Home lädt nur sichtbare Session-Records in 500-ID-Chunks statt pro Karte. Bei 100/1000 Trackern/Sessions sinken Lese-/Session-/Tracker-Render-Abfragen von 201/1202/202 auf 2/5/3. Snapshot-/Vorschau-/Sortier-/Metadaten-/Record-Erhalt, leere Templates/Sessions, versteckte Sessions, 64-Bit-IDs und 501-ID-API-23-Grenzfall sind getestet. Bestehender Session-/Feld-Unique-Index wird laut nativer Query-Plan-Prüfung genutzt; kein neuer Index oder Schemawechsel. Messpaar und Reproduktion unter `docs/overview-performance.md`; Timing schwankt, kleines Tracker-Layout war im isolierten Messpaar nicht schneller. Alle Karten bleiben im ScrollView, kein dauerhafter Cache. Erst reale Layout-/Speichermessung rechtfertigt einen größeren Renderer-Umbau.

### 7.3 Prefill-/Export-N+1-Abfragen

- [x] Session-Prefill und alle Exportmodi vor/nachher auf Queries/JVM-Zeit/Allokationen messen, ohne CI-Zeitgrenzen.
- [x] Nur fehlende aktivierte Prefill-Felder in 500-ID-Chunks lesen; neuesten Änderungszeitpunkt, Null/Missing/Default und eigene gespeicherte Records erhalten.
- [x] Backup-Records mit vorhandenem Batch-Helfer lesen und nur aktuelle Batch zusätzlich zum JSON halten; vollständigen Worker-Transaktionssnapshot vor Output erhalten.
- [ ] Reale Peak-/Gerätespeichermessung großer Prefill-Vorlagen und Gesamtbackups; JSON/UTF-8-Ausgabe bleiben vollständig im Speicher.

**Umsetzung:** Bei 501 Feldern/502 Sessions Prefill/Vollbackup/Session-only-Queries 502/505/503 → 3/5/3. API-23/34-Tests prüfen Semantik und Ownership; Worker-Test prüft 501-Session-Snapshot bei UI-Key-Rename während Dateischreibung. Vergleichbare Fixture/Zeit/Allokationsdaten und verbleibende Grenzen unter `docs/data-read-limits.md`. Kein neuer Index/Cache/Schemawechsel.

---

## 8. Tests, CI und Release-Prozess

### 8.1 Normale und Fork-PRs haben keine automatischen Qualitätschecks

**Fundstelle:** `.github/workflows/tests.yml:16–19`

Aktuell werden nur gleichnamig vorbereitete Versions-PRs desselben Repositorys geprüft.

- [x] Read-only-Test-/Lint-Checks für normale und Fork-PRs ergänzen. APK-Preview und Signing weiterhin getrennt und eingeschränkt lassen.

**Umsetzung:** `.github/workflows/tests.yml` verwendet einen einzigen Build-Job für alle PRs nach `main` (opened/reopened/synchronize), mit Script-Tests und `testDebugUnitTest lintDebug assembleDebug`. `contents: read`, keine Signing-Secrets/Environment-Bindung und Checkout ohne persistierte Credentials. Nur gleichnamig vorbereitete `vX.Y.Z`-Branches desselben Repos (optionaler `-`-/`/`-Suffix) laden eine APK hoch und bekommen den separat gegateten API-Kommentar; gewöhnliche Namen wie `views-fix` bleiben normale PRs. Forks bekommen keinen Write-/Signing-Job. Tests führen tatsächliche Bedingungen und den Preview-Shellblock aus, prüfen ungültige Versionen und den API-only-Kommentar. Beide Workflows wurden lokal mit actionlint geprüft; keine externe GitHub-Konfiguration geändert.

### 8.2 Lint als Pflichtcheck aufnehmen

Die API-Kompatibilitätsfehler wären damit früher aufgefallen. Eine pauschale Baseline oder Unterdrückung wäre hier die falsche Lösung.

- [x] Android Lint in die verpflichtenden Qualitätschecks aufnehmen.

**Umsetzung:** `lintDebug` ist Teil desselben nicht optionalen PR-Build-Schritts wie Tests/APK; Fehler lassen den Check fehlschlagen. Keine Baseline/Unterdrückung; aktuell vier Warnungen einschließlich des oben dokumentierten Locale-/Sprachsplit-Tool-Hinweises bleiben sichtbar. **GitHub-Branchschutz/Rulesets müssen `build` separat als erforderlichen Statuscheck festlegen**, damit fehlgeschlagene Checks einen Merge technisch verhindern; YAML allein konfiguriert dies nicht. Hier keine externen Regeln geändert.

### 8.3 Versionssteigerung wirklich validieren

**Fundstellen:** `scripts/release.sh:65`, `scripts/release_ci.py:9`

Geprüft wird ein positiver `versionCode`, nicht ausreichend dessen Steigerung gegenüber der veröffentlichten Version.

- [x] Versionscode gegen die bisherige Version prüfen.
- [x] Vorbereitung vom aktuellen `main` und geeigneten Arbeitsbaumzustand absichern.

**Umsetzung:** `release.sh` verlangt sauberen `main` und Gleichheit mit frisch gefetchtem `origin/main`, inklusive Tags. Neue Codes liegen über Base/Main, bekannten kanonischen Release-Tags und F-Droid-Current-Code in Root **und Base**; Android-Int-Grenze und eindeutige Versiondefinition sind geprüft. Historische Tags vor 1.0.2 ohne `=` bleiben lesbar. Code-/Notizvalidierung und Lesen benötigter Dateien erfolgen vor Branch-/Versionsänderung. Preview verwendet exakte PR-Base-SHA, Release den ersten Parent von Merge/Squash; CLI kann diese Prüfung nicht ohne expliziten Modus auslassen. Retry-Ausnahme nur für eigenen Tag am identischen Commit. Regressionen prüfen niedrige/gleiche Codes, ungültige Zahlen/Definitionen, Tag-/Metadaten-Grenzen, manipulierte Branch-Metadaten, falsche/dirty/ahead/behind Main-Starts und überlange Notizen. Kein echtes Release vorbereitet oder ausgelöst.

### 8.4 Release-Reihenfolge technisch absichern

**Fundstelle:** `.github/workflows/release.yml:12`

Concurrency ist pro Branch geregelt; unterschiedliche Versionsbranches können parallel releasen. Die Dokumentation verlangt bereits, Releases nacheinander abzuschließen.

- [x] Einen gemeinsamen Release-Concurrency-Schlüssel verwenden.
- [x] Bei `gh release upload --clobber` bewusst entscheiden, ob veröffentlichte APKs auf Wiederholung überschrieben werden dürfen.

**Umsetzung:** Gemeinsamer repositoryweiter Release-Job-Schlüssel mit `cancel-in-progress: false`; übersprungene Jobs belegen ihn nicht. GitHub-Concurrency ist keine FIFO-Queue und hält höchstens einen wartenden Lauf: ein Release vollständig beenden, bevor das nächste gemergt wird. Kein `--clobber`: bestehende APK herunterladen und `cmp`-prüfen, bytegleich unverändert behalten, bei Unterschied/Abfrage-/Downloadfehler abbrechen. Fehlendes Asset darf ergänzt werden. Passende Tags werden wiederverwendet, fremde Commit-Ziele abgelehnt. F-Droid-Same-Code/Hash- und Downgrade-Guards verhindern verspätetes Überschreiben. Tests führen den tatsächlichen Workflow-Shellblock mit Temp-Git/Mock-gh aus (neu, identisch, anders, teilweise veröffentlicht, Tagkonflikt, Netzwerkfehler); actionlint/ShellCheck bestehen. Signatur-/GitHub-Publikation wurde nicht live durchgeführt; keine Secret-/Environment-Änderung.

### 8.5 Fehlende Regressionstests ergänzen

- [x] Activity-Recreation, echte Dateiauswahl-Ergebnisse/Abbruch und Lifecycle-Flush.
- [x] Nachkommastellen-Roundtrip inklusive DB-Reopen, Duplikation, Backup/Legacy-JSON und altem Default.
- [x] Record-Identität bei erneutem Speichern sowie Rollback bei Schreibfehlern.
- [x] Importvalidierung und Tracker-/Feldzuordnung.
- [x] Timer-Neustarts, monotone Uhr und Abbruch ausstehender Session-Saves nach Löschen.
- [x] Dezimalkomma/Punkt, sichtbare Fehler, unveränderte Werte bei Fehlern, Null/negative Zahlen und int64-Plus/Minus-Überläufe.
- [x] Editor-Debounce/Exit-Flush/Save-Fehler/Retry und Worker-Aufträge über Activity-Recreation/Zerstörung.
- [x] Gebündeltes Prefill mit 501 Feldern/Null/Missing/Default/Own-Record/Ownership auf API 23/34, Query-Budgets aller Exportmodi und Worker-Snapshot mit 501 Sessions.
- [x] Native CursorWindow-Grenze, 1-MiB-Zeilenbudget/+1 Byte/UTF-8/Emoji/Escapes, erlaubte Roundtrips/Reopen, atomarer Metadata-/Record-/Key-Migration-Rollback und Session-UI-Fehler/Korrektur/Retry; Altwerte unangetastet.
- [x] Altwert-Lesefehler bei Activity-Start/Home/Auswahl/Editor/Session mit Retry/Back/Recreation und sicherem Worker-Exporthinweis auf API 23/34 in de/en/es.
- [x] Native API-36-Layout-/IME-/Schriftmatrix mit Dialogaktionen/Filterfooter und erhaltenen Editor-/Session-Werten/Identitäten nach kleiner/weiter Recreation.
- [x] Eigener Export über 16 MiB gegen Reader-Ablehnung, Worker-Schreibschutz, genaue UTF-8-/Emoji-Grenze/Import und kleinerer Scope nach Fehler.
- [x] WindowInsets-Screenprüfungen mit simulierten API-35/36-Systemleisten/Cutout/IME/Navigationswechseln.
- [x] Einen echten Android-6-Smoke-Test als Ergänzung zu Robolectric vorsehen: API-23-Fall im Prüflauf `docs/device-smoke.md` vorbereitet.
- [ ] Reale API-23/35/36-Prüfläufe durchführen und Belege protokollieren; Vorbereitung/automatisierte Tests sind kein bestandenes Gerätetestergebnis.

---

## 9. Dokumentation

- [x] **`plan.md` archivieren oder entfernen:** Als historischer, nicht bindender Entwurf mit deutlichem Archiv-Hinweis und Verweisen auf README/AGENTS/TODO gekennzeichnet. Alte doppelte Item-/Read-only-/Importanforderungen bleiben nur zur Nachvollziehbarkeit erhalten, nicht als aktuelle Spezifikation; Referenzen geprüft.
- [x] **`AGENTS.md` korrigieren:** Datenübertragungs-Screens korrekt `MainActivity` zuordnen.
- [x] **`I18n.java` in der Projektstruktur dokumentieren.**
- [x] **Backup-Vertrag präzisieren:** Versionen, Session-only-ID-Zuordnung, übersprungene/widersprüchliche Referenzen, Größenlimit, Klartext und nicht enthaltene Einstellungen beschreiben.
- [x] **Screenshots aktualisieren (Issue #30):** Zwölf aktuelle API-36-Aufnahmen einschließlich Filterdialog/Timer/Feldkonfiguration, zehn bytegleiche Fastlane-Kopien, Demo-Fixture und Aufnahme-/Vergleichsprotokoll unter `docs/screenshots/README.md`; vollständige Geräte-/Accessibility-Prüfung bleibt offen.
- [ ] **F-Droid-Stand prüfen – vorerst ausgeklammert:** Auf ausdrücklichen Nutzerwunsch derzeit keine Stand-/Tag-/Merge-Hash-/Buildserver-/Reproduzierbarkeitsprüfung und kein Metadaten-Nachlauf. Nicht erledigt und nicht in die nächsten Fixes aufnehmen, bis wieder freigegeben. Keine Hashes/Fingerprints spekulativ ersetzen; vorhandene Release-Code-/Metadaten-Guards bleiben bestehen.

---

## Nächste vier Fixes – nach Erledigung von Issue #30

1. **Teilbackups für Bestände über 16 MiB ermöglichen (3.1).** Der jetzige Worker verhindert unimportierbare Dateien, sichert aber nicht automatisch eine zu große Session-Historie. Kleinste Lösung: ausdrücklich ausgewählte Tracker/Session-Zeiträume im vorhandenen Version-1-Format exportieren, nötige Tracker/Felddefinitionen beim Vollbackup mitnehmen und Ausgabegröße vor Writes prüfen. Auswahl/Modus über Dateipicker/Recreation erhalten, Snapshot und atomaren Import bewahren. Erst bei belegtem Bedarf automatische Aufteilung/Streaming erwägen; keinen größeren Import-/Speicher-Freibrief.
2. **Datenrettung übergroßer Altzeilen vorbereiten (3.1).** Sichere Fehleransicht ist vorhanden; nun ein nachvollziehbares readonly Sicherungs-/Recovery-Vorgehen an einer kopierten Testdatenbank prüfen. Falls eine App-Rettungsfunktion nötig ist, große Texte in CursorWindow-sicheren Chunks lesen und nur nach ausdrücklicher Auswahl separat sichern. Keine automatische Kürzung/Löschung/Änderung oder spekulative Migration; vorhandene Import-Zeilengrenzen nicht heimlich umgehen. Akzeptanz: unveränderte Quelle, vollständige nachprüfbare Rettungsdatei bzw. dokumentierte Grenzen, klare Nutzerentscheidung.
3. **Native Datepicker und extreme Nutzernamen bei wenig Platz prüfen (5).** Reale Material-Kalender auf API 23/35/36 sowie sehr lange Tracker-/Feldnamen, Appbar-/About-/Transfer-Metadaten in de/en/es bei großer Schrift/kleinen Höhen und IME automatisiert prüfen. Die aktuelle Hauptscreen-Matrix ist kein universeller Text-/Picker-Nachweis. Erst belegte Clipping-/Null-Viewport-Fälle am gemeinsamen Helfer beheben; vollständige Nutzertexte/Accessibility und gespeicherte Navigation erhalten. Portrait-Sperre nicht allein wegen Lint entfernen.
4. **Reale API-23/35/36-Smoke-Matrix durchführen (5, 8.5).** `docs/device-smoke.md` mit Testgerät/Emulator abarbeiten, einschließlich TalkBack-/Tastaturfokus, großer Listen/Prefill-/Export-/CursorWindow-/Scroll-/Speicherleistung, IME/Cutout und Picker-Abbruchsemantik. Ohne Gerät ausdrücklich offen lassen. Separat Required-`build`-Status in GitHub prüfen, ohne Signing-Punkt 3.4 anzufassen.

**Niedrige Priorität:** Kleine Editor-Bausteine (6.4) und Portrait-Freigabe erst bei konkretem UI-/Wartungsbedarf beziehungsweise nach State-/Layout-Prüfung; keine reine Architektur-/Kosmetik-Runde.

**Nicht in dieser Liste:** Punkt 3.4 **und F-Droid-Stand-Verifikation** bleiben auf Nutzerwunsch ausgeklammert, bis ausdrücklich wieder freigegeben. Keine F-Droid-Stand-/Buildserver-/Reproduzierbarkeitsprüfung oder spekulative Metadaten-/Hashänderung als Routine-Fix. Bestehende Release-Guards unverändert lassen. Reale Gerätechecks/Screenshots ohne Gerät/Emulator nicht als erledigt markieren; keine Dependency-/Toolchain-Upgrades ohne die dann benötigte freigegebene Vorprüfung.

**Fazit:** Keine neue Architektur nötig. Kleine, gezielte Änderungen an den gemeinsamen Speicher-, Lifecycle- und UI-Helfern bringen hier deutlich mehr als ein großer „Clean-Code“-Umbau.

Fundstellen und Zeilennummern beziehen sich auf den Analysezeitpunkt und können sich bei der Umsetzung verschieben. Bei späteren Implementierungsänderungen die erforderlichen Tests und gegebenenfalls Debug-Builds gemäß `AGENTS.md` erneut ausführen.
