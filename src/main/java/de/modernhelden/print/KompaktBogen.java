package de.modernhelden.print;

import java.awt.*;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.*;
import java.util.List;

import static de.modernhelden.print.ModernSheet.*;

/**
 * Kompaktbogen: alles Wichtige des Helden auf einer einzigen Seite – Kopf mit Steckbrief, Eigenschaften und
 * Basis-/Kampfwerte als Kacheln, Kampf (Waffen, Schild, Rüstung, Wunden) neben den Energien, darunter Vorteile,
 * Nachteile, SF, Ausrüstung und Begleiter, dann Talente und Zauber/Rituale/Liturgien in drei Spalten.
 * Entstanden aus den früheren Entwürfen „Kacheln“ und „Seitenleiste“.
 * Lange Listen werden stufenweise verkleinert (bei viel Platz bis 115 % vergrößert), bis alles auf die Seite passt;
 * übriger Platz wird (mit eingeschalteten Notizfeldern) zu Notizlinien.
 */
final class KompaktBogen {

    /** Wert der Option „bogen“ für den Kompaktbogen (0 = vollständiger Bogen; 1 und 2 waren frühere Entwürfe) */
    static final int KOMBI = 3;

    private final SheetData d;
    private final Options opt;

    KompaktBogen(SheetData d, Options opt) {
        this.d = d;
        this.opt = opt;
    }

    /** Zeichnet die ganze Seite in den Bereich x/y/w/h (Seitenpunkte). */
    void zeichne(Graphics2D g, float x, float y, float w, float h) {
        zeichneKombi(g, x, y, w, h);
    }

    // ================================================================== Gestaltung „Kacheln“

    // ================================================================== Gestaltung „Kombi“

    /**
     * Kombi: Kacheln als Grundlage (volle Breite für die Listen), dazu aus der Seitenleiste die großen Felder zum
     * Mitschreiben der Energien, Geld und Steckbrief. Ausrüstung und Begleiter kommen hinzu, solange die Listen dafür
     * nicht stark verkleinert werden müssen.
     */
    private void zeichneKombi(Graphics2D g, float x, float y, float w, float h) {
        // Vorrang: großer Maßstab, dann möglichst viel Ausrüstung, dann Notizen unten statt oben
        int[] stufen = {99, 8, 7, 6, 5, 4, 3, 2, 1};
        // Stufen: drei Listenspalten (bei viel Platz bis 115 %, sonst bis 81 % = Schrift ≥ 6 pt), dann vier Spalten
        // (≥ 6 pt), erst im Notfall noch kleiner – so bleiben auch Helden mit sehr vielen Zaubern lesbar
        float[][] phasen = {{3, 1.15f, 0.81f}, {4, 1.0f, 0.81f}, {4, 0.78f, 0.58f}};
        for (float[] ph : phasen) {
            listenSpalten = (int) ph[0];
            for (float t = ph[1]; t >= ph[2] - 0.0001f; t -= 0.03f) {
                for (int az : stufen) {
                    // über 100 % nur ohne gekürzte Ausrüstung
                    if (t > 1.001f && az != 99) continue;
                    for (int oben = 0; oben < 2; oben++) {
                        ausZeilen = az;
                        notizObenErlaubt = oben == 1;
                        namenGekuerzt = false;
                        // über 100 % nur, wenn dabei kein Talent-/Zaubername abgeschnitten werden muss
                        if (kombi(g, x, y, w, h, t, true, false) <= h && !(t > 1.001f && namenGekuerzt)) {
                            // fein nachregeln (0,5-%-Schritte), damit die Listen den Rest der Seite ausfüllen
                            float best = t;
                            for (float f = t + 0.005f; f < t + 0.03f && f <= ph[1] + 0.0001f; f += 0.005f) {
                                namenGekuerzt = false;
                                if (kombi(g, x, y, w, h, f, true, false) <= h && !(f > 1.001f && namenGekuerzt)) best = f;
                                else break;
                            }
                            // übrigen Platz nutzen, damit die Seite unten bündig mit dem Rand abschließt:
                            // zuerst etwas mehr Zeilenabstand in Talenten und Zaubern (besser lesbar), was dann
                            // noch fehlt, in kleinen Abständen zwischen den Abschnitten – große Lücken oben entstehen
                            // so nicht mehr (steht unten ein Notizblock, füllt er den Rest selbst)
                            zusatzAbstand = 0;
                            zeilenZusatz = 0;
                            notizenUnten = false;
                            float rest = h - kombi(g, x, y, w, h, best, true, false);
                            if (!notizenUnten && rest > 0.5f) {
                                float lo = 0, hi = Math.min(3f, 0.3f * 9.4f * best);
                                for (int i = 0; i < 12; i++) {
                                    zeilenZusatz = (lo + hi) / 2;
                                    if (kombi(g, x, y, w, h, best, true, false) <= h) lo = zeilenZusatz; else hi = zeilenZusatz;
                                }
                                zeilenZusatz = lo;
                                rest = h - kombi(g, x, y, w, h, best, true, false);
                                zusatzAbstand = Math.max(0, Math.min(4, rest / 4));
                            }
                            kombi(g, x, y, w, h, best, true, true);
                            zusatzAbstand = 0;
                            zeilenZusatz = 0;
                            return;
                        }
                    }
                }
            }
        }
        ausZeilen = 1;
        notizObenErlaubt = true;
        kombi(g, x, y, w, h, 0.58f, true, true);
    }

    /** dunkleres Grau für kleine Spielwerte (Schwellen der Energien) – besser lesbar im Ausdruck */
    private static final Color WERT_LEISE = new Color(0x55, 0x55, 0x55);

    /** zusätzlicher Abstand zwischen den Abschnitten, damit die Seite unten bündig abschließt */
    private float zusatzAbstand;
    /** zusätzlicher Zeilenabstand in den Listen (Talente, Zauber), um übrigen Platz zu füllen */
    private float zeilenZusatz;
    /** wird beim Messen gesetzt, wenn unten ein Notizblock bis zum Rand steht */
    private boolean notizenUnten;

    /** Spaltenzahl für Talente und Zauber (3, bei sehr langen Listen 4). */
    private int listenSpalten = 3;

    /** Höchstzahl der Zeilen für die Ausrüstung (wird in {@link #zeichneKombi} gesucht). */
    private int ausZeilen = 3;

    private float kombi(Graphics2D g, float x, float y0, float w, float hMax, float s, boolean inventar, boolean zeichnen) {
        float y = y0;
        y += kopfKombi(g, x, y, w, zeichnen);
        y += 7 + zusatzAbstand;
        if (zeichnen) kachelReihe(g, eigenschaften(), x, y, w, 30, true);
        y += 30 + 5 + zusatzAbstand;
        List<String[]> bas = new ArrayList<>();
        for (String[] b : basiswerte()) if (!b[0].matches("LE|AU|AE|KE")) bas.add(b);
        // Basiswerte und Kampfwerte (RS, BE, INI, AW, GS) in einer Reihe, als zwei Gruppen
        List<String[]> kw = new ArrayList<>();
        String gs = d.gsInklBe.isEmpty() ? (d.wert("geschwindigkeit") == null ? "" : String.valueOf(d.akt("geschwindigkeit"))) : d.gsInklBe;
        kw.add(new String[]{"RS", d.rsGesamt, "Rüstung"});
        kw.add(new String[]{"BE", d.beGesamt, "Behinderung"});
        kw.add(new String[]{"INI", d.iniKampf, "im Kampf"});
        kw.add(new String[]{"AW", d.ausweichen, "Ausweichen"});
        kw.add(new String[]{"GS", gs, "Geschw."});
        for (String[] k : kw) if (k[1] == null || k[1].trim().isEmpty()) k[1] = "–";
        if (zeichnen) zweiGruppen(g, bas, kw, x, y, w, 26);
        y += 26 + 10 + zusatzAbstand;

        // links Kampf, rechts Energien zum Mitschreiben und Geld; Wunden dort, wo Platz ist
        float gap = 14, rw = 196, lw = w - gap - rw, rx = x + lw + gap;
        float ly = y, ry = y;
        ly += ueberschrift(g, "Kampf", d.kampfset > 0 && belegteSets() > 1 ? "Ausrüstungsset " + d.kampfset : "", x, ly, lw, zeichnen);
        ly += kampfTabellen(g, x, ly, lw, zeichnen);

        ry += ueberschrift(g, "Energien", "", rx, ry, rw, zeichnen);
        String geld = d.geld.trim().isEmpty() ? "–" : d.geld.trim();
        int ne = energieWerte().size();
        // bis zu zwei Energien untereinander, ab drei als 2 × 2-Raster (spart Höhe); bei drei steht Geld im vierten Feld
        boolean raster = ne >= 3, geldImRaster = raster && ne % 2 == 1;
        float geldH = geldImRaster ? 0 : 3 + absatz(g, "Geld", geld, rx + 2, 0, rw - 2, 1f, false);
        int reihen = raster ? (ne + 1) / 2 : ne;
        float khMin = raster ? 41 : 27, khMax = raster ? 50 : 40;
        float energieMin = ne == 0 ? 0 : reihen * (khMin + 4) - 4;
        // Wunden (links 8 × 1 oder rechts 4 × 2) und Notizen (in einer Spaltenlücke oder unten) so legen, dass
        // insgesamt am wenigsten Höhe gebraucht wird; unten kosten die Notizen ihre Mindesthöhe extra
        float notizUnten = opt.notizseite ? NOTIZ_UNTEN_MIN : 0;
        float besteKosten = Float.MAX_VALUE;
        boolean wundenRechts = false;
        int notizWo = 0;   // 0 unten, 1 rechts, 2 links
        for (int wr = 0; wr < 2; wr++) {
            float lyC = ly + (wr == 1 ? 0 : 7 + wundenHoehe(lw));
            float ryC = ry + energieMin + geldH + (wr == 1 ? 7 + wundenHoehe(rw) : 0);
            for (int nw = 0; nw < (opt.notizseite && notizObenErlaubt ? 3 : 1); nw++) {
                float k = nw == 0 ? Math.max(lyC, ryC) + notizUnten
                        : nw == 1 ? Math.max(lyC, ryC + 7 + NOTIZ_KLEIN) : Math.max(lyC + 7 + NOTIZ_KLEIN, ryC);
                if (k < besteKosten - 0.01f) { besteKosten = k; wundenRechts = wr == 1; notizWo = nw; }
            }
        }
        if (!wundenRechts) {
            ly += 7;
            ly += wunden(g, x, ly, lw, 1, zeichnen);
        }
        boolean notizRechts = notizWo == 1, notizLinks = notizWo == 2;
        notizenOben = notizWo != 0;
        float rechtsFest = geldH + (wundenRechts ? 7 + wundenHoehe(rw) : 0) + (notizRechts ? 7 + NOTIZ_KLEIN : 0);
        float unten = Math.max(ly + (notizLinks ? 7 + NOTIZ_KLEIN : 0), ry + energieMin + rechtsFest);
        float rest = unten - ry - rechtsFest;
        // Karten so hoch, dass die Spalte mit dem Kampfteil abschließt (größere Felder zum Mitschreiben)
        float kh = reihen == 0 ? khMin : Math.max(khMin, Math.min(khMax, (rest + 4) / reihen - 4));
        float enh = raster ? energieRaster(g, rx, ry, rw, kh, zeichnen) : energieKarten(g, rx, ry, rw, kh, zeichnen);
        if (geldImRaster) {
            float cw = (rw - 6) / 2, cx = rx + cw + 6, cy = ry + enh - kh;
            if (zeichnen) {
                g.setColor(FILL);
                g.fill(new RoundRectangle2D.Float(cx, cy, cw, kh, 7, 7));
                g.setFont(F.bold(6.4f));
                g.setColor(ACCENT.darker());
                g.drawString("GELD", cx + 6, cy + 10);
                // eingetragenes Geld, darunter (oder ohne Geld ganz) Schreiblinien zum Mitschreiben
                int n = 0;
                if (!d.geld.trim().isEmpty()) {
                    g.setFont(F.reg(7.6f));
                    g.setColor(INK);
                    List<String> zl = wrap(g, geld, F.reg(7.6f), cw - 12);
                    int passt = 0;
                    while (passt < zl.size() && 20 + passt * 9.5f <= kh - 2) passt++;
                    for (; n < passt; n++) {
                        String z = zl.get(n);
                        // passt nicht alles ins Feld: letzte Zeile mit „…“ abschließen
                        if (n == passt - 1 && passt < zl.size()) {
                            FontMetrics fm = g.getFontMetrics();
                            while (z.contains(" ") && fm.stringWidth(z + " …") > cw - 12) z = z.substring(0, z.lastIndexOf(' '));
                            z = z.replaceAll("[·,\\s]+$", "") + " …";
                        }
                        g.drawString(fit(g, z, cw - 12), cx + 6, cy + 20 + n * 9.5f);
                    }
                }
                g.setColor(LINE.darker());
                for (float ly2 = cy + 21.5f + n * 9.5f + (n > 0 ? 2 : 0); ly2 <= cy + kh - 5; ly2 += 11)
                    g.draw(new Line2D.Float(cx + 6, ly2, cx + cw - 6, ly2));
            }
            ry += enh;
        } else {
            ry += enh;
            ry += 3;
            if (d.geld.trim().isEmpty()) {
                float gh = absatz(g, "Geld", " ", rx + 2, ry, rw - 2, 1f, zeichnen);
                if (zeichnen) {
                    g.setFont(F.bold(6.4f));
                    float lx = rx + 2 + g.getFontMetrics().stringWidth("GELD") + 5;
                    g.setColor(LINE.darker());
                    g.draw(new Line2D.Float(lx, ry + 8.5f, rx + rw, ry + 8.5f));
                }
                ry += gh;
            } else ry += absatzKombi(g, "Geld", geld, rx + 2, ry, rw - 2, 1f, 0, zeichnen, opt.notizseite);
        }
        if (wundenRechts) {
            ry += 7;
            ry += wunden(g, rx, ry, rw, 2, zeichnen);
        }
        if (notizRechts) ry += 7 + notizKlein(g, rx, ry + 7, rw, unten, zeichnen);
        if (notizLinks) ly += 7 + notizKlein(g, x, ly + 7, lw, unten, zeichnen);
        y = Math.max(ly, ry) + 9;

        // Vorteile, Nachteile, SF (und Ausrüstung) über die volle Breite in einem ruhigen Feld
        float pad = 7;
        float eh = eintraegeKombi(g, x + pad, y + pad, w - 2 * pad, s, inventar, false);
        if (eh > 0) {
            float bh = eh + 2 * pad - 4 * s;
            if (zeichnen) {
                g.setColor(FILL);
                g.fill(new RoundRectangle2D.Float(x, y, w, bh, 8, 8));
                eintraegeKombi(g, x + pad, y + pad, w - 2 * pad, s, inventar, true);
            }
            y += bh + 7 + zusatzAbstand;
        }

        y += listenKombi(g, x, y, w, s, y0 + hMax, zeichnen);
        return y - y0;
    }

    private static final float NOTIZ_ABSTAND = 15, NOTIZ_KLEIN = 11 + 3 * 13 + 1,
            NOTIZ_UNTEN_MIN = 17 + 2 + 14 + 2 * NOTIZ_ABSTAND + 4;
    /** Notizen stehen schon oben in einer Spaltenlücke (dann unten keine Mindesthöhe mehr nötig). */
    private boolean notizenOben;
    /** Darf der kleine Notizblock oben stehen? Nur, wenn sonst die Listen kleiner werden müssten. */
    private boolean notizObenErlaubt;

    /** Kleiner Notizblock: Beschriftung und Linien bis {@code unten} (mindestens drei). */
    private float notizKlein(Graphics2D g, float x, float y, float w, float unten, boolean zeichnen) {
        float h = Math.max(NOTIZ_KLEIN, unten - y);
        if (!zeichnen) return h;
        g.setFont(F.bold(6.2f));
        g.setColor(MUTED);
        g.drawString("NOTIZEN", x + 2, y + 7);
        g.setColor(LINE.darker());
        for (float ly = y + 11 + 13; ly <= y + h + 0.5f; ly += 13) g.draw(new Line2D.Float(x, ly, x + w, ly));
        return h;
    }

    /**
     * Talente und Magie in drei (bei sehr langen Listen vier) Spalten. Belegt die Magie nicht alle Spalten, stehen die Notizen rechts daneben
     * und laufen darunter über die volle Breite weiter. Sonst folgen die Notizen unten (mindestens drei Linien; die
     * Höhe dafür ist in der zurückgegebenen Höhe enthalten).
     */
    private float listenKombi(Graphics2D g, float x, float y, float w, float s, float unten, boolean zeichnen) {
        float y0 = y;
        float gap = 12, cw = (w - (listenSpalten - 1) * gap) / listenSpalten;
        List<Zeile> tal = talentZeilen();
        if (!tal.isEmpty()) {
            y += ueberschrift(g, "Talente", "", x, y, w, zeichnen);
            y += fluss(g, tal, x, y, w, listenSpalten, s, zeichnen) + 6;
        }
        List<Zeile> mag = magieZeilen();
        float notizOben = -1, notizX = x, magUnten = y;
        if (!mag.isEmpty()) {
            List<String> teile = new ArrayList<>();
            if (!d.zauber.isEmpty()) teile.add("Zauber");
            if (!d.rituale.isEmpty()) teile.add("Rituale");
            if (!d.liturgien.isEmpty()) teile.add("Liturgien");
            String titel = teile.size() == 1 ? teile.get(0)
                    : String.join(", ", teile.subList(0, teile.size() - 1)) + " und " + teile.get(teile.size() - 1);
            fluss(g, mag, x, y + 17, w, listenSpalten, s, false);
            int k = spaltenBenutzt;
            if (k < listenSpalten && opt.notizseite) {
                // Magie links, Notizen rechts daneben
                float mw = k * cw + (k - 1) * gap;
                notizX = x + mw + gap;
                ueberschrift(g, titel, "", x, y, mw, zeichnen);
                ueberschrift(g, "Notizen", "", notizX, y, x + w - notizX, zeichnen);
                notizOben = y + 17;
                y += 17;
                y += fluss(g, mag, x, y, w, listenSpalten, s, zeichnen) + 6;
                magUnten = y;
            } else {
                y += ueberschrift(g, titel, "", x, y, w, zeichnen);
                y += fluss(g, mag, x, y, w, listenSpalten, s, zeichnen) + 6;
            }
        }
        // der Abstand nach der letzten Liste (6 pt) entfällt, wenn darunter nichts mehr folgt – sonst bliebe unten
        // ein größerer Rand als oben und an den Seiten
        final float nachlauf = tal.isEmpty() && mag.isEmpty() ? 0 : 6;
        if (!opt.notizseite) return y - y0 - nachlauf;
        if (notizOben < 0) {
            // Notizen unten über die volle Breite, mindestens drei Linien (außer es gibt sie schon oben)
            float min = notizenOben ? 0 : NOTIZ_UNTEN_MIN;
            if (notizenOben && unten - y < NOTIZ_UNTEN_MIN) {
                // zu wenig für einen zweiten Notizblock: kleine Beschriftung und Linien, wenn mindestens zwei passen
                if (zeichnen && unten - y >= 11 + 13 + 13) {
                    g.setFont(F.bold(6.2f));
                    g.setColor(MUTED);
                    g.drawString("WEITERE NOTIZEN", x + 2, y + 9);
                    g.setColor(LINE.darker());
                    for (float ly = unten - 0.5f; ly >= y + 11 + 13 - 0.01f; ly -= 13) g.draw(new Line2D.Float(x, ly, x + w, ly));
                }
                return y - y0 - (zeichnen && unten - y >= 11 + 13 + 13 ? 0 : nachlauf);
            }
            notizenUnten = true;
            if (zeichnen) {
                ueberschrift(g, "Notizen", "", x, y, w, true);
                g.setColor(LINE.darker());
                // vom unteren Rand aus nach oben: die letzte Linie liegt genau am Rand (gleicher Rand wie oben/seitlich)
                for (float ly = unten - 0.5f; ly >= y + 19 + 14 - 0.01f; ly -= NOTIZ_ABSTAND) g.draw(new Line2D.Float(x, ly, x + w, ly));
            }
            return y - y0 + min;
        }
        if (zeichnen) {
            g.setColor(LINE.darker());
            for (float ly = unten - 0.5f; ly >= notizOben + 2 + 14 - 0.01f; ly -= NOTIZ_ABSTAND)
                g.draw(new Line2D.Float(ly < magUnten ? notizX : x, ly, x + w, ly));
        }
        return y - y0 - nachlauf;
    }

    /** Zwei Kachelgruppen in einer Reihe (links Basiswerte, rechts Kampfwerte), getrennt durch einen größeren Abstand. */
    private void zweiGruppen(Graphics2D g, List<String[]> a, List<String[]> b, float x, float y, float w, float h) {
        int n = a.size() + b.size();
        if (n == 0) return;
        float gap = 4, trenn = b.isEmpty() || a.isEmpty() ? gap : 12;
        float tw = (w - gap * (n - 2) - trenn) / n;
        if (b.isEmpty() || a.isEmpty()) tw = (w - gap * (n - 1)) / n;
        float tx = x;
        for (int i = 0; i < n; i++) {
            boolean kampf = i >= a.size();
            String[] k = kampf ? b.get(i - a.size()) : a.get(i);
            if (kampf && i == a.size() && i > 0) tx += trenn - gap;
            g.setColor(kampf ? ACCENT_SOFT : FILL);
            g.fill(new RoundRectangle2D.Float(tx, y, tw, h, 7, 7));
            g.setFont(F.bold(6.2f));
            g.setColor(kampf ? ACCENT.darker() : MUTED);
            g.drawString(k[0], tx + 4.5f, y + 8.5f);
            float gr = 12;
            g.setFont(F.bold(gr));
            while (gr > 7 && g.getFontMetrics().stringWidth(k[1]) > tw - 8) { gr -= 0.5f; g.setFont(F.bold(gr)); }
            g.setColor(INK);
            // in schmalen Kacheln den Wert rechts neben die Beschriftung rücken (sonst liest man „INI11“)
            float lw = g.getFontMetrics(F.bold(6.2f)).stringWidth(k[0]) + 4.5f + 2.5f;
            float vw = g.getFontMetrics().stringWidth(k[1]);
            if (tx + (tw - vw) / 2 < tx + lw) g.drawString(k[1], Math.min(tx + lw, tx + tw - vw - 2), y + h * 0.66f);
            else center(g, k[1], tx, tw, y + h * 0.66f);
            // Unterschrift in lesbarer Größe: lieber gekürztes ganzes Wort als „…“, notfalls weglassen
            g.setFont(F.reg(6f));
            g.setColor(MUTED);
            String u = kurz(k[2]);
            if (g.getFontMetrics().stringWidth(u) <= tw - 3) center(g, u, tx, tw, y + h - 3.5f);
            tx += tw + gap;
        }
    }

    private static String kurz(String n) {
        switch (n) {
            case "Magieresistenz": return "Magieres.";
            case "Wundschwelle": return "Wundschw.";
            case "Sozialstatus": return "Sozialst.";
            case "Behinderung": return "Behind.";
            default: return n;
        }
    }

    /** Wunden 4 × 2; breite Kacheln einzeilig (Zone links, Kästchen rechts), schmale zweizeilig. */
    private static float wundenHoehe(float w) {
        return 12 + 2 * wundKachel(w) + 4;
    }

    private static float wundKachel(float w) {
        return (w - 12) / 4 >= 66 ? 16 : 24;
    }

    /** Wunden je Trefferzone (je drei Kästchen zum Ankreuzen), mit dem Zonen-RS, falls bekannt. */
    private float wunden(Graphics2D g, float x, float y, float w, int reihen, boolean zeichnen) {
        String[][] zonen = {{"Kopf", "Kopf"}, {"Brust", "Brust"}, {"Rücken", "Rücken"}, {"Bauch", "Bauch"},
                {"Arm l.", "L. Arm"}, {"Arm r.", "R. Arm"}, {"Bein l.", "L. Bein"}, {"Bein r.", "R. Bein"}};
        float h = wundenHoehe(w);
        if (!zeichnen) return h;
        g.setFont(F.bold(6.4f));
        g.setColor(MUTED);
        g.drawString("WUNDEN", x + 2, y + 7.5f);
        float tx0 = x + 2 + g.getFontMetrics().stringWidth("WUNDEN") + 6;
        if (!d.wundschwelle.isEmpty()) {
            g.setFont(F.bold(7.4f));
            g.setColor(INK);
            String ws = "Wundschwelle " + d.wundschwelle;
            g.drawString(ws, tx0, y + 7.5f);
            tx0 += g.getFontMetrics().stringWidth(ws) + 5;
        }
        float gap = 4, tw = (w - gap * 3) / 4, th = wundKachel(w), b = 10;
        boolean einzeilig = th < 20;
        // passt „RS 4“ nicht bei jeder Zone, überall nur die Zahl (einheitlich) und oben ein Hinweis darauf
        boolean nurZahl = false, rsDa = false;
        for (String[] zz : zonen) {
            String rs = d.zonen.get(zz[1]);
            if (rs == null || rs.isEmpty()) continue;
            if (!rs.trim().equals("0")) rsDa = true;
            float zw = g.getFontMetrics(F.bold(6.2f)).stringWidth(zz[0].toUpperCase(Locale.GERMAN));
            float rr = einzeilig ? tw - 4 - 3 * b - 2 * 2.5f - 4 : tw - 4;
            if (4 + zw + 4 + g.getFontMetrics(F.reg(6f)).stringWidth("RS " + rs) > rr) nurZahl = true;
        }
        g.setFont(F.reg(6.4f));
        g.setColor(MUTED);
        g.drawString(fit(g, rsDa && nurZahl ? "je Zone ankreuzen · Zahl = Zonen-RS" : "je Zone ankreuzen", x + w - tx0), tx0, y + 7.5f);
        for (int i = 0; i < zonen.length; i++) {
            float tx = x + (i % 4) * (tw + gap), ty = y + 12 + (i / 4) * (th + gap);
            g.setColor(FILL);
            g.fill(new RoundRectangle2D.Float(tx, ty, tw, th, 6, 6));
            g.setFont(F.bold(6.2f));
            g.setColor(MUTED);
            float lb = einzeilig ? ty + 10.5f : ty + 8f;
            String zl = zonen[i][0].toUpperCase(Locale.GERMAN);
            g.drawString(zl, tx + 4, lb);
            String rs = d.zonen.get(zonen[i][1]);
            float bx = einzeilig ? tx + tw - 4 - 3 * b - 2 * 2.5f : tx + 4, by = einzeilig ? ty + 3 : ty + 11;
            // ohne Rüstung (überall 0) keine Zahlen – die sähen sonst wie Wundenzähler aus
            if (rsDa && rs != null && !rs.isEmpty()) {
                float zw = g.getFontMetrics().stringWidth(zl);
                g.setFont(F.reg(6f));
                g.setColor(WERT_LEISE);
                String rt = "RS " + rs;
                float rr = einzeilig ? bx - 4 : tx + tw - 4;
                if (nurZahl) rt = rs;
                if (tx + 4 + zw + 3 + g.getFontMetrics().stringWidth(rt) <= rr) right(g, rt, rr, lb);
            }
            for (int k = 0; k < 3; k++) {
                g.setColor(WHITE);
                g.fill(new RoundRectangle2D.Float(bx + k * (b + 2.5f), by, b, b, 2, 2));
                g.setColor(LINE.darker());
                g.draw(new RoundRectangle2D.Float(bx + k * (b + 2.5f), by, b, b, 2, 2));
            }
        }
        return h;
    }

    /** Getragene Rüstung des gewählten Sets (höchstens zwei Zeilen), im Stil der Schildzeile. */
    private float ruestungZeile(Graphics2D g, float x, float y, float w, boolean zeichnen) {
        if (d.ruestungen.isEmpty()) return 0;
        List<String> teile = new ArrayList<>();
        for (SheetData.Ruestung r : d.ruestungen)
            teile.add(r.name + (r.rs.isEmpty() || "*".equals(r.rs) ? "" : "\u00A0(RS\u00A0" + r.rs + (r.be.isEmpty() ? "" : ",\u00A0BE\u00A0" + r.be) + ")"));
        String typ = "RÜSTUNG";
        g.setFont(F.bold(6.2f));
        float tx = x + 2 + g.getFontMetrics().stringWidth(typ) + 5;
        List<String> zeilen = new ArrayList<>();
        for (String z : wrap(g, String.join(" · ", teile), F.reg(7.6f), x + w - tx))
            zeilen.add(z.replaceAll("\\s*·$", "").replaceAll("^·\\s*", ""));
        if (zeilen.size() > 2) {
            StringBuilder zweite = new StringBuilder(zeilen.get(1));
            for (int i = 2; i < zeilen.size(); i++) zweite.append(' ').append(zeilen.get(i));
            zeilen = new ArrayList<>(zeilen.subList(0, 1));
            zeilen.add(zweite.toString());
        }
        if (zeichnen) {
            g.setFont(F.bold(6.2f));
            g.setColor(MUTED);
            g.drawString(typ, x + 2, y + 8);
            g.setFont(F.reg(7.6f));
            g.setColor(INK);
            for (int i = 0; i < zeilen.size(); i++) g.drawString(fit(g, zeilen.get(i), x + w - tx), tx, y + 8 + i * 10);
        }
        return 1 + zeilen.size() * 10;
    }

    /** Kopf wie bei den Kacheln, mit dem Steckbrief als dritter Zeile. */
    /** Zeichen, die die Schrift nicht kennt (sonst Ersatzkästchen), weglassen. */
    private static String darstellbar(Font f, String t) {
        if (f.canDisplayUpTo(t) < 0) return t;
        StringBuilder b = new StringBuilder();
        t.codePoints().forEach(c -> { if (f.canDisplay(c)) b.appendCodePoint(c); });
        return b.toString().replaceAll("\\s+", " ").trim();
    }

    private float kopfKombi(Graphics2D g, float x, float y, float w, boolean zeichnen) {
        List<String[]> st = steckbrief();
        // immer drei Zeilen: rechts unter den AP steht das Datum des Ausdrucks (statt in der Fußzeile);
        // Grundlinien so gesetzt, dass die Oberkante des Namens genau am oberen Rand liegt (wie links und rechts)
        float h = 43.5f;
        if (!zeichnen) return h;
        // Name und Herkunft dürfen bis kurz vor die AP-Angaben reichen (so breit, wie diese tatsächlich sind)
        float apW = g.getFontMetrics(F.bold(12.5f)).stringWidth(d.apGesamt + " AP") + 14;
        float freiW = g.getFontMetrics(F.reg(8)).stringWidth(d.apFrei + " AP frei") + 14;
        String name = darstellbar(F.bold(16), d.name.trim().isEmpty() ? "Unbenannter Held" : d.name.trim());
        float ng = 16;
        g.setFont(F.bold(ng));
        while (ng > 12 && g.getFontMetrics().stringWidth(name) > w - apW) { ng -= 0.5f; g.setFont(F.bold(ng)); }
        g.setColor(INK);
        g.drawString(fit(g, name, w - apW), x, y + 11.5f);
        g.setFont(F.reg(8.4f));
        g.setColor(MUTED);
        // Tarnidentität hinter der Profession (wie im vollständigen Bogen) – in der Steckbriefzeile wäre sie neben dem
        // Datum oft nicht mehr zu sehen
        String sub = join(" · ", d.rasse, d.kultur, d.profession,
                d.tarnidentitaet.trim().isEmpty() ? "" : "Tarnidentität: " + d.tarnidentitaet.trim());
        g.drawString(fit(g, sub, w - freiW), x, y + 24.5f);
        // Datum rechts in der dritten Zeile; der Steckbrief endet davor
        String stand = "Gedruckt " + new java.text.SimpleDateFormat("dd.MM.yyyy").format(new java.util.Date());
        g.setFont(F.reg(7.4f));
        g.setColor(MUTED);
        right(g, stand, x + w, y + 35.5f);
        float rechts = x + w - g.getFontMetrics().stringWidth(stand) - 12;
        // Steckbrief: „Geschlecht weiblich · Alter 29 Jahre …“, Bezeichnungen leiser
        float tx = x;
        for (int i = 0; i < st.size(); i++) {
            String[] e = st.get(i);
            String lab = e[0].toUpperCase(Locale.GERMAN);
            // erst prüfen, ob der Eintrag noch passt – sonst bliebe ein einzelner Trennpunkt am Zeilenende stehen
            float lw = g.getFontMetrics(F.reg(6.4f)).stringWidth(lab);
            if ((i > 0 ? tx + 10 : tx) + lw + 20 > rechts) break;
            if (i > 0) {
                g.setFont(F.reg(7.2f));
                g.setColor(LINE.darker());
                g.drawString("·", tx + 3, y + 35.5f);
                tx += 10;
            }
            g.setFont(F.reg(6.4f));
            g.setColor(MUTED);
            g.drawString(lab, tx, y + 35.5f);
            tx += g.getFontMetrics().stringWidth(lab) + 3;
            g.setFont(F.reg(7.4f));
            g.setColor(INK);
            String v = fit(g, e[1], rechts - tx);
            g.drawString(v, tx, y + 35.5f);
            tx += g.getFontMetrics().stringWidth(v);
        }
        g.setFont(F.bold(12.5f));
        g.setColor(INK);
        right(g, d.apGesamt + " AP", x + w, y + 11.5f);
        g.setFont(F.reg(8));
        g.setColor(d.apFrei > 0 ? ACCENT : MUTED);
        right(g, d.apFrei + " AP frei", x + w, y + 24.5f);
        g.setColor(ACCENT);
        g.fill(new Rectangle2D.Float(x, y + h - 3, w, 1.6f));
        return h;
    }

    /** Energien als Karten: Kürzel, Schwellen ½ ⅓ ¼, Maximum und ein großes Feld für den aktuellen Wert. */
    private float energieKarten(Graphics2D g, float x, float y, float w, float kh, boolean zeichnen) {
        List<String[]> e = energieWerte();
        float gap = 4;
        if (zeichnen) {
            for (int i = 0; i < e.size(); i++) {
                float cy = y + i * (kh + gap);
                float m = (kh - 25) / 2;   // Inhalt senkrecht mittig
                g.setColor(FILL);
                g.fill(new RoundRectangle2D.Float(x, cy, w, kh, 7, 7));
                g.setFont(F.bold(9.5f));
                g.setColor(ACCENT.darker());
                g.drawString(e.get(i)[0], x + 7, cy + m + 11);
                g.setFont(F.reg(6.5f));
                g.setColor(WERT_LEISE);
                String unter = e.get(i)[2];
                if (unter.isEmpty()) unter = "AE".equals(e.get(i)[0]) && !d.aspReg.trim().isEmpty() ? "Reg. " + d.aspReg.trim()
                        : "";   // kein Langname als Unterzeile („KE – Karmaenergie“ sagt nichts Neues)
                if (g.getFontMetrics().stringWidth(unter) > w * 0.53f - 34) unter = unter.replace(" · ", "  ");
                g.drawString(fit(g, unter, w * 0.53f - 34), x + 7, cy + m + 20.5f);
                float bw = w * 0.47f, bx = x + w - bw - 4;
                g.setFont(F.bold(15));
                g.setColor(INK);
                right(g, e.get(i)[1], bx - 7, cy + m + 16);
                g.setFont(F.bold(5.6f));
                g.setColor(MUTED);
                right(g, "MAX", bx - 7, cy + m + 23);
                g.setColor(WHITE);
                g.fill(new RoundRectangle2D.Float(bx, cy + 3.5f, bw, kh - 7, 5, 5));
                g.setColor(LINE.darker());
                g.draw(new RoundRectangle2D.Float(bx, cy + 3.5f, bw, kh - 7, 5, 5));
                g.setFont(F.reg(6f));
                g.setColor(MUTED);
                g.drawString("aktuell", bx + 3.5f, cy + 10f);
            }
        }
        return e.isEmpty() ? 0 : e.size() * (kh + gap) - gap;
    }

    /** Drei oder vier Energien als 2 × 2-Raster: oben Kürzel, Schwellen und Maximum, darunter das Feld „aktuell“. */
    private float energieRaster(Graphics2D g, float x, float y, float w, float kh, boolean zeichnen) {
        List<String[]> e = energieWerte();
        float gap = 4, gx = 6, cw = (w - gx) / 2;
        if (zeichnen) {
            for (int i = 0; i < e.size(); i++) {
                float cx = x + (i % 2) * (cw + gx), cy = y + (i / 2) * (kh + gap);
                g.setColor(FILL);
                g.fill(new RoundRectangle2D.Float(cx, cy, cw, kh, 7, 7));
                g.setFont(F.bold(9.5f));
                g.setColor(ACCENT.darker());
                g.drawString(e.get(i)[0], cx + 6, cy + 11.5f);
                float lx = cx + 6 + g.getFontMetrics().stringWidth(e.get(i)[0]) + 4;
                g.setFont(F.bold(12.5f));
                g.setColor(INK);
                right(g, e.get(i)[1], cx + cw - 6, cy + 12.5f);
                float mx = cx + cw - 6 - g.getFontMetrics().stringWidth(e.get(i)[1]) - 4;
                g.setFont(F.reg(6.5f));
                g.setColor(WERT_LEISE);
                String unter = e.get(i)[2];
                if (unter.isEmpty()) unter = "AE".equals(e.get(i)[0]) && !d.aspReg.trim().isEmpty() ? "Reg. " + d.aspReg.trim()
                        : "";   // kein Langname als Unterzeile („KE – Karmaenergie“ sagt nichts Neues)
                unter = unter.replace(" · ", "  ");   // im Raster einheitlich ohne Trennpunkte
                if (g.getFontMetrics().stringWidth(unter) > mx - lx) unter = unter.replace("  ", " ").replace("½ ", "½").replace("⅓ ", "⅓").replace("¼ ", "¼");
                String us = fit(g, unter, mx - lx);
                g.drawString(us, lx, cy + 11.5f);
                float by = cy + 16.5f, bh = kh - 20.5f;
                g.setColor(WHITE);
                g.fill(new RoundRectangle2D.Float(cx + 5, by, cw - 10, bh, 5, 5));
                g.setColor(LINE.darker());
                g.draw(new RoundRectangle2D.Float(cx + 5, by, cw - 10, bh, 5, 5));
                g.setFont(F.reg(6f));
                g.setColor(MUTED);
                g.drawString("aktuell", cx + 8, by + 7);
            }
        }
        int reihen = (e.size() + 1) / 2;
        return reihen == 0 ? 0 : reihen * (kh + gap) - gap;
    }

    /**
     * Vorteile, Nachteile, SF (etwas luftiger gesetzt); dazu (wenn Platz ist) Ausrüstung ohne die schon im Kampfteil
     * genannten Stücke, höchstens drei Zeilen, und Begleiter.
     */
    private float eintraegeKombi(Graphics2D g, float x, float y, float w, float s, boolean inventar, boolean zeichnen) {
        List<String> vor = new ArrayList<>(), nach = new ArrayList<>(), sf = new ArrayList<>();
        for (SheetData.Eintrag e : d.vorteile) (e.nachteil ? nach : vor).add(name(e));
        for (SheetData.Eintrag e : d.sf) sf.add(name(e));
        List<String[]> abs = new ArrayList<>();
        // Einträge von Ausrüstung und Begleitern als Liste (Namen können selbst Kommas enthalten)
        Map<String, List<String>> listen = new HashMap<>();
        abs.add(new String[]{"Vorteile", String.join(", ", vor), "0"});
        abs.add(new String[]{"Nachteile", String.join(", ", nach), "0"});
        abs.add(new String[]{"Sonderfertigkeiten", String.join(", ", sf), "0"});
        if (inventar) {
            Set<String> kampf = new HashSet<>();
            for (SheetData.Nahkampfwaffe n : d.nahkampf) kampf.add(n.name.trim());
            for (SheetData.Fernkampfwaffe f : d.fernkampf) kampf.add(f.name.trim());
            for (SheetData.Schild sc : d.schilde) kampf.add(sc.name.trim());
            for (SheetData.Ruestung r : d.ruestungen) kampf.add(r.name.trim());
            List<String> aus = new ArrayList<>(), beg = new ArrayList<>();
            for (SheetData.Gegenstand gg : d.inventar) {
                String n = gg.name.trim();
                if (gg.begleiter || n.isEmpty() || kampf.contains(n)) continue;
                aus.add(("1".equals(gg.anzahl) || gg.anzahl.isEmpty() ? "" : gg.anzahl + "× ") + n);
            }
            // Begleiter nur mit eingeschalteter Option „Begleiter“ (wie die Begleiter-Seite im vollständigen Bogen)
            for (SheetData.Begleiter bg : opt.begleiter ? d.begleiter : Collections.<SheetData.Begleiter>emptyList()) {
                String n = bg.name.trim().isEmpty() ? bg.grundlage : bg.name + (bg.grundlage.isEmpty() ? "" : " (" + bg.grundlage + ")");
                if (!n.trim().isEmpty()) beg.add(n.trim());
            }
            abs.add(new String[]{"Ausrüstung", String.join(", ", aus), String.valueOf(ausZeilen)});
            abs.add(new String[]{"Begleiter", String.join(", ", beg), "2"});
            listen.put("Ausrüstung", aus);
            listen.put("Begleiter", beg);
        }
        float h = 0;
        for (String[] t : abs) {
            boolean ausruestung = "Ausrüstung".equals(t[0]);
            // Ausrüstung mit Schreiblinie zum Nachtragen – auch ohne Gegenstände (dann eine leere Zeile)
            if (t[1].isEmpty() && !(ausruestung && opt.notizseite)) continue;
            eintragsListe = listen.get(t[0]);
            h += absatzKombi(g, t[0], t[1], x, y + h, w, s, Integer.parseInt(t[2]), zeichnen, ausruestung && opt.notizseite) + 4 * s;
            eintragsListe = null;
        }
        return h;
    }

    /** Einträge des gerade gesetzten Absatzes, falls als Liste bekannt (sonst wird an „, “ getrennt). */
    private List<String> eintragsListe;

    /** Text umbrechen; die erste Zeile ist um die Beschriftung ({@code lbw}) kürzer. */
    private static List<String> umbrechen(Graphics2D g, String text, Font tf, float w, float lbw) {
        List<String> zeilen = new ArrayList<>();
        String rest = text;
        List<String> erste = wrap(g, rest, tf, w - lbw);
        if (!erste.isEmpty()) {
            zeilen.add(erste.get(0));
            rest = rest.substring(Math.min(rest.length(), erste.get(0).length())).trim();
            if (!rest.isEmpty()) zeilen.addAll(wrap(g, rest, tf, w));
        }
        return zeilen;
    }

    /** Einträge einer Aufzählung „a, b (c, d), e“ – Kommas in Klammern trennen nicht. */
    private static List<String> eintraegeOben(String text) {
        List<String> l = new ArrayList<>();
        int tiefe = 0, start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(' || c == '[') tiefe++;
            else if ((c == ')' || c == ']') && tiefe > 0) tiefe--;
            else if (c == ',' && tiefe == 0 && i + 1 < text.length() && text.charAt(i + 1) == ' ') {
                l.add(text.substring(start, i).trim());
                start = i + 2;
            }
        }
        l.add(text.substring(start).trim());
        return l;
    }

    /** Wie {@link #absatz}, mit etwas mehr Zeilenabstand und auf Wunsch höchstens {@code max} Zeilen (dann „…“). */
    private float absatzKombi(Graphics2D g, String label, String text, float x, float y, float w, float s, int max, boolean zeichnen) {
        return absatzKombi(g, label, text, x, y, w, s, max, zeichnen, false);
    }

    /**
     * @param schreiblinie hinter dem Text eine Linie bis zum Rand, wenn auf der letzten Zeile noch Platz ist
     *                     (zum Nachtragen, z. B. weiterer Münzen oder Gegenstände); bei leerem Text eine ganze Linie
     */
    private float absatzKombi(Graphics2D g, String label, String text, float x, float y, float w, float s, int max, boolean zeichnen,
                              boolean schreiblinie) {
        Font lf = F.bold(Math.max(6f, 6.4f * s)), tf = F.reg(7.6f * s);
        float lh = 10.6f * s;
        float lbw = g.getFontMetrics(lf).stringWidth(label.toUpperCase(Locale.GERMAN)) + 5;
        List<String> zeilen = umbrechen(g, text, tf, w, lbw);
        boolean gekuerzt = false;
        if (max > 0 && zeilen.size() > max) {
            gekuerzt = true;
            // möglichst an einer Eintragsgrenze kürzen (nicht mitten in „(Pferd: …“) und sagen, wie viele fehlen
            List<String> eintraege = eintragsListe != null ? eintragsListe : eintraegeOben(text);
            List<String> passend = null;
            for (int k = eintraege.size() - 1; k >= 1 && passend == null; k--) {
                int fehlt = eintraege.size() - k;
                String t = String.join(", ", eintraege.subList(0, k)) + " … (+" + fehlt + (fehlt == 1 ? " weiterer)" : " weitere)");
                List<String> z = umbrechen(g, t, tf, w, lbw);
                if (z.size() <= max) passend = z;
            }
            if (passend != null) zeilen = passend;
            else {
                zeilen = new ArrayList<>(zeilen.subList(0, max));
                String l = zeilen.get(max - 1);
                FontMetrics fm = g.getFontMetrics(tf);
                float bw = max == 1 ? w - lbw : w;
                while (l.contains(" ") && fm.stringWidth(l + " …") > bw) l = l.substring(0, l.lastIndexOf(' '));
                zeilen.set(max - 1, l.replaceAll("[,\\s]+$", "") + " …");
            }
        }
        if (zeichnen) {
            g.setFont(lf);
            g.setColor(ACCENT.darker());
            g.drawString(label.toUpperCase(Locale.GERMAN), x, y + 7.2f * s);
            g.setFont(tf);
            g.setColor(INK);
            for (int i = 0; i < zeilen.size(); i++) g.drawString(zeilen.get(i), i == 0 ? x + lbw : x, y + 7.4f * s + i * lh);
            if (schreiblinie && !gekuerzt) {
                int letzte = Math.max(0, zeilen.size() - 1);
                float ende = zeilen.isEmpty() ? x + lbw - 2
                        : (letzte == 0 ? x + lbw : x) + g.getFontMetrics(tf).stringWidth(zeilen.get(letzte));
                float lx = ende + 6;
                if (x + w - lx >= 40) {
                    g.setColor(LINE.darker());
                    float ly = y + 8.6f * s + letzte * lh;
                    g.draw(new Line2D.Float(lx, ly, x + w, ly));
                }
            }
        }
        return Math.max(1, zeilen.size()) * lh;
    }

    // ================================================================== Gestaltung „Seitenleiste“

    // ================================================================== gemeinsame Bausteine

    private float ueberschrift(Graphics2D g, String t, String zusatz, float x, float y, float w, boolean zeichnen) {
        if (zeichnen) {
            g.setColor(ACCENT);
            g.fill(new Rectangle2D.Float(x, y + 2, 2.5f, 10));
            g.setFont(F.bold(9.5f));
            g.setColor(INK);
            g.drawString(t, x + 7, y + 11);
            float tx = x + 7 + g.getFontMetrics().stringWidth(t) + 6;
            if (!zusatz.isEmpty()) {
                g.setFont(F.reg(7));
                g.setColor(MUTED);
                g.drawString(zusatz, tx, y + 11);
                tx += g.getFontMetrics().stringWidth(zusatz) + 6;
            }
            g.setColor(LINE);
            if (tx < x + w) g.draw(new Line2D.Float(tx, y + 8, x + w, y + 8));
        }
        return 17;
    }

    private void kachelReihe(Graphics2D g, List<String[]> k, float x, float y, float w, float h, boolean primaer) {
        if (k.isEmpty()) return;
        float gap = 5, tw = (w - gap * (k.size() - 1)) / k.size();
        for (int i = 0; i < k.size(); i++) {
            float tx = x + i * (tw + gap);
            g.setColor(primaer ? ACCENT_SOFT : FILL);
            g.fill(new RoundRectangle2D.Float(tx, y, tw, h, 7, 7));
            g.setFont(F.bold(6.4f));
            g.setColor(primaer ? ACCENT.darker() : MUTED);
            g.drawString(k.get(i)[0], tx + 5, y + 9);
            float gr = primaer ? 14 : 12;
            g.setFont(F.bold(gr));
            while (gr > 7 && g.getFontMetrics().stringWidth(k.get(i)[1]) > tw - 8) { gr -= 0.5f; g.setFont(F.bold(gr)); }
            g.setColor(INK);
            center(g, k.get(i)[1], tx, tw, y + h * 0.62f);
            g.setFont(F.reg(6.2f));
            g.setColor(MUTED);
            center(g, fit(g, k.get(i)[2], tw - 4), tx, tw, y + h - 4);
        }
    }

    /** Nahkampf (mit Raufen/Ringen), Fernkampf, Schilde. */
    private float kampfTabellen(Graphics2D g, float x, float y, float w, boolean zeichnen) {
        float y0 = y;
        List<String[]> nk = new ArrayList<>();
        for (SheetData.Nahkampfwaffe n : d.nahkampf) nk.add(new String[]{n.name, n.at, n.pa, n.tp + (n.ausdauer ? " (A)" : ""), n.ini, distanz(n.dk)});
        if (!d.raufenAt.isEmpty()) nk.add(new String[]{"Raufen", d.raufenAt, d.raufenPa, d.raufenTp, "", "H"});
        if (!d.ringenAt.isEmpty()) nk.add(new String[]{"Ringen", d.ringenAt, d.ringenPa, d.ringenTp, "", "H"});
        float[] sp = {0, 0.48f, 0.58f, 0.68f, 0.84f, 0.92f, 1f};
        if (nk.isEmpty() && d.fernkampf.isEmpty() && d.schilde.isEmpty()) {
            // leere Zeilen zum Eintragen
            List<String[]> leer = new ArrayList<>();
            int belegt = 0;
            for (SheetData.Talent t : d.talente)
                if (("Raufen".equals(t.name) || "Ringen".equals(t.name)) && !t.at.isEmpty()) {
                    String tp = "Raufen".equals(t.name) ? d.raufenTp : d.ringenTp;
                    leer.add(new String[]{t.name, t.at, t.pa, tp.trim().isEmpty() ? "–" : tp, "–", "H"});
                    belegt++;
                }
            for (int i = 0; i < 3; i++) leer.add(new String[]{"", "", "", "", "", ""});
            float th = tabelle(g, new String[]{"Nahkampf", "AT", "PA", "TP", "INI", "DK"}, leer, sp, x, y, w, zeichnen);
            if (zeichnen) {
                g.setColor(LINE.darker());
                for (int i = belegt + 1; i <= belegt + 3; i++) g.draw(new Line2D.Float(x, y + 12 + i * 11.5f, x + w, y + 12 + i * 11.5f));
            }
            return th + 3 + ruestungZeile(g, x, y + th + 3, w, zeichnen);
        }
        if (nk.isEmpty() && d.fernkampf.isEmpty() && d.schilde.isEmpty()) {
            if (zeichnen) {
                g.setFont(F.reg(7.6f));
                g.setColor(MUTED);
                g.drawString("Keine Waffen im gewählten Ausrüstungsset", x + 2, y + 9);
            }
            return 13;
        }
        if (!nk.isEmpty()) y += tabelle(g, new String[]{"Nahkampf", "AT", "PA", "TP", "INI", "DK"}, nk, sp, x, y, w, zeichnen);
        if (!d.fernkampf.isEmpty()) {
            List<String[]> fk = new ArrayList<>();
            boolean lz = false;
            for (SheetData.Fernkampfwaffe f : d.fernkampf) if (!f.laden.trim().isEmpty()) lz = true;
            for (SheetData.Fernkampfwaffe f : d.fernkampf)
                fk.add(lz ? new String[]{f.name, f.fk, f.laden.trim().isEmpty() ? "–" : f.laden.trim(), f.tp, f.reichweite}
                        : new String[]{f.name, f.fk, f.tp, f.reichweite});
            if (!nk.isEmpty()) y += 4;
            // mit Ladezeit (LZ) steht TP genau unter der TP-Spalte des Nahkampfs
            if (lz) y += tabelle(g, new String[]{"Fernkampf", "FK", "LZ", "TP", "Reichweite"}, fk,
                    new float[]{0, 0.48f, 0.58f, 0.68f, 0.84f, 1f}, x, y, w, zeichnen);
            else y += tabelle(g, new String[]{"Fernkampf", "FK", "TP", "Reichweite"}, fk, new float[]{0, 0.48f, 0.58f, 0.72f, 1f}, x, y, w, zeichnen);
        }
        if (!d.schilde.isEmpty()) {
            y += 3;
            for (SheetData.Schild s : d.schilde) {
                String t = join(" · ", s.name, s.ini.isEmpty() ? "" : "INI " + s.ini, s.mod.isEmpty() ? "" : "AT/PA " + s.mod,
                        s.pa.isEmpty() ? "" : "PA " + s.pa);
                if (zeichnen) {
                    g.setFont(F.bold(6.2f));
                    g.setColor(MUTED);
                    String typ = (s.typ.isEmpty() ? "Schild" : s.typ).toUpperCase(Locale.GERMAN);
                    g.drawString(typ, x + 2, y + 8);
                    float tx = x + 2 + g.getFontMetrics().stringWidth(typ) + 5;
                    g.setFont(F.reg(7.6f));
                    g.setColor(INK);
                    g.drawString(fit(g, t, x + w - tx), tx, y + 8);
                }
                y += 11;
            }
        }
        if (d.schilde.isEmpty()) y += 3;
        y += ruestungZeile(g, x, y, w, zeichnen);
        return y - y0;
    }

    private float tabelle(Graphics2D g, String[] kopf, List<String[]> zeilen, float[] sp, float x, float y, float w, boolean zeichnen) {
        float kh = 12, zh = 11.5f;
        float h = kh + zeilen.size() * zh;
        if (!zeichnen) return h;
        g.setColor(ACCENT_SOFT);
        g.fill(new RoundRectangle2D.Float(x, y, w, kh, 5, 5));
        g.setFont(F.bold(6.2f));
        g.setColor(ACCENT.darker());
        for (int i = 0; i < kopf.length; i++) zelle(g, kopf[i].toUpperCase(Locale.GERMAN), x + sp[i] * w, (sp[i + 1] - sp[i]) * w, y + 8.4f, i > 0);
        float ry = y + kh;
        int n = 0;
        for (String[] z : zeilen) {
            if (n++ % 2 == 1) { g.setColor(FILL); g.fill(new Rectangle2D.Float(x, ry, w, zh)); }
            for (int i = 0; i < z.length && i < kopf.length; i++) {
                g.setFont(i == 0 ? F.bold(7.6f) : F.reg(7.6f));
                g.setColor(INK);
                zelle(g, z[i], x + sp[i] * w, (sp[i + 1] - sp[i]) * w, ry + 8.3f, i > 0);
            }
            ry += zh;
        }
        return h;
    }

    private void zelle(Graphics2D g, String t, float x, float w, float base, boolean mitte) {
        String s = fit(g, t == null ? "" : t, w - 4);
        if (mitte) center(g, s, x, w, base);
        else g.drawString(s, x + 3, base);
    }

    private float absatz(Graphics2D g, String label, String text, float x, float y, float w, float s, boolean zeichnen) {
        Font lf = F.bold(6.4f * s), tf = F.reg(7.6f * s);
        float lh = 9.6f * s;
        float lbw = g.getFontMetrics(lf).stringWidth(label.toUpperCase(Locale.GERMAN)) + 5;
        // erste Zeile neben der Beschriftung, weitere über die ganze Breite
        List<String> zeilen = new ArrayList<>();
        String rest = text;
        List<String> erste = wrap(g, rest, tf, w - lbw);
        if (!erste.isEmpty()) {
            zeilen.add(erste.get(0));
            rest = rest.substring(Math.min(rest.length(), erste.get(0).length())).trim();
            if (!rest.isEmpty()) zeilen.addAll(wrap(g, rest, tf, w));
        }
        if (zeichnen) {
            g.setFont(lf);
            g.setColor(ACCENT.darker());
            g.drawString(label.toUpperCase(Locale.GERMAN), x, y + 7.2f * s);
            g.setFont(tf);
            g.setColor(INK);
            for (int i = 0; i < zeilen.size(); i++) g.drawString(zeilen.get(i), i == 0 ? x + lbw : x, y + 7.4f * s + i * lh);
        }
        return Math.max(1, zeilen.size()) * lh;
    }

    // ---- Listen in Spalten (Talente, Zauber, Liturgien, Rituale)

    private static final class Zeile {
        final boolean kopf;
        final String a, b, c;
        /** Zusatz in kleinerer Schrift hinter dem Namen (Spezialisierung; nur Kombi) */
        String zusatz = "";
        /** Kopf einer in der nächsten Spalte fortgesetzten Gruppe (nur Kombi) */
        boolean forts;
        /** Eigenschaftswerte zur Probe („14/13/15“) bzw. Komplexität bei Sprachen; im Kopf die Spaltenüberschrift (nur Kombi) */
        String werte = "";
        /** schmale Wertespalte (Komplexität bei Sprachen/Schriften: nur ein, zwei Ziffern) */
        boolean schmal;
        Zeile(boolean kopf, String a, String b, String c) { this.kopf = kopf; this.a = a; this.b = b; this.c = c; }
    }

    private List<Zeile> talentZeilen() {
        Map<String, List<SheetData.Talent>> gruppen = new LinkedHashMap<>();
        for (SheetData.Talent t : d.talente) {
            if (t.meta && !opt.metatalente) continue;
            String gr = t.meta ? "Meta-Talente" : t.bereich.isEmpty() ? "Sonstige" : t.bereich;
            gruppen.computeIfAbsent(gr, k -> new ArrayList<>()).add(t);
        }
        List<SheetData.Talent> meta = gruppen.remove("Meta-Talente");
        if (meta != null) gruppen.put("Meta-Talente", meta);
        List<Zeile> z = new ArrayList<>();
        for (Map.Entry<String, List<SheetData.Talent>> e : gruppen.entrySet()) {
            boolean kampf = "Kampf".equals(e.getKey());
            boolean sprache = e.getKey().startsWith("Sprach") || e.getKey().startsWith("Schrift");
            Zeile kopf = new Zeile(true, gruppe(e.getKey()), kampf ? "AT/PA" : "Probe", "TaW");
            // wie im vollständigen Bogen: Werte der Eigenschaften neben der Probe, bei Sprachen/Schriften die Komplexität
            if (!kampf) kopf.werte = sprache ? "Kompl." : "Werte";
            kopf.schmal = sprache;
            z.add(kopf);
            for (SheetData.Talent t : e.getValue()) {
                String b = kampf ? (t.at.isEmpty() ? "" : t.at + (t.pa.isEmpty() ? "" : "/" + t.pa)) : t.probe;
                Zeile tz = new Zeile(false, t.name, b, String.valueOf(t.wert));
                if (!t.spez.isEmpty()) tz.zusatz = "(" + t.spez + ")";
                // effektive Behinderung – auch bei Kampftalenten: deren AT/PA enthalten die eBE noch nicht
                if (!t.be.trim().isEmpty())
                    tz.zusatz = (tz.zusatz + " " + t.be.trim().replace("BEx", "BE×").replace("->", "→")).trim();
                if (!kampf) {
                    String wv = (sprache ? t.k : t.probenwerte).trim();
                    tz.werte = wv.isEmpty() ? " " : wv;   // Spalte auch ohne Werte freihalten (bleibt bündig zum Kopf)
                    tz.schmal = sprache;
                }
                z.add(tz);
            }
        }
        return z;
    }

    /** Bei „Eigenschaft nach Wahl“ (Probe „**“) liefert Helden den Wert 0 – stattdessen „–“ zeigen. */
    private static String ohneWahlWert(String probe, String werte) {
        String[] p = probe.split("/"), w = werte.split("/");
        if (p.length != w.length) return werte;
        for (int i = 0; i < p.length; i++) if (p[i].trim().equals("**")) w[i] = "–";
        return String.join("/", w);
    }

    private List<Zeile> magieZeilen() {
        List<Zeile> z = new ArrayList<>();
        if (!d.zauber.isEmpty()) {
            Zeile zk = new Zeile(true, "Zauber", "Probe", "ZfW");
            zk.werte = "Werte";
            z.add(zk);
            for (SheetData.Zauber sp : d.zauber) {
                Zeile zz = new Zeile(false, sp.name, sp.probe, String.valueOf(sp.wert));
                zz.werte = sp.probenwerte.trim().isEmpty() ? " " : ohneWahlWert(sp.probe, sp.probenwerte.trim());
                z.add(zz);
            }
        }
        if (!d.rituale.isEmpty()) {
            boolean probe = false;
            for (SheetData.Ritual r : d.rituale) if (!r.probe.trim().isEmpty()) probe = true;
            z.add(new Zeile(true, "Rituale", probe ? "Probe" : "", ""));
            for (SheetData.Ritual r : d.rituale) z.add(new Zeile(false, r.name, r.probe, ""));
        }
        if (!d.liturgien.isEmpty()) {
            // Grad in der Wertspalte, gut lesbar
            z.add(new Zeile(true, "Liturgien", "", "Grad"));
            for (SheetData.Ritual r : d.liturgien) z.add(new Zeile(false, r.name, "", r.grad));
        }
        return z;
    }

    /** Verteilt die Zeilen gleichmäßig auf Spalten (Gruppenköpfe nie allein am Spaltenende) und gibt die Höhe zurück. */
    private float fluss(Graphics2D g, List<Zeile> z, float x, float y, float w, int spalten, float s, boolean zeichnen) {
        float lh = 9.4f * s + zeilenZusatz, kh = 13.5f * s + zeilenZusatz, gap = 12;
        float gesamt = 0;
        for (Zeile r : z) gesamt += r.kopf ? kh : lh;
        float ziel = gesamt / spalten;
        ziel = Math.max(ziel, kh + 7 * lh);   // kurze Listen nicht auf viele Spalten zerstreuen
        // Spalten ausgleichen: kleinste Zielhöhe suchen, bei der die letzte Spalte nicht länger wird als die übrigen
        // (sonst bleibt unter den ersten Spalten viel Platz frei, während die letzte bis zum Rand reicht)
        if (spalten > 1 && spaltenHoehe(z, ziel, spalten, lh, kh, true) > ziel + lh * 0.5f) {
            float lo = ziel, hi = gesamt + kh * spalten;
            for (int i = 0; i < 14; i++) {
                float m = (lo + hi) / 2;
                if (spaltenHoehe(z, m, spalten, lh, kh, true) > m + lh * 0.5f) lo = m; else hi = m;
            }
            // unter den passenden Zielen das mit der kleinsten höchsten Spalte
            float bestZ = hi, bestH = spaltenHoehe(z, hi, spalten, lh, kh, false);
            for (float m = ziel; m < hi; m += lh / 2) {
                float hm = spaltenHoehe(z, m, spalten, lh, kh, false);
                if (hm < bestH - 0.01f) { bestH = hm; bestZ = m; }
            }
            ziel = bestZ;
        }
        float cw = (w - gap * (spalten - 1)) / spalten;
        if (!zeichnen) {
            g.setFont(F.reg(7.4f * s));
            for (Zeile r : z) if (!r.kopf && g.getFontMetrics().stringWidth(r.a) > nameBreite(r, cw, s)) { namenGekuerzt = true; break; }
        }
        int spalte = 0;
        float cy = 0, hoechste = 0;
        for (int i = 0; i < z.size(); i++) {
            Zeile r = z.get(i);
            float rh = r.kopf ? kh : lh;
            float mitFolger = rh + folgeZeilen(z, i) * lh;
            if (cy > 0 && spalte < spalten - 1 && cy + mitFolger > ziel + lh * 0.5f && !einzelnerRest(z, i)) {
                hoechste = Math.max(hoechste, cy);
                spalte++;
                cy = 0;
                // Kombi: eine fortgesetzte Gruppe bekommt oben in der neuen Spalte ihren Kopf noch einmal
                if (!r.kopf) {
                    for (int k = i - 1; k >= 0; k--) {
                        Zeile kz = z.get(k);
                        if (!kz.kopf) continue;
                        Zeile fz = new Zeile(true, kz.a, kz.b, kz.c);
                        fz.forts = true;
                        fz.werte = kz.werte;
                        fz.schmal = kz.schmal;
                        if (zeichnen) zeile(g, fz, x + spalte * (cw + gap), y, cw, kh, s);
                        cy = kh;
                        break;
                    }
                }
            }
            if (zeichnen) zeile(g, r, x + spalte * (cw + gap), y + cy, cw, rh, s);
            cy += rh;
        }
        spaltenBenutzt = z.isEmpty() ? 0 : spalte + 1;
        return Math.max(hoechste, cy);
    }

    /**
     * Dieselbe Spaltenaufteilung wie in {@link #fluss}, nur gemessen: Höhe der letzten Spalte ({@code letzte}) oder
     * der höchsten Spalte.
     */
    private static float spaltenHoehe(List<Zeile> z, float ziel, int spalten, float lh, float kh, boolean letzte) {
        int spalte = 0;
        float cy = 0, hoechste = 0;
        for (int i = 0; i < z.size(); i++) {
            Zeile r = z.get(i);
            float rh = r.kopf ? kh : lh;
            float mitFolger = rh + folgeZeilen(z, i) * lh;
            if (cy > 0 && spalte < spalten - 1 && cy + mitFolger > ziel + lh * 0.5f && !einzelnerRest(z, i)) {
                hoechste = Math.max(hoechste, cy);
                spalte++;
                cy = 0;
                if (!r.kopf) for (int k = i - 1; k >= 0; k--) if (z.get(k).kopf) { cy = kh; break; }
            }
            cy += rh;
        }
        return letzte ? cy : Math.max(hoechste, cy);
    }

    /** Letzte Zeile einer Gruppe direkt nach einer anderen ihrer Zeilen: nicht allein in die nächste Spalte schieben. */
    private static boolean einzelnerRest(List<Zeile> z, int i) {
        return !z.get(i).kopf && i > 0 && !z.get(i - 1).kopf && (i + 1 >= z.size() || z.get(i + 1).kopf);
    }

    /** Ein Gruppenkopf bleibt mit bis zu zwei folgenden Zeilen zusammen (keine einzelne Zeile unten in der Spalte). */
    private static int folgeZeilen(List<Zeile> z, int i) {
        if (!z.get(i).kopf) return 0;
        int n = 0;
        for (int k = i + 1; k < z.size() && n < 2 && !z.get(k).kopf; k++) n++;
        return n;
    }

    /** Zahl der Spalten, die der letzte Aufruf von {@link #fluss} belegt hat. */
    private int spaltenBenutzt;

    /** wird beim Messen gesetzt, wenn ein Name in seiner Spalte gekürzt werden müsste */
    private boolean namenGekuerzt;

    /** Platz für den Namen einer Listenzeile – dieselbe Rechnung wie in {@link #zeile} (nur Kombi). */
    /** Behinderungsteil eines Zeilenzusatzes („BE×2“), sonst leer. */
    private static String beZusatz(String z) {
        int i = z.lastIndexOf("BE");
        if (i < 0) return "";
        int start = z.lastIndexOf(' ', i);
        String t = z.substring(start < 0 ? 0 : start + 1).trim();
        // „0→BE“, „-/BE“ usw.: vom letzten Leerzeichen vor dem „BE“-Teil an
        return t.startsWith("(") ? "" : t;
    }

    private float nameBreite(Zeile r, float w, float s) {
        float wertW = 16 * s;
        float probeW = (r.b.equals("AT/PA") || r.b.matches("\\d+(/\\d+)?")) ? Math.max(25 * s, 22) : Math.max(38 * s, 34);
        if (!r.werte.isEmpty()) { wertW += r.schmal ? Math.max(22 * s, 21) : Math.max(32 * s, 30); probeW += 3; }
        if (r.b.isEmpty() && r.c.isEmpty()) return w;
        return r.b.isEmpty() ? w - wertW - 3 : w - wertW - probeW - 3;
    }

    private void zeile(Graphics2D g, Zeile r, float x, float y, float w, float h, float s) {
        float wertW = 16 * s;
        // AT/PA-Spalte der Kampftalente ist schmaler (mehr Platz für den Namen); die Probe-Spalte nie schmaler,
        // als die (mindestens 6 pt große) Probe braucht
        float probeW = (r.b.equals("AT/PA") || r.b.matches("\\d+(/\\d+)?")) ? Math.max(25 * s, 22) : Math.max(38 * s, 34);
        // Spalte mit den Eigenschaftswerten zur Probe (zwischen Probe und TaW/ZfW)
        if (!r.werte.isEmpty()) {
            wertW += r.schmal ? Math.max(22 * s, 21) : Math.max(32 * s, 30);
            probeW += 3;   // etwas Luft zwischen Probe („MU/KL/CH“) und Werten
        }
        final float werteX = x + w - (!r.werte.isEmpty() ? wertW : 0);
        final float tawW = 16 * s;
        if (r.kopf) {
            g.setFont(F.bold(7.4f * s));
            g.setColor(ACCENT);
            // passt der Gruppenname nicht, lieber eine kurze ganze Form als ein abgeschnittenes Wort
            String kt = r.a;
            if (g.getFontMetrics().stringWidth(kt) > w - wertW - probeW - 5) kt = kurzerGruppenname(kt);
            float grenze = x + w - wertW - probeW - 5;
            float fw = g.getFontMetrics(F.reg(Math.max(6f, 5.6f * s))).stringWidth("Forts.");
            // fortgesetzte Gruppe: „Forts.“ nicht einfach weglassen – erst die kurze Form des Gruppennamens versuchen
            if (r.forts && x + g.getFontMetrics().stringWidth(kt) + 3 * s + fw >= grenze) {
                String k2 = kurzerGruppenname(r.a);
                if (x + g.getFontMetrics().stringWidth(k2) + 3 * s + fw < grenze) kt = k2;
            }
            kt = fit(g, kt, w - wertW - probeW - 4);
            g.drawString(kt, x, y + h - 4 * s);
            if (r.forts) {
                float fx = x + g.getFontMetrics().stringWidth(kt) + 3 * s;
                g.setFont(F.reg(Math.max(6f, 5.6f * s)));
                g.setColor(MUTED);
                if (fx + fw < grenze) g.drawString("Forts.", fx, y + h - 4 * s);
            }
            g.setFont(F.bold(Math.max(5.8f, 5.4f * s)));
            g.setColor(MUTED);
            if (!r.b.isEmpty()) g.drawString(r.b.toUpperCase(Locale.GERMAN), x + w - wertW - probeW, y + h - 4 * s);
            if (!r.werte.isEmpty()) {
                // schmale Spalte: „KOMPL.“ darf nicht an „TAW“ stoßen – dann kürzer
                float frei = x + w - g.getFontMetrics().stringWidth(r.c.toUpperCase(Locale.GERMAN)) - 3 - werteX;
                String wk = r.werte.toUpperCase(Locale.GERMAN);
                for (String alt : new String[]{"KPL.", "K."})
                    if (g.getFontMetrics().stringWidth(wk) > frei && "KOMPL.".equals(r.werte.toUpperCase(Locale.GERMAN))) wk = alt;
                g.drawString(wk, werteX, y + h - 4 * s);
            }
            if (!r.c.isEmpty()) right(g, r.c.toUpperCase(Locale.GERMAN), x + w, y + h - 4 * s);
            g.setColor(LINE);
            g.draw(new Line2D.Float(x, y + h - 1.5f * s, x + w, y + h - 1.5f * s));
            return;
        }
        float base = y + h - 2.4f * s;
        g.setFont(F.reg(7.4f * s));
        g.setColor(INK);
        if (r.b.isEmpty() && r.c.isEmpty()) {   // nur ein Name (z. B. Ritual ohne Probe): ganze Breite
            g.drawString(fit(g, r.a, w), x, base);
            return;
        }
        float nameW = r.b.isEmpty() ? w - wertW - 3 : w - wertW - probeW - 3;
        // eine reine Behinderungsangabe ist ein Spielwert: lieber den Namen kürzen als „BE×2“ weglassen
        String beZ = beZusatz(r.zusatz);
        float beW = beZ.isEmpty() ? 0 : g.getFontMetrics(F.reg(Math.max(6f, 5.9f * s))).stringWidth(beZ) + 2.5f * s;
        String nm = g.getFontMetrics().stringWidth(r.a) + beW > nameW && !beZ.isEmpty() ? fit(g, r.a, nameW - beW) : fit(g, r.a, nameW);
        g.drawString(nm, x, base);
        if (!r.zusatz.isEmpty()) {
            float zx = x + g.getFontMetrics().stringWidth(nm) + 2.5f * s;
            g.setFont(F.reg(Math.max(6f, 5.9f * s)));
            g.setColor(MUTED);
            // passt der Zusatz nicht ganz: Spezialisierung kürzen, die Behinderung aber vollständig behalten
            String zs = r.zusatz;
            if (g.getFontMetrics().stringWidth(zs) > x + nameW - zx && zs.startsWith("(") && !beZ.isEmpty()) {
                String sp = zs.substring(0, zs.length() - beZ.length()).trim();
                float bw = g.getFontMetrics().stringWidth(" " + beZ);
                sp = fit(g, sp, x + nameW - zx - bw);
                zs = sp.isEmpty() || sp.equals("…") ? beZ : sp + " " + beZ;
            }
            if (!zs.isEmpty()) g.drawString(fit(g, zs, x + nameW - zx), zx, base);
            g.setColor(INK);
        }
        g.setFont(F.reg(Math.max(6f, 6f * s)));
        // AT/PA der Kampftalente sind Spielwerte (kräftig), Proben-Kürzel nur Beschriftung (leise)
        g.setColor(r.b.matches("\\d+(/\\d+)?") ? INK : MUTED);
        g.drawString(fit(g, r.b, probeW - 2), x + w - wertW - probeW, base);
        if (!r.werte.isEmpty()) {
            // Eigenschaftswerte etwas kräftiger als die Probe: das ist die Zahl, gegen die gewürfelt wird
            g.setFont(F.reg(Math.max(6.3f, 6.3f * s)));
            g.setColor(INK);
            g.drawString(fit(g, r.werte, wertW - tawW - 3), werteX, base);
        }
        g.setFont(F.bold(7.6f * s));
        g.setColor(INK);
        right(g, r.c, x + w, base);
    }

    // ================================================================== Daten

    private List<String[]> eigenschaften() {
        String[][] e = {{"mut", "MU", "Mut"}, {"klugheit", "KL", "Klugheit"}, {"intuition", "IN", "Intuition"},
                {"charisma", "CH", "Charisma"}, {"fingerfertigkeit", "FF", "Fingerfertigkeit"}, {"gewandtheit", "GE", "Gewandtheit"},
                {"konstitution", "KO", "Konstitution"}, {"koerperkraft", "KK", "Körperkraft"}};
        List<String[]> l = new ArrayList<>();
        for (String[] x : e) {
            SheetData.Wert v = d.wert(x[0]);
            l.add(new String[]{x[1], v == null ? "–" : String.valueOf(v.akt), x[2]});
        }
        return l;
    }

    private List<String[]> basiswerte() {
        List<String[]> b = new ArrayList<>();
        add(b, "LE", "lebensenergie", "Lebensenergie");
        add(b, "AU", "ausdauer", "Ausdauer");
        if (d.magisch || d.akt("astralenergie") > 0) add(b, "AE", "astralenergie", "Astralenergie");
        if (d.geweiht || d.akt("karmaenergie") > 0) add(b, "KE", "karmaenergie", "Karmaenergie");
        add(b, "MR", "magieresistenz", "Magieresistenz");
        add(b, "INI", "initiative", "INI-Basis");
        add(b, "AT", "attacke", "AT-Basis");
        add(b, "PA", "parade", "PA-Basis");
        add(b, "FK", "fernkampf-basis", "FK-Basis");
        if (!d.wundschwelle.isEmpty()) b.add(new String[]{"WS", d.wundschwelle, "Wundschwelle"});
        add(b, "SO", "sozialstatus", "Sozialstatus");
        return b;
    }

    private void add(List<String[]> l, String k, String key, String name) {
        SheetData.Wert w = d.wert(key);
        if (w != null) l.add(new String[]{k, String.valueOf(w.akt), name});
    }

    /** {Kürzel, Maximum, „½ x · ⅓ y · ¼ z“} je Energie. */
    private List<String[]> energieWerte() {
        List<String[]> e = new ArrayList<>();
        String[][] k = {{"LE", "lebensenergie"}, {"AU", "ausdauer"}, {"AE", "astralenergie"}, {"KE", "karmaenergie"}};
        for (String[] x : k) {
            SheetData.Wert w = d.wert(x[1]);
            if (w == null || w.akt <= 0) continue;
            if (x[0].equals("AE") && !(d.magisch || w.akt > 0)) continue;
            e.add(new String[]{x[0], String.valueOf(w.akt), w.has50 ? "½ " + w.akt50 + " · ⅓ " + w.akt33 + " · ¼ " + w.akt25 : ""});
        }
        return e;
    }

    private List<String[]> steckbrief() {
        List<String[]> s = new ArrayList<>();
        String[][] f = {{"Geschlecht", d.geschlecht}, {"Alter", d.alter.isEmpty() ? "" : d.alter + " Jahre"},
                {"Größe", d.groesse.isEmpty() ? "" : d.groesse + " cm"}, {"Gewicht", d.gewicht.isEmpty() ? "" : d.gewicht + " Stein"},
                {"Haare", d.haarfarbe}, {"Augen", d.augenfarbe}, {"Stand", d.stand}};
        for (String[] x : f) if (!x[1].trim().isEmpty()) s.add(x);
        return s;
    }

    private int belegteSets() {
        int n = 0;
        for (String[] k : d.kampfsets) if (!"leer".equals(k[2])) n++;
        return n;
    }

    private static String name(SheetData.Eintrag e) {
        String n = e.vollName.isEmpty() ? e.name : e.vollName;
        return n.replaceAll("\\[[^\\]]*\\]\\s*", "").trim();
    }

    private static String kurzerGruppenname(String n) {
        switch (n) {
            case "Gesellschaftliche Talente": return "Gesellschaft";
            case "Körperliche Talente": return "Körperlich";
            case "Wissenstalente": return "Wissen";
            case "Handwerkstalente": return "Handwerk";
            case "Naturtalente": return "Natur";
            case "Kampftalente": return "Kampf";
            default: return n;
        }
    }

    private static String gruppe(String bereich) {
        switch (bereich) {
            case "Kampf": return "Kampftalente";
            case "Körperlich": return "Körperliche Talente";
            case "Gesellschaft": return "Gesellschaftliche Talente";
            case "Natur": return "Naturtalente";
            case "Wissen": return "Wissenstalente";
            case "Sprachen": return "Sprachen";
            case "Schriften": return "Schriften";
            case "Handwerk": return "Handwerkstalente";
            case "Gaben": return "Gaben";
            default: return bereich;
        }
    }

    private static String distanz(String dk) {
        return dk == null ? "" : dk.trim();
    }

    // ================================================================== Text-Helfer

    private static String join(String sep, String... t) {
        StringBuilder b = new StringBuilder();
        for (String s : t) if (s != null && !s.trim().isEmpty()) { if (b.length() > 0) b.append(sep); b.append(s.trim()); }
        return b.toString();
    }

    private static String fit(Graphics2D g, String t, float w) {
        if (t == null) return "";
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(t) <= w) return t;
        String e = "…";
        int n = t.length();
        while (n > 0 && fm.stringWidth(t.substring(0, n).trim() + e) > w) n--;
        return n <= 0 ? "" : t.substring(0, n).trim() + e;
    }

    private static void right(Graphics2D g, String t, float rx, float base) {
        g.drawString(t, rx - g.getFontMetrics().stringWidth(t), base);
    }

    private static void center(Graphics2D g, String t, float x, float w, float base) {
        g.drawString(t, x + (w - g.getFontMetrics().stringWidth(t)) / 2, base);
    }

    private static List<String> wrap(Graphics2D g, String text, Font f, float width) {
        List<String> out = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) return out;
        FontMetrics fm = g.getFontMetrics(f);
        StringBuilder line = new StringBuilder();
        for (String w : text.trim().split("\\s+")) {
            String probe = line.length() == 0 ? w : line + " " + w;
            if (fm.stringWidth(probe) <= width || line.length() == 0) {
                line.setLength(0);
                line.append(probe);
            } else {
                out.add(line.toString());
                line.setLength(0);
                line.append(w);
            }
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }
}
