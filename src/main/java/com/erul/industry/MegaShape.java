package com.erul.industry;

import static com.erul.industry.SubspaceBlocks.Part.*;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.*;
import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;

import com.erul.industry.MegaLayout.Kind;
import com.erul.industry.SubspaceBlocks.Part;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import gregtech.api.casing.Casings;
import gregtech.api.interfaces.IHatchElement;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEHatchBulkCatalystHousing;
import gregtech.api.metatileentity.implementations.MTEHatchNanite;
import gregtech.api.util.HatchElementBuilder;
import gregtech.api.util.IGTHatchAdder;
import gregtech.common.blocks.BlockCasings5;
import gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.nbthandlers.MTEHatchCatalysts;
import gtnhlanth.common.hatch.MTEHatchInputBeamline;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.World;

final class MegaShape {
    private static final EnumMap<Kind, IStructureDefinition<MegaIndustry>> SHAPES = new EnumMap<>(Kind.class);

    private enum Beam implements IHatchElement<MegaIndustry> {
        INPUT;
        @Override public List<Class<? extends IMetaTileEntity>> mteClasses() {
            return Collections.singletonList(MTEHatchInputBeamline.class);
        }
        @Override public String getDisplayName() { return MegaIndustry.text("beam"); }
        @Override public String getDescriptionLangKey() { return "erul.mega.beam"; }
        @Override public long count(MegaIndustry machine) { return machine.beams.size(); }
        @Override public IGTHatchAdder<MegaIndustry> adder() {
            return (machine, tile, skin) -> {
                if (tile == null || !(tile.getMetaTileEntity() instanceof MTEHatchInputBeamline)) return false;
                MTEHatchInputBeamline input = (MTEHatchInputBeamline) tile.getMetaTileEntity();
                input.updateTexture(skin);
                if (!machine.beams.contains(input)) machine.beams.add(input);
                return true;
            };
        }
    }

    private static List<Class<? extends IMetaTileEntity>> specialHatches(Kind kind) {
        switch (kind) {
            case STAR: return Collections.singletonList(MTEHatchNanite.class);
            case WORKS: return AssemblyWorks.hatches();
            case MATTER: return Arrays.asList(MTEHatchCatalysts.class, MTEHatchBulkCatalystHousing.class,
                bartworks.common.tileentities.tiered.MTERadioHatch.class);
            case MAGIC: return MagicWorks.hatches();
            default: return Collections.emptyList();
        }
    }

    // These hatches hold job prerequisites. They must never also contribute ordinary input stacks.
    private static final class Auxiliary implements IHatchElement<MegaIndustry> {
        private final Kind kind;
        private final List<Class<? extends IMetaTileEntity>> types;

        Auxiliary(Kind kind, List<Class<? extends IMetaTileEntity>> types) {
            this.kind = kind;
            this.types = types;
        }
        @Override public List<Class<? extends IMetaTileEntity>> mteClasses() { return types; }
        @Override public String name() { return kind.name() + "_AUXILIARY"; }
        @Override public String getDisplayName() { return MegaIndustry.text(kind.key + ".aux"); }
        @Override public String getDescriptionLangKey() { return "erul.mega." + kind.key + ".aux"; }
        @Override public long count(MegaIndustry machine) { return machine.auxiliaries.size(); }
        @Override public IGTHatchAdder<MegaIndustry> adder() {
            return (machine, tile, skin) -> {
                if (machine.kind != kind || tile == null) return false;
                IMetaTileEntity meta = tile.getMetaTileEntity();
                if (!(meta instanceof MTEHatch) || !matchesHatch(meta)) return false;
                MTEHatch hatch = (MTEHatch) meta;
                hatch.updateTexture(skin);
                if (!machine.auxiliaries.contains(hatch)) machine.auxiliaries.add(hatch);
                return true;
            };
        }
    }

    static String ports(Kind kind) {
        switch (kind) {
            case STAR: return MegaIndustry.text("ports.star");
            case WORKS: case MATTER: case MAGIC: return MegaIndustry.text("ports." + kind.key);
            default: return MegaIndustry.text("ports");
        }
    }

    private static IStructureElement<MegaIndustry> panel(Kind kind) {
        HatchElementBuilder<MegaIndustry> h = buildHatchAdder(MegaIndustry.class);
        List<Class<? extends IMetaTileEntity>> special = specialHatches(kind);
        if (!special.isEmpty()) {
            // Ordered adders put the specific class before generic GT input subclasses.
            // Zero minimum keeps survival construction from requiring an optional port.
            Map<IHatchElement<? super MegaIndustry>, Integer> ports = new LinkedHashMap<>();
            ports.put(new Auxiliary(kind, special), 0);
            ports.put(InputBus, 1);
            ports.put(InputHatch, 1);
            ports.put(OutputBus, 1);
            ports.put(OutputHatch, 1);
            ports.put(Energy.or(ExoticEnergy), 1);
            if (kind == Kind.STAR) ports.put(Beam.INPUT, 1);
            h.atLeast(ports);
        } else h.atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy));
        return IndustryController.previewCasing(h).casingIndex(PulseTile.skin).hint(1)
            .hint(() -> ports(kind))
            .buildAndChain(SubspaceBlocks.STOCK, 0);
    }

    static synchronized IStructureDefinition<MegaIndustry> get(Kind kind) {
        return SHAPES.computeIfAbsent(kind, MegaShape::build);
    }

    // E uses the same relative A/B/C coordinates as StructureLib after transpose.
    // A single unloaded or replaced heater invalidates the entire heat check.
    static int heat(MegaIndustry machine) {
        Casings baseCoil = Casings.InfinityCoilBlock;
        if (machine.kind == Kind.NIGHT)
            return Math.toIntExact(BlockCasings5.getCoilHeatFromDamage(baseCoil.getBlockMeta()).getHeat());
        if (machine.kind != Kind.MATTER) return 0;
        IGregTechTileEntity base = machine.getBaseMetaTileEntity();
        World world = base == null ? null : base.getWorld();
        if (world == null) return 0;
        int[] local = {0, 2 - MegaLayout.RETORT_HEATER_Y, 0}, offset = new int[3];
        int lowest = Integer.MAX_VALUE;
        for (int[] center : MegaLayout.RETORTS) {
            local[0] = center[0];
            local[2] = center[1];
            machine.getExtendedFacing().getWorldOffset(local, offset);
            int x = base.getXCoord() + offset[0], y = base.getYCoord() + offset[1], z = base.getZCoord() + offset[2];
            if (!world.func_72899_e(x, y, z) || world.func_147439_a(x, y, z) != baseCoil.getBlock()) return 0;
            int meta = world.func_72805_g(x, y, z);
            if (meta != baseCoil.getBlockMeta() && meta != Casings.EternalCoilBlock.getBlockMeta()) return 0;
            lowest = Math.min(lowest, Math.toIntExact(BlockCasings5.getCoilHeatFromDamage(meta).getHeat()));
        }
        return lowest;
    }

    private static IStructureElement<MegaIndustry> part(Part p) {
        return ofBlock(p.block(), p.meta);
    }

    // Hint and build the common block first. Each old part is valid only at its original coordinates.
    private static IStructureElement<MegaIndustry> facing(Part common, Part original) {
        return ofChain(part(common), part(original));
    }

    private static IStructureDefinition<MegaIndustry> build(Kind kind) {
        StructureDefinition.Builder<MegaIndustry> b = IStructureDefinition.builder();
        b.addShape(kind.key, transpose(MegaLayout.layers(kind)));
        IStructureElement<MegaIndustry> panel = panel(kind);
        if (kind == Kind.MAGIC && MagicWorks.loaded(0))
            panel = ofChain(ofTileAdder(EssentiaWorks::attach, SubspaceBlocks.STOCK, 0), panel);
        b.addElement('S', panel);
        b.addElement('X', ofBlock(MegaCore.CORES[kind.ordinal()], 0));
        b.addElement('a', part(ARMOR));
        b.addElement('p', part(PRECISION));
        b.addElement('f', part(FRAME));
        b.addElement('g', part(GLASS));
        b.addElement('l', part(PROJECTOR));
        b.addElement('n', part(NERVE));
        // Long runs are cladding. Couplers and drives remain mandatory at the working points.
        b.addElement('c', facing(PRECISION, COIL));
        b.addElement('v', facing(FRAME, CONDUIT));
        b.addElement('m', facing(FRAME, PHASE));
        b.addElement('t', facing(FRAME, TRACK));
        b.addElement('I', part(COIL));
        b.addElement('V', part(CONDUIT));
        b.addElement('M', part(PHASE));
        b.addElement('J', part(TRACK));
        b.addElement('H', Casings.InfinityCoilBlock.asElement());
        b.addElement('L', Casings.LaserContainmentCasing.asElement());
        b.addElement('F', Casings.AdvancedFilterCasing.asElement());
        IStructureElement<MegaIndustry> precise = ofBlock(goodgenerator.loader.Loaders.preciseUnitCasing, 3);
        b.addElement('P', kind == Kind.WORKS ? ofChain(part(PRECISION), precise) : precise);
        b.addElement('K', Casings.AdvancedFusionCoilII.asElement());
        b.addElement('R', Casings.FusionMachineCasingMKIV.asElement());
        if (kind == Kind.SKY) {
            b.addElement('G', facing(CASING, ARMOR));
        } else if (kind == Kind.WORKS) {
            b.addElement('A', ofChain(part(PRECISION), Casings.AssemblyLineCasing.asElement()));
            b.addElement('Y', Casings.AssemblyLineCasing.asElement());
            b.addElement('Z', precise);
            b.addElement('C', Casings.CleanStainlessSteelMachineCasing.asElement());
            b.addElement('d', facing(FRAME, ACTUATOR));
            b.addElement('D', part(ACTUATOR));
        } else if (kind == Kind.MATTER) {
            b.addElement('i', ofChain(onElementPass(m -> m.bioGlass = 0, part(GLASS)),
                ofBlockAdder((m, block, meta) -> {
                    int tier = bartworks.API.BorosilicateGlass.getTier(block, meta);
                    if (tier <= 0) return false;
                    m.bioGlass = Math.min(tier, m.bioGlass);
                    return true;
                }, 1)));
            b.addElement('Q', Casings.QuantumForceTransformerCoilCasing.asElement());
            b.addElement('T', ofChain(Casings.InfinityPipeCasing.asElement(), Casings.SpaceTimePipeCasing.asElement()));
            b.addElement('E', ofChain(Casings.InfinityCoilBlock.asElement(), Casings.EternalCoilBlock.asElement()));
        } else if (kind == Kind.MAGIC) {
            b.addElement('r', ofBlock(WayofTime.alchemicalWizardry.ModBlocks.ritualStone, 0));
            IStructureElement<MegaIndustry> platinum = ofBlock(MatrixBlocks.FRAME, 0);
            b.addElement('W', ofChain(part(PRECISION), platinum));
            b.addElement('w', platinum);
            b.addElement('b', facing(CASING, COMPOSITE));
            b.addElement('B', part(COMPOSITE));
            b.addElement('e', facing(FRAME, FEEDBACK));
            b.addElement('h', part(FEEDBACK));
            b.addElement('u', facing(NERVE, CONSTRAINT));
        }
        return b.build();
    }
}
