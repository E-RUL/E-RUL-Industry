package com.erul.industry;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;
import org.apache.logging.log4j.LogManager;

/** 两个转换器共用，不引用神秘或巫术的类。所有原表栈只读。 */
final class MagicThaumBatch {
    private final List<ItemStack[]> inputs = new ArrayList<>();
    private final List<ItemStack> outputs = new ArrayList<>();
    final MagicCost cost = new MagicCost();
    int water;
    int ticks = 200;

    static ItemStack copy(ItemStack item, int count) {
        if (item == null || item.func_77973_b() == null || item.field_77994_a <= 0 || count <= 0)
            throw new IllegalArgumentException("缺少有效物料");
        ItemStack stack = item.func_77946_l();
        stack.field_77994_a = count;
        return stack;
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return a == b || a != null && b != null && a.func_77969_a(b) && ItemStack.func_77970_a(a, b);
    }

    void output(ItemStack source) {
        ItemStack out = copy(source, source.field_77994_a);
        if (out.func_77960_j() == OreDictionary.WILDCARD_VALUE) throw new IllegalArgumentException("动态产物");
        for (ItemStack current : outputs) {
            if (same(current, out)) {
                current.field_77994_a = Math.addExact(current.field_77994_a, out.field_77994_a);
                return;
            }
        }
        outputs.add(out);
    }

    void consume(ItemStack source) {
        input(source, false, false);
    }

    // 奥术台每格、注魔每座、坩埚每次触发均只扣一件，不按矿词样板的堆叠数扣。
    void slot(Object source, boolean returnContainer) {
        input(source, true, returnContainer);
    }

    private void input(Object source, boolean single, boolean returnContainer) {
        List<?> raw;
        if (source instanceof List<?>) raw = (List<?>) source;
        else if (source instanceof ItemStack[]) raw = Arrays.asList((ItemStack[]) source);
        else raw = Collections.singletonList(source);
        List<ItemStack> choices = new ArrayList<>();
        ItemStack residue = null;
        for (Object entry : raw) {
            if (!(entry instanceof ItemStack)) continue;
            ItemStack origin = (ItemStack) entry;
            if (origin.func_77973_b() == null || origin.field_77994_a <= 0) continue;
            ItemStack item = copy(origin, single ? 1 : origin.field_77994_a);
            // 只发布具体变种。通配工具不能匹配任意耐久再退回全新工具。
            if (item.func_77960_j() == OreDictionary.WILDCARD_VALUE) item.func_77964_b(0);
            ItemStack rest = returnContainer ? container(item) : null;
            if (choices.isEmpty()) residue = rest;
            else if (choices.get(0).field_77994_a != item.field_77994_a || !same(rest, residue)
                    || rest != null && rest.field_77994_a != residue.field_77994_a) continue;
            choices.add(item);
        }
        if (choices.isEmpty()) throw new IllegalArgumentException("无有效候选");
        if (residue != null) output(residue);
        if (choices.size() == 1) {
            ItemStack item = choices.get(0);
            for (ItemStack[] old : inputs) {
                if (old.length == 1 && same(old[0], item)) {
                    old[0].field_77994_a = Math.addExact(old[0].field_77994_a, item.field_77994_a);
                    return;
                }
            }
        }
        inputs.add(choices.toArray(new ItemStack[0]));
    }

    // 工程编译用的 minecraft-srg.jar 不含 Forge 对 Item 注入的重载。
    private static Method getContainer;
    private static ItemStack container(ItemStack item) {
        try {
            if (getContainer == null) getContainer = Item.class.getMethod("getContainerItem", ItemStack.class);
            ItemStack rest = (ItemStack) getContainer.invoke(item.func_77973_b(), copy(item, 1));
            if (rest == null || rest.field_77994_a <= 0) return null;
            if (rest.func_77984_f() && rest.func_77960_j() > rest.func_77958_k()) return null;
            if (rest.field_77994_a != 1) throw new IllegalArgumentException("不支持动态容器数量");
            return copy(rest, item.field_77994_a);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalArgumentException("无法核验容器", ex);
        }
    }

    boolean add(RecipeMap<?> map, int selector) {
        if (inputs.isEmpty() || inputs.size() + (selector == 0 ? 0 : 1) > 16
            || outputs.isEmpty() || outputs.size() > 16 || selector > 24) return false;
        List<Object> args = new ArrayList<>();
        boolean alternatives = false;
        for (ItemStack[] choices : inputs) {
            alternatives |= choices.length > 1;
            args.add(choices.length == 1 ? choices[0] : choices);
        }
        if (selector != 0) {
            ItemStack circuit = GTUtility.getIntegratedCircuit(selector).func_77946_l();
            circuit.field_77994_a = 0;
            args.add(circuit);
        }
        GTRecipeBuilder builder = GTValues.RA.stdBuilder();
        if (alternatives) builder.itemInputs(args.toArray());
        else builder.itemInputsUnified(args.toArray(new ItemStack[0]));
        builder.itemOutputs(outputs.toArray(new ItemStack[0])).duration(ticks).eut(TierEU.RECIPE_UHV).nbtSensitive();
        if (water != 0) builder.fluidInputs(new FluidStack(FluidRegistry.WATER, water));
        return MagicWorks.add(map, builder, cost, true);
    }

    /** 奥术形状、坩埚源质等都不参与 GT 的输入查找。重复输入的每一行都加选择电路。 */
    static final class Table {
        private final RecipeMap<?> map;
        private final Map<Map<GTUtility.ItemId, Integer>, List<MagicThaumBatch>> groups = new LinkedHashMap<>();
        private int added, skipped;
        Table(RecipeMap<?> map) { this.map = map; }

        void queue(MagicThaumBatch row) {
            Map<GTUtility.ItemId, Integer> amounts = new LinkedHashMap<>();
            for (ItemStack[] slot : row.inputs) {
                amounts.merge(GTUtility.ItemId.createNoCopy(slot[0]), slot[0].field_77994_a, Math::addExact);
            }
            groups.computeIfAbsent(amounts, k -> new ArrayList<>()).add(row);
        }

        void skip() { skipped++; }

        void emit(MagicThaumBatch row, int selector) {
            try {
                if (row.add(map, selector)) added++;
                else skip();
            } catch (RuntimeException | LinkageError e) {
                skip();
            }
        }

        void finish() {
            for (List<MagicThaumBatch> group : groups.values()) {
                for (int i = 0; i < group.size(); i++) emit(group.get(i), group.size() == 1 ? 0 : i + 1);
            }
            groups.clear();
            LogManager.getLogger("ERUL-Industry").info("术式 " + map.unlocalizedName + " 实装 " + added + "，跳过 " + skipped);
        }
    }
}
