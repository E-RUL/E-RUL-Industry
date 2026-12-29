package com.erul.industry;

import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.*;
import static gregtech.api.recipe.check.CheckRecipeResultRegistry.*;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import gregtech.api.casing.Casings;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.util.MultiblockTooltipBuilder;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/** Physical production bay. A dock is defined by the two front faces, never by a saved tile reference. */
public final class EdenModule extends IndustryController<EdenModule> implements ISurvivalConstructable {
    public static final int GROW=31893,BRANCH=31894;
    static ItemStack growthController,branchController;
    // Looking from the entrance toward the tree. The bay faces look inward.
    static final int SIDE=3;
    static int distance(int i){return i<2?6:12;}
    static ForgeDirection outward(ForgeDirection f,int i){
        int sign=i%2==0?1:-1;
        for(ForgeDirection d:ForgeDirection.VALID_DIRECTIONS)
            if(d.offsetX==-sign*f.offsetZ && d.offsetZ==sign*f.offsetX && d.offsetY==0)return d;
        return ForgeDirection.UNKNOWN;
    }
    final boolean grow;
    int pending,status,lanes,recipe=-1;
    int batchSignal,batchFluid,batchYield;
    void inherit(EdenTile p){
        if(!grow || custom || p==null)return;
        amount=p.amount;rage=p.rage;guard=p.guard;custom=true;
        func_70296_d();
    }
    @Override public boolean onRightclick(IGregTechTileEntity base,net.minecraft.entity.player.EntityPlayer player){
        if(gregtech.api.util.GTUtil.hasMultiblockInputConfiguration(player.func_70694_bm()))return super.onRightclick(base,player);
        if(base.isServerSide()){
            inherit(parent());
            cpw.mods.fml.common.network.internal.FMLNetworkHandler.openGui(player,Industry.instance,2,
                base.getWorld(),base.getXCoord(),base.getYCoord(),base.getZCoord());
        }
        return true;
    }
    int amount=4,rage,activity=50,serial,cooldown,damage;
    boolean guard=true,custom;
    int setting(EdenTile p){return custom?amount:p.amount;}
    int dose(EdenTile p){return custom?rage:p.rage;}
    boolean safe(EdenTile p){return custom?guard:p.guard;}
    int tier(EdenTile p){
        return grow?(16*dose(p)+setting(p)-1)/setting(p):0;
    }
    // Draw once per committed batch. A parked machine cannot reroll the demand.
    int demand(EdenTile p){
        int k=tier(p);
        if(k==0)return 0;
        if(k==1)return 5;
        IGregTechTileEntity b=getBaseMetaTileEntity();
        int mix=serial*137+b.getXCoord()*31+b.getZCoord()*19;
        mix^=mix<<13;mix^=mix>>>17;mix^=mix<<5;
        int spread=k==2?4:k==3?6:7;
        return Math.max(1,Math.min(15,8+Math.floorMod(mix,spread*2+1)-spread
            +(activity-50)/5+(p.stage()==3?-1:0)));
    }
    int input(EdenTile p){
        if(tier(p)<=1)return tier(p)==0?0:5;
        IGregTechTileEntity b=getBaseMetaTileEntity();
        ForgeDirection f=b.getFrontFacing();
        // Signal into the casing immediately right of the controller as seen from the aisle.
        return Math.min(15,b.getWorld().func_72878_l(b.getXCoord()+f.offsetX+f.offsetZ,b.getYCoord(),
            b.getZCoord()+f.offsetZ-f.offsetX,f.ordinal()));
    }
    int signal=-1,previousInput=-1,previousStage=-1,previousCap=-1;
    @Override public byte getComparatorValue(ForgeDirection side){
        return grow && signal>=0?(byte)signal:0;
    }
    @Override public void onPostTick(IGregTechTileEntity b,long tick){
        if(b.isServerSide()){
            boolean recovered=cooldown==1;
            if(cooldown>0)cooldown--;
            EdenTile p=parent();
            inherit(p);
            int cap=p==null?0:p.parallel();
            int stage=p==null || !p.ready()?-1:p.stage();
            int actual=stage<0 || !grow?0:input(p);
            if(stage!=previousStage || actual!=previousInput || recovered || cap!=previousCap){
                previousCap=cap;
                scheduleRecipeCheck(gregtech.common.tileentities.machines.RecipeCheckReason.IMMEDIATE);
                previousInput=actual;previousStage=stage;
            }
            int next=p!=null && mMachine && tier(p)>1?15-demand(p):0;
            if(grow && next!=signal){
                signal=next;
                World w=b.getWorld();int x=b.getXCoord(),y=b.getYCoord(),z=b.getZCoord();
                w.func_147453_f(x,y,z,w.func_147439_a(x,y,z));
            }
        }
        super.onPostTick(b,tick);
    }
    boolean dark,failed,needsUmv;
    boolean hasRequiredHatch(EdenTile tree){
        return grow || recipe!=EdenRecipes.YARONG_BRANCH || tree.supportsReinforcement();
    }
    // Preserve status 5 for redstone power alarms while giving both panels the specific cause.
    int displayStatus(){return status==5 && needsUmv?16:status;}
    long lastWork=-100;
    static void register(){
        for(int id=GROW;id<=BRANCH;id++)if(gregtech.api.GregTechAPI.METATILEENTITIES[id]!=null)
            throw new IllegalStateException("Occupied Eden module ID "+id);
        growthController=new EdenModule(GROW,true).getStackForm(1);
        branchController=new EdenModule(BRANCH,false).getStackForm(1);
    }
    private EdenModule(int id,boolean g){
        super(id,g?"erulindustry.eden_growth":"erulindustry.eden_branch",g?"伊甸园增殖模块":"伊甸园分化模块");grow=g;
    }
    private EdenModule(String name,boolean g){super(name);grow=g;}
    @Override public EdenModule newMetaEntity(IGregTechTileEntity base){return new EdenModule(mName,grow);}
    @Override public RecipeMap<?> getRecipeMap(){return grow?EdenRecipes.GROW:EdenRecipes.BRANCH;}
    private static final class Shape {
        static final IStructureDefinition<EdenModule> DEF=IStructureDefinition.<EdenModule>builder()
            .addShape("bay",transpose(new String[][]{
                {"FHHHF","FTTTF","FGGGF","FHHHF"},
                {"FGGGF","GATAG","GATAG","FGGGF"},
                {"FF~FF","FHTHF","FHTHF","FFFFF"}}))
            .addElement('F',StatusHatch.optional(buildHatchAdder(EdenModule.class).atLeast(InputBus,OutputBus,InputHatch)
                .casingIndex(MatrixBlocks.textureId).hint(1).buildAndChain(MatrixBlocks.FRAME,0)))
            .addElement('G',Casings.ElectronPermeableNeutroniumCoatedGlass.asElement())
            .addElement('H',Casings.HighPowerCasing.asElement())
            .addElement('T',Casings.MysteriousCrystalPipeCasing.asElement())
            .addElement('A',isAir()).build();
    }
    @Override public IStructureDefinition<EdenModule> getStructureDefinition(){return Shape.DEF;}
    @Override public void construct(ItemStack s,boolean hints){buildPiece("bay",s,hints,2,2,0);}
    @Override public int survivalConstruct(ItemStack s,int budget,ISurvivalBuildEnvironment env){
        return mMachine?-1:survivalBuildPiece("bay",s,2,2,0,budget,env,false,true);
    }
    boolean shell;
    @Override protected String shortStatus() {
        if (!mMachine) return "检查模块结构与仓室";
        if (!getBaseMetaTileEntity().isAllowedToWork()) return "模块已关闭";
        EdenTile tree = parent();
        if (tree == null) return "未连接主控";
        if (!tree.ready()) return tree.seeds() == 0 ? "缺少母本" : "主控未就绪";
        return cooldown > 0 ? "失控冷却" : EdenTile.statusText(displayStatus());
    }
    String missing(){
        return (mInputBusses.isEmpty()?" 输入总线":"")+(mOutputBusses.isEmpty()?" 输出总线":"")+(mInputHatches.isEmpty()?" 流体输入仓":"");
    }
    @Override public void checkMachine(IGregTechTileEntity b,ItemStack s,java.util.List<gregtech.api.structure.error.StructureError> errors){
        scan++;
        shell=inspection==null?checkPiece("bay",2,2,0,errors):inspectPiece();
        if(!shell){if(inspection!=null)checkPiece("bay",2,2,0,errors);return;}
        checkHatchMin(errors,InputBus,1);
        checkHatchMin(errors,OutputBus,1);
        checkHatchMin(errors,InputHatch,1);
    }
    long scan;
    private FaultList inspection;
    boolean inspect(FaultList targets){
        inspection=targets;
        try{return checkStructure(true,getBaseMetaTileEntity());}
        finally{inspection=null;}
    }
    private boolean inspectPiece(){
        IGregTechTileEntity b=getBaseMetaTileEntity();
        gregtech.api.structure.StructureChecker<EdenModule> run=inspection.checker(this);
        Shape.DEF.iterate("bay",b.getWorld(),getExtendedFacing(),b.getXCoord(),b.getYCoord(),b.getZCoord(),2,2,0,run);
        return run.success;
    }
    @Override public boolean checkMachine(IGregTechTileEntity b,ItemStack s){
        scan++;
        return checkPiece("bay",2,2,0) && missing().isEmpty();
    }
    @Override public boolean supportsVoidProtection(){return true;}
    @Override public gregtech.api.enums.VoidingMode getVoidingMode(){return gregtech.api.enums.VoidingMode.VOID_NONE;}
    @Override public boolean getDefaultHasMaintenanceChecks(){return false;}
    @Override public boolean isCorrectMachinePart(ItemStack s){return true;}
    @Override protected boolean supportsSlotAutomation(int i){return false;}
    @Override protected MultiblockTooltipBuilder createTooltip(){
        String where="模块白金外壳";
        return new MultiblockTooltipBuilder().addMachineType(grow?"血钢增殖":"血钢分化")
            .addInfo(grow ? "利用伊甸园的母本增殖血钢干细胞团。" : "将血钢干细胞团分化为专用组织。")
            .beginStructureBlock(5,3,4,true).addController("正面底边中央，朝向中间走道")
            .addStructureInfo("沿总控绿线外退 6 或 12 格。")
            .addStructureInfo("向左或右 3 格，在橙色标记上放模块主机。")
            .addStructureInfo("总控供电与保种，物料接本模块。白金外壳可换状态检测仓。")
            .addStructureInfo(grow ? "原液、熔融基底和稳定剂分仓接入。抑制信号接主机右邻外壳正面。"
                : "强化分化从成熟期开放。主控接 UMV 及以上能源仓，熔融哈尔接本模块。")
            .addInputBus(where,1).addOutputBus(where,1).addInputHatch(where,1).toolTipFinisher();
    }
    @Override public ITexture[] getTexture(IGregTechTileEntity b,ForgeDirection side,ForgeDirection face,int color,boolean active,boolean redstone){
        return MatrixBlocks.controller(side,face,grow?4:5);
    }
    private static Object at(IGregTechTileEntity b,int x,int y,int z,ForgeDirection face){
        World w=b.getWorld();
        if(!w.func_72899_e(x,y,z))return null;
        TileEntity te=w.func_147438_o(x,y,z);
        if(!(te instanceof IGregTechTileEntity) || te.func_145837_r())return null;
        IGregTechTileEntity other=(IGregTechTileEntity)te;
        return other.getFrontFacing()==face?other.getMetaTileEntity():null;
    }
    static Object dock(IGregTechTileEntity main,int i){
        ForgeDirection f=main.getFrontFacing();
        if(f.offsetY!=0 || f==ForgeDirection.UNKNOWN)return null;
        ForgeDirection side=outward(f,i);
        return at(main,main.getXCoord()+f.offsetX*distance(i)+side.offsetX*SIDE,main.getYCoord(),
            main.getZCoord()+f.offsetZ*distance(i)+side.offsetZ*SIDE,side.getOpposite());
    }
    EdenTile parent(){
        IGregTechTileEntity b=getBaseMetaTileEntity();
        ForgeDirection side=b.getFrontFacing().getOpposite();
        if(side.offsetY!=0 || side==ForgeDirection.UNKNOWN)return null;
        for(int i=0;i<4;i++){
            ForgeDirection f=outward(side,i^1);
            Object t=at(b,b.getXCoord()-f.offsetX*distance(i)-side.offsetX*SIDE,b.getYCoord(),
                b.getZCoord()-f.offsetZ*distance(i)-side.offsetZ*SIDE,f);
            if(t instanceof EdenTile && ((EdenTile)t).isValid())return (EdenTile)t;
        }
        return null;
    }
    boolean space(ItemStack[] out){return out==null || out.length==0 || canOutputAll(out);}
    CheckRecipeResult waitFor(int code){status=code;return code==7?ITEM_OUTPUT_FULL:NO_RECIPE;}
    @Override public CheckRecipeResult checkProcessing(){
        pending=lanes=damage=0;recipe=-1;dark=failed=needsUmv=false;
        if(cooldown>0)return waitFor(14);
        EdenTile p=parent();
        if(p==null || !p.ready())return waitFor(1);
        if(grow && (tier(p)>0 && p.stage()<1 || tier(p)>1 && p.stage()<2))return waitFor(4);
        return new EdenBatch(this,p).start();
    }
    @Override public boolean onRunningTick(ItemStack stack){
        EdenTile p=parent();
        if(p==null || !p.ready() || !getBaseMetaTileEntity().isAllowedToWork()){status=1;return false;}
        if(mProgresstime+1>=mMaxProgresstime && !space(mOutputItems)){status=7;return false;}
        needsUmv=!hasRequiredHatch(p);
        if(needsUmv || !p.draw(-lEUt)){status=5;return false;}
        lastWork=p.now();status=failed?9:8;
        return true;
    }
    @Override public boolean addItemOutputs(ItemStack[] out){
        boolean ok=super.addItemOutputs(out);
        if(ok && out==mOutputItems && pending>0){
            EdenTile p=parent();
            if(p!=null)p.credit(pending);
            pending=0;func_70296_d();
        }
        return ok;
    }
    @Override public void outputAfterRecipe(){
        super.outputAfterRecipe();
        if(damage==4){cooldown=600;activity=50;status=14;}
        damage=lanes=0;recipe=-1;
    }
    private void settings(NBTTagCompound n){
        n.func_74757_a("own",custom);n.func_74757_a("unsafe",!guard);
        n.func_74768_a("amount",amount);n.func_74768_a("rage",rage);
        n.func_74768_a("activity",activity);n.func_74768_a("serial",serial);n.func_74768_a("cool",cooldown);
    }
    @Override public void setItemNBT(NBTTagCompound n){super.setItemNBT(n);settings(n);}
    @Override public void saveNBTData(NBTTagCompound n){
        super.saveNBTData(n);settings(n);
        n.func_74768_a("batchSignal",batchSignal);n.func_74768_a("batchFluid",batchFluid);n.func_74768_a("batchYield",batchYield);
        n.func_74768_a("lanes",lanes);n.func_74768_a("damage",damage);n.func_74768_a("kind",recipe);
        n.func_74768_a("bayPending",pending);n.func_74757_a("bayDark",dark);n.func_74757_a("bayFailed",failed);
    }
    @Override public void loadNBTData(NBTTagCompound n){
        super.loadNBTData(n);
        custom=n.func_74767_n("own");guard=!n.func_74767_n("unsafe");
        amount=n.func_74764_b("amount")?Math.max(1,Math.min(16,n.func_74762_e("amount"))):4;rage=Math.max(0,Math.min(amount/4,n.func_74762_e("rage")));
        serial=n.func_74762_e("serial");cooldown=Math.max(0,n.func_74762_e("cool"));
        activity=n.func_74764_b("activity")?Math.max(0,Math.min(100,n.func_74762_e("activity"))):50;
        batchSignal=n.func_74762_e("batchSignal");batchFluid=n.func_74762_e("batchFluid");
        batchYield=n.func_74762_e("batchYield");
        lanes=n.func_74762_e("lanes");damage=n.func_74762_e("damage");recipe=n.func_74762_e("kind");
        dark=n.func_74767_n("bayDark");failed=n.func_74767_n("bayFailed");
        pending=grow && mMaxProgresstime>0?Math.max(0,Math.min(10400,n.func_74762_e("bayPending"))):0;
    }
}
