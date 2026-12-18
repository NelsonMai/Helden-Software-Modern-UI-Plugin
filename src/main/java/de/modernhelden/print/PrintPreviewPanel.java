package de.modernhelden.print;

import de.modernhelden.TooltipDB;
import org.w3c.dom.Document;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.HierarchyEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.RoundRectangle2D;
import java.awt.print.PrinterJob;
import java.io.File;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Moderne Druckvorschau: ersetzt den Inhalt des Reiters „Druckvorschau“ und
 * lässt per Umschalter jederzeit die Original-Druckvorschau anzeigen.
 */
public final class PrintPreviewPanel extends JPanel {

    private static final String[] ZOOMS = {"Seitenbreite", "Ganze Seite", "50 %", "75 %", "100 %", "125 %", "150 %"};

    private final TooltipDB db;
    private final Supplier<Document> data;
    /** Heldendaten („exportHeld“) für Angaben, die in den Druckdaten fehlen (z. B. die Hand der Nahkampfwaffen). */
    public static Supplier<Document> export;
    private final Map<String, String> props;
    private final BiConsumer<String, String> save;
    private final CardLayout cards = new CardLayout();
    private final JPanel center = new JPanel(cards);
    private final PagesView pages = new PagesView();
    private final JScrollPane scroll = new JScrollPane(pages);
    private final JToggleButton modern = new JToggleButton("Modern"), original = new JToggleButton("Original");
    private final JComboBox<String> zoom = new JComboBox<>(ZOOMS);
    private final JCheckBox desc = new JCheckBox("Kurzbeschreibungen (werden durch Kommentare und eigene Tooltips ersetzt)"),
            kommentare = new JCheckBox("Kommentare aus der Helden-Software (inkl. Anmerkungen bei Zaubern)"),
            eigene = new JCheckBox("Eigene Tooltip-Texte"),
            notes = new JCheckBox("Notizfelder und Linienseite"),
            begleiter = new JCheckBox("Begleiter-Seite (Tiere, Reittiere, Vertraute)"),
            meta = new JCheckBox("Meta-Talente zeigen (z. B. Wache halten, Kräuter suchen)"),
            portrait = new JCheckBox("Portrait neben der Charakterbeschreibung");
    private final JLabel info = new JLabel();
    private final JPanel modernTools = new JPanel();
    private final JButton refreshBtn = new JButton("Aktualisieren"), pdf = new JButton("Als PDF speichern …"), print = new JButton("Drucken …");
    private JComponent originalComp;
    private ModernSheet sheet;
    private String heroName = "Held";
    private boolean dirty = true;

    public PrintPreviewPanel(TooltipDB db, Supplier<Document> data, Map<String, String> props, BiConsumer<String, String> save) {
        super(new BorderLayout());
        this.db = db;
        this.data = data;
        this.props = props;
        this.save = save;
        putClientProperty("modernhelden.own", true);

        desc.setSelected(!"false".equals(props.get("druck.beschreibungen")));
        // bisher eine gemeinsame Option – ohne eigene Einstellung gilt deren Wert
        String ei = props.get("druck.eigeneNotizen");
        eigene.setSelected(ei != null ? !"false".equals(ei) : !"false".equals(props.get("druck.beschreibungen")));
        kommentare.setSelected(!"false".equals(props.get("druck.kommentare")));
        notes.setSelected(!"false".equals(props.get("druck.notizen")));
        begleiter.setSelected(!"false".equals(props.get("druck.begleiter")));
        // Meta-Talente sind zunächst aus; einschalten nur, wenn sie für den Helden in der Helden-Software aktiv sind
        meta.setSelected("true".equals(props.get("druck.meta")));
        portrait.setSelected(!"false".equals(props.get("druck.portrait")));
        String z = props.get("druck.zoom");
        zoom.setSelectedItem(z != null ? z : "Seitenbreite");

        ButtonGroup g = new ButtonGroup();
        g.add(modern);
        g.add(original);
        for (JToggleButton b : new JToggleButton[]{modern, original}) {
            b.putClientProperty("JButton.buttonType", "roundRect");
            b.setFocusable(false);
        }
        modern.setToolTipText("Moderner Heldenbogen");
        original.setToolTipText("Original-Druckvorschau der Helden-Software");
        modern.addActionListener(e -> showMode(true));
        original.addActionListener(e -> showMode(false));

        desc.addActionListener(e -> { save.accept("druck.beschreibungen", String.valueOf(desc.isSelected())); rebuild(); });
        eigene.addActionListener(e -> { save.accept("druck.eigeneNotizen", String.valueOf(eigene.isSelected())); rebuild(); });
        kommentare.addActionListener(e -> { save.accept("druck.kommentare", String.valueOf(kommentare.isSelected())); rebuild(); });
        notes.addActionListener(e -> { save.accept("druck.notizen", String.valueOf(notes.isSelected())); rebuild(); });
        begleiter.addActionListener(e -> { save.accept("druck.begleiter", String.valueOf(begleiter.isSelected())); rebuild(); });
        portrait.addActionListener(e -> { save.accept("druck.portrait", String.valueOf(portrait.isSelected())); rebuild(); });
        // Meta-Talente liefert die Helden-Software nur auf Anfrage – daher Daten neu holen
        meta.addActionListener(e -> {
            if (meta.isSelected() && sheetData != null && !sheetData.metaAktiv) {
                meta.setSelected(false);
                metaMenue();
                metaHinweis();
                return;
            }
            // je Held merken (bleibt beim Heldenwechsel und nach einem Neustart erhalten)
            String v = String.valueOf(meta.isSelected());
            save.accept(metaKey(), v);
            props.put(metaKey(), v);
            dirty = true;
            refresh();
        });
        zoom.addActionListener(e -> { save.accept("druck.zoom", String.valueOf(zoom.getSelectedItem())); pages.revalidate(); pages.repaint(); });
        refreshBtn.addActionListener(e -> { dirty = true; refresh(); });
        pdf.addActionListener(e -> exportPdf());
        print.addActionListener(e -> doPrint());
        print.putClientProperty("JButton.buttonType", "roundRect");
        pdf.setIcon(UIManager.getIcon("FileView.fileIcon"));

        Color sep = UIManager.getColor("Component.borderColor");
        if (sep == null) sep = Color.LIGHT_GRAY;
        // links Ansicht/Zoom/Optionen, rechts Seiten/PDF/Drucken – reicht die Breite nicht, rechts in eine zweite Zeile
        JPanel leiste = new JPanel(new ZweiTeile(8, 4));
        leiste.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, sep), new EmptyBorder(5, 8, 5, 8)));
        JPanel bar = new JPanel();
        bar.setOpaque(false);
        // umbrechend: im kleinen Fenster rutscht z. B. „Optionen“ in die nächste Zeile, statt abgeschnitten zu werden
        bar.setLayout(new de.modernhelden.TalenteSortierung.Umbruch(0, 2));
        JPanel rechts = new JPanel();
        rechts.setOpaque(false);
        rechts.setLayout(new BoxLayout(rechts, BoxLayout.X_AXIS));
        zoom.setPrototypeDisplayValue("Seitenbreite  ");
        bar.add(modern);
        bar.add(Box.createHorizontalStrut(4));
        bar.add(original);
        modernTools.setOpaque(false);
        modernTools.setLayout(new BoxLayout(modernTools, BoxLayout.X_AXIS));
        modernTools.add(Box.createHorizontalStrut(8));
        modernTools.add(new JLabel("Zoom "));
        modernTools.add(zoom);
        modernTools.add(Box.createHorizontalStrut(6));
        final JPopupMenu optMenu = new JPopupMenu();
        // Bogenart: vollständiger Bogen oder Kompaktbogen auf einer Seite (zwei Gestaltungen)
        final JMenu bogenMenu = new JMenu("Bogen");
        final ButtonGroup bogenGruppe = new ButtonGroup();
        String[][] boegen = {{"0", "Vollständiger Bogen (mehrere Seiten)"},
                {String.valueOf(KompaktBogen.KOMBI), "Kompaktbogen (eine Seite)"}};
        // Standard ist immer der vollständige Bogen: die Wahl gilt nur bis zum Neustart und wird nicht gespeichert
        props.put("druck.bogen", "0");
        boolean kompaktGewaehlt = false;
        for (String[] b : boegen) {
            JMenuItem mi = new OffenRadio(b[1], b[0].equals("0") != kompaktGewaehlt);
            mi.addActionListener(e -> {
                props.put("druck.bogen", b[0]);
                if (bogenAbhaengig != null) bogenAbhaengig.run();
                rebuild();
            });
            bogenGruppe.add(mi);
            bogenMenu.add(mi);
        }
        optMenu.add(bogenMenu);
        // Ausrüstungsset für Seite 1 (je Held; wird beim Öffnen des Menüs neu aufgebaut)
        final JMenu setMenu = new JMenu("Ausrüstungsset");
        optMenu.add(setMenu);
        // Inhalt des Bogens
        final JMenu inhalt = new JMenu("Inhalt");
        final JMenu texte = new JMenu("Beschreibungen");
        for (JCheckBox cb : new JCheckBox[]{desc, kommentare, eigene, begleiter, notes, meta}) {
            final JCheckBox src = cb;
            final JMenuItem mi = new OffenCheck(cb.getText(), cb.isSelected());
            mi.addActionListener(e -> {
                src.setSelected(mi.isSelected());
                for (java.awt.event.ActionListener l : src.getActionListeners()) l.actionPerformed(e);
                mi.setSelected(src.isSelected());   // Option kann abgelehnt werden (Meta-Talente)
            });
            if (cb == meta) metaItem = mi;
            (cb == kommentare || cb == eigene || cb == desc ? texte : inhalt).add(mi);
        }
        JMenuItem metaEin = symbol(MenuSymbol.FENSTER, "Meta-Talente in der Helden-Software einschalten …");
        metaEin.setToolTipText("<html>Die Helden-Software berechnet Meta-Talente nur, wenn in ihren Druckeinstellungen<br>"
                + "„Metatalente“ aktiv ist. Öffnet diese Einstellungen.</html>");
        metaEin.addActionListener(e -> oeffneDruckeinstellungen());
        inhalt.addSeparator();
        inhalt.add(metaEin);
        optMenu.add(inhalt);
        optMenu.add(texte);
        // Seitenumbrüche: einzelne Abschnitte auf einer neuen Seite beginnen lassen (Magie und Begleiter beginnen immer neu)
        final JMenu umbrueche = new JMenu("Neue Seite beginnen bei");
        for (String[] a : ModernSheet.ABSCHNITTE) {
            final String key = "druck.neueSeite." + a[0];
            final JMenuItem mi = new OffenCheck(a[1], "true".equals(props.get(key)));
            mi.addActionListener(e -> {
                save.accept(key, String.valueOf(mi.isSelected()));
                props.put(key, String.valueOf(mi.isSelected()));
                rebuild();
            });
            mi.setToolTipText(a[1] + " beginnt auf einer neuen Seite statt direkt im Anschluss");
            umbrueche.add(mi);
        }
        umbrueche.addSeparator();
        JMenuItem magieHinweis = new JMenuItem("Magie und Begleiter beginnen immer auf einer neuen Seite");
        magieHinweis.setEnabled(false);
        umbrueche.add(magieHinweis);
        optMenu.add(umbrueche);
        // Portrait und Charakterbeschreibung
        final JMenu bildText = new JMenu("Portrait und Charakterbeschreibung");
        final JMenuItem portraitItem = new OffenCheck(portrait.getText(), portrait.isSelected());
        portraitItem.addActionListener(e -> {
            portrait.setSelected(portraitItem.isSelected());
            for (java.awt.event.ActionListener l : portrait.getActionListeners()) l.actionPerformed(e);
        });
        bildText.add(portraitItem);
        JMenuItem bildWaehlen = symbol(MenuSymbol.FENSTER, "Portrait wählen …");
        bildWaehlen.setToolTipText("Bild (JPG, PNG, GIF, BMP) für den aktuellen Helden hinterlegen");
        bildWaehlen.addActionListener(e -> portraitWaehlen());
        bildText.add(bildWaehlen);
        // Seitenverhältnis des Portrait-Felds (je Held gespeichert, wie das Bild)
        final JMenu format = new JMenu("Portrait-Format");
        final ButtonGroup formatGruppe = new ButtonGroup();
        final java.util.List<JMenuItem> formatItems = new java.util.ArrayList<>();
        for (String[] f : FORMATE) {
            JMenuItem mi = new OffenRadio(f[1]);
            mi.putClientProperty("modernhelden.format", f[0]);
            mi.addActionListener(e -> {
                save.accept(formatKey(), f[0]);
                props.put(formatKey(), f[0]);
                rebuild();
            });
            formatGruppe.add(mi);
            formatItems.add(mi);
            format.add(mi);
            if (f[0].equals("auto")) format.addSeparator();
            if (f[0].equals("1:1")) format.addSeparator();
        }
        bildText.add(format);
        JMenuItem bildWeg = symbol(MenuSymbol.WEG, "Portrait entfernen (leeres Feld zum Zeichnen)");
        bildWeg.addActionListener(e -> { save.accept(portraitKey(), ""); props.put(portraitKey(), ""); portraitCache = null; rebuild(); });
        bildText.add(bildWeg);
        formatAuswahl = () -> {
            String jetzt = formatWahl();
            for (JMenuItem mi : formatItems) mi.setSelected(jetzt.equals(mi.getClientProperty("modernhelden.format")));
        };
        bildText.addSeparator();
        JMenuItem textOeffnen = symbol(MenuSymbol.FENSTER, "Charakterbeschreibung öffnen …");
        textOeffnen.setToolTipText("<html>Textdatei (TXT, MD) für den aktuellen Helden hinterlegen – der Text steht dann im Feld<br>"
                + "„Charakterbeschreibung“. Änderungen an der Datei übernimmt „Aktualisieren“.</html>");
        textOeffnen.addActionListener(e -> charakterTextWaehlen());
        bildText.add(textOeffnen);
        JMenuItem textSchreiben = symbol(MenuSymbol.FENSTER, "Charakterbeschreibung schreiben/bearbeiten …");
        textSchreiben.setToolTipText("Text direkt eingeben oder den geöffneten Text bearbeiten (im Plugin gespeichert, je Held)");
        textSchreiben.addActionListener(e -> charakterTextSchreiben());
        bildText.add(textSchreiben);
        JMenuItem textWeg = symbol(MenuSymbol.WEG, "Charakterbeschreibung entfernen (leere Linien)");
        textWeg.addActionListener(e -> {
            for (String k : new String[]{textKey(), eigenKey()}) { save.accept(k, ""); props.put(k, ""); }
            rebuild();
        });
        bildText.add(textWeg);
        optMenu.add(bildText);
        // im Kompaktbogen wirkungslose Optionen ausgrauen, im vollständigen Bogen wieder freigeben
        final JMenu[] nurVollstaendig = {texte, umbrueche, bildText};
        bogenAbhaengig = () -> {
            boolean kompakt = !"0".equals(props.getOrDefault("druck.bogen", "0").trim());
            for (JMenu m : nurVollstaendig) m.setEnabled(!kompakt);
        };
        bogenAbhaengig.run();
        final JButton optBtn = new JButton("Optionen ▾");
        optBtn.addActionListener(e -> {
            formatAuswahl.run();   // Format des aktuellen Helden anzeigen
            portraitItem.setSelected(portrait.isSelected());
            setMenueAufbauen(setMenu);
            // Menü liegt außerhalb des Komponentenbaums: aktuelles Design vor dem Anzeigen übernehmen
            SwingUtilities.updateComponentTreeUI(optMenu);
            optMenu.show(optBtn, 0, optBtn.getHeight());
        });
        modernTools.add(optBtn);
        bar.add(modernTools);
        info.setForeground(UIManager.getColor("Label.disabledForeground"));
        rechts.add(info);
        rechts.add(Box.createHorizontalStrut(8));
        refreshBtn.setToolTipText("Aktualisieren");
        rechts.add(refreshBtn);
        rechts.add(Box.createHorizontalStrut(4));
        pdf.setText("PDF …");
        pdf.setToolTipText("Als PDF speichern");
        rechts.add(pdf);
        rechts.add(Box.createHorizontalStrut(4));
        print.setText("Drucken …");
        rechts.add(print);
        leiste.add(bar);
        leiste.add(rechts);
        // Symbole nur in den modernen Designs; „↻“ als Text im Original-Design
        pdf.setIcon(de.modernhelden.ModernIcons.nurModern("pdf", 16));
        print.setIcon(de.modernhelden.ModernIcons.nurModern("print", 16));
        refreshBtn.setIcon(de.modernhelden.ModernIcons.nurModern("refresh", 16));
        Runnable symbole = () -> refreshBtn.setText(de.modernhelden.Theme.isModern() ? "" : "↻");
        symbole.run();
        UIManager.addPropertyChangeListener(ev -> {
            if ("lookAndFeel".equals(ev.getPropertyName())) SwingUtilities.invokeLater(symbole);
        });
        add(leiste, BorderLayout.NORTH);

        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.getViewport().addChangeListener(e -> { if ("Seitenbreite".equals(zoom.getSelectedItem()) || "Ganze Seite".equals(zoom.getSelectedItem())) pages.revalidate(); });
        center.add(scroll, "modern");
        add(center, BorderLayout.CENTER);

        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) refresh();
        });
        showMode(!"original".equals(props.get("druck.modus")));
    }

    /** Setzt die Original-Druckvorschau, die über den Umschalter erreichbar bleibt. */
    public void setOriginal(JComponent comp) {
        if (originalComp != null) center.remove(originalComp);
        originalComp = comp;
        // Druckeinstellungen (Zahnrad) mittig öffnen – auch in der Original-Vorschau
        AbstractButton zr = comp == null ? null : findeZahnrad(comp);
        if (zr != null) mittigOeffnen(zr);
        if (comp != null) center.add(comp, "original");
        original.setEnabled(comp != null);
        showMode(modern.isSelected() || comp == null);
    }

    private void showMode(boolean mod) {
        if (!mod && originalComp == null) mod = true;
        modern.setSelected(mod);
        original.setSelected(!mod);
        cards.show(center, mod ? "modern" : "original");
        modernTools.setVisible(mod);
        pdf.setVisible(mod);
        print.setVisible(mod);
        refreshBtn.setVisible(mod);
        info.setVisible(mod);
        save.accept("druck.modus", mod ? "modern" : "original");
        if (mod) { dirty = true; refresh(); }
        revalidate();
        repaint();
    }

    private JMenuItem metaItem;
    /** graut die Optionen aus, die nur im vollständigen Bogen wirken (bzw. gibt sie wieder frei) */
    private Runnable bogenAbhaengig;

    private void metaMenue() { if (metaItem != null) metaItem.setSelected(meta.isSelected()); }

    /** Hinweis, wenn Meta-Talente eingeschaltet werden sollen, sie für den Helden aber nicht aktiviert sind. */
    private void metaHinweis() {
        String name = heroName == null || heroName.isEmpty() ? "diesen Charakter" : "„" + heroName + "“";
        Object[] knoepfe = {"Druckeinstellungen öffnen", "Abbrechen"};
        int w = JOptionPane.showOptionDialog(this,
                "<html>Meta-Talente müssen für " + esc(name) + " in der Helden-Software aktiviert sein.<br><br>"
                        + "Dazu in den Druckeinstellungen der Helden-Software „Metatalente“ einschalten.<br>"
                        + "Danach lässt sich die Option hier einschalten.</html>",
                "Meta-Talente", JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, knoepfe, knoepfe[1]);
        if (w == 0) oeffneDruckeinstellungen();
    }

    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;"); }

    /**
     * Öffnet die Druckeinstellungen der Original-Druckvorschau (Zahnrad), in denen u. a.
     * „Metatalente“ eingeschaltet wird. Danach werden die Daten neu geladen.
     */
    private void oeffneDruckeinstellungen() {
        AbstractButton zahnrad = originalComp == null ? null : findeZahnrad(originalComp);
        if (zahnrad == null) {
            JOptionPane.showMessageDialog(this, "Bitte in der Original-Druckvorschau über das Zahnrad „Metatalente“ aktivieren.",
                    "Meta-Talente", JOptionPane.INFORMATION_MESSAGE);
            showMode(false);
            return;
        }
        mittigOeffnen(zahnrad);
        java.util.Set<Window> vorher = new java.util.HashSet<>();
        for (Window w : Window.getWindows()) if (w.isShowing()) vorher.add(w);
        zahnrad.doClick();
        dirty = true;
        refresh();
        // Einstellungsfenster ist nicht modal: nach dem Schließen die Daten neu laden
        for (Window w : Window.getWindows()) {
            if (!w.isShowing() || vorher.contains(w)) continue;
            w.addComponentListener(new java.awt.event.ComponentAdapter() {
                @Override public void componentHidden(java.awt.event.ComponentEvent e) { markDirty(); }
            });
            w.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override public void windowClosed(java.awt.event.WindowEvent e) { markDirty(); }
            });
        }
    }

    /**
     * Fenster, die dieser Knopf öffnet, mittig über dem Hauptfenster zeigen und ganz auf den Bildschirm holen
     * (die Helden-Software öffnet die Druckeinstellungen sonst teils außerhalb des Bildschirms).
     */
    static void mittigOeffnen(AbstractButton b) {
        if (Boolean.TRUE.equals(b.getClientProperty("modernhelden.mittig"))) return;
        b.putClientProperty("modernhelden.mittig", true);
        // eigene Listener laufen vor denen der Helden-Software: hier merken, was schon offen ist
        b.addActionListener(e -> {
            java.util.Set<Window> vorher = new java.util.HashSet<>();
            for (Window w : Window.getWindows()) if (w.isShowing()) vorher.add(w);
            Window haupt = SwingUtilities.getWindowAncestor(b);
            SwingUtilities.invokeLater(() -> {
                for (Window w : Window.getWindows())
                    if (w.isShowing() && !vorher.contains(w) && w != haupt) mittig(w, haupt);
            });
        });
    }

    static void mittig(Window w, Window bezug) {
        GraphicsConfiguration gc = (bezug != null ? bezug : w).getGraphicsConfiguration();
        Rectangle s = gc.getBounds();
        Insets i = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        Rectangle frei = new Rectangle(s.x + i.left, s.y + i.top, s.width - i.left - i.right, s.height - i.top - i.bottom);
        Dimension d = w.getSize();
        // größer als der Bildschirm: verkleinern
        if (d.width > frei.width || d.height > frei.height)
            w.setSize(Math.min(d.width, frei.width), Math.min(d.height, frei.height));
        w.setLocationRelativeTo(bezug);
        Rectangle r = w.getBounds();
        int x = Math.max(frei.x, Math.min(r.x, frei.x + frei.width - r.width));
        int y = Math.max(frei.y, Math.min(r.y, frei.y + frei.height - r.height));
        w.setLocation(x, y);
    }

    /** Erste Schaltfläche ohne Text, aber mit Symbol – in der Original-Vorschau das Zahnrad. */
    private static AbstractButton findeZahnrad(Container c) {
        for (Component ch : c.getComponents()) {
            if (ch instanceof AbstractButton) {
                AbstractButton b = (AbstractButton) ch;
                if (b.getIcon() != null && (b.getText() == null || b.getText().trim().isEmpty())) return b;
            }
            if (ch instanceof Container) {
                AbstractButton b = findeZahnrad((Container) ch);
                if (b != null) return b;
            }
        }
        return null;
    }

    /** Daten haben sich geändert – beim nächsten Anzeigen neu aufbauen. */
    public void markDirty() {
        dirty = true;
        if (isShowing()) refresh();
    }

    public void refresh() {
        if (!dirty || !modern.isSelected()) return;
        dirty = false;
        Document doc = null;
        try { doc = data.get(); } catch (Exception ignore) { }
        if (doc == null) {
            sheet = null;
            info.setText("Kein Held ausgewählt");
        } else {
            try {
                SheetData d = SheetData.parse(doc);
                // gewähltes Ausrüstungsset dieses Helden (sonst wie bisher das erste belegte)
                int wahl = setWahl(d.name);
                if (wahl > 0 && wahl != d.kampfset) d = SheetData.parse(doc, wahl);
                try {
                    Document ex = export != null ? export.get() : null;
                    d.handAusExport(ex);
                    d.zauberKommentareAusExport(ex);
                } catch (RuntimeException ignore) { }
                heroName = d.name.isEmpty() ? "Held" : d.name;
                sheetData = d;
                // gespeicherte Wahl dieses Helden übernehmen (ohne eigene Wahl: bisherige allgemeine Einstellung)
                String m = props.get(metaKey());
                meta.setSelected("true".equals(m != null ? m : props.get("druck.meta")));
                metaMenue();
                rebuild();
                return;
            } catch (Exception ex) {
                ex.printStackTrace();
                sheet = null;
                info.setText("Fehler beim Aufbau: " + ex.getMessage());
            }
        }
        pages.revalidate();
        pages.repaint();
    }

    private SheetData sheetData;

    private void rebuild() {
        if (sheetData == null) return;
        ModernSheet.Options o = new ModernSheet.Options();
        o.beschreibungen = desc.isSelected();
        o.eigeneNotizen = eigene.isSelected();
        o.kommentare = kommentare.isSelected();
        o.notizseite = notes.isSelected();
        o.begleiter = begleiter.isSelected();
        try { o.bogen = Integer.parseInt(props.getOrDefault("druck.bogen", "0").trim()); } catch (NumberFormatException e) { o.bogen = 0; }
        for (String[] a : ModernSheet.ABSCHNITTE)
            if ("true".equals(props.get("druck.neueSeite." + a[0]))) o.neueSeite.add(a[0]);
        // ohne Aktivierung in der Helden-Software liefert sie keine Meta-Talente – Option dann aus
        // (nur angezeigt; die gespeicherte Wahl des Helden bleibt, bis man sie selbst ändert)
        if (meta.isSelected() && !sheetData.metaAktiv) {
            meta.setSelected(false);
            metaMenue();
        }
        o.metatalente = meta.isSelected();
        o.portrait = portrait.isSelected();
        o.portraitBild = o.portrait ? portraitBild() : null;
        o.portraitVerhaeltnis = formatVerhaeltnis();
        o.charakterText = charakterText();
        sheet = new ModernSheet(sheetData, db, o);
        info.setText(sheet.getNumberOfPages() + (sheet.getNumberOfPages() == 1 ? " Seite" : " Seiten"));
        boolean hatMeta = false;
        for (SheetData.Talent t : sheetData.talente) hatMeta |= t.meta;
        info.setToolTipText(meta.isSelected() && !hatMeta
                ? "Keine Meta-Talente: Der Held hat keine der dafür nötigen Talente aktiviert" : null);
        pdf.setEnabled(true);
        print.setEnabled(true);
        pages.revalidate();
        pages.repaint();
    }

    // ------------------------------------------------------------ Portrait

    private String portraitCachePfad;
    private java.awt.image.BufferedImage portraitCache;

    /** Pro Held gespeichert (in den Plugin-Einstellungen), Schlüssel aus dem Heldennamen. */
    /** Wahl „Meta-Talente zeigen“ je Held, Schlüssel aus dem Heldennamen (wie beim Portrait). */
    private String metaKey() {
        String n = sheetData == null || sheetData.name.isEmpty() ? "held" : sheetData.name;
        return "druck.meta." + n.replaceAll("[^A-Za-z0-9ÄÖÜäöüß]+", "_");
    }

    /** Wählbare Seitenverhältnisse (Breite:Höhe) für das Portrait-Feld. */
    private static final String[][] FORMATE = {
            {"auto", "Automatisch (wie das Bild)"},
            {"3:4", "3:4 – Hochformat (Standard)"}, {"2:3", "2:3 – Hochformat (Foto)"}, {"4:5", "4:5 – Hochformat"},
            {"9:16", "9:16 – Hochformat (Smartphone)"}, {"1:1", "1:1 – Quadrat"},
            {"4:3", "4:3 – Querformat"}, {"3:2", "3:2 – Querformat (Foto)"}, {"16:9", "16:9 – Querformat (breit)"}};

    private Runnable formatAuswahl = () -> { };

    /** Format des Portrait-Felds je Held, Schlüssel wie beim Portrait. */
    private String formatKey() {
        return portraitKey().replace("druck.portrait.bild.", "druck.portrait.format.");
    }

    private String formatWahl() {
        String f = props.get(formatKey());
        return f == null || f.isEmpty() ? "auto" : f;
    }

    /** Breite/Höhe zum gewählten Format; 0 = automatisch. */
    private double formatVerhaeltnis() {
        String f = formatWahl();
        int i = f.indexOf(':');
        if (i <= 0) return 0;
        try {
            double b = Double.parseDouble(f.substring(0, i)), h = Double.parseDouble(f.substring(i + 1));
            return h > 0 ? b / h : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Textdatei für die Charakterbeschreibung je Held, Schlüssel wie beim Portrait. */
    private String textKey() {
        return portraitKey().replace("druck.portrait.bild.", "druck.charakter.text.");
    }

    /** Inhalt der hinterlegten Textdatei (UTF-8, sonst Windows-Zeichensatz); null ohne Datei. */
    /** Selbst geschriebener Text je Held (in den Plugin-Einstellungen; Zeilenumbrüche maskiert). */
    private String eigenKey() {
        return portraitKey().replace("druck.portrait.bild.", "druck.charakter.eigen.");
    }

    private static String maskieren(String t) { return t.replace("\\", "\\\\").replace("\r\n", "\n").replace("\n", "\\n"); }

    private static String demaskieren(String t) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c == '\\' && i + 1 < t.length()) {
                char n = t.charAt(++i);
                sb.append(n == 'n' ? '\n' : n);
            } else sb.append(c);
        }
        return sb.toString();
    }

    /** Selbst geschriebener Text, sonst der Inhalt der geöffneten Datei; null ohne beides. */
    private String charakterText() {
        String eigen = props.get(eigenKey());
        if (eigen != null && !eigen.isEmpty()) return demaskieren(eigen);
        String pfad = props.get(textKey());
        if (pfad == null || pfad.trim().isEmpty()) return null;
        String t = textLesen(new File(pfad));
        return t != null && pfad.toLowerCase(java.util.Locale.ROOT).endsWith(".md") ? ohneMarkdown(t) : t;
    }

    /** Markdown-Auszeichnung (Überschriften-#, **fett**, __fett__, `Code`) entfernen; Listenpunkte als „–“. */
    static String ohneMarkdown(String t) {
        StringBuilder sb = new StringBuilder();
        for (String z : t.replace("\r\n", "\n").split("\n", -1)) {
            String l = z.replaceFirst("^\\s{0,3}#{1,6}\\s+", "")
                    .replace("**", "").replace("__", "").replace("`", "")
                    .replaceFirst("^(\\s*)[*+-]\\s+", "$1– ");
            sb.append(l).append('\n');
        }
        return sb.toString();
    }

    /** Fenster zum Schreiben der Charakterbeschreibung. */
    private void charakterTextSchreiben() {
        if (sheetData == null) return;
        String jetzt = charakterText();
        JTextArea feld = new JTextArea(jetzt == null ? "" : jetzt, 18, 60);
        feld.setLineWrap(true);
        feld.setWrapStyleWord(true);
        feld.setFont(UIManager.getFont("Label.font"));
        feld.setBorder(new EmptyBorder(6, 8, 6, 8));
        JScrollPane sp = new JScrollPane(feld);
        JLabel hinweis = new JLabel("<html>Persönlichkeit, Ziele &amp; Motive, Ängste, Eigenheiten, Beziehungen … "
                + "Leerzeilen trennen Absätze.<br>Der Text wird im Plugin gespeichert (je Held); eine geöffnete Datei bleibt unverändert.</html>");
        hinweis.setForeground(UIManager.getColor("Label.disabledForeground"));
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.add(hinweis, BorderLayout.NORTH);
        p.add(sp, BorderLayout.CENTER);
        Object[] knoepfe = {"Übernehmen", "Als Datei speichern …", "Abbrechen"};
        SwingUtilities.invokeLater(feld::requestFocusInWindow);
        int r = JOptionPane.showOptionDialog(this, p, "Charakterbeschreibung – " + heroName, JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, knoepfe, knoepfe[0]);
        if (r == 2 || r == JOptionPane.CLOSED_OPTION) return;
        String text = feld.getText();
        if (r == 1) {
            // zusätzlich als Textdatei speichern (UTF-8) und diese Datei für den Helden hinterlegen
            JFileChooser fc = new JFileChooser();
            fc.setDialogTitle("Charakterbeschreibung speichern");
            fc.setFileFilter(new FileNameExtensionFilter("Textdatei (TXT)", "txt"));
            String alt = props.get(textKey());
            fc.setSelectedFile(alt != null && !alt.isEmpty() ? new File(alt)
                    : new File("Charakterbeschreibung " + heroName.replaceAll("[\\\\/:*?\"<>|]", "_") + ".txt"));
            if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
            File f = fc.getSelectedFile();
            if (!f.getName().contains(".")) f = new File(f.getParentFile(), f.getName() + ".txt");
            if (f.exists() && JOptionPane.showConfirmDialog(this, "„" + f.getName() + "“ gibt es schon. Überschreiben?",
                    "Charakterbeschreibung", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            try {
                java.nio.file.Files.write(f.toPath(), text.replace("\n", System.lineSeparator()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Speichern fehlgeschlagen: " + ex.getMessage(), "Charakterbeschreibung", JOptionPane.ERROR_MESSAGE);
                return;
            }
            props.put(textKey(), f.getAbsolutePath());
            save.accept(textKey(), f.getAbsolutePath());
            props.put(eigenKey(), "");
            save.accept(eigenKey(), "");
        } else {
            String m = text.trim().isEmpty() ? "" : maskieren(text);
            props.put(eigenKey(), m);
            save.accept(eigenKey(), m);
        }
        rebuild();
    }

    private static String textLesen(File f) {
        if (!f.isFile()) return null;
        try {
            byte[] b = java.nio.file.Files.readAllBytes(f.toPath());
            String t;
            try {
                t = java.nio.charset.StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                        .decode(java.nio.ByteBuffer.wrap(b)).toString();
            } catch (java.nio.charset.CharacterCodingException e) {
                t = new String(b, java.nio.charset.Charset.forName("windows-1252"));
            }
            if (t.startsWith("\uFEFF")) t = t.substring(1);
            return t;
        } catch (Exception e) {
            return null;
        }
    }

    private void charakterTextWaehlen() {
        if (sheetData == null) return;
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Charakterbeschreibung für " + heroName + " öffnen");
        fc.setFileFilter(new FileNameExtensionFilter("Textdateien (TXT, MD)", "txt", "text", "md"));
        String alt = props.get(textKey());
        if (alt != null && !alt.isEmpty()) fc.setSelectedFile(new File(alt));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        String t = textLesen(f);
        if (t == null) {
            JOptionPane.showMessageDialog(this, "Die Datei konnte nicht gelesen werden.", "Charakterbeschreibung", JOptionPane.WARNING_MESSAGE);
            return;
        }
        props.put(textKey(), f.getAbsolutePath());
        save.accept(textKey(), f.getAbsolutePath());
        // eine geöffnete Datei ersetzt einen zuvor selbst geschriebenen Text
        props.put(eigenKey(), "");
        save.accept(eigenKey(), "");
        rebuild();
    }

    private static String setKey(String held) {
        return "druck.kampfset." + (held == null || held.isEmpty() ? "held" : held).replaceAll("[^A-Za-z0-9ÄÖÜäöüß]+", "_");
    }

    private int setWahl(String held) {
        try { return Integer.parseInt(props.getOrDefault(setKey(held), "0").trim()); } catch (NumberFormatException e) { return 0; }
    }

    /** Untermenü „Ausrüstungsset“: die drei Sets des aktuellen Helden, nach Inhalt beschriftet; leere Sets nicht wählbar. */
    private void setMenueAufbauen(JMenu menu) {
        menu.removeAll();
        if (sheetData == null || sheetData.kampfsets.isEmpty()) {
            JMenuItem nichts = new JMenuItem("Kein Held ausgewählt");
            nichts.setEnabled(false);
            menu.add(nichts);
            return;
        }
        final String held = sheetData.name;
        // gedämpfte Farbe für die Rüstungszeile aus Schrift- und Hintergrundfarbe des Menüs (in jedem Design lesbar)
        java.awt.Color vg = UIManager.getColor("MenuItem.foreground"), hg = UIManager.getColor("MenuItem.background");
        if (vg == null) vg = java.awt.Color.BLACK;
        if (hg == null) hg = java.awt.Color.WHITE;
        final String grau = String.format("#%02x%02x%02x", (vg.getRed() * 62 + hg.getRed() * 38) / 100,
                (vg.getGreen() * 62 + hg.getGreen() * 38) / 100, (vg.getBlue() * 62 + hg.getBlue() * 38) / 100);
        ButtonGroup gruppe = new ButtonGroup();
        for (String[] k : sheetData.kampfsets) {
            final int nr;
            try { nr = Integer.parseInt(k[0]); } catch (NumberFormatException e) { continue; }
            boolean leer = "leer".equals(k[2]);
            // zweizeilig statt Tooltip (ein Tooltip läge über dem nächsten Set): Waffen/Schilde, darunter die Rüstung
            String waffen = leer ? "leer" : k[1].isEmpty() ? "keine Waffen" : kurz(k[1], 80);
            String ruestung = leer || k[3].isEmpty() ? "" : kurz(k[3], 90);
            JMenuItem mi = new OffenRadio("<html>Set " + nr + " · " + html(waffen)
                    + (ruestung.isEmpty() ? "" : "<br><span style='font-size:90%;color:" + grau + "'>" + html(ruestung) + "</span>") + "</html>",
                    nr == (sheetData.kampfset > 0 ? sheetData.kampfset : 1));   // alle Sets leer: Set 1
            mi.setEnabled(!leer || mi.isSelected());   // sind alle Sets leer, bleibt Set 1 sichtbar ausgewählt
            mi.addActionListener(e -> {
                save.accept(setKey(held), String.valueOf(nr));
                props.put(setKey(held), String.valueOf(nr));
                dirty = true;
                refresh();
            });
            gruppe.add(mi);
            menu.add(mi);
        }
    }

    /**
     * Menüpunkte, bei denen das Menü nach dem Anklicken offen bleibt, damit mehrere Optionen nacheinander
     * geändert werden können (funktioniert auch unter Java 8, das keinen „doNotCloseOnMouseClick“ kennt).
     */
    private static boolean offenKlick(AbstractButton b, java.awt.event.MouseEvent e) {
        if (e.getID() == java.awt.event.MouseEvent.MOUSE_RELEASED && SwingUtilities.isLeftMouseButton(e)
                && b.isEnabled() && b.contains(e.getPoint())) {
            b.doClick(0);
            e.consume();
            return true;
        }
        return false;
    }

    /**
     * Option mit Haken: Kästchen ist immer sichtbar (leer oder mit Haken), damit klar ist, dass hier nur umgeschaltet
     * und kein Fenster geöffnet wird. Umschalten übernimmt das Toggle-Modell (auch per Tastatur).
     */
    static final class OffenCheck extends JMenuItem {
        OffenCheck(String text, boolean an) {
            super(text);
            setModel(new JToggleButton.ToggleButtonModel());
            setSelected(an);
            setIcon(new MenuSymbol(MenuSymbol.HAKEN));
        }
        @Override protected void processMouseEvent(java.awt.event.MouseEvent e) { if (!offenKlick(this, e)) super.processMouseEvent(e); }
    }

    /** Auswahl aus mehreren (Ausrüstungsset, Portrait-Format): Kreis immer sichtbar, gefüllt beim gewählten Eintrag. */
    static final class OffenRadio extends JMenuItem {
        OffenRadio(String text) { this(text, false); }
        OffenRadio(String text, boolean an) {
            super(text);
            setModel(new JToggleButton.ToggleButtonModel());
            setSelected(an);
            setIcon(new MenuSymbol(MenuSymbol.KREIS));
        }
        @Override protected void processMouseEvent(java.awt.event.MouseEvent e) { if (!offenKlick(this, e)) super.processMouseEvent(e); }
    }

    private static JMenuItem symbol(int art, String text) {
        JMenuItem mi = new JMenuItem(text);
        mi.setIcon(new MenuSymbol(art));
        return mi;
    }

    /** Gezeichnete Menüsymbole: Kästchen, Kreis, Fenster (öffnet ein Fenster), × (entfernt sofort). */
    static final class MenuSymbol implements Icon {
        static final int HAKEN = 0, KREIS = 1, FENSTER = 2, WEG = 3;
        final int art;
        MenuSymbol(int art) { this.art = art; }
        @Override public int getIconWidth() { return 14; }
        @Override public int getIconHeight() { return 14; }
        @Override public void paintIcon(Component c, Graphics g0, int x, int y) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            AbstractButton b = (AbstractButton) c;
            Color fg = !b.isEnabled() ? farbe("MenuItem.disabledForeground", Color.GRAY)
                    : b.getModel().isArmed() ? farbe("MenuItem.selectionForeground", c.getForeground()) : c.getForeground();
            Color akzent = farbe("Component.accentColor", farbe("MenuItem.selectionBackground", fg));
            if (b.getModel().isArmed() || !b.isEnabled()) akzent = fg;
            boolean an = b.isSelected();
            g.translate(x, y);
            switch (art) {
                case HAKEN:
                    if (an) {
                        g.setColor(akzent);
                        g.fill(new java.awt.geom.RoundRectangle2D.Float(1, 1, 12, 12, 4, 4));
                        // Haken in der Gegenfarbe: weiß auf Akzent, beim hervorgehobenen Eintrag in dessen Hintergrundfarbe
                        g.setColor(b.getModel().isArmed() ? farbe("MenuItem.selectionBackground", Color.DARK_GRAY) : Color.WHITE);
                        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        java.awt.geom.Path2D.Float h = new java.awt.geom.Path2D.Float();
                        h.moveTo(3.8, 7.2); h.lineTo(6, 9.6); h.lineTo(10.4, 4.6);
                        g.draw(h);
                    } else {
                        g.setColor(fg);
                        g.setStroke(new BasicStroke(1f));
                        g.draw(new java.awt.geom.RoundRectangle2D.Float(1.5f, 1.5f, 11, 11, 4, 4));
                    }
                    break;
                case KREIS:
                    g.setColor(an ? akzent : fg);
                    g.setStroke(new BasicStroke(1f));
                    g.draw(new java.awt.geom.Ellipse2D.Float(1.5f, 1.5f, 11, 11));
                    if (an) g.fill(new java.awt.geom.Ellipse2D.Float(4, 4, 6, 6));
                    break;
                case FENSTER:
                    g.setColor(fg);
                    g.setStroke(new BasicStroke(1f));
                    g.draw(new java.awt.geom.RoundRectangle2D.Float(1.5f, 2.5f, 11, 9, 2, 2));
                    g.fill(new java.awt.geom.Rectangle2D.Float(1.5f, 2.5f, 11, 2.5f));   // Titelleiste
                    break;
                default:   // WEG
                    g.setColor(fg);
                    g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.draw(new java.awt.geom.Line2D.Float(3.5f, 3.5f, 10.5f, 10.5f));
                    g.draw(new java.awt.geom.Line2D.Float(10.5f, 3.5f, 3.5f, 10.5f));
            }
            g.dispose();
        }
        private static Color farbe(String key, Color sonst) { Color f = UIManager.getColor(key); return f != null ? f : sonst; }
    }

    private static String kurz(String t, int max) { return t.length() > max ? t.substring(0, max - 1).trim() + "…" : t; }

    private static String html(String t) { return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    private String portraitKey() {
        String n = sheetData == null || sheetData.name.isEmpty() ? "held" : sheetData.name;
        return "druck.portrait.bild." + n.replaceAll("[^A-Za-z0-9ÄÖÜäöüß]+", "_");
    }

    /** Eigenes Bild aus den Plugin-Einstellungen, sonst das in der Helden-Software hinterlegte Portrait. */
    private java.awt.image.BufferedImage portraitBild() {
        String pfad = props.get(portraitKey());
        if ((pfad == null || pfad.isEmpty()) && sheetData != null) pfad = sheetData.bildPfad;
        if (pfad == null || pfad.trim().isEmpty()) return null;
        if (pfad.equals(portraitCachePfad)) return portraitCache;
        portraitCachePfad = pfad;
        portraitCache = null;
        try {
            java.io.File f = new java.io.File(pfad);
            if (f.isFile()) portraitCache = javax.imageio.ImageIO.read(f);
        } catch (Exception ex) {
            portraitCache = null;
        }
        return portraitCache;
    }

    private void portraitWaehlen() {
        if (sheetData == null) return;
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Portrait für " + heroName + " wählen");
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Bilder (JPG, PNG, GIF, BMP)", "jpg", "jpeg", "png", "gif", "bmp"));
        String alt = props.get(portraitKey());
        if (alt != null && !alt.isEmpty()) fc.setSelectedFile(new java.io.File(alt));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        java.io.File f = fc.getSelectedFile();
        java.awt.image.BufferedImage img = null;
        try { img = javax.imageio.ImageIO.read(f); } catch (Exception ignore) { }
        if (img == null) {
            JOptionPane.showMessageDialog(this, "Die Datei konnte nicht als Bild gelesen werden.", "Portrait", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String pfad = f.getAbsolutePath();
        props.put(portraitKey(), pfad);
        save.accept(portraitKey(), pfad);
        portraitCachePfad = pfad;
        portraitCache = img;
        if (!portrait.isSelected()) { portrait.setSelected(true); save.accept("druck.portrait", "true"); }
        rebuild();
    }

    /** Ist in der Vorschau „Modern“ gewählt? */
    public boolean istModern() { return modern.isSelected(); }

    /**
     * Druckt den modernen Bogen des gewählten Helden – auch wenn die Vorschau gerade nicht angezeigt wird
     * („Datei → Held drucken …“ in den modernen Designs).
     */
    public void druckeModern() {
        if (!modern.isSelected()) return;
        if (dirty || sheet == null) { dirty = true; refresh(); }
        if (sheet == null) {
            JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(this) != null ? this : null,
                    "Kein Held ausgewählt.", "Drucken", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        doPrint();
    }

    private void doPrint() {
        if (sheet == null) return;
        try {
            PrinterJob job = PrinterJob.getPrinterJob();
            job.setJobName("Heldenbogen – " + heroName);
            job.setPageable(sheet);
            if (job.printDialog()) job.print();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Drucken fehlgeschlagen: " + ex.getMessage(), "Druckvorschau", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportPdf() {
        if (sheet == null) return;
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter("PDF-Dokument", "pdf"));
        String dir = props.get("druck.pdfordner");
        if (dir != null && new File(dir).isDirectory()) fc.setCurrentDirectory(new File(dir));
        fc.setSelectedFile(new File(fc.getCurrentDirectory(), heroName.replaceAll("[\\\\/:*?\"<>|]", "_") + " - Heldenbogen.pdf"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".pdf")) f = new File(f.getParentFile(), f.getName() + ".pdf");
        save.accept("druck.pdfordner", f.getParent());
        final File target = f;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            PdfWriter.write(sheet, target, (heroName == null || heroName.isEmpty() ? "" : heroName + " – ") + "Heldenbogen");
            int r = JOptionPane.showConfirmDialog(this, "PDF gespeichert:\n" + target.getAbsolutePath() + "\n\nJetzt öffnen?",
                    "Druckvorschau", JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE);
            if (r == JOptionPane.YES_OPTION) {
                // gespeichert ist die PDF schon – scheitert nur das Öffnen, das auch so melden
                try {
                    if (!Desktop.isDesktopSupported()) throw new UnsupportedOperationException("kein PDF-Programm verknüpft");
                    Desktop.getDesktop().open(target);
                } catch (Exception oe) {
                    JOptionPane.showMessageDialog(this, "Die PDF wurde gespeichert, ließ sich aber nicht öffnen:\n"
                            + target.getAbsolutePath() + "\n\n" + oe.getMessage(), "Druckvorschau", JOptionPane.WARNING_MESSAGE);
                }
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "PDF konnte nicht gespeichert werden: " + ex.getMessage(), "Druckvorschau", JOptionPane.ERROR_MESSAGE);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    /** Zeichnet die Seiten untereinander mit Schatten. */
    private final class PagesView extends JPanel implements Scrollable {
        private static final int GAP = 24;

        PagesView() { setOpaque(true); }

        double scale() {
            String z = String.valueOf(zoom.getSelectedItem());
            Dimension vp = scroll.getViewport().getExtentSize();
            double px = 96.0 / 72.0;
            if (z.startsWith("Seitenbreite")) return Math.max(0.2, (vp.width - 2 * GAP) / ModernSheet.W);
            if (z.startsWith("Ganze")) return Math.max(0.2, Math.min((vp.width - 2 * GAP) / ModernSheet.W, (vp.height - 2 * GAP) / ModernSheet.H));
            try { return Integer.parseInt(z.replaceAll("[^0-9]", "")) / 100.0 * px; } catch (Exception e) { return px; }
        }

        @Override public Dimension getPreferredSize() {
            int n = sheet == null ? 1 : sheet.getNumberOfPages();
            double s = scale();
            return new Dimension((int) (ModernSheet.W * s) + 2 * GAP, (int) ((ModernSheet.H * s + GAP) * n) + GAP);
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Color bg = UIManager.getColor("Panel.background");
            if (bg == null) bg = Color.LIGHT_GRAY;
            g.setColor(darker(bg));
            g.fillRect(0, 0, getWidth(), getHeight());
            if (sheet == null) {
                g.setColor(UIManager.getColor("Label.disabledForeground"));
                String t = "Kein Held ausgewählt";
                g.drawString(t, (getWidth() - g.getFontMetrics().stringWidth(t)) / 2, 60);
                g.dispose();
                return;
            }
            ModernSheet.hints(g);
            double s = scale();
            int pw = (int) (ModernSheet.W * s), ph = (int) (ModernSheet.H * s);
            int x = Math.max(GAP, (getWidth() - pw) / 2);
            Rectangle clip = g.getClipBounds();
            for (int i = 0; i < sheet.getNumberOfPages(); i++) {
                int y = GAP + i * (ph + GAP);
                if (clip != null && (y > clip.y + clip.height || y + ph < clip.y)) continue;
                for (int sh = 6; sh > 0; sh--) {
                    g.setColor(new Color(0, 0, 0, 10));
                    g.fill(new RoundRectangle2D.Float(x - sh + 2, y - sh + 4, pw + 2 * sh - 4, ph + 2 * sh - 4, 10, 10));
                }
                Graphics2D pg = (Graphics2D) g.create(x, y, pw, ph);
                pg.transform(AffineTransform.getScaleInstance(s, s));
                sheet.paintPage(pg, i);
                pg.dispose();
            }
            g.dispose();
        }

        private Color darker(Color c) {
            boolean dark = (c.getRed() + c.getGreen() + c.getBlue()) / 3 < 128;
            int d = dark ? -10 : -18;
            return new Color(Math.max(0, c.getRed() + d), Math.max(0, c.getGreen() + d), Math.max(0, c.getBlue() + d));
        }

        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height - 40; }
        public boolean getScrollableTracksViewportWidth() { return getParent() != null && getParent().getWidth() > getPreferredSize().width; }
        public boolean getScrollableTracksViewportHeight() { return getParent() != null && getParent().getHeight() > getPreferredSize().height; }
    }

    /** Zwei Teile in einer Zeile (links und rechts); passt das nicht, steht der rechte Teil darunter (rechtsbündig). */
    static final class ZweiTeile implements LayoutManager {
        final int hgap, vgap;
        ZweiTeile(int hgap, int vgap) { this.hgap = hgap; this.vgap = vgap; }
        public void addLayoutComponent(String n, Component c) {}
        public void removeLayoutComponent(Component c) {}
        private boolean eineZeile(Container c) {
            if (c.getComponentCount() < 2) return true;
            Insets i = c.getInsets();
            int w = c.getWidth() - i.left - i.right;
            if (w <= 0) return true;
            return c.getComponent(0).getPreferredSize().width + hgap + c.getComponent(1).getPreferredSize().width <= w;
        }
        public Dimension preferredLayoutSize(Container c) {
            Insets i = c.getInsets();
            if (c.getComponentCount() < 2) return new Dimension(i.left + i.right, i.top + i.bottom);
            Dimension a = c.getComponent(0).getPreferredSize(), b = c.getComponent(1).getPreferredSize();
            int h = eineZeile(c) ? Math.max(a.height, b.height) : a.height + vgap + b.height;
            return new Dimension(Math.max(a.width, b.width) + i.left + i.right, h + i.top + i.bottom);
        }
        public Dimension minimumLayoutSize(Container c) { return preferredLayoutSize(c); }
        public void layoutContainer(Container c) {
            if (c.getComponentCount() < 2) return;
            Insets i = c.getInsets();
            int w = c.getWidth() - i.left - i.right;
            Component l = c.getComponent(0), r = c.getComponent(1);
            Dimension a = l.getPreferredSize(), b = r.getPreferredSize();
            if (eineZeile(c)) {
                int h = Math.max(a.height, b.height);
                l.setBounds(i.left, i.top + (h - a.height) / 2, Math.min(a.width, w), a.height);
                r.setBounds(i.left + w - b.width, i.top + (h - b.height) / 2, b.width, b.height);
            } else {
                l.setBounds(i.left, i.top, Math.min(a.width, w), a.height);
                r.setBounds(i.left + Math.max(0, w - b.width), i.top + a.height + vgap, Math.min(b.width, w), b.height);
            }
            if (c.getHeight() != preferredLayoutSize(c).height) SwingUtilities.invokeLater(c::revalidate);
        }
    }
}
