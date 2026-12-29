package com.erul.industry;

import com.gtnewhorizons.modularui.api.math.Pos2d;
import gregtech.api.recipe.BasicUIPropertiesBuilder;
import gregtech.api.recipe.NEIRecipePropertiesBuilder;
import gregtech.api.recipe.RecipeMapFrontend;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Two 4x4 grids and two separate fluid rows. GT's description area scrolls independently. */
final class MagicFrontend extends RecipeMapFrontend {
    MagicFrontend(BasicUIPropertiesBuilder ui, NEIRecipePropertiesBuilder nei) { super(ui, nei); }

    private static List<Pos2d> grid(int n, int x, int y) {
        List<Pos2d> positions = new ArrayList<>();
        // GT's window origin is (-5, -11). Keep all slots inside the 186 x 102 background.
        for (int i = 0; i < n; i++) positions.add(new Pos2d(x + 5 + i % 4 * 18, y + 11 + i / 4 * 18));
        return positions;
    }

    @Override public List<Pos2d> getItemInputPositions(int n) { return grid(n, 5, 5); }
    @Override public List<Pos2d> getItemOutputPositions(int n) { return grid(n, 109, 5); }
    @Override public List<Pos2d> getFluidInputPositions(int n) { return grid(n, 5, 79); }
    @Override public List<Pos2d> getFluidOutputPositions(int n) { return grid(n, 109, 79); }

    static List<String> conditions(MagicCost.Price price, int school) {
        List<String> lines = new ArrayList<>();
        lines.add("天枢按工艺研发 · 无需个人研究点");
        lines.add(new String[]{"源流仓常驻阿卡西记录免源质", "血契仓常驻已绑定阿蒙克宝珠免 LP",
            "灵泉仓常驻永恒池或阿斯加德蒲公英免 Mana", "灵泉仓常驻无限之蛋免祭坛能量"}[school]);
        if (price == null) {
            lines.add("缺少魔法结算数据");
            return lines;
        }
        if (price.tier > 0) lines.add("血契仓 · 绑定血球 ≥ " + price.tier + " 阶");
        for (Map.Entry<String, Integer> e : price.normal.entrySet()) {
            String key = e.getKey();
            String hatch = MagicCost.LP.equals(key) ? "血契仓"
                : MagicCost.MANA.equals(key) || MagicCost.ALTAR.equals(key) ? "灵泉仓" : "源流仓";
            String line = hatch + " · " + MagicCost.unit(key) + " ×" + e.getValue();
            if (line.length() <= 23) lines.add(line);
            else {
                lines.add(hatch + " · " + MagicCost.unit(key));
                lines.add("  ×" + e.getValue());
            }
        }
        if (price.normal.keySet().stream().anyMatch(k -> k.startsWith(MagicCost.ESSENCE))) {
            lines.add("源流仓正面贴源质罐或联网的");
            lines.add("神秘能源源质供应器 · 螺丝刀启用");
        }
        if (!price.replacement.isEmpty()) {
            lines.add("能耗 V · 开启替代后每次消耗");
            lines.add("无常驻时 · " + price.replacement.get(MagicCost.PSI) + " Ψ");
            lines.add("先免耗再折算 Ψ · 保留实物和媒介");
        }
        for (String note : price.notes) {
            for (int i = 0; i < note.length(); i += 18) lines.add(note.substring(i, Math.min(i + 18, note.length())));
        }
        return lines;
    }
}
