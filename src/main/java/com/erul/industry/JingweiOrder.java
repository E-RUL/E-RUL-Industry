package com.erul.industry;

import appeng.api.config.Actionable;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** A capability for one slot revision, at one live endpoint, during one server tick. */
final class JingweiOrder implements FactoryPort.Order {
    final PatternRoute route;
    private final JingweiHatch port;
    private final Jingwei ledger;
    private final JingweiPattern pattern;
    private final long tick, revision, epoch, network;
    private boolean used;
    private final MTEMultiBlockBase machine;
    final int circuit;

    JingweiOrder(JingweiHatch port, Jingwei ledger, JingweiPattern pattern, PatternRoute route) {
        this(port, ledger, pattern, route, null, JingweiPools.DIRECT);
    }
    JingweiOrder(JingweiHatch port, Jingwei ledger, JingweiPattern pattern, PatternRoute route,
                 MTEMultiBlockBase machine, int circuit) {
        this.machine = machine;
        this.circuit = circuit;
        this.port = port;
        this.ledger = ledger;
        this.pattern = pattern;
        this.route = route;
        tick = ledger.tick();
        revision = pattern.revision;
        epoch = Jingwei.recipeEpoch;
        network = ledger.network.generation;
    }
    @Override public RecipeMap<?> map() { return route.map; }
    @Override public GTRecipe recipe() { return route.recipe; }

    private boolean valid() {
        return port.master() == ledger && ledger.operational() && tick == ledger.tick()
            && epoch == Jingwei.recipeEpoch && pattern.revision == revision && ledger.slots.get(pattern.slot) == pattern
            && pattern.slot < ledger.capacity && network == ledger.network.generation && ledger.network.serves(port, route.map)
            && (machine == null || ledger.network.permit(port, machine, route) == circuit
                && JingweiPools.read(machine).permit(route) == circuit)
            && pattern.active() && pattern.binding.equals(route.key) && route.recipe.mEnabled && !route.recipe.mFakeRecipe;
    }
    @Override public int available(int limit) {
        if (used || limit <= 0 || ledger.locked || !valid()) return 0;
        int count = pattern.stock.available(limit, route.items, route.fluids);
        if (count == 0 || route.supplyItems.length + route.supplyFluids.length == 0) return count;
        if (!ledger.escrow.empty()) return 0;
        for (ItemStack request : route.supplyItems) {
            int unit = request.field_77994_a;
            if (unit <= 0) return 0;
            long n = ledger.withdraw(request, (long) count * unit, Actionable.SIMULATE);
            count = (int) Math.min(count, n / unit);
            if (count == 0) return 0;
        }
        for (FluidStack request : route.supplyFluids) {
            if (request.amount <= 0) return 0;
            long n = ledger.withdraw(request, (long) count * request.amount, Actionable.SIMULATE);
            count = (int) Math.min(count, n / request.amount);
            if (count == 0) return 0;
        }
        return count;
    }
    @Override public boolean claim(int count) {
        if (used || ledger.locked) return false;
        int allowed = available(count);
        used = true;
        if (count <= 0 || allowed != count || !valid()) return false;
        ledger.locked = true;
        try {
            if (route.supplyItems.length + route.supplyFluids.length > 0) {
                if (!ledger.escrow.empty()) return false;
                if (!fund(count) || !valid()) {
                    // Network changed after simulation. Only the quantities actually extracted
                    // are refundable. Keep rejected remainders in the persistent return buffer.
                    ledger.escrow.refund(ledger);
                    ledger.dirty();
                    return false;
                }
                ledger.escrow.items.clear();
                ledger.escrow.fluids.clear();
            }
            pattern.stock.debit(count, route.items, route.fluids);
            ledger.changed(pattern);
            return true;
        } finally {
            ledger.locked = false;
        }
    }
    private boolean fund(int count) {
        for (ItemStack item : route.supplyItems) {
            long required = (long) item.field_77994_a * count;
            long extracted = ledger.withdraw(item, required, Actionable.MODULATE);
            if (extracted > 0) ledger.escrow.add(item, extracted);
            if (extracted != required) return false;
        }
        for (FluidStack fluid : route.supplyFluids) {
            long required = (long) fluid.amount * count;
            long extracted = ledger.withdraw(fluid, required, Actionable.MODULATE);
            if (extracted > 0) ledger.escrow.add(fluid, extracted);
            if (extracted != required) return false;
        }
        return true;
    }
}
