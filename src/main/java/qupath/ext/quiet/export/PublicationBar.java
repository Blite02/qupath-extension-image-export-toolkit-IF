// Added for QuIET IF Custom.
// SPDX-License-Identifier: Apache-2.0
package qupath.ext.quiet.export;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.util.Locale;
import static qupath.ext.quiet.export.IfOptions.Style.*;

/** One calibrated layout per output region. Never infer scale from a nominal magnification. */
record PublicationBar(double um, double pixels, int x, int y, int thickness, Font font,
                      Shape label, Color line, Color text, String warning) {
    static final FontRenderContext FRC = new FontRenderContext(null, true, true);
    static PublicationBar omitted(String reason) {
        return new PublicationBar(0,0,0,0,0,null,null,null,null,reason);
    }
    boolean enabled() { return font != null; }
    static String hex(Color c) { return c == null ? "" : String.format(Locale.ROOT,"#%06X",c.getRGB() & 0xffffff); }

    static PublicationBar layout(RenderedExportConfig cfg, int w, int h, double umPerPx) {
        var s = cfg.scaleBar();
        if (!s.show()) return omitted("");
        if (!Double.isFinite(umPerPx) || umPerPx <= 0)
            return omitted("Missing pixel width calibration. Check image calibration. Scale bar omitted.");
        var b = cfg.ifOptions().bar();
        boolean original = b.style() == ORIGINAL;
        double length = b.microns() > 0 ? b.microns() : ScaleBarRenderer.resolveLengthMicrons(w,h,umPerPx,0);
        double px = length / umPerPx;
        if (!Double.isFinite(px) || px < (original ? 2 : 1))
            return omitted("Scale bar too small to resolve. Increase resolution or bar length.");
        int d = Math.min(w,h);
        int mx = b.marginX() < 0 ? Math.max(3, Math.round(d * .035f)) : b.marginX();
        int my = b.marginY() < 0 ? Math.max(3, Math.round(d * .035f)) : b.marginY();
        int thick = b.thickness() > 0 ? b.thickness() : Math.max(2, Math.round(d * .008f));
        int size = s.fontSize() > 0 ? s.fontSize() : Math.max(10, Math.round(d * .042f));
        int gap = b.gap() < 0 ? Math.max(2, Math.round(size * .22f)) : b.gap();
        if (original) {
            mx = my = ScaleBarRenderer.margin(w,h);
            thick = ScaleBarRenderer.barHeight(h);
            size = TextRenderUtils.resolveFontSize(s.fontSize(),d);
            gap = 4;
        }
        String value = BigDecimal.valueOf(length >= 1000 ? length/1000 : length).stripTrailingZeros().toPlainString()
            + (length >= 1000 ? " mm" : " µm");
        int weight = s.bold() ? Font.BOLD : Font.PLAIN;
        Font font = original ? new Font(Font.SANS_SERIF, weight, size)
                : labelFont(b.font(), weight, size, value);
        if (!original && font.canDisplayUpTo(value) != -1)
            return omitted("No font available for the scale bar units. Choose another font.");
        Shape glyphs = font.createGlyphVector(FRC, value).getOutline();
        var box = glyphs.getBounds2D();
        int span = (int)Math.ceil(Math.max(px,box.getWidth()));
        if (px > w || span + 2L*mx > w || box.getHeight() + gap + thick + 2.0*my > h)
            return omitted(value + " scale bar or label does not fit " + w + " × " + h +
                " px. Reduce length, font or margins. Bar omitted.");
        boolean right = s.position().name().endsWith("RIGHT");
        boolean lower = s.position().name().startsWith("LOWER");
        double center = (right ? w - mx - span/2.0 : mx + span/2.0);
        int left = (int)Math.round(center - px/2);
        int top = lower ? h-my-thick : my+(int)Math.ceil(box.getHeight())+gap;
        var label = AffineTransform.getTranslateInstance(left+px/2-box.getCenterX(),
                top-gap-box.getMaxY()).createTransformedShape(glyphs);
        Color preset = switch (b.style()) {
            case PUBLICATION_WHITE -> Color.WHITE;
            case PUBLICATION_BLACK -> Color.BLACK;
            default -> s.colorAsAwt();
        };
        return new PublicationBar(length,px,left,top,thick,font,label,preset,
                b.style()==CUSTOM ? Color.decode(b.textColor()) : preset,"");
    }

    // Saved presets can come from another computer. Reject silent Dialog substitution
    // and check the micro sign before computing the shared label geometry.
    static Font labelFont(String requested, int style, int size, String label) {
        for (String family : new String[]{requested, "Arial", "Helvetica Neue", "Helvetica", Font.SANS_SERIF}) {
            if (family == null || family.isBlank()) continue;
            Font f = new Font(family, style, size);
            if (Font.DIALOG.equals(f.getFamily(Locale.ROOT)) && !Font.DIALOG.equalsIgnoreCase(family)) continue;
            if (f.canDisplayUpTo(label) == -1) return f;
        }
        return new Font(Font.SANS_SERIF, style, size);
    }

    // Sample once on the shared composite, never independently on single channels.
    PublicationBar contrast(BufferedImage merged) {
        return contrast(merged,1);
    }
    PublicationBar contrast(BufferedImage merged,double zoom) {
        if (!enabled()) return this;
        double luminance = 0;
        int n = 0;
        for (int j = Math.max(0,(int)((y-font.getSize())*zoom)); j <= y*zoom && j<merged.getHeight(); j+=2)
            for (int i=(int)(x*zoom); i<(x+pixels)*zoom && i<merged.getWidth(); i+=2) {
                var c = new Color(merged.getRGB(i,j));
                luminance += c.getRed()*.2126 + c.getGreen()*.7152 + c.getBlue()*.0722;
                n++;
            }
        var color = luminance > n*128 ? Color.BLACK : Color.WHITE;
        return new PublicationBar(um,pixels,x,y,thickness,font,label,color,color,warning);
    }

    void paint(Graphics2D target, int w, int h, RenderedExportConfig cfg, BufferedImage reference) {
        if (!enabled()) return;
        Graphics2D g = (Graphics2D)target.create();
        try {
            var b = cfg.ifOptions().bar();
            if (b.style() == ORIGINAL) {
                ScaleBarRenderer.drawScaleBar(g,w,h,um/pixels,cfg.scaleBar().position(),line,
                        font.getSize(),font.isBold(),RenderedImageExporter.scaleBarBackground(cfg),
                        TextRenderUtils.Backdrop.of(reference),um);
                return;
            }
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_RENDERING,RenderingHints.VALUE_RENDER_QUALITY);
            var bar = new Rectangle2D.Double(x,y,pixels,thickness);
            var bg = text.getRed()+text.getGreen()+text.getBlue() > 382 ? Color.BLACK : Color.WHITE;
            if (b.style()==CUSTOM && cfg.scaleBar().backgroundBox()) {
                var bounds = bar.getBounds().union(label.getBounds());
                bounds.grow(3,3);
                g.setColor(new Color(bg.getRGB() & 0xffffff | 0xa6000000,true));
                g.fill(bounds);
            }
            if (b.style()==CUSTOM && b.outline()) {
                g.setColor(bg);
                g.setStroke(new BasicStroke(Math.max(1f,font.getSize()/12f)));
                g.draw(label);
            }
            g.setColor(line);
            g.fill(bar);
            g.setColor(text);
            g.fill(label);
        } finally {
            g.dispose();
        }
    }
}
