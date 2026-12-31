package com.erul.industry;

import static com.erul.industry.IndustryAssembly.*;
import static com.erul.industry.MegaLayout.Kind.*;
import static com.erul.industry.SubspaceBlocks.Part.*;
import static gregtech.api.enums.ItemList.*;
import static gregtech.api.enums.Materials.*;
import static gregtech.api.enums.TierEU.*;

import goodgenerator.loader.Loaders;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import WayofTime.alchemicalWizardry.ModBlocks;
import com.erul.industry.MegaLayout.Kind;
import com.erul.industry.SubspaceBlocks.Part;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.OrePrefixes;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraftforge.fluids.FluidStack;

/** Each research sample leads to one batch of physical chamber inserts, then its controller. */
final class MegaCore extends Block {
    static final MegaCore[] CORES = new MegaCore[Kind.values().length];
    private final String key;
    @SideOnly(Side.CLIENT) private IIcon sideIcon;
    @SideOnly(Side.CLIENT) private IIcon capIcon;

    private MegaCore(Kind kind) {
        super(Material.field_151573_f);
        key = kind.key + "_core";
        func_149663_c(Industry.ID + "." + key);
        func_149647_a(Industry.TAB);
        func_149711_c(6);
        func_149752_b(15);
        GameRegistry.registerBlock(this, key);
        CORES[kind.ordinal()] = this;
    }

    static void register() {
        FactoryBlocks.register();
        for (Kind kind : Kind.values()) new MegaCore(kind);
    }

    @Override @SideOnly(Side.CLIENT) public void func_149651_a(IIconRegister registry) {
        String path = Industry.ID + ":mega_core/" + key;
        sideIcon = registry.func_94245_a(path + "_side");
        capIcon = registry.func_94245_a(path + "_cap");
    }

    @Override @SideOnly(Side.CLIENT) public IIcon func_149691_a(int side, int meta) {
        return side < 2 ? capIcon : sideIcon;
    }

    private static ItemStack core(Kind kind, int count) { return new ItemStack(CORES[kind.ordinal()], count); }
    private static ItemStack machine(Kind kind) { return GregTechAPI.METATILEENTITIES[kind.id].getStackForm(1); }
    private static ItemStack stock(Part part, int count) { return new ItemStack(part.block(), count, part.meta); }
    private static FluidStack[] coolant(int scale) {
        return new FluidStack[]{solder(scale * 576), SuperCoolant.getFluid(scale * 4000),
            Polybenzimidazole.getMolten(scale * 1152), NaquadahAlloy.getMolten(scale * 1152)};
    }

    // Use the registered GT meta-tile directly, including the native GoodGenerator controllers.
    static ItemStack device(Class<?> type, int count) {
        for (gregtech.api.interfaces.metatileentity.IMetaTileEntity m : GregTechAPI.METATILEENTITIES)
            if (m != null && m.getClass() == type) return m.getStackForm(count);
        throw new IllegalStateException("Missing GT machine " + type.getName());
    }

    private static ItemStack wrap(int tier, int count) {
        return new ItemStack(Loaders.circuitWrap, count, tier);
    }

    static void recipes() {
        FactoryBlocks.recipes();
        // Structure + one controller + one consumable research sample. Subsequent batches leave one spare.
        line(core(NIGHT, 10), DeepSpace.part(2, OrePrefixes.ring, 1), RECIPE_UIV, 1800, 128, 300, coolant(16),
            DeepSpace.part(2, OrePrefixes.ring, 64), Electric_Pump_UIV.get(32), stock(PRECISION, 64),
            Casing_Fusion_Coil.get(32), metal("plateCosmicNeutronium", 64), metal("ringInfinity", 64),
            metal("wireGt01SuperconductorUEV", 64), wrap(10, 64), Sensor_UEV.get(32), Field_Generator_UEV.get(16));
        controller(NIGHT, Machine_Multi_VacuumFreezer.get(64), Machine_Multi_BlastFurnace.get(64),
            GregtechItemList.Industrial_AlloyBlastSmelter.get(32), stock(PHASE, 64), Electric_Pump_UIV.get(64));

        line(core(STAR, 18), DeepSpace.part(3, OrePrefixes.foil, 1), RECIPE_UIV, 2400, 192, 360, coolant(20),
            DeepSpace.part(3, OrePrefixes.foil, 64), Emitter_UIV.get(32), stock(GLASS, 64),
            Circuit_Chip_Optical.get(64), PCBCoolingTower.get(16), PCBBioChamber.get(16),
            metal("wireGt01SuperconductorUEV", 64), wrap(10, 64), Sensor_UIV.get(32), Robot_Arm_UEV.get(32));
        controller(STAR, Machine_Multi_IndustrialLaserEngraver.get(64), PCBFactory.get(32),
            NanoForge.get(16), stock(NERVE, 64), Emitter_UIV.get(64));

        line(core(SKY, 18), DeepSpace.part(3, OrePrefixes.plate, 1), RECIPE_UMV, 3600, 512, 600, coolant(32),
            DeepSpace.part(3, OrePrefixes.plate, 64), Casing_Fusion_Coil.get(64), Casing_Fusion_Coil.get(64),
            Casing_Fusion_Coil.get(64), Casing_Fusion_Coil.get(64), Electric_Pump_UMV.get(32),
            Field_Generator_UIV.get(32), metal("wireGt01SuperconductorUIV", 64), wrap(11, 64), stock(CONSTRAINT, 64));
        line(machine(SKY), core(SKY, 1), RECIPE_UMV, 7200, 1024, 900, coolant(48),
            core(SKY, 1), Hull_UMV.get(16), FusionComputer_UV.get(64), Field_Generator_UIV.get(64),
            Electric_Motor_UMV.get(64), Electric_Pump_UMV.get(64), Sensor_UMV.get(64), Emitter_UMV.get(64),
            Robot_Arm_UMV.get(32), wrap(12, 64), wrap(12, 64), stock(PROJECTOR, 64),
            metal("plateCosmicNeutronium", 64), metal("plateTranscendentMetal", 64),
            DeepSpace.part(3, OrePrefixes.ring, 64), metal("wireGt01SuperconductorUIV", 64));

        line(core(WORKS, 18), DeepSpace.part(3, OrePrefixes.gearGtSmall, 1), RECIPE_UIV, 2600, 256, 480,
            new FluidStack[]{solder(18432), Lubricant.getFluid(64000), DeepSpace.molten(3, 9216), SuperCoolant.getFluid(64000)},
            DeepSpace.part(3, OrePrefixes.gearGtSmall, 64), Machine_Multi_Cleanroom.get(32), Robot_Arm_UIV.get(32),
            Conveyor_Module_UIV.get(32), stock(PRECISION, 64), Circuit_Chip_Optical.get(64), wrap(10, 64),
            Machine_UV_CircuitAssembler.get(64), metal("plateTranscendentMetal", 64), Electric_Piston_UIV.get(32));
        controller(WORKS, Machine_Multi_Assemblyline.get(64), device(goodgenerator.blocks.tileEntity.MTEPreciseAssembler.class, 32),
            device(goodgenerator.blocks.tileEntity.MTEComponentAssemblyLine.class, 16), stock(NERVE, 64), Conveyor_Module_UIV.get(64));

        line(core(MATTER, 14), DeepSpace.part(2, OrePrefixes.rotor, 1), RECIPE_UIV, 2200, 192, 360,
            new FluidStack[]{solder(18432), SubspaceMetals.hes.getMolten(9216), Polybenzimidazole.getMolten(18432),
                SuperCoolant.getFluid(64000)},
            DeepSpace.part(2, OrePrefixes.rotor, 32), Electric_Pump_UIV.get(32), Electric_Motor_UIV.get(32),
            stock(PRECISION, 64), metal("ringInfinity", 64), wrap(10, 64),
            device(bartworks.common.tileentities.multis.MTEBioVat.class, 16), Machine_Multi_IndustrialBrewery.get(32),
            GregtechItemList.Casing_Coil_QuantumForceTransformer.get(64), Field_Generator_UEV.get(16));
        controller(MATTER, Machine_Multi_LargeChemicalReactor.get(64), GregtechItemList.ChemicalPlant_Controller.get(32),
            GregtechItemList.QuantumForceTransformer.get(16), stock(PHASE, 64), Electric_Pump_UIV.get(64));

        line(core(MAGIC, 18), DeepSpace.part(1, OrePrefixes.screw, 1), RECIPE_UIV, 2400, 256, 420,
            new FluidStack[]{solder(18432), SubspaceMetals.aus.getMolten(9216),
                BioMediumSterilized.getFluid(32000), SuperCoolant.getFluid(64000)},
            DeepSpace.part(1, OrePrefixes.screw, 64), new ItemStack(MatrixBlocks.FRAME, 64),
            new ItemStack(ModBlocks.ritualStone, 64), new ItemStack(ModBlocks.blockMasterStone, 16),
            new ItemStack(ModBlocks.largeBloodStoneBrick, 64), new ItemStack(ModBlocks.blockAltar, 16),
            stock(COMPOSITE, 64), Field_Generator_UEV.get(32), wrap(10, 64),
            EdenRecipes.stack(Industry.Part.RITUAL_CONDUIT, 32));
        controller(MAGIC, MagicEnergyAbsorber_EV.get(64), MagicEnergyConverter_HV.get(32),
            device(goodgenerator.blocks.tileEntity.MTELargeEssentiaSmeltery.class, 16), EnergisedTesseract.get(32), Emitter_UIV.get(64));
    }

    private static void controller(Kind kind, ItemStack first, ItemStack second, ItemStack third,
                                   ItemStack hardware, ItemStack drive) {
        line(machine(kind), core(kind, 1), RECIPE_UIV, 4800, 512, 600, coolant(32),
            core(kind, 1), Hull_UIV.get(16), first, second, third, drive,
            Electric_Motor_UIV.get(64), Sensor_UIV.get(64), Robot_Arm_UIV.get(32), Field_Generator_UEV.get(32),
            wrap(11, 64), wrap(11, 32), hardware, metal("plateCosmicNeutronium", 64),
            DeepSpace.part(3, OrePrefixes.plate, 64), metal("wireGt01SuperconductorUIV", 64));
    }
}
