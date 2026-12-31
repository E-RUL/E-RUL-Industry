package com.erul.industry;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.recipe.RecipeMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Recheck identity and team unlock against the current structure before each attempted payment. */
final class MagicCharge implements MagicLedger.Source {
    private final MegaIndustry machine;
    private final RecipeMap<?> map;
    private final int tier, waived;
    private final Map<String, Integer> fees;

    private MagicCharge(MegaIndustry machine, RecipeMap<?> map, MagicCost.Price price) {
        this.machine = machine;
        this.map = map;
        tier = price.tier;
        waived = waivers();
        fees = price.fees(waived);
    }

    private boolean usable(MTEHatch hatch) {
        IGregTechTileEntity base = hatch.getBaseMetaTileEntity();
        IGregTechTileEntity controller = machine.getBaseMetaTileEntity();
        return base != null && controller != null && base.getWorld() == controller.getWorld()
            && hatch.isValid() && base.getMetaTileEntity() == hatch && VoidEndpoint.installed(base)
            && base.isAllowedToWork() && VoidEndpoint.authorized(controller.getOwnerUuid(), base.getOwnerUuid());
    }

    private int waivers() {
        int mask = 0;
        for (MTEHatch hatch : machine.auxiliaries)
            if (hatch instanceof MagicHatch && usable(hatch)) mask |= ((MagicHatch) hatch).waivers(tier);
        return mask;
    }

    static FactoryCharge prepare(MegaIndustry machine, RecipeMap<?> map, MagicCost.Price price) {
        try {
            MagicCharge source = new MagicCharge(machine, map, price);
            return new MagicLedger(source.fees, source);
        } catch (RuntimeException | LinkageError unavailable) {
            return FactoryCharge.blocked("魔法许可不可用");
        }
    }

    @Override public String collect(MagicLedger ticket) {
        IGregTechTileEntity controller = machine.getBaseMetaTileEntity();
        if (controller == null || !controller.isServerSide() || !machine.isValid() || !machine.mMachine
                || !VoidEndpoint.installed(controller)) return "术式中心结构离线";
        if (!ResearchHub.unlocked(machine, map)) return "尚未研发该工艺";
        if (waived != waivers()) return "专仓常驻物已变化";
        boolean orb = tier > 0 || fees.containsKey(MagicCost.LP);
        if (fees.isEmpty() && !orb) return null;
        List<MagicHatch> external = new ArrayList<>();
        for (MTEHatch hatch : machine.auxiliaries) {
            if (!(hatch instanceof MagicHatch) || !usable(hatch)) continue;
            MagicHatch h = (MagicHatch) hatch;
            if (h.offer(ticket, ticket.keys(), tier)) orb = false;
            if (h.type == 0) external.add(h);
        }
        if (orb) return "需血契仓和绑定血球 ≥ " + Math.max(1, tier) + " 阶";
        // All local reserves take precedence, including stock returned by failed ME transactions.
        for (MagicHatch hatch : external) hatch.network(ticket);
        return null;
    }
}
