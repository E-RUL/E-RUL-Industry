package com.erul.industry;

import static com.erul.industry.EdenShape.*;
import static com.erul.industry.Industry.Part.*;
import static gregtech.api.recipe.check.CheckRecipeResultRegistry.*;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.util.MultiblockTooltipBuilder;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;

public final class EdenTile extends IndustryController<EdenTile> implements ISurvivalConstructable, gregtech.common.render.IMTERenderer {
    public static final int ID=31892;
    public static ItemStack controller;
    static final int[] thresholds={0,512,8192,65536};
    static final String[] INFO={"等待检查","等待母本","等待模块接入","稳定剂不足","成长阶段不足","供电不足",
        "等待投料","输出空间不足","生产中","异常增殖","检查主体结构","检查模块仓室","需要 UEV 能源仓","抑制信号偏离","失控冷却","已关机",
        "主控需要 UMV 能源仓"};
    static String statusText(int i) { return i < 0 ? "空机位" : i < INFO.length ? INFO[i] : "待机"; }
    @Override protected String shortStatus() {
        if (!mMachine) return statusText(status >= 10 ? status : 10);
        return getBaseMetaTileEntity().isAllowedToWork() ? statusText(displayStatus) : "已停机";
    }
    int docks,work,errors,displayStatus,progressLeft,progressTotal;
    boolean displayDark;
    private long powerTick=-1,spent;
    int growth,amount=4,rage,pending,first,status,activeSlots,failedSlots,remaining,total,visual;
    boolean guard=true,dark;
    final InventoryBasic modules=new InventoryBasic("edenModules",false,4){
        @Override public int func_70297_j_(){return 1;}
        @Override public void func_70296_d(){
            super.func_70296_d();
            if(getBaseMetaTileEntity()!=null)EdenTile.this.func_70296_d();
        }
    };
    static void register(){
        if(gregtech.api.GregTechAPI.METATILEENTITIES[ID]!=null)throw new IllegalStateException("Occupied Eden ID "+ID);
        controller=new EdenTile(ID).getStackForm(1);
        EdenModule.register();
        StatusHatch.register();
    }
    private EdenTile(int id){super(id,"erulindustry.eden","「伊甸园」-「失乐园」");}
    private EdenTile(String name){super(name);}
    @Override public EdenTile newMetaEntity(IGregTechTileEntity base){return new EdenTile(mName);}
    @Override public IStructureDefinition<EdenTile> getStructureDefinition(){return SHAPE;}
    @Override public boolean supportsVoidProtection(){return true;}
    @Override public gregtech.api.enums.VoidingMode getVoidingMode(){return gregtech.api.enums.VoidingMode.VOID_NONE;}
    @Override public boolean getDefaultHasMaintenanceChecks(){return false;}
    @Override public boolean isCorrectMachinePart(ItemStack s){return true;}
    @Override protected boolean supportsSlotAutomation(int i){return false;}
    @Override public void construct(ItemStack stack,boolean hints){buildPiece(NAME,stack,hints,R,ABOVE,FRONT);}
    @Override public int survivalConstruct(ItemStack stack,int budget,ISurvivalBuildEnvironment env){
        return mMachine?-1:survivalBuildPiece(NAME,stack,R,ABOVE,FRONT,budget,env,false,true);
    }
    long scan;
    private EdenCheck inspection;
    EdenCheck inspect(EntityPlayer player){
        EdenCheck run=new EdenCheck(this,player,new java.util.ArrayList<>());
        inspection=run;
        try{
            boolean formed=checkStructure(true,getBaseMetaTileEntity());
            run.report(formed);
        }finally{inspection=null;}
        return run;
    }
    @Override public boolean checkMachine(IGregTechTileEntity base,ItemStack stack){
        scan++;
        boolean valid;
        if(inspection!=null){
            SHAPE.iterate(NAME,base.getWorld(),getExtendedFacing(),base.getXCoord(),base.getYCoord(),base.getZCoord(),
                R,ABOVE,FRONT,inspection);
            valid=inspection.success;
        }else valid=checkPiece(NAME,R,ABOVE,FRONT);
        if(!valid){status=10;return false;}
        if(mMaxProgresstime>0 && mOutputBusses.isEmpty()){
            if(inspection!=null)inspection.condition(EdenCheck.OUTPUT);
            status=11;return false;
        }
        for(MTEHatch h:getExoticAndNormalEnergyHatchList())if(h.mTier>=10){
            if(status>=10)status=0;
            return true;
        }
        if(inspection!=null)inspection.condition(getExoticAndNormalEnergyHatchList().isEmpty()?EdenCheck.POWER:EdenCheck.LOW);
        status=12;return false;
    }
    @Override protected MultiblockTooltipBuilder createTooltip(){
        String where="任意白金矩阵外壳";
        return new MultiblockTooltipBuilder().addMachineType("血钢增殖与分化")
            .addInfo("保存血钢母本，为增殖和分化模块供能。")
            .beginStructureBlock(79,55,79,true).addController("绿线尽头，树心前 19 格、底层上 4 格，面朝走道")
            .addStructureInfo("沿绿线外退 6 或 12 格，左右各 3 格的橙色标记可装模块。")
            .addStructureInfo("四个机位可混装，模块正面朝向中间走道。")
            .addStructureInfo("输入总线按目标补母本，状态检测仓正面输出红石，均可替换白金外壳。")
            .addStructureInfo("母本上限 8192 团，有母本时每台模块基础 1 并行，每 128 团再加 1。")
            .addStructureInfo("累计增殖 "+thresholds[1]+" / "+thresholds[2]+" / "+thresholds[3]+" 团解锁基础分化、高级分化与全额产出。")
            .addStructureInfo("犽戎合金强化体需要至少一只 UMV 或更高等级的能源仓。")
            .addEnergyHatch("UEV+ / "+where,1)
            .toolTipFinisher();
    }
    @Override public ITexture[] getTexture(IGregTechTileEntity base,ForgeDirection side,ForgeDirection face,int color,boolean active,boolean redstone){
        return MatrixBlocks.controller(side,face,3);
    }
    @Override public boolean onRightclick(IGregTechTileEntity base,EntityPlayer p){
        if(base.isServerSide())FMLNetworkHandler.openGui(p,Industry.instance,1,base.getWorld(),base.getXCoord(),base.getYCoord(),base.getZCoord());
        return true;
    }
    static boolean module(ItemStack s){return s!=null && (s.func_77973_b()==GROWTH_MODULE.item() || s.func_77973_b()==BRANCH_MODULE.item());}
    static boolean seed(ItemStack s){return s!=null && s.func_77973_b()==BLOODSTEEL_CLUSTER.item();}
    static final int CAP=8192;
    int reserve,target;
    int seeds(){
        ItemStack one=getControllerSlot();
        return reserve+(seed(one)?one.field_77994_a:0);
    }
    int parallel(){return seeds()==0?0:1+seeds()/128;}
    // Only a normal-sized stack is exposed to vanilla slots and item packets.
    void refill(){
        if(reserve<=0 || getControllerSlot()!=null)return;
        int n=Math.min(reserve,64);
        func_70299_a(getControllerSlotIndex(),EdenRecipes.stack(BLOODSTEEL_CLUSTER,n));
        reserve-=n;func_70296_d();
    }
    int deposit(ItemStack s,int limit){
        if(!seed(s) || s.func_77942_o() || (getControllerSlot()!=null && !seed(getControllerSlot())))return 0;
        int n=Math.min(s.field_77994_a,Math.min(CAP,limit)-seeds());
        if(n<=0)return 0;
        s.field_77994_a-=n;reserve+=n;refill();func_70296_d();return n;
    }
    @Override protected boolean canUseControllerSlotForRecipe(){return false;}
    int stage(){return growth>=thresholds[3]?3:growth>=thresholds[2]?2:growth>=thresholds[1]?1:0;}
    boolean busy(){
        if(getBaseMetaTileEntity().isClientSide())return remaining>0;
        if(mMaxProgresstime>0)return true;
        for(int i=0;i<4;i++){
            EdenModule m=child(i);
            if(m!=null && m.mMaxProgresstime>0)return true;
        }
        return false;
    }
    long now(){return getBaseMetaTileEntity().getWorld().func_82737_E();}
    boolean ready(){
        return mMachine && mMaxProgresstime<=0 && getBaseMetaTileEntity().isAllowedToWork() && seed(getControllerSlot());
    }
    EdenModule child(int i){
        Object t=EdenModule.dock(getBaseMetaTileEntity(),i);
        if(!(t instanceof EdenModule))return null;
        EdenModule m=(EdenModule)t;
        return m.isValid() && m.parent()==this?m:null;
    }
    boolean supportsReinforcement(){
        // GT's getMaxInputVoltage() sums all hatches. Reinforcement requires an actual UMV hatch.
        for(MTEHatch h:getExoticAndNormalEnergyHatchList())if(h.mTier>=12 && h.isValid())return true;
        return false;
    }
    long available(EdenModule requester){
        long n=getMaxInputEu();
        for(int i=0;i<4;i++){
            EdenModule m=child(i);
            // A suspended UMV batch cannot draw power from a lower-tier controller.
            if(m!=null && m!=requester && m.mMachine && m.mMaxProgresstime>0
                    && m.getBaseMetaTileEntity().isAllowedToWork() && m.hasRequiredHatch(this))
                n=Math.max(0,n+Math.min(0,m.lEUt));
        }
        return Math.min(n,energy());
    }
    boolean draw(long eu){
        long tick=now();
        if(tick!=powerTick){spent=0;powerTick=tick;}
        if(eu<=0 || eu>getMaxInputEu()-spent || eu>energy() || !drainEnergyInput(eu))return false;
        spent+=eu;return true;
    }
    void credit(int n){
        growth=(int)Math.min(Integer.MAX_VALUE,(long)growth+n);func_70296_d();
    }
    @Override public void onPostTick(IGregTechTileEntity b,long tick){
        super.onPostTick(b,tick);
        if(!b.isServerSide())return;
        refill();
        docks=work=errors=progressLeft=progressTotal=0;displayDark=false;
        displayStatus=!mMachine?status:!seed(getControllerSlot())?1:2;
        if(mMaxProgresstime>0){
            work=activeSlots;errors=failedSlots;displayDark=dark;displayStatus=status;
            progressLeft=mMaxProgresstime-mProgresstime;progressTotal=mMaxProgresstime;
            return;
        }
        long time=now();
        for(int i=0;i<4;i++){
            EdenModule m=child(i);
            if(m==null)continue;
            boolean enabled=m.mMachine && m.getBaseMetaTileEntity().isAllowedToWork();
            docks|=(!m.mMachine?3:m.grow?1:2)<<(i*2);
            if(!ready())continue;
            if(displayStatus==2 || displayStatus==6)displayStatus=!m.mMachine?11:!enabled?0:m.displayStatus();
            if(enabled && m.mMaxProgresstime>0 && progressLeft==0){
                progressLeft=m.mMaxProgresstime-m.mProgresstime;progressTotal=m.mMaxProgresstime;
            }
            if(!enabled || time-m.lastWork>1 || time<m.lastWork)continue;
            work|=1<<i;displayDark|=m.dark;
            if(m.failed)errors|=1<<i;
        }
        if(work!=0)displayStatus=errors!=0?9:8;
    }
    long energy(){
        long n=0;
        for(MTEHatch h:getExoticAndNormalEnergyHatchList())if(h.isValid()){
            long eu=h.getBaseMetaTileEntity().getStoredEU();
            if(eu>Long.MAX_VALUE-n)return Long.MAX_VALUE;
            n+=Math.max(0,eu);
        }
        return n;
    }
    boolean space(ItemStack[] out){return out==null || out.length==0 || canOutputAll(out);}
    // Only pre-0.4 saves can still have an unfinished main-controller batch.
    @Override public CheckRecipeResult checkProcessing(){
        if(target>seeds() && !mInputBusses.isEmpty()){
            for(ItemStack s:getStoredInputs()){
                if(s!=getControllerSlot())deposit(s,target);
                if(seeds()>=target)break;
            }
            updateSlots();
        }
        return NO_RECIPE;
    }
    @Override public boolean onRunningTick(ItemStack stack){
        if(energy() < -lEUt){status=5;return false;}
        if(mProgresstime+1>=mMaxProgresstime && !space(mOutputItems)){status=7;return false;}
        status=failedSlots!=0?9:8;
        return super.onRunningTick(stack);
    }
    @Override public boolean addItemOutputs(ItemStack[] out){
        boolean ok=super.addItemOutputs(out);
        if(ok && out==mOutputItems && pending>0){
            credit(pending);
            pending=0;func_70296_d();
        }
        return ok;
    }
    @Override public void outputAfterRecipe(){
        super.outputAfterRecipe();
        pending=activeSlots=failedSlots=0;dark=false;status=0;
    }
    @Override public void onFirstTick(IGregTechTileEntity b){
        super.onFirstTick(b);
        if(b.isClientSide())EdenRenderer.track(this);
    }
    @Override public byte getUpdateData(){
        if(!mMachine || !seed(getControllerSlot()))return 0;
        int level=stage(),form=1+level*2;
        if(level<3 && (long)growth*2>=(long)thresholds[level]+thresholds[level+1])form++;
        int load=getBaseMetaTileEntity().isAllowedToWork()?Integer.bitCount(work):0;
        return (byte)(form | (load>0&&displayDark?8:0) | (load>0&&errors!=0?16:0) | Math.min(load,3)<<5);
    }
    @Override public void onValueUpdate(byte b){visual=b&127;}
    // GT invokes its TESR before the translucent glass pass.
    @Override public void renderTESR(double x,double y,double z,float partial){
        if((visual&7)!=0 && isValid())EdenRenderer.render(this,x,y,z,partial);
    }
    @Override public net.minecraft.util.AxisAlignedBB getRenderBoundingBox(int x,int y,int z){
        ForgeDirection f=getBaseMetaTileEntity().getFrontFacing();
        x-=HEART*f.offsetX;z-=HEART*f.offsetZ;y-=DECK;
        return net.minecraft.util.AxisAlignedBB.func_72330_a(x-R,y,z-R,x+R+1,y+66,z+R+1);
    }
    @Override public double getMaxRenderDistanceSquared(){return 192*192;}
    private void permanent(NBTTagCompound tag){
        tag.func_74768_a("edenReserve",reserve);tag.func_74768_a("edenTarget",target);
        tag.func_74768_a("edenGrowth",growth);
        tag.func_74768_a("edenAmount",amount);tag.func_74768_a("edenRage",rage);
        tag.func_74757_a("edenUnsafe",!guard);
        for(int i=0;i<4;i++){
            ItemStack part=modules.func_70301_a(i);
            if(module(part))tag.func_74782_a("edenSlot"+i,part.func_77955_b(new NBTTagCompound()));
            else tag.func_82580_o("edenSlot"+i);
        }
    }
    @Override public void setItemNBT(NBTTagCompound n){super.setItemNBT(n);permanent(n);}
    @Override public void saveNBTData(NBTTagCompound n){
        super.saveNBTData(n);permanent(n);
        n.func_74768_a("edenPending",pending);n.func_74768_a("edenActive",activeSlots);
        n.func_74768_a("edenFailed",failedSlots);n.func_74757_a("edenDark",dark);
        n.func_74768_a("edenFirst",first);
    }
    @Override public void loadNBTData(NBTTagCompound n){
        super.loadNBTData(n);
        reserve=Math.min(CAP,Math.max(0,n.func_74762_e("edenReserve")));
        target=Math.min(CAP,Math.max(0,n.func_74762_e("edenTarget")));
        growth=Math.max(0,n.func_74762_e("edenGrowth"));
        amount=n.func_74764_b("edenAmount")?Math.max(1,Math.min(16,n.func_74762_e("edenAmount"))):4;
        rage=Math.max(0,Math.min(amount/4,n.func_74762_e("edenRage")));
        guard=!n.func_74767_n("edenUnsafe");
        first=n.func_74762_e("edenFirst")&3;
        for(int i=0;i<4;i++){
            ItemStack part=ItemStack.func_77949_a(n.func_74775_l("edenSlot"+i));
            modules.func_70299_a(i,module(part)?part:null);
        }
        if(mMaxProgresstime>0){
            pending=Math.max(0,Math.min(384,n.func_74762_e("edenPending")));
            activeSlots=n.func_74762_e("edenActive")&15;failedSlots=n.func_74762_e("edenFailed")&15;
            dark=n.func_74767_n("edenDark");
        }
    }
}
