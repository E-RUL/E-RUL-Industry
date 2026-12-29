package com.erul.industry;

import com.erul.industry.nac.DispatchMachine;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameData;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTUtility;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import org.apache.logging.log4j.LogManager;
import tectech.recipe.TTRecipeAdder;

/** The original pack recipe, including its exact TT research and ordered slots. */
final class DispatchRecipe {
    private static final String MACHINES = "gregtech:gt.blockmachines";
    private static final long MAX_NBT = 16L * 1024 * 1024;
    private static final int TICKS = 200;

    static void register(File config) {
        ItemStack output = DispatchMachine.stack();
        for (RecipeAssemblyLine recipe : RecipeAssemblyLine.sAssemblylineRecipes) {
            if (GTUtility.areStacksEqual(recipe.mOutput, output, true)) return;
        }
        // FixCore adds custom AL definitions on world entry, after postInit. Let it own that entry.
        if (Loader.isModLoaded("erulfixcore") && hasCustomRecipe(config.toPath().resolve("erul-recipe-overrides.dat"))) return;

        ItemStack[] inputs = {
            item(MACHINES, 9510, 8),
            item("gregtech:gt.metaitem.01", 32679, 4),
            item("GoodGenerator:componentAssemblylineCasing", 9, 8),
            item("gtnhintergalactic:item.MiningDrone", 9, 32),
            item("eternalsingularity:eternal_singularity", 0, 1),
            item("gregtech:gt.metaitem.03", 6397, 8),
            item("miscutils:MU-metaitem.01", 32100, 1),
            item("OpenComputers:case3", 0, 32),
            item("OpenComputers:screen3", 0, 8),
            item("OpenComputers:item", 39, 64),
            item("OpenComputers:item", 69, 1),
            item("avaritiaddons:InfinityChest", 0, 4),
            item("gregtech:gt.metaitem.03", 4129, 32),
            item("gregtech:gt.metaitem.01", 32639, 64),
            item("GoodGenerator:circuitWrap", 11, 1),
            item("EnderIO:blockTransceiver", 0, 32)
        };
        FluidStack[] fluids = {
            FluidRegistry.getFluidStack("molten.octiron", 888888),
            FluidRegistry.getFluidStack("molten.infinity", 88888),
            FluidRegistry.getFluidStack("molten.dragonblood", 88888),
            FluidRegistry.getFluidStack("molten.hypogen", 8888)
        };
        NeuralCircuits.validate(inputs, fluids, false);
        int index = RecipeAssemblyLine.sAssemblylineRecipes.size();
        if (!TTRecipeAdder.addResearchableAssemblylineRecipeLong(item(MACHINES, 9510, 1), 10000, 10000, 32768, 1,
                inputs, fluids, output, TICKS, 33554432) || RecipeAssemblyLine.sAssemblylineRecipes.size() != index + 1) {
            throw new IllegalStateException("Failed NAC dispatch module research");
        }
        UivComponents.syncIfLoaded(RecipeAssemblyLine.sAssemblylineRecipes.get(index));
    }

    private static ItemStack item(String id, int damage, int count) {
        Item item = GameData.getItemRegistry().getRaw(id);
        if (item == null) throw new IllegalStateException("Missing NAC dispatch ingredient " + id);
        return new ItemStack(item, count, damage);
    }

    static boolean hasCustomRecipe(Path file) {
        if (!Files.isRegularFile(file)) return false;
        try {
            if (Files.size(file) > MAX_NBT) return false;
            NBTTagCompound data = CompressedStreamTools.func_152457_a(Files.readAllBytes(file), new NBTSizeTracker(MAX_NBT));
            if (data.func_74762_e("version") != 1) return false;
            NBTTagList entries = data.func_150295_c("entries", 10);
            for (int i = 0; i < entries.func_74745_c(); i++) {
                NBTTagCompound entry = entries.func_150305_b(i);
                if (!entry.func_150297_b("custom", 8)
                    || !RecipeMaps.assemblylineVisualRecipes.unlocalizedName.equals(entry.func_74779_i("map"))) continue;
                NBTTagCompound draft = entry.func_74775_l("draft");
                NBTTagList outputs = draft.func_150295_c("itemOutputs", 10);
                if (outputs.func_74745_c() != 1 || !draft.func_150297_b("research", 10)) continue;
                NBTTagCompound output = outputs.func_150305_b(0);
                if (MACHINES.equals(output.func_74779_i("item")) && output.func_74762_e("damage") == DispatchMachine.ID) return true;
            }
        } catch (IOException | RuntimeException error) {
            LogManager.getLogger(Industry.ID).warn("Cannot read NAC overrides, using built-in recipe", error);
        }
        return false;
    }
}
