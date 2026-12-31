package com.erul.industry;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.MachineSource;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEStack;
import appeng.me.GridAccessException;
import appeng.util.Platform;

/** Loaded only with ThE. Local accounts precede one live account per ME grid and aspect. */
final class MagicNetwork {
    static void offer(AspectHatch hatch, MagicLedger ticket) {
        IGrid grid = hatch.authorizedGrid();
        if (grid == null) return;
        for (String key : ticket.keys()) {
            if (!key.startsWith(MagicCost.ESSENCE) || hatch.room(key) <= 0) continue;
            hatch.offerNetwork(ticket, grid, key, (n, sim) -> extract(hatch, grid, key.substring(2), n, sim));
        }
    }

    @SuppressWarnings({"unchecked","rawtypes"})
    static int extract(AspectHatch hatch, IGrid grid, String tag, int amount, boolean simulate) {
        if (amount <= 0 || grid == null || grid != hatch.authorizedGrid()
            || !simulate && (!hatch.charging || !hatch.getBaseMetaTileEntity().isAllowedToWork())) return 0;
        try {
            IAEStack request = EssentiaWorks.Network.stack(tag, amount);
            IMEMonitor store = hatch.getProxy().getStorage().getMEMonitor(request.getStackType());
            if (store == null) return 0;
            IAEStack paid = Platform.poweredExtraction(hatch.getProxy().getEnergy(), store, request,
                new MachineSource(hatch), simulate ? Actionable.SIMULATE : Actionable.MODULATE);
            return paid == null || !request.isSameType(paid) ? 0 : (int)Math.min(amount, Math.max(0L, paid.getStackSize()));
        } catch (GridAccessException | RuntimeException | LinkageError offline) { return 0; }
    }
}
