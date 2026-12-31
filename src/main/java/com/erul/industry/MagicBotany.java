package com.erul.industry;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipeBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;
import org.apache.logging.log4j.LogManager;
import vazkii.botania.api.BotaniaAPI;
import vazkii.botania.api.brew.IBrewContainer;
import vazkii.botania.api.recipe.RecipeBrew;
import vazkii.botania.api.recipe.RecipeElvenTrade;
import vazkii.botania.api.recipe.RecipeManaInfusion;
import vazkii.botania.api.recipe.RecipeMiniFlower;
import vazkii.botania.api.recipe.RecipePetals;
import vazkii.botania.api.recipe.RecipePureDaisy;
import vazkii.botania.api.recipe.RecipeRuneAltar;
import vazkii.botania.common.block.ModBlocks;
import vazkii.botania.common.item.ModItems;
import vazkii.botania.common.lib.LibBlockNames;

/** 读取最终生效的 BotaniaAPI，包含 BotanicHorizons 对原表的增删。 */
final class MagicBotany {
    private static RecipeMap<?> infusion, alchemy, conjuration, petals, runes, terra, elven, daisy, brew;

    static void register() {
        infusion = MagicWorks.stage(2, "botany_infusion", "魔力灌注");
        alchemy = MagicWorks.stage(2, "botany_alchemy", "魔力炼金");
        conjuration = MagicWorks.stage(2, "botany_conjuration", "魔力复制");
        petals = MagicWorks.stage(2, "botany_petals", "花药台");
        runes = MagicWorks.stage(2, "botany_runes", "符文祭坛");
        terra = MagicWorks.stage(2, "botany_terra", "泰拉凝聚");
        elven = MagicWorks.stage(2, "botany_elven", "精灵交易");
        daisy = MagicWorks.stage(2, "botany_daisy", "白雏菊净化");
        brew = MagicWorks.stage(2, "botany_brew", "植物酿造");
    }

    static void publish() {
        int pools = 0, flowers = 0, rituals = 0, trades = 0, purified = 0, bottles = 0;
        // miniFlowerRecipes 是该表的子集。单独再遍历会重复发布。
        for (RecipeManaInfusion r : BotaniaAPI.manaInfusionRecipes) {
            if (r == null || (r.getClass() != RecipeManaInfusion.class && r.getClass() != RecipeMiniFlower.class))
                continue;
            Batch batch = new Batch(r.getOutput());
            if (!batch.ingredient(r.getInput(), false, r.getClass() == RecipeManaInfusion.class)) continue;
            RecipeMap<?> map = infusion;
            if (r.isAlchemy()) {
                if (r.isConjuration() || !batch.catalyst(new ItemStack(ModBlocks.alchemyCatalyst))) continue;
                map = alchemy;
            } else if (r.isConjuration()) {
                if (!batch.catalyst(new ItemStack(ModBlocks.conjurationCatalyst))) continue;
                map = conjuration;
            }
            if (batch.publish(map, 20, r.getManaToConsume())) pools++;
        }
        for (RecipePetals r : BotaniaAPI.petalRecipes) {
            if (r == null || r.getClass() != RecipePetals.class) continue;
            Batch batch = new Batch(r.getOutput());
            // 种子在原方之外触发制作；花药台消耗一桶水，符文也在此消耗。
            batch.water = true;
            if (batch.ingredients(r.getInputs(), false) && batch.ingredient(new ItemStack(Items.field_151014_N), false)
                    && batch.publish(petals, 20, 0)) flowers++;
        }
        for (RecipeRuneAltar r : BotaniaAPI.runeAltarRecipes) {
            if (r == null || r.getClass() != RecipeRuneAltar.class) continue;
            Batch batch = new Batch(r.getOutput());
            if (batch.ingredients(r.getInputs(), true) && batch.ingredient(new ItemStack(ModBlocks.livingrock), false)
                    && batch.publish(runes, 100, r.getManaUsage())) rituals++;
        }
        boolean steel = terrasteel();
        for (RecipeElvenTrade r : BotaniaAPI.elvenTradeRecipes) {
            if (r == null || r.getClass() != RecipeElvenTrade.class) continue;
            Batch batch = new Batch(r.getOutput());
            // TileAlfPortal 在 ticksOpen=50 开门，61 接料，再等 4 刻。按每份独立开门收两池费用。
            batch.note = "每份单独开门，含双池启动及维持";
            if (batch.ingredients(r.getInputs(), false) && batch.publish(elven, 65, 2 * (75000 + 14 * 2))) trades++;
        }
        for (RecipePureDaisy r : BotaniaAPI.pureDaisyRecipes) {
            if (r != null && r.getClass() == RecipePureDaisy.class && purify(r)) purified++;
        }
        for (RecipeBrew r : BotaniaAPI.brewRecipes) {
            if (r == null || r.getClass() != RecipeBrew.class || r.getBrew() == null) continue;
            if (brew(r, new ItemStack(ModItems.vial, 1, 0))) bottles++;
            if (brew(r, new ItemStack(ModItems.vial, 1, 1))) bottles++;
            if (brew(r, new ItemStack(ModItems.incenseStick))) bottles++;
            if (brew(r, new ItemStack(ModItems.bloodPendant))) bottles++;
        }
        LogManager.getLogger(Industry.ID).info(
            "术式植物魔法已接入魔力池三类共 {}、花药台 {}、符文祭坛 {}、泰拉凝聚 {}、精灵交易 {}、白雏菊 {}、酿造 {} 条",
            new Object[]{pools, flowers, rituals, steel ? 1 : 0, trades, purified, bottles});
    }

    // TileTerraPlate 在本包直接判定三个材料及魔力，不走 BotaniaAPI 配方表。
    private static boolean terrasteel() {
        Batch batch = new Batch(new ItemStack(ModItems.manaResource, 1, 4));
        for (int meta = 0; meta < 3; meta++) {
            if (!batch.ingredient(new ItemStack(ModItems.manaResource, 1, meta), false)) return false;
        }
        return batch.publish(terra, 200, 500000);
    }

    private static boolean purify(RecipePureDaisy r) {
        if (r.getOutput() == null) return false;
        Batch batch = new Batch(new ItemStack(r.getOutput(), 1, r.getOutputMeta()));
        Object input = r.getInput();
        if (input == Blocks.field_150355_j || input == Blocks.field_150358_i) batch.water = true;
        else if (input instanceof Block) {
            if (!batch.ingredient(new ItemStack((Block) input), false)) return false;
        } else if (!(input instanceof String) || !batch.ingredient(input, false)) return false;
        ItemStack flower = BotaniaAPI.internalHandler.getSubTileAsStack(LibBlockNames.SUBTILE_PUREDAISY);
        return batch.catalyst(flower) && batch.publish(daisy, 1200, 0);
    }

    private static boolean brew(RecipeBrew r, ItemStack vessel) {
        if (!(vessel.func_77973_b() instanceof IBrewContainer)) return false;
        IBrewContainer container = (IBrewContainer) vessel.func_77973_b();
        ItemStack filled;
        int mana;
        try {
            filled = r.getOutput(vessel.func_77946_l());
            if (!concrete(filled)) return false; // 原容器拒绝的香、吊坠等组合
            mana = container.getManaCost(r.getBrew(), vessel.func_77946_l());
        } catch (RuntimeException | LinkageError ex) {
            LogManager.getLogger(Industry.ID).warn("术式跳过无法解析的植物酿造容器", ex);
            return false;
        }
        Batch batch = new Batch(filled);
        return batch.ingredient(vessel, false) && batch.ingredients(r.getInputs(), false)
            && batch.publish(brew, 100, mana);
    }

    private static boolean concrete(ItemStack item) {
        return item != null && item.func_77973_b() != null && item.field_77994_a > 0
            && item.func_77960_j() >= 0 && item.func_77960_j() != OreDictionary.WILDCARD_VALUE;
    }

    private static final class Batch {
        final List<Object> inputs = new ArrayList<>();
        final List<ItemStack> outputs = new ArrayList<>();
        boolean water;
        String note;

        Batch(ItemStack output) {
            if (concrete(output)) outputs.add(output.func_77946_l());
        }

        boolean ingredients(List<Object> list, boolean returnRunes) {
            if (list == null || list.isEmpty()) return false;
            for (Object input : list) if (!ingredient(input, returnRunes)) return false;
            return true;
        }

        boolean ingredient(Object input, boolean returnRunes) {
            return ingredient(input, returnRunes, false);
        }

        boolean ingredient(Object input, boolean returnRunes, boolean wildcard) {
            if (outputs.isEmpty()) return false;
            if (input instanceof String) {
                String key = (String) input;
                List<ItemStack> ores = OreDictionary.getOres(key, false);
                if (ores.isEmpty()) return false;
                // 返还物必须与所扣物完全一致。其它模组的同矿词物不能变成植物魔法符文。
                if (returnRunes) for (ItemStack ore : ores) {
                    if (ore != null && ore.func_77973_b() == ModItems.rune)
                        return concrete(ore) && ingredient(ore, true);
                }
                return add(key, ores, true);
            }
            if (!(input instanceof ItemStack)) return false;
            ItemStack stack = (ItemStack) input;
            // 只有普通魔力池会将直接物品输入的通配元数据替换成实际值。
            if (!concrete(stack) && !(wildcard && stack.func_77973_b() != null && stack.field_77994_a > 0
                    && stack.func_77960_j() == OreDictionary.WILDCARD_VALUE)) return false;
            // 原生各装置都按输入槽/投掷次数拆为单件，与模板上的堆叠数无关。
            stack = stack.func_77946_l();
            stack.field_77994_a = 1;
            if (returnRunes && stack.func_77973_b() == ModItems.rune) {
                outputs.add(stack.func_77946_l());
            }
            return add(stack, Collections.singletonList(stack), true);
        }

        boolean catalyst(ItemStack item) {
            if (!concrete(item)) return false;
            ItemStack copy = item.func_77946_l();
            copy.field_77994_a = 0;
            return add(copy, Collections.singletonList(copy), false);
        }

        // GT 并行预估分别统计每种输入。只允许完全相同的重复槽；避免不同矿词重复命中同一堆。
        private boolean add(Object value, List<ItemStack> options, boolean consume) {
            for (Object before : inputs) {
                if (before.equals(value)) continue;
                if (before instanceof ItemStack && value instanceof ItemStack) {
                    ItemStack a = (ItemStack) before, b = (ItemStack) value;
                    if (!overlap(a, b)) continue;
                    if (consume && a.field_77994_a > 0 && a.func_77969_a(b)
                            && ItemStack.func_77970_a(a, b)) continue;
                    return false;
                }
                List<ItemStack> prior = before instanceof String
                    ? OreDictionary.getOres((String) before, false) : Collections.singletonList((ItemStack) before);
                for (ItemStack left : prior) for (ItemStack right : options) if (overlap(left, right)) return false;
            }
            inputs.add(value);
            return true;
        }

        private static boolean overlap(ItemStack a, ItemStack b) {
            return a != null && b != null && a.func_77973_b() == b.func_77973_b()
                && (a.func_77960_j() == b.func_77960_j() || a.func_77960_j() == OreDictionary.WILDCARD_VALUE
                    || b.func_77960_j() == OreDictionary.WILDCARD_VALUE);
        }

        boolean publish(RecipeMap<?> map, int ticks, int mana) {
            if (mana < 0 || inputs.isEmpty() || inputs.size() > 16 || outputs.isEmpty() || outputs.size() > 16)
                return false;
            Object[] slots = inputs.toArray();
            for (int i = 0; i < slots.length; i++) {
                if (slots[i] instanceof String) slots[i] = new Object[]{slots[i], 1};
            }
            GTRecipeBuilder builder = GTValues.RA.stdBuilder().itemInputs(slots)
                .itemOutputs(outputs.toArray(new ItemStack[0])).nbtSensitive().duration(ticks).eut(TierEU.RECIPE_UHV);
            if (water) builder.fluidInputs(new FluidStack(FluidRegistry.WATER, 1000));
            return MagicWorks.add(map, builder, new MagicCost().mana(mana).note(note));
        }
    }
}
