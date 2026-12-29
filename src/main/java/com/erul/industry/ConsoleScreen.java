package com.erul.industry;

import static com.erul.industry.ConsoleReadout.*;
import static com.erul.industry.IndustryConsole.*;
import static org.lwjgl.opengl.GL11.*;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.GTValues;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

/** Native inventory and controller slots stay fixed while the operator pages through telemetry. */
@SideOnly(Side.CLIENT)
final class ConsoleScreen extends IndustryScreen {
    private static final PanelTexture INSTRUMENT = new PanelTexture();
    private static final int GRAPH_X = 187, GRAPH_Y = 36, GRAPH_WIDTH = 116;
    private static final int[] ASSIMILATION = {20, 21};
    private static final int[] BEAM_ENERGIES = {1, 2, 3, 4};
    private final IndustryConsole menu;
    private final ConsoleReadout data;
    private final int id;
    private final String name, code;
    private final Color accent;
    private int scale, sheet;

    ConsoleScreen(IndustryConsole console) {
        super(console, console.inventoryStart);
        menu = console;
        id = console.id;
        data = console.display;
        accent = ConsoleInstrument.accent(id);
        switch (id) {
            case DISH: name = "void_collector"; code = "VOID  /  CAPTURE"; break;
            case REACTOR: name = "void_reactor"; code = "VOID  /  REACTION"; break;
            case SIPHON: name = "yazi_siphon"; code = "YAZI  /  SIPHON"; break;
            case MOBIUS: name = "mobius_accelerator"; code = "BEAM  /  MOBIUS"; break;
            case RESONATOR: name = "veil_resonator"; code = "VEIL  /  RESONANCE"; break;
            case INDUCER: name = "void_inducer"; code = "VEIL  /  INDUCTION"; break;
            default: name = "magnet"; code = "WILDFIRE  /  MHD";
        }
    }

    private static String tr(String key, Object... args) {
        return StatCollector.func_74837_a("erul.console." + key, args);
    }

    @Override int theme() { return 2; }
    @Override boolean meterVisible() { return false; }
    @Override void palette() {
        paper = new Color(0x121721);
        face = new Color(0x1a2230);
        ink = new Color(0xf1f3f5);
        soft = new Color(0xb2bfce);
        gold = new Color(0xeac78a);
        tint = new Color(0xb19057);
        edge = new Color(0x414d60);
        red = new Color(0xff9581);
    }

    @Override void layout() {
        if (start != 0) slot(0, 190, I + 19);
        scale = Math.max(2, Math.min(4, new ScaledResolution(field_146297_k,
            field_146297_k.field_71443_c, field_146297_k.field_71440_d).func_78325_e()));
        INSTRUMENT.invalidate();
    }

    @Override void snapshot() {
        key(checked());
        key(sheet);
        for (int n : data.values) key(n);
        for (String s : data.text) key(s);
        if (start != 0) {
            key(circuit());
            for (int n : circuits()) key(find(n));
        }
    }

    private boolean checked() { return menu.checkedUntil > System.currentTimeMillis(); }

    private void change(int target) {
        sheet = 0;
        go(target);
    }

    private void heading() {
        Sigil.brand(g, 22, 15, 2, ink, gold);
        label("E-RUL  /  " + code, 40, 8, 126, 6.2, gold, 0);
        String title = StatCollector.func_74838_a("gt.blockmachines.erulindustry." + name + ".name");
        effectLabel(title, id == MAGNET ? IndustryInk.WILDFIRE : IndustryInk.VOID, 40, 20, 126, 11.5f);
        hint(title, 39, 12, 127, 15);
        boolean formed = data.has(FORMED);
        if (formed) label(tr("formed"), 201, 16, 41, 8.2, gold, 1);
        else effectLabel(tr("incomplete"), IndustryInk.FAULT, 203, 16, 39, 8);
        btn(245, 7, 60, 17, tr(checked() ? "checked" : "check"), () -> {
            change(1);
            send(CHECK);
        });
        hint(tr("check.tip"), 245, 7, 60, 17);
        fill(edge, 11, 29, 294, 1);
        fill(tint, 11, 29, 29, 1);
    }

    private void hint(String message, int x, int y, int w, int h) {
        if (message.isEmpty()) return;
        List<?> lines = field_146289_q.func_78271_c(message, Math.min(224, (field_146294_l - 40) / 2));
        StringBuilder wrapped = new StringBuilder();
        for (Object line : lines) {
            if (wrapped.length() != 0) wrapped.append('\n');
            wrapped.append(line);
        }
        tooltip(wrapped.toString(), x, y, w, h);
    }

    /** Keep small windows readable. The tooltip retains the full GT diagnostic. */
    private void reading(String text, int x, int y, int width, double size, Color color) {
        String shown = text;
        java.awt.Font font = FONT.deriveFont(java.awt.Font.BOLD, 8f);
        if (font.getStringBounds(text, g.getFontRenderContext()).getWidth() > width) {
            int end = text.length();
            while (end > 0 && font.getStringBounds(text, 0, end, g.getFontRenderContext()).getWidth() > width - 9) end--;
            shown = text.substring(0, end) + "…";
            hint(text, x, y - 6, width, 12);
        }
        label(shown, x, y, width, size, color, 0);
    }

    private String status() {
        if (data.text[STATUS].isEmpty()) return tr("sync");
        if (!data.has(FORMED)) return tr("incomplete");
        if (!data.has(ENABLED)) return tr("off");
        return data.text[STATUS];
    }

    private Color light() {
        if (!data.has(FORMED) || !data.text[ALERT].isEmpty()) return red;
        if (!data.has(ENABLED)) return soft;
        return data.has(MOVING) ? accent : gold;
    }

    private void statusBar(int width, int pages) {
        g.setColor(light());
        g.fill(new Ellipse2D.Float(17, 41, 4, 4));
        reading(status(), 25, 43, width - (pages > 1 ? 61 : 21), 10, ink);
        if (pages > 1) {
            int x = 11 + width - 43;
            btn(x, 36, 40, 14, (sheet + 1) + " / " + pages + "  ›", () -> sheet = (sheet + 1) % pages);
            hint(tr("more"), x, 36, 40, 14);
        }
        fill(edge, 17, 52, width - 12, 1);
    }

    private void lines(List<String> list, int alarmCount, int width, int bottom) {
        int top = 54;
        if (!data.text[ALERT].isEmpty()) {
            // Leave the countdown at the end of a collapse warning visible on a short panel.
            label(data.text[ALERT], 18, top + 6, width - 14, 8.6, red, 0);
            hint(data.text[ALERT], 18, top, width - 14, 12);
            top += 12;
        }
        int capacity = Math.max(1, (bottom - top) / 12);
        int pages = Math.max(1, (list.size() + capacity - 1) / capacity);
        if (sheet >= pages) sheet = 0;
        statusBar(width, pages);
        int first = sheet * capacity;
        int count = Math.min(capacity, list.size() - first);
        int step = Math.min(17, (bottom - top) / Math.max(1, count));
        for (int row = 0; row < count; row++) {
            int y = top + 1 + step / 2 + row * step;
            Color color = first + row < alarmCount ? red : row == 0 ? accent : ink;
            reading(list.get(first + row), 18, y, width - 14, row == 0 ? 9.4 : 8.6, color);
        }
    }

    private void overview() {
        card(11, 34, 169, I - 41, face, edge);
        card(185, 34, 120, I - 41, paper, edge);
        List<String> list = new ArrayList<>();
        if (!data.text[FIRST_ERROR].isEmpty()) list.add(data.text[FIRST_ERROR]);
        int alarms = list.size();
        for (int i = FIRST_LINE; i < FIRST_ERROR; i++) if (!data.text[i].isEmpty()) list.add(data.text[i]);
        if (list.isEmpty()) list.add(tr("wiring." + name));
        lines(list, alarms, 169, I - 27);
        int duration = data.values[DURATION];
        String elapsed = duration > 0 ? data.values[ELAPSED] + " / " + duration + " t" : tr("idle");
        label(elapsed, 18, I - 21, 87, 8.1, soft, 0);
        String ratio = String.format(Locale.ROOT, "%.1f%%", data.fraction() * 100);
        label(ratio, 106, I - 21, 66, 8.5, gold, 2);
        double fill = 31 * data.fraction();
        for (int i = 0; i < 31; i++) {
            fill(edge, 18 + i * 5, I - 14, 4, 3);
            if (fill > i) fill(accent, 18 + i * 5, I - 14, (int)Math.ceil(Math.min(1, fill - i) * 4), 3);
        }
        hint(tr("progress"), 16, I - 27, 160, 19);
        int[] v = data.values;
        String caption = id == MAGNET && data.has(FORMED) ? tr("hardware", v[CORE], v[COIL], v[RECOVERY]) : tr("sensor." + name);
        label(caption, 188, I - 16, 114, 8.2, accent, 1);
        hint(tr("wiring." + name), 186, 35, 118, I - 43);
    }

    private String energy() {
        int tier = data.values[TIER];
        String name = tier > 0 && tier < GTValues.VN.length ? GTValues.VN[tier] : "—";
        return data.values[ENERGY] + "  /  " + name;
    }

    private String operatingState() {
        if (!data.has(ENABLED)) return tr("off");
        return tr(data.has(FORMED) && data.has(ACTIVE) ? "active" : "standby");
    }

    private void diagnostics() {
        card(11, 34, 294, I - 41, face, edge);
        List<String> list = new ArrayList<>();
        for (int i = FIRST_ERROR; i < data.text.length; i++) if (!data.text[i].isEmpty()) list.add(data.text[i]);
        int alarms = list.size();
        int[] v = data.values;
        if (v[FAULT] != 0) list.add(tr("marker", v[FAULT + 1], v[FAULT + 2], v[FAULT + 3]));
        list.add(tr("wiring." + name));
        if (data.has(FORMED)) {
            list.add(operatingState());
            if (id != REACTOR && id != MAGNET) list.add(tr("supply") + "   " + energy());
            if (id == MOBIUS || id == INDUCER || id == MAGNET || id == REACTOR)
                list.add(tr("ports", v[ITEM_IN], v[ITEM_OUT], v[FLUID_IN], v[FLUID_OUT]));
            if (id == MOBIUS) list.add(tr("beam", v[PORT], v[BEAM_OUT]));
            if (id == MAGNET) list.add(tr("hardware", v[CORE], v[COIL], v[RECOVERY]));
        }
        IGregTechTileEntity base = menu.machine.getBaseMetaTileEntity();
        if (base != null) list.add(tr("position", base.getXCoord(), base.getYCoord(), base.getZCoord(),
            tr("face." + base.getFrontFacing().name().toLowerCase(Locale.ROOT))));
        lines(list, alarms, 294, I - 9);
    }

    private int[] circuits() {
        return id == MAGNET ? ASSIMILATION : BEAM_ENERGIES;
    }

    private int circuit() {
        ItemStack s = menu.func_75139_a(0).func_75211_c();
        if (s == null) return 0;
        return menu.func_75139_a(0).func_75214_a(s) ? s.func_77960_j() : -1;
    }

    private int find(int number) {
        for (int i = start; i < start + 36; i++) {
            ItemStack s = menu.func_75139_a(i).func_75211_c();
            if (s != null && s.func_77960_j() == number && menu.func_75139_a(0).func_75214_a(s)) return i;
        }
        return -1;
    }

    private void transfer(int number) {
        int index = number == 0 ? 0 : find(number);
        if (index >= 0) field_146297_k.field_71442_b.func_78753_a(menu.field_75152_c, index, 0, 1, field_146297_k.field_71439_g);
    }

    private void circuitPanel() {
        int number = circuit();
        label(tr("circuit"), 189, I + 7, 110, 8.8, gold, 0);
        card(189, I + 18, 18, 18, paper, tint);
        String setting;
        if (number < 0) setting = tr("other");
        else if (id == MAGNET) setting = tr("mode." + number);
        else if (number == 0) setting = tr("bus");
        else setting = num(ParticleRecipes.ENERGIES[number - 1]) + " keV";
        label(setting, 213, I + 26, 86, 9.1, accent, 0);
        label(tr(id == MAGNET ? "magnet.tip" : "mobius.tip"), 189, I + 45, 110, 8, soft, 0);
        if (number != 0) {
            btn(189, I + 54, 110, 15, tr("remove"), () -> transfer(0));
        } else {
            int[] options = circuits();
            int step = 112 / options.length;
            for (int i = 0; i < options.length; i++) {
                int n = options[i], x = 189 + step * i;
                boolean available = find(n) >= 0;
                String title = id == MAGNET ? n + "  " + tr("mode." + n) : String.valueOf(n);
                button(x, I + 54, step - 2, 15, title, available ? () -> transfer(n) : null, available);
                hint(tr(available ? "install" : "missing", n), x, I + 54, step - 2, 15);
            }
        }
    }

    private void localPanel() {
        int[] v = data.values;
        label(tr("connections"), 189, I + 8, 110, 8.8, gold, 0);
        fill(edge, 189, I + 16, 110, 1);
        if (!data.has(FORMED)) {
            label(operatingState(), 189, I + 30, 110, 8.8, gold, 1);
            label(tr("unverified"), 189, I + 53, 110, 8.6, soft, 1);
            return;
        }
        if (id == REACTOR) {
            pair(tr("void.in"), num(v[PORT]), 189, I + 26, 110, ink);
            pair(tr("fluid.in"), num(v[FLUID_IN]), 189, I + 43, 110, ink);
        } else {
            pair(tr("energy"), energy(), 189, I + 26, 110, ink);
            if (id == DISH) pair(tr("void.out"), num(v[PORT]), 189, I + 43, 110, ink);
            if (id == SIPHON) pair(tr("beam.out"), num(v[BEAM_OUT]), 189, I + 43, 110, ink);
            if (id == RESONATOR || id == INDUCER) {
                // A decaying field just below a recipe threshold must not round up to that threshold.
                double percent = (v[FIELD + 4] * 10000L / VeilField.MAX) / 100.0;
                String field = String.format(Locale.ROOT, "%.2f%%", percent);
                pair(tr("local"), field, 189, I + 43, 110, accent);
            }
        }
        String power = data.power() == 0 ? "—" : (data.power() > 0 ? "+" : "") + num(data.power()) + " EU/t";
        pair(tr("power"), power, 189, I + 60, 110, accent);
        hint(tr("power.tip"), 188, I + 52, 112, 16);
    }

    @Override void content() {
        g.setPaint(new GradientPaint(0, 1, new Color(0x242e3c), 0, 28, paper));
        g.fillRect(10, 4, 290, 24);
        heading();
        if (page == 0) overview(); else diagnostics();
        card(183, I - 1, 122, 74, face, edge);
        if (start != 0) circuitPanel(); else localPanel();
        boolean enabled = data.has(ENABLED);
        button(11, H - 22, 92, 16, tr(enabled ? "disable" : "enable"),
            data.text[STATUS].isEmpty() ? null : () -> send(enabled ? DISABLE : ENABLE), true);
        btn(110, H - 22, 94, 16, tr("native"), () -> send(GT_PANEL));
        hint(tr("native.tip"), 110, H - 22, 94, 16);
        btn(211, H - 22, 94, 16, tr(page == 0 ? "diagnostics" : "overview"), () -> change(1 - page));
    }

    @Override protected void func_146976_a(float partial, int x, int y) {
        super.func_146976_a(partial, x, y);
        if (page != 0) return;
        int height = I - 60;
        long frame = data.has(MOVING) ? System.nanoTime() / 75000000L : 0;
        String key = id + "/" + frame + "/" + java.util.Arrays.hashCode(data.values);
        glPushAttrib(GL_ENABLE_BIT | GL_CURRENT_BIT | GL_COLOR_BUFFER_BIT | GL_TEXTURE_BIT | GL_DEPTH_BUFFER_BIT);
        glPushMatrix();
        try {
            glTranslated(field_147003_i + GRAPH_X, field_147009_r + GRAPH_Y, 0);
            glDisable(GL_LIGHTING);
            glDisable(GL_DEPTH_TEST);
            glDisable(GL_ALPHA_TEST);
            glDisable(GL_CULL_FACE);
            glDepthMask(false);
            INSTRUMENT.update(key, GRAPH_WIDTH, height, scale,
                gg -> ConsoleInstrument.draw(gg, id, data, GRAPH_WIDTH, height, frame * .075));
            INSTRUMENT.bind();
            glColor4f(1, 1, 1, 1);
            glBegin(GL_QUADS);
            glTexCoord2f(0, 0); glVertex2i(0, 0);
            glTexCoord2f(1, 0); glVertex2i(GRAPH_WIDTH, 0);
            glTexCoord2f(1, 1); glVertex2i(GRAPH_WIDTH, height);
            glTexCoord2f(0, 1); glVertex2i(0, height);
            glEnd();
        } finally {
            glPopMatrix();
            glPopAttrib();
        }
    }
}
