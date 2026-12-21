# 📊 Zaelio

Eine kleine Android-App zum Erstellen eigener Tracker, Starten von Sessions und Speichern von Messwerten lokal in SQLite.

Lizenz: MIT

Kontakt/Bugs: https://github.com/braunbearded/zaelio/issues

## ✨ Features

- Eigene Tracker mit global sortierten Feldern erstellen; neue Elemente scrollen im Editor automatisch in den sichtbaren Bereich
- Tracker-Felder umsortieren oder umbenennen, ohne gespeicherte Session-Werte zu verlieren
- Sessions erfassen und fortsetzen, mit großen Plus/Minus-Buttons (Plus in Akzentfarbe, Minus grau wie Reset) und Material-Feldern für Text, Zahlen und Timer
- Session-Felder minimal animiert ein-/ausklappen; Startzustand in den Einstellungen wählen
- Listen-Einträge per Long-Press, Links-Swipe oder `...`-Menü löschen; abgebrochene Swipes lösen keine Löschaktion aus
- Sessions und Tracker mit Trefferzahl, entfernbaren Filter-Chips und einem zentrierten Material-Popup filtern/sortieren: gespeicherte Tracker, Session-Zeitraum und manuell/neueste/älteste/Trackername A–Z
- Sessions, Tracker und Editor-Felder per Drag oder ohne Ziehen sortieren: Handle antippen bzw. mit Tastatur aktivieren oder TalkBack-Aktionen „Nach oben“/„Nach unten“ verwenden; Übersichten nur ungefiltert/manuell
- Android-Zurück navigiert sinnvoll; auf Home beendet erst ein schneller Doppel-Zurück-Druck die App
- Werte lokal in SQLite speichern
- Tracker, Sessions oder komplette Backups als JSON importieren/exportieren
- Helles/dunkles Design, Schriftgröße (auch für Editor-Eingaben, Dropdown-Einträge, Checkboxen und Einstellungs-Chips), Akzentfarbe, globale Feldgröße und Session-Feld-Startzustand einstellbar
- Kein Google Play Services, kein Firebase, keine Cloud

## Darstellung und Sprache

- Wiederkehrende Schriftgrößen sind in `AppUi` als semantische Rollen gebündelt: Body/Buttons/Chips 14 sp, Titel/Editor-Eingaben 16 sp, Section-Titel und Session-Eingaben 18 sp und Überschriften 20/22/24 sp je Kontext. Bestehende Größen, Farben und Schriftgewichte bleiben erhalten; die App-Schriftgröße wird genau einmal angewandt, die System-SP-Skalierung weiterhin von Android.
- Gefüllte Akzent-Buttons, FAB und Auswahl-Chips wählen Schwarz oder Weiß nach dem besseren Kontrast; Danger-/Stop-Text passt sich dem hellen/dunklen Hintergrund an. Diese Text-/Füllfarben erreichen in allen acht Akzentfarben und beiden Themes mindestens 4,5:1.
- Feldgröße steuert die **Mindesthöhe** von Zahlen-/Timer-Eingaben und deren Plus/Minus-/Start/Stop-/Reset-Buttons: kompakt 48 dp, Standard 56 dp, groß 64 dp. Größere Schrift darf Controls darüber hinaus wachsen lassen. Mehrzeiliger Session-Text wächst bis zu 3/6/10 sichtbaren Zeilen und bleibt danach scrollbar. Die Settings-Vorschau verwendet dieselben Eingaben und Größenregeln; Editor-Felder behalten ihre unabhängige Größe.
- Akzenttext/-Icons auf neutralen oder soften Flächen verwenden kontrastreiche Light/Dark-Töne derselben Akzentfarbe (mindestens 4,5:1 auf den geprüften Flächen). Native Material-Komponenten teilen diese Primary-/Surface-/Error-Palette; der Datepicker hat keine abweichende feste Blau-Palette mehr. Gefüllte App-Buttons behalten ihre Basis-Akzentfarbe mit passender Schwarz/Weiß-Schrift.
- Die App-Sprache übersetzt Bedienbeschriftungen, nicht eigene Tracker-/Feldnamen, Beschreibungen oder Werte. Diese bleiben auch in Übersichten, Filter-Chips, Auswahl, Editor und Session unverändert. Native Material-Texte, Monatsnamen und Datumsformate folgen ebenfalls der gewählten Sprache (de/en/es); „System“ liest die Gerätekonfiguration und fällt für andere Sprachen auf Englisch zurück.
- Sprache oder Light/Dark-Wechsel erstellen die Activity neu, damit native Ressourcen und Komponenten konsistent wechseln; Einstellungen, Tab und Settings-Scrollposition bleiben erhalten. Akzent-/App-Schriftwechsel behalten den Settings-Crossfade. Alle Sprachressourcen bleiben auch bei einem App-Bundle-Build enthalten, ohne Play-Core-Downloads.

## Barrierefreie Bedienung

- Öffnen-/Menü-/Anlegen-/Plus/Minus-/Timer- und Expand-Aktionen tragen kontextbezogene Beschreibungen in de/en/es, einschließlich unveränderter Tracker-/Feldnamen. Ein-/Ausklappen und Timer Start/Stop aktualisieren ihre Beschreibung; die Navigation meldet den ausgewählten Tab.
- Die Bottom-Navigation wächst mit großen, bis zu zweizeiligen Labels; Editor-Anlegebutton und Typdropdown dürfen statt fixer Höhen wachsen. FAB-Texthöhe wird aus nativen FontMetrics berücksichtigt. Aktions- und Löschdialoge bleiben durch Scrollen auch bei langen Namen/kleinen Höhen bedienbar; der Filterdialog behält seinen separaten Footer.
- Listenaktionen und Reorder-Handles sind mindestens 48 dp breit und hoch. Checkboxzeilen sind mindestens 48 dp hoch und dürfen bei großer Schrift wachsen; Listenaktionen wachsen mit ihren Zeilen. Der FAB ist ebenfalls nicht mehr auf eine feste Texthöhe begrenzt.
- Reorder-Handles bieten native Accessibility-Aktionen und ein Antipp-/Tastaturmenü mit den jeweils möglichen Richtungen. Die Position wird als „Position … von …“ beschrieben. Derselbe Swap-/Speicherweg wie beim Drag erhält Feld-/Record-IDs und Werte. An Listengrenzen sind unmögliche Aktionen nicht verfügbar; gefilterte oder anders sortierte Übersichten bieten keine Reorder-Handles.
- Beim Ziehen eines Handles scrollen lange Feld- und Übersichtslisten am oberen oder unteren sichtbaren Listenrand automatisch weiter, auch bei still gehaltenem Finger. Der Eintrag bleibt dabei am Finger; an Listengrenzen endet das Scrollen. Loslassen, Abbrechen, ein zusätzlicher Finger oder Verlassen des Screens stoppen den Auto-Scroll. Einfaches Antippen scrollt nicht und öffnet weiterhin das Verschiebemenü.
- Normale Touch-Taps lösen genau einen Klick aus; Drag, abgebrochene Gesten und Lösch-Long-Press öffnen keine Einträge. Der nächste normale Tap bleibt bedienbar. Die Tracker-Auswahl lässt sich auch über ihren beschrifteten Pfeil aktivieren.
- Automatisierte Prüfungen ersetzen keinen vollständigen TalkBack-/Tastatur-Smoke-Test auf einem realen Gerät; dieser steht noch aus.

## Filter und Sortierung

- Header, Filterkarte/Chips und Übersichtsliste scrollen gemeinsam, damit große Schrift und eine offene Tastatur nicht den Listenbereich auf null reduzieren. Appbar, Navigation und FAB bleiben außerhalb dieses Scrollbereichs.
- Die Filterleiste liegt in einer eigenen Karte mit demselben Hintergrund wie Session-/Tracker-Karten, mit Abstand zum Header und zur Liste. Schrift und Icons der Filter- und Sortierungsbuttons verwenden die gewählte Akzentfarbe. Innenabstände ober-/unterhalb der Buttonzeile und zur folgenden Chip-Gruppe sind einheitlich. Filter- und Sortierungsbuttons bleiben auch bei mehrzeiligen Beschriftungen gleich hoch und ausgerichtet.
- „Filter“ öffnet ein zentriertes, scrollbares Material-Popup im selben Kartenstil wie die Sortierung, ohne Einfahren von unten. In der Session-Übersicht werden nur Tracker mit vorhandenen Sessions angeboten; die Tracker-Übersicht bietet weiterhin alle gespeicherten Vorlagen an. Mehrere ausgewählte Tracker werden kombiniert, keine Auswahl zeigt alle.
- Zeitraumfilter beziehen sich auf das **Erstellungsdatum der Sessions**, nicht auf spätere Bearbeitungen oder das Anlegen eines Trackers. In der Tracker-Übersicht bleiben bei einem aktiven Zeitraum nur Tracker mit mindestens einer passenden Session sichtbar.
- „7 Tage“ und „30 Tage“ schließen heute ein und sind nur wählbar, wenn Sessions der gewählten Tracker darin liegen. „Eigener Zeitraum“ startet mit deren erstem/letztem Session-Datum; die Material-Datumsauswahl ist auf diese Grenzen beschränkt. Ohne Sessions sind Zeitraumoptionen deaktiviert. Beide Grenztage zählen vollständig in der lokalen Zeitzone, auch beim Sommerzeitwechsel; ein eigener Zeitraum ohne Treffer kann nicht übernommen werden.
- Nach Anlegen/Löschen von Sessions oder Trackern werden Optionen, Chips, Trefferzahlen und Datumsgrenzen neu aus den verbleibenden Daten ermittelt. Ein Tracker verliert seine Session-Filteroption, wenn seine letzte Session gelöscht wurde. Nicht mehr mögliche Tracker-/Zeitraumfilter werden entfernt, gültige eigene Datumsgrenzen bei Bedarf angepasst; die Sortierung bleibt erhalten.
- Die Trefferzahl im Popup aktualisiert sich sofort. Erst „… anzeigen“ übernimmt Änderungen; Schließen, Zurück und Tippen außerhalb verwerfen sie. Filterentwürfe sind flüchtig: Bei Activity-Neuerstellung schließen Popup und Kalender, während bereits angewandte Filter/Sortierung erhalten bleiben. Ein restaurierter Kalender ohne sein Popup wird verworfen; alte Bestätigungs-Callbacks können keinen neu geöffneten Entwurf verändern. „Zurücksetzen“ leert den Entwurf und stellt die manuelle Sortierung wieder her. Aktive Filter lassen sich einzeln über das × ihrer Chips entfernen.
- Filter und Sortierung werden pro Tab separat lokal gespeichert. Standard bleibt die bestehende manuelle Reihenfolge. Neueste/älteste sortiert nach dem Erstellungsdatum des jeweiligen Eintrags; Trackername A–Z verwendet die App-Sprache.
- Filtern und Sortieren verändern keine gespeicherten Reihenfolgen oder Session-Werte. Drag-Handles erscheinen nur ohne Filter bei manueller Sortierung, damit verborgene Einträge nicht versehentlich umsortiert werden.

## Übersichten und größere Datenbestände

Tracker und Felder werden gebündelt in zwei SQLite-Abfragen gelesen. Session-Vorschauen laden nur sichtbare Sessions in 500-ID-Batches, ohne Abfrage pro Karte oder dauerhaften Cache. Bei 100 Trackern / 1000 Sessions sinkt der Session-Render von 1202 auf 5 Cursor-Abfragen; Werte, Record-Identität und Reihenfolgen bleiben unverändert. Der vorhandene Session-/Feld-Unique-Index wird genutzt, Schema v9 bleibt unverändert.

Die Karten liegen weiterhin gemeinsam im `ScrollView`; reale Layout-/Speicherleistung muss auf Geräten geprüft werden. JVM-Zeiten sind keine Geräte-Garantie. Messung, Grenzen und reproduzierbarer Test: [docs/overview-performance.md](docs/overview-performance.md).

Auch Session-Prefill und Backup-Export lesen in 500-ID-Batches statt pro Feld/Session. Prefill fragt nur aktivierte Felder ohne eigenen Record ab und erhält Null-/Missing-/Default-Semantik. Export behält seinen konsistenten Worker-Snapshot; zusätzliches Record-Materialisieren ist auf die aktuelle Batch beschränkt, das gesamte Ausgabe-JSON bleibt jedoch im Speicher. Messung und Textgrenzen: [docs/data-read-limits.md](docs/data-read-limits.md).

## Tracker bearbeiten und Session-Daten

- Felder behalten beim Bearbeiten ihre interne ID. Änderungen an Reihenfolge, Feldname, Tracker-Name oder Feldeinstellungen löschen keine gespeicherten Werte.
- Beim Umbenennen eines Feldes werden die JSON-Schlüssel seiner gespeicherten Werte mit aktualisiert; auch „Vorherigen Wert übernehmen“ funktioniert weiter.
- Ein Feldtypwechsel wird nur gespeichert, wenn alle vorhandenen Session-Werte auch für den neuen Typ gültig sind. Sonst wird die gesamte Tracker-Änderung zurückgerollt und ein Fehler angezeigt; im Editor den bisherigen Typ wieder wählen und erneut speichern. Werte werden nicht automatisch konvertiert oder gelöscht. So bleiben Backups nach erlaubten Typwechseln wieder importierbar; IDs, Zeitstempel sowie leere/fehlende Werte bleiben erhalten.
- Feldkopien erscheinen direkt unter dem aktuellen Original, nicht am Listenende; das gilt auch für wiederholtes Kopieren nach Verschieben oder Löschen anderer Felder. Neue oder kopierte Felder bekommen eigene IDs und übernehmen keine Session-Werte des ursprünglichen Feldes. Beim Löschen eines Feldes werden nur dessen Werte entfernt; andere Felder und die Sessions bleiben erhalten.
- Tracker-Änderungen werden nach 700 ms gebündelt und atomar gespeichert; vor dem Verlassen/Hintergrundwechsel wird geflusht. Fehler rollen die gesamte Änderung zurück und verhindern normales Verlassen des Editors; Änderungen bleiben im Formular für einen erneuten Versuch.
- **Schema v9** speichert die Nachkommastellen (0–10). Das Upgrade von v8 ergänzt nur diese Spalte und erhält IDs, Werte, Zeitstempel und manuelle Reihenfolgen. Ältere Schemata werden ohne Löschen/Neuanlegen abgelehnt; die App zeigt einen Datenbankfehler. Für ältere Daten zuerst mit einer kompatiblen alten App einen JSON-Export erstellen. Bereits von früheren destruktiven Upgrades gelöschte Daten lassen sich dadurch nicht zurückholen.
- Gelöschte Felder verlassen auch die Sortierliste des Editors; anschließendes Verschieben speichert die sichtbare Reihenfolge.
- **Pflichtfelder sind Vollständigkeitshinweise, keine Speichersperre.** Ihre Karten zeigen „Wert fehlt“, „ausgefüllt“ oder bei kaputten Zahlen „ungültiger Wert“, auch eingeklappt. Leerer/Whitespace-Text, leere Zahlen und Timerstand 0 sind unvollständig; numerische 0 ist gültig, Timer sind bei einer Dauer größer 0 ausgefüllt. Unfertige Sessions bleiben per Autosave, Lifecycle und Zurück speicherbar; ungültige Zahlen behalten die bestehende Fehler-/Werterhalt-Logik. Timer-Ticks aktualisieren den Hinweis nur beim Zustandswechsel und erzeugen keine zusätzlichen Saves oder wiederholten Ansagen. Es gibt weiterhin keinen Session-Abschluss-/Read-only-Modus.
- Leere Session-Eingaben werden als explizites JSON-`null` gespeichert. Bei „Vorherigen Wert übernehmen“ bleibt ein zuvor geleerter Wert leer, statt auf den Standardwert zurückzufallen.
- Session-Änderungen werden nach 700 ms gebündelt gespeichert, zusätzlich beim Hintergrundwechsel und vor Activity-Zerstörung. Beim Verlassen werden noch nicht gespeicherte Eingaben und aktuelle Timerstände gesichert; bereits gespeicherte, unveränderte Felder werden nicht neu geschrieben. Speicherfehler werden angezeigt und verhindern das normale Verlassen der Session; Änderungen bleiben für einen erneuten Versuch im offenen Formular.
- Dezimalfelder akzeptieren Komma oder Punkt als Dezimaltrennzeichen, ohne Tausendergruppierung; gespeichert werden Zahlen, leere Eingaben bleiben `null`. Nicht endliche/ungültige Zahlen und Ganzzahl-Überläufe werden am Feld angezeigt und überschreiben keine gespeicherten Werte. Plus/Minus rechnet Ganzzahlen exakt im 64-Bit-Bereich und lehnt Überläufe ab, statt ungültige Eingaben als 0 zu interpretieren.
- Record-ID und Erstellungszeit bleiben bei erneutem Speichern erhalten; nur Werte und Änderungszeit werden aktualisiert. Neue Tracker stehen auch nach Editor-Neuanlage, Duplikation und Import oben in der manuellen Reihenfolge.
- Timer messen mit einer monotonen Uhr, unabhängig von Änderungen der Systemzeit. Stop, Reset, Session-Löschen und Bildschirmwechsel entfernen ihre Tick-Callbacks. Laufende Timer bleiben reine In-Memory-Zustände: beim Activity-Neustart werden sie mit dem zuletzt gespeicherten Stand gestoppt wieder angezeigt.
- Backup-Imports sind atomar, auch bei SQLite-Schreibfehlern (z. B. doppelten Records). Fehlerhafte Imports hinterlassen keine teilweise importierten Daten; unbekannte Session-/Feldreferenzen werden weiterhin übersprungen. Bekannte Felder eines anderen Trackers führen dagegen zum vollständigen Rollback.
- Bereits durch ältere Versionen gelöschte Werte lassen sich nur aus einem zuvor erstellten Backup wiederherstellen. JSON-Imports legen weiterhin neue Tracker/Sessions an, statt bestehende zu überschreiben.

## JSON-Übertragung und Datenschutz

- Unterstütztes Backup-Format: `type: "zaelio-backup"`, ganzzahlige `version: 1` und die Arrays `trackers`/`sessions`. Unbekannte Formate und Versionen werden abgelehnt. Ein altes einzelnes Tracker-JSON wird nur anhand von `name` und `fields` ohne Backup-Header erkannt.
- Feldschlüssel müssen eindeutig und nicht leer sein. Unterstützte Typen sind `string`, `int`, `float` und `duration`; Zahlen müssen gültig/endliche Werte sein, Schrittweiten positiv, bei Ganzzahlen ganzzahlig. Nachkommastellen werden auf 0–10 validiert, gespeichert und über Export/Import/Duplikation erhalten; alte JSON-Dateien ohne `decimals` verwenden 1. Doppelte Quell-IDs oder widersprüchliche Feld-/Wertzuordnungen werden abgelehnt.
- Vollständiger Import erzeugt neue Tracker-, Feld- und Session-IDs. **Nur Sessions** verwendet dagegen die vorhandenen lokalen Tracker-/Feld-IDs: nur in einer Datenbank mit passenden IDs importieren, nicht zur Zuordnung beliebiger gleichnamiger Tracker verwenden. Unbekannte Referenzen werden übersprungen; fehlerhafte bekannte Beziehungen brechen den gesamten Import ab.
- Export enthält keine App-Einstellungen, Filter-/Sortierpräferenzen oder laufenden Timerzustände. Dateien sind **unverschlüsselter Klartext**; sicher aufbewahren und nur bewusst teilen.
- Neue/geänderte SQLite-Zeilen erlauben höchstens **1 MiB UTF-8-Textdaten insgesamt pro Zeile**, einschließlich kombinierter Metadaten und serialisierter JSON-Escapes. Zu große Namen/Beschreibungen/Felddefinitionen/Werte führen vor dem Schreiben zum Speicher-/Importfehler und vollständigen Rollback, statt später unlesbare CursorWindow-Zeilen anzulegen. Eingaben bleiben zur Korrektur erhalten, nichts wird still gekürzt. Bereits übergroße Altwerte werden nicht automatisch repariert. Scheitert deren Lesen an Androids CursorWindow, zeigen Übersicht/Auswahl/Editor/Session einen verständlichen Hinweis mit Retry statt abzustürzen; Navigation bzw. Zurück bleiben verfügbar. Export meldet denselben sicheren Fehler, ohne die Zieldatei zu schreiben. Keine automatische Kürzung/Löschung; Datenrettung bleibt ein separater Schritt.
- Import und App-Export sind auf **16 MiB pro Datei** begrenzt (einschließlich der Grenze). Der Worker prüft die tatsächlichen UTF-8-Ausgabebytes vor dem Öffnen/Schreiben der Zieldatei; zu große Exporte werden mit Hinweis auf einen kleineren Übertragungsumfang abgelehnt, statt eine anschließend unimportierbare Datei zu schreiben. Eine zuvor von der Dateiauswahl angelegte leere Datei kann verbleiben. Auch „Nur Sessions“ kann die Grenze überschreiten; eine automatische Aufteilung großer Bestände gibt es noch nicht. Lesen, Parsen, Import und Export laufen auf einem einzelnen Hintergrund-Worker mit Application-Kontext und eigenem DB-Helper. Ein Übertragungsauftrag behält seinen Modus und überlebt Activity-Neuerstellung; Fortschritt wird angezeigt und Mehrfachstart verhindert. Exporte lesen einen konsistenten DB-Snapshot.
- Ergebnisse werden einmal an die aktive Activity geliefert; ein zwischenzeitlich geöffnetes Formular wird nicht geschlossen. Beim endgültigen Activity-Ende darf der Worker seine Transaktion/Dateischreibung abschließen, ohne UI-Objekte festzuhalten. Aufträge überleben **keinen Prozessabbruch**; dann manuell erneut starten. Bei Exportfehlern kann die Zieldatei unvollständig sein und muss ersetzt werden.
- Dateiauswahl nutzt AndroidX Activity Result. Übertragungsmodus, Übersichtstab und Hauptbildschirm/gespeicherter Tracker- oder Session-Bildschirm werden bei Activity-Neuerstellung wiederhergestellt; noch namenlose neue Editor-Felder sind keine gespeicherten Entwürfe.
- Automatisches Android-Backup ist deaktiviert. Android-12+-Regeln schließen App-Dateien, SQLite-Daten und Einstellungen sowohl vom Cloud-Backup als auch von der Geräteübertragung aus. Daten verlassen die App nur durch einen ausdrücklich gestarteten JSON-Export.

## Systemleisten und Tastatur

Alle Activity-Screens berücksichtigen echte WindowInsets für Status-/Navigationsleisten, Display-Cutouts und die Tastatur. Fußleisten, FAB und scrollbare Eingaben liegen im verbleibenden Inhaltsbereich. Die zusätzliche Listenhöhe unter dem letzten Eintrag dient nur dem FAB-Abstand, nicht als Ersatz für System-Inset-Behandlung. Automatisierte Tests decken API 35/36 und simulierte Gesten-/Drei-Tasten-/IME-Insetwechsel ab; reale Gerätechecks stehen noch aus.

## 📱 Screenshots

Aktuelle Aufnahmen von **Zaelio 1.0.13 (14)** auf Android 16 / API 36, Englisch, Dark/Blau, mit ausschließlich erfundenen Demodaten. Die Galerie zeigt nur den Appbereich, ohne Android-Status-/Gestenleiste. [Aufnahmeprotokoll, Bildabgleich und Wiederholung](docs/screenshots/README.md).

| Sessions | In Session | Tracker Editor | Settings |
|---|---|---|---|
| <img src="docs/screenshots/session-overview.png" alt="Session overview" width="180"> | <img src="docs/screenshots/in-session.png" alt="Session in progress" width="180"> | <img src="docs/screenshots/edit-tracker.png" alt="Edit tracker" width="180"> | <img src="docs/screenshots/settings-menu.png" alt="Settings" width="180"> |
| New Session | Trackers | Data Transfer | |
| <img src="docs/screenshots/new-session-start.png" alt="New session start" width="180"> | <img src="docs/screenshots/tracker-overview.png" alt="Tracker overview" width="180"> | <img src="docs/screenshots/data-transfer-menu.png" alt="Data transfer" width="180"> | |
| Filter & Sorting | Running Timer | Field Configuration | |
| <img src="docs/screenshots/overview-filter.png" alt="Open filter and sorting dialog" width="180"> | <img src="docs/screenshots/session-timer.png" alt="Running session timer with Stop and Reset" width="180"> | <img src="docs/screenshots/field-configuration.png" alt="Expanded decimal field configuration" width="180"> | |

## 🧰 Benötigte Abhängigkeiten

Zum Bauen brauchst du lokal:

- JDK 21 für Release-/F-Droid-Builds; JDK 17+ reicht für lokale Entwicklung
- Android SDK mit Platform `36`
- Android Build Tools passend zum SDK
- Gradle Wrapper aus diesem Repository (`./gradlew`)

Projektabhängigkeiten:

- Android Gradle Plugin `9.3.1`
- Gradle `9.5.1`
- Material Components `com.google.android.material:material:1.14.0`
- Core-Library-Desugaring `com.android.tools:desugar_jdk_libs:2.1.5` für Java-APIs auf Android 6 (API 23); Java-Quell-/Zielversion 17
- App-Bundle-Sprachsplits sind deaktiviert (`bundle.language.enableSplit = false`), damit App-/Material-Sprachwechsel offline ohne Play Core funktionieren. Die öffentliche Distribution bleibt APK/F-Droid.

Test-Abhängigkeiten:

- JUnit `4.13.2`
- AndroidX Test Core `1.7.0`
- Robolectric `4.16.1`
- ASM `9.10.1` für Robolectric auf modernen JDKs
- org.json `20260719`

Das Projekt nutzt absichtlich keine Google Play Services und kein Firebase.

## ⚙️ Einrichtung

Wenn dein Android SDK nicht automatisch gefunden wird, erstelle im Projektordner eine `local.properties`:

```properties
sdk.dir=/pfad/zu/deinem/Android/Sdk
```

Optional Java setzen:

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
```

## 🛠️ Debug-Build erstellen

```bash
./gradlew assembleDebug
```

Die APK liegt danach hier:

```text
app/build/outputs/apk/debug/zaelio-debug.apk
```

Release-Builds sollten mit JDK 21 laufen, damit GitHub-Release und F-Droid-Buildserver dieselbe Java-Version nutzen.

## 🚀 Release-Version erstellen

**Standardweg: aktueller `main` → Versionsbranch `vX.Y.Z` → PR nach `main` → Merge → Release.** Kein direkter Release-Push auf `main` und kein manuelles Release-Tag. App-/Workflow-Änderungen vor dem Push mitcommitten; das Script nimmt nur Versionsdateien automatisch in seinen Commit auf.

**GitHub-Voraussetzung:** Öffentliche Repositories blockieren `pull_request_target` standardmäßig. Vor dem Merge unter **Settings → Actions → Policies** eine aktive Event-Policy gezielt für **`.github/workflows/release.yml`** einrichten und `pull_request_target` nur für vertrauenswürdige Release-Verantwortliche erlauben. Nicht pauschal für alle Workflows freigeben. Die YAML-Guards ersetzen diese serverseitige Policy nicht; das geschützte Environment `release` bleibt ausschließlich für `main` erlaubt. Siehe [GitHub: Workflow-Ausführung steuern](https://docs.github.com/en/actions/how-tos/administer/control-workflow-execution).

```bash
./scripts/release.sh
```

Das Script startet nur von **sauberem `main`**, ohne staged/unstaged/untracked Änderungen. Es lädt den aktuellen `origin/main`-Stand und Tags (`git fetch`); der lokale `main` muss exakt diesem aktuellen Stand entsprechen. App-/Workflow-Arbeit vorher separat committen und nach `main` integrieren, nicht im dirty Arbeitsbaum mitziehen. Eine bestehende Versionsbranch-Vorbereitung wird nicht erneut begonnen.

Es bereitet einen neuen Versionsbranch vor: Version und `versionCode` erhöhen, bisherige `Unreleased`-Einträge übernehmen und Fastlane-Notizen mit höchstens 500 Zeichen erzeugen. Der Code muss über dem Main-/Base-Stand, allen bekannten kanonischen `vX.Y.Z`-Tags und dem F-Droid-Stand liegen und in einen positiven Android-Int passen. Historische Tags mit Groovy-Syntax ohne `=` werden berücksichtigt. Ungültige Codes/Notizen verändern keine Versionsdateien und erzeugen keinen Branch. Das Script kann Tests/Debug-Build ausführen, nur die drei Versionsdateien committen und **nur den Branch** pushen. Tags und F-Droid-Commit-Hashes werden nicht vor dem Merge angelegt.

1. Versionsbranch pushen und einen PR nach `main` öffnen (Branch und PR müssen aus diesem Repository stammen). Falls im Script nicht gepusht wurde, z. B. für `1.0.10`:
   ```bash
   git push --set-upstream origin refs/heads/v1.0.10
   gh pr create --base main --head v1.0.10 --title "Release 1.0.10" --body-file /pfad/zur/pr-beschreibung.md
   ```
   Ohne GitHub CLI den PR über `https://github.com/braunbearded/zaelio/compare/main...v1.0.10?expand=1` öffnen. Das Script öffnet oder mergt keinen PR automatisch. Erst nach erfolgreichen Preview-Checks und Prüfung des Signing-Environments mergen.
2. `.github/workflows/tests.yml` führt für **alle PRs nach `main`, auch normale und Fork-PRs**, Tests, Android Lint und Debug-Build beim Öffnen, Wiederöffnen und bei weiteren Commits (`synchronize`) aus. Der einzelne Build-Job ist read-only, ohne Signing-Secrets und mit `persist-credentials: false`. Nur vorbereitete `vX.Y.Z`-Branches desselben Repositorys (optionale `-`-/`/`-Suffixe) erhalten APK-Artefakt und Kommentar; normale Namen wie `views-fix` werden nicht irrtümlich als Version geprüft. Ein Branch-Push ohne PR startet keinen Build; so entfällt der doppelte Push-/PR-Lauf. Neuere Builds ersetzen ältere Läufe desselben PRs. Der PR bekommt einen aktualisierbaren Kommentar mit Artefakt-Download, Commit-Hash und dem vollständigen Abschnitt seiner Version aus `CHANGELOG.md`. Die Version wird gegen den Versionsbranch und der Code gegen die exakte PR-Base-SHA sowie bekannte Release-Stände geprüft (vollständiger read-only Checkout inklusive Tags); das Changelog wird am exakt gebauten Commit gelesen, nicht vom inzwischen eventuell aktualisierten Branch. Fehlt der Versionsabschnitt oder ist er leer, schlägt der Kommentarjob fehl, statt falsche Release-Notizen zu posten. Der Download benötigt eine GitHub-Anmeldung und ist nur während der Artefakt-Aufbewahrungsdauer verfügbar.
3. Beim Merge startet `.github/workflows/release.yml` über `pull_request_target: closed` im vertrauenswürdigen `main`-Kontext, ausschließlich für bereits nach `main` gemergte Versions-PRs aus diesem Repository. Gebaut wird nur der exakte Merge-/Squash-Commit nach Prüfung, dass er zu `main` gehört, niemals der ungeprüfte PR-Head. Vor Signing muss der Code über dem ersten Parent dieses Merge-/Squash-Commits und anderen bekannten Release-Ständen liegen; ein vorhandener eigener Tag ist nur am identischen Commit für einen Retry zulässig. Danach folgen Tests, signierter Release-Build und Prüfung des Signing-Zertifikats. Danach entstehen Tag `v<versionName>` am exakten Merge-/Squash-Commit und das finale GitHub Release mit `zaelio.apk` direkt im selben Workflow. Die Release-Beschreibung enthält nur den Abschnitt der veröffentlichten Version aus `CHANGELOG.md` plus Signing-Zertifikat-Fingerabdruck, weder `Unreleased` noch ältere Versionen. Fehlende oder leere Versionsnotizen brechen den Workflow vor dem Signing ab. Die vollständige `CHANGELOG.md`, Fastlane-Notizen und F-Droid-Metadaten bleiben davon unberührt. Geschlossene, nicht gemergte PRs und Tag-Pushes veröffentlichen nichts.
4. Die Action aktualisiert anschließend die F-Droid-Metadaten mit diesem vollständigen Commit-Hash, stellt sie als Artefakt bereit und committet sie nach `main`.

`versionName` muss zum Versionsbranch passen (Suffixe wie `-fix` oder `/feature` sind erlaubt); `versionCode` muss für jede neue Version steigen. Die vier Signing-Secrets müssen im geschützten Environment `release` eingerichtet sein (siehe unten). Repository-Regeln müssen GitHub Actions das Schreiben von Tags und PR-Kommentaren erlauben. Für den F-Droid-Metadaten-Commit auf `main` keine pauschale Bot-Ausnahme vom Branchschutz einrichten; stattdessen bei Bedarf den Artefakt-/PR-Weg nutzen. Falls der Metadaten-Push durch Branchschutz blockiert wird, bleibt das bereits veröffentlichte Release erhalten; die Metadaten aus dem Artefakt können dann per separatem PR übernommen werden. Alle ausführbaren Release-Jobs teilen eine repositoryweite Concurrency-Gruppe ohne Abbruch eines aktiven Releases; übersprungene Nicht-Release-Jobs belegen sie nicht. Das verhindert parallele Veröffentlichung, ist aber **keine FIFO-Queue**: GitHub hält höchstens einen wartenden Lauf und kann ihn durch einen neueren ersetzen. Weiterhin erst die nächste Version mergen, wenn der vorherige Release-Workflow fertig ist.

Versionsbranch und Tag dürfen denselben Namen haben. Bestehende Tags auf einem anderen Commit werden niemals überschrieben; einen vorab lokal erzeugten Tag (insbesondere den bisherigen `v1.0.9`) **nicht pushen**. Bei einem fehlgeschlagenen Workflow mit angebotener Wiederholungsoption denselben Lauf erneut starten: Ein passender Tag und ein bereits angelegtes Release werden wiederverwendet. Fehlt `zaelio.apk`, wird sie ohne `--clobber` ergänzt. Existiert sie bereits, wird sie heruntergeladen und bytegenau mit dem neuen Build verglichen: identisch → unverändert behalten; unterschiedlich oder Download-/Abfragefehler → abbrechen, niemals die veröffentlichte Referenz-APK ersetzen. Unterschiede vor einem weiteren Versuch untersuchen. F-Droid-Updates lehnen niedrigere Codes und bei gleicher Version widersprüchliche Namen/Hashes ab; identische Metadaten sind ein No-op.

Bei der Meldung `GitHub restricts pull_request_target on public repositories by default` zuerst die oben beschriebene Event-Policy freigeben. Ein vor dem Start blockierter Lauf kann mit `startup_failure` ohne Jobs und ohne Wiederholungsoption enden. Eine Policy-Änderung holt das bereits erfolgte Merge-Ereignis nicht automatisch nach. Falls kein Retry möglich ist, einen neuen Versions-Fix-PR mit erhöhtem `versionCode` und freier Versionsnummer vorbereiten; erst nach grünen PR-Checks mergen. Ein weiterer Branch-Push oder manuell angelegter Tag löst keinen Release aus. Trigger-/Signing-Schutzregeln dafür nicht lockern und bereits veröffentlichte Tags/APKs nicht ersetzen.

Bei `Branch "refs/pull/.../merge" is not allowed to deploy to release` ist der Auslöser falsch, nicht die `main`-Regel: GitHub prüft bei `pull_request` auch nach dem Merge die PR-Referenz. Das Release braucht den geschützten Default-Branch-Kontext (`main`) über den oben abgesicherten `pull_request_target`-Auslöser. **Keine** `refs/pull/*`- oder Freigabe für alle Branches hinzufügen. Der alte Lauf verwendet beim Wiederholen weiterhin seinen alten Workflow; nach einer Workflow-Korrektur einen neuen Versions-Fix-PR mit erhöhtem `versionCode` und einer tag-konfliktfreien Version öffnen und mergen. Auch ein Fix-PR muss den Code gegenüber seiner Main-Base steigern; gleiche Codes werden abgelehnt. Bereits veröffentlichte Versionstags bleiben unverändert; `scripts/release.sh` nicht auf einem bestehenden Versionsbranch erneut zur Reparatur starten.

Tag prüfen; veröffentlichte Remote-Tags niemals zur Retry-Reparatur löschen oder verschieben:

```bash
git tag
git show refs/tags/v1.1.0
```

Nur einen nachweislich falschen **lokalen** Tag nach Prüfung entfernen (`git tag -d v1.1.0`); das ändert keinen Remote-Tag. Bei einem Konflikt zuerst den veröffentlichten Commit/Stand klären, nicht per Force-Push korrigieren.

## 🔐 Release signieren

Für bestehende Zaelio-Releases den vorhandenen Release-Keystore und Alias weiterverwenden; nicht für jedes Release einen neuen Key erzeugen. Das Zertifikat muss zu `AllowedAPKSigningKeys` passen.

Keystore nur für die erstmalige Einrichtung erstellen:

```bash
keytool -genkeypair -v -keystore zaelio-release.jks -alias zaelio -keyalg RSA -keysize 4096 -validity 10000
```

Keystore als GitHub Secret ablegen:

```bash
base64 -w0 zaelio-release.jks
```

Vor dem ersten Merge auf GitHub **Settings → Environments → New environment → `release`** konfigurieren:

- Unter **Deployment branches and tags → Selected branches and tags** nur eine **Branch**-Regel für `main` erlauben, keine Tag-Regel.
- Die vier folgenden Signing-Secrets als **Environment secrets** einrichten. Bestehende gleichnamige Repository-/Organization-Secrets für dieses Repo entfernen bzw. deren Zugriff entziehen, nicht zusätzlich behalten: Schreibberechtigte könnten sie sonst über geänderte Branch-Workflows auslesen.
- Optional **Required reviewers** setzen; **Prevent self-review** benötigt eine andere freigabeberechtigte Person. Ohne weiteren Reviewer kann eine Ein-Personen-Konfiguration dadurch blockiert werden.
- `main` separat über Branchschutz/Rulesets schützen (PR-Pflicht, Checks und zum Team passende Reviews) und Schreibrechte nur vertrauenswürdigen Personen geben. Die Environment-Regel `main` verhindert **keine direkten Git-Pushes** auf diesen Branch. Environment-Schutz muss in den GitHub-Einstellungen eingerichtet werden; `environment: release` im YAML allein reicht nicht. Ein unbekanntes Environment wird von GitHub ohne Schutzregeln angelegt.

Die Actions sind auf vollständige, aus den offiziellen Upstream-Repositories geprüfte Commit-SHAs gepinnt. Bei Updates die SHAs erneut upstream verifizieren, statt bewegliche Versionstags einzutragen.

Benötigte Environment-Secrets:

```text
ANDROID_SIGNING_KEY_BASE64
ANDROID_KEYSTORE_PASSWORD
ANDROID_KEY_ALIAS
ANDROID_KEY_PASSWORD
```

Lokal kann eine signierte APK mit denselben Umgebungsvariablen gebaut werden:

```bash
ANDROID_KEYSTORE_PATH=/pfad/zu/zaelio-release.jks \
ANDROID_KEYSTORE_PASSWORD=... \
ANDROID_KEY_ALIAS=zaelio \
ANDROID_KEY_PASSWORD=... \
./gradlew assembleRelease
```

Ohne diese Variablen erzeugt Gradle weiterhin nur eine unsigned Release-APK. Release-Builds heißen `app/build/outputs/apk/release/zaelio.apk`, Debug-Builds `app/build/outputs/apk/debug/zaelio-debug.apk`. Die Release-Action prüft den APK-Signing-Zertifikat-Hash gegen `AllowedAPKSigningKeys` und schreibt ihn in die GitHub-Release-Notes.

## 📦 F-Droid

Vor der Einreichung bei F-Droid:

- `LICENSE`, `CHANGELOG.md`, Fastlane-Metadaten, `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` und Screenshots aktuell halten.
- Pro Release `versionCode` erhöhen; die Merge-Action setzt den Tag wie `v1.1.0`.
- `docs/fdroiddata/com.zaelio.app.yml` für die neue Version aktualisieren: voller Commit-Hash, `Binaries`, `AllowedAPKSigningKeys`.
- Prüfen, ob F-Droid die verwendete Kombination aus Android Gradle Plugin und `compileSdk` bauen kann.
- Nach dem GitHub-Release lokal prüfen: `FDROIDDATA_DIR=/path/to/fdroiddata ./scripts/check-fdroid-reproducible.sh`

Details: `docs/fdroid.md`

## 📁 Projektstruktur

```text
app/src/main/java/com/zaelio/app/
├── MainActivity.java              # Routing, Lifecycle, Top Bar, Navigation
├── TrackingDatabase.java          # SQLite Schema v9, erhaltendes v8-Upgrade, Datenzugriff
├── TrackerJsonRepository.java     # JSON Import/Export und Tracker-Speicherung
├── BackupJsonRepository.java      # JSON Backup für Tracker, Sessions und Werte
├── DataTransferViewModel.java     # Lifecycle-fester Import-/Export-Worker mit eigener DB
├── I18n.java                      # UI-Übersetzungstabelle (de/en/es)
├── JsonUtil.java                  # JSON-Helfer
├── FormatUtil.java                # Gemeinsame Formatierung
├── Models.java                    # Datenmodelle
├── HomeUi.java                    # Session-/Tracker-Übersicht, Filterleiste und Chips
├── OverviewOptions.java           # Filter-/Sortierzustand pro Tab und lokale Datumsgrenzen
├── OverviewFilterUi.java          # Material-Filter-Popup und Datumsauswahl
├── ReorderHelper.java             # Gemeinsames Drag-Reorder-Verhalten
├── TrackerFlowUi.java             # Tracker-Editor und Session-Routing
├── FieldInputUi.java              # Eingabefelder, Timer, Zahlensteuerung und einklappbare Session-Felder
├── theme/ThemeStore.java          # Theme, Akzentfarbe, Schrift-/Feldgröße und Session-Feld-Startzustand
└── ui/
    ├── AppUi.java                 # Gemeinsame UI-Bausteine
    └── SettingsUi.java            # Einstellungen und Über-Screen
```

## 🧪 Tests

Lokale Unit-Tests laufen mit JUnit und Robolectric:

```bash
./gradlew testDebugUnitTest
```

GitHub Actions führt für alle PRs nach `main` (einschließlich Forks) `testDebugUnitTest`, `lintDebug`, `assembleDebug` und die Python-Script-Tests mit Ubuntu/JDK 21 aus. Der Build hat nur Leserechte, keine Signing-Secrets und keine gespeicherten Checkout-Credentials. Lint-Fehler lassen den gemeinsamen `build`-Check fehlschlagen; bestehende Warnungen werden nicht durch eine Baseline versteckt. Für echten Merge-Zwang muss der GitHub-Branchschutz diesen Check separat als erforderlich markieren; externe Regeln wurden hier nicht geändert.

Auslöser sind Öffnen, Wiederöffnen und weitere Commits im offenen PR; reine Branch-Pushes ohne PR bauen nicht, neuere Läufe ersetzen ältere desselben PRs. Nur vorbereitete Versionsbranches desselben Repositorys (z. B. `v1.2.3`, `v1.2.3-fix` oder `v1.2.3/feature`) laden eine APK hoch und erhalten den eingeschränkten Kommentarjob. Dieser liest Changelog-Daten per API und führt keinen PR-Code aus. Forks erhalten keine Schreib-/Signing-Rechte oder Preview-Kommentare. Nur der Merge eines erlaubten Versions-PRs erstellt Tag und signiertes Release.

Die Release-Helfer werden ohne zusätzliche Abhängigkeiten geprüft:

```bash
python3 -m unittest discover -s scripts -p 'test_*.py'
```

Debug-APKs haben dieselbe App-ID, aber eine andere Signatur als Release-APKs; auch zwischen CI-Läufen kann die Debug-Signatur wechseln. Ein Wechsel kann eine Neuinstallation verlangen, die lokale Daten löscht: vorher ein Backup erstellen.

Aktueller Fokus:

- `JsonUtilTest` prüft JSON-Roundtrips einschließlich expliziter `null`-Schlüssel und Tracker-Export.
- `MainActivityTest` prüft Sprach-/Night-Recreation mit erhaltenem Settings-Screen/Tab/Scroll und Akzent-Crossfade sowie FAB-Aktionsbeschreibungen und Navigation-Auswahl in de/en/es sowie Lifecycle-Flush für Sessions/Editoren, Wiederherstellung des Bildschirms, Import-/Export-Ergebnisse nach Activity-Neuerstellung, Abbruch, Import-Größenlimit, blockierten Worker ohne UI-Blockade, unabhängige Worker-DB nach Activity-Zerstörung, Fehler/Retry und die Fehleranzeige ohne Reset bei nicht unterstützten Schemata. Mehrere DB-Helper/Threads werden mit nativer Robolectric-SQLite geprüft.
- `WindowInsetsTest` prüft alle Haupt-/Flow-Screens auf API 35/36 mit simulierten Systemleisten, Cutout, IME, Gesten-Navigation und wiederholter Inset-Zustellung ohne doppelte Paddings.
- `TrackingDatabaseTest` prüft Bulk-/Einzel-Tracker-Gleichheit einschließlich leerer Templates/Sortier-Ties/Null-Metadaten sowie 501-ID-Record-Batches auf API 23/34 (64-Bit-IDs, Null-/Leer-/Hidden-Sessions, stabile IDs/Zeitstempel und bestehender Query-Plan-Index). Außerdem prüft es Seed-Daten, Sessions, Records, Previous Values, Löschlogik, Batch-Speicherung, stabile Record-IDs/Erstellungszeiten, Rollback bei Schreibfehlern, Übersichtssortierung und das erhaltende v8→v9-Upgrade anhand des historischen Schemas unter `database-fixtures/v8.sql`; unbekannte Upgrade-Pfade dürfen weder Daten noch Versionsnummer verändern.
- `FormatUtilTest` prüft Komma/Punkt, endliche Zahlen, Leerwerte, negative Zahlen, ungültige Eingaben und exakte 64-Bit-Plus/Minus-Grenzen.
- `BackupJsonRepositoryTest` prüft Nachkommastellen-Roundtrips (0/3/10) nach DB-Neuöffnung, Duplikation und beiden Tracker-Importformaten, den Default alter JSONs sowie alle Backup-Export/Import-Varianten gegen Beispiel-JSON unter `app/src/test/resources/backup-fixtures/`, Rollback nach teilweise ausgeführtem Import (JSON- und SQLite-Fehler, einschließlich doppelter Records), Formate/Versionen, doppelte Quell-IDs, Feldtypen/Zahlen/Standardwerte, Tracker-/Feldzuordnung sowie Session-Import nach Feldsortierung mit unbekannten Referenzen.
- `TrackerJsonRepositoryTest` prüft Werterhalt über mehrere Sessions bei Sortierung, Metadatenänderungen, Umbenennung/Schlüsseltausch, Hinzufügen/Löschen, Duplikaten, Backup-Import und Datenbank-Neuöffnung. Fehlerfälle umfassen fehlende IDs/Tracker, fehlerhafte Neuanlage und beschädigte gespeicherte JSON-Werte; auch das Entfernen aller Felder muss Sessions und Zeitstempel erhalten.
- `ThemeStoreTest` prüft den Textkontrast (mindestens 4,5:1) aller gefüllten Akzent-Controls/Danger-Buttons sowie Akzenttext auf neutralen/soften Flächen in allen acht Light/Dark-Akzenten, Java-/XML-Palette-Bindings und echte Buttons/FAB/Chips.
- `NativeThemeTest` prüft auf API 23/34 kompatibel geladene Filter-/Sortier-/Menü-/Navigationsicons und erhaltene Light/Dark-Tints sowie native Datepicker-Abbrechen-Texte, Monatsnamen, Primary-/Surface-/ausgewählte Tagesfarben in de/en/es und Light/Dark sowie „System“ nach einer expliziten Sprach-/Night-Auswahl und einem Neustart. Context-Ressourcen und Material-Format-Locale müssen übereinstimmen; es wird keine Geräte-Spracheinstellung verändert. Recreation mit ausgewähltem Von-/Bis-Tag verwirft den flüchtigen Filter-/Picker-Entwurf, erhält angewandte Optionen beider Tabs und erlaubt danach einen frischen Picker/Apply; alte Bestätigung bleibt wirkungslos. Geprüft in de/en/es, Light/Dark und über eine lokale DST-Grenze, mit Locale-/Timezone-Restore im Test.
- `TrackerFlowUiTest` prüft nicht blockierende Pflichtfeld-Vollständigkeit für Text/Ganzzahl/Dezimalzahl/Timer in de/en/es, leere/0/ungültige Werte, Erhalt von Record-IDs/Erstellungszeiten und Verlassen unfertiger Sessions. Timer-Hinweise dürfen Tick-Saves/Mehrfachansagen nicht auslösen. Zusätzlich prüft es Accessibility-Reorder mit demselben Feld-/Speicherweg (auch nach Löschen), Tap-Menü ohne Drag-/Cancel-Klick, kontextbezogene Auswahl-/Expand-/Timer-/Zahlenaktionen und 48-dp-Editor-Controls/ungekürzte Checkboxtexte bei großer Systemschrift. Es prüft zudem unveränderte Nutzernamen/-werte in de/en/es, Timerfarben nach Start/Stop/Reset und echte Feld-/Vorschauhöhen mit nativer Grafik, allen Feld-/App-Schriftgrößen und doppelter Systemschrift, ohne abgeschnittenen Text. Zusätzlich prüft es die Akzentfarbe für Plus und den Reset-Stil für Minus in beiden Themes und allen Feldgrößen, Schriftgrößen für Editor-Controls/Dropdowns/Einstellungs-Chips sowie Drag-/Autosave (auch nach dem Löschen eines mittleren Feldes), Umbenennen, Kopieren/Löschen und leere Namen im tatsächlichen Editor sowie stabile IDs. Session-Tests prüfen bearbeitbare Controls, Debounce-Neustart und Dirty-Field-Speicherung, sofortiges Speichern und Timer-Stopp beim Verlassen sowie die Unterscheidung zwischen gespeicherten Werten, explizitem `null` und fehlenden Vorbelegungswerten einschließlich Leeren/Speichern/Vorbelegen über die UI.
- `HomeUiTest` und `OverviewOptionsTest` prüfen Accessibility-Aktionen und Reorder-Menü auf API 23/34, Listengrenzen, Speicherung in beiden Tabs/de/en/es, fehlende Reorder-Controls bei Filter/Sortierung und 48-dp-Listenaktionen mit großer Schrift. Sie prüfen auch unveränderte Namen, Feldlabels, Werte und Filter-Chips in de/en/es sowie das zentrierte Material-Popup, echte Tracker-Auswahl, Live-Trefferzahlen, Übernehmen/Verwerfen/Zurücksetzen, Filter-Chips, begrenzte Material-Datumsauswahl, alle Sortierungen, Persistenz pro Tab und unveränderte manuelle Reihenfolgen. Löschtests prüfen letzte Sessions, entfernte Datumsgrenzen, leere Daten und wieder hinzukommende Tracker-Optionen. Native-Graphics-Tests prüfen mehrzeilige Sortierungsbuttons in drei Sprachen/Schriftgrößen sowie die separate Filterkarte mit Session-/Tracker-Hintergrund, Buttonschrift/-icons in Akzentfarbe und gleichmäßigen Abständen, mit und ohne Chips in beiden Tabs/Themes. Datumsprüfungen umfassen vollständige Grenztage, lokale Zeitzonen, Sommerzeit und Zeiträume anhand der Sessions statt Tracker-Erstellung.
- `DeleteGestureHelperTest` prüft genau einen Touch-/Accessibility-Klick pro Tap, keine Klicks bei Swipe/Cancel/Long-Press und den nächsten Tap nach einer Geste sowie Richtung/Länge von Swipes, abgebrochene Gesten, ausgeschlossene Eingabe-Unterbäume, Long-Press-Abbruch, nicht stapelbare Bestätigungsdialoge, verzögerte Löschung und nicht-farbliches Auswahlfeedback bei roter Akzentfarbe.

- `ReorderHelperTest` prüft mit nativer Grafik auf API 23/34 gehaltene Drags an beiden sichtbaren Scrollrändern, mitlaufende Feldpositionen und Modellreihenfolge, variable Zeilenhöhen, abgeschnittene Scrollbereiche, Listengrenzen und das Ende aller Scroll-Callbacks bei Up/Cancel/zusätzlichem Finger/Screen-Detach. Gesteuerte Vsyncs halten Zwischenzustände messbar. `TrackerFlowUiTest` ergänzt neue Tracker mit langen Feldlisten sowie Kopien direkt unter dem Original, wiederholte Kopien nach Löschen/Reorder und unveränderte Record-IDs/Zeitstempel/Werte einschließlich Backup-Roundtrip.

- `LayoutSafetyTest` vermisst native API-36-Grafik bei 320×480/640×360/1000×700, großer App-/Systemschrift und simulierten IME/Systemleisten über alle Hauptscreens, Footer/Dialogaktionen und Editor-/Session-Recreation; keine OS-/Gerätegarantie. `DataReadErrorTest` prüft sichere Altwert-Lesefehleransichten/Retry/Back/Recreation und Exporthinweise auf API 23/34 in de/en/es ohne Datenänderung. `LargeBackupTransferTest` reproduziert unimportierbare eigene Exporte, prüft die Worker-Ablehnung vor Writes, genaue 16-MiB-UTF-8-Grenze mit Emoji/Import und kleineren Scope nach Fehler; JVM-Heap-Sampling bleibt Diagnose.

- `DataReadPerformanceTest` prüft gebündeltes Prefill mit Null/Missing/Default/Ownership auf API 23/34 und Query-Budgets für Prefill/alle Exportmodi; JVM-Zeit-/Allokationsdiagnose ist keine Peak-/Gerätemessung. `LargeTextPersistenceTest` prüft native CursorWindow-Lesefehler alter übergroßer Records, 1-MiB-Zeilengrenze/+1 Byte, UTF-8/Emoji/JSON-Escapes, atomaren Import-/Save-/Key-Migration-Rollback und unveränderte Altwerte. Der Worker-Snapshot wird zusätzlich über 501 Sessions während einer UI-Feldumbenennung bei blockierter Dateischreibung geprüft.

- `OverviewPerformanceTest` zählt echte Cursor-Abfragen mit nativer SQLite, prüft Query-Budgets bei 10/100 und 100/1000 Tracker/Sessions, gefilterte Vorschautexte und unveränderten Daten-Snapshot nach DB-Neuöffnung. Warm-up-/Median-Zeiten für Lesen und View-Aufbau/Layout sind nur Diagnose, keine CI-Latenzschwellen oder realen GPU-/Gerätemessungen.

- `scripts/test_pr_checks.py` prüft normale/Fork-/Versions-PRs anhand der tatsächlichen Workflow-Bedingungen und des ausgeführten Preview-Shellblocks, ungültige Versionen, read-only Build-Rechte und fehlenden PR-Code im Kommentarjob. `test_preview_comment.py` prüft weiterhin den ausgeführten Kommentarcode; beide Workflows zusätzlich mit `actionlint` validieren, wenn verfügbar.

- `scripts/test_release_ci.py` prüft sauberen/frischen Main-Start, nicht steigende/ungültige Codes ohne Branch-/Dateiänderungen, historische Tag-Syntax, Base-/Tag-/F-Droid-Grenzen, gleiche-Commit-Retries und F-Droid-Downgrade-/Hash-Konflikte. `test_release_publish.py` führt den echten Publish-Shellblock mit temporären Git-Repositories und gemocktem `gh` aus: neue/partielle Releases, identische/differierende APKs, Tagkonflikte und Abfrage-/Downloadfehler. Die Tests veröffentlichen nichts im echten Repository.

Reale Geräte-/Accessibility-Prüfung: [docs/device-smoke.md](docs/device-smoke.md) enthält Matrix für API 23/35/36, reproduzierbaren Prüflauf und Ergebnisvorlage. Ein begrenzter API-36-Screenshot-/Navigationslauf ist dokumentiert und die Bilder sind aktualisiert; die vollständige Geräte-/TalkBack-/Tastatur-/Insets-Matrix bleibt offen. `plan.md` ist ausdrücklich ein archivierter historischer Entwurf, keine aktuelle Spezifikation.

Die Tests prüfen Verhalten und Regressionen; eine automatische Zeilen-/Branch-Coverage-Auswertung ist aktuell nicht eingerichtet.

Zusätzlicher Build-Check:

```bash
./gradlew assembleDebug
```

## 📝 Hinweise

- App-Daten bleiben lokal auf dem Gerät.
- Die App nutzt `android.permission.VIBRATE` nur für kurzes Feedback beim Markieren eines Löschkandidaten.
- `local.properties`, Keystores und Passwörter nicht committen.
- Für F-Droid/OSS-Builds nur freie Abhängigkeiten verwenden.
