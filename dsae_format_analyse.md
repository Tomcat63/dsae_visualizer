# DSAE-Meldungsformat: Offizielle Spezifikation (Stand 2025)

Basierend auf der Analyse von `DATENSATZ_DSAE_13_03_2025.pdf`.

## Architektur der Meldung

Eine DSAE-Meldung besteht aus einem obligatorischen **Grunddatensatz** und einem oder mehreren optionalen **Datenbausteinen**.

| Modul | Beschreibung | Länge | Kennung |
|-------|--------------|-------|---------|
| **DSAE-Grunddatensatz** | Basisdaten (VSNR, Zeitstempel, Absender) | 190 | `DSAE` |
| **Baustein DBAZ** | Anrechnungszeiten (Arbeitslosigkeit, MAZ) | 23 | `DBAZ` |
| **Baustein DBEZ** | Entgeltersatzleistungszeiten (Krankengeld) | 41 | `DBEZ` |

---

## 1. DSAE Grunddatensatz (Stellen 1 bis 190)

| Stellen | Länge | Typ | M/K | Feldbezeichnung  | Inhalt / Bedeutung                       |
| ---     | ---   | --- | --  | ---              | ---                                      |
| 001-004 | 4     | an  | M   | KENNUNG          | Festwert "DSAE"                          |
| 005-009 | 5     | an  | M   | VERFAHREN        | Festwert "DEUEV"                         |
| 010-024 | 15    | an  | M   | BBNR-ABSENDER    | Betriebsnummer des Absenders             |
| 025-039 | 15    | an  | M   | BBNR-EMPFÄNGER   | Betriebsnummer des Empfängers            |
| 040-041 | 2     | n   | M   | VERSION-NR       | Versionsnummer des Datensatzes           |
| 042-061 | 20    | n   | M   | DATUM-ERSTELLUNG | Zeitstempel (JJJJMMTT HHMMSS msmmsms)    |
| 062-062 | 1     | n   | M   | FEHLER-KENNZ     | 0=fehlerfrei, 1=fehlerhaft, 2=Manuelle Bearb. |
| 063-063 | 1     | n   | M   | FEHLER-ANZAHL    | Anzahl der Fehler im Datensatz           |
| 064-075 | 12    | an  | M   | VSNR             | Versicherungsnummer                      |
| 076-077 | 2     | an  | M   | VSTR             | Versicherungsträger                      |
| 078-092 | 15    | an  | M   | BBNR-VU          | Betriebsnummer des Verursachers          |
| 093-112 | 20    | an  | m   | AZ-VU            | Aktenzeichen des Verursachers            |
| 113-147 | 35    | an  | M   | RESERVE          | Grundstellung (Leerzeichen)              |
| 148-162 | 15    | an  | K   | BBNR-BEI         | Betriebsnummer der Beihilfestelle        |
| 163-170 | 8     | an  | M   | RESERVE          | Grundstellung (Leerzeichen)              |
| 171-171 | 1     | an  | M   | MMAZ             | Merkmal DBAZ vorhanden (J=ja, N=nein)    |
| 172-172 | 1     | an  | M   | MMEZ             | Merkmal DBEZ vorhanden (J=ja, N=nein)    |
| 173-180 | 8     | an  | M   | RESERVE          | Grundstellung (Leerzeichen)              |
| 181-181 | 1     | an  | M   | KENNZUE          | Kennz. Übergang (z.B. 5=MAZ)             |
| 182-190 | 9     | an  | M   | RESERVE          | Grundstellung (Leerzeichen)              |

---

## 2. Datenbaustein DBAZ - Anrechnungszeiten (Position 191+)

Dieser Baustein wird von der Java-Klasse `RvMeldungJobServlet` verwendet.

| Stellen | Länge | Typ | M/K | Feldbezeichnung | Inhalt / Bedeutung                        |
|  ---    | ---   | --- | --- | ---             | ---                                       | 
| 191-194 | 4     | an  | M   | KENNUNG         | Festwert "DBAZ"                           |
| 195-195 | 1     | an  | M   | KENNZST         | Kennzeichen Storno (J/N)                  |
| 196-197 | 2     | n   | M   | LEAT            | Art der Anrechnungszeit (z.B. 41=Arbeitslosigkeit) |
| 198-205 | 8     | n   | M   | ZRBG            | Zeitraum Beginn (JJJJMMTT)                |
| 206-213 | 8     | n   | M   | ZREN            | Zeitraum Ende (JJJJMMTT)                  |

---

## Mapping der Java-Klasse auf die Spezifikation

Die Java-Klasse implementiert eine Kombination aus Grunddatensatz und DBAZ-Baustein:

1. **Stellen 1-190**: Grunddatensatz
   - Feld `VERSION-NR` (40-41) wird dynamisch gesetzt (Standard `03`).
   - Feld `DATUM-ERSTELLUNG` (42-61) wird mit `JJJJMMTTHHMMSS` + `111111` belegt.
   - `MMAZ` (171) wird auf `J` gesetzt, da der DBAZ-Baustein folgt.
   - `KENNZUE` (181) wird auf `5` (MAZ) gesetzt.
   
2. **Stellen 191-213**: Baustein DBAZ
   - Startet bei Position 191 (im Code durch `replace(meldung, 191, 194, "DBAZ")`).
   - `LEAT` (Art der Anrechnungszeit) wird gemappt (71/72 -> 41).

> [!TIP]
> Die offizielle Spezifikation zeigt, dass der Datensatz flexibel ist. Wenn `MMEZ` (172) auf `J` stünde, müsste noch ein Baustein vom Typ `DBEZ` folgen.

---

## Validierungsregeln aus dem PDF

- **VSNR (64-75)**: Muss formal korrekt sein (Prüfziffer).
- **Zeitraum (198-213)**: Beginn darf nicht nach Ende liegen.
- **Betriebsnummern (10-24, 25-39, 78-92)**: Müssen gültige Betriebsnummern sein.
- **Fehler-Kennzeichen (62)**: Sollte bei korrekter Erstellung standardmäßig `0` sein.
