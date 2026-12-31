package com.erul.industry;

import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import goodgenerator.loader.Loaders;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import static gregtech.api.enums.ItemList.*;

/** Authoritative on the team record, read-only on the controller. */
public final class FactoryUpgrades {
    public interface Host {
        FactoryUpgrades upgrades();
    }

    static final int GUI = 8;
    private static final String TAG = "erul.factory.upgrades";
    static final int RANKS = 5;
    static final String[] RANK = {"Ⅰ", "Ⅱ", "Ⅲ", "Ⅳ", "Ⅴ"};
    private static final String[] MATERIAL = {"Z-3", "维恩", "铎恩", "奈瑟", "弥尔", "赫利昂"};

    enum Branch {
        ARRAY("并行", new int[]{65536, 1048576, 16777216, 268435456, Integer.MAX_VALUE},
            OrePrefixes.gearGt, Robot_Arm_UIV, Robot_Arm_UMV, Robot_Arm_UXV),
        JOBS("跨并行", new int[]{8, 16, 32, 64, 128},
            OrePrefixes.ring, Sensor_UIV, Sensor_UMV, Sensor_UXV),
        SPEED("加速", new int[]{4, 6, 10, 18, 32},
            OrePrefixes.rotor, Electric_Motor_UIV, Electric_Motor_UMV, Electric_Motor_UXV),
        // GT field generators consume circuits one tier above their own. Index these
        // by the required circuit (UMV/UXV/MAX) and use a same-tier emitter at UIV.
        POWER("能耗", new int[]{100, 85, 70, 55, 40},
            OrePrefixes.plate, Emitter_UIV, Field_Generator_UIV, Field_Generator_UMV, Field_Generator_UXV);

        static final Branch[] ALL = values();
        final String title;
        final int[] values;
        final OrePrefixes shape;
        final ItemList[] parts;

        Branch(String title, int[] values, OrePrefixes shape, ItemList... parts) {
            this.title = title;
            this.values = values;
            this.shape = shape;
            this.parts = parts;
        }

        String effect(int rank) {
            int n = values[rank - 1];
            switch (this) {
                case ARRAY: return String.format(java.util.Locale.ROOT, "%,d", n);
                case JOBS: return Integer.toString(n);
                case SPEED: return n + "×";
                default: return n + "%";
            }
        }
    }

    // One root with four tracks. The ID names the exact destination, so a repeated packet
    // can never buy the next node, even with multiple viewers of the same controller.
    static final int NODES = Branch.ALL.length * (RANKS - 1);
    static final class Node {
        final Branch branch;
        final int rank;
        final int id;

        Node(int id) {
            if (id < 0 || id >= NODES) throw new IllegalArgumentException("Unknown factory upgrade " + id);
            this.id = id;
            branch = Branch.ALL[id / (RANKS - 1)];
            rank = 2 + id % (RANKS - 1);
        }

        String name() { return branch.title + " " + RANK[rank - 1]; }

        // Wrap metadata is the GT circuit tier. Every pack already represents 16 circuits.
        private static final int[] WRAPS = {256, 768, 2048, 4096};
        private static final int[] PARTS = {128, 384, 1024, 2048};
        private static final int[] ALLOYS = {256, 768, 2048, 4096};
        private static final int[] FITTING_SCALE = {16, 24, 48, 64};

        // A quote is an in-memory count only. GT and ore dictionary lookups always
        // request a single item. Never write the bill into an inventory slot or NBT.
        private static ItemStack quote(ItemStack unit, int count) {
            ItemStack bill = unit.func_77946_l();
            bill.field_77994_a = count;
            return bill;
        }

        private ItemStack fitting(ItemStack unit, int baseCount) {
            return quote(unit, baseCount * FITTING_SCALE[rank - 2]);
        }

        // Even the first coupled alloy needs an open rift (UMV). A UIV start must
        // work from the UV inducer and ordinary GT equipment alone.
        private int alloyGrade(MegaLayout.Kind kind) {
            if (rank == 2 && kind != MegaLayout.Kind.SKY) return 0;
            if (rank == 3 && branch == Branch.ARRAY) return 1;
            if (rank == 3 && branch == Branch.JOBS) return 2;
            return rank;
        }

        String materialName(MegaLayout.Kind kind) { return MATERIAL[alloyGrade(kind)]; }

        ItemStack[] cost(MegaLayout.Kind kind) {
            int stage = rank - 2;
            // The fusion array starts at UMV. Its first expansion stays at that tier.
            int tier = kind == MegaLayout.Kind.SKY && stage == 0 ? 12 : 11 + stage;
            ItemStack circuits = new ItemStack(Loaders.circuitWrap, 1, tier);
            ItemStack component = branch.parts[Math.min(tier - 11, branch.parts.length - 1)].get(1);
            int grade = alloyGrade(kind);
            ItemStack alloy = grade == 0 ? DeepSpace.part(3, branch.shape, 1)
                : DeepSpace.COUPLED[grade - 1].stack(branch.shape, 1);
            return new ItemStack[]{quote(circuits, WRAPS[stage]), quote(component, PARTS[stage]),
                quote(alloy, ALLOYS[stage]), fitting(kind)};
        }

        // Keep exactly four bill lines. No machine needs its own controller, insert or gated recipe.
        private ItemStack fitting(MegaLayout.Kind kind) {
            switch (rank) {
                case 2: return starter(kind);
                case 3: return chamber(kind);
                case 4: return reinforcement(kind);
                case 5: return stellar(kind);
                default: throw new AssertionError(rank);
            }
        }

        private ItemStack starter(MegaLayout.Kind kind) {
            if (branch != Branch.ARRAY) return fitting(IndustryMetals.yarong(OrePrefixes.frameGt, 1), 2);
            switch (kind) {
                case NIGHT: return fitting(Machine_Multi_VacuumFreezer.get(1), 2);
                case STAR: return fitting(Machine_Multi_IndustrialLaserEngraver.get(1), 1);
                case SKY: return fitting(FusionComputer_UV.get(1), 2);
                case WORKS: return fitting(Machine_Multi_Assemblyline.get(1), 1);
                case MATTER: return fitting(Machine_Multi_LargeChemicalReactor.get(1), 2);
                case MAGIC: return fitting(EdenRecipes.stack(Industry.Part.RITUAL_CONDUIT, 1), 4);
                default: throw new AssertionError(kind);
            }
        }

        // Rank III fusion needs a Godforge shaping module (including UXV circuits
        // upstream) even though the wrap and shaping recipe tiers are UMV.
        private ItemStack chamber(MegaLayout.Kind kind) {
            if (kind == MegaLayout.Kind.SKY) {
                switch (branch) {
                    case ARRAY: return fitting(IndustryMetals.vessel(1), 4);
                    case JOBS: return fitting(Casing_Fusion_Coil.get(1), 32);
                    case SPEED: return fitting(IndustryMetals.starPlate(1), 16);
                    case POWER: return fitting(IndustryMetals.lining(1), 8);
                    default: throw new AssertionError(branch);
                }
            }
            int units = kind == MegaLayout.Kind.NIGHT ? 4 : kind == MegaLayout.Kind.MATTER ? 6 : 8;
            if (branch == Branch.ARRAY) return fitting(Hull_UMV.get(1), units);
            if (branch == Branch.JOBS) return fitting(EdenRecipes.stack(Industry.Part.BLOODSTEEL_CIRCUIT_UMV, 1), units);
            boolean speed = branch == Branch.SPEED;
            switch (kind) {
                case NIGHT: return speed ? fitting(Conveyor_Module_UMV.get(1), 4) : fitting(Electric_Pump_UMV.get(1), 8);
                case STAR: return speed ? fitting(Robot_Arm_UMV.get(1), 16) : fitting(Emitter_UMV.get(1), 16);
                case WORKS: return speed ? fitting(Conveyor_Module_UMV.get(1), 16) : fitting(Robot_Arm_UMV.get(1), 16);
                case MATTER: return speed ? fitting(Electric_Pump_UMV.get(1), 24) : fitting(Emitter_UMV.get(1), 12);
                case MAGIC: return speed ? fitting(Emitter_UMV.get(1), 16) : fitting(Electric_Pump_UMV.get(1), 8);
                default: throw new AssertionError(kind);
            }
        }

        private ItemStack reinforcement(MegaLayout.Kind kind) {
            if (kind == MegaLayout.Kind.SKY) {
                switch (branch) {
                    case ARRAY: return fitting(Hull_UXV.get(1), 4);
                    case JOBS: return fitting(EdenRecipes.stack(Industry.Part.BLOODSTEEL_CIRCUIT_UXV, 1), 8);
                    case SPEED: return fitting(Electric_Pump_UXV.get(1), 16);
                    case POWER: return fitting(Emitter_UXV.get(1), 8);
                    default: throw new AssertionError(branch);
                }
            }
            if (branch == Branch.ARRAY) {
                int frames = kind == MegaLayout.Kind.NIGHT ? 16 : kind == MegaLayout.Kind.MATTER ? 24 : 32;
                return fitting(IndustryMetals.yarong(OrePrefixes.frameGt, 1), frames);
            }
            if (branch == Branch.JOBS) return fitting(EdenRecipes.stack(Industry.Part.BLOODSTEEL_CIRCUIT_UXV, 1), 4);
            if (branch == Branch.SPEED) {
                switch (kind) {
                    case NIGHT: return fitting(DeepSpace.COUPLED[1].stack(OrePrefixes.ring, 1), 16);
                    case STAR: return fitting(DeepSpace.COUPLED[3].stack(OrePrefixes.stickLong, 1), 16);
                    case WORKS: return fitting(DeepSpace.COUPLED[2].stack(OrePrefixes.stickLong, 1), 32);
                    case MATTER: return fitting(Casing_Pipe_SpaceTime.get(1), 6);
                    case MAGIC: return fitting(DeepSpace.COUPLED[3].stack(OrePrefixes.plate, 1), 16);
                    default: throw new AssertionError(kind);
                }
            }
            switch (kind) {
                case NIGHT: return fitting(IndustryMetals.lining(1), 4);
                case STAR: return fitting(IndustryMetals.starPlate(1), 16);
                case WORKS: return fitting(IndustryMetals.lining(1), 6);
                // Only installed coils determine the heat limit.
                case MATTER: return fitting(IndustryMetals.vessel(1), 6);
                case MAGIC: return fitting(IndustryMetals.starPlate(1), 24);
                default: throw new AssertionError(kind);
            }
        }

        private ItemStack stellar(MegaLayout.Kind kind) {
            // Base fitting counts below are scaled once for the destination rank.
            boolean bearing;
            switch (kind) {
                case NIGHT: case SKY: bearing = branch == Branch.SPEED; break;
                case STAR: bearing = branch == Branch.JOBS; break;
                case WORKS: bearing = branch == Branch.ARRAY || branch == Branch.SPEED; break;
                case MATTER: bearing = branch == Branch.ARRAY; break;
                case MAGIC: bearing = branch == Branch.POWER; break;
                default: throw new AssertionError(kind);
            }
            if (bearing) return fitting(IndustryMetals.bearing(1), 4);
            return fitting(IndustryMetals.gravityRing(1), kind == MegaLayout.Kind.SKY ? 16 : 8);
        }
    }

    private final int[] level = {1, 1, 1, 1};
    int level(Branch branch) { return level[branch.ordinal()]; }
    private int value(Branch branch) { return branch.values[level(branch) - 1]; }
    public int tier() { return level(Branch.ARRAY); }
    public int parallel() { return value(Branch.ARRAY); }
    public int lanes() { return value(Branch.JOBS); }
    public int speed() { return value(Branch.SPEED); }
    public int percent() { return value(Branch.POWER); }

    String requirement(Node node) {
        if (level(node.branch) >= node.rank) return "已完成";
        if (level(node.branch) + 1 < node.rank) return node.branch.title + " " + RANK[node.rank - 2];
        if (node.branch == Branch.ARRAY) return null;
        if (tier() < node.rank) return Branch.ARRAY.title + " " + RANK[node.rank - 1];
        if (node.branch == Branch.POWER && level(Branch.SPEED) < node.rank) {
            return Branch.SPEED.title + " " + RANK[node.rank - 1];
        }
        return null;
    }

    void advance(Node node) { level[node.branch.ordinal()] = node.rank; }

    // Keep the original legacy payload separate from the live view until an owner is known.
    private int pending;

    void resetView() { unpack(0); }

    boolean importInto(FactoryUpgrades shared) {
        if (pending == 0) return false;
        for (int i = 0; i < level.length; i++)
            shared.level[i] = Math.max(shared.level[i], (pending >>> (3 * i)) & 7);
        pending = 0;
        return true;
    }

    public boolean open(IGregTechTileEntity base, EntityPlayer player) {
        if (base.isServerSide() && base.func_70300_a(player)) {
            FMLNetworkHandler.openGui(player, Industry.instance, GUI, base.getWorld(),
                base.getXCoord(), base.getYCoord(), base.getZCoord());
        }
        return true;
    }

    public void save(NBTTagCompound tag) {
        if (pending == 0) {
            tag.func_82580_o(TAG);
            return;
        }
        NBTTagCompound progress = new NBTTagCompound();
        for (Branch branch : Branch.ALL) progress.func_74768_a(branch.name(), (pending >>> (branch.ordinal() * 3)) & 7);
        tag.func_74782_a(TAG, progress);
    }

    public void load(NBTTagCompound tag) {
        readRanks(tag.func_74775_l(TAG));
        pending = tag.func_74764_b(TAG) ? packed() : 0;
    }

    private void readRanks(NBTTagCompound progress) {
        for (Branch branch : Branch.ALL) {
            int maximum = branch == Branch.ARRAY ? RANKS : tier();
            if (branch == Branch.POWER) maximum = level(Branch.SPEED);
            level[branch.ordinal()] = Math.max(1, Math.min(maximum, progress.func_74762_e(branch.name())));
        }
    }

    void writeTeam(NBTTagCompound tag) {
        for (Branch branch : Branch.ALL) tag.func_74768_a(branch.name(), level(branch));
    }

    void readTeam(NBTTagCompound tag) {
        readRanks(tag);
    }

    int packed() {
        int bits = 0;
        for (Branch branch : Branch.ALL) bits |= level(branch) << (3 * branch.ordinal());
        return bits;
    }

    void unpack(int bits) {
        for (Branch branch : Branch.ALL) {
            int rank = (bits >>> (3 * branch.ordinal())) & 7;
            level[branch.ordinal()] = Math.max(1, Math.min(RANKS, rank));
        }
    }
}
