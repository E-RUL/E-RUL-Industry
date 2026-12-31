package com.erul.industry;

import appeng.api.config.Actionable;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEStack;
import appeng.me.GridAccessException;
import appeng.me.helpers.AENetworkProxy;
import appeng.util.Platform;
import cpw.mods.fml.common.Loader;
import goodgenerator.blocks.tileEntity.MTEEssentiaOutputHatch;
import goodgenerator.blocks.tileEntity.MTEEssentiaOutputHatchME;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility.ItemId;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.aspects.IEssentiaContainerItem;
import thaumcraft.common.lib.crafting.ThaumcraftCraftingManager;

/** Uses the same item scan and bonus tags as the upstream alchemical furnace and ThE encoder. */
final class EssentiaWorks {
    static RecipeMap<?> map;

    static boolean handles(RecipeMap<?> candidate) { return map != null && candidate == map; }

    static Stream<GTRecipe> recipes(ItemStack[] inputs) {
        return Arrays.stream(inputs).filter(s -> s != null && s.field_77994_a > 0)
            .collect(java.util.stream.Collectors.toMap(ItemId::create, s -> s, (a, b) -> a, LinkedHashMap::new))
            .values().stream().map(EssentiaWorks::recipe).filter(java.util.Objects::nonNull);
    }

    static GTRecipe recipe(ItemStack in) {
        if (map == null || in == null || in.func_77973_b() == null || in.func_77973_b() instanceof IEssentiaContainerItem
                || in.func_77960_j() == OreDictionary.WILDCARD_VALUE || JingweiMarkers.carrier(in)) return null;
        ItemStack sample = in.func_77946_l();
        sample.field_77994_a = 1;
        try {
            AspectList base = ThaumcraftCraftingManager.getObjectTags(sample);
            if (base == null) base = new AspectList();
            AspectList aspects = ThaumcraftCraftingManager.getBonusTags(sample, base.copy());
            Map<String, Integer> outputs = new TreeMap<>();
            int sum = 0;
            if (aspects == null) return null;
            for (Aspect aspect : aspects.getAspects()) {
                if (aspect == null || aspects.getAmount(aspect) <= 0) continue;
                int amount = aspects.getAmount(aspect);
                outputs.put(aspect.getTag(), amount);
                sum = Math.addExact(sum, amount);
            }
            return sum == 0 ? null : new Smelt(sample, outputs, Math.max(20, Math.multiplyExact(sum, 10)));
        } catch (RuntimeException unavailable) { return null; }
    }

    static final class Smelt extends GTRecipe {
        final Map<String, Integer> aspects;
        private final ItemStack sample;

        Smelt(ItemStack sample, Map<String, Integer> aspects, int time) {
            super(false, null, null, null, null, null, null, null, null, null, time, (int) TierEU.RECIPE_IV, 0);
            mInputs = new ItemStack[]{sample};
            this.sample = sample;
            this.aspects = Collections.unmodifiableMap(aspects);
            setRecipeCategory(map.getDefaultRecipeCategory());
            isNBTSensitive = true;
            mCanBeBuffered = false;
        }

        @Override public double maxParallelCalculatedByInputs(int max, FluidStack[] fluids, ItemStack... items) {
            long available = 0;
            for (ItemStack s : items) {
                if (s != null && s.field_77994_a > 0 && sample.func_77969_a(s) && ItemStack.func_77970_a(sample, s))
                    available += s.field_77994_a;
                if (available >= max) return max;
            }
            return available;
        }

        @Override public boolean isRecipeInputEqual(boolean debit, boolean ignoreSizes, int copies,
                FluidStack[] fluids, ItemStack... items) {
            if (copies <= 0 || maxParallelCalculatedByInputs(copies, fluids, items) < copies) return false;
            if (debit) for (ItemStack s : items) {
                if (s == null || !sample.func_77969_a(s) || !ItemStack.func_77970_a(sample, s)) continue;
                int take = Math.max(0, Math.min(copies, s.field_77994_a));
                s.field_77994_a -= take;
                copies -= take;
                if (copies == 0) break;
            }
            return true;
        }
    }

    // MessTech is optional. Its stand-alone output hatch implements TC's remainder-based
    // container API. Never treat a normal input jar or a supply hatch as an output.
    static boolean mess(Object tile) {
        return tile != null && tile.getClass().getName().equals(
            "com.MessTech.common.thaumcraft.MTEssentiaOutputHatchMETileEntity")
            && tile instanceof thaumcraft.api.aspects.IAspectContainer;
    }

    static boolean attach(MegaIndustry machine, TileEntity tile) {
        if (!(tile instanceof MTEEssentiaOutputHatch) && !mess(tile) || tile.func_145837_r()) return false;
        if (!machine.essentiaOutputs.contains(tile)) machine.essentiaOutputs.add(tile);
        return true;
    }

    static long local(MegaIndustry machine, String tag, long quantity, boolean simulate) {
        Aspect aspect = Aspect.getAspect(tag);
        if (aspect == null) return 0;
        long remaining = quantity;
        for (TileEntity tile : machine.essentiaOutputs) {
            if (tile.func_145837_r() || tile.func_145831_w() != machine.getBaseMetaTileEntity().getWorld()
                    || !tile.func_145831_w().func_72899_e(tile.field_145851_c,tile.field_145848_d,tile.field_145849_e)
                    || tile.func_145831_w().func_147438_o(tile.field_145851_c,tile.field_145848_d,tile.field_145849_e) != tile) continue;
            int sent = (int) Math.min(remaining, 1 << 20);
            if (mess(tile)) {
                thaumcraft.api.aspects.IAspectContainer sink = (thaumcraft.api.aspects.IAspectContainer) tile;
                if (simulate) {
                    if (sink.doesContainerAccept(aspect)) remaining -= Math.min(sent, 1);
                } else {
                    int rest = sink.addToContainer(aspect, sent);
                    if (rest >= 0 && rest <= sent) remaining -= sent - rest;
                }
                if (remaining == 0) break;
                continue;
            }
            MTEEssentiaOutputHatch hatch = (MTEEssentiaOutputHatch) tile;
            int accepted;
            if (Loader.isModLoaded("thaumicenergistics") && hatch instanceof MTEEssentiaOutputHatchME) {
                accepted = ((MTEEssentiaOutputHatchME) hatch).addEssentia(aspect, sent, ForgeDirection.UNKNOWN,
                    simulate ? Actionable.SIMULATE : Actionable.MODULATE);
            } else if (simulate) {
                // A full ordinary hatch may drain before completion. The lane owns the buffer meanwhile.
                accepted = sent;
            } else accepted = hatch.addEssentia(aspect, sent, ForgeDirection.UNKNOWN);
            remaining -= MegaMath.accepted(sent, accepted);
            if (remaining == 0) break;
        }
        return quantity - remaining;
    }

    // Keep ThE types behind the mod check so the ordinary hatch and manual mode work independently.
    static final class Network {
        static appeng.api.storage.data.IAEStackType<?> type() {
            return thaumicenergistics.common.storage.AEEssentiaStackType.ESSENTIA_STACK_TYPE;
        }

        static String aspect(IAEStack<?> stack) {
            return stack instanceof thaumicenergistics.common.storage.AEEssentiaStack
                ? ((thaumicenergistics.common.storage.AEEssentiaStack) stack).getAspect().getTag() : null;
        }

        static IAEStack<?> stack(String tag, long amount) {
            return new thaumicenergistics.common.storage.AEEssentiaStack(Aspect.getAspect(tag), amount);
        }

        @SuppressWarnings("unchecked")
        static long insert(AENetworkProxy proxy, BaseActionSource source, String tag, long amount) throws GridAccessException {
            Aspect aspect = Aspect.getAspect(tag);
            if (aspect == null || amount <= 0) return 0;
            thaumicenergistics.common.storage.AEEssentiaStack stack =
                new thaumicenergistics.common.storage.AEEssentiaStack(aspect, amount);
            IMEMonitor<thaumicenergistics.common.storage.AEEssentiaStack> monitor =
                (IMEMonitor<thaumicenergistics.common.storage.AEEssentiaStack>) proxy.getStorage().getMEMonitor(stack.getStackType());
            if (monitor == null) return 0;
            thaumicenergistics.common.storage.AEEssentiaStack left =
                Platform.poweredInsert(proxy.getEnergy(), monitor, stack, source);
            return left == null ? amount : amount - left.getStackSize();
        }
    }

    static String aspect(IAEStack<?> stack) {
        return Loader.isModLoaded("thaumicenergistics") ? Network.aspect(stack) : null;
    }
}
