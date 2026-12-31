package com.erul.industry;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import gregtech.common.tileentities.machines.MTEHatchCraftingInputME;
import com.erul.industry.mixin.NacPatternSlotAccess;
import java.lang.reflect.Method;
import java.util.Optional;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.common.tileentities.machines.IDualInputHatch;
import gregtech.common.tileentities.machines.IDualInputHatchWithPattern;
import gregtech.common.tileentities.machines.IDualInputInventory;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;

/** A controller socket, never a pattern classifier. Empty table names deliberately match nothing. */
final class MegaInput {
    final String id;
    final Map<String,String> choices = new LinkedHashMap<>();
    String table = "", lockedRecipe = "", lockedProduct = "";
    IDualInputHatch port;
    int revision;

    MegaInput(String id) { this.id = id; }
    static boolean patterned(IDualInputHatch h) {
        return h instanceof IDualInputHatchWithPattern && !(h instanceof FactoryPort);
    }
    // Optional hatches expose getPatternDetails on their own slot classes. Resolve the
    // accessor once per class, but read its value per query (GTNR changes the active order).
    private static final ClassValue<Optional<Method>> DETAILS = new ClassValue<Optional<Method>>() {
        @Override protected Optional<Method> computeValue(Class<?> type) {
            try {
                Method m = type.getMethod("getPatternDetails");
                if (!ICraftingPatternDetails.class.isAssignableFrom(m.getReturnType())) return Optional.empty();
                m.setAccessible(true);
                return Optional.of(m);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };
    static ICraftingPatternDetails details(IDualInputInventory row) {
        try {
            if (row instanceof MTEHatchCraftingInputME.PatternSlot)
                return ((MTEHatchCraftingInputME.PatternSlot<?>)row).getPatternDetails();
            if (row instanceof NacPatternSlotAccess)
                return ((NacPatternSlotAccess)row).erulindustry$orderDetails();
            Method m = DETAILS.get(row.getClass()).orElse(null);
            return m == null ? null : (ICraftingPatternDetails)m.invoke(row);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
    static String id(IDualInputHatch h) {
        IGregTechTileEntity b = h.getBaseMetaTileEntity();
        return b.getWorld().field_73011_w.field_76574_g + "/" + b.getXCoord() + "/" + b.getYCoord()
            + "/" + b.getZCoord() + "/" + b.getMetaTileID();
    }
    boolean live(MegaIndustry m) {
        return this == m.ordinary || m.mMachine && port != null && m.mDualInputHatches.contains(port)
            && MegaIndustry.live(port) && id.equals(id(port));
    }
    int stage(MegaIndustry m) {
        if (this == m.ordinary) return m.manualEnabled() ? m.selected : -1;
        return m.stageIndex(table);
    }
    boolean busy(MegaIndustry m) {
        for (MegaJob job : m.jobs) if (id.equals(job.input)) return true;
        return false;
    }
    boolean buffered() {
        Iterator<? extends IDualInputInventory> rows = port.inventories();
        while (rows.hasNext()) {
            IDualInputInventory row = rows.next();
            if (row != null && !row.isEmpty()) return true;
        }
        return false;
    }
    boolean assign(MegaIndustry m, int index) {
        if (!live(m) || index < 0 || index >= m.maps.length || !ResearchHub.unlocked(m,m.maps[index])) return false;
        if (this == m.ordinary) { m.select(index); return true; }
        if (stage(m) == index) return true;
        if (busy(m) || !table.isEmpty() && buffered()) return false;
        table = m.maps[index].unlocalizedName;
        clear();
        return true;
    }
    void clear() {
        choices.clear();
        lockedRecipe = lockedProduct = "";
        revision++;
    }
    void read(NBTTagCompound tag) {
        table = tag.func_74779_i("table");
        lockedRecipe = tag.func_74779_i("worksRecipe");
        lockedProduct = tag.func_74779_i("worksProduct");
    }
    void write(NBTTagCompound tag) {
        if (!id.isEmpty()) {
            tag.func_74778_a("socket",id);
            tag.func_74778_a("table",table);
        }
        tag.func_74778_a("worksRecipe",lockedRecipe);
        tag.func_74778_a("worksProduct",lockedProduct);
    }
}
