package com.erul.industry.halo;

import appeng.api.parts.IPatternTerminal;
import appeng.api.storage.StorageName;
import appeng.api.storage.data.IAEStack;
import appeng.tile.inventory.IAEStackInventory;
import com.google.common.collect.MapMaker;
import gregtech.api.recipe.RecipeMap;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/** A route hint has no authority. Jingwei still has to match every input, output and selector. */
public final class HaloPatternHint {
    static final String KEY = "erulJingweiMap";
    // Two terminals with the same contents still belong to separate editing sessions.
    private static final Map<IPatternTerminal,HaloPatternHint> drafts = new MapMaker().weakKeys().makeMap();
    private final String name;
    private final NBTTagList inputs, outputs;

    private HaloPatternHint(String name, IPatternTerminal terminal) {
        this.name = name;
        inputs = snapshot(terminal.getAEInventoryByName(StorageName.CRAFTING_INPUT), false);
        outputs = snapshot(terminal.getAEInventoryByName(StorageName.CRAFTING_OUTPUT), true);
    }

    // AE's encoder preserves gaps in the input grid but compacts the output list.
    private static NBTTagList snapshot(IAEStackInventory inv, boolean compact) {
        if (inv == null) return null;
        NBTTagList list = new NBTTagList();
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            IAEStack<?> entry = inv.getAEStackInSlot(i);
            if (entry != null && entry.getStackSize() <= 0) return null;
            if (compact && entry == null) continue;
            list.func_74742_a(entry == null ? new NBTTagCompound() : entry.toNBTGeneric().func_74737_b());
        }
        return list;
    }

    public static synchronized void transferred(IPatternTerminal terminal, NBTTagCompound packet) {
        if (terminal == null) return;
        drafts.remove(terminal);
        String id = packet == null ? "" : packet.func_74779_i(KEY);
        if (id.isEmpty() || id.length() > 256 || !RecipeMap.ALL_RECIPE_MAPS.containsKey(id)) return;
        try {
            if (terminal.isCraftingRecipe()) return;
            HaloPatternHint hint = new HaloPatternHint(id, terminal);
            if (hint.inputs != null && hint.outputs != null && hint.outputs.func_74745_c() != 0)
                drafts.put(terminal, hint);
        } catch (RuntimeException incompatible) {
            // An optional terminal/stack type without a serializable view can still encode normally.
        }
    }

    public static synchronized NBTTagCompound encoding(NBTTagCompound encoded, IPatternTerminal terminal) {
        if (terminal == null) return encoded;
        HaloPatternHint draft = drafts.remove(terminal);
        if (draft != null && encoded != null && !encoded.func_74767_n("crafting") && draft.inputs.equals(encoded.func_74781_a("in"))
                && draft.outputs.equals(encoded.func_74781_a("out"))) encoded.func_74778_a(KEY, draft.name);
        return encoded;
    }

    static synchronized void clear() { drafts.clear(); }
}
