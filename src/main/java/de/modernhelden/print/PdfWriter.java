package de.modernhelden.print;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Schreibt den Heldenbogen als PDF: jede Seite als hochaufgelöstes Bild (200 dpi) und darüber eine unsichtbare
 * Textebene an denselben Stellen, damit die PDF durchsuchbar ist und sich Text markieren und kopieren lässt.
 */
public final class PdfWriter {

    private PdfWriter() {}

    private static final java.nio.charset.Charset WIN = java.nio.charset.Charset.forName("windows-1252");

    public static void write(ModernSheet sheet, File file) throws IOException { write(sheet, file, ""); }

    public static void write(ModernSheet sheet, File file, String titel) throws IOException {
        final float dpi = 200f, scale = dpi / 72f;
        int pw = Math.round(ModernSheet.W * scale), ph = Math.round(ModernSheet.H * scale);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();
        int n = sheet.getNumberOfPages();
        // Objektnummern: 1 Katalog, 2 Seitenbaum, je Seite: Seite, Inhalt, Bild; danach Schrift und Dokumentinfo
        int fontObj = 3 + n * 3, infoObj = fontObj + 1;
        write(out, "%PDF-1.4\n%âãÏÓ\n");
        offsets.add(out.size());
        write(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R /Lang (de-DE) >>\nendobj\n");
        offsets.add(out.size());
        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < n; i++) kids.append(3 + i * 3).append(" 0 R ");
        write(out, "2 0 obj\n<< /Type /Pages /Kids [" + kids + "] /Count " + n + " >>\nendobj\n");
        String mb = String.format(Locale.US, "[0 0 %.2f %.2f]", ModernSheet.W, ModernSheet.H);
        for (int i = 0; i < n; i++) {
            int pageObj = 3 + i * 3, contObj = pageObj + 1, imgObj = pageObj + 2;
            BufferedImage img = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.scale(scale, scale);
            List<TextAufnahme.Lauf> texte = new ArrayList<>();
            Graphics2D aufnahme = new TextAufnahme(g, texte, g.getTransform());
            sheet.paintPage(aufnahme, i);
            aufnahme.dispose();
            byte[] jpg = jpeg(img);

            offsets.add(out.size());
            write(out, pageObj + " 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox " + mb
                    + " /Resources << /XObject << /Im0 " + imgObj + " 0 R >> /Font << /F1 " + fontObj + " 0 R >> >> /Contents "
                    + contObj + " 0 R >>\nendobj\n");
            byte[] content = inhalt(texte);
            offsets.add(out.size());
            write(out, contObj + " 0 obj\n<< /Length " + content.length + " >>\nstream\n");
            out.write(content);
            write(out, "endstream\nendobj\n");
            offsets.add(out.size());
            write(out, imgObj + " 0 obj\n<< /Type /XObject /Subtype /Image /Width " + pw + " /Height " + ph
                    + " /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length " + jpg.length + " >>\nstream\n");
            out.write(jpg);
            write(out, "\nendstream\nendobj\n");
        }
        // unsichtbare Schrift: Standardschrift, alle Zeichen gleich breit (500); die echte Breite regelt Tz je Text
        offsets.add(out.size());
        StringBuilder w = new StringBuilder();
        for (int c = 32; c <= 255; c++) w.append("500 ");
        write(out, fontObj + " 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding"
                + " /FirstChar 32 /LastChar 255 /Widths [" + w.toString().trim() + "] >>\nendobj\n");
        offsets.add(out.size());
        ByteArrayOutputStream info = new ByteArrayOutputStream();
        write(info, infoObj + " 0 obj\n<< /Title ");
        info.write(infoText(titel == null || titel.isEmpty() ? "Heldenbogen" : titel));
        write(info, " /Creator ");
        info.write(infoText("Modern-UI-Plugin für die Helden-Software"));
        write(info, " >>\nendobj\n");
        info.writeTo(out);
        int xref = out.size();
        StringBuilder sb = new StringBuilder();
        sb.append("xref\n0 ").append(offsets.size() + 1).append("\n0000000000 65535 f \n");
        for (int o : offsets) sb.append(String.format("%010d 00000 n \n", o));
        sb.append("trailer\n<< /Size ").append(offsets.size() + 1).append(" /Root 1 0 R /Info ").append(infoObj)
                .append(" 0 R >>\nstartxref\n").append(xref).append("\n%%EOF\n");
        write(out, sb.toString());
        try (OutputStream fo = new FileOutputStream(file)) { out.writeTo(fo); }
    }

    /** Seiteninhalt: Bild über die ganze Seite, darüber jeder Text unsichtbar (Render-Modus 3) an seiner Stelle. */
    private static byte[] inhalt(List<TextAufnahme.Lauf> texte) throws IOException {
        ByteArrayOutputStream c = new ByteArrayOutputStream();
        write(c, String.format(Locale.US, "q %.2f 0 0 %.2f 0 0 cm /Im0 Do Q\n", ModernSheet.W, ModernSheet.H));
        if (texte.isEmpty()) return c.toByteArray();
        write(c, "BT 3 Tr\n");
        for (TextAufnahme.Lauf l : texte) {
            String t = ansi(l.text);
            if (t.trim().isEmpty() || l.groesse <= 0) continue;
            // Seitenpunkte (y nach unten) → PDF (y nach oben); Schrift aufrecht
            AffineTransform m = new AffineTransform(1, 0, 0, -1, 0, ModernSheet.H);
            m.concatenate(l.lage);
            m.scale(1, -1);
            double breiteStd = t.length() * 0.5 * l.groesse;
            double tz = breiteStd > 0 ? Math.max(1, Math.min(1000, 100 * l.breite / breiteStd)) : 100;
            write(c, String.format(Locale.US, "/F1 %.2f Tf %.1f Tz %.4f %.4f %.4f %.4f %.2f %.2f Tm ", l.groesse, tz,
                    m.getScaleX(), m.getShearY(), m.getShearX(), m.getScaleY(), m.getTranslateX(), m.getTranslateY()));
            c.write(pdfText(t));
            write(c, " Tj\n");
        }
        write(c, "ET\n");
        return c.toByteArray();
    }

    /**
     * Text für die Textebene: Zeichen, die es in WinAnsi nicht gibt, durch gleichwertige ersetzen (Minus, ⅓, Pfeil,
     * Kästchen), damit Suche und Kopieren sie finden; Steuerzeichen werden Leerzeichen.
     */
    static String ansi(String s) {
        String t = s.replace('\u2212', '-').replace("\u2153", "1/3").replace("\u2154", "2/3").replace("\u2192", "->")
                .replace("\u2190", "<-").replace("\u2264", "<=").replace("\u2265", ">=").replace("\u25a1", "[ ]")
                .replace("\u2610", "[ ]").replace("\u2713", "x").replace("\u2714", "x").replace('\u2009', ' ').replace('\u202f', ' ');
        t = t.replaceAll("\\p{Cntrl}", " ");
        // übrige Zeichen außerhalb von WinAnsi: Akzente weglassen (ź → z), Ł/Đ/ı umschreiben, Kyrillisch
        // transliterieren (Артём → Artjom); was dann noch fehlt (z. B. Emoji), entfällt in der Textebene
        java.nio.charset.CharsetEncoder enc = WIN.newEncoder();
        StringBuilder sb = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); ) {
            int cp = t.codePointAt(i);
            i += Character.charCount(cp);
            String z = new String(Character.toChars(cp));
            if (enc.canEncode(z)) { sb.append(z); continue; }
            String e = ERSATZ.get(cp);
            if (e == null) {
                String ohne = java.text.Normalizer.normalize(z, java.text.Normalizer.Form.NFKD).replaceAll("\\p{M}", "");
                if (!ohne.isEmpty() && enc.canEncode(ohne)) e = ohne;
            }
            if (e == null) {
                int k = KYRILLISCH.indexOf(Character.toLowerCase(cp));
                if (cp < 0x10000 && k >= 0) {
                    e = KYR_LATEIN[k];
                    if (Character.isUpperCase(cp) && !e.isEmpty()) e = Character.toUpperCase(e.charAt(0)) + e.substring(1);
                }
            }
            if (e != null) sb.append(e);
        }
        return sb.toString();
    }

    private static final java.util.Map<Integer, String> ERSATZ = new java.util.HashMap<>();
    static {
        String[][] e = {{"\u0141", "L"}, {"\u0142", "l"}, {"\u0110", "D"}, {"\u0111", "d"}, {"\u0131", "i"},
                {"\u0126", "H"}, {"\u0127", "h"}, {"\u2032", "'"}, {"\u2033", "\""}, {"\u2010", "-"}, {"\u2011", "-"}};
        for (String[] x : e) ERSATZ.put((int) x[0].charAt(0), x[1]);
    }
    private static final String KYRILLISCH = "абвгдеёжзийклмнопрстуфхцчшщъыьэюя";
    private static final String[] KYR_LATEIN = {"a", "b", "w", "g", "d", "e", "jo", "sch", "s", "i", "j", "k", "l", "m",
            "n", "o", "p", "r", "s", "t", "u", "f", "ch", "z", "tsch", "sch", "schtsch", "", "y", "", "e", "ju", "ja"};

    /** Dokumentinfo (z. B. Titel) als UTF-16 – dort gilt nicht WinAnsi, sondern PDFDocEncoding bzw. Unicode. */
    private static byte[] infoText(String s) {
        StringBuilder h = new StringBuilder("<FEFF");
        for (char c : s.toCharArray()) h.append(String.format("%04X", (int) c));
        return h.append('>').toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    /** PDF-Zeichenkette in WinAnsi (Windows-1252); nicht darstellbare Zeichen werden zu „?“. */
    private static byte[] pdfText(String s) {
        byte[] b = s.getBytes(WIN);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write('(');
        for (byte x : b) {
            if (x == '(' || x == ')' || x == '\\') o.write('\\');
            o.write(x);
        }
        o.write(')');
        return o.toByteArray();
    }

    private static void write(ByteArrayOutputStream out, String s) throws IOException {
        out.write(s.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static byte[] jpeg(BufferedImage img) throws IOException {
        ImageWriter w = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam p = w.getDefaultWriteParam();
        p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        p.setCompressionQuality(0.92f);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (MemoryCacheImageOutputStream ios = new MemoryCacheImageOutputStream(bos)) {
            w.setOutput(ios);
            w.write(null, new IIOImage(img, null, null), p);
        } finally {
            w.dispose();
        }
        return bos.toByteArray();
    }
}
