# Datenschutz bei LiBoard

Stand: 26. Dezember 2026 · gilt für LiBoard 0.1 und neuer · [English below](#privacy-at-liboard)

LiBoard ist eine Tastatur. Eine Tastatur bekommt alles mit, was du tippst, auch Passwörter. Deshalb ist LiBoard so gebaut, dass nichts davon dein Gerät verlassen kann.

## Kurz gesagt

- **Kein Internetzugang.** LiBoard hat keine Internet-Berechtigung. Android lässt die App deshalb keine Verbindung aufbauen, weder zu uns noch zu sonst jemandem.
- **Keine Konten, keine Werbung, keine Statistik.** Es gibt keine Anmeldung, keine Tracker und keine Absturzberichte, die irgendwohin gesendet werden.
- **Keine Cloud-Sicherung.** Android darf die Daten von LiBoard weder in eine Cloud-Sicherung noch beim Gerätewechsel auf ein anderes Gerät übertragen.
- **Alles bleibt auf dem Gerät** und lässt sich jederzeit löschen.

## Was LiBoard auf deinem Gerät speichert

| Daten | Wozu | Ab Werk |
|---|---|---|
| Gelernte Wörter | bessere Vorschläge beim Tippen („Aus meinen Eingaben lernen“) | an |
| Eigene Wörter und Textersetzungen | im Android-Benutzerwörterbuch, das du selbst pflegst | an |
| Zuletzt benutzte Emoji | schneller Zugriff in der Emoji-Auswahl | an |
| Einstellungen | dein Aussehen und Verhalten der Tastatur | an |
| Ergebnisse des Tipp-Tests | Vergleich mit deiner bisherigen Tastatur | nur wenn du ihn machst |
| Zwischenablage-Vorschläge | zuletzt Kopiertes als Vorschlag | aus |
| Namen aus deinen Kontakten | Namen als Vorschläge | aus, Android fragt beim Einschalten |
| Namen installierter Apps | App-Namen als Vorschläge | aus |
| Zwischenablage-Verlauf | Kopiertes erneut einfügen; Einträge verfallen nach der eingestellten Zeit (ab Werk 10 Minuten) und werden auch beim Start aufgeräumt. Was die kopierende App als vertraulich kennzeichnet, wird nie gespeichert, ebenso nichts, während ein Passwortfeld aktiv ist. | aus |

Getippter Text selbst wird nicht gespeichert, nur die Wörter, die LiBoard für Vorschläge lernt. Mit diesem Stand schaltet LiBoard den Zwischenablage-Verlauf einmalig aus und löscht alles, was dort lag, auch Angeheftetes. Früher war er ab Werk an, ohne dass jemand das gewählt hatte.

**Absturzprotokolle:** Stürzt LiBoard ab, schreibt es einen Bericht in den eigenen Ordner der App auf dem Gerät. Beim nächsten Öffnen der Einstellungen fragt LiBoard, ob du ihn als Datei speichern oder löschen willst. Gesendet wird er nie.

## Berechtigungen

| Berechtigung | Wozu |
|---|---|
| Benutzerwörterbuch lesen und schreiben | deine eigenen Wörter und Textersetzungen |
| Kontakte lesen | nur wenn du „Namen aus Kontakten“ einschaltest |
| Vibration | Rückmeldung beim Tippen |
| Nach dem Start ausführen | nach einem Neustart oder Update die Tastatur bereitstellen |

Eine Internet-Berechtigung gibt es nicht. Du kannst das selbst prüfen: Einstellungen → Apps → LiBoard → Berechtigungen, oder im Quelltext in `app/src/main/AndroidManifest.xml`.

## Löschen

- **Gelernte Wörter:** Einstellungen von LiBoard → Textkorrektur → „Tastaturwörterbuch zurücksetzen“. Wer gar nicht lernen lassen will, schaltet dort „Aus meinen Eingaben lernen“ aus.
- **Alles:** Android-Einstellungen → Apps → LiBoard → Speicher → „Daten löschen“, oder LiBoard deinstallieren.

## Sicherung auf eigenen Wunsch

In den Einstellungen gibt es „Sichern und Wiederherstellen“. Damit schreibst du deine Einstellungen und Wörterbücher in eine Datei, die du selbst auswählst. LiBoard sendet diese Datei nirgendwohin. Wo du sie ablegst, entscheidest du.

## Herkunft

LiBoard ist ein Fork von [HeliBoard](https://github.com/HeliBorg/HeliBoard). Die freiwillige Spende von Gestendaten, die es in HeliBoard gibt, ist in LiBoard entfernt. Im Hintergrund hat LiBoard nie Eingaben gesammelt. Nur in 0.1.0 (Oktober 2026) gab es noch HeliBoards Seite für eine freiwillige Spende, und zwar für alle, die selbst eine Wischbibliothek nachgeladen hatten. Mit 0.1.14 ist auch der restliche Programmteil weg: die Anzeige, die Tasten, die Einstellungen und die Datenbanktabelle.

## Wer dahintersteht

LiBoard ist ein privates, nichtkommerzielles Projekt von LiSoftware aus Schleswig-Holstein. Fragen und Hinweise gern über den [Issue-Tracker auf GitHub](https://github.com/veritasX1/LiBoard/issues).

---

# Privacy at LiBoard

As of 26 December 2026 · applies to LiBoard 0.1 and later

LiBoard is a keyboard. A keyboard sees everything you type, passwords included. That is why LiBoard is built so that none of it can leave your device.

## In short

- **No internet access.** LiBoard has no internet permission, so Android does not let it connect anywhere, neither to us nor to anyone else.
- **No accounts, no ads, no analytics.** There is no sign-in, no tracker and no crash report sent anywhere.
- **No cloud backup.** Android may neither back up LiBoard's data to the cloud nor transfer it to a new device.
- **Everything stays on the device** and can be deleted at any time.

## What LiBoard stores on your device

| Data | Purpose | By default |
|---|---|---|
| Learned words | better suggestions while typing (“Learn from My Typing”) | on |
| Your own words and text replacements | in Android's user dictionary, which you maintain | on |
| Recently used emoji | quick access in the emoji picker | on |
| Settings | how the keyboard looks and behaves | on |
| Typing test results | comparison with your previous keyboard | only if you take it |
| Clipboard suggestions | recently copied text as a suggestion | off |
| Names from your contacts | names as suggestions | off, Android asks when you turn it on |
| Names of installed apps | app names as suggestions | off |
| Clipboard history | paste copied items again; entries expire after the set time (10 minutes by default) and are also cleared at start. Anything the copying app marks as sensitive is never stored, nor anything while a password field is active. | off |

Typed text itself is not stored, only the words LiBoard learns for suggestions. With this version LiBoard switches the clipboard history off once and deletes everything stored in it, pinned items too. It used to be on by default without anyone choosing it.

**Crash reports:** if LiBoard crashes, it writes a report into the app's own folder on the device. The next time you open the settings, LiBoard asks whether to save it as a file or delete it. It is never sent.

## Permissions

| Permission | Purpose |
|---|---|
| Read and write the user dictionary | your own words and text replacements |
| Read contacts | only if you turn on “Names from contacts” |
| Vibrate | feedback while typing |
| Run at startup | make the keyboard ready after a restart or update |

There is no internet permission. You can check this yourself: Settings → Apps → LiBoard → Permissions, or in the source code in `app/src/main/AndroidManifest.xml`.

## Deleting

- **Learned words:** LiBoard settings → Text Correction → “Reset Keyboard Dictionary”. To stop learning altogether, turn off “Learn from My Typing” there.
- **Everything:** Android settings → Apps → LiBoard → Storage → “Clear data”, or uninstall LiBoard.

## Backup if you want it

The settings offer “Backup and restore”. It writes your settings and dictionaries to a file you choose. LiBoard does not send this file anywhere; where you keep it is up to you.

## Origin

LiBoard is a fork of [HeliBoard](https://github.com/HeliBorg/HeliBoard). HeliBoard's optional gesture data donation has been removed from LiBoard. LiBoard has never gathered input in the background. Only 0.1.0 (October 2026) still had HeliBoard's page for a voluntary donation, for those who had loaded a gesture typing library themselves. With 0.1.14 the remaining code is gone as well: the indicator, the keys, the settings and the database table.

## Who is behind it

LiBoard is a private, non-commercial project by LiSoftware from Schleswig-Holstein, Germany. Questions and feedback are welcome via the [issue tracker on GitHub](https://github.com/veritasX1/LiBoard/issues).
