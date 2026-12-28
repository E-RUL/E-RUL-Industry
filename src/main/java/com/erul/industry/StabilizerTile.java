package com.erul.industry;

import static com.erul.industry.PulseLayout.KEYS;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.*;
import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.structure.*;
import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.util.MultiblockTooltipBuilder;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.ForgeDirection;

public final class StabilizerTile extends IndustryController<StabilizerTile> implements ISurvivalConstructable {
    public static final int ID=31898;
    static final int MIN_TIER=11;
    public static ItemStack item;
    private static final String NAME="stabilizer";
    static void register(){
        if(gregtech.api.GregTechAPI.METATILEENTITIES[ID]!=null)throw new IllegalStateException("MTE occupied "+ID);
        item=new StabilizerTile(ID).getStackForm(1);
    }
    // Depth 12 is the controller pressed against the ring, depth 0 is the service end.
    static char part(int x,int y,int depth){
        int radius=Math.max(Math.abs(x),Math.abs(y));
        int side=Math.min(Math.abs(x),Math.abs(y));
        if(depth==12)return radius==0?'~':' ';
        if(depth>=10){
            if(radius==0)return 'U';
            if(radius>1)return ' ';
            return side==0?'B':'F';
        }
        if(radius==0){
            if(depth==0)return 'P';
            return depth==5?'L':'U';
        }
        if(radius==1){
            if(side==0)return depth%3==0?'R':'O';
            return depth%3==0?'F':' ';
        }
        // Four physically separate petals. The diagonal passages expose the core.
        if(side>=2)return ' ';
        if(radius==2){
            if(depth==0)return 'C';
            if(side==1)return depth==1 || depth==8?'F':' ';
            if(depth==5)return 'L';
            return depth%2==0?'D':'O';
        }
        if(depth==0 || depth==9)return ' ';
        if(radius==3){
            if(side==0)return depth%3==1?'R':'B';
            return depth==1 || depth==8?'F':'C';
        }
        if(depth<2 || depth>7)return ' ';
        if(side==0 && depth>=3 && depth<=6)return 'G';
        return depth==2 || depth==7?'F':'T';
    }
    static String[][] layout(){
        String[][] rows=new String[9][13];
        for(int y=0;y<9;y++)for(int d=0;d<=12;d++){
            StringBuilder row=new StringBuilder();
            for(int x=-4;x<=4;x++)row.append(part(x,4-y,d));
            rows[y][d]=row.toString();
        }
        return rows;
    }
    private static class Shape {
        static final IStructureDefinition<StabilizerTile> DEF=make();
        static IStructureDefinition<StabilizerTile> make(){
            com.gtnewhorizon.structurelib.structure.StructureDefinition.Builder<StabilizerTile> b=IStructureDefinition.<StabilizerTile>builder();
            b.addShape(NAME,transpose(layout()));
            for(int i=0;i<KEYS.length();i++){
                SubspaceBlocks.Part p=SubspaceBlocks.Part.values()[i];
                b.addElement(KEYS.charAt(i),ofBlock(p.block(),p.meta));
            }
            return b.addElement('P',buildHatchAdder(StabilizerTile.class)
                .atLeast(Energy.or(ExoticEnergy)).exclusive().casingIndex(PulseTile.skin).hint(1)
                .hatchItemFilterAnd(machine -> stack -> {
                    int id=stack.func_77960_j();
                    if(id<0 || id>=gregtech.api.GregTechAPI.METATILEENTITIES.length)return false;
                    Object hatch=gregtech.api.GregTechAPI.METATILEENTITIES[id];
                    return hatch instanceof MTEHatch && ((MTEHatch)hatch).mTier>=MIN_TIER;
                }).build()).build();
        }
    }
    private StabilizerTile(int id){super(id,"erulindustry.rift_stabilizer","Subspace Rift Stabilizer");}
    private StabilizerTile(String n){super(n);}
    @Override public StabilizerTile newMetaEntity(IGregTechTileEntity b){return new StabilizerTile(mName);}
    @Override public IStructureDefinition<StabilizerTile> getStructureDefinition(){return Shape.DEF;}
    @Override protected IAlignmentLimits getInitialAlignmentLimits(){
        return (f,r,m)->f.offsetY==0 && f!=ForgeDirection.UNKNOWN && r.ordinal()==0 && m.ordinal()==0;
    }
    @Override public boolean getDefaultHasMaintenanceChecks(){return false;}
    @Override public boolean isCorrectMachinePart(ItemStack stack){return true;}
    @Override public void construct(ItemStack s,boolean hints){buildPiece(NAME,s,hints,4,4,12);}
    @Override public int survivalConstruct(ItemStack s,int n,ISurvivalBuildEnvironment env){
        return mMachine?-1:survivalBuildPiece(NAME,s,4,4,12,n,env,false,true);
    }
    @Override protected MultiblockTooltipBuilder createTooltip(){
        return new MultiblockTooltipBuilder().addMachineType("亚空间裂隙稳定器")
            .addInfo("为主环提供独立约束，稳定亚空间裂隙。")
            .addInfo("§c停机或拆除会切断本舱约束，裂隙失稳会清块并致死。")
            .beginStructureBlock(9,9,13,true).addController("连接颈中央，贴主环外壁，正面朝外")
            .addStructureInfo("震爆器面板点「安装位」查看六处侧挂坐标，沿正面向外投影。")
            .addEnergyHatch("外端中央 UIV+",1).toolTipFinisher();
    }
    @Override public ITexture[] getTexture(IGregTechTileEntity b,ForgeDirection s,ForgeDirection f,int c,boolean a,boolean r){
        return new ITexture[]{s==f?SubspaceBlocks.Front.STABILIZER.texture(a):PulseTile.casing};
    }
    @Override public boolean onRightclick(IGregTechTileEntity b,EntityPlayer p){
        if(b.isServerSide())FMLNetworkHandler.openGui(p,Industry.instance,4,b.getWorld(),b.getXCoord(),b.getYCoord(),b.getZCoord());
        return true;
    }
    private long lastDraw=Long.MIN_VALUE;
    private boolean inspected;
    private FaultList inspection;
    private int draw;
    int drawn(){
        long now=getBaseMetaTileEntity().getWorld().func_82737_E();
        return lastDraw>=now-1?draw:0;
    }
    private boolean loaded(){
        IGregTechTileEntity b=getBaseMetaTileEntity();
        ForgeDirection f=b.getFrontFacing();
        // A 13 by 9 footprint spans at most two chunks on each axis.
        for(int depth=0;depth<=12;depth+=12)for(int side=-4;side<=4;side+=8){
            int x=b.getXCoord()+depth*f.offsetX+side*f.offsetZ;
            int z=b.getZCoord()+depth*f.offsetZ-side*f.offsetX;
            if(!b.getWorld().func_72899_e(x,b.getYCoord(),z))return false;
        }
        return true;
    }
    boolean faces(int x,int z){
        IGregTechTileEntity b=getBaseMetaTileEntity();
        int dx=b.getXCoord()-x,dz=b.getZCoord()-z;
        ForgeDirection f=b.getFrontFacing();
        return dx*f.offsetX+dz*f.offsetZ==Math.max(Math.abs(dx),Math.abs(dz));
    }
    RiftLedger.Rift bound(){
        IGregTechTileEntity b=getBaseMetaTileEntity();
        for(RiftLedger.Rift r:RiftLedger.get(b.getWorld()).records){
            if(r.rotation<0 || b.getYCoord()!=r.y || !faces(r.x,r.z))continue;
            for(int i=0;i<6;i++)if(b.getXCoord()==r.x+RiftControl.x(i,r.rotation)
                && b.getZCoord()==r.z+RiftControl.z(i,r.rotation))return r;
        }
        return null;
    }
    void inspect(FaultList faults){
        inspection=faults;
        try{checkStructure(true,getBaseMetaTileEntity());}
        finally{inspection=null;}
    }
    @Override public boolean checkMachine(IGregTechTileEntity b,ItemStack s){
        inspected=loaded();
        if(!inspected)return false;
        if(inspection==null){
            if(!checkPiece(NAME,4,4,12))return false;
        }else{
            gregtech.api.structure.StructureChecker<StabilizerTile> checker=inspection.checker(this);
            Shape.DEF.iterate(NAME,b.getWorld(),getExtendedFacing(),b.getXCoord(),b.getYCoord(),b.getZCoord(),4,4,12,checker);
            if(!checker.success || inspection.count!=0)return false;
        }
        return source()!=null;
    }
    private IGregTechTileEntity source(){
        for(MTEHatch hatch:getExoticAndNormalEnergyHatchList()){
            if(hatch.isValid() && hatch.mTier>=MIN_TIER)return hatch.getBaseMetaTileEntity();
        }
        return null;
    }
    @Override protected String shortStatus() {
        switch (available()) {
            case RiftLedger.UNKNOWN: return "等待区块加载";
            case RiftLedger.INCOMPLETE: return "检查结构和能源仓";
            case RiftLedger.FORMED: return "已停机";
            case RiftLedger.UNPOWERED: return "供电不足";
            default: return drawn() > 0 ? "约束中" : "待机";
        }
    }
    int available(){
        if(!loaded()){
            inspected=false;
            return RiftLedger.UNKNOWN;
        }
        if(!inspected)return RiftLedger.UNKNOWN;
        if(!mMachine)return RiftLedger.INCOMPLETE;
        if(!getBaseMetaTileEntity().isAllowedToWork())return RiftLedger.FORMED;
        IGregTechTileEntity supply=source();
        if(supply==null)return RiftLedger.INCOMPLETE;
        return supply.getStoredEU()>0?RiftLedger.ACTIVE:RiftLedger.UNPOWERED;
    }
    int budget(){
        IGregTechTileEntity supply=source();
        return supply==null?0:(int)Math.min(RiftControl.CAPACITY,Math.max(0,supply.getStoredEU()));
    }
    boolean take(int eu){
        IGregTechTileEntity supply=source();
        long now=getBaseMetaTileEntity().getWorld().func_82737_E();
        if(eu<=0 || lastDraw==now || supply==null || supply.getStoredEU()<eu)return false;
        if(!supply.decreaseStoredEnergyUnits(eu,false))return false;
        lastDraw=now;
        draw=eu;
        return true;
    }
    @Override public void onPostTick(IGregTechTileEntity b,long tick){
        super.onPostTick(b,tick);
        if(!b.isServerSide())return;
        if((!inspected || !mMachine) && tick%40==0 && loaded())checkStructure(true,b);
        b.setActive(drawn()>0);
    }
    @Override public gregtech.api.recipe.check.CheckRecipeResult checkProcessing(){
        return gregtech.api.recipe.check.CheckRecipeResultRegistry.NO_RECIPE;
    }
}
