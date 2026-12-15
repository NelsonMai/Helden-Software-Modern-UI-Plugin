package de.modernhelden.print;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Rectangle2D;
import java.text.AttributedCharacterIterator;
import java.util.List;

/**
 * Reicht alle Zeichenbefehle an eine echte Grafik durch und merkt sich dabei jeden gezeichneten Text mit Position,
 * Schriftgröße und Breite (in Seitenkoordinaten, Punkt, y nach unten). Daraus schreibt {@link PdfWriter} eine
 * unsichtbare Textebene über das Seitenbild, damit die PDF durchsuchbar ist und sich Text markieren lässt.
 */
final class TextAufnahme extends Graphics2D {

    /** Ein gezeichneter Text: Inhalt, Transformation (Seitenpunkte, Grundlinie bei 0/0) und Breite in Schrift-Einheiten. */
    static final class Lauf {
        final String text;
        final AffineTransform lage;
        final float groesse;
        final double breite;
        Lauf(String text, AffineTransform lage, float groesse, double breite) {
            this.text = text; this.lage = lage; this.groesse = groesse; this.breite = breite;
        }
    }

    private final Graphics2D d;
    private final List<Lauf> laeufe;
    private final AffineTransform basisInvers;

    /** @param basis Transformation, unter der die Seite in Punkt gezeichnet wird (z. B. die Skalierung aufs Bild) */
    TextAufnahme(Graphics2D d, List<Lauf> laeufe, AffineTransform basis) {
        this.d = d;
        this.laeufe = laeufe;
        AffineTransform inv;
        try { inv = basis.createInverse(); } catch (NoninvertibleTransformException e) { inv = new AffineTransform(); }
        this.basisInvers = inv;
    }

    private TextAufnahme(Graphics2D d, List<Lauf> laeufe, AffineTransform basisInvers, boolean kopie) {
        this.d = d;
        this.laeufe = laeufe;
        this.basisInvers = basisInvers;
    }

    private void merke(String s, float x, float y) {
        if (s == null || s.trim().isEmpty()) return;
        Font f = d.getFont();
        FontRenderContext frc = d.getFontRenderContext();
        Rectangle2D b = f.getStringBounds(s, frc);
        // ganz weggeschnittenen Text nicht aufnehmen (z. B. außerhalb eines Kastens)
        Shape clip = d.getClip();
        if (clip != null && !clip.intersects(x + b.getX(), y + b.getY(), Math.max(1, b.getWidth()), Math.max(1, b.getHeight()))) return;
        AffineTransform basis = new AffineTransform(basisInvers);
        basis.concatenate(d.getTransform());
        // jedes Wort einzeln an seine genaue Stelle, damit Markieren und Suchtreffer genau über dem Bild liegen
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\S+").matcher(s);
        while (m.find()) {
            double vor = m.start() == 0 ? 0 : f.getStringBounds(s, 0, m.start(), frc).getWidth();
            double bis = f.getStringBounds(s, 0, m.end(), frc).getWidth();
            AffineTransform t = new AffineTransform(basis);
            t.translate(x + vor, y);
            laeufe.add(new Lauf(m.group(), t, f.getSize2D(), bis - vor));
        }
    }

    @Override public void drawString(String s, float x, float y) { merke(s, x, y); d.drawString(s, x, y); }
    @Override public void drawString(String s, int x, int y) { merke(s, x, y); d.drawString(s, x, y); }
    @Override public void drawString(AttributedCharacterIterator it, float x, float y) {
        StringBuilder sb = new StringBuilder();
        for (char c = it.first(); c != AttributedCharacterIterator.DONE; c = it.next()) sb.append(c);
        merke(sb.toString(), x, y);
        d.drawString(it, x, y);
    }
    @Override public void drawString(AttributedCharacterIterator it, int x, int y) { drawString(it, (float) x, (float) y); }
    @Override public Graphics create() { return new TextAufnahme((Graphics2D) d.create(), laeufe, basisInvers, true); }

    // ---- unverändert durchgereicht ----
    @Override public void scale(double a0, double a1) { d.scale(a0, a1); }
    @Override public void fill(java.awt.Shape a0) { d.fill(a0); }
    @Override public void transform(java.awt.geom.AffineTransform a0) { d.transform(a0); }
    @Override public void rotate(double a0, double a1, double a2) { d.rotate(a0, a1, a2); }
    @Override public void rotate(double a0) { d.rotate(a0); }
    @Override public boolean hit(java.awt.Rectangle a0, java.awt.Shape a1, boolean a2) { return d.hit(a0, a1, a2); }
    @Override public java.awt.Paint getPaint() { return d.getPaint(); }
    @Override public void setPaint(java.awt.Paint a0) { d.setPaint(a0); }
    @Override public void draw(java.awt.Shape a0) { d.draw(a0); }
    @Override public boolean drawImage(java.awt.Image a0, java.awt.geom.AffineTransform a1, java.awt.image.ImageObserver a2) { return d.drawImage(a0, a1, a2); }
    @Override public void drawImage(java.awt.image.BufferedImage a0, java.awt.image.BufferedImageOp a1, int a2, int a3) { d.drawImage(a0, a1, a2, a3); }
    @Override public void drawRenderedImage(java.awt.image.RenderedImage a0, java.awt.geom.AffineTransform a1) { d.drawRenderedImage(a0, a1); }
    @Override public void drawRenderableImage(java.awt.image.renderable.RenderableImage a0, java.awt.geom.AffineTransform a1) { d.drawRenderableImage(a0, a1); }
    @Override public void drawGlyphVector(java.awt.font.GlyphVector a0, float a1, float a2) { d.drawGlyphVector(a0, a1, a2); }
    @Override public java.awt.GraphicsConfiguration getDeviceConfiguration() { return d.getDeviceConfiguration(); }
    @Override public void setComposite(java.awt.Composite a0) { d.setComposite(a0); }
    @Override public void setStroke(java.awt.Stroke a0) { d.setStroke(a0); }
    @Override public void setRenderingHint(java.awt.RenderingHints.Key a0, java.lang.Object a1) { d.setRenderingHint(a0, a1); }
    @Override public java.lang.Object getRenderingHint(java.awt.RenderingHints.Key a0) { return d.getRenderingHint(a0); }
    @Override public void setRenderingHints(java.util.Map a0) { d.setRenderingHints(a0); }
    @Override public void addRenderingHints(java.util.Map a0) { d.addRenderingHints(a0); }
    @Override public java.awt.RenderingHints getRenderingHints() { return d.getRenderingHints(); }
    @Override public void translate(double a0, double a1) { d.translate(a0, a1); }
    @Override public void translate(int a0, int a1) { d.translate(a0, a1); }
    @Override public void shear(double a0, double a1) { d.shear(a0, a1); }
    @Override public void setTransform(java.awt.geom.AffineTransform a0) { d.setTransform(a0); }
    @Override public java.awt.geom.AffineTransform getTransform() { return d.getTransform(); }
    @Override public java.awt.Composite getComposite() { return d.getComposite(); }
    @Override public void setBackground(java.awt.Color a0) { d.setBackground(a0); }
    @Override public java.awt.Color getBackground() { return d.getBackground(); }
    @Override public java.awt.Stroke getStroke() { return d.getStroke(); }
    @Override public void clip(java.awt.Shape a0) { d.clip(a0); }
    @Override public java.awt.font.FontRenderContext getFontRenderContext() { return d.getFontRenderContext(); }
    @Override public void setColor(java.awt.Color a0) { d.setColor(a0); }
    @Override public void dispose() { d.dispose(); }
    @Override public java.awt.Color getColor() { return d.getColor(); }
    @Override public void fillRect(int a0, int a1, int a2, int a3) { d.fillRect(a0, a1, a2, a3); }
    @Override public boolean drawImage(java.awt.Image a0, int a1, int a2, int a3, int a4, int a5, int a6, int a7, int a8, java.awt.image.ImageObserver a9) { return d.drawImage(a0, a1, a2, a3, a4, a5, a6, a7, a8, a9); }
    @Override public boolean drawImage(java.awt.Image a0, int a1, int a2, java.awt.image.ImageObserver a3) { return d.drawImage(a0, a1, a2, a3); }
    @Override public boolean drawImage(java.awt.Image a0, int a1, int a2, java.awt.Color a3, java.awt.image.ImageObserver a4) { return d.drawImage(a0, a1, a2, a3, a4); }
    @Override public boolean drawImage(java.awt.Image a0, int a1, int a2, int a3, int a4, java.awt.image.ImageObserver a5) { return d.drawImage(a0, a1, a2, a3, a4, a5); }
    @Override public boolean drawImage(java.awt.Image a0, int a1, int a2, int a3, int a4, int a5, int a6, int a7, int a8, java.awt.Color a9, java.awt.image.ImageObserver a10) { return d.drawImage(a0, a1, a2, a3, a4, a5, a6, a7, a8, a9, a10); }
    @Override public boolean drawImage(java.awt.Image a0, int a1, int a2, int a3, int a4, java.awt.Color a5, java.awt.image.ImageObserver a6) { return d.drawImage(a0, a1, a2, a3, a4, a5, a6); }
    @Override public void clipRect(int a0, int a1, int a2, int a3) { d.clipRect(a0, a1, a2, a3); }
    @Override public java.awt.Font getFont() { return d.getFont(); }
    @Override public java.awt.FontMetrics getFontMetrics(java.awt.Font a0) { return d.getFontMetrics(a0); }
    @Override public void drawLine(int a0, int a1, int a2, int a3) { d.drawLine(a0, a1, a2, a3); }
    @Override public void drawPolygon(int[] a0, int[] a1, int a2) { d.drawPolygon(a0, a1, a2); }
    @Override public void fillPolygon(int[] a0, int[] a1, int a2) { d.fillPolygon(a0, a1, a2); }
    @Override public java.awt.Rectangle getClipBounds() { return d.getClipBounds(); }
    @Override public void setPaintMode() { d.setPaintMode(); }
    @Override public void setXORMode(java.awt.Color a0) { d.setXORMode(a0); }
    @Override public void setFont(java.awt.Font a0) { d.setFont(a0); }
    @Override public void setClip(int a0, int a1, int a2, int a3) { d.setClip(a0, a1, a2, a3); }
    @Override public void setClip(java.awt.Shape a0) { d.setClip(a0); }
    @Override public java.awt.Shape getClip() { return d.getClip(); }
    @Override public void copyArea(int a0, int a1, int a2, int a3, int a4, int a5) { d.copyArea(a0, a1, a2, a3, a4, a5); }
    @Override public void clearRect(int a0, int a1, int a2, int a3) { d.clearRect(a0, a1, a2, a3); }
    @Override public void drawRoundRect(int a0, int a1, int a2, int a3, int a4, int a5) { d.drawRoundRect(a0, a1, a2, a3, a4, a5); }
    @Override public void fillRoundRect(int a0, int a1, int a2, int a3, int a4, int a5) { d.fillRoundRect(a0, a1, a2, a3, a4, a5); }
    @Override public void drawOval(int a0, int a1, int a2, int a3) { d.drawOval(a0, a1, a2, a3); }
    @Override public void fillOval(int a0, int a1, int a2, int a3) { d.fillOval(a0, a1, a2, a3); }
    @Override public void drawArc(int a0, int a1, int a2, int a3, int a4, int a5) { d.drawArc(a0, a1, a2, a3, a4, a5); }
    @Override public void fillArc(int a0, int a1, int a2, int a3, int a4, int a5) { d.fillArc(a0, a1, a2, a3, a4, a5); }
    @Override public void drawPolyline(int[] a0, int[] a1, int a2) { d.drawPolyline(a0, a1, a2); }
}
