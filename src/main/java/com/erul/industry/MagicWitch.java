package com.erul.industry;

import com.emoniph.witchery.Witchery;
import com.emoniph.witchery.brewing.WitcheryBrewRegistry;
import com.emoniph.witchery.brewing.action.BrewActionRitualRecipe;
import com.emoniph.witchery.crafting.DistilleryRecipes;
import com.emoniph.witchery.crafting.KettleRecipes;
import com.emoniph.witchery.crafting.SpinningRecipes;
import com.erul.industry.MagicThaumBatch.Table;
import gregtech.api.recipe.RecipeMap;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraftforge.oredict.OreDictionary;

/** MagicWorks 已在调用本类前检查 witchery。表的来源均为服务端注册表。 */
final class MagicWitch {
    private static RecipeMap<?> distillery, spinning, kettle, cauldron, oven;

    static void register() {
        distillery = MagicWorks.stage(3, "witch_distillery", "巫术蒸馏");
        spinning = MagicWorks.stage(3, "witch_spinning", "巫术纺纱");
        kettle = MagicWorks.stage(3, "witch_kettle", "巫术煮锅");
        cauldron = MagicWorks.stage(3, "witch_cauldron", "巫术大锅");
        oven = MagicWorks.stage(3, "witch_oven", "女巫烤炉");
    }

    static void publish() {
        Table stills = new Table(distillery), wheels = new Table(spinning), pots = new Table(kettle);
        for (DistilleryRecipes.DistilleryRecipe recipe : DistilleryRecipes.instance().recipes) {
            try {
                MagicThaumBatch row = new MagicThaumBatch();
                row.ticks = 800;
                row.cost.altar(480);
                // 原机两个原料槽逐槽扣一，空陶罐独立扣 jars，四个出口已含副产物。
                for (ItemStack input : recipe.inputs) {
                    if (input != null) row.consume(MagicThaumBatch.copy(input, 1));
                }
                if (recipe.jars < 0) throw new IllegalArgumentException("陶罐数量");
                if (recipe.jars > 0) row.consume(jars(recipe.jars));
                for (ItemStack out : recipe.getOutputs()) if (out != null) row.output(out);
                stills.queue(row);
            } catch (RuntimeException | LinkageError e) {
                stills.skip();
            }
        }
        stills.finish();

        for (SpinningRecipes.SpinningRecipe recipe : SpinningRecipes.instance().recipes) {
            try {
                MagicThaumBatch row = new MagicThaumBatch();
                row.ticks = 300;
                row.cost.altar(180);
                row.consume(recipe.fibre);
                for (ItemStack modifier : recipe.modifiers) if (modifier != null) row.consume(modifier);
                row.output(recipe.getResult());
                wheels.queue(row);
            } catch (RuntimeException | LinkageError e) {
                wheels.skip();
            }
        }
        wheels.finish();

        for (KettleRecipes.KettleRecipe recipe : KettleRecipes.instance().recipes) {
            try {
                // dimension=0 表示不限。使魔、限定世界和玩家加成不能无条件搬上机器。
                if (!recipe.isBrewableBy(null) || dimension(recipe) != 0) { pots.skip(); continue; }
                float power = recipe.getRequiredPower();
                if (!Float.isFinite(power) || power < 0 || power > Integer.MAX_VALUE || power != Math.ceil(power)) {
                    pots.skip();
                    continue;
                }
                MagicThaumBatch row = new MagicThaumBatch();
                row.cost.altar((int) power);
                row.water = 1000;
                for (ItemStack input : recipe.inputs) row.consume(input);
                ItemStack output = recipe.getOutput(null, true);
                row.consume(new ItemStack(Items.field_151069_bo, output.field_77994_a));
                row.output(output);
                pots.queue(row);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                pots.skip();
            }
        }
        pots.finish();
        rituals(new Table(cauldron));
        ovens(new Table(oven));
    }

    private static int dimension(KettleRecipes.KettleRecipe recipe) throws ReflectiveOperationException {
        Field field = KettleRecipes.KettleRecipe.class.getDeclaredField("dimension");
        field.setAccessible(true);
        return field.getInt(recipe);
    }

    private static ItemStack jars(int count) {
        return Witchery.Items.GENERIC.itemEmptyClayJar.createStack(count);
    }

    private static void rituals(Table table) {
        WitcheryBrewRegistry registry = WitcheryBrewRegistry.INSTANCE;
        // 仅静态出物的仪式。getExpandedRecipes() 已将触发物加入最后一格。
        for (BrewActionRitualRecipe action : registry.getRecipes()) {
            for (BrewActionRitualRecipe.Recipe recipe : action.getExpandedRecipes()) {
                try {
                    MagicThaumBatch row = new MagicThaumBatch();
                    row.water = 3000;
                    row.ticks = 400;
                    for (ItemStack in : recipe.ingredients) {
                        if (registry.getActionForItemStack(in) == null)
                            throw new IllegalArgumentException("缺少大锅媒介");
                        row.consume(in);
                        row.cost.altar(registry.getAltarPower(in));
                    }
                    row.output(recipe.result);
                    table.queue(row);
                } catch (RuntimeException | LinkageError e) {
                    table.skip();
                }
            }
        }
        table.finish();
    }

    private static void ovens(Table table) {
        // GTNH 的女巫烤炉由 WitcheryExtras 替换。没有此扩展时不加载它的类或伪造配方。
        try {
            Class<?> ovenRecipes = Class.forName("alkalus.main.core.crafting.OvenRecipes");
            List<?> rows = (List<?>) ovenRecipes.getMethod("getRecipeMap").invoke(null);
            for (Object recipe : rows) {
                try {
                    Class<?> type = recipe.getClass();
                    ItemStack input = (ItemStack) type.getField("inputs").get(recipe);
                    ItemStack fume = (ItemStack) type.getField("outputJar").get(recipe);
                    int jars = type.getField("jars").getInt(recipe);
                    int filled = type.getField("outputAmountJar").getInt(recipe);
                    if (jars == 0 && filled == 0) fume = null;
                    else if (jars != 1 || filled != 1 || fume == null) { table.skip(); continue; }
                    if (input != null) {
                        fire(table, input, fume, (ItemStack) type.getField("output").get(recipe));
                    } else {
                        String ore = (String) type.getField("validOreDictInput").get(recipe);
                        if (!"logWood".equals(ore) && !"meatRaw".equals(ore)) { table.skip(); continue; }
                        for (ItemStack stack : OreDictionary.getOres(ore)) {
                            if (stack == null) continue;
                            ItemStack concrete = MagicThaumBatch.copy(stack, 1);
                            if (concrete.func_77960_j() == OreDictionary.WILDCARD_VALUE) concrete.func_77964_b(0);
                            fire(table, concrete, fume, null);
                        }
                    }
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    table.skip();
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            table.skip();
        }
        table.finish();
    }

    private static void fire(Table table, ItemStack input, ItemStack fume, ItemStack fallback) {
        ItemStack result = FurnaceRecipes.func_77602_a().func_151395_a(input);
        if (result == null) result = fallback;
        if (result == null || input.func_77960_j() == OreDictionary.WILDCARD_VALUE || input.func_77942_o()) {
            table.skip();
            return;
        }
        // 原版树苗 3 号走普通恶臭分支，4/5 号在 generateByProduct 的 switch 中直接结束。
        if (input.func_77973_b() == Item.func_150898_a(Blocks.field_150345_g) && input.func_77960_j() > 3)
            fume = null;
        MagicThaumBatch row = new MagicThaumBatch();
        int runs = fume == null ? 1 : 10;
        row.consume(MagicThaumBatch.copy(input, runs));
        row.output(MagicThaumBatch.copy(result, Math.multiplyExact(runs, result.field_77994_a)));
        row.ticks = runs * 180;
        if (fume != null) {
            row.consume(jars(3));
            row.output(MagicThaumBatch.copy(fume, 3));
            row.cost.note("无滤斗收烟率 30%，每十炉固定三罐");
        }
        table.queue(row);
    }
}
