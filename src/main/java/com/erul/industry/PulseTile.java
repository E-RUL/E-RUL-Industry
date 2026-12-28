package com.erul.industry;

import static com.erul.industry.PulseLayout.*;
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
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public final class PulseTile extends IndustryController<PulseTile> implements ISurvivalConstructable {
    public static final int ID=31896;
    public static final int IDLE=0, SURVEY=1, MAPPED=2, CHARGE=3, PAUSE=4, READY=5, SHOT=6, OPEN=7;
    public static final int SCAN=120, MIN_TIER=11;
    public static final long SAMPLE=7864320L, TARGET=31457280L*400, MAX_DRAW=125829120L;
    public static ItemStack item;
    static ITexture casing;
    static int skin;
    private static final String NAME="pulse";
    static void register(){
        if(gregtech.api.GregTechAPI.METATILEENTITIES[ID]!=null)throw new IllegalStateException("MTE occupied "+ID);
        item=new PulseTile(ID).getStackForm(1);
        PulseSignal.init();
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new RiftLedger.Events());
        ErosionImpact.register();
    }
    static void texture(){
        skin=MatrixBlocks.textureId+1;
        casing=new PulseSkin();
        gregtech.api.enums.Textures.BlockIcons.setCasingTextureForId(skin,casing);
    }
    private static class Shape {
        static final IStructureDefinition<PulseTile> DEF=make();
        static IStructureDefinition<PulseTile> make(){
            com.gtnewhorizon.structurelib.structure.StructureDefinition.Builder<PulseTile> b=IStructureDefinition.<PulseTile>builder();
            b.addShape(NAME,transpose(MAP));
            for(int i=0;i<KEYS.length();i++){
                SubspaceBlocks.Part p=SubspaceBlocks.Part.values()[i];
                b.addElement(KEYS.charAt(i),ofBlock(p.block(),p.meta));
            }
            return b.addElement('P',StatusHatch.optional(buildHatchAdder(PulseTile.class)
                .atLeast(Energy.or(ExoticEnergy)).casingIndex(skin).hint(1)
                .buildAndChain(SubspaceBlocks.STOCK,0))).build();
        }
    }
    private PulseTile(int id){super(id,"erulindustry.void_pulse","Void Energy Seismic Probe");}
    private PulseTile(String n){super(n);}
    @Override public PulseTile newMetaEntity(IGregTechTileEntity b){return new PulseTile(mName);}
    @Override public IStructureDefinition<PulseTile> getStructureDefinition(){return Shape.DEF;}
    @Override protected IAlignmentLimits getInitialAlignmentLimits(){
        return (f,r,m)->f.offsetY==0 && f!=ForgeDirection.UNKNOWN && r.ordinal()==0 && m.ordinal()==0;
    }
    @Override public boolean getDefaultHasMaintenanceChecks(){return false;}
    @Override public boolean isCorrectMachinePart(ItemStack stack){return true;}
    @Override public void construct(ItemStack s,boolean hints){buildPiece(NAME,s,hints,R,ABOVE,0);}
    @Override public int survivalConstruct(ItemStack s,int n,ISurvivalBuildEnvironment env){
        return mMachine?-1:survivalBuildPiece(NAME,s,R,ABOVE,0,n,env,false,true);
    }
    @Override protected MultiblockTooltipBuilder createTooltip(){
        return new MultiblockTooltipBuilder().addMachineType("虚能探测震爆器")
            .addInfo("探测空间壁垒，在主环中心打开亚空间裂隙。")
            .addInfo("§c失稳会清空半径 192～384 格球内方块，命中致死。")
            .addInfo("§c拆除震爆器后裂隙仍在。")
            .beginStructureBlock(95,41,95,true).addController("正面朝外，距底面 20 格")
            .addStructureInfo("主控上下各留 20 格，圆心上下各留 26 格。推荐 Y=96。")
            .addStructureInfo("点「安装位」高亮六处稳定器侧挂位。保持主环与附属舱加载。")
            .addEnergyHatch("UIV+ · 面板两侧 12 处可换仓，支持状态检测仓",1).toolTipFinisher();
    }
    @Override public ITexture[] getTexture(IGregTechTileEntity b,ForgeDirection s,ForgeDirection f,int c,boolean a,boolean r){
        return new ITexture[]{s==f?SubspaceBlocks.Front.PULSE.texture(a):casing};
    }
    @Override public boolean onRightclick(IGregTechTileEntity b,EntityPlayer p){
        if(b.isServerSide())FMLNetworkHandler.openGui(p,Industry.instance,3,b.getWorld(),b.getXCoord(),b.getYCoord(),b.getZCoord());
        return true;
    }
    long scan,eu,rate,nextCheck;
    static final String[] NAMES={"待机","空间探测","探测完成","环形蓄能","蓄能暂停","震爆就绪","震爆释放","裂隙监测"};
    static final String[] WARN={"","结构缺损","需要 UIV 能源仓","区块状态未知","目标已改变","已有裂隙或记录","中央上下受阻"};
    int phase,steps,problem,ports;
    @Override protected String shortStatus() {
        if (phase == OPEN && RiftLedger.count(ports, RiftLedger.ACTIVE) == 0) return "§c裂隙缺少有效约束";
        if (problem > 0 && problem < WARN.length) return WARN[problem];
        if (!mMachine) return "结构未成型";
        if (phase < SHOT && !getBaseMetaTileEntity().isAllowedToWork()) return "已停机";
        if (phase == CHARGE && rate == 0) return "等待供电";
        return phase >= 0 && phase < NAMES.length ? NAMES[phase] : "等待检查";
    }
    private FaultList inspection;
    String token(){return shot;}
    private String shot="";
    private int tx,ty,tz,dim;
    int x(){IGregTechTileEntity b=getBaseMetaTileEntity();return b.getXCoord()-R*b.getFrontFacing().offsetX;}
    int z(){IGregTechTileEntity b=getBaseMetaTileEntity();return b.getZCoord()-R*b.getFrontFacing().offsetZ;}
    int y(){return getBaseMetaTileEntity().getYCoord();}
    World world(){return getBaseMetaTileEntity().getWorld();}
    boolean loaded(){
        World w=world();int a=x(),c=z();
        for(int i=(a-R)>>4;i<=((a+R)>>4);i++)for(int k=(c-R)>>4;k<=((c+R)>>4);k++)
            if(!w.func_72899_e(i<<4,y(),k<<4))return false;
        return true;
    }
    boolean inspect(FaultList list){
        inspection=list;
        try{return checkStructure(true,getBaseMetaTileEntity());}
        finally{inspection=null;}
    }
    @Override public boolean checkMachine(IGregTechTileEntity b,ItemStack s){
        scan++;problem=0;
        if(!loaded()){problem=3;return false;}
        boolean shape;
        if(inspection==null)shape=checkPiece(NAME,R,ABOVE,0);
        else{
            gregtech.api.structure.StructureChecker<PulseTile> run=inspection.checker(this);
            Shape.DEF.iterate(NAME,world(),getExtendedFacing(),b.getXCoord(),y(),b.getZCoord(),R,ABOVE,0,run);
            shape=run.success && inspection.count==0;
        }
        if(!shape){problem=1;return false;}
        for(MTEHatch h:getExoticAndNormalEnergyHatchList())if(h.isValid() && h.mTier>=MIN_TIER)return true;
        problem=2;return false;
    }
    private boolean target(){
        return tx==x() && ty==y() && tz==z() && dim==world().field_73011_w.field_76574_g;
    }
    int rotation(){return RiftControl.rotation(getBaseMetaTileEntity().getFrontFacing());}
    RiftLedger.Rift rift(){return RiftLedger.get(world()).near(x(),y(),z());}
    boolean verifyTarget(){
        if(!loaded() || RiftLedger.count(ports=RiftLedger.sensors(world(),x(),y(),z(),rotation()),0)>0){problem=3;return false;}
        if(!target()){problem=4;return false;}
        World w=world();
        int x=x(),y=y(),z=z();
        if(RiftLedger.get(w).obstructed(x,y,z)){problem=5;return false;}
        if(y-RiftControl.HALF<0 || y+RiftControl.HALF>=w.func_72800_K()){
            problem=6;return false;
        }
        for(int dy=-RiftControl.HALF;dy<=RiftControl.HALF;dy++){
            int radius2=Math.max(RiftControl.THROAT*RiftControl.THROAT,RiftControl.OUTER*RiftControl.OUTER-dy*dy);
            int radius=(int)Math.sqrt(radius2);
            for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
                if(dx*dx+dz*dz<=radius2 && !w.func_147437_c(x+dx,y+dy,z+dz)){
                    problem=6;return false;
                }
            }
        }
        problem=0;return true;
    }
    boolean command(int op){
        IGregTechTileEntity b=getBaseMetaTileEntity();
        if(!b.isServerSide() || !b.isAllowedToWork() || !mMachine)return false;
        if(op==1 && phase==IDLE){
            if(!checkStructure(true,b))return false;
            tx=x();ty=y();tz=z();dim=world().field_73011_w.field_76574_g;
            if(!verifyTarget())return false;
            steps=0;phase=SURVEY;shot=java.util.UUID.randomUUID().toString();
        }else if(op==2 && (phase==MAPPED || phase==PAUSE)){
            if(!verifyTarget())return false;
            phase=CHARGE;
        }else if(op==3 && phase==CHARGE)phase=PAUSE;
        else if(op==5 && phase==READY && eu==TARGET){
            if(!checkStructure(true,b) || !verifyTarget())return false;
            RiftLedger.Rift created=RiftLedger.get(world()).commit(world(),x(),y(),z(),shot);
            if(created==null)return false;
            created.rotation=rotation();phase=SHOT;eu=0;
        }else return false;
        func_70296_d();return true;
    }
    boolean testOwner(EntityPlayer player,RiftLedger.Rift r){
        return r!=null && r.opened() && player.field_71075_bZ.field_75098_d && player.func_70003_b(2,"erulpulse")
            && r.tester.equals(player.func_110124_au().toString()) && r.id.equals(shot) && target()
            && r.dimension==dim && r.x==tx && r.y==ty && r.z==tz;
    }
    boolean clearTest(EntityPlayer player,String expected){
        RiftLedger.Rift r=rift();
        if(!testOwner(player,r) || !shot.equals(expected) || !loaded())return false;
        RiftLedger ledger=RiftLedger.get(world());
        if(!ledger.records.remove(r))return false;
        ledger.func_76185_a();
        PulseSignal.send(world(),tx,ty,tz,-1,0,0,0,shot,false);
        shot="";phase=IDLE;steps=problem=0;eu=rate=0;func_70296_d();
        return true;
    }
    private long draw(long wanted){
        long left=wanted;
        for(MTEHatch h:getExoticAndNormalEnergyHatchList()){
            if(!h.isValid() || h.mTier<MIN_TIER || h.mTier>=gregtech.api.enums.GTValues.V.length)continue;
            IGregTechTileEntity source=h.getBaseMetaTileEntity();
            long take=Math.min(left,Math.min(source.getStoredEU(),gregtech.api.enums.GTValues.V[h.mTier]));
            if(take>0 && source.decreaseStoredEnergyUnits(take,false))left-=take;
            if(left==0)break;
        }
        return wanted-left;
    }
    @Override public gregtech.api.recipe.check.CheckRecipeResult checkProcessing(){
        return gregtech.api.recipe.check.CheckRecipeResultRegistry.NO_RECIPE;
    }
    @Override public void onPostTick(IGregTechTileEntity b,long tick){
        super.onPostTick(b,tick);
        if(!b.isServerSide())return;
        b.setActive(rate > 0);
        rate=0;
        if(tick%40==0 && !mMachine && problem==3 && loaded())checkStructure(true,b);
        if(tick%20==0)ports=RiftLedger.sensors(world(),x(),y(),z(),rotation());
        RiftLedger.Rift r=rift();
        if(r!=null){
            if(shot.equals(r.id) && (phase!=(r.opened()?OPEN:SHOT)||eu!=0)){
                phase=r.opened()?OPEN:SHOT;eu=0;func_70296_d();
            }
            return;
        }
        if(phase>=SHOT){
            phase=IDLE;shot="";steps=problem=0;eu=rate=0;func_70296_d();return;
        }
        if(phase==IDLE || !b.isAllowedToWork() || !mMachine)return;
        if(!target()){problem=4;return;}
        if(problem==4)problem=0;
        if(!loaded()){problem=3;return;}
        if(problem==3)problem=0;
        if(phase==SURVEY){
            long cost=SAMPLE;
            for(MTEHatch h:getExoticAndNormalEnergyHatchList()){
                if(!h.isValid() || h.mTier<MIN_TIER)continue;
                IGregTechTileEntity source=h.getBaseMetaTileEntity();
                if(source.getStoredEU()>=cost && source.decreaseStoredEnergyUnits(cost,false)){
                    rate=cost;if(++steps>=SCAN){
                        if(verifyTarget())phase=MAPPED;
                        else{phase=IDLE;steps=0;}
                    }
                    break;
                }
            }
        }else if(phase==CHARGE){
            rate=draw(Math.min(MAX_DRAW,TARGET-eu));eu+=rate;
            if(eu==TARGET)phase=READY;
        }
        if(rate>0)func_70296_d();
        if(tick%4==0)PulseSignal.send(world(),x(),y(),z(),phase,steps,(int)(eu*10000/TARGET),rate>0?1:0,shot,true);
    }
    @Override public void saveNBTData(NBTTagCompound n){
        super.saveNBTData(n);
        n.func_74772_a("capacitor",eu);n.func_74768_a("pulsePhase",phase);n.func_74768_a("survey",steps);
        n.func_74778_a("shot",shot);n.func_74768_a("px",tx);n.func_74768_a("py",ty);n.func_74768_a("pz",tz);n.func_74768_a("pd",dim);
    }
    @Override public void loadNBTData(NBTTagCompound n){
        super.loadNBTData(n);
        eu=Math.max(0,Math.min(TARGET,n.func_74763_f("capacitor")));phase=n.func_74762_e("pulsePhase");steps=n.func_74762_e("survey");
        shot=n.func_74779_i("shot");tx=n.func_74762_e("px");ty=n.func_74762_e("py");tz=n.func_74762_e("pz");dim=n.func_74762_e("pd");
    }
}

