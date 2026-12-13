package de.modernhelden;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.*;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * „Datei → Held drucken …“ (Strg+P) und das Drucker-Symbol der Werkzeugleiste drucken den Bogen, der in der
 * Druckvorschau gewählt ist: bei „Modern“ den modernen Heldenbogen (wie „Drucken …“ in der Vorschau), bei „Original“
 * wie bisher den Bogen der Helden-Software.
 *
 * Die Knöpfe der Helden-Software bleiben erhalten; nur ihre Aktion wird beim Klick weitergereicht. Die Entscheidung
 * fällt bei jedem Klick neu, ein Designwechsel braucht deshalb nichts zurückzubauen.
 */
final class DruckUmleitung {
    private static final String MARKE = "modernhelden.druckUmleitung";

    private DruckUmleitung() { }

    /**
     * @param modern     true, wenn der moderne Bogen gedruckt werden soll (Vorschau auf „Modern“)
     * @param drucken    druckt den modernen Bogen
     */
    static void installieren(JFrame frame, BooleanSupplier modern, Runnable drucken) {
        if (frame == null) return;
        List<AbstractButton> ziele = new ArrayList<>();
        Set<ActionListener> druckAktionen = new HashSet<>();
        JMenuBar mb = frame.getJMenuBar();
        if (mb != null) for (int i = 0; i < mb.getMenuCount(); i++) {
            JMenu m = mb.getMenu(i);
            if (m == null) continue;
            for (Component c : m.getMenuComponents()) {
                if (!(c instanceof JMenuItem)) continue;
                JMenuItem it = (JMenuItem) c;
                String t = String.valueOf(it.getText()).trim();
                // nur „Held drucken …“ – nicht „(BETA) Held drucken (Nur geänderte Seiten)“
                if (t.startsWith("Held drucken")) {
                    ziele.add(it);
                    druckAktionen.addAll(Arrays.asList(it.getActionListeners()));
                }
            }
        }
        if (ziele.isEmpty()) return;
        // Drucker-Symbol der Werkzeugleiste: derselbe Listener wie der Menüeintrag oder „drucken“ im Tooltip
        for (AbstractButton b : knoepfe(frame.getContentPane())) {
            if (b instanceof JMenuItem) continue;
            boolean gleich = false;
            for (ActionListener l : b.getActionListeners()) if (druckAktionen.contains(l)) gleich = true;
            String tip = String.valueOf(b.getToolTipText()).toLowerCase(Locale.GERMAN);
            if (gleich || tip.contains("held drucken") || tip.equals("drucken")) ziele.add(b);
        }
        for (AbstractButton b : ziele) umleiten(b, modern, drucken);
    }

    private static void umleiten(AbstractButton b, BooleanSupplier modern, Runnable drucken) {
        if (Boolean.TRUE.equals(b.getClientProperty(MARKE))) return;
        b.putClientProperty(MARKE, Boolean.TRUE);
        final Action aktion = b.getAction();
        if (aktion != null) {
            // Die Knöpfe hängen an einer Action (Symbol, Text, Tooltip, Kürzel Strg+P): sie durch eine Hülle ersetzen,
            // die alles von der Action übernimmt und nur das Ausführen weiterreicht. removeActionListener(aktion)
            // würde die Action vom Knopf lösen – samt Symbol und Text.
            // Darstellung, die die Helden-Software nach dem Zuweisen der Action noch selbst gesetzt hat (z. B. Knopf
            // der Werkzeugleiste ohne Text, eigenes Symbol), unverändert übernehmen
            String text = b.getText(), tip = b.getToolTipText();
            Icon icon = b.getIcon(), aus = b.getDisabledIcon(), rollover = b.getRolloverIcon(), gedrueckt = b.getPressedIcon();
            boolean ohneText = b.getHideActionText();
            int mnemonic = b.getMnemonic();
            KeyStroke kuerzel = b instanceof JMenuItem ? ((JMenuItem) b).getAccelerator() : null;
            b.setAction(new Huelle(aktion, modern, drucken));
            if (b instanceof JMenuItem) ((JMenuItem) b).setAccelerator(kuerzel);
            b.setMnemonic(mnemonic);
            b.setHideActionText(ohneText || text == null || text.isEmpty());
            if (!b.getHideActionText()) b.setText(text);
            b.setToolTipText(tip);
            b.setIcon(icon);
            if (aus != null) b.setDisabledIcon(aus);
            if (rollover != null) b.setRolloverIcon(rollover);
            if (gedrueckt != null) b.setPressedIcon(gedrueckt);
            return;
        }
        final ActionListener[] original = b.getActionListeners();
        for (ActionListener l : original) b.removeActionListener(l);
        b.addActionListener(e -> {
            if (moderner(modern)) { drucken.run(); return; }
            for (ActionListener l : original) l.actionPerformed(e);
        });
    }

    private static boolean moderner(BooleanSupplier modern) {
        try { return modern.getAsBoolean(); } catch (RuntimeException ex) { return false; }
    }

    /** Action, die alles von der Action der Helden-Software übernimmt; nur beim Ausführen wird entschieden. */
    private static final class Huelle implements Action {
        final Action original;
        final BooleanSupplier modern;
        final Runnable drucken;

        Huelle(Action original, BooleanSupplier modern, Runnable drucken) {
            this.original = original; this.modern = modern; this.drucken = drucken;
        }

        @Override public void actionPerformed(ActionEvent e) {
            if (moderner(modern)) drucken.run(); else original.actionPerformed(e);
        }
        @Override public Object getValue(String key) { return original.getValue(key); }
        @Override public void putValue(String key, Object value) { original.putValue(key, value); }
        @Override public void setEnabled(boolean b) { original.setEnabled(b); }
        @Override public boolean isEnabled() { return original.isEnabled(); }
        @Override public void addPropertyChangeListener(java.beans.PropertyChangeListener l) { original.addPropertyChangeListener(l); }
        @Override public void removePropertyChangeListener(java.beans.PropertyChangeListener l) { original.removePropertyChangeListener(l); }
    }

    private static List<AbstractButton> knoepfe(Container c) {
        List<AbstractButton> l = new ArrayList<>();
        Deque<Component> q = new ArrayDeque<>();
        q.add(c);
        while (!q.isEmpty()) {
            Component k = q.poll();
            if (k instanceof AbstractButton) l.add((AbstractButton) k);
            // nur Werkzeugleisten durchsuchen, nicht die Reiter (dort gibt es eigene „Drucken …“-Knöpfe)
            if (k instanceof JTabbedPane) continue;
            if (k instanceof Container) for (Component x : ((Container) k).getComponents()) q.add(x);
        }
        return l;
    }
}
