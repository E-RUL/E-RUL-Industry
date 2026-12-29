package com.erul.industry;

import static gtnhintergalactic.recipe.IGRecipeMaps.MODULE_TIER;
import static gtnhintergalactic.recipe.IGRecipeMaps.SPACE_MINING_DATA;
import static gtnhintergalactic.recipe.IGRecipeMaps.spaceMiningRecipes;

import akka.japi.Pair;
import gregtech.api.enums.TierEU;
import gregtech.api.util.GTRecipe;
import gtnhintergalactic.item.ItemMiningDrones.DroneTiers;
import gtnhintergalactic.recipe.AsteroidData;
import gtnhintergalactic.recipe.SpaceMiningData;
import gtnhintergalactic.recipe.SpaceMiningRecipes;
import gtnhintergalactic.tile.multi.elevatormodules.TileEntityModuleMiner;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public final class StarMining {
    static final int NEAR = 90, FAR = 200;
    static final int ONE_IN = 10000;
    private static final String SURVEY = "erulStarSurvey", INDUSTRIAL = "erulStarField";
    public static final int MODULE = 3;
    private static final int SURVEY_START = 260, SURVEY_END = 269;
    private static final int FIELD_START = 290, FIELD_END = 299;

    static void register(Item survey, Item array) {
        asteroid(SURVEY, DroneTiers.UMV, survey, SURVEY_START, SURVEY_END, 4, 512, 800);
        asteroid(INDUSTRIAL, DroneTiers.UXV, array, FIELD_START, FIELD_END, 16, 2048, 400);
    }

    private static void asteroid(String name, DroneTiers drone, Item instrument, int first, int last,
                                 int amount, int computation, int duration) {
        int tier = drone.ordinal();
        ItemStack[] inputs = SpaceMiningRecipes.getTieredInputs(tier);
        ItemStack tool = new ItemStack(instrument, 0);
        SpaceMiningData data = new SpaceMiningData(name, first, last, 1, 1, computation, 1);
        // One guaranteed stack per paid parallel. The native Mk III is capped at UEV input voltage.
        Collection<GTRecipe> added = EdenRecipes.recipe(inputs[0].func_77946_l(), inputs[1].func_77946_l(),
                inputs[2].func_77946_l(), tool).itemOutputs(IndustryMetals.fragment(amount)).outputChances(10000)
            .metadata(MODULE_TIER, MODULE).metadata(SPACE_MINING_DATA, data).duration(duration)
            .eut(TierEU.RECIPE_UHV).ignoreCollision().addTo(spaceMiningRecipes);
        if (added.size() != 1) throw new IllegalStateException("Missing mining mission " + name);
        GTRecipe recipe = added.iterator().next();
        int index = SpaceMiningRecipes.uniqueAsteroidList.size();
        // GT normalizes a guaranteed output to null chances. The asteroid panel sums the raw weights.
        SpaceMiningRecipes.uniqueAsteroidList.add(new AsteroidData(name, first, last, 1, 1, computation, 1,
            tier, tier, new ItemStack[]{recipe.getOutput(0).func_77946_l()}, new int[]{recipe.getOutputChance(0)},
            MODULE, recipe.mDuration, recipe.mEUt));
        Map<Integer, List<Pair<Integer, GTRecipe>>> distances = SpaceMiningRecipes.asteroidDistanceMap.get(tier);
        // The whitelist UI streams each distance in a cycle, including empty space between the fields.
        for (int distance = 1; distance <= TileEntityModuleMiner.MAX_DISTANCE; distance++) {
            List<Pair<Integer, GTRecipe>> entries = distances.computeIfAbsent(distance, d -> new ArrayList<>());
            if (distance >= first && distance <= last) entries.add(new Pair<>(index, recipe));
        }
    }

    public static boolean isTarget(GTRecipe recipe) {
        SpaceMiningData data = recipe.getMetadata(SPACE_MINING_DATA);
        return data != null && (SURVEY.equals(data.asteroidName) || INDUSTRIAL.equals(data.asteroidName));
    }

    public static boolean targetDistance(int distance) {
        return (distance >= SURVEY_START && distance <= SURVEY_END)
            || (distance >= FIELD_START && distance <= FIELD_END);
    }

    static boolean canDiscover(GTRecipe recipe, SpaceMiningData data) {
        if (data == null || data.maxDistance < NEAR || data.minDistance > FAR || recipe.mInputs.length < 3
                || recipe.mEUt <= 0 || recipe.mEUt > TierEU.UEV || recipe.mFakeRecipe || !recipe.mEnabled
                || recipe.getMetadataOrDefault(MODULE_TIER, 1) > MODULE) return false;
        int tier = SpaceMiningRecipes.getTierFromDrone(recipe.mInputs[0]).orElse(-1);
        return tier >= DroneTiers.UIV.ordinal() && tier <= DroneTiers.UXV.ordinal()
            && recipe.mInputs[1].field_77994_a > 0 && recipe.mInputs[2].field_77994_a > 0;
    }

    public static ItemStack[] cargo(GTRecipe recipe, int distance, int parallels, ItemStack[] ores, Random random) {
        if (isTarget(recipe)) {
            // The miner already sampled the sole output, but its ore filter may have discarded it.
            ItemStack result = recipe.mOutputs[0].func_77946_l();
            result.field_77994_a *= parallels;
            return new ItemStack[]{result};
        }
        SpaceMiningData data = recipe.getMetadata(SPACE_MINING_DATA);
        if (distance < NEAR || distance > FAR || !canDiscover(recipe, data)
                || distance < data.minDistance || distance > data.maxDistance) return ores;
        int found = 0;
        for (int job = 0; job < parallels; job++) {
            if (random.nextInt(ONE_IN) == 0) found++;
        }
        if (found == 0) return ores;
        ItemStack[] result = Arrays.copyOf(ores, ores.length + 1);
        result[ores.length] = IndustryMetals.fragment(found);
        return result;
    }

    public static boolean fragment(ItemStack stack) {
        return stack != null && stack.func_77969_a(IndustryMetals.fragment(1));
    }
}
