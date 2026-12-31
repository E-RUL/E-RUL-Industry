package com.erul.industry;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.util.GTUtility;
import gregtech.api.objects.GTDualInputPattern;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;
import gregtech.common.tileentities.machines.IDualInputInventoryWithPattern;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** Private, short-lived view for GT's dual-input processing loop and the NAC dispatcher. */
public final class JingweiNative implements IDualInputInventoryWithPattern {
    public interface Host { ProcessingLogic erul$logic(); }
    public interface Cross { void erul$processingMap(RecipeMap<?> map); }
    public interface CrossProcessor {}
    public interface Independent {}
    public interface Processor {
        CheckRecipeResult erul$processBound(Operation<CheckRecipeResult> original);
        boolean erul$bound();
        GTDualInputPattern erul$inputs(GTRecipe recipe);
    }
    /** GTNR prepares several candidates before committing a single one. */
    public interface Deferred {
        boolean erul$stageJingwei(FactoryPort.Order order, int count);
    }

    private final JingweiHatch port;
    private final Jingwei ledger;
    private final JingweiPattern pattern;
    private final long revision;
    private JingweiOrder ticket;

    JingweiNative(JingweiHatch port, Jingwei ledger, JingweiPattern pattern) {
        this.port = port;
        this.ledger = ledger;
        this.pattern = pattern;
        revision = pattern.revision;
    }
    @Override public boolean isEmpty() {
        return pattern.slot >= ledger.capacity || pattern.stock.empty() || !pattern.active() || pattern.revision != revision
            || ledger.slots.get(pattern.slot) != pattern || port.master() != ledger || !ledger.operational();
    }
    // Never allow generic inventory aggregation, display code or an unpatched caller to take a loan.
    @Override public ItemStack[] getItemInputs() { return new ItemStack[0]; }
    @Override public FluidStack[] getFluidInputs() { return new FluidStack[0]; }
    @Override public GTDualInputPattern getPatternInputs() { return new GTDualInputPattern(getItemInputs(), getFluidInputs()); }

    public boolean prepare(Object source, RecipeMap<?> current) {
        ticket = null;
        if (!(source instanceof MTEMultiBlockBase) || isEmpty()) return false;
        MTEMultiBlockBase machine = (MTEMultiBlockBase)source;
        if (!machine.mMachine || !machine.isValid() || !machine.mDualInputHatches.contains(port)
                || machine instanceof MegaIndustry) return false;
        ledger.network.nativeLink(port, machine);
        if (!ledger.network.prepared(pattern)) return false;
        PatternRoute route = pattern.route(ledger, ledger.network.maps());
        if (route == null) return false;
        int circuit = ledger.network.permit(port, machine, route);
        if (circuit == JingweiPools.DENIED || circuit < 0 && !(machine instanceof Cross) && route.map != current)
            return false;
        ticket = new JingweiOrder(port, ledger, pattern, route, machine, circuit);
        return true;
    }
    public RecipeMap<?> map() { return ticket.map(); }
    public boolean selected() { return ticket.circuit >= 0; }
    public GTRecipe recipe() { return ticket.recipe(); }
    public boolean claim(int amount) { return ticket != null && ticket.claim(amount); }
    public boolean submit(Object processor, int count) {
        if (ticket == null || count <= 0) return false;
        return processor instanceof Deferred ? ((Deferred) processor).erul$stageJingwei(ticket, count) : claim(count);
    }
    public GTDualInputPattern workingSet(RecipeMap<?> map) {
        if (ticket == null || (selected() ? map != null : ticket.map() != map)) return null;
        int count = ticket.available(Integer.MAX_VALUE);
        if (count <= 0) return null;
        PatternRoute route = ticket.route;
        ItemStack[] items = new ItemStack[route.nativeItems.length + route.tools.length
            + (selected() ? 1 : 0)];
        FluidStack[] fluids = new FluidStack[route.fluids.length + route.supplyFluids.length + route.fluidTools.length];
        int i = 0;
        if (selected()) {
            ItemStack selector = GTUtility.getIntegratedCircuit(ticket.circuit).func_77946_l();
            selector.field_77994_a = 0;
            items[i++] = selector;
        }
        for (ItemStack[] part : new ItemStack[][]{route.nativeItems, route.tools}) {
            for (ItemStack sample : part) {
                ItemStack stack = sample.func_77946_l();
                stack.field_77994_a = part == route.tools ? 0 : (int) Math.min(Integer.MAX_VALUE, (long) count * sample.field_77994_a);
                items[i++] = stack;
            }
        }
        i = 0;
        for (FluidStack[] part : new FluidStack[][]{route.fluids, route.supplyFluids, route.fluidTools}) {
            for (FluidStack sample : part) {
                FluidStack stack = sample.copy();
                stack.amount = part == route.fluidTools ? 0 : (int) Math.min(Integer.MAX_VALUE, (long) count * sample.amount);
                fluids[i++] = stack;
            }
        }
        return new GTDualInputPattern(items, fluids);
    }

    public ICraftingPatternDetails details() { return pattern.details; }
    public int itemTypes() { return pattern.stock.items.size(); }
    public int fluidTypes() { return pattern.stock.fluids.size(); }
    public long amount(ItemStack stack) { return pattern.stock.amount(stack); }
    public long amount(FluidStack stack) { return pattern.stock.amount(stack); }
    public void dispatch(int count, ItemStack[] items, List<FluidStack> liquids) {
        if (ledger.locked || isEmpty() || port != ledger || ledger.hasMirrors()) throw new IllegalStateException("Stale NAC order");
        pattern.stock.debit(count, items, liquids.toArray(new FluidStack[0]));
        ledger.changed(pattern);
    }
}
