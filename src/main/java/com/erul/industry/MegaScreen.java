package com.erul.industry;

import static com.erul.industry.MegaIndustry.*;
import static com.erul.industry.MegaMenu.*;

import com.erul.industry.MegaJob.State;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.GTValues;
import java.awt.Color;
import java.math.BigInteger;
import java.util.Locale;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

@SideOnly(Side.CLIENT)
final class MegaScreen extends IndustryScreen {
    private final MegaMenu menu;
    private final MegaIndustry machine;
    private final int[] data;
    private boolean editing, choosing;
    private int tablePage;
    private static final int PAGE_SIZE = 6;
    private String digits = "";

    MegaScreen(MegaMenu menu) {
        super(menu, 0);
        this.menu = menu;
        machine = menu.machine;
        data = menu.data;
    }

    @Override int theme() { return 2; }
    @Override boolean meterVisible() { return false; }
    @Override void palette() {
        super.palette();
        paper = new Color(0x101722);
        face = new Color(0x192332);
        ink = new Color(0xeaf2f7);
        soft = new Color(0xa2bacd);
        edge = new Color(0x485263);
    }
    @Override void snapshot() {
        for (int value : data) key(value);
        key(editing);
        key(choosing);
        key(tablePage);
        key(digits);
        key(menu.feedback > System.currentTimeMillis());
    }

    private boolean valid() {
        if (digits.isEmpty()) return false;
        long value = Long.parseLong(digits);
        return value > 0 && value <= data[CEILING];
    }
    private void submitNumber(String number, int action) {
        send(BEGIN);
        for (int i = 0; i < number.length(); i++) send(DIGIT + number.charAt(i) - '0');
        send(action);
    }
    private void applyLimit() {
        if (valid()) submitNumber(digits, APPLY);
        editing = false;
        digits = "";
    }
    @Override protected void func_73869_a(char ch, int key) {
        if (!editing && choosing && key == 1) { choosing = false; return; }
        if (!editing) { super.func_73869_a(ch, key); return; }
        if (key == 1) { editing = false; digits = ""; }
        else if (key == 28 || key == 156) applyLimit();
        else if (key == 14 && !digits.isEmpty()) digits = digits.substring(0, digits.length() - 1);
        else if (ch >= '0' && ch <= '9' && digits.length() < 10) digits += ch;
    }
    @Override protected void func_73864_a(int x, int y, int mouse) {
        if (editing) applyLimit();
        super.func_73864_a(x, y, mouse);
    }

    private static String shortEU(BigInteger amount) {
        if (amount.bitLength() < 27) return num(amount.longValue());
        return String.format(Locale.ROOT, "%.3e", amount.doubleValue());
    }
    private static String tr(String key) { return MegaIndustry.text(key); }
    private String supply() {
        int tier = data[HATCH] - 1;
        String connected = tier < 0 || tier >= GTValues.V.length ? "—" : GTValues.VN[tier] + " · " + num(GTValues.V[tier]) + " EU/t";
        return tr("grid") + "\n" + machine.minimumTier() + " " + tr("hatch") + "\n最高仓压 " + connected;
    }
    private static State state(int id) { return State.values()[Math.max(0, Math.min(State.values().length - 1, id))]; }

    @Override void content() {
        boolean formed = (data[FLAGS] & 1) != 0, enabled = (data[FLAGS] & 2) != 0;
        Sigil.brand(g, 22, 15, mode, ink, tint);
        label("E-RUL  /  " + machine.kind.key.toUpperCase(Locale.ROOT).replace('_', ' '), 40, 8, 125, 6.2, gold, 0);
        effectLabel(machine.title(), machine.kind == MegaLayout.Kind.MAGIC ? IndustryInk.ARCANA : IndustryInk.MEGA,
            40, 20, 120, 10);
        if (data[MODE] != 0) {
            boolean locked = data[MODE] < 0;
            if (!locked) btn(162, 7, 16, 17, "›", () -> send(CYCLE));
            String displayed = Integer.toString(data[QUOTE]);
            btn(locked ? 163 : 179, 7, locked ? 41 : 25, 17, locked ? "解锁" : "锁定",
                () -> submitNumber(displayed, locked ? RELEASE : LOCK));
            tooltip((locked ? "手投已锁定 " : "› 切换，确认锁定 ") + menu.message(CHOICE, TEXT), 162, 7, 42, 17);
        }
        if (machine.kind == MegaLayout.Kind.STAR || machine.kind == MegaLayout.Kind.MATTER) {
            card(175, 6, 18, 18, paper, edge);
            if (!menu.func_75139_a(36).func_75216_d()) tooltip(tr(machine.kind == MegaLayout.Kind.STAR ? "pcb" : "bio_slot"), 175, 6, 18, 18);
        }
        if (machine.kind == MegaLayout.Kind.MAGIC) {
            boolean allowed = (data[FLAGS] & 4) != 0, on = (data[FLAGS] & 8) != 0;
            button(168, 7, 36, 17, tr(!allowed ? "psi.locked" : on ? "psi.on" : "psi.off"),
                allowed || on ? () -> send(on ? PSI_OFF : PSI_ON) : null, allowed && on);
            tooltip(tr("psi.tip"), 168, 7, 36, 17);
        }
        label(tr(formed ? "formed" : "incomplete"), 206, 16, 37, 8, formed ? gold : red, 1);
        btn(245, 7, 60, 17, tr(menu.feedback > System.currentTimeMillis() ? "checked" : "inspect"), () -> send(CHECK));
        fill(edge, 11, 29, 294, 1);
        fill(tint, 11, 29, 36, 1);
        State status = state(data[STATUS]);
        State waiting = state(data[WAIT]);
        if (choosing) tables();
        else tasks(formed, status);
        settings();
        button(11, H - 22, 78, 16, tr(enabled ? "pause" : "start"), () -> send(enabled ? DISABLE : ENABLE), true);
        btn(94, H - 22, 80, 16, tr("view"), () -> send(TREE));
        boolean blocked = formed && enabled && waiting != State.IDLE;
        String info = blocked ? reason(waiting) : data[SPEED] + "×   ·   " + data[PERCENT] + "% EU";
        String detail = menu.message(DETAIL, TEXT);
        label(blocked && !detail.isEmpty() ? detail : info, 181, H - 14, 124, 8.3, blocked ? red : gold, 1);
        tooltip(blocked && !detail.isEmpty() ? info + "\n" + detail : info, 181, H - 22, 124, 16);
    }

    private void tables() {
        int last = Math.max(0, (machine.maps.length - 1) / PAGE_SIZE);
        tablePage = Math.max(0, Math.min(last, tablePage));
        btn(11, 33, 49, 16, tr("back"), () -> choosing = false);
        label(tr("directory"), 66, 41, 154, 8.5, ink, 0);
        btn(227, 33, 17, 16, "‹", tablePage > 0 ? () -> tablePage-- : null);
        label((tablePage + 1) + " / " + (last + 1), 246, 41, 40, 8.1, ink, 1);
        btn(288, 33, 17, 16, "›", tablePage < last ? () -> tablePage++ : null);
        int spacing = (I - 58) / 3;
        if (machine.maps.length == 0) label(tr("none"), 11, 73, 294, 9, soft, 1);
        for (int n = 0; n < PAGE_SIZE; n++) {
            int index = tablePage * PAGE_SIZE + n;
            if (index >= machine.maps.length) break;
            int x = 11 + (n % 2) * 149, y = 53 + (n / 2) * spacing;
            boolean open = menu.unlocked(index);
            String gate = "待研发";
            String title = machine.stage(index);
            button(x, y, 145, spacing - 3, open ? title : title + "  ·  " + gate,
                open ? () -> { send(SELECT + index); choosing = false; } : null, open && index == data[MegaMenu.STAGE]);
            tooltip(title + "\n" + (open ? tr("manual.tip") : tr("unlock") + title), x, y, 145, spacing - 3);
        }
    }

    private void tasks(boolean formed, State status) {
        boolean problem = status != State.RUNNING && status != State.IDLE;
        String stateText = status == State.NEED_ENERGY ? machine.minimumTier() + " " + reason(status) : reason(status);
        text(stateText, 12, 41, 99, problem ? red : ink);
        tooltip(stateText + "\n" + supply(), 11, 33, 100, 16);
        BigInteger drawn = menu.wide(DRAW);
        label(shortEU(drawn) + " EU/t", 114, 41, 68, 8.2, gold, 2);
        tooltip(drawn + " EU/t\n" + supply(), 114, 33, 68, 16);
        int last = Math.max(0, (data[COUNT] - 1) / VISIBLE);
        label(data[COUNT] + " / " + data[LANES], 185, 41, 39, 8.1, soft, 1);
        btn(227, 33, 17, 16, "‹", data[PAGE] > 0 ? () -> send(PREV) : null);
        label((data[PAGE] + 1) + " / " + (last + 1), 246, 41, 40, 8.1, ink, 1);
        btn(288, 33, 17, 16, "›", data[PAGE] < last ? () -> send(NEXT) : null);
        int spacing = (I - 58) / VISIBLE;
        for (int r = 0; r < VISIBLE; r++) {
            int i = ROWS + r * STRIDE;
            if (data[i + TABLE] != 0) row(i, 52 + r * spacing, spacing - 2);
        }
        if (data[ROWS] == 0) {
            card(11, 53, 294, I - 63, face, edge);
            label(tr(formed ? "empty" : "wiring"), 17, (I + 45) / 2 - 7, 282, 9, ink, 1);
            label(formed ? machine.feature() : stateText, 17, (I + 45) / 2 + 8, 282, 8.5, soft, 1);
        }
    }

    private void settings() {
        int index = data[MegaMenu.STAGE];
        label(tr("manual"), 183, I + 7, 40, 8.2, soft, 0);
        button(223, I - 1, 82, 16, choosing ? tr("back") : machine.stage(index) + "  ›", () -> {
            choosing = !choosing;
            tablePage = Math.max(0, index) / PAGE_SIZE;
        }, choosing);
        tooltip(tr("manual.tip"), 182, I - 1, 123, 16);
        label(tr("limit"), 183, I + 26, 43, 8.2, soft, 0);
        button(227, I + 18, 78, 16, editing ? digits + "_" : num(data[LIMIT]), () -> editing = true, editing);
        tooltip(tr("limit.tip") + " 1 – " + num(data[CEILING]), 182, I + 18, 123, 16);
        btn(183, I + 37, 57, 15, tr("max"), () -> send(MAX));
        label(editing && !valid() ? tr("range") : tr("power"), 242, I + 44, 63, 8, editing && !valid() ? red : gold, 1);
        int step = data[STEP];
        BigInteger cap = machine.cap(step);
        btn(183, I + 55, 17, 17, "−", step <= 0 ? null : () -> send(POWER + step - 1));
        label(step == UNLIMITED ? tr("unlimited") : shortEU(cap), 202, I + 63, 84, 8.5, ink, 1);
        btn(288, I + 55, 17, 17, "+", step >= UNLIMITED ? null : () -> send(POWER + step + 1));
        tooltip(supply() + "\n" + tr("power.help") + (step == UNLIMITED ? "" : "\n" + cap + " EU/t"), 182, I + 54, 123, 18);
    }

    private void row(int i, int y, int height) {
        int mid = y + height / 2;
        long elapsed = menu.number(i + DONE), duration = menu.number(i + TOTAL);
        State status = state(data[i + STATE]);
        boolean ok = status == State.RUNNING || status == State.COMPLETE;
        Color color = ok ? gold : red;
        card(11, y, 294, height, face, edge);
        String name = data[i + TABLE] < 0 ? menu.message(i + OLD, 8) : machine.stage(data[i + TABLE] - 1);
        int id = data[i + PRODUCT];
        String product = "";
        if (id > 0 && Item.func_150899_d(id) != null) {
            ItemStack sample = new ItemStack(Item.func_150899_d(id), 1, data[i + DAMAGE]);
            icon(sample, 14, mid - 8);
            product = sample.func_82833_r();
        } else if (id == Integer.MIN_VALUE) {
            product = "源质 " + menu.message(i + OLD, 8);
            label("◈", 14, mid, 16, 10, soft, 1);
        } else if (id < 0) {
            Fluid fluid = FluidRegistry.getFluid(-id - 1);
            if (fluid != null) product = fluid.getLocalizedName(new FluidStack(fluid, 1));
            label("L", 14, mid, 16, 10, soft, 1);
        }
        boolean tall = height >= 25;
        text(name, 33, mid - (tall ? 5 : 1), 68, ink);
        if (tall) label(product, 33, mid + 5, 68, 7, soft, 0);
        label("×" + num(data[i + PARALLEL]), 104, mid - 1, 63, 8, ink, 2);
        long flux = menu.number(i + FLUX);
        label(flux > 0 ? tr("left") + num((flux + 19) / 20) : elapsed + " / " + duration + " t",
            173, mid - 3, 63, 7.8, soft, 1);
        fill(edge, 173, mid + 4, 63, 2);
        fill(color, 173, mid + 4, (int) (63 * (elapsed / (double) Math.max(1L, duration))), 2);
        label(reason(status), 241, mid, 60, 8, color, 1);
        String detail = name + "  ×" + num(data[i + PARALLEL]) + "\n" + reason(status) + "  " + elapsed + " / " + duration + " t"
            + "\n" + product + "  " + num(menu.number(i + REMAINING)) + (id < 0 && id != Integer.MIN_VALUE ? " L" : "")
            + "\n" + (data[i + PAID] == 0 ? menu.wide(i + EU) + " EU/t" : tr("prepaid") + " " + menu.wide(i + EU) + " EU");
        if (menu.number(i + STARTUP) > 0) detail += "\n" + tr("ignition") + " " + num(menu.number(i + STARTUP)) + " EU";
        detail += "\n配方电压 " + MegaIndustry.recipeVoltage(data[i + REQUIRED]);
        if (data[i + ROUTE] == 1) {
            detail += "\n" + tr("return") + "\nDim " + data[i + DIM] + "   "
                + data[i + X] + ", " + data[i + Y] + ", " + data[i + Z];
        } else if (data[i + ROUTE] == 2) detail += "\n" + tr("unknown");
        if (data[i + PARTICLE] != 0) {
            detail += "\n" + tr("beam") + " #" + (data[i + PARTICLE] - 1);
            if (flux > 0) detail += "  " + num(data[i + RATE]) + "/s  ·  " + tr("left") + num((flux + 19) / 20);
        }
        tooltip(detail, 11, y, 294, height);
    }
}
