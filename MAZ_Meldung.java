public class RvMeldungJobServlet extends BatchJob {

    @EJB
    private MAZServiceLocal mazService;

    @EJB
    BatchesMAZServiceLocal batchesMAZLocal;

    @EJB
    private DienststellenServiceRemote dienststellenService;

    private static String DSAE_VERSION = "03";

    private static final Log LOG = LogFactory.getLog(RvMeldungJobServlet.class);

    @ProcessItem(job = "RvMeldungJob")
    public RvMeldungMitParameternTO rvMeldung(MAZAbschnittDTS abschnitt) {
        MAZAbschnittDTS meldenMazAnRv = batchesMAZLocal.meldenMazAnRv(abschnitt);

        // beantragte VSNR ist noch nicht verhanden / wurde noch nicht eingearbeitet oder
        // Wenn z.B. vor mehr als 182 Tagen bescheinigt wurde oder das Alter nicht zum Grund passt
        if (meldenMazAnRv == null) {
            return null;
        }

        // Meldung erstellen
        Erweiterte_DienststelleninformationenTO dstInfo =
                dienststellenService.lesenDienststelleninformation(meldenMazAnRv.getMAZAbschnitt().getAANrTK());
        String betriebsnummer = dstInfo.getT_Betriebsnummer();
        if (betriebsnummer == null) {
            betriebsnummer = "76641777"; // Unbekannte SendeBetriebsnr zu einer AA : Defaultwert: ---> 76641777)
        }

        String meldungContentNeu = meldungErstellenNeu(abschnitt, betriebsnummer);

        RvMeldungMitParameternTO result = new RvMeldungMitParameternTO();
        result.setMAZAbschnittDTS(meldenMazAnRv);
        result.setDsae(meldungContentNeu);
        return result;
    }

    @ProvideItems(job = "RvMeldungJob")
    public List<MAZAbschnittDTS> provider(Properties properties) {
        String versionDSAE = properties.getProperty("DsaeVersion");
        DSAE_VERSION = "02";
        if (versionDSAE != null && versionDSAE.length() == 2) {
            DSAE_VERSION = properties.getProperty("DsaeVersion");
        }

        MAZAbschnittDTS suchkriterien = new MAZAbschnittDTS();
        suchkriterien.setStatus(TK_MAZ_Status_DS.ENUM.BescheinigtDruckErfolgt.getCode());
        suchkriterien.setStornoKZ('N');
        List<MAZAbschnittDTS> abschnitte = mazService.suchenMAZAbschnittFuerBatches(suchkriterien);

        filterAbschnitteStatusDatumKleiner28Tage(abschnitte);

        suchkriterien = new MAZAbschnittDTS();
        suchkriterien.setStatus(TK_MAZ_Status_DS.ENUM.UebertragenanRV.getCode());
        suchkriterien.setStornoKZ('J');
        abschnitte.addAll(mazService.suchenMAZAbschnittFuerBatches(suchkriterien));

        return abschnitte;
    }

    private void filterAbschnitteStatusDatumKleiner28Tage(List<MAZAbschnittDTS> abschnitte) {
        long vor28 = DateUtils.addToDatumDS(DateUtils.todayAsDatumDSLong(), 0, 0, -28);
        for (Iterator<MAZAbschnittDTS> iterator = abschnitte.iterator(); iterator.hasNext(); ) {
            MAZAbschnittDTS abschnitt = iterator.next();
            if (abschnitt.getStatusDatum() >= vor28) {
                iterator.remove();
            }
        }
    }

    public static String meldungErstellenNeu(MAZAbschnittDTS sab, String betriebsNummer) {
        // inno:/STEP_Analyse/UML/STEP%20Analyse?uuid=14b35de7-cced-b5a2-b3de-c73bc6c8658e
        String erstdat = DateUtils.toStringZeitstempelFachlich(System.currentTimeMillis());
        erstdat += "111111";

        StringBuilder meldung = new StringBuilder(StringUtils.rightPad("", 250));
        replace(meldung, 1, 4, "DSAE");
        replace(meldung, 5, 9, "DEUEV");
        replace(meldung, 10, 24, "76641777");
        replace(meldung, 25, 39, "66667777");
        replace(meldung, 40, 41, DSAE_VERSION);
        replace(meldung, 42, 61, erstdat);
        replace(meldung, 62, 62, "0");
        replace(meldung, 63, 63, "0");
        replace(meldung, 64, 75, sab.getVersicherungsNr());
        replace(meldung, 76, 77, "0A");
        replace(meldung, 78, 92, betriebsNummer);

        String tmpOrgZ = umwandelnOrgZ(sab);
        String trimmedAANr = StringUtils.substring(sab.getAANr(), 0, TK_AANummerLang_DS.LAENGE);
        String trimmedPersonNr = StringUtils.substring(sab.getPersonNrGemeldet(), 0, TK_BA_ID_DS.LAENGE);
        String trimmedOrgZ = StringUtils.substring(tmpOrgZ, 0, TK_Teamkennung_DS.LAENGE);
        String aaNrPersonNrOrgZ = trimmedAANr + trimmedPersonNr + trimmedOrgZ;
        replace(meldung, 93, 112, aaNrPersonNrOrgZ);
        replace(meldung, 171, 171, "J");
        replace(meldung, 172, 172, "N");
        replace(meldung, 181, 181, "5"); // 5 = MAZ
        replace(meldung, 191, 194, "DBAZ");

        meldung.replace(194, meldung.length(), "");
        meldung.append(sab.getStornoKZ());

        // Alg2 wird zu Alo, 71 zu 41
        if (sab.getGrund() == 71) {
            meldung.append("41");
        } else if (sab.getGrund() == 72) {
            meldung.append("41");
        } else {
            meldung.append(sab.getGrund());
        }
        String buf2 = String.format("%08d", sab.getBeginn());
        meldung.append(buf2);
        buf2 = String.format("%08d", sab.getEnde());
        meldung.append(buf2);

        return meldung.toString();
    }

    public static void replace(StringBuilder meldung, int startPos, int endPos, String text) {
        if (meldung.capacity() < endPos) {
            meldung.append(StringUtils.rightPad("", endPos - meldung.capacity()));
        }
        String paddedAndCutted =
                StringUtils.substring(StringUtils.rightPad(text != null ? text : "", endPos + 2 - startPos), 0,
                        endPos + 2 - startPos);
        meldung.replace(startPos - 1, endPos, paddedAndCutted);
    }

    private static String umwandelnOrgZ(MAZAbschnittDTS sab) {
        String tmp;
        if (sab.getGrund() == 71) {
            tmp = "ALG71";
        } else if (sab.getGrund() == 72) {
            tmp = "ALG72";
        } else {
            tmp = sab.getOrgZ();
            tmp = tmp.substring(0, Math.min(tmp.length(), 5));
            while (tmp.length() < 5) {
                tmp += " ";
            }
        }
        return tmp;
    }
}

