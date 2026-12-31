package com.erul.industry;

import codechicken.nei.ItemPanels;
import codechicken.nei.PanelWidget;
import codechicken.nei.api.API;
import codechicken.nei.guihook.GuiContainerManager;
import codechicken.nei.guihook.IContainerObjectHandler;
import com.glodblock.github.common.item.ItemFluidPacket;
import gregtech.api.util.GTUtility;
import codechicken.nei.api.INEIGuiHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.awt.Color;
import java.awt.Font;
import java.awt.Rectangle;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraftforge.fluids.FluidStack;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ChatAllowedCharacters;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;

@SideOnly(Side.CLIENT)
final class JingweiScreen extends IndustryScreen {
    private static final String[] TABS = {"patterns", "tools", "fluids", "shared", "liquids"};
    private final JingweiMenu menu;
    private NBTTagCompound state = new NBTTagCompound();
    private NBTTagList cells = new NBTTagList();
    private final Map<Rectangle, ItemStack> drawings = new LinkedHashMap<>();
    private int serial, swallowed = -1;
    private long lastToken, lastClick, queryEdit;
    private boolean typing;
    private String query = "";

    JingweiScreen(JingweiMenu menu) { super(menu, 0); this.menu = menu; }
    static void register() {
        GuiContainerManager.addObjectHandler(new IContainerObjectHandler() {
            @Override public ItemStack getStackUnderMouse(GuiContainer gui, int x, int y) {
                if (!(gui instanceof JingweiScreen)) return null;
                JingweiScreen screen = (JingweiScreen) gui;
                if (screen.typing) return null;
                ItemStack item = screen.drawnAt(x - screen.field_147003_i, y - screen.field_147009_r);
                if (item == null) return null; // Let NEI use the real player slots.
                if (item.func_77973_b() instanceof ItemFluidPacket) {
                    FluidStack fluid = ItemFluidPacket.getFluidStack(item);
                    ItemStack display = GTUtility.getFluidDisplayStack(fluid, false);
                    if (display != null) return display;
                }
                return item.func_77946_l();
            }
            @Override public boolean shouldShowTooltip(GuiContainer gui) {
                if (!(gui instanceof JingweiScreen)) return true;
                JingweiScreen screen = (JingweiScreen) gui;
                return screen.drawnAt(screen.mx, screen.my) == null;
            }
            @Override public boolean objectUnderMouse(GuiContainer gui, int x, int y) { return false; }
            @Override public void guiTick(GuiContainer gui) {}
            @Override public void refresh(GuiContainer gui) {}
            @Override public void load(GuiContainer gui) {}
        });
        API.registerNEIGuiHandler(new INEIGuiHandler() {
            @Override public boolean handleDragNDrop(GuiContainer gui, int x, int y, ItemStack stack, int button) {
                if (!(gui instanceof JingweiScreen) || button != 0 || stack == null
                        || stack != ItemPanels.itemPanel.draggedStack && stack != ItemPanels.bookmarkPanel.draggedStack)
                    return false;
                if (!((JingweiScreen) gui).drop(x, y, stack)) return false;
                stack.field_77994_a = 0; // Only the NEI panel's disposable drag sample.
                return true;
            }
        });
    }
    @Override void icon(ItemStack stack, int x, int y) {
        if (stack == null) return;
        super.icon(stack, x, y);
        drawings.put(new Rectangle(x, y, 16, 16), stack);
    }
    private ItemStack drawnAt(int x, int y) {
        if (n("Tab") != JingweiMenu.BOARD && x >= 12 && x < 192 && y >= 35 && y < 107) {
            x = 13 + (x - 12) / 18 * 18;
            y = 36 + (y - 35) / 18 * 18;
        }
        for (Map.Entry<Rectangle, ItemStack> entry : drawings.entrySet())
            if (entry.getKey().contains(x, y)) return entry.getValue();
        return null;
    }
    private boolean readOnly() { return n("Tab") > 0 && n("Tab") < 3 && n("Scope") == JingweiMenu.RECORDED; }
    private boolean drop(int x, int y, ItemStack stack) {
        int pos = cell(x, y);
        if (pos < 0 || n("Tab") == 0 || readOnly() || n("Tab") == JingweiMenu.BOARD && pos >= 20) return false;
        NBTTagCompound edit = gridCommand("marker", pos);
        edit.func_74782_a("Sample", stack.func_77955_b(new NBTTagCompound()));
        submit(edit);
        return true;
    }
    private boolean dropPanel(int x, int y, PanelWidget panel) {
        if (panel.draggedStack == null || !drop(x, y, panel.draggedStack)) return false;
        panel.draggedStack = null;
        return true;
    }
    @Override public void func_73876_c() {
        super.func_73876_c();
        JingweiMessage update;
        while ((update = JingweiMessage.views.poll()) != null) {
            if (update.window != menu.field_75152_c) continue;
            state = update.data;
            if (n("Tab") != 0) navigation = false;
            if (!typing && state.func_74763_f("Ack") >= queryEdit) query = value("Query");
            cells = state.func_150295_c("Grid", 10);
            serial++;
        }
    }
    @Override boolean crestVisible() { return false; }
    @Override int theme() { return 2; }
    private boolean navigation;
    private int categoryPage;
    @Override void snapshot() { key(serial); key(query); key(typing); key(navigation); key(categoryPage); }
    private void switchGroup(String group) {
        NBTTagCompound edit = command("group", 0);
        edit.func_74778_a("Key", group);
        submit(edit);
        navigation = false;
    }
    @Override boolean meterVisible() { return false; }
    private int n(String key) { return state.func_74762_e(key); }
    private boolean flag(String key) { return state.func_74767_n(key); }
    private String value(String key) { return state.func_74779_i(key); }
    private static String tr(String key) { return StatCollector.func_74838_a("erulindustry.jingwei." + key); }
    private NBTTagCompound command(String action, int val) {
        NBTTagCompound command = new NBTTagCompound();
        command.func_74778_a("Action", action);
        command.func_74768_a("Value", val);
        command.func_74768_a("Focus", n("Focus"));
        command.func_74768_a("Tab", n("Tab"));
        command.func_74768_a("Page", n("Page"));
        command.func_74768_a("Scope", n("Scope"));
        command.func_74772_a("Session", state.func_74763_f("Session"));
        command.func_74772_a("Layout", state.func_74763_f("Layout"));
        command.func_74772_a("Selection", state.func_74763_f("Selection"));
        return command;
    }
    private NBTTagCompound gridCommand(String action, int pos) {
        NBTTagCompound command = command(action, pos);
        NBTTagCompound shown = cells.func_150305_b(pos);
        command.func_74768_a("Slot", shown.func_74762_e("Slot"));
        command.func_74772_a("Revision", state.func_74763_f("Revision"));
        command.func_74772_a("Token", shown.func_74763_f("Token"));
        return command;
    }
    private void submit(NBTTagCompound edit) {
        if (!state.func_74764_b("Session")) return;
        long seq = menu.nextSequence();
        edit.func_74772_a("Seq", seq);
        if ("search".equals(edit.func_74779_i("Action"))) queryEdit = seq;
        JingweiMessage.edit(menu.field_75152_c, edit);
    }
    private void change(String action, int number) { submit(command(action, number)); }
    private int cell(int x, int y) {
        if (n("Tab") == JingweiMenu.BOARD) {
            x -= field_147003_i + 93;
            y -= field_147009_r + 34;
            if (x < 0 || x >= 180 || y < 0 || y >= 72 || x / 18 + n("Page") * 10 >= 256) return -1;
            return x / 18 + 10 * (y / 18);
        }
        x -= field_147003_i + 12;
        y -= field_147009_r + 35;
        if (navigation || x < 0 || x >= 180 || y < 0 || y >= 72) return -1;
        int pos = x / 18 + 10 * (y / 18);
        return pos < cells.func_74745_c() ? pos : -1;
    }
    @Override protected void func_73864_a(int x, int y, int button) {
        int pos = cell(x, y);
        mx = x - field_147003_i;
        my = y - field_147009_r;
        typing = false;
        swallowed = -1;
        ItemStack held = field_146297_k.field_71439_g.field_71071_by.func_70445_o();
        if (navigation) {
            if (button == 0) super.func_73864_a(x, y, button);
            swallowed = button;
            return;
        }
        if (pos >= 0 && button == 2) {
            swallowed = button;
            lastToken = 0;
            if (n("Tab") == 0 && cells.func_150305_b(pos).func_74764_b("Icon")) submit(gridCommand("board", pos));
            return;
        }
        if (n("Tab") == JingweiMenu.BOARD && pos >= 20) { swallowed = button; return; }
        if (button == 0 || button == 1) {
            if (pos >= 0) {
                swallowed = button;
                if (ItemPanels.itemPanel.draggedStack != null || ItemPanels.bookmarkPanel.draggedStack != null) {
                    if (button == 0 && !dropPanel(x, y, ItemPanels.itemPanel)) dropPanel(x, y, ItemPanels.bookmarkPanel);
                    return;
                }
                if (n("Tab") == 0) clickPattern(pos, button, held);
                else if (!readOnly() && (button == 1 || held != null)) {
                    NBTTagCompound edit = gridCommand("marker", pos);
                    edit.func_74757_a("Cursor", button == 0);
                    submit(edit);
                }
                return;
            }
            lastToken = 0;
            if (held == null && n("Tab") == 0) {
                if (button == 1 && n("Options") > 1 && over(196, 52, 52, 14)) {
                    swallowed = button;
                    change("next", -1);
                    return;
                }
                if (button == 1 && over(94, I - 21, 97, 14)) {
                    swallowed = button;
                    query = "";
                    change("search", 0);
                    return;
                }
            }
        }
        super.func_73864_a(x, y, button);
    }
    private void clickPattern(int pos, int button, ItemStack held) {
        NBTTagCompound shown = cells.func_150305_b(pos);
        if (held != null) {
            NBTTagCompound edit = gridCommand("place", pos);
            edit.func_74782_a("Expected", held.func_77955_b(new NBTTagCompound()));
            submit(edit);
            lastToken = 0;
            return;
        }
        if (!shown.func_74764_b("Icon")) { lastToken = 0; return; }
        long token = shown.func_74763_f("Token"), now = System.nanoTime();
        boolean twice = token == lastToken && now - lastClick < 350000000L;
        String action = button == 1 ? "mark" : func_146272_n() ? "quickTake" : twice ? "pickup" : "select";
        lastToken = action.equals("select") ? token : 0;
        lastClick = now;
        submit(gridCommand(action, pos));
    }
    @Override protected void func_146286_b(int x, int y, int button) {
        // A click consumed by the virtual grid must not release a vanilla drag over the hotbar.
        if (button == swallowed) { swallowed = -1; return; }
        if (button == 0 && cell(x, y) >= 0 && (dropPanel(x, y, ItemPanels.itemPanel)
                || dropPanel(x, y, ItemPanels.bookmarkPanel))) return;
        super.func_146286_b(x, y, button);
    }
    @Override protected void func_73869_a(char c, int code) {
        if (n("Tab") == JingweiMenu.BOARD && code == Keyboard.KEY_ESCAPE) { change("closeBoard", 0); return; }
        if (navigation && code == Keyboard.KEY_ESCAPE) { navigation = false; return; }
        if (!typing) { super.func_73869_a(c, code); return; }
        if (code == Keyboard.KEY_ESCAPE) { typing = false; return; }
        if (code == Keyboard.KEY_BACK && !query.isEmpty()) query = query.substring(0, query.length() - 1);
        else if (code == Keyboard.KEY_RETURN || code == Keyboard.KEY_NUMPADENTER) typing = false;
        else if (ChatAllowedCharacters.func_71566_a(c) && query.length() < 48) query += c;
        else return;
        NBTTagCompound edit = command("search", 0);
        edit.func_74778_a("Text", query);
        submit(edit);
    }
    private void control(int x, int y, int w, String label, String action, int val) {
        btn(x, y, w, 14, label, () -> change(action, val));
    }
    private static String stage(String name) {
        if (name.isEmpty()) return tr("all");
        if (name.equals("@offline")) return tr("disconnected");
        if (name.startsWith("@")) return tr(name.substring(1));
        return StatCollector.func_74838_a(name);
    }
    private String help(int tab) {
        if (tab == 0) return tr("select_tip") + "\n" + tr("move_tip");
        if (tab >= 3) return tr("supply_help");
        return tr(readOnly() ? "auto_help" : n("Scope") == JingweiMenu.COMMON ? "common_help" : "ghost_help");
    }
    private String fit(String label, int width, boolean tail) {
        Font font = FONT.deriveFont(Font.BOLD, 8.6f);
        if (font.getStringBounds(label, g.getFontRenderContext()).getWidth() <= width) return label;
        int low = 0, high = label.codePointCount(0, label.length());
        while (low + 1 < high) {
            int n = (high + low) >>> 1;
            String part = tail ? "…" + label.substring(label.offsetByCodePoints(label.length(), -n))
                : label.substring(0, label.offsetByCodePoints(0, n)) + "…";
            if (font.getStringBounds(part, g.getFontRenderContext()).getWidth() <= width) low = n;
            else high = n;
        }
        return tail ? "…" + label.substring(label.offsetByCodePoints(label.length(), -low))
            : label.substring(0, label.offsetByCodePoints(0, low)) + "…";
    }
    private void line(String value, int x, int y, int width, Color color) {
        String shown = fit(value, width, false);
        text(shown, x, y, width, color);
        if (!value.equals(shown)) tooltip(value, x, y - 5, width, 10);
    }
    @Override void content() {
        drawings.clear();
        if (n("Tab") == JingweiMenu.BOARD) { board(); return; }
        Sigil.brand(g, 22, 15, mode, ink, tint);
        String title = flag("Mirror") ? tr("mirror") : tr("title");
        if (n("Tab") == 0 && !navigation && state.func_74764_b("Group")) {
            label(stage(value("Group")) + "  " + n("Filtered"), 39, 10, 106, 10, ink, 0);
            tooltip(title, 11, 5, 136, 22);
        } else label(title, 39, 10, 108, 10, ink, 0);
        label((flag("Active") ? "ME  " : tr("offline") + "  ") + n("Size") + " / " + n("Capacity"),
            39, 23, 107, 8, flag("Active") ? gold : red, 0);
        for (int i = 0; i < TABS.length; i++) {
            final int tab = i;
            tooltip(tr(i == 0 ? "select_tip" : i <= 2 ? "ghost_help" : "supply_help"), 148 + 32 * i, 7, 30, 19);
            button(148 + 32 * i, 7, 30, 19, tr(TABS[i]), () -> change("tab", tab), n("Tab") == i);
        }
        fill(edge, 11, 30, 294, 1);
        int tab = n("Tab");
        if (tab == 0 && navigation) { categoryNavigation(); return; }
        for (int i = 0; i < PAGE_COUNT; i++) {
            int x = 12 + 18 * (i % 10), y = 35 + 18 * (i / 10);
            NBTTagCompound cell = i < cells.func_74745_c() ? cells.func_150305_b(i) : null;
            boolean active = tab == 0 && cell != null && cell.func_74764_b("Icon") && cell.func_74762_e("Slot") == n("Focus");
            boolean marked = cell != null && cell.func_74767_n("Marked");
            Color background = marked ? mix(face, tint, .35f) : active ? mix(face, gold, .18f) : face;
            card(x, y, 17, 17, cell == null ? paper : background, active || marked ? gold : edge);
            if (active) fill(gold, x + 4, y + 16, 9, 1);
            if (cell == null) continue;
            if (cell.func_74764_b("Icon")) icon(ItemStack.func_77949_a(cell.func_74775_l("Icon")), x + 1, y + 1);
            if (cell.func_74767_n("Unresolved")) fill(gold, x + 14, y, 3, 3);
            if (cell.func_74767_n("Busy")) fill(new Color(0x50d6c7), x, y, 3, 3);
            if (cell.func_74767_n("Stopped")) fill(red, x, y, 3, 3);
        }
        tooltip(help(tab), 12, 35, 180, 72);
        int row = I - 21;
        control(12, row, 17, "‹", "page", n("Page") - 1);
        label((n("Page") + 1) + " / " + n("Pages"), 31, row + 7, 41, 8, ink, 1);
        control(74, row, 17, "›", "page", n("Page") + 1);
        if (tab == 0) {
            String shown = query.isEmpty() && !typing ? tr("search") : query + (typing ? "▌" : "");
            button(94, row, 97, 14, fit(shown, 93, true),
                () -> typing = true, typing);
            tooltip(tr("search_tip") + (query.isEmpty() ? "" : "\n" + query), 94, row, 97, 14);
        } else {
            label(tr(readOnly() ? "read_only" : tab < 3 ? "ghost_hint" : "supply_hint"), 94, row + 7, 97, 8, gold, 1);
            tooltip(help(tab), 94, row, 97, 14);
        }
        preview(row, tab);
        boolean selected = state.func_74764_b("Focus") && n("Focus") >= 0;
        if (tab == 0) patternControls(selected);
        else if (tab < 3) {
            scopeButton(35, JingweiMenu.PRIVATE, "single", "Tool", "ghost_help", selected);
            scopeButton(52, JingweiMenu.COMMON, "common", "Common", "common_help", true);
            scopeButton(69, JingweiMenu.RECORDED, "auto", "Auto", "auto_help", selected);
            label(tr(readOnly() ? "read_only" : "mark_tip"), 196, 94, 109, 8.6, gold, 1);
            tooltip(help(tab), 196, 86, 109, 17);
        } else {
            card(196, 35, 109, 65, face, edge);
            label(tr("continuous") + "  " + n("SupplySize"), 199, 46, 103, 9, gold, 1);
            label(tr("supply_hint"), 199, 65, 103, 8.6, ink, 1);
            label(tr("mark_tip"), 199, 84, 103, 8.6, soft, 1);
            tooltip(help(tab), 196, 35, 109, 65);
        }
        if (selected && (tab == 0 || tab < 3 && n("Scope") == JingweiMenu.PRIVATE)) {
            control(196, row, 52, tr("copy"), "copy", 0);
            button(251, row, 54, 14, tr("paste"), flag("Copied") ? () -> change("paste", 0) : null, false);
            tooltip(tr("copy_tip"), 196, row, 109, 14);
        } else {
            label(tr(tab == 0 ? "insert" : tab >= 3 ? "paid" : readOnly() ? "auto_hint" : "global_hint"),
                196, row + 7, 109, 8.5, ink, 1);
        }
        status(selected);
        int footer = H - 22;
        control(11, footer, 55, tr("import"), "import", 0);
        control(69, footer, 55, tr("take"), "take", 0);
        control(127, footer, 55, tr("refund"), "refund", 0);
        button(185, footer, 55, 14, tr(n("Capacity") >= 4096 ? "max_slots" : "expand_at"), null, false);
        tooltip(tr("expand_master"), 185, footer, 55, 14);
        tooltip(tr("batch_tip"), 69, footer, 113, 14);
        label(tr("orders") + " " + n("Pending"), 243, footer + 7, 62, 8.7, gold, 1);
    }
    private void board() {
        card(11, 6, 294, I - 11, face, edge);
        ItemStack product = ItemStack.func_77949_a(state.func_74775_l("Product"));
        if (product != null) icon(product, 20, 11);
        line("#" + (n("Focus") + 1) + "  " + (product == null ? "" : product.func_82833_r()), 41, 19, 119, ink);
        line(stage(value("Stage")), 163, 19, 90, gold);
        control(258, 11, 39, tr("back"), "closeBoard", 0);
        fill(edge, 19, 30, 278, 1);
        String[] rows = {"tools", "fluids", "encoded_item", "encoded_fluid"};
        for (int i=0; i<40; i++) {
            int x = 93 + i%10 * 18, y = 34 + i/10 * 18;
            boolean enabled = i%10 + n("Page")*10 < 256;
            if (i%10 == 0) label(tr(rows[i/10]), 17, y+8, 72, 8.6, i<20 ? ink : soft, 2);
            if (!enabled) continue;
            card(x, y, 17, 17, i<20 ? paper : mix(face,edge,.25f), i<20 ? edge : face);
            NBTTagCompound shown = cells.func_150305_b(i);
            if (shown.func_74764_b("Icon")) icon(ItemStack.func_77949_a(shown.func_74775_l("Icon")), x+1,y+1);
        }
        tooltip(tr("ghost_help"), 16,34,74,36);
        tooltip(tr("read_only"), 16,70,74,36);
        int row = I-21;
        control(19,row,17,"‹","page",n("Page")-1);
        label((n("Page")+1)+"/"+n("Pages"), 38,row+7,37,8,ink,1);
        control(76,row,17,"›","page",n("Page")+1);
        line(tr(value("Note").isEmpty() ? "board_help" : value("Note")), 100,row+7,192,
            value("Note").isEmpty() ? soft : red);
        status(true);
        label(tr("board_cost"), 14,H-16,288,8.5,soft,1);
    }

    private void scopeButton(int y, int scope, String title, String list, String help, boolean enabled) {
        button(196, y, 109, 14, tr(title) + "  " + n(list + "Size"),
            enabled ? () -> change("scope", scope) : null, n("Scope") == scope);
        tooltip(tr(help), 196, y, 109, 14);
    }
    private void patternControls(boolean selected) {
        int marked = n("Marked");
        String filter = stage(value("Group"));
        btn(196, 35, 52, 14, tr("categories") + "  ›", () -> {
            navigation = true;
            categoryPage = 0;
            NBTTagList groups = state.func_150295_c("Groups", 10);
            for (int i = 0; i < groups.func_74745_c(); i++) {
                if (value("GroupKey").equals(groups.func_150305_b(i).func_74779_i("Key"))) categoryPage = i / stride();
            }
        });
        control(251, 35, 54, marked > 0 ? tr("clear") + " " + marked : tr("select_all"), "markAll", 0);
        tooltip(filter + "  " + n("Filtered") + "\n" + tr("categories_tip") + "\n" + tr("connected") + n("Connected"),
            196, 35, 52, 14);
        if (!selected) {
            label(tr("connected") + n("Connected"), 196, 65, 109, 9, gold, 1);
            label(tr(n("Size") == 0 ? "insert" : "empty_page"), 196, 85, 109, 8.5, ink, 1);
            return;
        }
        String shown = stage(value("Stage"));
        String option = n("Options") > 1 ? stage(value("Map")) : shown;
        button(196, 52, 52, 14, fit(option, 48, false),
            n("Options") > 1 ? () -> change("next", 1) : null, false);
        tooltip(shown + (n("Options") > 1 ? "\n" + option + "\n" + tr("option_tip") : "\n" + tr("auto_stage")),
            196, 52, 52, 14);
        control(251, 52, 54, tr(flag("Paused") ? "resume" : "pause"), "pause", flag("Paused") ? 0 : 1);
        control(196, 69, 20, "−", "priority", -1);
        label(tr("priority") + " " + n("Priority"), 217, 76, 65, 8.4, ink, 1);
        control(284, 69, 21, "+", "priority", 1);
        control(196, 86, 20, "÷2", "scale", -1);
        control(218, 86, 64, flag("BatchOrder") ? tr("order_batch") : tr("fixed") + " ×" + n("Factor"),
            "batch", flag("BatchOrder") ? 0 : 1);
        tooltip(tr("dispatch_tip"), 196, 86, 109, 14);
        control(284, 86, 21, "×2", "scale", 1);
    }
    private int stride() { return 2 * Math.max(3, (I - 62) / 15); }
    private void categoryNavigation() {
        NBTTagList groups = state.func_150295_c("Groups", 10);
        int stride = stride();
        int last = Math.max(0, (groups.func_74745_c() - 1) / stride);
        categoryPage = Math.min(categoryPage, last);
        for (int i = 0; i < stride && categoryPage * stride + i < groups.func_74745_c(); i++) {
            NBTTagCompound entry = groups.func_150305_b(categoryPage * stride + i);
            String key = entry.func_74779_i("Key");
            String title = stage(entry.func_74779_i("Title"));
            int count = entry.func_74762_e("Count");
            int x = 12 + 148 * (i % 2), y = 35 + 15 * (i / 2);
            button(x, y, 145, 14, fit(title, 107, false) + "  " + count,
                () -> switchGroup(key), key.equals(value("GroupKey")));
            tooltip(title + "  " + count, x, y, 145, 14);
        }
        int y = I - 22;
        btn(12, y, 20, 15, "‹", categoryPage == 0 ? null : () -> categoryPage--);
        label(tr("categories") + "  " + (categoryPage + 1) + " / " + (last + 1), 36, y + 8, 113, 9, ink, 1);
        btn(151, y, 20, 15, "›", categoryPage == last ? null : () -> categoryPage++);
        btn(245, y, 60, 15, tr("back"), () -> navigation = false);
    }
    private String deficit() {
        ItemStack missing = ItemStack.func_77949_a(state.func_74775_l("Missing"));
        if (missing == null) return tr("supply");
        return tr("deficit") + " ×" + num(state.func_74763_f("Deficit")) + (flag("Liquid") ? " L" : "")
            + "  " + missing.func_82833_r();
    }
    private void preview(int row, int tab) {
        int room = row - 108;
        if (room < 14) return;
        boolean shortfall = tab == 0 && state.func_74764_b("Missing");
        String detail = tab == 0 ? shortfall ? deficit() : n("Marked") > 0 ? tr("batch_tip") : tr("move_tip") : help(tab);
        if (room >= 34) {
            int height = room >= 48 ? room - 16 : room - 3;
            if (tab == 1 || tab == 2) {
                strip(12, height, "Tool", "single");
                strip(110, height, "Common", "common");
                strip(208, height, "Auto", "auto");
            } else {
                strip(12, height, "Bill", "bill");
                strip(110, height, "Virtual", "virtual");
                strip(208, height, "Supply", "continuous");
            }
            if (room < 48) return;
        }
        line(detail, 13, row - 8, 291, shortfall ? red : gold);
    }
    private static String shortAmount(long qty) {
        if (qty < 10000) return Long.toString(qty);
        int unit = 0;
        while (qty >= 1000) { qty /= 1000; unit++; }
        return qty + " kMGTPE".substring(unit, unit + 1);
    }
    private void strip(int x, int height, String name, String title) {
        NBTTagList entries = state.func_150295_c(name, 10);
        int size = n(name + "Size");
        if ("Virtual".equals(name)) {
            entries = new NBTTagList();
            String[] kinds = {"Tool", "Auto", "Common"};
            for (String kind : kinds) size += n(kind + "Size");
            for (int i = 0; i < 4; i++) for (String kind : kinds) {
                NBTTagList list = state.func_150295_c(kind, 10);
                if (entries.func_74745_c() < 4 && i < list.func_74745_c()) entries.func_74742_a(list.func_150305_b(i));
            }
        }
        card(x, 109, 96, height, face, edge);
        String heading = tr(title);
        label(heading, x + 4, 116, 68, 8.3, gold, 0);
        label(Integer.toString(size), x + 73, 116, 18, 8, soft, 2);
        int y = 122 + Math.max(0, (height - 35) / 3);
        if (size == 0) label(tr("none"), x + 4, y + 8, 87, 8.3, soft, 0);
        StringBuilder amounts = new StringBuilder(heading);
        for (int i = 0; i < entries.func_74745_c(); i++) {
            NBTTagCompound entry = entries.func_150305_b(i);
            ItemStack stack = ItemStack.func_77949_a(entry.func_74775_l("Icon"));
            if (stack == null) continue;
            int col = x + 4 + i * 22;
            icon(stack, col, y);
            amounts.append((char) 10).append(stack.func_82833_r());
            long qty = entry.func_74763_f("Qty");
            if (qty > 0) {
                String text = num(qty) + (entry.func_74767_n("Fluid") ? " L" : "");
                amounts.append(" ×").append(text);
                if (height >= 40) label(shortAmount(qty), col - 1, y + 20, 21, 7.8, ink, 1);
            }
        }
        tooltip(amounts.toString(), x, 109, 96, 12);
    }
    private void status(boolean selected) {
        card(182, I - 1, 123, 76, face, edge);
        if (!selected) {
            text(tr(n("Size") == 0 ? "empty" : "empty_page"), 186, I + 17, 114, gold);
            text(tr("insert"), 186, I + 34, 114, ink);
            if (!value("Note").isEmpty()) line(tr(value("Note")), 186, I + 52, 114, red);
            return;
        }
        ItemStack product = ItemStack.func_77949_a(state.func_74775_l("Product"));
        if (product != null) {
            icon(product, 185, I + 2);
            line("#" + (n("Focus") + 1) + "  " + product.func_82833_r(), 204, I + 6, 97, ink);
        }
        String status = value("Note").isEmpty() ? value("Status") : value("Note");
        if (flag("Escrow") && value("Note").isEmpty()) status = "returning";
        String label = tr(status) + (status.equals("ready") ? " ×" + num(n("Available")) : "");
        if (status.equals("supply") && state.func_74764_b("Missing")) label = deficit();
        if (!value("MissingTools").isEmpty() && value("Note").isEmpty())
            label = tr("missing_tools") + " " + value("MissingTools");
        line(label, 204, I + 17, 97, status.equals("ready") || status.equals("expanded") ? gold : red);
        if (n("Tab") == JingweiMenu.BOARD) {
            line(tr("single") + "  " + n("ToolSize"), 186, I + 34, 114, ink);
            line(tr("auto") + "  " + n("AutoSize"), 186, I + 49, 114, ink);
            line(tr("read_only"), 186, I + 64, 114, soft);
            return;
        }
        if (n("Options") == 0) {
            text(tr("held") + " " + n("Items") + " + " + n("Fluids"), 186, I + 34, 115, soft);
            text(tr(readOnly() ? "auto_hint" : n("Tab") < 3 ? "ghost_hint" : "supply_hint"), 186, I + 51, 115, ink);
            if (flag("Manual")) {
                control(186, I + 56, 114, tr("reset_route"), "auto", 0);
                tooltip(tr("reset_help"), 186, I + 56, 114, 14);
            } else line(tr(n("Tab") == 0 ? "quick_tip" : readOnly() ? "read_only" : "mark_tip"), 186, I + 65, 115, ink);
            return;
        }
        String map = StatCollector.func_74838_a(value("Map"));
        String requirement = n("EU") + " EU/t   " + n("Ticks") + " t   ×" + n("Copies");
        line(map, 186, I + 30, 115, gold);
        line(requirement, 186, I + 43, 115, soft);
        tooltip(map + "\n" + requirement + "\n" + tr("held") + " " + n("Items") + " + " + n("Fluids"),
            185, I + 24, 117, 26);
        control(185, I + 56, 15, "‹", "next", -1);
        label((n("Choice") + 1) + "/" + n("Options"), 201, I + 63, 30, 8.3, ink, 1);
        control(232, I + 56, 15, "›", "next", 1);
        boolean reset = flag("Manual") && flag("Bound");
        button(249, I + 56, 53, 14, tr(reset ? "reset_route" : flag("Bound") ? "pin" : "bind"), () -> {
            if (reset) { change("auto", 0); return; }
            NBTTagCompound command = command("bind", 0);
            command.func_74778_a("Key", value("Key"));
            submit(command);
        }, flag("Bound"));
        tooltip(tr(reset ? "reset_help" : "pin_help"), 249, I + 56, 53, 14);
    }
    private static final int PAGE_COUNT = JingweiMenu.PAGE;
}
