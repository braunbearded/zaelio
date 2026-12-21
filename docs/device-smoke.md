# Manueller Android-/Accessibility-Smoke-Test

**Status: teilweise ausgeführt.** Am 21.12.2026 wurde ein begrenzter API-36-Screenshot-/Navigationslauf auf einem headless KVM-Emulator durchgeführt; [Aufnahmeprotokoll und Grenzen](screenshots/README.md). Die vollständige Matrix bleibt offen. Robolectric-/View-Aktionstests und dieser einzelne Screenshotlauf ersetzen keine vollständige Android-/TalkBack-Prüfung. Punkt 3.4 (Keystore/externe Signing-Konfiguration) gehört nicht zu diesem Prüflauf; F-Droid-Stand-Verifikation ist ebenfalls auf Nutzerwunsch zurückgestellt.

## Vorbereitung

Nur ein Testgerät, einen isolierten Testnutzer oder einen Emulator mit erfundenen Daten verwenden. Vorher ein manuelles JSON-Backup erstellen. Debug- und Release-Signaturen unterscheiden sich: `install -r` kann fehlschlagen. **Nicht** durch Deinstallation/Datenlöschen auf einem produktiven Profil umgehen.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
adb devices -l
export SERIAL=emulator-5554  # tatsächliches Testgerät auswählen
adb -s "$SERIAL" shell getprop ro.build.version.sdk
adb -s "$SERIAL" shell getprop ro.build.fingerprint
git rev-parse HEAD
git status --short  # uncommittierte Änderungen mitprotokollieren
sha256sum app/build/outputs/apk/debug/zaelio-debug.apk
adb -s "$SERIAL" install -r app/build/outputs/apk/debug/zaelio-debug.apk
```

API, Gerät/Image, APK-Hash, Git-Stand, TalkBack-Version, Eingabegerät, Schrift-/Anzeigegröße, Sprache, Theme und Navigationsmodus im Ergebnis festhalten. Bei mehreren Geräten immer `-s` verwenden. OS-Schriftgröße, Navigation, Cutout-Simulation und ggf. „Aktivitäten nicht speichern“ nur im Testprofil ändern und danach zurückstellen. Keine automatische Änderung der Gerätesprache erforderlich.

## Gerätematrix

| Plattform | Navigationsmodus | Status |
|---|---|---|
| Android 6 / API 23 | Drei-Tasten-Navigation | offen |
| Android 15 / API 35 | Gesten und Drei-Tasten-Navigation | offen |
| Android 16 / API 36 | Gesten und Drei-Tasten-Navigation; zusätzlich großes Display/Querformat, falls OS die Portrait-Sperre ignoriert | Nur Screenshot-/Navigations-Teilprüfung mit Gesten/en/Dark/Standardschrift; übrige Fälle offen |

Je verfügbaren Modus normal und mit großer Systemschrift/-anzeige prüfen. Für API 35/36 vorhandenen Cutout oder eine OS-Cutout-Simulation verwenden; auf API 23 als nicht anwendbar protokollieren. Fehlende Hardware/Navigation/Cutouts als „nicht geprüft“, nicht als bestanden erfassen. Einen vorhandenen Screenreader verwenden; keine neue App-Abhängigkeit installieren.

## Testdaten

Einen Tracker **Text** mit vier umsortierbaren Feldern anlegen:

- Pflicht-Text **Standard**, zunächst leer;
- Pflicht-Ganzzahl **Anzahl**, Standardwert `0`;
- Pflicht-Dezimalzahl **Gewicht**, Schrittweite `0,5`, drei Nachkommastellen;
- Pflicht-Timer **Dauer**, zunächst `0`.

Zwei Sessions anlegen, Testwerte erfassen. Einen zweiten Tracker ohne Session anlegen. So lassen sich Auswahl, Filter, leere Perioden und manuelle Reihenfolge unterscheiden. Keine echten Namen oder privaten Werte für Screenshots verwenden.

## Prüflauf und erwartete Ergebnisse

1. **Start/Navigation/Icons:** Kaltstart, beide Overview-Tabs, FAB, Menüs, Auswahlpfeil, Editor, Session, Settings, Transfer und About öffnen. Keine API-23-/Desugaring-Abstürze; Filter-/Sortier-/Menü-/Navigationsicons sichtbar und themegerecht eingefärbt. Android-Zurück führt sinnvoll zurück; Home beendet erst nach schnellem Doppel-Zurück.
2. **TalkBack und Tastatur:** Mit TalkBack/externem Keyboard (Tab/Shift-Tab, Enter/Space) Öffnen, Menüs, FAB, Feld-Expand und Timer-/Zahlenaktionen erreichen. Namen bleiben unverändert, Aktionen haben Kontext, Auswahl/Expand wird angekündigt. Checkboxtexte und Touch-Flächen werden bei großer Schrift nicht abgeschnitten. Kein unbeabsichtigtes Löschen/Öffnen bei Cancel/Swipe/Drag oder beim nächsten Tap.
3. **Sortieren:** In beiden unfiltrierten/manuellen Übersichten ersten/mittleren/letzten Eintrag per Handle-Menü und TalkBack-Nach-oben/-unten verschieben. Nur gültige Richtungen anbieten; Fokus bleibt nachvollziehbar und neue Position wird verständlich. Dasselbe im Editor nach Löschen eines mittleren Feldes. Zurück/erneut öffnen: sichtbare Reihenfolge und andere Werte bleiben erhalten. Bei Filter/anderer Sortierung keine Reorder-Aktionen. Zusätzlich einen neuen Tracker mit mindestens 15 Feldern und unterschiedlich hohen, ein-/ausgeklappten Karten anlegen: Handle an den oberen/unteren sichtbaren Scrollrand ziehen und dort ruhig halten. Die Liste muss weiter scrollen und umsortieren, ohne dass der Eintrag vom Finger wegdriftet; an beiden Listenenden stoppen. Mit großer Schrift/kurzem Viewport wiederholen, aus der Randzone heraus- und zurückziehen sowie Loslassen, Cancel, zusätzlichen Finger und Bildschirmwechsel prüfen: keine weiteren Scroll-/Reorder-Callbacks oder versehentlichen Menüs; die geänderte Reihenfolge wird weiterhin regulär per Autosave gesichert. Erstes/mittleres/letztes Feld kopieren, auch mehrfach nach Reorder/Löschen: die Kopie steht direkt unter dem aktuellen Original und erhält keine alten Session-Werte. Wieder öffnen und vorhandene Session-Werte prüfen. Diese Geräte-/Geschwindigkeitsprüfung ist weiterhin offen, nicht durch Robolectric ersetzt.
4. **Pflichtfelder/Zahlen/Timer:** Eingeklappt bleiben „Wert fehlt“/„ausgefüllt“ sichtbar. Leerer/Whitespace-Text, leere Zahlen, Timer `0` fehlen; Zahl `0` ist gültig. `2,5` und `2.5`, Plus/Minus, negative Werte und große Ganzzahlen testen. Kaputte Zahlen zeigen Fehler und überschreiben keinen gespeicherten Wert. Fehlende Pflichtwerte blockieren Back/Autosave nicht. Timer schnell Start/Stop/Start, Reset und Verlassen: korrekte Laufzeit, keine weiterlaufenden Display-Ticks nach Exit, keine wiederholte Vollständigkeitsansage pro Tick.
5. **Native Sprache/Palette:** In Settings de/en/es, Light/Dark und Orange/Grün wählen. Settings-Tab/Scrollposition bleiben bei Sprache/Night erhalten; Accent/Font wechselt ohne unerwarteten Sprung. Eigene Namen **Text**, **Standard**, **Gewicht** bleiben unverändert. Filter → eigener Zeitraum → Von/Bis: Material-Abbrechen-Text, Monat/Datumsformat und gewählter Tag passen zur App-Sprache/Palette. Danach „System“ wählen: tatsächliche Gerätesprache (de/en/es) bzw. Englisch-Fallback, nicht die zuvor gewählte App-Sprache. Nach Kaltstart erneut prüfen.
6. **Insets/IME/große Schrift:** Alle Screens inklusive Settings-Crossfade, Editor, Session und Datepicker bei IME auf/zu und wiederholt prüfen. Footer, FAB, letzter Eintrag, Dialog-Aktionen und Eingabefehler bleiben erreichbar; nichts liegt unter Systemleisten/Cutout, keine verdoppelte Lücke nach Navigation-/IME-Wechsel. Kompakte/Standard/große Felder mit großer App- und Systemschrift testen: Text/Buttons wachsen, Multiline bleibt scrollbar. Overview-Header/Filterkarte/Chips müssen mit der Liste wegscrollen können; Nav-Labels/Editor-Anlegebutton/Typdropdown und FAB dürfen nicht abgeschnitten sein. Aktions-/Löschdialoge bei wenig Höhe bis zu allen Aktionen scrollen, Filter-Apply bleibt separat. Auffälligkeiten auf großen API-36-Displays dokumentieren; keine pauschale Orientierungsfreigabe daraus ableiten.
7. **Lifecycle/Übertragung:** Text/Zahl ändern und sofort Home/anderer App/Back, dann zurück: Werte erhalten. Timer wird nach Activity-Neuerstellung mit zuletzt gespeichertem Stand gestoppt geladen. JSON „Nur Sessions“ exportieren/importieren, während der Dateiauswahl Activity-Neuerstellung auslösen (z. B. „Aktivitäten nicht speichern“ im Testprofil); Modus/Tab/Navigation bleiben richtig. Picker-Abbruch hinterlässt keinen falschen Auftrag; UI bleibt während Transfer bedienbar, Ergebnis nur einmal. Testoption danach zurückstellen. Zusätzlich im isolierten Testprofil ein Backup unter 16 MiB mit einer Textzeile über 1 MiB UTF-8 importieren: verständlicher Fehler, keine teilweise neuen Tracker/Sessions. Erlaubte große Emoji-/Escape-Texte exportieren/importieren und wieder öffnen; übergroße Session-Eingabe darf nicht still gekürzt werden, Save/Back meldet Fehler, Korrektur/Retry bleibt möglich. Große Prefill-Vorlagen und Export über 500 Sessions auf konsistente Werte/Nulls prüfen. Vollbackup über 16 MiB: klarer Größen-/Scope-Hinweis, keine Output-Schreibung/Trunkierung; ein durch SAF zuvor angelegtes leeres Dokument kann bleiben. Genau 16 MiB UTF-8 einschließlich Emoji muss exportierbar/importierbar sein, kleinerer Modus nach Fehler erneut funktionieren. Bei einer separat vorbereiteten **kopierten Altwert-Fixture** mit zu großer SQLite-Zeile müssen Home/Flow eine sichere Retry-/Back-Ansicht zeigen und Settings/Transfer erreichbar bleiben; keine Quelldaten automatisch ändern oder echte Nutzerdaten für diesen Test beschädigen. Native Robolectric-Belege und konservative Zeilengrenze unter `data-read-limits.md` ersetzen diesen OEM-/API-23-Check nicht.
8. **Filter/Screenshots:** Trefferzahl, Chips, Apply vs. Cancel/Zurück, Reset, Datumseinschränkungen und Löschen der letzten Session prüfen. Nur Session-Tracker werden im Session-Filter angeboten. Mit geöffnetem Von-/Bis-Kalender einen anderen Tag wählen, dann Activity-Neuerstellung auslösen: flüchtiger Popup-/Kalenderentwurf wird geschlossen, angewandte Filter/Sortierung bleiben erhalten. Danach neu öffnen, Tag bestätigen und Apply testen; keine alte/scheinbar funktionierende Kalenderbestätigung. Bei größeren Testbeständen Vorschauen/Sortierung/Scrollen ergänzend prüfen (JVM-Messung unter `overview-performance.md` ist kein Gerätebeleg). Aktuelle Screenshots für Session-/Tracker-Übersicht mit Filterkarte, Editor-Reorder, Session/Pflichtfeldstatus und Settings aus den Fake-Daten aufnehmen; bestehende Dateien erst nach Sichtprüfung ersetzen.

Crash-/Fehlerausgaben bei Bedarf aus dem Testprofil sammeln:

```bash
adb -s "$SERIAL" logcat -b crash -d
```

## Ergebnisprotokoll

Pro Matrixeintrag und Prüfschritt: `bestanden`, `fehlgeschlagen` oder `nicht geprüft`, mit Datum, Konfiguration, konkreter Beobachtung und Screenshot/Log-Verweis. Fehler reproduzierbar beschreiben; keine vollständige Barrierefreiheitszertifizierung aus diesem Smoke-Test ableiten.

| Datum / Gerät / API / APK-Hash | Modus / Sprache / Theme / Schrift / TalkBack | Schritte 1–8 / Ergebnis / Belege |
|---|---|---|
| 21.12.2026 / Pixel-2-AVD / API 36 / [APK-Hash und Bilder](screenshots/README.md) | Gesten / English / Dark, Blau / Default, System 1.0 / TalkBack nicht geprüft | Teile von 1/4/7/8: dargestellte Screens geöffnet, Demo-JSON importiert, Trackerfilter Close/Apply/Chip-Entfernen und getrennte Trackerübersicht geprüft; zusätzlich kurzer Timer-Start/Stop und Feldkonfiguration ohne Wertänderungen. Zwölf Bilder einschließlich der drei Detailmotive gesichtet und für die Galerie ohne Android-Systemleisten zugeschnitten. Crash-Log nach Emulator-Neustart leer. Vollständige Schritte/Matrix weiterhin offen; Container-OOM beim parallelen Testlauf im Aufnahmeprotokoll dokumentiert. |

Separat in GitHub Branchschutz/Rulesets kontrollieren, ob **build** tatsächlich als erforderlicher PR-Check gilt; ohne Zugriff als unverifiziert protokollieren. Keine Signing-Secrets, Release-Environment-Regeln oder lokalen Keys im Rahmen dieses Prüflaufs ändern.
