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

/** Two data galleries around a suspended processor, with a separate shielded power floor. */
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

    static String[][] layers() {
        String[][] rows = new String[9][7];
        for (int z=-4; z<=4; z++) for (int y=0; y<7; y++) {
            StringBuilder row = new StringBuilder();
            for (int x=-4; x<=4; x++)
                row.append(x==0 && y==1 && z==-4 ? '~' : part(Math.abs(x),y,Math.abs(z)));
            rows[z+4][6-y] = row.toString();
        }
        return rows;
    }

    private static char part(int x,int y,int z) {
        int r = Math.max(x,z), d=x+z;
        if (d>6) return ' ';
        if (y==0) return r==4 ? 'U' : d==0 ? 'C' : 'E';
        if (y==1) return r==4 || d==6 ? 'U' : r==2 ? 'K' : 'P';
        if (y==6) return r>3 ? ' ' : d==0 ? 'C' : r==3 ? 'P' : 'G';
        if (r==4 || d==6) {
            if (d==6) return 'O';
            if (y==5) return 'P';
            if (x==4) return z==0 ? 'B' : 'E';
            return 'G';
        }
        if (d==0) return y==3 ? 'C' : 'B';
        if (r==1) return y==3 ? 'G' : 'K';
        if (x==3 && z<=1) return y==3 ? 'C' : 'B';
        if (y==3 && z==0) return 'B';
        if (y==5 && r==3) return 'P';
        return 'X';
    }

    static final IStructureDefinition<ResearchHub> SHAPE = IStructureDefinition.<ResearchHub>builder()
        .addShape("hub", layers())
        .addElement('U', IndustryController.previewCasing(buildHatchAdder(ResearchHub.class)
            .atLeast(Data.INPUT, Energy.or(ExoticEnergy))).casingIndex(UVMachineCasing.getTextureId()).hint(1)
            .hint(() -> "算力输入仓或 UV 及以上能源仓")
            .buildAndChain(UVMachineCasing.getBlock(), UVMachineCasing.getBlockMeta()))
        .addElement('B', ofBlock(tectech.thing.CustomItemList.eM_Computer_Bus.getBlock(),
            tectech.thing.CustomItemList.eM_Computer_Bus.get(1).func_77960_j()))
        .addElement('C', ofBlock(tectech.thing.CustomItemList.eM_Computer_Casing.getBlock(),
            tectech.thing.CustomItemList.eM_Computer_Casing.get(1).func_77960_j()))
        .addElement('P', FusionMachineCasingMKII.asElement())
        .addElement('E', EuropiumReinforcedRadiationProofMachineCasing.asElement())
        .addElement('K', NaquadahAlloyCoilBlock.asElement())
        .addElement('O', ofFrame(Materials.Osmiridium))
        .addElement('G', ofBlock(bartworks.API.BorosilicateGlass.getGlassBlock(), 5))
        .addElement('X', isAir()).build();
}
