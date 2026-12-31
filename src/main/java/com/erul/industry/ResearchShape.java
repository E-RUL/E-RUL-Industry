package com.erul.industry;

import static gregtech.api.casing.Casings.*;
import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.util.GTStructureUtility.*;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.*;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import gregtech.api.enums.Materials;
import gregtech.api.interfaces.IHatchElement;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.util.IGTHatchAdder;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataInput;
import java.util.Collections;
import java.util.List;

/** The console, glazed atrium, server wings and rear distribution gallery form one GT piece. */
final class ResearchShape {
    enum Data implements IHatchElement<ResearchHub> {
        INPUT;
        public List<Class<? extends IMetaTileEntity>> mteClasses() {
            return Collections.singletonList(MTEHatchDataInput.class);
        }
        public String getDisplayName() { return "算力输入仓"; }
        public String getDescriptionLangKey() { return "erul.research.data"; }
        public long count(ResearchHub hub) { return hub.inputs.size(); }
        public IGTHatchAdder<ResearchHub> adder() {
            return (hub, tile, skin) -> {
                if (tile == null || !(tile.getMetaTileEntity() instanceof MTEHatchDataInput)) return false;
                MTEHatchDataInput hatch = (MTEHatchDataInput)tile.getMetaTileEntity();
                hatch.updateTexture(skin);
                if (!hub.inputs.contains(hatch)) hub.inputs.add(hatch);
                return true;
            };
        }
    }

    static String[][] layers() { return ResearchLayout.layers(); }

    static final String[] FLOOR = new String[ResearchLayout.DEPTH];
    static {
        String[][] rows = layers();
        for (int z = 0; z < rows.length; z++) FLOOR[z] = rows[z][ResearchLayout.HEIGHT - 1];
    }

    private static boolean eligible(net.minecraft.item.ItemStack stack) {
        int id = stack.func_77960_j();
        IMetaTileEntity[] machines = gregtech.api.GregTechAPI.METATILEENTITIES;
        if (id < 0 || id >= machines.length) return false;
        IMetaTileEntity part = machines[id];
        if (part instanceof MTEHatchDataInput) return true;
        return (Energy.matchesHatch(part) || ExoticEnergy.matchesHatch(part))
            && part instanceof gregtech.api.metatileentity.implementations.MTEHatch
            && ((gregtech.api.metatileentity.implementations.MTEHatch)part).mTier >= 8;
    }

    static final IStructureDefinition<ResearchHub> SHAPE = IStructureDefinition.<ResearchHub>builder()
        .addShape("hub", layers())
        .addElement('U', IndustryController.previewCasing(buildHatchAdder(ResearchHub.class)
            .atLeast(Data.INPUT, Energy.or(ExoticEnergy)).hatchItemFilterAnd(m -> ResearchShape::eligible))
            .casingIndex(UVMachineCasing.getTextureId()).hint(1)
            .hint(() -> "算力输入仓或 UV 及以上能源仓")
            .buildAndChain(UVMachineCasing.getBlock(), UVMachineCasing.getBlockMeta()))
        .addElement('B', ofBlock(tectech.thing.CustomItemList.eM_Computer_Bus.getBlock(),
            tectech.thing.CustomItemList.eM_Computer_Bus.get(1).func_77960_j()))
        .addElement('C', ofBlock(tectech.thing.CustomItemList.eM_Computer_Casing.getBlock(),
            tectech.thing.CustomItemList.eM_Computer_Casing.get(1).func_77960_j()))
        .addElement('S', RobustTungstenSteelMachineCasing.asElement())
        .addElement('T', CleanStainlessSteelMachineCasing.asElement())
        .addElement('L', ofBlock(net.minecraft.init.Blocks.field_150426_aN, 0))
        .addElement('P', FusionMachineCasingMKII.asElement())
        .addElement('E', EuropiumReinforcedRadiationProofMachineCasing.asElement())
        .addElement('K', NaquadahAlloyCoilBlock.asElement())
        .addElement('O', ofFrame(Materials.Osmiridium))
        .addElement('G', ofBlock(bartworks.API.BorosilicateGlass.getGlassBlock(), 5))
        .addElement('X', isAir()).build();
}
