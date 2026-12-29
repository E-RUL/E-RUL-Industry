package com.erul.industry;

import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import gregtech.api.enums.Textures.BlockIcons;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import gregtech.common.tileentities.machines.IHatchWatcher;
import gregtech.api.render.TextureFactory;
import gregtech.common.tileentities.machines.IDualInputHatchWithPattern;
import gregtech.common.tileentities.machines.IDualInputInventory;
import gregtech.common.tileentities.machines.IDualInputInventoryWithPattern;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

/** Only the master is an AE node. A mirror owns neither a copy of the patterns nor a debit queue. */
public abstract class JingweiHatch extends MTEHatchInputBus implements IDualInputHatchWithPattern, FactoryPort {
    JingweiHatch(int id, String key, String name) {
        super(id, "erulindustry." + key, name, 4, 1, new String[0]);
    }
    JingweiHatch(String name, String[] description, ITexture[][][] textures) {
        super(name, 4, 1, description, textures);
    }

    abstract Jingwei master();
    boolean live() {
        IGregTechTileEntity base = getBaseMetaTileEntity();
        return base != null && base.isServerSide() && base.getMetaTileEntity() == this && isValid()
            && base.getWorld() != null && base.getWorld().func_72899_e(base.getXCoord(), base.getYCoord(), base.getZCoord())
            && base.getWorld().func_147438_o(base.getXCoord(), base.getYCoord(), base.getZCoord()) == base;
    }
    boolean owner(EntityPlayer player) {
        UUID id = getBaseMetaTileEntity().getOwnerUuid();
        return id == null || id.equals(player.func_110124_au());
    }
    boolean access(EntityPlayer player) {
        Jingwei ledger = master();
        return live() && ledger != null && ledger.live() && ledger.permits(player);
    }
    void wake() { notifyWatchers(); }

    @Override public void heartbeat(MegaIndustry machine, RecipeMap<?>[] supported) {
        Jingwei ledger = master();
        if (ledger != null && ledger.live()) ledger.network.heartbeat(this, machine, supported);
    }
    void watchNative(JingweiNetwork network) {
        for (IHatchWatcher watcher : watchers) {
            if (!(watcher instanceof MTEMultiBlockBase) || watcher instanceof MegaIndustry) continue;
            MTEMultiBlockBase machine = (MTEMultiBlockBase) watcher;
            if (!machine.mMachine || !machine.isValid() || !machine.mDualInputHatches.contains(this)) continue;
            RecipeMap<?> map = machine.getRecipeMap();
            network.heartbeat(this, machine, map == null ? null : new RecipeMap<?>[]{map});
        }
    }

    @Override public Iterable<Order> ready(RecipeMap<?>[] supported) {
        Jingwei ledger = master();
        if (ledger == null || !ledger.operational() || supported == null || supported.length == 0) return Collections.emptyList();
        if (ledger.pending.isEmpty()) return Collections.emptyList();
        List<Order> result = new ArrayList<>();
        for (JingweiPattern slot : ledger.pending) {
            if (!slot.active() || !ledger.network.prepared(slot)) continue;
            PatternRoute route = slot.route(ledger, supported);
            if (route != null && ledger.network.serves(this, route.map)) result.add(new JingweiOrder(this, ledger, slot, route));
        }
        return result;
    }
    @Override public long returnItem(ItemStack sample, long amount) {
        Jingwei ledger = master();
        return ledger == null ? 0 : ledger.deposit(sample, amount);
    }
    @Override public long returnEssentia(String tag, long amount) {
        Jingwei ledger = master();
        return ledger == null ? 0 : ledger.depositEssentia(tag, amount);
    }
    @Override public long returnFluid(FluidStack sample, long amount) {
        Jingwei ledger = master();
        return ledger == null ? 0 : ledger.deposit(sample, amount);
    }

    @Override public Iterator<IDualInputInventoryWithPattern> inventories() {
        Jingwei ledger = master();
        if (ledger == null || !ledger.operational() || ledger.pending.isEmpty()) return Collections.emptyIterator();
        List<IDualInputInventoryWithPattern> list = new ArrayList<>();
        for (JingweiPattern pattern : ledger.pending) {
            if (pattern.slot < ledger.capacity && pattern.active()) list.add(new JingweiNative(this, ledger, pattern));
        }
        return list.iterator();
    }
    @Override public Optional<IDualInputInventory> getFirstNonEmptyInventory() {
        Iterator<IDualInputInventoryWithPattern> it = inventories();
        return it.hasNext() ? Optional.of(it.next()) : Optional.empty();
    }
    @Override public ItemStack[] getSharedItems() { return new ItemStack[0]; }
    @Override public boolean supportsFluids() { return true; }
    @Override public boolean needsPeriodicChecks() { return true; }
    @Override public boolean allowSelectCircuit() { return false; }
    @Override public boolean isValidSlot(int index) { return false; }
    @Override public boolean func_94041_b(int index, ItemStack stack) { return false; }
    @Override public boolean allowPullStack(IGregTechTileEntity b, int index, ForgeDirection side, ItemStack stack) { return false; }
    @Override public boolean allowPutStack(IGregTechTileEntity b, int index, ForgeDirection side, ItemStack stack) { return false; }
    @Override public void updateSlots() {}
    @Override public boolean onRightclick(IGregTechTileEntity base, EntityPlayer player, ForgeDirection side,
                                           float x, float y, float z) {
        return onRightclick(base, player);
    }
    @Override public boolean onRightclick(IGregTechTileEntity base, EntityPlayer player) {
        if (base.isServerSide() && access(player)) {
            FMLNetworkHandler.openGui(player, Industry.instance, 7, base.getWorld(), base.getXCoord(), base.getYCoord(), base.getZCoord());
        }
        return true;
    }

    @Override public ITexture[] getTexturesInactive(ITexture base) {
        return new ITexture[]{base, TextureFactory.of(this instanceof Jingwei
            ? BlockIcons.OVERLAY_ME_CRAFTING_INPUT_BUFFER : BlockIcons.OVERLAY_ME_CRAFTING_INPUT_BUS)};
    }
    @Override public ITexture[] getTexturesActive(ITexture base) {
        return getTexturesInactive(base);
    }
    @Override public String[] getDescription() {
        String prefix = this instanceof Jingwei ? "erulindustry.jingwei." : "erulindustry.jingwei.mirror.";
        return new String[]{StatCollector.func_74838_a(prefix + "tip"), StatCollector.func_74838_a(prefix + "link"),
            StatCollector.func_74838_a(prefix + "recover")};
    }
}
