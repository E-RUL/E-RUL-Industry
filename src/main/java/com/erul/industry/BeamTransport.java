package com.erul.industry;

import cpw.mods.fml.common.Loader;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gtnhlanth.common.beamline.*;
import gtnhlanth.common.hatch.MTEHatchBeamlineConnector;
import gtnhlanth.common.hatch.MTEHatchInputBeamline;
import gtnhlanth.common.hatch.MTEHatchOutputBeamline;
import com.MessTech.common.machine.hatch.MTWirelessBeamlineOutput;
import com.MessTech.common.machine.hatch.MTWirelessBeamlineAdvancedOutput;
import com.MessTech.common.machine.hatch.WirelessBeamlineUtil;
import com.science.gtnl.common.machine.hatch.WirelessBeamlineInputHatch;
import com.science.gtnl.common.machine.hatch.WirelessBeamlineOutputHatch;
import com.science.gtnl.common.machine.hatch.WirelessBeamlineInputHatch.Endpoint;
import gregtech.common.tileentities.machines.multi.beamcrafting.MTEHatchAdvancedOutputBeamline;
import gregtech.common.tileentities.machines.multi.beamcrafting.MTEBeamMultiBase.FundamentalForce;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.DimensionManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/** Beam rate is per second. Deliver at most one paid pulse per 20 ticks, divided across live exits. */
public final class BeamTransport {
    static final Particle YAZI = Particle.valueOf("BOUND_YAZI");
    static final int CAPACITY = 65_536;
    final List<MTEHatchInputBeamline> inputs = new ArrayList<>();
    final List<MTEHatchOutputBeamline> outputs = new ArrayList<>();
    int stock;

    void clear() { inputs.clear(); outputs.clear(); }

    public static void expire(MTEHatchInputBeamline input, BeamLinePacket next) {
        if (next==null && input.dataPacket!=null && input.dataPacket.getContent().getParticle()==YAZI) return;
        input.setContents(next);
    }

    private static int take(MTEHatchInputBeamline hatch, int space) {
        if (hatch.dataPacket == null || space <= 0) return 0;
        BeamInformation info = hatch.dataPacket.getContent();
        if (info.getParticle() != YAZI || info.getRate() <= 0) return 0;
        int amount = Math.min(space, info.getRate());
        // Wireless inputs reject non-null external writes. Split the local balance directly.
        if (amount == info.getRate()) hatch.setContents(null);
        else hatch.dataPacket = copy(info, info.getRate() - amount);
        hatch.func_70296_d();
        return amount;
    }

    int collect() {
        int before = stock;
        for (MTEHatchInputBeamline input : inputs) {
            if (stock >= CAPACITY) break;
            if (input.isValid() && input.getBaseMetaTileEntity().getMetaTileEntity() == input)
                stock += take(input, CAPACITY - stock);
        }
        return stock - before;
    }

    private static BeamLinePacket copy(BeamInformation info, int rate) {
        if (rate <= 0) return null;
        return new BeamLinePacket(new BeamInformation(info.getEnergy(), rate, info.getParticleId(), info.getFocus()));
    }

    // GT renews rate signals without waiting. A paid pulse must leave the previous exit first.
    public static BeamInformation checkExits(BeamInformation next, List<MTEHatchOutputBeamline> exits) {
        for (MTEHatchOutputBeamline output : exits) {
            if (output.dataPacket != null && output.dataPacket.getContent().getParticle() == YAZI) return null;
        }
        return next;
    }

    public static void moveNative(MTEHatchBeamlineConnector hatch, IGregTechTileEntity base) {
        if (!(hatch instanceof MTEHatchOutputBeamline) || hatch.dataPacket == null) {
            hatch.moveAround(base);
            return;
        }
        MTEHatchOutputBeamline output = (MTEHatchOutputBeamline)hatch;
        BeamLinePacket packet = hatch.dataPacket;
        Particle particle = packet.getContent().getParticle();
        if (particle != YAZI && !wireless(output)) {
            // GTNL also routes normal signals through mirrors. Never renew one over a paid balance.
            MTEHatchInputBeamline input = Loader.isModLoaded("sciencenotleisure") ? Leisure.mirrors(base) : null;
            if (input == null) input = straight(output, particle, true);
            if (input != null && finite(input)) {
                hatch.dataPacket = null;
                return;
            }
            hatch.moveAround(base);
            return;
        }
        MTEHatchInputBeamline receiver = route(output, particle);
        if (receiver == null) {
            if (particle != YAZI) hatch.dataPacket = null;
            return;
        }
        if (!deliver(output, receiver, packet) && particle == YAZI) hatch.dataPacket = packet;
        hatch.func_70296_d();
    }

    public static void saveFinite(MTEHatchBeamlineConnector hatch, NBTTagCompound tag) {
        if (finite(hatch)) tag.func_74782_a("erulPsi", hatch.dataPacket.toNbt());
        else tag.func_82580_o("erulPsi");
    }

    public static void loadFinite(MTEHatchBeamlineConnector hatch, NBTTagCompound tag) {
        if (!tag.func_74764_b("erulPsi")) return;
        BeamLinePacket packet = new BeamLinePacket(tag.func_74775_l("erulPsi"));
        if (packet.getContent().getParticle() == YAZI) hatch.dataPacket = packet;
    }

    private static boolean finite(MTEHatchBeamlineConnector hatch) {
        return hatch.dataPacket != null && hatch.dataPacket.getContent().getParticle() == YAZI;
    }

    public static void resetOutput(MTEHatchOutputBeamline output, BeamLinePacket next) {
        if (!finite(output)) output.dataPacket = next;
    }

    void addOutput(MTEHatchOutputBeamline output) {
        if (outputs.contains(output)) return;
        if (output instanceof MTEHatchAdvancedOutputBeamline) {
            MTEHatchAdvancedOutputBeamline filter = (MTEHatchAdvancedOutputBeamline)output;
            filter.setInitialParticleList(java.util.Arrays.asList(Particle.values()), FundamentalForce.All);
            for (Particle particle : Particle.values()) filter.getParticleMap().putIfAbsent(particle, false);
        }
        outputs.add(output);
    }

    private static boolean wireless(MTEHatchOutputBeamline output) {
        return Loader.isModLoaded("sciencenotleisure") && Leisure.output(output)
            || Loader.isModLoaded("MessTech") && Mess.output(output);
    }

    private static MTEHatchInputBeamline destination(MTEHatchOutputBeamline output) {
        if (Loader.isModLoaded("sciencenotleisure") && Leisure.output(output)) return Leisure.destination(output);
        return Loader.isModLoaded("MessTech") && Mess.output(output) ? Mess.destination(output) : null;
    }

    private static final class Leisure {
        static boolean output(MTEHatchOutputBeamline output) { return output instanceof WirelessBeamlineOutputHatch; }
        static MTEHatchInputBeamline mirrors(IGregTechTileEntity base) {
            return com.science.gtnl.common.machine.hatch.BeamlinePipeMirror.findInputAlongMirrors(base);
        }
        static MTEHatchInputBeamline destination(MTEHatchOutputBeamline output) {
            WirelessBeamlineOutputHatch source = (WirelessBeamlineOutputHatch)output;
            Endpoint target = cpw.mods.fml.relauncher.ReflectionHelper.getPrivateValue(
                WirelessBeamlineOutputHatch.class, source, "target");
            if (target == null) return null;
            World world = DimensionManager.getWorld(target.dimension());
            if (world == null || !world.func_72899_e(target.x(), target.y(), target.z())) return null;
            Object part = target.resolve();
            if (!(part instanceof WirelessBeamlineInputHatch)) return null;
            WirelessBeamlineInputHatch input = (WirelessBeamlineInputHatch)part;
            return input.isValid() && target.equals(input.getEndpoint()) && input.isLinkedFrom(source.getEndpoint()) ? input : null;
        }
    }

    private static final class Mess {
        static boolean output(MTEHatchOutputBeamline output) {
            return output instanceof MTWirelessBeamlineOutput || output instanceof MTWirelessBeamlineAdvancedOutput;
        }
        static MTEHatchInputBeamline destination(MTEHatchOutputBeamline output) {
            WirelessBeamlineUtil.Target target = WirelessBeamlineUtil.linkTargetOf(output);
            if (target == null) return null;
            World world = WirelessBeamlineUtil.worldOf(target.dimension);
            if (world == null || !world.func_72899_e(target.x, target.y, target.z)
                    || WirelessBeamlineUtil.evaluateOutput(output, target) != WirelessBeamlineUtil.LinkState.LINKED) return null;
            return WirelessBeamlineUtil.asInput(WirelessBeamlineUtil.resolve(target));
        }
    }

    private static boolean deliver(MTEHatchOutputBeamline output, MTEHatchInputBeamline receiver, BeamLinePacket packet) {
        BeamLinePacket previous = receiver.dataPacket;
        if (previous != null && (finite(receiver) || packet.getContent().getParticle() == YAZI)) return false;
        output.dataPacket = packet;
        try {
            output.moveAround(output.getBaseMetaTileEntity());
            BeamLinePacket received = receiver.dataPacket;
            if (received == previous) return false;
            if (received == null || !received.getContent().isEqual(packet.getContent())) {
                receiver.dataPacket = previous;
                return false;
            }
            receiver.func_70296_d();
            return true;
        } finally {
            output.dataPacket = null;
        }
    }

    public static void settleNative(List<MTEHatchInputBeamline> in, List<MTEHatchOutputBeamline> out) {
        if (in.isEmpty()) return;
        // The successful recipe consumed the first input even when a synchrotron emitted photons.
        int paid = take(in.get(0), Integer.MAX_VALUE);
        if (out.isEmpty() || out.get(0).dataPacket == null) return;
        BeamInformation info = out.get(0).dataPacket.getContent();
        if (info.getParticle() != YAZI) return;
        int remaining = Math.min(info.getRate(), paid);
        for (int i = 0; i < out.size(); i++) {
            int share = remaining / (out.size() - i);
            out.get(i).dataPacket = copy(info, share);
            remaining -= share;
        }
    }

    // Match GT's straight path and length limit, without forcing chunk loads or overwriting an unread packet.
    private static MTEHatchInputBeamline route(MTEHatchOutputBeamline output, Particle particle) {
        if (!output.isValid() || output.getBaseMetaTileEntity().getMetaTileEntity() != output) return null;
        if (output instanceof MTEHatchAdvancedOutputBeamline) {
            java.util.Map<Particle, Boolean> filter = ((MTEHatchAdvancedOutputBeamline)output).getParticleMap();
            if (!filter.isEmpty() && !Boolean.TRUE.equals(filter.get(particle))) return null;
        }
        if (wireless(output)) {
            MTEHatchInputBeamline input = destination(output);
            if (input == null || !input.isValid()) return null;
            return input.dataPacket == null || particle != YAZI && input.dataPacket.getContent().getParticle() == particle ? input : null;
        }
        return straight(output, particle, false);
    }

    private static MTEHatchInputBeamline straight(MTEHatchOutputBeamline output, Particle particle, boolean inspect) {
        IGregTechTileEntity b = output.getBaseMetaTileEntity();
        ForgeDirection f = b.getFrontFacing();
        World w = b.getWorld();
        for (int i = 1; i <= 129; i++) {
            int x = b.getXCoord()+i*f.offsetX, y = b.getYCoord()+i*f.offsetY, z = b.getZCoord()+i*f.offsetZ;
            if (!w.func_72899_e(x,y,z)) return null;
            TileEntity tile = w.func_147438_o(x,y,z);
            if (!(tile instanceof IGregTechTileEntity) || tile.func_145837_r()) return null;
            Object part = ((IGregTechTileEntity)tile).getMetaTileEntity();
            if (part instanceof MTEHatchInputBeamline) {
                MTEHatchInputBeamline input = (MTEHatchInputBeamline)part;
                if (!input.isValid() || !input.canConnect(f.getOpposite())) return null;
                // Standard GT rates are renewed; finite Ψ pulses must first be consumed.
                if (!inspect && input.dataPacket != null && (particle == YAZI || input.dataPacket.getContent().getParticle() != particle)) return null;
                return input;
            }
            if (!(part instanceof MTEBeamlinePipe) || !((MTEBeamlinePipe)part).isDataInputFacing(f.getOpposite())) return null;
        }
        return null;
    }

    boolean ready(Particle particle) {
        for (MTEHatchOutputBeamline output : outputs) if (output.dataPacket == null && route(output, particle) != null) return true;
        return false;
    }

    int send(Particle particle, int amount, float energy) {
        List<MTEHatchOutputBeamline> open = new ArrayList<>();
        List<MTEHatchInputBeamline> receivers = new ArrayList<>();
        for (MTEHatchOutputBeamline hatch : outputs) {
            if (hatch.dataPacket != null) continue;
            MTEHatchInputBeamline receiver = route(hatch, particle);
            if (receiver == null || receivers.contains(receiver)) continue;
            open.add(hatch);
            receivers.add(receiver);
        }
        int remaining = amount;
        for (int i = 0; i < open.size() && remaining > 0; i++) {
            MTEHatchOutputBeamline hatch = open.get(i);
            MTEHatchInputBeamline receiver = receivers.get(i);
            int share = 1 + (remaining-1)/(open.size()-i);
            BeamLinePacket packet = new BeamLinePacket(new BeamInformation(energy, share, particle.getId(), 100f));
            if (deliver(hatch, receiver, packet)) remaining -= share;
        }
        return amount - remaining;
    }
}
