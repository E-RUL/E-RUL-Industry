package com.erul.industry;

import static com.erul.industry.ConsoleReadout.*;
import static com.erul.industry.IndustryConsole.*;
import static java.lang.Math.*;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.QuadCurve2D;

/** A small transparent instrument layer, independent of the cached text and inventory frame. */
@SideOnly(Side.CLIENT)
final class ConsoleInstrument {
    private static final Color GOLD = new Color(0xe9c582), STEEL = new Color(0x7e93ad), WHITE = new Color(0xecfaff);
    private static final double TAU = 2 * PI;
    private final Graphics2D g;
    private final ConsoleReadout data;
    private final double time, progress;
    private final boolean live;
    private final Color light;

    static Color accent(int id) {
        switch (id) {
            case DISH: return new Color(0x83d3f9);
            case REACTOR: return new Color(0xffbc78);
            case SIPHON: return new Color(0xd0aeff);
            case MOBIUS: return new Color(0x93bcff);
            case RESONATOR: return new Color(0x78e7d3);
            case INDUCER: return new Color(0xbbc1ff);
            default: return new Color(0xff9765);
        }
    }

    private ConsoleInstrument(Graphics2D canvas, int id, ConsoleReadout readout, double seconds) {
        g = canvas;
        data = readout;
        progress = data.fraction();
        live = data.has(MOVING);
        time = live ? seconds : 0;
        light = data.has(FORMED) ? accent(id) : STEEL;
    }

    static void draw(Graphics2D g, int id, ConsoleReadout data, int width, int height, double time) {
        IndustryScreen.prepare(g);
        ConsoleInstrument art = new ConsoleInstrument(g, id, data, time);
        g.clipRect(0, 0, width, height);
        g.translate(width * .5, height * .5);
        art.grid(width, height);
        double scale = min(width / 112., height / 72.);
        if (height > 92 && (id == RESONATOR || id == INDUCER || id == REACTOR)) scale *= min(1.23, height / 92.);
        g.scale(scale, scale);
        switch (id) {
            case DISH: art.collector(); break;
            case REACTOR: art.chamber(); break;
            case SIPHON: art.siphon(); break;
            case MOBIUS: art.orbit(); break;
            case RESONATOR: art.resonance(); break;
            case INDUCER: art.induction(); break;
            case MAGNET: art.generator(); break;
        }
    }

    private Color alpha(Color color, int opacity) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), opacity);
    }

    private void draw(Shape shape, Color color, double width) {
        g.setStroke(new BasicStroke((float)width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(color);
        g.draw(shape);
    }

    private void line(double ax, double ay, double bx, double by, Color color, double width) {
        draw(new Line2D.Double(ax, ay, bx, by), color, width);
    }

    private void ellipse(double x, double y, double rx, double ry, Color color, double width) {
        draw(new Ellipse2D.Double(x - rx, y - ry, rx * 2, ry * 2), color, width);
    }

    private void glow(double x, double y, double r, Color color, int opacity) {
        g.setPaint(new RadialGradientPaint((float)x, (float)y, (float)r, new float[]{0, .28f, 1},
            new Color[]{alpha(color, opacity), alpha(color, opacity / 2), alpha(color, 0)}));
        g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
    }

    private void star(double x, double y, Color color, double radius) {
        glow(x, y, radius * 5, color, 165);
        line(x - 1.9 * radius, y, x + 1.9 * radius, y, color, .5);
        line(x, y - radius, x, y + radius, WHITE, .6);
    }

    private void grid(int width, int height) {
        int w = width / 2, h = height / 2;
        glow(0, 0, max(w, h), light, live ? 55 : 28);
        Color faint = alpha(STEEL, 35);
        for (int x = -50; x <= 50; x += 10) line(x, -h, x, h, faint, .4);
        for (int y = 0; y < h; y += 10) {
            line(-w, y, w, y, faint, .4);
            if (y > 0) line(-w, -y, w, -y, faint, .4);
        }
        for (int side : new int[]{-1, 1}) {
            for (int j = -4; j <= 4; j++) {
                int length = j == 0 ? 5 : 2;
                line(side * w, j * 6, side * (w - length), j * 6, j == 0 ? GOLD : STEEL, .55);
            }
        }
    }

    private void collector() {
        // Inclined parabolic reflector, feed and focused incoming wavefronts.
        line(-28, 27, -16, 7, STEEL, 2);
        line(-8, 27, -16, 7, STEEL, 2);
        line(-34, 28, -2, 28, GOLD, 1);
        g.translate(-10, 2);
        g.rotate(.57);
        for (int i = -3; i <= 3; i++) {
            double x = i * 10;
            line(x, -6, 0, -24, alpha(light, 100), .5);
            line(x, -6, x * .3, 11, STEEL, .62);
        }
        for (int i = 0; i < 4; i++) ellipse(0, -6 + 17 * (1 - i * i / 9.), i * 10 + 1, 1 + i * 2, light, .82);
        draw(new QuadCurve2D.Double(-31, -6, 0, 32, 31, -6), GOLD, 1.4);
        line(-31, -6, 0, -24, GOLD, .9);
        line(31, -6, 0, -24, GOLD, .9);
        ellipse(0, -24, 4, 1.7, WHITE, 1);
        if (live) {
            for (int i = 0; i < 3; i++) {
                double phase = time * .55 + i / 3.;
                double y = -44 + 32 * (phase - floor(phase));
                draw(new QuadCurve2D.Double(-19, y, 0, y + 7, 19, y), alpha(light, 155), 1);
            }
            star(0, -24, light, 2.1);
            star(0, -24 + 34 * progress, light, 1.6);
        }
    }

    private void chamber() {
        Color core = data.power() > 0 ? GOLD : new Color(0xbba4ff);
        for (int i = 0; i < 24; i++) {
            draw(new Arc2D.Double(-31, -31, 62, 62, 90 - 15 * i, -10, Arc2D.OPEN),
                i < progress * 24 ? GOLD : alpha(STEEL, 150), 1.5);
        }
        for (int j = 0; j < 3; j++) {
            AffineTransform old = g.getTransform();
            g.rotate(j * PI / 3. + time * .28);
            ellipse(0, 0, 27, 10, alpha(light, 90), 2);
            ellipse(0, 0, 27, 10, light, .6);
            double a = j * 2 + time * 1.6;
            if (live) star(27 * cos(a), 10 * sin(a), core, 1.4);
            g.setTransform(old);
        }
        double r = 4 + progress * 6;
        ellipse(0, 0, r + 2, r + 2, core, .9);
        glow(0, 0, r * 2.4, core, live ? 240 : 72);
        if (live) star(0, 0, WHITE, r * .55);
    }

    private void siphon() {
        int groups = data.values[COMBS];
        for (int side : new int[]{-1, 1}) {
            line(-42, side * 22, 39, side * 22, STEEL, 2);
            line(-44, side * 24, 42, side * 24, GOLD, .65);
        }
        for (int i = 0; i < groups; i++) {
            double x = -40 + 78. * i / max(1, groups - 1);
            for (int side : new int[]{-1, 1}) {
                line(x - 2, side * 21, x + 1, side * 10, light, 1.5);
                line(x + 1, side * 10, x + 3, side * 9, GOLD, .86);
                if (live) {
                    double a = time * .65 + i * .37, q = a - floor(a);
                    line(x + 2, side * 8 * (1 - q), x + 2, side * 11 * (1 - q), WHITE, .62);
                }
            }
        }
        line(-43, 0, 46, 0, light, .95);
        ellipse(43, 0, 4, 10, GOLD, 1);
        if (live) {
            glow(43, 0, 12, light, 165);
            for (int i = 0; i < 3; i++) {
                double t = time * .5 + i / 3.;
                star(-40 + 82 * (t - floor(t)), 0, light, 1.6);
            }
        }
    }

    private void orbit() {
        Color second = new Color(0xffad86);
        for (int track = -1; track <= 1; track++) {
            Path2D path = new Path2D.Double();
            for (int i = 0; i <= 128; i++) {
                double t = TAU * i / 128;
                double x = (44 + track * 2) * sin(t), y = (19 + track * 2) * sin(2 * t);
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            draw(path, track == 0 ? light : alpha(STEEL, 178), track == 0 ? 1.4 : .6);
        }
        for (int side : new int[]{-1, 1}) {
            ellipse(side * 41, 0, 8, 23, alpha(GOLD, 120), .65);
            if (!live) continue;
            Color c = side < 0 ? light : second;
            double a = time * 2.1 * side + (side < 0 ? PI : 0);
            for (int i = 0; i < 18; i++) {
                double t = a - .025 * i * side;
                line(44 * sin(t), 19 * sin(t * 2), 44 * sin(t - .025 * side), 19 * sin(t * 2 - .05 * side),
                    alpha(c, 252 - i * 14), 1.8);
            }
            star(44 * sin(a), 19 * sin(2 * a), c, 2.3);
        }
        if (live) glow(0, 0, 18, WHITE, (int)(220 * pow(cos(time * 2.1), 12)));
    }

    private void resonance() {
        for (int i = 0; i < 9; i++) {
            int x = (i % 3 - 1) * 25, y = (i / 3 - 1) * 20;
            double level = min(1., max(0., (double)data.values[FIELD + i] / VeilField.MAX));
            g.setColor(alpha(light, 15 + (int)(level * 72)));
            g.fillRect(x - 11, y - 8, 22, 16);
            g.setColor(i == 4 ? GOLD : STEEL);
            g.setStroke(new BasicStroke(i == 4 ? 1f : .5f));
            g.drawRect(x - 11, y - 8, 22, 16);
            g.setColor(light);
            g.fillRect(x - 10, y + 5, (int)round(20 * level), 2);
            g.setColor(WHITE);
            g.setFont(IndustryScreen.FONT.deriveFont(7.2f));
            String label = (int)floor(level * 100) + "%";
            g.drawString(label, (float)(x - g.getFont().getStringBounds(label, g.getFontRenderContext()).getWidth() / 2), y + 1.7f);
        }
        if (live) {
            double scan = sin(time * 1.6) * 29;
            line(-40, scan, 40, scan, alpha(light, 125), .55);
            star(-41, scan, light, 1.25);
        }
    }

    private void induction() {
        double level = (double)data.values[FIELD + 4] / VeilField.MAX;
        for (int side : new int[]{-1, 1}) {
            for (int j = 0; j < 3; j++) {
                ellipse(0, side * (19 + 4 * j), 28 - 4 * j, 5, j == 0 ? light : STEEL, 1.15);
            }
            line(side * 36, -23, side * 36, 23, STEEL, 1.6);
            line(side * 36, 23, side * 36, 23 - 46 * level, light, 2);
            line(side * 28, -18, side * 28, 18, alpha(GOLD, 120), .6);
        }
        glow(0, 0, 23, light, live ? 175 : 52);
        for (int i = 0; i < 6; i++) {
            double angle = TAU * i / 6 + time * .74;
            double x = cos(angle) * 13, y = sin(angle) * 5;
            Color c = y > 0 ? WHITE : alpha(light, 135);
            line(x, y, 0, -15, c, .82);
            line(x, y, 0, 15, c, .82);
            line(x, y, cos(angle + PI / 3) * 13, sin(angle + PI / 3) * 5, GOLD, .7);
        }
        if (live) star(0, 0, light, 2 + progress * 2);
    }

    private void generator() {
        double load = data.values[LOAD] / 100.;
        boolean firing = live;
        Color plasma = new Color(0xff7a3c);
        line(-46, -18, 46, -18, STEEL, .9);
        line(-46, 18, 46, 18, STEEL, .9);
        for (int i = 0; i < 6; i++) {
            int x = -30 + i * 12;
            ellipse(x, 0, 6, 19, alpha(GOLD, 90), 2.3);
            ellipse(x, 0, 6, 19, GOLD, .82);
            if (firing) glow(x, 0, 10 + load * 9, plasma, 126);
        }
        ellipse(-42, 0, 6, 13, light, 2);
        ellipse(43, 0, 5, 18, light, 1.5);
        line(-45, 0, 46, 0, firing ? plasma : STEEL, 1.4 + 5 * load);
        if (firing) {
            line(-45, 0, 46, 0, WHITE, .8 + 1.4 * load);
            for (int i = 0; i < 4; i++) {
                double phase = time * (.35 + load * .8) + i * .25;
                star(-42 + 84 * (phase - floor(phase)), 0, WHITE, 1.6);
            }
        }
        for (int i = 0; i < 30; i++) {
            double x = -44 + 3 * i;
            line(x, 26, x + 1, 26, i < data.values[RECOVERY] ? GOLD : STEEL, 1.4);
        }
    }
}
