# LiBoard 0.1.14 (Beta) – Transparenzbericht

> Stand 26.12.2026. Geprüfte Fassung: `LiBoard-0.1.14.apk`, versionCode 16, SHA-256 78ad1aa5ab54e419f88bd1133fb52b9cbb8bc4fb5e2948b18480bf2c00bfb806, Signatur-Zertifikat SHA-256 fdf9c1947bb6b0b5d571ccac64b3bc1ae7ab3367a38dc0927f9d42bcdb1f946a.

Dieser Bericht zeigt, was die Tastatur mit dem Netz macht, welche Rechte sie hat, was sie speichert und woraus sie besteht.

## 1. Kurz gesagt

- **LiBoard hat keinen Internetzugang.** Ohne INTERNET-Berechtigung lässt Android keine Verbindung zu. Was du tippst, kann dein Gerät über LiBoard nicht verlassen.
- Keine Werbung, keine Käufe, keine Abos, kein Konto.
- Keine Tracker, keine Statistik. Absturzberichte bleiben auf dem Gerät und werden nie gesendet.
- Keine Cloud-Sicherung, keine Übertragung beim Gerätewechsel.
- Keine KI, kein Modell.

## 2. Neu: Die Sammelfunktion von HeliBoard ist entfernt

LiBoard baut auf HeliBoard auf. HeliBoard kann auf Wunsch Wischeingaben sammeln, die man für die Forschung an der Wischerkennung spenden kann. **LiBoard hat im Hintergrund nie Eingaben gesammelt.** Dieser Teil war in jeder veröffentlichten Fassung fest abgeschaltet, auch in 0.1.0.

Eine Ausnahme gehört dazu: In 0.1.0 (3. bis 8. Oktober 2026) gab es noch HeliBoards Seite für die freiwillige Spende. Wer selbst eine Wischbibliothek nachgeladen hatte, bekam in den Einstellungen eine Einladung dazu und konnte dort Übungswörter wischen. Senden konnte LiBoard sie nicht, dafür hätte man die Datei selbst weitergeben müssen. Seit 0.1.1 gibt es diese Seite nicht mehr.

Übrig geblieben waren aber Reste dieses Programmteils. Einer davon war sichtbar: Nach einem Farbwechsel konnte unten links in der Tastatur kurz ein roter Punkt stehen. Er war nur als Anzeige für das Sammeln gedacht und bedeutete nicht, dass etwas mitgeschnitten wird. Weil er genau so aussah, ist jetzt alles weg:

- die Anzeige, die beiden Tasten, die Einstellungen und der Zwischenspeicher,
- die Datenbanktabelle. Beim Update wird sie gelöscht, samt möglicher Übungswörter aus 0.1.0. Der Zwischenablage-Verlauf bleibt erhalten.

Nachweis: Im Programmcode der veröffentlichten APK kommen die Namen dieser Teile nicht mehr vor. Ein Test im Quelltext (`NoGatheringTest`) prüft, dass die alte Tabelle und alte Einstellungen beim Update verschwinden.

## 3. Netzverbindungen

**Keine.** In der APK stehen Webadressen nur als Text (HeliBoard-Projekt und Lizenz auf GitHub, Hinweise in Bibliotheken).

## 4. Berechtigungen

| Berechtigung | Wozu | Wann gefragt |
|---|---|---|
| READ_USER_DICTIONARY, WRITE_USER_DICTIONARY | eigene Wörter und Textersetzungen im Android-Benutzerwörterbuch | – |
| READ_CONTACTS | Namen aus deinen Kontakten als Vorschläge | nur wenn du „Namen aus Kontakten“ einschaltest (ab Werk aus) |
| VIBRATE | spürbarer Tastendruck | – |
| RECEIVE_BOOT_COMPLETED | Tastatur nach einem Neustart bereit machen | – |

**Nicht** angefordert: Internet, Standort, Kamera, Mikrofon, Telefon, Konten, Speicher und Fotos. Gegenüber 0.1.1 ist keine Berechtigung dazugekommen.

Android-Backup ist aus (`allowBackup=false`). Der Datei-Anbieter der Zwischenablage ist von außen nicht erreichbar.

## 5. Was LiBoard speichert

Alles bleibt auf dem Gerät und lässt sich löschen. Die vollständige Liste steht in [Datenschutz bei LiBoard](DATENSCHUTZ.md). Neu ist nur die gewählte Farbkombination, sie gehört zu den Einstellungen. Der Zwischenablage-Verlauf ist weiterhin ab Werk aus.

## 6. Bibliotheken

- **HeliBoard** (GPL-3.0), das auf OpenBoard und der AOSP-Tastatur beruht
- Android Jetpack und Compose (BOM 2025.11.01, Material 3, Navigation 2.9.8), AndroidX Core, RecyclerView, ViewPager2 und Autofill (Apache-2.0)
- kotlinx-serialization 1.11.0, Reorderable 3.1.0, ColorPicker-Compose 1.1.3 (Apache-2.0)
- [LiMaterial](https://github.com/veritasX1/LiMaterial) für die Bewegungen der Einstellungen (GPL-3.0)
- Neu: 7 Farbkombinationen aus [LiChat](https://github.com/veritasX1/LiChat) und 244 Paletten, umgerechnet aus denen des GNOME-Terminals [Ptyxis](https://gitlab.gnome.org/chergert/ptyxis) (GPL-3.0-or-later). Sie sind eine Datei in der App und werden nicht nachgeladen.

Eine Seite in der App mit allen Lizenztexten fehlt noch.

## 7. Tracker und KI

Eine Suche in der veröffentlichten APK nach 28 Namen bekannter Tracker-, Absturzmelde- und KI-Bibliotheken fand keine davon. Es gibt keine Modelldateien. Die Wörterbücher (.dict) sind Wortlisten, keine Modelle.

## 8. Wie geprüft wurde

Berechtigungen, Komponenten, Webadressen und Bibliotheksnamen sind an der veröffentlichten APK ausgelesen. Update von 0.1.13, Farbwechsel und Tippen wurden im Emulator (Android 16) und auf einem Handy ausprobiert.
