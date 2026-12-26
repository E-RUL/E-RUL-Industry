package com.erul.industry;

import gregtech.api.casing.Casings;
import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.*;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;

final class EdenShape {
    static final String NAME="eden";
    static final int R=39,TOP=54;
    // Controller replaces the central high-power casing at the foot of the glass.
    static final int HEART=19,DECK=4,FRONT=R-HEART,ABOVE=TOP-DECK;
    static final IStructureDefinition<EdenTile> SHAPE=IStructureDefinition.<EdenTile>builder()
        .addShape(NAME,transpose(layers()))
        .addElement('F',StatusHatch.optional(buildHatchAdder(EdenTile.class).atLeast(InputBus,OutputBus,InputHatch,Energy.or(ExoticEnergy))
            .casingIndex(MatrixBlocks.textureId).hint(1).buildAndChain(MatrixBlocks.FRAME,0)))
        .addElement('D',ofChain(Casings.DimensionalInjectionCasing.<EdenTile>asElement(),
            StatusHatch.optional(buildHatchAdder(EdenTile.class).atLeast(InputBus,OutputBus,InputHatch,Energy.or(ExoticEnergy))
                .casingIndex(MatrixBlocks.textureId).hint(1).buildAndChain(MatrixBlocks.FRAME,0))))
        .addElement('G',Casings.ElectronPermeableNeutroniumCoatedGlass.asElement())
        .addElement('H',Casings.HighPowerCasing.asElement())
        .addElement('P',Casings.FusionMachineCasingMKIV.asElement())
        .addElement('I',Casings.DimensionalInjectionCasing.asElement())
        .addElement('T',Casings.MysteriousCrystalPipeCasing.asElement())
        .addElement('A',isAir()).build();

    static String[][] layers(){
        String[][] s=new String[TOP+1][2*R+1];
        for(int y=0;y<=TOP;y++)for(int z=-R;z<=R;z++){
            StringBuilder line=new StringBuilder();
            for(int x=-R;x<=R;x++)line.append(at(x,y,z));
            s[TOP-y][z+R]=line.toString();
        }
        return s;
    }

    static char at(int x,int y,int z){
        if(x==0 && z==-HEART && y==DECK)return '~';
        int side=Math.abs(x),d=-z-HEART;
        // Recessed operations room. Keep the centre aisle and the view of the tree open.
        if(y>=DECK && y<=6 && d>=1 && d<=3 && side<=3){
            if(side==3)return y==5?'T':y==6?'I':'F';
            if(y==6)return side==2?'F':d==3?'A':'G';
            if(side==2)return d==3 && y==4?'H':y==4?'F':d==1?'I':'G';
            if(side==1 && d==1 && y==4)return 'F';
            return 'A';
        }
        if(y==DECK-1 && side==EdenModule.SIDE && (d==EdenModule.distance(0) || d==EdenModule.distance(2)))return 'D';
        // Only fill the deck, leaving all four bay volumes optional.
        if(y==3 && side>=3 && side<=6 && d>=4 && d<=14)return 'F';
        int a=Math.max(Math.abs(x),Math.abs(z)),b=Math.min(Math.abs(x),Math.abs(z));
        double radius=Math.hypot(a,b);
        int r=(int)Math.round(radius);
        int edge=Math.max(a,(int)Math.ceil((a+b)*.71));
        int spoke=Math.abs(b-(int)Math.round(a*.41));
        int axis=Math.min(b,a-b);
        int pier=Math.max(Math.abs(a-28),Math.abs(b-11));
        int outer=Math.min(Math.max(Math.abs(a-36),b),Math.max(Math.abs(a-25),Math.abs(b-25)));
        // Recessed pool, four service approaches and eight radial nutrient lines.
        if(y<=3){
            if(edge>R-y)return ' ';
            if(r<=18){
                if(y==0)return r==7 || r==16?'T':spoke==0?'P':'F';
                if(y==1 && r==17 && spoke==0)return 'I';
                return 'A';
            }
            if(r==19)return y==3?'P':'F';
            if(y==3 && (spoke==0 || b==0 && a<34))return 'T';
            if(outer<=2 || pier<=3)return y==3 && (outer<=1 || pier<=1)?'H':'F';
            if(edge>=R-y-1 || y==2 && edge>=29 || spoke<=1 || b<=2 || r<=21 || y==1 && r<=26)
                return y==3 && edge==35 && spoke==2?'I':'F';
            return ' ';
        }
        // Crown and tapered injector.
        if(y>=41 && a<=1)return y==41?'I':y==43 || y==50?'P':'H';
        if(y>=45 && y<=53 && a==2)return y==47?'I':y==49?'T':'F';
        if(y>=50 && r<=6)return y==51 && r==5?'I':y==50?'P':'F';
        if(y>=37 && r>=5 && r<=31 && spoke<=1){
            int roof=53-(int)Math.round(14*Math.pow((radius-5)/26,2));
            if(y==roof || y==roof-1)return spoke==0 && y==roof?'T':'F';
            if(y==roof-2 && spoke==0)return r%5==0?'I':'H';
        }
        if(pier<=1 && y<=41){
            if(pier==0)return y%6==0?'I':'T';
            if(y<=6 || y>=38 || y==22 || y==23)return 'H';
            if(a==28 || b==11)return 'P';
            return 'F';
        }
        if(pier==2 && (y==6 || y==7 || y==20 || y==25 || y==38 || y==39))
            return (a==28 || b==11)?'I':'F';
        if(y<=43 && r==19)return y==4 || y==43?'H':spoke==0?'T':'G';
        if(y==44 && r<=19)return r==19?'F':'G';
        if(y<44 && r<19)return 'A';
        // Two outer rings. Service deck and suspended broken containment arc.
        if(outer<=1 && y<=16){
            if(outer==0)return y==16?'I':'T';
            if(y==5 || y==11 || y==15)return 'H';
            return 'F';
        }
        if(y==7 && r>=34 && r<=37)return r==35?'T':r==36?'H':'F';
        if(y==8 && r==37)return axis==0?'I':'F';
        if((y==15 || y==16) && (r==35 || r==36) && spoke>=4)
            return spoke==4?'I':y==15?'H':'F';
        if(r>=30 && r<36 && axis<=1 && y>=8 && y<=16 && Math.abs(y-(r-20))<=1)return 'F';
        if(y==7 || y==8){
            if(r==22 || r==23)return y==8 && spoke==0?'I':y==7?'H':'F';
            if(spoke<=1 && r<=34)return 'F';
        }
        if(y>=21 && y<=23 && r>=20 && r<=33 && spoke<=1)
            return r==20?'I':y==22?'T':'F';
        if(y==22 && (r==30 || r==31))return r==30?'H':'F';
        if((y==35 || y==36) && (r==25 || r==26) && spoke<8)
            return spoke==7?'I':y==35?'P':'F';
        if(y==36 && spoke<=1 && r>=20 && r<=30)return 'F';
        return ' ';
    }
}
