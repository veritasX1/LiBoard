<p align="center">
  <img src="docs/bilder/symbol.svg" width="112" alt="">
</p>

<h1 align="center">LiBoard</h1>

<p align="center">
  <b>Eine Android-Tastatur im Stil der iPhone-Tastatur.</b><br>
  Android · offline · ohne Internetberechtigung · Fork von HeliBoard · GPL-3.0<br>
  <a href="https://lisoftware.de/liboard/">lisoftware.de/liboard</a>
</p>

<p align="center">
  <a href="https://github.com/veritasX1/LiBoard/releases/download/v0.1.14/LiBoard-0.1.14.apk"><b>⬇ APK herunterladen</b></a> · Android · Version 0.1.14<br>
  <sub>SHA-256 78ad1aa5ab54e419f88bd1133fb52b9cbb8bc4fb5e2948b18480bf2c00bfb806</sub><br>
  <sub><a href="https://github.com/veritasX1/LiBoard/releases">alle Versionen</a> · auch auf <a href="https://lisoftware.de/liboard/">lisoftware.de/liboard</a></sub>
</p>

<p align="center">
  <img src="docs/bilder/01-abc.png" width="200" alt="LiBoard mit Buchstaben, Vorschlagsleiste mit „Fertig“ und der unteren Reihe 123 · Emoji · Leerzeichen · Suchen">
  <img src="docs/bilder/02-num.png" width="200" alt="Zahlen und Zeichen auf der 123-Seite">
  <img src="docs/bilder/03-sym.png" width="200" alt="Weitere Zeichen auf der #+=-Seite">
  <img src="docs/bilder/04-popup_a.png" width="200" alt="Varianten von „a“ beim langen Drücken">
</p>

<p align="center">
  <img src="docs/bilder/05-emoji.png" width="200" alt="Emoji mit Suche">
  <img src="docs/bilder/06-settings.png" width="200" alt="Einstellungen im Stil der iPhone-Einstellungen">
  <img src="docs/bilder/07-trackpad.png" width="200" alt="Trackpad-Modus: die Tasten sind blass, der Cursor wird mit dem Finger bewegt">
</p>

## Was LiBoard kann

Wer vom iPhone kommt, vermisst oft die Tastatur am meisten. LiBoard übernimmt Aufbau und Bedienung der iPhone-Tastatur.

- **Die vertraute Anordnung:** Buchstaben, Zahlen und Zeichen liegen dort, wo du sie vom iPhone kennst, mit 123- und #+=-Seite und den Varianten beim langen Drücken. Hell und dunkel.
- **Leertaste als Trackpad:** Leertaste halten, dann schiebt dein Finger den Cursor durch den Text, auch über mehrere Zeilen.
- **Ohne Systemleiste:** Unter der Tastatur stehen keine Android-Knöpfe mehr. „Fertig“ oben rechts schließt die Tastatur.
- **Deutsch und Englisch** gleichzeitig, ohne Umschalten.
- **Emoji mit Suche:** alle Kategorien in einem Band, Hautfarben per langem Druck.
- **Hoch- und Tiefstellen** (x², x₂) auf Wunsch in der Vorschlagsleiste.
- **Tipp-Test:** misst Fehlerquote, Korrekturen und Tempo. Die Ergebnisse bleiben auf dem Handy.
- **Farben:** 7 Farbkombinationen und 244 Paletten, jede mit Vorschau. Ab Werk bleibt alles, wie es ist.
- **Einstellungen** mit gruppierten Listen und großen Titeln wie am iPhone.

## Datenschutz

Eine Tastatur bekommt alles mit, was du tippst, auch Passwörter. LiBoard hat deshalb **keinen Internetzugang**.
Nichts davon kann dein Handy verlassen. Die Sammelfunktion für Wischeingaben aus HeliBoard ist entfernt.
Wörterbücher, Lernen und Tipp-Test bleiben auf dem Gerät. Ausführlich: [Datenschutz bei LiBoard](docs/DATENSCHUTZ.md), [Transparenzbericht 0.1.14](docs/TRANSPARENZ-0.1.14.md).

## Grundsätze

Alle Li-Apps folgen demselben Kompass:

- **Privatsphäre:** Deine Daten bleiben auf deinem Gerät oder deinem eigenen Server.
- **Kontrolle:** Jede Funktion lässt sich abschalten, nichts geschieht ungefragt.
- **Einfachheit:** Bedienung nach Apples Human Interface Guidelines.
- **Kostenlos für immer:** keine Käufe, keine Abos, keine Werbung, keine Telemetrie.

## Laden

- **F-Droid:** Paketquelle mit QR-Code auf [lisoftware.de/liboard](https://lisoftware.de/liboard/) hinzufügen, dann kommen Updates automatisch.
- **APK:** unter [Releases](https://github.com/veritasX1/LiBoard/releases) oder auf der Website.

Danach: Einstellungen → System → Tastatur → LiBoard aktivieren.

## Bauen

Braucht [LiMaterial](https://github.com/veritasX1/LiMaterial) und [LiChat](https://github.com/veritasX1/LiChat) als Nachbarordner
(`../LiMaterial`, `../LiChat`); aus LiChat kommen nur die gemeinsamen Farben (`shared/farben`).

```sh
./gradlew assembleRelease
```

## Herkunft und Lizenz

LiBoard ist ein Fork von **[HeliBoard](https://github.com/HeliBorg/HeliBoard)** (Helium314 und Mitwirkende), das wiederum
auf OpenBoard und der AOSP-Tastatur aufbaut. Ohne diese Arbeit gäbe es LiBoard nicht – danke! Das ursprüngliche README
liegt unter [docs/HELIBOARD-README.md](docs/HELIBOARD-README.md).

GNU General Public License, Version 3 ([LICENSE](LICENSE)). Einzelne Teile stehen unter weiteren freien Lizenzen, wie in HeliBoard angegeben.
Die Farbpaletten unter „Weitere Farben“ sind aus denen des GNOME-Terminals [Ptyxis](https://gitlab.gnome.org/chergert/ptyxis) umgerechnet (GPL-3.0-or-later).

---

LiBoard ist ein privates, nichtkommerzielles Projekt von LiSoftware und steht in keiner Verbindung zu Apple Inc. oder Google.
Genannte Namen gehören ihren Inhabern. Es werden keine Grafiken oder Schriften von Apple mitgeliefert.
Alle Bilder zeigen erfundene Beispieldaten.
