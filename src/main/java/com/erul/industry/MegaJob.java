package com.erul.industry;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.util.GTRecipe;
import gregtech.common.tileentities.machines.IDualInputHatch;
import gtnhlanth.common.beamline.BeamInformation;
import gtnhlanth.common.hatch.MTEHatchInputBeamline;
import gtnhlanth.common.tileentity.recipe.beamline.TargetChamberMetadata;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidStack;

/** A committed job needs neither a live order token nor a recipe lookup to resume. */
final class MegaJob {
    enum State {
        IDLE, STRUCTURE, UNLOADED, NEED_ENERGY, NEED_INPUT, NEED_OUTPUT, OFF, OWNER,
        VOLTAGE, GRAVITY, CLEAN, PRECISION, HEAT, UNSUPPORTED, BEAM, RATE, GRID, IGNITION,
        CAP, STOCK, DELIVERY, RUNNING, COMPLETE, TRANSACTION, MASK, ORIGIN, RESEARCH, AUXILIARY, CHOOSE
    }

    /** A mirror is a route to one ledger. Its coordinates alone cannot authorize a return. */
    static final class Origin {
        final int[] position;
        final String identity;

        private Origin(int[] position, String identity) {
            this.position = position;
            this.identity = identity;
        }

        static Origin capture(IDualInputHatch hatch) {
            if (!(hatch instanceof JingweiHatch) || !MegaIndustry.live(hatch)) return null;
            Jingwei ledger = ((JingweiHatch) hatch).master();
            if (ledger == null || !ledger.live() || ledger.identity.isEmpty()) return null;
            IGregTechTileEntity base = hatch.getBaseMetaTileEntity();
            return new Origin(new int[]{base.getXCoord(), base.getYCoord(), base.getZCoord(),
                base.getWorld().field_73011_w.field_76574_g}, ledger.identity);
        }

        boolean known() { return position.length == 4 && !identity.isEmpty(); }

        FactoryPort resolve(MegaIndustry machine) {
            // Earlier coordinate-only records must stay bound and pending, never become local output.
            if (!known()) return null;
            for (IDualInputHatch hatch : machine.mDualInputHatches) {
                if (!(hatch instanceof JingweiHatch)) continue;
                IGregTechTileEntity base = hatch.getBaseMetaTileEntity();
                if (base == null || base.getXCoord() != position[0] || base.getYCoord() != position[1]
                        || base.getZCoord() != position[2] || !MegaIndustry.live(hatch)
                        || base.getWorld().field_73011_w.field_76574_g != position[3]) continue;
                Jingwei ledger = ((JingweiHatch) hatch).master();
                // Return through the verified master itself, avoiding a second mirror lookup during transfer.
                if (ledger != null && ledger.live() && identity.equals(ledger.identity)) return ledger;
            }
            return null;
        }
    }

    static final class Beam {
        final int particle;
        // Twentieths of a particle. One batch shares a beam, never multiply by lane speed or parallel.
        // -1 is a pre-0.23 job whose only remaining exposure record is the saved tick count.
        long remaining;
        int rate;

        Beam(TargetChamberMetadata metadata) {
            particle = metadata.particleID;
            remaining = 20L * metadata.amount;
        }

        boolean accepts(MTEHatchInputBeamline hatch) {
            if (!hatch.isValid() || hatch.dataPacket == null) return false;
            BeamInformation info = hatch.dataPacket.getContent();
            return info != null && info.getParticleId() == particle && info.getRate() > 0;
        }

        void collect(int flux) {
            rate = flux;
            if (remaining > 0) remaining = Math.max(0, remaining - flux);
        }

        Beam(NBTTagCompound tag) {
            particle = tag.func_74762_e("particle");
            remaining = tag.func_74764_b("fluxLeft") ? tag.func_74763_f("fluxLeft") : -1;
        }

        void save(NBTTagCompound tag) {
            tag.func_74768_a("particle", particle);
            tag.func_74772_a("fluxLeft", remaining);
        }
    }

    String input = "";
    final long key, duration, ignition;
    int stage;
    final int count, voltage;
    final BigInteger power, prepaid;
    final String table, name;
    final Beam beam;
    final List<MegaProduct> products;
    final Origin origin;
    final ItemStack tool;
    final BioProcesses.Condition bio;
    final boolean lowGravity;
    // Peak applies to the first highTicks ticks. Old jobs keep their original constant rate.
    long progress, highTicks;

    BigInteger nextPower() {
        if (progress >= duration) return BigInteger.ZERO;
        return progress < highTicks ? power : power.subtract(BigInteger.ONE);
    }
    State state = State.RUNNING;

    MegaJob(long key, int stage, int count, GTRecipe recipe, BigInteger power, long ignition,
            long duration, Beam beam, Origin origin, BigInteger prepaid, gregtech.api.recipe.RecipeMap<?> map) {
        this.prepaid = prepaid;
        this.table = map.unlocalizedName;
        this.name = MegaStages.title(map);
        this.key = key;
        this.stage = stage;
        this.count = count;
        GTRecipe original = MegaChemistry.original(recipe);
        this.voltage = Math.max(recipe.mEUt, original.mEUt);
        this.duration = duration;
        this.power = power;
        highTicks = duration;
        this.ignition = ignition;
        this.beam = beam;
        this.origin = origin;
        this.lowGravity = requiresLowGravity(original);
        this.bio = BioProcesses.condition(map, recipe);
        this.tool = map == MegaChemistry.QUANTUM ? MegaChemistry.catalyst(recipe) : null;
        this.products = MegaProduct.roll(recipe, count);
    }

    static boolean requiresLowGravity(GTRecipe recipe) {
        return recipe.mSpecialValue == -100 || recipe.mSpecialValue == -300
            || recipe.getMetadataOrDefault(gregtech.api.util.GTRecipeConstants.LOW_GRAVITY, false);
    }

    // Include zero-size moulds, lenses and configuration circuits. Input-only grouping would merge distinct jobs.
    static long key(int stage, GTRecipe recipe) {
        long h = (stage + 1L) * 1000003 + recipe.mEUt;
        h = 1000003 * h + recipe.mDuration;
        h = 1000003 * h + recipe.mSpecialValue;
        h = items(h, recipe.mInputs);
        h = items(h, recipe.mOutputs);
        h = fluids(h, recipe.mFluidInputs);
        if (recipe.mSpecialItems instanceof ItemStack) h = items(h, new ItemStack[]{(ItemStack) recipe.mSpecialItems});
        return fluids(h, recipe.mFluidOutputs);
    }

    private static long items(long h, ItemStack[] stacks) {
        h = h * 1000003 + stacks.length;
        for (ItemStack s : stacks) if (s != null) {
            h = h * 1000003 + Item.func_150891_b(s.func_77973_b());
            h = h * 1000003 + s.func_77960_j();
            h = h * 1000003 + s.field_77994_a;
            if (s.func_77978_p() != null) h = h * 1000003 + s.func_77978_p().hashCode();
        }
        return h;
    }

    private static long fluids(long h, FluidStack[] stacks) {
        h = h * 1000003 + stacks.length;
        for (FluidStack f : stacks) if (f != null) {
            h = h * 1000003 + f.getFluid().getName().hashCode();
            h = h * 1000003 + f.amount;
            if (f.tag != null) h = h * 1000003 + f.tag.hashCode();
        }
        return h;
    }

    boolean completed() { return progress >= duration && (beam == null || beam.remaining <= 0); }

    void advance(MTEHatchInputBeamline input) {
        state = State.RUNNING;
        if (input != null) beam.collect(input.dataPacket.getContent().getRate());
        if (progress < duration) progress++;
    }

    boolean deliver(MegaIndustry machine) {
        state = State.COMPLETE;
        boolean changed = false;
        for (MegaProduct product : products) {
            if (product.left == 0) continue;
            long before = product.left;
            if (origin == null) product.sendLocal(machine, false);
            else {
                FactoryPort ledger = origin.resolve(machine);
                if (ledger == null) {
                    state = State.ORIGIN;
                    break;
                }
                product.returnTo(ledger);
            }
            if (product.left > 0) state = State.DELIVERY;
            if (product.left != before) changed = true;
        }
        if (changed && state != State.COMPLETE) machine.func_70296_d();
        return state == State.COMPLETE;
    }

    MegaProduct first() {
        for (MegaProduct product : products) if (product.left > 0) return product;
        return products.isEmpty() ? null : products.get(0);
    }

    NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.func_74772_a("key", key);
        if (!input.isEmpty()) tag.func_74778_a("socket",input);
        tag.func_74768_a("stage", stage);
        tag.func_74778_a("table", table);
        tag.func_74778_a("title", name);
        if (prepaid.signum() > 0) tag.func_74773_a("prepaid", prepaid.toByteArray());
        tag.func_74768_a("count", count);
        tag.func_74768_a("voltage", voltage);
        tag.func_74772_a("duration", duration);
        tag.func_74772_a("progress", progress);
        tag.func_74772_a("peakTicks", highTicks);
        tag.func_74772_a("ignition", ignition);
        tag.func_74773_a("power", power.toByteArray());
        if (origin != null) {
            tag.func_74783_a("origin", origin.position.clone());
            tag.func_74778_a("ledger", origin.identity);
        }
        if (tool != null) tag.func_74782_a("reservedTool", tool.func_77955_b(new NBTTagCompound()));
        if (bio != null) tag.func_74782_a("bio", bio.save());
        if (lowGravity) tag.func_74757_a("lowGravity", true);
        if (beam != null) beam.save(tag);
        NBTTagList list = new NBTTagList();
        for (MegaProduct product : products) if (product.left > 0) list.func_74742_a(product.save());
        tag.func_74782_a("remaining", list);
        return tag;
    }

    private MegaJob(NBTTagCompound tag, BigInteger power, MegaIndustry machine) {
        byte[] paid = tag.func_74770_j("prepaid");
        prepaid = paid.length == 0 ? BigInteger.ZERO : new BigInteger(paid);
        this.power = power;
        key = tag.func_74763_f("key");
        input = tag.func_74779_i("socket");
        int old = tag.func_74762_e("stage");
        if (tag.func_74764_b("table")) {
            table = tag.func_74779_i("table");
            name = tag.func_74779_i("title");
            int index = -1;
            for (int i = 0; i < machine.maps.length; i++)
                if (machine.maps[i].unlocalizedName.equals(table)) { index = i; break; }
            stage = index;
        } else if (machine.kind == MegaLayout.Kind.STAR && (old == 2 || old == 3)) {
            stage = -1;
            table = "legacy.star." + old;
            name = old == 2 ? "电路组装（旧）" : "精密组装（旧）";
        } else {
            table = MegaStages.legacy(machine.kind, old);
            int index = -1;
            for (int i = 0; i < machine.maps.length; i++)
                if (machine.maps[i].unlocalizedName.equals(table)) { index = i; break; }
            stage = index;
            name = stage < 0 ? "旧工段" : machine.stage(stage);
        }
        count = tag.func_74762_e("count");
        voltage = tag.func_74762_e("voltage");
        duration = tag.func_74763_f("duration");
        progress = tag.func_74763_f("progress");
        highTicks = tag.func_74764_b("peakTicks") ? tag.func_74763_f("peakTicks") : duration;
        ignition = tag.func_74763_f("ignition");
        origin = tag.func_74764_b("origin") || tag.func_74764_b("ledger")
            ? new Origin(tag.func_74759_k("origin").clone(), tag.func_74779_i("ledger")) : null;
        tool = tag.func_74764_b("reservedTool") ? ItemStack.func_77949_a(tag.func_74775_l("reservedTool")) : null;
        bio = tag.func_74764_b("bio") ? BioProcesses.Condition.read(tag.func_74775_l("bio")) : null;
        lowGravity = tag.func_74767_n("lowGravity");
        beam = tag.func_74764_b("particle") ? new Beam(tag) : null;
        products = new ArrayList<>();
        NBTTagList list = tag.func_150295_c("remaining", 10);
        for (int i = 0; i < list.func_74745_c(); i++) {
            MegaProduct product = MegaProduct.load(list.func_150305_b(i));
            if (product != null) products.add(product);
        }
    }

    static MegaJob load(NBTTagCompound tag, MegaIndustry machine) {
        byte[] bytes = tag.func_74770_j("power");
        if (bytes.length == 0) return null;
        MegaJob job = new MegaJob(tag, new BigInteger(bytes), machine);
        if (job.highTicks <= 0 || job.highTicks > job.duration || job.count <= 0 || job.duration < 1 || job.progress < 0 || job.voltage <= 0
                || job.prepaid.signum() < 0 || job.power.signum() < 0
                || (job.power.signum() == 0) != (job.prepaid.signum() > 0)) return null;
        return job;
    }
}
