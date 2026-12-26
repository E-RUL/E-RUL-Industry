package com.erul.industry;

import gregtech.api.casing.Casings;
import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import WayofTime.alchemicalWizardry.ModBlocks;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.*;

final class MatrixShape {
    static final String NAME = "matrix";
    static final IStructureDefinition<MatrixTile> SHAPE = IStructureDefinition.<MatrixTile>builder()
        .addShape(NAME, transpose(MatrixLayout.layers()))
        .addElement('F', StatusHatch.optional(buildHatchAdder(MatrixTile.class)
            .atLeast(InputBus,OutputBus,Energy.or(ExoticEnergy))
            .casingIndex(MatrixBlocks.textureId).hint(1).buildAndChain(MatrixBlocks.FRAME,0)))
        .addElement('H', Casings.HighPowerCasing.asElement())
        .addElement('P', Casings.FusionMachineCasingMKIV.asElement())
        .addElement('I', Casings.DimensionalInjectionCasing.asElement())
        .addElement('B', Casings.DimensionalBridge.asElement())
        // Scribes are applied in-world. Accept unscribed stones during survival assembly.
        .addElement('C', ofChain(ofBlock(ModBlocks.ritualStone,2),ofBlock(ModBlocks.ritualStone,0)))
        .addElement('D', ofChain(ofBlock(ModBlocks.ritualStone,5),ofBlock(ModBlocks.ritualStone,0)))
        .addElement('R', ofBlock(ModBlocks.ritualStone,0))
        .addElement('M', ofBlock(ModBlocks.blockMasterStone,0))
        .addElement('A', isAir())
        .build();
}
