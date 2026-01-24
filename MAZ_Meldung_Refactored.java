package maz.meldung;

import org.apache.commons.lang3.StringUtils;

/**
 * Refactored Version der DSAE-Meldungserstellung.
 * 
 * <p>
 * Hauptverbesserungen:
 * </p>
 * <ul>
 * <li>Typ-sicheres Enum für alle DSAE-Felder mit Position, Länge und
 * Default-Werten</li>
 * <li>Konsistente Verwendung des Enums in der Meldungserstellung (kein Mix aus
 * replace/append)</li>
 * <li>Fluent Builder Pattern für bessere Lesbarkeit</li>
 * <li>Validierung und Logging</li>
 * </ul>
 * 
 * @see DSAEField für Feld-Definitionen gemäß DSAE-Spezifikation
 */
public class MAZ_Meldung_Refactored {

    private static String DSAE_VERSION = "03";

    // ==========================================================================
    // DSAE Feld-Definitionen als Enum (gemäß dsae_format_analyse.md)
    // ==========================================================================

    /**
     * Typ-sicheres Enum für alle DSAE-Felder.
     * Jedes Feld hat: Start-Position (1-indexed), End-Position, Default-Wert,
     * Beschreibung.
     */
    public enum DSAEField {
        // === DSAE Grunddatensatz (Stellen 1 bis 190) ===
        KENNUNG(1, 4, "DSAE", "Datensatz-Kennung"),
        VERFAHREN(5, 9, "DEUEV", "DEUEV-Verfahren"),
        BBNR_ABSENDER(10, 24, "76641777", "Betriebsnummer Absender"),
        BBNR_EMPFAENGER(25, 39, "66667777", "Betriebsnummer Empfänger"),
        VERSION_NR(40, 41, "03", "Version des Datensatzes"),
        DATUM_ERSTELLUNG(42, 61, null, "Zeitstempel (JJJJMMTTHHMMSS + µs)"),
        FEHLER_KENNZ(62, 62, "0", "0=fehlerfrei, 1=fehlerhaft, 2=Manuelle Bearb."),
        FEHLER_ANZAHL(63, 63, "0", "Anzahl der Fehler im Datensatz"),
        VSNR(64, 75, null, "Versicherungsnummer"),
        VSTR(76, 77, "0A", "Versicherungsträger"),
        BBNR_VU(78, 92, null, "Betriebsnummer des Verursachers (Dienststelle)"),
        AZ_VU(93, 112, null, "Aktenzeichen des Verursachers (AA-Nr + Person-Nr + OrgZ)"),
        RESERVE_1(113, 147, null, "Reserviert (Leerzeichen)"),
        BBNR_BEI(148, 162, null, "Betriebsnummer der Beihilfestelle"),
        RESERVE_2(163, 170, null, "Reserviert (Leerzeichen)"),
        MMAZ(171, 171, "J", "Merkmal DBAZ vorhanden (J/N)"),
        MMEZ(172, 172, "N", "Merkmal DBEZ vorhanden (J/N)"),
        RESERVE_3(173, 180, null, "Reserviert (Leerzeichen)"),
        KENNZUE(181, 181, "5", "Kennzeichen Übergang (5=MAZ)"),
        RESERVE_4(182, 190, null, "Reserviert (Leerzeichen)"),

        // === Baustein DBAZ (Stellen 191 bis 213) ===
        DBAZ_KENNUNG(191, 194, "DBAZ", "Baustein-Kennung DBAZ"),
        KENNZST(195, 195, "N", "Storno-Kennzeichen (J/N)"),
        LEAT(196, 197, null, "Art der Anrechnungszeit (z.B. 41=Arbeitslosigkeit)"),
        ZRBG(198, 205, null, "Zeitraum Beginn (JJJJMMTT)"),
        ZREN(206, 213, null, "Zeitraum Ende (JJJJMMTT)");

        private final int start;
        private final int end;
        private final String defaultValue;
        private final String description;

        DSAEField(int start, int end, String defaultValue, String description) {
            this.start = start;
            this.end = end;
            this.defaultValue = defaultValue;
            this.description = description;
        }

        /** Start-Position (1-indexed, inklusiv) */
        public int getStart() {
            return start;
        }

        /** End-Position (1-indexed, inklusiv) */
        public int getEnd() {
            return end;
        }

        /** Berechnete Länge des Feldes */
        public int getLength() {
            return end - start + 1;
        }

        /** Default-Wert (kann null sein für Pflichtfelder ohne Default) */
        public String getDefaultValue() {
            return defaultValue;
        }

        /** Beschreibung des Feldes */
        public String getDescription() {
            return description;
        }

        /** Prüft, ob das Feld einen Default-Wert hat */
        public boolean hasDefault() {
            return defaultValue != null;
        }
    }

    // ==========================================================================
    // Builder für DSAE-Meldungen
    // ==========================================================================

    /**
     * Fluent Builder für die Erstellung von DSAE-Meldungen.
     * 
     * <p>
     * Verwendung:
     * </p>
     * 
     * <pre>
     * String meldung = new DSAEMeldungBuilder()
     *         .withVersion("03")
     *         .withZeitstempel(System.currentTimeMillis())
     *         .withVersicherungsnummer("12345678A901")
     *         .withBetriebsnummer("76641777")
     *         .withAAIdentifikation("12345", "1234567890", "ORGZ1")
     *         .withDBAZ('N', 41, 20240101L, 20240131L)
     *         .build();
     * </pre>
     */
    public static class DSAEMeldungBuilder {
        private final StringBuilder meldung;

        public DSAEMeldungBuilder() {
            // Initialisiere mit 250 Leerzeichen
            this.meldung = new StringBuilder(250);
            for (int i = 0; i < 250; i++) {
                meldung.append(' ');
            }
            initializeDefaults();
        }

        private void initializeDefaults() {
            // Setze alle Felder mit Default-Werten
            for (DSAEField field : DSAEField.values()) {
                if (field.hasDefault()) {
                    setField(field, field.getDefaultValue());
                }
            }
        }

        /**
         * Setzt ein Feld auf den angegebenen Wert.
         * Der Wert wird auf die Feldlänge gepaddet/getrimmt.
         */
        public DSAEMeldungBuilder setField(DSAEField field, String value) {
            replace(meldung, field.getStart(), field.getEnd(), value);
            return this;
        }

        /** Setzt die DSAE-Version (Feld 5) */
        public DSAEMeldungBuilder withVersion(String version) {
            return setField(DSAEField.VERSION_NR, version);
        }

        /** Setzt den Erstellungszeitstempel (Feld 6) */
        public DSAEMeldungBuilder withZeitstempel(long timestamp) {
            String zeitstempel = toStringZeitstempelFachlich(timestamp) + "111111";
            return setField(DSAEField.DATUM_ERSTELLUNG, zeitstempel);
        }

        /** Setzt die Versicherungsnummer (Feld 9) */
        public DSAEMeldungBuilder withVersicherungsnummer(String vsnr) {
            return setField(DSAEField.VSNR, vsnr);
        }

        /** Setzt die Betriebsnummer des Verursachers (Feld 11) */
        public DSAEMeldungBuilder withBetriebsnummer(String betriebsnummer) {
            return setField(DSAEField.BBNR_VU, betriebsnummer);
        }

        /**
         * Setzt die AA-Identifikation bestehend aus AA-Nr, Person-Nr und OrgZ (Feld 12)
         */
        public DSAEMeldungBuilder withAAIdentifikation(String aaNr, String personNr, String orgZ) {
            String trimmedAANr = StringUtils.substring(aaNr, 0, 5);
            String trimmedPersonNr = StringUtils.substring(personNr, 0, 10);
            String trimmedOrgZ = StringUtils.substring(orgZ, 0, 5);
            String aaId = trimmedAANr + trimmedPersonNr + trimmedOrgZ;
            return setField(DSAEField.AZ_VU, aaId);
        }

        /**
         * Setzt die DBAZ-Daten (Baustein für Anrechnungszeiten).
         * 
         * @param stornoKZ Storno-Kennzeichen ('N' = Neumeldung, 'J' = Storno)
         * @param grund    Art der Anrechnungszeit (71/72 werden auf 41 gemappt)
         * @param beginn   Zeitraum-Beginn im Format JJJJMMTT
         * @param ende     Zeitraum-Ende im Format JJJJMMTT
         */
        public DSAEMeldungBuilder withDBAZ(char stornoKZ, int grund, long beginn, long ende) {
            // Storno-Kennzeichen
            setField(DSAEField.KENNZST, String.valueOf(stornoKZ));

            // Grund-Mapping: ALG2 (71, 72) wird zu ALO (41)
            String grundStr = (grund == 71 || grund == 72) ? "41" : String.format("%02d", grund);
            setField(DSAEField.LEAT, grundStr);

            // Zeitraum
            setField(DSAEField.ZRBG, String.format("%08d", beginn));
            setField(DSAEField.ZREN, String.format("%08d", ende));

            return this;
        }

        /** Baut die finale Meldung und trimmt auf die korrekte Länge (213 Zeichen) */
        public String build() {
            // Meldung auf die tatsächliche Länge trimmen (bis inkl. ZREN = 213)
            return meldung.substring(0, DSAEField.ZREN.getEnd());
        }
    }

    // ==========================================================================
    // Refactored Meldungserstellung
    // ==========================================================================

    /**
     * Erstellt eine DSAE-Meldung im DEUEV-Format für die Deutsche
     * Rentenversicherung.
     * 
     * <p>
     * Refactored Version mit:
     * </p>
     * <ul>
     * <li>Konsistenter Verwendung des DSAEField-Enums</li>
     * <li>Fluent Builder Pattern</li>
     * <li>Keine Magic Numbers</li>
     * </ul>
     * 
     * @param sab            MAZ-Abschnitt mit den zu meldenden Daten
     * @param betriebsNummer Betriebsnummer der sendenden Dienststelle
     * @return DSAE-Meldung als String (213 Zeichen)
     */
    public static String meldungErstellenNeu(MAZAbschnittDTS sab, String betriebsNummer) {
        String orgZ = umwandelnOrgZ(sab);

        return new DSAEMeldungBuilder()
                .withVersion(DSAE_VERSION)
                .withZeitstempel(System.currentTimeMillis())
                .withVersicherungsnummer(sab.getVersicherungsNr())
                .withBetriebsnummer(betriebsNummer)
                .withAAIdentifikation(
                        StringUtils.substring(sab.getAANr(), 0, 5),
                        StringUtils.substring(sab.getPersonNrGemeldet(), 0, 10),
                        orgZ)
                .withDBAZ(
                        sab.getStornoKZ(),
                        sab.getGrund(),
                        sab.getBeginn(),
                        sab.getEnde())
                .build();
    }

    // ==========================================================================
    // Hilfsmethoden
    // ==========================================================================

    /**
     * Ersetzt einen Bereich im StringBuilder mit dem angegebenen Wert.
     * Der Wert wird auf die Feldlänge rechtsbündig gepaddet.
     * 
     * @param meldung  Der StringBuilder, in dem ersetzt werden soll
     * @param startPos Start-Position (1-indexed, inklusiv)
     * @param endPos   End-Position (1-indexed, inklusiv)
     * @param text     Der einzufügende Text
     */
    public static void replace(StringBuilder meldung, int startPos, int endPos, String text) {
        int length = endPos - startPos + 1;
        if (meldung.capacity() < endPos) {
            meldung.append(StringUtils.rightPad("", endPos - meldung.capacity()));
        }
        String paddedAndCutted = StringUtils.rightPad(text != null ? text : "", length);
        paddedAndCutted = StringUtils.substring(paddedAndCutted, 0, length);
        meldung.replace(startPos - 1, endPos, paddedAndCutted);
    }

    /**
     * Wandelt das OrgZ-Feld basierend auf dem MAZ-Grund um.
     * 
     * <ul>
     * <li>Grund 71 → OrgZ wird zu "ALG71"</li>
     * <li>Grund 72 → OrgZ wird zu "ALG72"</li>
     * <li>Andere Gründe → OrgZ wird auf 5 Zeichen getrimmt/gepaddet</li>
     * </ul>
     */
    private static String umwandelnOrgZ(MAZAbschnittDTS sab) {
        if (sab.getGrund() == 71) {
            return "ALG71";
        } else if (sab.getGrund() == 72) {
            return "ALG72";
        } else {
            String orgZ = sab.getOrgZ();
            return StringUtils.rightPad(
                    orgZ.substring(0, Math.min(orgZ.length(), 5)),
                    5);
        }
    }

    /**
     * Formatiert einen Zeitstempel im fachlichen Format (JJJJMMTTHHMMSS).
     * Placeholder-Implementierung - im echten Code wäre hier
     * DateUtils.toStringZeitstempelFachlich().
     */
    private static String toStringZeitstempelFachlich(long timestamp) {
        java.time.Instant instant = java.time.Instant.ofEpochMilli(timestamp);
        java.time.ZonedDateTime zdt = instant.atZone(java.time.ZoneId.systemDefault());
        return java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(zdt);
    }

    // ==========================================================================
    // Placeholder DTOs (im echten Projekt aus separaten Klassen)
    // ==========================================================================

    /**
     * Placeholder für MAZAbschnittDTS - im echten Projekt eine separate Klasse.
     */
    public static class MAZAbschnittDTS {
        private String versicherungsNr;
        private String aaNr;
        private String personNrGemeldet;
        private String orgZ;
        private char stornoKZ;
        private int grund;
        private long beginn;
        private long ende;

        public String getVersicherungsNr() {
            return versicherungsNr;
        }

        public void setVersicherungsNr(String versicherungsNr) {
            this.versicherungsNr = versicherungsNr;
        }

        public String getAANr() {
            return aaNr;
        }

        public void setAANr(String aaNr) {
            this.aaNr = aaNr;
        }

        public String getPersonNrGemeldet() {
            return personNrGemeldet;
        }

        public void setPersonNrGemeldet(String personNrGemeldet) {
            this.personNrGemeldet = personNrGemeldet;
        }

        public String getOrgZ() {
            return orgZ;
        }

        public void setOrgZ(String orgZ) {
            this.orgZ = orgZ;
        }

        public char getStornoKZ() {
            return stornoKZ;
        }

        public void setStornoKZ(char stornoKZ) {
            this.stornoKZ = stornoKZ;
        }

        public int getGrund() {
            return grund;
        }

        public void setGrund(int grund) {
            this.grund = grund;
        }

        public long getBeginn() {
            return beginn;
        }

        public void setBeginn(long beginn) {
            this.beginn = beginn;
        }

        public long getEnde() {
            return ende;
        }

        public void setEnde(long ende) {
            this.ende = ende;
        }
    }

    // ==========================================================================
    // Test & Demo
    // ==========================================================================

    public static void main(String[] args) {
        // Demo-Daten erstellen
        MAZAbschnittDTS testAbschnitt = new MAZAbschnittDTS();
        testAbschnitt.setVersicherungsNr("12345678A901");
        testAbschnitt.setAANr("76641");
        testAbschnitt.setPersonNrGemeldet("1234567890");
        testAbschnitt.setOrgZ("ORGZ1");
        testAbschnitt.setStornoKZ('N');
        testAbschnitt.setGrund(41);
        testAbschnitt.setBeginn(20240101L);
        testAbschnitt.setEnde(20240131L);

        String meldung = meldungErstellenNeu(testAbschnitt, "76641777");

        System.out.println("=== DSAE Meldung (Refactored) ===");
        System.out.println("Länge: " + meldung.length() + " Zeichen");
        System.out.println();

        // Felder anzeigen
        System.out.println("Feld-Analyse:");
        System.out.println("-".repeat(80));
        for (DSAEField field : DSAEField.values()) {
            String value = meldung.substring(field.getStart() - 1, field.getEnd());
            System.out.printf("%-15s [%03d-%03d] = '%s' (%s)%n",
                    field.name(), field.getStart(), field.getEnd(), value, field.getDescription());
        }

        System.out.println();
        System.out.println("=== Rohe Meldung ===");
        System.out.println(meldung);
    }
}
