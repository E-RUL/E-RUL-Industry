package com.erul.industry;

import com.google.common.hash.Hasher;
import com.google.common.hash.Hashing;
import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;
import gtnhlanth.common.tileentity.recipe.beamline.TargetChamberMetadata;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidStack;

/** Slot bindings survive a registry reorder. Changes to ingredients or machine conditions require a new binding. */
final class RecipeIdentity {
    private final Hasher hash = Hashing.sha256().newHasher();

    static String key(RecipeMap<?> map, GTRecipe recipe) {
        RecipeIdentity id = new RecipeIdentity();
        id.text(map.unlocalizedName);
        // The pack rescales live durations on server start. Keep the original
        // ticks for identity only. Production still uses the current duration.
        MagicCost.Price price = MagicWorks.school(map) < 0 ? null : recipe.getMetadata(MagicWorks.PRICE);
        int ticks = price != null && price.registeredTicks > 0 ? price.registeredTicks : recipe.mDuration;
        id.hash.putInt(recipe.mEUt).putInt(ticks).putInt(recipe.mSpecialValue)
            .putBoolean(recipe.isNBTSensitive).putBoolean(recipe.mNeedsEmptyOutput);
        id.value(recipe.mInputs);
        id.value(recipe.mFluidInputs);
        id.value(recipe.mAltFluidInputs);
        if (recipe instanceof GTRecipe.GTRecipe_WithAlt) {
            id.value(((GTRecipe.GTRecipe_WithAlt) recipe).mOreDictAlt);
        }
        id.value(recipe.mOutputs);
        id.value(recipe.mFluidOutputs);
        id.value(recipe.mSpecialItems);
        id.text(Arrays.toString(recipe.mInputChances));
        id.text(Arrays.toString(recipe.mOutputChances));
        id.text(Arrays.toString(recipe.mFluidInputChances));
        id.text(Arrays.toString(recipe.mFluidOutputChances));
        Map<String, Object> metadata = new TreeMap<>();
        recipe.getMetadataStorage().getEntries().forEach(entry -> metadata.put(entry.getKey().toString(), entry.getValue()));
        metadata.forEach((key, value) -> {
            id.text(key);
            id.value(value);
        });
        if (recipe instanceof EssentiaWorks.Smelt) id.value(((EssentiaWorks.Smelt) recipe).aspects);
        return id.hash.hash().toString();
    }

    private void text(String value) {
        byte[] data = value.getBytes(StandardCharsets.UTF_8);
        hash.putInt(data.length).putBytes(data);
    }

    // Compound entries have no defined iteration order. A save/load must keep the same route.
    private void tag(NBTBase nbt) {
        if (nbt == null) {
            hash.putInt(-1);
            return;
        }
        hash.putInt(nbt.func_74732_a());
        if (nbt instanceof NBTTagCompound) {
            NBTTagCompound compound = (NBTTagCompound) nbt;
            TreeSet<String> keys = new TreeSet<>();
            for (Object name : compound.func_150296_c()) keys.add((String) name);
            hash.putInt(keys.size());
            for (String key : keys) {
                text(key);
                tag(compound.func_74781_a(key));
            }
            return;
        }
        if (nbt instanceof NBTTagList) {
            // 1.7.10 exposes arbitrary list elements via removeTag. Work on a copy, from the tail.
            NBTTagList list = (NBTTagList) nbt.func_74737_b();
            hash.putInt(list.func_74745_c());
            for (int i = list.func_74745_c() - 1; i >= 0; i--) tag(list.func_74744_a(i));
            return;
        }
        NBTTagCompound leaf = new NBTTagCompound();
        leaf.func_74782_a("", nbt);
        ByteArrayDataOutput bytes = ByteStreams.newDataOutput();
        CompressedStreamTools.func_74800_a(leaf, bytes);
        byte[] data = bytes.toByteArray();
        hash.putInt(data.length).putBytes(data);
    }

    private void value(Object value) {
        if (value == null) {
            hash.putInt(-1);
            return;
        }
        text(value.getClass().getName());
        if (value instanceof ItemStack) {
            ItemStack stack = (ItemStack) value;
            text(String.valueOf(Item.field_150901_e.func_148750_c(stack.func_77973_b())));
            hash.putInt(stack.func_77960_j()).putInt(stack.field_77994_a);
            tag(stack.func_77978_p());
        } else if (value instanceof FluidStack) {
            FluidStack stack = (FluidStack) value;
            text(stack.getFluid().getName());
            hash.putInt(stack.amount);
            tag(stack.tag);
        } else if (value instanceof Object[]) {
            Object[] entries = (Object[]) value;
            hash.putInt(entries.length);
            for (Object entry : entries) value(entry);
        } else if (value instanceof MagicCost.Price) {
            // Object.toString() embeds a per-load identity. A saved order must instead
            // bind the actual fee schedule, independently of hash-map iteration order.
            MagicCost.Price price = (MagicCost.Price)value;
            hash.putInt(price.tier).putInt(price.normal.size());
            new TreeMap<>(price.normal).forEach((k,v) -> { text(k); hash.putInt(v); });
        } else if (value instanceof TargetChamberMetadata) {
            TargetChamberMetadata target = (TargetChamberMetadata) value;
            hash.putInt(target.particleID).putInt(target.amount).putFloat(target.minEnergy)
                .putFloat(target.maxEnergy).putFloat(target.minFocus).putFloat(target.energyRatio);
            value(target.focusItem);
        } else if (value instanceof NBTTagCompound) {
            tag((NBTTagCompound) value);
        } else {
            text(String.valueOf(value));
        }
    }
}
