package com.erul.industry;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.storage.data.IAEStack;
import appeng.crafting.MECraftingInventory;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.util.inv.MEInventoryCrafting;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** The first copy has already been paid for by AE. Reserve only additional whole
 * copies from this very CPU, never from grid storage or an estimated job size. */
public final class JingweiBatch {
    private JingweiBatch() {}
    private static final boolean TRACE = Boolean.getBoolean("erulindustry.traceDispatch");
    private static final class Access {
        Field remaining, sessions, source;
        Method sessionCount, consume, notify;
        Access() throws ReflectiveOperationException {
            Class<?> cpu = CraftingCPUCluster.class;
            Class<?> task = Class.forName(cpu.getName() + "$TaskProgress");
            remaining = task.getDeclaredField("value");
            sessions = task.getDeclaredField("diagnosticSessionCrafts");
            source = cpu.getDeclaredField("machineSrc");
            sessionCount = Class.forName(task.getName() + "$SessionCraftCount").getMethod("getRemaining");
            consume = task.getDeclaredMethod("consumeCraftSession");
            notify = cpu.getDeclaredMethod("postChange", IAEStack.class, BaseActionSource.class);
            for (Field field : new Field[]{remaining, sessions, source}) field.setAccessible(true);
            consume.setAccessible(true);
            notify.setAccessible(true);
            sessionCount.setAccessible(true);
        }
        long limit(Object progress) throws ReflectiveOperationException {
            long count = remaining.getLong(progress);
            Deque<?> queue = (Deque<?>) sessions.get(progress);
            return queue.isEmpty() ? count : Math.min(count, (long)sessionCount.invoke(queue.peekFirst()));
        }
    }
    private static Access access;
    private static boolean unavailable;

    public static int dispatch(CraftingCPUCluster cpu, Object medium, ICraftingPatternDetails plan,
            InventoryCrafting table, Map.Entry<?,?> task, IEnergyGrid energy, double unit, boolean fake) {
        if (!(medium instanceof Jingwei) || !(table instanceof MEInventoryCrafting) || fake
                || unavailable || task == null || task.getKey() != plan || !Double.isFinite(unit) || unit < 0) return 1;
        Jingwei master = (Jingwei)medium;
        JingweiPattern board = master.dispatchTarget(plan);
        if (board == null || master.isBusy()) return 1;
        int accepted = 1;
        long remaining = 1;
        List<IAEStack<?>> reserved = new ArrayList<>();
        MECraftingInventory inventory = cpu.getInventory();
        master.locked = true;
        try {
            if (access == null) access = new Access();
            Object progress = task.getValue();
            remaining = access.limit(progress);
            if (remaining < 2) return 1;
            JingweiStock first = JingweiStock.delivered(table);
            // Upstream bulk deliveries, expanded recipes and substitutions keep native accounting.
            if (first == null || !first.multipleOf(board.bill, 1)) return 1;
            PatternRoute route = board.options.get(board.binding);
            int n = (int)Math.min(remaining, master.network.dispatchLimit(route));
            if (n < 2 || !master.escrow.empty()) return 1;
            // Bound queued work per board as well as this individual dispatch. The base copy
            // is already in stock. Do not pre-buy common supplies, those are charged on claim.
            int queued = board.stock.available(1024, route.items, route.fluids) / route.copies;
            n = Math.min(n, 1024 - queued + 1);
            for (ItemStack stack : route.supplyItems) {
                long one = (long)stack.field_77994_a * route.copies;
                if (one <= 0) return 1;
                n = (int)Math.min(n, master.withdraw(stack, Math.multiplyExact(one,n), Actionable.SIMULATE) / one);
            }
            for (FluidStack stack : route.supplyFluids) {
                long one = (long)stack.amount * route.copies;
                if (one <= 0) return 1;
                n = (int)Math.min(n, master.withdraw(stack, Math.multiplyExact(one,n), Actionable.SIMULATE) / one);
            }
            for (IAEStack<?> output : plan.getCondensedAEOutputs()) {
                if (output == null || output.getStackSize() <= 0) return 1;
                n = (int)Math.min(n, Long.MAX_VALUE / output.getStackSize());
            }
            if (n < 2) return 1;
            if (unit > 0) n = Math.min(n, (int)(energy.extractAEPower(unit*n, Actionable.SIMULATE, PowerMultiplier.CONFIG) / unit));
            IAEStack<?>[] inputs = plan.getCondensedAEInputs();
            for (IAEStack<?> input : inputs) {
                if (input == null || input.getStackSize() <= 0) return 1;
                n = (int)Math.min(n, Long.MAX_VALUE / input.getStackSize());
                if (n < 2) return 1;
                IAEStack<?> available = extract(inventory, input, n-1, Actionable.SIMULATE);
                if (available == null) return 1;
                n = (int)Math.min(n, 1 + available.getStackSize() / input.getStackSize());
            }
            if (n < 2) return 1;
            for (IAEStack<?> input : inputs) {
                IAEStack<?> extra = extract(inventory, input, n-1, Actionable.MODULATE);
                if (extra == null) return 1;
                reserved.add(extra);
                if (extra.getStackSize() != input.getStackSize() * (n-1)) return 1;
            }
            JingweiStock incoming = JingweiStock.declared(reserved.toArray(new IAEStack<?>[0]));
            if (incoming == null || !incoming.multipleOf(board.bill,n-1) || !master.operational()
                    || master.dispatchTarget(plan) != board || !board.stock.accept(incoming)) return 1;
            accepted = n;
            master.changed(board);
            // Preserve the CPU diagnostic queue and storage listeners for the extra crafts.
            // The normal path still consumes one session entry and emits the sum of the outputs.
            if (!((Deque<?>)access.sessions.get(progress)).isEmpty())
                for (int i=1; i<n; i++) access.consume.invoke(progress);
            for (IAEStack<?> input : reserved) access.notify.invoke(cpu,input,access.source.get(cpu));
        } catch (ReflectiveOperationException | RuntimeException incompatible) {
            if (incompatible instanceof ReflectiveOperationException) unavailable = true;
            org.apache.logging.log4j.LogManager.getLogger("erulindustry").warn("Jingwei dispatch", incompatible);
        } finally {
            master.locked = false;
            if (accepted == 1) for (IAEStack<?> input : reserved) inventory.injectItems(input, Actionable.MODULATE);
            if (TRACE) System.out.println("JW_DISPATCH cpu=" + System.identityHashCode(cpu) + " master=" + master.identity
                + " slot=" + board.slot + " remaining=" + remaining + " accepted=" + accepted + " energy=" + unit*accepted
                + " stock=" + board.stock.save());
        }
        return accepted;
    }

    @SuppressWarnings({"rawtypes","unchecked"})
    private static IAEStack<?> extract(MECraftingInventory inv, IAEStack<?> input, int count, Actionable mode) {
        return inv.extractItems((IAEStack)input.copy().setStackSize(input.getStackSize()*count),mode);
    }

    public static IAEStack<?>[] expected(IAEStack<?>[] outputs, int count) {
        if (count <= 1) return outputs;
        IAEStack<?>[] result = new IAEStack<?>[outputs.length];
        for (int i=0; i<outputs.length; i++) {
            IAEStack<?> output = outputs[i];
            result[i] = output.copy().setStackSize(Math.multiplyExact(output.getStackSize(),count));
        }
        return result;
    }
}
