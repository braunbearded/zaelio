# Screenshots – Issue #30

## Stand und Bildprüfung

Aufgenommen am **21.12.2026** aus der laufenden App, nicht aus nachgebauten Ansichten. Alle neun bisherigen Dokumentationsbilder wurden gesichtet und erneuert; Filterdialog, laufender Timer und aufgeklapptes Editorfeld sind zusätzlich aufgenommen. Insgesamt zwölf Bilder, davon zehn als bytegleiche Fastlane-Kopien der README-Galerie.

| Datei | Befund der alten Aufnahme / neuer Stand |
|---|---|
| `session-overview.png` | Überschrift, Trefferzahl und Filter-/Sortierkarte fehlten. Jetzt angewandter Trackerfilter mit Chip und zwei von drei Sessions. |
| `tracker-overview.png` | Überschrift, Trefferzahl und Filter-/Sortierkarte fehlten. Jetzt drei Vorlagen in manueller Reihenfolge mit Reorder-Handles. |
| `in-session.png` | Alte Palette/Feldsteuerung ohne sichtbaren Pflichtfeldstatus. Jetzt aktuelle Zahlensteuerung und Pflichtfeldstatus, auch an eingeklappten Karten. |
| `edit-tracker.png` | Alte Palette/Zeilen- und Footer-Geometrie. Neu aus dem aktuellen Editor mit Reorder-Handles aufgenommen. |
| `settings-menu.png` | Frühere Textvorschau statt echter Outlined-Inputs; alte Auswahlfarben. Jetzt aktuelle Chips und Eingabevorschau. |
| `new-session-start.png` | Grundfunktion unverändert; Palette und Auswahlzeilen neu aufgenommen, Android-Systemleisten für die Galerie entfernt. |
| `data-transfer-menu.png` | Klartextwarnung und 16-MiB-Hinweis fehlten. Beide sind jetzt sichtbar. |
| `settings-popup.png` | Grundfunktion unverändert; aktuelles Menü und aktuelle Übersicht/Palette im Hintergrund neu aufgenommen. |
| `about.png` | Zeigte Version 1.0.7 / Build 8. Jetzt 1.0.13 / Build 14. |
| `overview-filter.png` | Neu: geöffneter Filterentwurf mit Tracker-Auswahl, Zeitraum, Sortierung und Vorschau „Show 2 sessions“. |
| `session-timer.png` | Neu: laufender Duration-Timer der Mobility-Session mit Stop/Reset und Notiz. |
| `field-configuration.png` | Neu: aufgeklapptes Dezimalfeld Weight (kg), Standardwert 20, Pflichtfeld/Vorbelegung, Schrittweite 2.5 und eine Nachkommastelle. |

## Aufnahmeumgebung

- App: **1.0.13 (14), Debug**, unveränderter App-Code von Git `4032ed21180663301a0b4b81e597b2377307c6ec`; diese Änderung betrifft nur Bilder, Demodaten und Dokumentation.
- Installierte APK SHA-256: `80a0f9bb201c78d8571e63823e7f681391aceea5045096f6043db6ab652a2777`.
- Isoliertes Pixel-2-AVD `zaelio-shots`, Android 16 / API 36, `google_apis;x86_64`, Emulator 36.6.11, KVM und SwiftShader.
- Image-Fingerprint: `google/sdk_gphone64_x86_64/emu64xa:16/BE2A.250530.026.F3/13894323:userdebug/dev-keys`.
- Rohaufnahme: Portrait **1080 × 1920 px, 420 dpi**, Gestennavigation, keine IME/Cutout-Simulation.
- Veröffentlichung: **1080 × 1794 px**, oben und unten jeweils die 63 px der Android-Status-/Gestenleiste entfernt. App-Navigation, Zurück-Buttons und deren Abstände bleiben vollständig erhalten; kein Immersive-Modus und keine App-Änderung.
- App-Sprache English, Dark, Blau; App-Schrift/Feldgröße Default, Systemschrift 1.0, Zeitzone GMT.
- Rohaufnahmen im Android-SystemUI-Demomodus: Uhr 9:41, Batterie 100 %. Diese Systemleisten sind in den veröffentlichten Bildern nicht enthalten. Die übrigen App-Pixel sind unverändert, nichts wurde nachgezeichnet oder skaliert.
- Nur erfundene Daten aus [`demo-backup.json`](demo-backup.json): drei Tracker, drei Sessions. `Daily check-in` hat keine Session; die neueste Training-Session enthält einen expliziten `null`-Wert im Pflicht-Notizfeld.
- Für das Timerbild wurde die importierte Mobility-Session kurz ab `00:10:00` gestartet und danach wieder gestoppt. Die angezeigte Laufzeit variiert beim Wiederholen; die Fixture-Datei bleibt unverändert.

## Wiederholen

JDK 21, vorhandenes Android-SDK/API-36-x86_64-Image und zugängliches `/dev/kvm` verwenden. Der Emulator benötigt hier auch im Headless-Modus `libX11`.

**Bei einem 4-GiB-Container Tests/Build und Emulator nacheinander ausführen.** Ein paralleler Robolectric-Lauf führte hier zum Container-OOM-Kill des Emulators. Das ist kein App-Speicherbenchmark; der Screenshotlauf wurde danach ohne parallelen Gradle-Lauf fortgesetzt.

```bash
./gradlew testDebugUnitTest assembleDebug
./gradlew --stop  # Speicher vor dem Emulatorstart freigeben
export ANDROID_HOME=/pfad/zum/android-sdk
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
emulator -no-window -accel-check  # muss KVM als nutzbar melden
printf 'no\n' | "$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager" create avd \
  --name zaelio-shots --package 'system-images;android-36;google_apis;x86_64' --device pixel_2
emulator -avd zaelio-shots -no-window -no-audio -no-boot-anim \
  -no-snapshot -no-metrics -accel on -gpu swiftshader_indirect -cores 2 -memory 2048 &
export SERIAL=emulator-5554  # anhand von adb devices -l auswählen
adb -s "$SERIAL" wait-for-device
# Erst fortfahren, wenn dieser Befehl 1 ausgibt:
adb -s "$SERIAL" shell getprop sys.boot_completed
adb -s "$SERIAL" install app/build/outputs/apk/debug/zaelio-debug.apk
adb -s "$SERIAL" push docs/screenshots/demo-backup.json /sdcard/Download/zaelio-demo.json
adb -s "$SERIAL" shell am start -n com.zaelio.app/.MainActivity
```

Nur ein frisches, isoliertes AVD verwenden. Den mitgelieferten `Training`-Beispieltracker dort löschen; dann **Menu → Data transfer → Full backup → Import** und die Datei unter Downloads auswählen. Nicht wiederholt importieren (erzeugt neue IDs/Kopien). Bei Debug-Signaturkonflikten ein neues Test-AVD verwenden, keine produktiven App-Daten löschen.

In Settings English/Dark, Standardgrößen und Blau auswählen. Optional die Systemleiste im Test-AVD vereinheitlichen:

```bash
adb -s "$SERIAL" shell settings put global sysui_demo_allowed 1
adb -s "$SERIAL" shell am broadcast -a com.android.systemui.demo --es command clock --es hhmm 0941
adb -s "$SERIAL" shell am broadcast -a com.android.systemui.demo --es command battery --es level 100 --es plugged false
adb -s "$SERIAL" shell am broadcast -a com.android.systemui.demo --es command notifications --es visible false
```

Die zehn README-Motive sowie Menü und About per UI öffnen. Für die Sessionübersicht den Filter `Strength training` anwenden; die Trackerübersicht unfiltriert/manuell lassen. Die vorhandene Session vom 21.12. öffnen, keine zusätzliche Demo-Session anlegen. Reps/Note/Rest einklappen und Weight (kg) ausgeklappt lassen, damit Zahlensteuerung sowie ausgefüllter/fehlender Pflichtfeldstatus sichtbar sind. Scrollbare Screens zeigen einen echten Viewport, nicht die gesamte Liste. Für das Editorübersichtsbild Felder eingeklappt lassen, Settings am Listenanfang aufnehmen.

Die drei ergänzenden Detailmotive:

- **Filterdialog:** In Sessions Filter öffnen, `Strength training` und `Newest first` wählen, Zeitraum `All` lassen. Den sichtbaren Entwurf mit „Show 2 sessions“ aufnehmen, danach mit Close verwerfen; die angewandten Optionen bleiben unverändert.
- **Timer:** Gegebenenfalls den Session-Trackerfilter entfernen, dann die vorhandene Mobility-Session vom 20.12. öffnen, Duration/Note ausgeklappt lassen und Start drücken. Während des Laufens mit sichtbarem Stop/Reset aufnehmen; danach Stop drücken und erst dann zurückgehen. Keine neue Session anlegen.
- **Feldkonfiguration:** Strength training im Editor öffnen, Weight (kg) ausklappen und die Liste so scrollen, dass Feldname, Standardwert, Typ, beide Checkboxen, Schrittweite und Nachkommastellen vollständig sichtbar sind. Keine Werte ändern, keine Tastatur/Dropdownliste offen lassen.

```bash
adb -s "$SERIAL" exec-out screencap -p > /tmp/aufnahme.png
adb -s "$SERIAL" logcat -b crash -d
# Nach dem Lauf Demo-Systemleiste zurücksetzen:
adb -s "$SERIAL" shell am broadcast -a com.android.systemui.demo --es command exit
adb -s "$SERIAL" shell settings put global sysui_demo_allowed 0
adb -s "$SERIAL" emu kill
```

### Nur den Appbereich veröffentlichen

Für **diese** AVD-Konfiguration liegt der Appbereich bei `x=0..1079`, `y=63..1856`: nur die oberen/unteren 63 px entfernen. Mit dem vorhandenen JDK, ohne zusätzliche Bildbibliothek:

```bash
jshell -J-Djava.awt.headless=true <<'EOF'
import javax.imageio.ImageIO;
import java.io.File;
var raw = ImageIO.read(new File("/tmp/aufnahme.png"));
if (raw.getWidth() == 1080 && raw.getHeight() == 1920) {
    ImageIO.write(raw.getSubimage(0, 63, 1080, 1794), "png", new File("/tmp/aufnahme-app.png"));
} else {
    throw new IllegalArgumentException("Zuschnitt für diese Aufnahme neu bestimmen.");
}
/exit
EOF
```

Bei anderer Auflösung, Dichte oder Navigationsart die tatsächlichen System-Insetgrenzen neu bestimmen, nicht blind 63 px abschneiden. Jede Rohaufnahme und den Zuschnitt öffnen und auf Inhalt, Dialog-/IME-Reste, abgeschnittene Texte und vollständige App-Fußleisten prüfen; erst danach die Repository-Bilder ersetzen und die Fastlane-Kopien synchronisieren. Für Insets-Prüfungen die Rohaufnahme mit Systemleisten behalten. Nicht mehrere Screens zu einem künstlichen App-Bild zusammensetzen.

## Fastlane-Zuordnung

Unter `fastlane/metadata/android/en-US/images/phoneScreenshots/`:

| Fastlane | Quelle in diesem Verzeichnis |
|---|---|
| `01-session-overview.png` | `session-overview.png` |
| `02-in-session.png` | `in-session.png` |
| `03-edit-tracker.png` | `edit-tracker.png` |
| `04-settings.png` | `settings-menu.png` |
| `05-new-session-start.png` | `new-session-start.png` |
| `06-tracker-overview.png` | `tracker-overview.png` |
| `07-data-transfer.png` | `data-transfer-menu.png` |
| `08-overview-filter.png` | `overview-filter.png` |
| `09-session-timer.png` | `session-timer.png` |
| `10-field-configuration.png` | `field-configuration.png` |

## Abschlusschecks

- `./gradlew testDebugUnitTest assembleDebug` auch für die Detailergänzungen erfolgreich (Unit-Task UP-TO-DATE, App-Code unverändert); vorheriger frischer `testDebugUnitTest --rerun`: **179 Tests**, 0 Fehler, 0 übersprungen.
- Alle zwölf PNGs auf vollständige Dekodierung/CRC und 1080 × 1794 geprüft; jeder App-Pixel stimmt mit dem entsprechenden Rohaufnahmebereich überein. Zehn Fastlane-Kopien bytegleich, ursprüngliche neun Bilder unverändert, lokale Bild-/Dokumentlinks vorhanden, `git diff --check` sauber.
- Bestehender Gradle-Deprecation-Hinweis bleibt. Lint nicht erneut ausgeführt: keine Änderungen an App-Code, Android-Ressourcen, Manifest oder Gradle.

## Prüfumfang und Grenzen

Die Screenshots belegen nur den dargestellten UI-Stand dieser Konfiguration. Die für die Galerie zugeschnittenen Bilder sind kein Nachweis für korrekte OS-Insets; hierfür bleiben die Rohaufnahmen mit Systemleisten erforderlich. Der Lauf umfasst Navigation zu den dargestellten Screens, Import der Demo-Fixture, Trackerfilter mit Abbrechen/Apply/Chip-Entfernen, einen kurzen Timer-Start/Stop sowie das Öffnen der Feldkonfiguration ohne Wertänderungen. Es ist **kein vollständiger Geräte-/Accessibility-Smoke-Test**: API 23/35, TalkBack, Hardware-Tastatur, weitere Sprachen/Themes, große Schrift, IME/Cutout-/Navigationswechsel, Kalender-/Recreation-Fälle, Reorder-/Timer-Stresstests und große Datenbestände bleiben offen. Siehe [`../device-smoke.md`](../device-smoke.md).
