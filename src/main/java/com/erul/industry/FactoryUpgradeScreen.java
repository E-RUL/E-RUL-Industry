package com.erul.industry;

import com.erul.industry.FactoryUpgrades.Branch;
import com.erul.industry.FactoryUpgrades.Node;
import java.awt.BasicStroke;
import java.awt.Color;
import net.minecraft.item.ItemStack;

/** Live upgrade diagram. The client only sends the selected node ID, never the price or level. */
final class FactoryUpgradeScreen extends IndustryScreen {
    private final FactoryUpgradeMenu menu;
    private final FactoryUpgrades tree;

    FactoryUpgradeScreen(FactoryUpgradeMenu menu) {
        super(menu, 0);
        this.menu = menu;
        tree = menu.tree;
    }

    @Override int theme() { return 2; }
    @Override boolean meterVisible() { return false; }
    @Override boolean crestVisible() { return false; }
    @Override void palette() {
        paper = new Color(0x101922);
        face = new Color(0x1b2a37);
        edge = new Color(0x405568);
        ink = new Color(0xe8f3ff);
        soft = new Color(0xa5bfd0);
        gold = new Color(0xf3cb85);
        red = new Color(0xff927d);
        tint = new Color(0x63d8d1);
    }

    @Override void snapshot() {
        key(tree.packed());
        key(menu.kind.ordinal());
        key(menu.selected.id);
        for (int n : menu.stock) key(n);
    }

    @Override void content() {
        fill(paper, 5, 5, W - 10, I - 12);
        Sigil.brand(g, 20, 15, mode, ink, gold);
        label("亚空间工业   ·   升级树", 36, 15, 119, 11, ink, 0);
        label("并行 " + num(tree.parallel()) + "  ×  " + tree.lanes() + " 种配方", 156, 15, 147, 9, tint, 2);
        int step = (I - 42) / 4;
        for (int column = 0; column < 4; column++) {
            int x = 80 + column * 57;
            String material = column == 1 ? "多种耦合" : new Node(column).materialName(menu.kind);
            label(FactoryUpgrades.RANK[column + 1] + "  " + material,
                x, 30, 52, 8, gold, 1);
        }
        for (Branch branch : Branch.ALL) {
            int row = branch.ordinal();
            int y = 37 + row * step;
            int center = y + step / 2;
            label(branch.title, 12, center, 40, 8.5, ink, 0);
            label(FactoryUpgrades.RANK[tree.level(branch) - 1], 52, center, 18, 8, tint, 1);
            g.setStroke(new BasicStroke(.9f));
            g.setColor(edge);
            g.drawLine(70, center, 300, center);
            for (int column = 0; column < 4; column++) {
                Node node = new Node(4 * row + column);
                int x = 80 + column * 57;
                boolean done = tree.level(branch) >= node.rank;
                String needed = tree.requirement(node);
                boolean selected = menu.selected.id == node.id;
                Color color = done ? tint : needed == null ? gold : soft;
                if (row > 0) {
                    g.setColor(done ? tint : edge);
                    g.drawLine(x + 26, y - 2, x + 26, y + 2);
                }
                Color background = selected ? mix(face, color, .26f) : over(x, y, 52, step) ? mix(face, color, .13f) : face;
                card(x, y + 2, 52, step - 4, background, selected ? ink : done ? tint : edge);
                if (done) fill(tint, x + 1, y + 3, 2, step - 6);
                label(branch.effect(node.rank), x + 3, center, 46, 8, color, 1);
                action(x, y, 52, step, () -> send(node.id));
                String hint = done ? "已完成" : needed == null ? "可研究" : "先完成 " + needed;
                tooltip(node.name() + " · " + node.materialName(menu.kind) + " · " + hint, x, y, 52, step);
            }
        }
        drawMaterials();
    }

    private void drawMaterials() {
        Node selected = menu.selected;
        String needed = tree.requirement(selected);
        boolean paid = tree.level(selected.branch) >= selected.rank;
        card(181, I - 1, 123, 76, face, edge);
        for (int i = 0; i < menu.cost.length; i++) {
            ItemStack cost = menu.cost[i];
            int y = I + 1 + i * 18;
            boolean enough = menu.stock[i] >= cost.field_77994_a;
            icon(cost, 184, y);
            text(cost.func_82833_r(), 203, y + 8, 61, ink);
            label(menu.stock[i] + " / " + cost.field_77994_a, 264, y + 8, 37, 8, paid ? soft : enough ? tint : red, 2);
        }
        btn(11, H - 22, 56, 16, "返回主控", () -> send(FactoryUpgradeMenu.BACK));
        String caption = selected.name();
        if (!paid) caption += needed == null ? "  ·  背包散料及 AE 盘" : "  ·  先完成 " + needed;
        label(caption, 71, H - 14, 156, 8.4, ink, 1);
        label(paid ? "已完成" : "到天枢研发", 231, H - 14, 73, 9, paid ? tint : gold, 1);
    }
}
