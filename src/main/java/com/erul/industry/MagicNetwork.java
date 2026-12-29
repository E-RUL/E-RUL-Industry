package com.erul.industry;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEStack;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import thaumcraft.api.aspects.Aspect;

/** Optional Thaumic Energistics bridge. Use the active provider's own ME security identity. */
final class MagicNetwork {
    private static final String PROVIDER = "thaumicenergistics.common.tiles.TileEssentiaProvider";
    private static final String INFUSION = "thaumicenergistics.common.tiles.TileInfusionProvider";
    private static Constructor<?> stack;
    private static Method machineSource;

    static void offer(MagicHatch hatch, TileEntity front, MagicLedger ticket, Map<String, Integer> fees) {
        if (!(front instanceof IGridHost)) return;
        String name = front.getClass().getName();
        // Advanced providers can be exclusively bound to matrices. Do not redirect their network.
        if (!PROVIDER.equals(name) && !INFUSION.equals(name)) return;
        try {
            IGridNode node = ((IGridHost) front).getGridNode(ForgeDirection.UNKNOWN);
            if (node == null || !node.isActive()) return;
            IGrid grid = node.getGrid();
            if (grid == null) return;
            IStorageGrid storage = grid.getCache(IStorageGrid.class);
            if (storage == null) return;
            // Only these public ThE entry points need late binding. No class or jar dependency when absent.
            if (stack == null) stack = Class.forName("thaumicenergistics.common.storage.AEEssentiaStack")
                .getConstructor(Aspect.class, long.class);
            if (machineSource == null) machineSource = Class.forName("thaumicenergistics.common.tiles.abstraction.TileProviderBase")
                .getMethod("getMachineSource");
            MachineSource action = (MachineSource) machineSource.invoke(front);
            if (action == null) return;
            for (String key : fees.keySet()) {
                if (!key.startsWith(MagicCost.ESSENCE) || hatch.room(key) <= 0) continue;
                Aspect aspect = Aspect.getAspect(key.substring(MagicCost.ESSENCE.length()));
                if (aspect == null) continue;
                IAEStack<?> request = (IAEStack<?>) stack.newInstance(aspect, 1L);
                IMEMonitor<?> monitor = storage.getMEMonitor(request.getStackType());
                if (monitor == null) continue;
                // One offer per grid and aspect even with several providers on the same cable.
                hatch.offerNetwork(ticket, grid, key, (wanted, simulate) -> {
                    if (front.func_145837_r() || !node.isActive() || node.getGrid() != grid || !hatch.faces(front)) return 0;
                    return extract(monitor, request, action, wanted, simulate);
                });
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            // A missing/incompatible provider must not prevent use of local stock.
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int extract(IMEMonitor monitor, IAEStack request, MachineSource action, int n, boolean simulate) {
        // ProviderBase returns its simulated amount even after MODULATE. Read the actual returned stack.
        IAEStack paid = monitor.extractItems(request.copy().setStackSize(n),
            simulate ? Actionable.SIMULATE : Actionable.MODULATE, action);
        if (paid == null || !request.isSameType(paid)) return 0;
        return (int) Math.min(n, Math.max(0L, paid.getStackSize()));
    }
}
