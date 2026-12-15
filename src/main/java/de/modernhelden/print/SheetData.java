package de.modernhelden.print;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import java.util.*;

/**
 * Berechnete Heldendaten aus der Plugin-Schnittstelle (Aktion "held", Format XML, Version 3).
 * Enthält alle Werte, die auch die Original-Druckvorschau nutzt.
 */
public final class SheetData {

    public static final class Wert {
        public String name = "";
        public int akt, start, modi, akt50, akt33, akt25;
        public boolean has50;
    }

    public static final class Talent {
        public String name = "", probe = "", probenwerte = "", be = "", bereich = "", spalte = "", spez = "", k = "";
        public String at = "", pa = "";
        public boolean meta;
        /** Vorteil „Meisterhandwerk“ für dieses Talent (laut Helden-Software). */
        public boolean meister;
        /** Leittalent sowie Erleichterung/Erschwernis durch Mirakel (laut Helden-Software). */
        public boolean leit, mirakelPlus, mirakelMinus;
        public int wert;
    }

    public static final class Zauber {
        public String name = "", probe = "", probenwerte = "", spalte = "", merkmale = "", rep = "", anmerkung = "",
                kosten = "", zauberdauer = "", reichweite = "", wirkungsdauer = "", mr = "";
        /** Kommentar des Spielers aus der Helden-Software (steht nur in den Heldendaten, nicht in den Druckdaten). */
        public String kommentar = "";
        public int wert;
        public boolean hauszauber, leit;
    }

    public static final class Eintrag {
        public String name = "", bereich = "", bezeichner = "";
        /** Kommentar des Spielers aus der Helden-Software (Fenster „Infos“); leer, wenn keiner. */
        public String kommentar = "";
        /** Voller Name wie in der Helden-Software („Repräsentation: Elf“) – unter ihm stehen eigene Tooltip-Texte. */
        public String vollName = "";
        public boolean nachteil, vorteil;
        /**
         * Auswahlen eines Eintrags, den die Helden-Software im Druck zusammenfasst („Ortskenntnis (Stadtteil/Kleinstadt,
         * Strecke 1)“, „Begabung für [Talent] (Speere, Alchimie)“): je Auswahl ihr Name und ihr eigener Kommentar.
         */
        public final List<Auswahl> auswahlen = new ArrayList<>();
    }

    public static final class Auswahl {
        public String name = "", kommentar = "";
    }

    /** Liest die Auswahlen („auswahlen/auswahl“) eines Eintrags samt Kommentar je Auswahl. */
    private static void auswahlenLesen(Element e, Eintrag x) {
        Element aw = child(e, "auswahlen");
        if (aw == null) return;
        for (Element a : children(aw)) {
            if (!"auswahl".equals(a.getNodeName())) continue;
            Auswahl y = new Auswahl();
            y.name = text(a, "name");
            y.kommentar = text(a, "kommentar");
            if (!y.name.isEmpty()) x.auswahlen.add(y);
        }
        // nur eine Auswahl: ihr Kommentar ist der Kommentar des Eintrags (steht dann nicht direkt am Eintrag)
        if (x.auswahlen.size() == 1 && x.kommentar.isEmpty()) x.kommentar = x.auswahlen.get(0).kommentar;
    }

    /**
     * Ritual oder Liturgie (in der Helden-Software Sonderfertigkeiten). Probe, Dauer, Kosten und Wirkung pflegt der
     * Spieler selbst in der Helden-Software; der Kommentar ist sein eigener Text zum Eintrag.
     */
    public static final class Ritual {
        public String name = "", probe = "", dauer = "", kosten = "", wirkung = "", kommentar = "", grad = "";
        /** Voller Name wie in der Helden-Software („Liturgie: Eidsegen“) – unter ihm stehen eigene Tooltip-Texte. */
        public String vollName = "";
    }

    public static final class Nahkampfwaffe {
        public String name = "", talent = "", dk = "", tp = "", tpkk = "", ini = "", wm = "", at = "", pa = "", bf = "", be = "";
        /** Richtet Ausdauerschaden an (Helden-Software: „(A)“ im Namen). */
        public boolean ausdauer;
        /** Kombiniert mit Schild/Parierwaffe Nr. … (Helden-Software: „(S1)“ im Namen), sonst leer. */
        public String schild = "";
        /** Platz 1–5 im Kampfset (für den Abgleich mit der Ausrüstung). */
        public int nummer;
        /** Beidhändiger Kampf für dieses Waffenpaar (1+2 bzw. 3+4) eingestellt. */
        public boolean beidhaendig;
        /** Hand laut Ausrüstung: „R“, „L“ oder leer, wenn unbekannt. */
        public String hand = "";
    }

    public static final class Fernkampfwaffe {
        public String name = "", talent = "", tp = "", reichweite = "", tpmod = "", fk = "", laden = "";
        /** Als Jagdwaffe eingestellt (vom Plugin aus den Heldendaten ergänzt). */
        public boolean jagd;
    }

    public static final class Schild {
        public String name = "", typ = "", ini = "", mod = "", pa = "", bf = "";
    }

    public static final class Ruestung {
        public String name = "", rs = "", be = "";
        /** Schutz je Zone (Kopf, Brust, …) in der Reihenfolge von {@link #ZONEN}; leer, wenn nicht angegeben. */
        public final String[] zonen = new String[ZONEN.length];
    }

    public static final String[][] ZONEN = {{"kopf", "Kopf"}, {"brust", "Brust"}, {"ruecken", "Rücken"}, {"bauch", "Bauch"},
            {"linkerarm", "L. Arm"}, {"rechterarm", "R. Arm"}, {"linkesbein", "L. Bein"}, {"rechtesbein", "R. Bein"}};

    public static final class Gegenstand {
        public String name = "", anzahl = "", gewichtStein = "", art = "";
        public double unzen;
        public boolean angelegt;
        /** Tier, Reittier oder Vertrauter (steht auf der Begleiter-Seite, nicht im Inventar und nicht im Gewicht) */
        public boolean begleiter;
        /** Einzelgewicht in Unzen, Preise in Kreuzer (wie in der Helden-Software). */
        public double einzelUnzen;
        public long einzelpreis, gesamtpreis;
        public String quelle = "", details = "";
    }

    public static final class Muenze {
        public String name = "", kurz = "", waehrung = "";
        public int anzahl;
        /** Wert eines Stücks in Silbertalern */
        public double wertS;
    }

    public String name = "", rasse = "", kultur = "", profession = "", geschlecht = "", geburtstag = "", alter = "",
            groesse = "", gewicht = "", haarfarbe = "", augenfarbe = "", stand = "", titel = "", wundschwelle = "",
            leReg = "", aspReg = "", aussehen = "", familie = "", stufe = "", bildPfad = "";
    /** Tarnidentität der Profession (leer, wenn keine). */
    public String tarnidentitaet = "";
    public int apGesamt, apFrei;
    public boolean magisch, geweiht;
    public final Map<String, Wert> werte = new LinkedHashMap<>();
    public final List<Talent> talente = new ArrayList<>();
    /** In den Druckeinstellungen der Helden-Software ist für diesen Helden „Metatalente“ eingeschaltet. */
    public boolean metaAktiv;
    public final List<Zauber> zauber = new ArrayList<>();
    public final List<Eintrag> vorteile = new ArrayList<>();
    public final List<Eintrag> sf = new ArrayList<>();
    public final List<Nahkampfwaffe> nahkampf = new ArrayList<>();
    /** Rituale (auch Schamanenrituale, Elfenlieder u. ä.) und Liturgien – nicht in {@link #sf} enthalten. */
    public final List<Ritual> rituale = new ArrayList<>(), liturgien = new ArrayList<>();
    /** Nummer des gedruckten Kampfsets (1-basiert), 0 wenn unbekannt. */
    public int kampfset;
    /** Die drei Ausrüstungssets der Helden-Software: {Nummer, Waffen und Schilde, "leer" oder "", Rüstungen} */
    public final List<String[]> kampfsets = new ArrayList<>();
    public final List<Fernkampfwaffe> fernkampf = new ArrayList<>();
    public final List<Schild> schilde = new ArrayList<>();
    public final List<Ruestung> ruestungen = new ArrayList<>();
    public final List<Gegenstand> inventar = new ArrayList<>();
    /** Begleiter (Tiere, Reittiere, Vertraute …): Gegenstände der Helden-Software mit Wesen-Daten. */
    public final List<Begleiter> begleiter = new ArrayList<>();

    public static final class Begleiter {
        /** Eigener Name („Smolar“), Grundlage („Pferd: Teshkaler“), Gattung, Familie, Größe, Initiative. */
        public String name = "", grundlage = "", gattung = "", familie = "", groesse = "", ini = "", quelle = "";
        /** Werte als {Kürzel, Wert, Name}, z. B. {"LE", "65", "Lebensenergie"}. */
        public final List<String[]> werte = new ArrayList<>();
        /** Angriffe als {Name, AT, PA, TP, DK}. */
        public final List<String[]> angriffe = new ArrayList<>();
        public final List<String> vorteile = new ArrayList<>(), nachteile = new ArrayList<>(), sf = new ArrayList<>(),
                talente = new ArrayList<>();
    }

    /** Kürzel und Namen für die Werte eines Wesens (Schlüssel wie in den Druckdaten). */
    private static final String[][] WESEN_WERTE = {
            {"mut", "MU", "Mut"}, {"klugheit", "KL", "Klugheit"}, {"intuition", "IN", "Intuition"},
            {"charisma", "CH", "Charisma"}, {"fingerfertigkeit", "FF", "Fingerfertigk."}, {"gewandtheit", "GE", "Gewandtheit"},
            {"konstitution", "KO", "Konstitution"}, {"koerperkraft", "KK", "Körperkraft"},
            {"lebensenergie", "LE", "Lebensenergie"}, {"ausdauer", "AU", "Ausdauer"}, {"astralenergie", "AE", "Astralenergie"},
            {"karmaenergie", "KE", "Karmaenergie"}, {"magieresistenz", "MR", "Magieresistenz"},
            {"ruestungsschutz", "RS", "Rüstungsschutz"}, {"geschwindigkeit", "GS", "Geschwindigk."},
            {"wundschwelle", "WS", "Wundschwelle"}, {"loyalitaet", "LO", "Loyalität"}, {"gefahrenwert", "GW", "Gefahrenwert"},
            {"faehrtensuche", "FÄ", "Fährtensuche"},
    };

    /** Zahlen aus den Druckdaten lesbar: „11.0“ → „11“, „1.5“ → „1,5“; anderes unverändert. */
    private static String lesbar(String v) {
        v = v.trim();
        if (v.matches("-?\\d+(\\.\\d+)?")) return fmt(dbl(v));
        return v;
    }

    /** Name und Kommentar (falls vorhanden) getrennt durch \u0001; der Bogen entscheidet nach der Option, ob er ihn zeigt. */
    private static String mitKommentar(String name, Element v) {
        String k = text(v, "kommentar").trim();
        return k.isEmpty() || name.contains(k) ? name : name + "\u0001" + k;
    }

    private static void begleiterLesen(Element ge, Element wesen, SheetData d) {
        Begleiter b = new Begleiter();
        b.grundlage = text(ge, "grundlage");
        b.name = first(ge, "name", "grundlage");
        if (b.name.equals(b.grundlage)) b.grundlage = "";
        b.quelle = text(ge, "quelle");
        // mehrere gleiche Tiere in einem Eintrag (z. B. 2 Hunde): Anzahl vor den Namen
        int anz = (int) dbl(text(ge, "anzahl"));
        if (anz > 1) b.name = anz + " × " + b.name;
        b.gattung = text(wesen, "gattung");
        b.familie = text(wesen, "familie");
        b.groesse = text(wesen, "groesse");
        Element ini = child(wesen, "ini");
        if (ini != null) {
            String mul = ini.getAttribute("mul"), w = ini.getAttribute("w"), sum = ini.getAttribute("sum");
            int su = (int) dbl(sum);
            b.ini = (mul.isEmpty() ? "1" : mul) + "W" + (w.isEmpty() ? "6" : w) + (su > 0 ? "+" + su : su < 0 ? String.valueOf(su) : "");
        }
        // Werte: bekannte Schlüssel in fester Reihenfolge, mehrteilige (GS 2/3, MR 2) zusammengefasst; unbekannte dahinter
        Element ei = child(wesen, "eigenschaften");
        java.util.Map<String, String> roh = new java.util.LinkedHashMap<>();
        if (ei != null) for (Element e : children(ei)) {
            String v = e.getTextContent().trim();
            if (!v.isEmpty()) roh.put(e.getNodeName(), v);
        }
        java.util.Set<String> genutzt = new java.util.HashSet<>();
        for (String[] k : WESEN_WERTE) {
            if (!roh.containsKey(k[0])) continue;
            List<String> teile = new ArrayList<>();
            teile.add(lesbar(roh.get(k[0])));
            genutzt.add(k[0]);
            for (int i = 2; i <= 5; i++) {
                String z = roh.get(k[0] + i);
                if (z == null) continue;
                teile.add(lesbar(z));
                genutzt.add(k[0] + i);
            }
            b.werte.add(new String[]{k[1], String.join(" / ", teile), k[2]});
        }
        for (java.util.Map.Entry<String, String> e : roh.entrySet()) {
            if (genutzt.contains(e.getKey())) continue;
            String k = e.getKey().replace("ae", "ä").replace("oe", "ö").replace("ue", "ü");
            String n = k.substring(0, 1).toUpperCase(Locale.GERMAN) + k.substring(1);
            b.werte.add(new String[]{n.length() > 4 ? n.substring(0, 3).toUpperCase(Locale.GERMAN) : n.toUpperCase(Locale.GERMAN), lesbar(e.getValue()), n});
        }
        Element an = child(wesen, "angriffe");
        if (an != null) for (Element a : children(an)) {
            String dk = a.getAttribute("dk");
            b.angriffe.add(new String[]{a.getAttribute("name"), a.getAttribute("at"), a.getAttribute("pa"), a.getAttribute("tp"), dk});
        }
        Element vt = child(wesen, "vorteile");
        if (vt != null) for (Element v : children(vt)) {
            String n = text(v, "name").trim();
            if (n.isEmpty()) continue;
            n = mitKommentar(n, v);
            if ("true".equals(text(v, "istnachteil"))) b.nachteile.add(n); else b.vorteile.add(n);
        }
        Element sf = child(wesen, "sonderfertigkeiten");
        if (sf != null) for (Element v : children(sf)) {
            String n = first(v, "name", "nameausfuehrlich").trim();
            if (!n.isEmpty()) b.sf.add(mitKommentar(n, v));
        }
        Element ta = child(wesen, "talente");
        if (ta != null) for (Element v : children(ta)) {
            String n = first(v, "name").trim();
            if (n.isEmpty()) n = v.getAttribute("name");
            String w = first(v, "wert", "value");
            if (w.isEmpty()) w = v.getAttribute("value");
            if (!n.isEmpty()) b.talente.add(w.isEmpty() ? n : n + " " + w);
        }
        d.begleiter.add(b);
    }
    public final List<String> notizen = new ArrayList<>();
    public final List<Muenze> muenzen = new ArrayList<>();
    public final Map<String, String> zonen = new LinkedHashMap<>();
    public String rsGesamt = "", beGesamt = "", ausweichen = "", iniKampf = "", gsInklBe = "", geld = "";
    public String raufenAt = "", raufenPa = "", raufenTp = "", ringenAt = "", ringenPa = "", ringenTp = "";

    public static SheetData parse(Document doc) { return parse(doc, 0); }

    /** @param setWahl gewünschtes Ausrüstungsset (1–3); 0 oder ein leeres Set: erstes belegtes Set wie bisher */
    public static SheetData parse(Document doc, int setWahl) {
        Element root = doc.getDocumentElement();
        SheetData d = new SheetData();
        d.metaAktiv = "true".equalsIgnoreCase(text(child(root, "config"), "metatalente"));
        Element a = child(root, "angaben");
        d.name = text(a, "name");
        d.geschlecht = text(a, "geschlecht");
        d.geburtstag = text(a, "geburtstag");
        d.alter = text(a, "alter");
        d.groesse = text(a, "groesse");
        d.gewicht = text(a, "gewicht");
        d.haarfarbe = text(a, "haarfarbe");
        d.augenfarbe = text(a, "augenfarbe");
        d.stand = text(a, "stand");
        d.titel = text(a, "titel");
        d.bildPfad = text(a, "bildPfad");
        d.rasse = text(a, "rasse");
        d.kultur = text(a, "kultur");
        d.wundschwelle = text(a, "wundschwelle");
        d.leReg = text(a, "leregeneration");
        d.aspReg = text(a, "aspregeneration");
        d.magisch = "true".equals(text(a, "magisch"));
        d.geweiht = "true".equals(text(a, "geweiht"));
        Element prof = child(a, "profession");
        d.profession = text(prof, "text");
        if (d.profession.isEmpty()) d.profession = text(prof, "textkurz");
        d.tarnidentitaet = text(prof, "tarnidentitaet");
        Element ap = child(a, "ap");
        d.apGesamt = num(text(ap, "gesamt"));
        d.apFrei = num(text(ap, "frei"));
        d.stufe = text(child(a, "stufe41"), "akt");
        d.aussehen = text(child(a, "aussehen"), "text");
        if (d.aussehen.isEmpty()) d.aussehen = joinChildren(child(a, "aussehen"), " ");
        // Familie: jede Zeile (f0 … f5) ist ein eigener Eintrag – untereinander statt zu einer Zeile zusammengezogen
        // („text“ fasst sie nur mit Leerzeichen zusammen)
        d.familie = felder(child(a, "familie"), "f", "\n");
        if (d.familie.isEmpty()) d.familie = text(child(a, "familie"), "text");
        Element notes = child(a, "notizen");
        // Die Notizfelder stehen einzeln als n0 … n11 und zusätzlich zusammengefasst in „text“ – nur einmal nehmen:
        // die Felder; „text“ nur, wenn es keine Felder gibt. „Notizen“ ist der Vorgabetext eines leeren Feldes.
        if (notes != null) {
            boolean felder = false;
            for (Element n : children(notes)) {
                if (!n.getNodeName().matches("n\\d+")) continue;
                felder = true;
                String t = n.getTextContent().trim();
                if (!t.isEmpty() && !t.equals("Notizen")) d.notizen.add(t);
            }
            if (!felder) {
                String t = text(notes, "text");
                if (!t.isEmpty() && !t.equals("Notizen")) d.notizen.add(t);
            }
        }

        Element eig = child(root, "eigenschaften");
        if (eig != null) for (Element e : children(eig)) {
            Wert w = new Wert();
            w.name = text(e, "name");
            w.start = num(text(e, "start"));
            w.modi = num(text(e, "modi"));
            String akt = text(e, "akt");
            w.akt = akt.isEmpty() ? w.start + w.modi : num(akt);
            w.has50 = !text(e, "akt50").isEmpty();
            w.akt50 = num(text(e, "akt50"));
            w.akt33 = num(text(e, "akt33"));
            w.akt25 = num(text(e, "akt25"));
            d.werte.put(e.getNodeName(), w);
        }

        Element vt = child(root, "vorteile");
        if (vt != null) for (Element e : children(vt)) {
            Eintrag x = new Eintrag();
            // Name ohne angehängten Kommentar – der Kommentar wird getrennt darunter gezeigt
            x.name = text(e, "name");
            if (x.name.isEmpty()) x.name = text(e, "namemitkommentar");
            x.kommentar = text(e, "kommentar");
            x.vollName = x.name;
            x.bezeichner = text(e, "bezeichner");
            x.nachteil = "true".equals(text(e, "istnachteil"));
            x.vorteil = "true".equals(text(e, "istvorteil"));
            auswahlenLesen(e, x);
            d.vorteile.add(x);
        }
        Element sfs = child(root, "sonderfertigkeiten");
        if (sfs != null) for (Element e : children(sfs)) {
            // Rituale und Liturgien bekommen eigene Abschnitte (mit Probe, Dauer, Kosten, Wirkung und Kommentar)
            java.util.Set<String> bereiche = new java.util.HashSet<>();
            for (Element b : children(e)) if ("bereich".equals(b.getNodeName())) bereiche.add(b.getTextContent().trim());
            boolean liturgie = bereiche.contains("Liturgie"), ritual = !liturgie && bereiche.contains("Ritual");
            if (liturgie || ritual) {
                Ritual r = new Ritual();
                r.name = text(e, "name");
                if (r.name.isEmpty()) r.name = text(e, "nameausfuehrlich");
                r.probe = text(e, "probe");
                r.dauer = text(e, "dauer");
                r.kosten = text(e, "kosten");
                r.wirkung = text(e, "wirkung");
                r.kommentar = text(e, "kommentar");
                r.grad = text(e, "grad");
                r.vollName = text(e, "nameausfuehrlich");
                if (r.vollName.isEmpty()) r.vollName = r.name;
                if (!r.name.isEmpty()) (liturgie ? d.liturgien : d.rituale).add(r);
                continue;
            }
            Eintrag x = new Eintrag();
            x.name = text(e, "name");
            if (x.name.isEmpty()) x.name = text(e, "nameausfuehrlich");
            x.kommentar = text(e, "kommentar");
            x.vollName = text(e, "nameausfuehrlich");
            if (x.vollName.isEmpty()) x.vollName = x.name;
            x.bereich = text(e, "bereich");
            x.bezeichner = text(e, "bezeichner");
            auswahlenLesen(e, x);
            d.sf.add(x);
        }

        Element tl = child(root, "talentliste");
        if (tl != null) for (Element e : children(tl)) {
            Talent t = new Talent();
            // „Ansitzjagd incl Waffe“ der Helden-Software in üblicher Schreibweise: „Ansitzjagd inkl. Waffe“
            t.name = text(e, "name").replaceAll("\\bincl\\.?(?=\\s)", "inkl.");
            t.probe = text(e, "probe");
            t.probenwerte = text(e, "probenwerte");
            // Ritualkenntnis u. ä. haben keine Eigenschaftsprobe („--/--/--“ mit Platzhalterwerten)
            if (t.probe.replace("/", "").replace("-", "").trim().isEmpty()) { t.probe = "–"; t.probenwerte = ""; }
            t.be = text(e, "behinderung");
            t.bereich = text(e, "bereich");
            t.spalte = text(e, "lernkomplexität");
            t.spez = text(e, "spezialisierungen");
            t.k = text(e, "sprachkomplexität");
            t.meta = "true".equals(text(e, "metatalent"));
            t.meister = "true".equals(text(e, "meisterhandwerk"));
            t.leit = "true".equals(text(e, "leittalent"));
            t.mirakelPlus = "true".equals(text(e, "mirakelplus"));
            t.mirakelMinus = "true".equals(text(e, "mirakelminus"));
            t.at = text(e, "at");
            t.pa = text(e, "pa");
            t.wert = num(text(e, "wert"));
            if (!t.name.isEmpty()) d.talente.add(t);
        }

        Element zl = child(root, "zauberliste");
        if (zl != null) for (Element e : children(zl)) {
            Zauber z = new Zauber();
            z.name = first(e, "nameausfuehrlich", "name");
            z.probe = text(e, "probe");
            z.probenwerte = text(e, "probenwerte");
            z.wert = num(first(e, "wert", "zfw"));
            z.spalte = first(e, "lernkomplexität", "komplexität");
            z.merkmale = first(e, "merkmale", "merkmal");
            z.rep = first(e, "repräsentation", "repraesentation", "rep");
            z.anmerkung = first(e, "anmerkung", "anmerkungen", "zauberkommentar");
            z.kosten = text(e, "kosten");
            z.zauberdauer = text(e, "zauberdauer");
            z.reichweite = text(e, "reichweite");
            z.wirkungsdauer = text(e, "wirkungsdauer");
            z.hauszauber = "true".equals(text(e, "hauszauber"));
            z.leit = "true".equals(text(e, "leittalent"));
            z.mr = text(e, "mr");
            if (!z.name.isEmpty()) d.zauber.add(z);
        }

        Element g = child(root, "gegenstaende");
        if (g != null) for (Element e : children(g)) {
            Gegenstand x = new Gegenstand();
            x.name = first(e, "name", "grundlage");
            String anz = text(e, "anzahl");
            x.anzahl = anz.isEmpty() ? "1" : anz;
            double unzen = dbl(text(e, "gesamtgewicht"));
            x.unzen = unzen;
            x.gewichtStein = unzen > 0 ? fmt(unzen / 40.0) : "";
            x.angelegt = "true".equals(text(e, "angelegt"));
            x.art = text(e, "arten");
            x.einzelUnzen = dbl(text(e, "gewicht"));
            x.einzelpreis = Math.round(dbl(text(e, "einzelpreis")));
            x.gesamtpreis = Math.round(dbl(text(e, "gesamtpreis")));
            x.quelle = text(e, "quelle");
            x.details = text(e, "details");
            d.inventar.add(x);
            Element wesen = child(child(e, "details"), "wesen");
            if (wesen != null) { x.begleiter = true; begleiterLesen(e, wesen, d); }
        }
        Element m = child(root, "münzen");
        if (m != null) {
            List<String> l = new ArrayList<>();
            for (Element e : children(m)) {
                int n = num(text(e, "anzahl"));
                if (n != 0) l.add(n + " " + text(e, "namekurz"));
                Muenze mz = new Muenze();
                mz.name = text(e, "name");
                mz.kurz = text(e, "namekurz");
                mz.waehrung = text(e, "waehrung");
                mz.anzahl = n;
                mz.wertS = dbl(text(e, "wertinsilberstuecken"));
                if (n != 0) d.muenzen.add(mz);
            }
            d.geld = String.join(" · ", l);
        }

        setsBeschreiben(child(root, "kampfsets"), d);
        Element ks = pickKampfset(child(root, "kampfsets"), child(root, "config"), setWahl);
        if (ks != null) {
            try { d.kampfset = Integer.parseInt(ks.getAttribute("nr").trim()); } catch (NumberFormatException ignore) { }
            Element r = child(ks, "raufen");
            d.raufenAt = text(r, "at"); d.raufenPa = text(r, "pa"); d.raufenTp = text(r, "tp");
            Element ri = child(ks, "ringen");
            d.ringenAt = text(ri, "at"); d.ringenPa = text(ri, "pa"); d.ringenTp = text(ri, "tp");
            d.ausweichen = text(ks, "ausweichen");
            d.iniKampf = text(ks, "ini");
            d.gsInklBe = text(ks, "geschwindigkeitinklbe");
            Element rz = child(ks, "ruestungzonen");
            Element re = child(ks, "ruestungeinfach");
            if (rz != null && !text(rz, "gesamtschutz").isEmpty()) {
                String[][] z = {{"kopf", "Kopf"}, {"brust", "Brust"}, {"ruecken", "Rücken"}, {"bauch", "Bauch"},
                        {"linkerarm", "L. Arm"}, {"rechterarm", "R. Arm"}, {"linkesbein", "L. Bein"}, {"rechtesbein", "R. Bein"}};
                for (String[] zz : z) d.zonen.put(zz[1], text(rz, zz[0]));
                d.rsGesamt = text(rz, "gesamtzonenschutz");
                d.beGesamt = text(rz, "behinderung");
            } else if (re != null) {
                d.rsGesamt = text(re, "gesamt");
                d.beGesamt = text(re, "behinderung");
            }
            for (Element w : children(child(ks, "nahkampfwaffen"))) {
                Nahkampfwaffe n = new Nahkampfwaffe();
                n.name = text(w, "name");
                n.talent = text(w, "waffentalent");
                n.dk = text(w, "dk");
                n.tp = first(w, "tpinkl", "tp");
                n.tpkk = text(w, "tpkk");
                n.ini = text(w, "ini");
                n.wm = text(w, "wm").replace(" ", "");
                n.at = text(w, "at");
                n.pa = text(w, "pa");
                n.bf = text(w, "bfakt");
                n.be = text(w, "be");
                try { n.nummer = Integer.parseInt(text(w, "nummer").trim()); } catch (NumberFormatException ignore) { }
                n.beidhaendig = "true".equals(text(w, "bh"));
                // Kennzeichnungen, die die Helden-Software an den Namen hängt: „(A)“ Ausdauerschaden, „(S1)“ mit Schild Nr. 1
                java.util.regex.Matcher km;
                while ((km = java.util.regex.Pattern.compile("^(.*\\S)\\s+\\((A|S(\\d+))\\)$").matcher(n.name)).matches()) {
                    if ("A".equals(km.group(2))) n.ausdauer = true; else n.schild = km.group(3);
                    n.name = km.group(1);
                }
                if (!n.name.isEmpty()) d.nahkampf.add(n);
            }
            for (Element w : children(child(ks, "fernkampfwaffen"))) {
                Fernkampfwaffe f = new Fernkampfwaffe();
                f.name = text(w, "name");
                f.talent = text(w, "kampftalent");
                f.tp = text(w, "tp");
                f.reichweite = text(w, "reichweite").replace(" ", "");
                f.tpmod = text(w, "tpmod").replace(" ", "");
                f.fk = text(w, "at");
                f.laden = text(w, "ladezeit");
                f.jagd = "true".equals(text(w, "jagdwaffe"));
                if (!f.name.isEmpty()) d.fernkampf.add(f);
            }
            for (Element w : children(child(ks, "schilder"))) {
                Schild s = new Schild();
                s.name = text(w, "name");
                s.typ = text(w, "typ");
                s.ini = text(w, "ini");
                s.mod = text(w, "mod").replace(" ", "");
                s.pa = text(w, "pa");
                s.bf = text(w, "bfakt");
                if (!s.name.isEmpty()) d.schilde.add(s);
            }
            for (Element w : children(child(ks, "ruestungen"))) {
                Ruestung r2 = new Ruestung();
                r2.name = text(w, "name");
                r2.rs = first(w, "gesamtzonenschutz", "rs");
                r2.be = first(w, "behinderung", "be");
                for (int zi = 0; zi < ZONEN.length; zi++) r2.zonen[zi] = text(w, ZONEN[zi][0]);
                if (!r2.name.isEmpty()) d.ruestungen.add(r2);
            }
        }
        return d;
    }

    /** Beschriftet die Sets nach ihrem Inhalt (Waffen und Schilde · Rüstungen), z. B. „Dolch · Gambeson“. */
    private static void setsBeschreiben(Element sets, SheetData d) {
        if (sets == null) return;
        java.util.Set<String> gesehen = new java.util.HashSet<>();
        for (Element k : children(sets)) {
            String nr = k.getAttribute("nr").trim();
            if (nr.isEmpty() || !gesehen.add(nr)) continue;   // je Set zwei Einträge (Zonen-/einfaches Rüstungsmodell)
            List<String> waffen = new ArrayList<>(), ruestung = new ArrayList<>();
            for (String[] liste : new String[][]{{"nahkampfwaffen", "w"}, {"fernkampfwaffen", "w"}, {"schilder", "w"}, {"ruestungen", "r"}})
                for (Element w : children(child(k, liste[0]))) {
                    String n = text(w, "name").replaceAll("\\s+\\((A|S\\d+)\\)$", "").trim();
                    if (!n.isEmpty()) (liste[1].equals("w") ? waffen : ruestung).add(n);
                }
            boolean leer = !"true".equals(k.getAttribute("inbenutzung")) || (waffen.isEmpty() && ruestung.isEmpty());
            d.kampfsets.add(new String[]{nr, String.join(", ", waffen), leer ? "leer" : "", String.join(", ", ruestung)});
        }
    }

    private static Element pickKampfset(Element sets, Element config, int wahl) {
        if (sets == null) return null;
        boolean zone = !"einfach".equalsIgnoreCase(text(config, "rsmodell"));
        if (wahl > 0) {
            Element passend = null;
            for (Element k : children(sets)) {
                if (!String.valueOf(wahl).equals(k.getAttribute("nr").trim()) || !"true".equals(k.getAttribute("inbenutzung"))) continue;
                if (passend == null) passend = k;
                if ("true".equals(k.getAttribute("tzm")) == zone) return k;
            }
            if (passend != null) return passend;
        }
        Element fallback = null;
        for (Element k : children(sets)) {
            if (!"true".equals(k.getAttribute("inbenutzung"))) continue;
            if (fallback == null) fallback = k;
            if ("true".equals(k.getAttribute("tzm")) == zone) return k;
        }
        return fallback;
    }

    /**
     * Ergänzt die Hand der Nahkampfwaffen aus den Heldendaten („exportHeld“): Einträge „nkwaffeN“ des gedruckten
     * Kampfsets tragen dort „hand“ = rechts/links. Die Druckdaten selbst enthalten die Hand nicht.
     */
    public void handAusExport(Document export) {
        if (export == null || kampfset <= 0) return;
        org.w3c.dom.NodeList nl = export.getElementsByTagName("heldenausruestung");
        for (Nahkampfwaffe n : nahkampf) {
            if (n.nummer <= 0) continue;
            for (int i = 0; i < nl.getLength(); i++) {
                Element e = (Element) nl.item(i);
                if (!("nkwaffe" + n.nummer).equals(e.getAttribute("name"))
                        || !String.valueOf(kampfset - 1).equals(e.getAttribute("set"))) continue;
                String h = e.getAttribute("hand");
                n.hand = "links".equals(h) ? "L" : "rechts".equals(h) ? "R" : "";
            }
        }
    }

    /**
     * Ergänzt die Zauberkommentare aus den Heldendaten („exportHeld“): Einträge „zauber“ tragen dort
     * „zauberkommentar“. Die Druckdaten enthalten nur die Anmerkungen.
     */
    public void zauberKommentareAusExport(Document export) {
        if (export == null) return;
        org.w3c.dom.NodeList nl = export.getElementsByTagName("zauber");
        for (Zauber z : zauber) {
            for (int i = 0; i < nl.getLength(); i++) {
                Element e = (Element) nl.item(i);
                String n = e.getAttribute("name");
                if (n.isEmpty() || !(z.name.equals(n) || z.name.startsWith(n + " "))) continue;
                String k = e.getAttribute("zauberkommentar").trim();
                if (!k.isEmpty()) { z.kommentar = k; break; }
            }
        }
    }

    public Wert wert(String key) { return werte.get(key); }

    public int akt(String key) { Wert w = werte.get(key); return w == null ? 0 : w.akt; }

    // ------------------------------------------------------------ XML-Helfer

    static Element child(Element p, String name) {
        if (p == null) return null;
        for (Node n = p.getFirstChild(); n != null; n = n.getNextSibling())
            if (n instanceof Element && n.getNodeName().equals(name)) return (Element) n;
        return null;
    }

    static List<Element> children(Element p) {
        List<Element> l = new ArrayList<>();
        if (p == null) return l;
        for (Node n = p.getFirstChild(); n != null; n = n.getNextSibling()) if (n instanceof Element) l.add((Element) n);
        return l;
    }

    static String text(Element p, String name) {
        Element c = child(p, name);
        if (c == null) return "";
        // nur direkter Text, keine Kindelemente
        StringBuilder sb = new StringBuilder();
        for (Node n = c.getFirstChild(); n != null; n = n.getNextSibling())
            if (n.getNodeType() == Node.TEXT_NODE || n.getNodeType() == Node.CDATA_SECTION_NODE) sb.append(n.getNodeValue());
        return sb.toString().trim();
    }

    static String first(Element p, String... names) {
        for (String n : names) {
            String t = text(p, n);
            if (!t.isEmpty()) return t;
        }
        return "";
    }

    /** Nicht leere Felder „präfix0“, „präfix1“ … eines Elements, mit sep verbunden; leer, wenn keine. */
    static String felder(Element p, String praefix, String sep) {
        List<String> l = new ArrayList<>();
        if (p != null) for (Element e : children(p)) {
            if (!e.getNodeName().matches(java.util.regex.Pattern.quote(praefix) + "\\d+")) continue;
            String t = e.getTextContent().trim();
            if (!t.isEmpty()) l.add(t);
        }
        return String.join(sep, l);
    }

    static String joinChildren(Element p, String sep) {
        List<String> l = new ArrayList<>();
        for (Element e : children(p)) {
            String t = e.getTextContent().trim();
            if (!t.isEmpty()) l.add(t);
        }
        return String.join(sep, l);
    }

    static int num(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
    }

    static double dbl(String s) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return 0; }
    }

    static String fmt(double d) {
        if (Math.abs(d - Math.rint(d)) < 0.001) return String.valueOf((long) Math.rint(d));
        return String.format(Locale.GERMAN, "%.2f", d).replaceAll("0+$", "").replaceAll(",$", "");
    }
}
