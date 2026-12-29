package com.erul.industry;

import static com.erul.industry.MatrixLayout.*;
import static com.erul.industry.MatrixShape.*;
import static gregtech.api.recipe.check.CheckRecipeResultRegistry.*;

import WayofTime.alchemicalWizardry.api.items.interfaces.IBloodOrb;
import WayofTime.alchemicalWizardry.api.soulNetwork.SoulNetworkHandler;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.MultiblockTooltipBuilder;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

public final class MatrixTile extends IndustryController<MatrixTile> implements ISurvivalConstructable {
    enum State { STRUCTURE, ORB, BIND, INPUT, LOW, RUN, FULL, HOLD, COMPLETE, RAMPANT, POWER, TIER, MISSING_IN, MISSING_OUT, READY, OFF }
    State state=State.STRUCTURE;
    @Override protected String shortStatus() {
        return "erul.matrix." + (mMachine && !getBaseMetaTileEntity().isAllowedToWork() ? State.OFF : state).name();
    }
    int remaining,total,count,limit=16,balance,required,buses,stock;
    final int[] levels=new int[2];
    boolean followTeam=true;
    private int[] pendingLevels;

    MatrixTile(int id){super(id,"erulindustry.life_matrix","Primordial Life Empowerment Matrix");}
    private MatrixTile(String name){super(name);}
    @Override public MatrixTile newMetaEntity(IGregTechTileEntity base){return new MatrixTile(mName);}
    @Override public IStructureDefinition<MatrixTile> getStructureDefinition(){return SHAPE;}
    @Override public RecipeMap<?> getRecipeMap(){return BloodsteelRecipes.INFUSION;}
    @Override public boolean supportsVoidProtection(){return true;}
    @Override public gregtech.api.enums.VoidingMode getVoidingMode(){return gregtech.api.enums.VoidingMode.VOID_NONE;}
    @Override public boolean getDefaultHasMaintenanceChecks(){return false;}
    @Override public boolean isCorrectMachinePart(ItemStack stack){return true;}
    @Override public void construct(ItemStack stack,boolean hints){
        buildPiece(NAME,stack,hints,RADIUS,TOP,0);
    }
    @Override public int survivalConstruct(ItemStack stack,int budget,ISurvivalBuildEnvironment env){
        return mMachine?-1:survivalBuildPiece(NAME,stack,RADIUS,TOP,0,budget,env,false,true);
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
        gregtech.api.structure.StructureChecker<MatrixTile> run=inspection.checker(this);
        SHAPE.iterate(NAME,b.getWorld(),getExtendedFacing(),b.getXCoord(),b.getYCoord(),b.getZCoord(),RADIUS,TOP,0,run);
        return run.success;
    }
    @Override public boolean checkMachine(IGregTechTileEntity base,ItemStack stack){
        scan++;
        buses=0;
        boolean shape=inspection==null?checkPiece(NAME,RADIUS,TOP,0):inspectPiece();
        if(!mInputBusses.isEmpty())buses|=1;
        if(!mOutputBusses.isEmpty())buses|=2;
        for(MTEHatch h:getExoticAndNormalEnergyHatchList())if(h.mTier>=9)buses|=4;
        if(!shape || buses!=7){
            state=!shape?State.STRUCTURE:(buses&1)==0?State.MISSING_IN:(buses&2)==0?State.MISSING_OUT:State.TIER;
            return false;
        }
        if(state==State.STRUCTURE || state==State.TIER || state==State.MISSING_IN || state==State.MISSING_OUT)
            state=State.READY;
        return true;
    }
    @Override protected MultiblockTooltipBuilder createTooltip(){
        String where=StatCollector.func_74838_a("tile.erulindustry.matrix_frame.name");
        return new MultiblockTooltipBuilder().addMachineType(StatCollector.func_74838_a("erul.matrix.ritual"))
            .addInfo("引导灵魂网络中的生命精华，活化原初干细胞。")
            .beginStructureBlock(47,14,47,true).addController("正面底边中央，朝外")
            .addStructureInfo(StatCollector.func_74838_a("erul.matrix.orb"))
            .addStructureInfo("白金外壳可换下列仓室或状态检测仓，检测仓正面输出红石。")
            .addInputBus(where,1).addOutputBus(where,1).addEnergyHatch("UHV+ / "+where,1)
            .toolTipFinisher();
    }
    @Override public ITexture[] getTexture(IGregTechTileEntity base,ForgeDirection side,
            ForgeDirection face,int color,boolean active,boolean redstone){
        return MatrixBlocks.controller(side,face,1);
    }
    @Override public boolean onRightclick(IGregTechTileEntity base,EntityPlayer player){
        if(base.isServerSide())FMLNetworkHandler.openGui(player,Industry.instance,0,base.getWorld(),base.getXCoord(),base.getYCoord(),base.getZCoord());
        return true;
    }
    @Override public void onFirstTick(IGregTechTileEntity base){
        super.onFirstTick(base);
        if(base.isClientSide())MatrixRenderer.track(this);
        else syncResearch();
    }
    void syncResearch(){
        IGregTechTileEntity base=getBaseMetaTileEntity();
        if(base==null || !base.isServerSide())return;
        ResearchData.Team team=ResearchHub.team(base);
        if(team==null){
            levels[0]=levels[1]=0;
            return;
        }
        if(pendingLevels!=null){
            team.mergeMatrix(pendingLevels);
            pendingLevels=null;
            base.func_70296_d();
        }
        levels[0]=team.matrix[0];
        levels[1]=team.matrix[1];
        int next=followTeam?maxBatch():Math.min(maxBatch(),limit);
        if(limit!=next){limit=next;base.func_70296_d();}
    }
    static boolean isOrb(ItemStack stack){return stack!=null && stack.func_77973_b() instanceof IBloodOrb;}
    static String owner(ItemStack orb){
        return !isOrb(orb) || orb.func_77978_p()==null?"":SoulNetworkHandler.getOwnerName(orb);
    }
    boolean busy(){return getBaseMetaTileEntity().isClientSide()?remaining>0:mMaxProgresstime>0;}
    int maxBatch(){return Ritual.LIMITS[3+levels[1]];}
    void refreshBalance(){
        String user=owner(getControllerSlot());
        balance=user.trim().isEmpty()?0:SoulNetworkHandler.getCurrentEssence(user);
    }
    private CheckRecipeResult waitFor(State reason){
        state=reason;
        return reason==State.FULL?ITEM_OUTPUT_FULL:NO_RECIPE;
    }
    private boolean powered(long cost){
        for(MTEHatch h:getExoticAndNormalEnergyHatchList()){
            if(h.isValid())cost-=h.getBaseMetaTileEntity().getStoredEU();
            if(cost<=0)return true;
        }
        return false;
    }
    @Override public CheckRecipeResult checkProcessing(){
        IGregTechTileEntity base=getBaseMetaTileEntity();
        syncResearch();
        required=balance=stock=count=0;
        if((buses&4)==0)return waitFor(State.TIER);
        if(base.getWorld().func_72864_z(base.getXCoord(),base.getYCoord(),base.getZCoord()))return waitFor(State.HOLD);
        ItemStack orb=getControllerSlot();
        if(!isOrb(orb))return waitFor(State.ORB);
        String user=owner(orb);
        if(user.trim().isEmpty())return waitFor(State.BIND);
        balance=SoulNetworkHandler.getCurrentEssence(user);
        // GT opens and closes bus transactions around checkProcessing, including ME hatches.
        List<ItemStack> inputs=getStoredInputs();
        for(ItemStack s:inputs)if(s!=null && s.func_77973_b()==Industry.Part.PRIMAL_STEM_CELL.item())
            stock=(int)Math.min(Integer.MAX_VALUE,(long)stock+s.field_77994_a);
        int amount=Math.min(Math.min(limit,maxBatch()),stock);
        if(amount<=0)return waitFor(State.INPUT);
        ItemStack[] items=inputs.toArray(new ItemStack[0]);
        GTRecipe recipe=getRecipeMap().findRecipeQuery().items(items).voltage(getMaxInputVoltage()).find();
        if(recipe==null || !recipe.mEnabled || !recipe.isRecipeInputEqual(false,false,amount,null,items))
            return waitFor(State.INPUT);
        ItemStack normal=recipe.mOutputs[0].func_77946_l(),rampant=((ItemStack)recipe.mSpecialItems).func_77946_l();
        normal.field_77994_a=rampant.field_77994_a=amount;
        if(!canOutputAll(new ItemStack[]{normal}) || !canOutputAll(new ItemStack[]{rampant}))return waitFor(State.FULL);
        required=Ritual.cost(amount);
        if(balance<required)return waitFor(State.LOW);
        if(!powered(recipe.mEUt))return waitFor(State.POWER);
        if(SoulNetworkHandler.syphonFromNetwork(user,required)!=required)return waitFor(State.LOW);
        recipe.isRecipeInputEqual(true,false,amount,null,items);
        updateSlots();
        stock-=amount;balance-=required;count=amount;
        mOutputItems=new ItemStack[]{Ritual.rampant(base.getWorld().field_73012_v,amount,levels[0])?rampant:normal};
        lEUt=-recipe.mEUt;
        mMaxProgresstime=recipe.mDuration;
        mEfficiency=mEfficiencyIncrease=10000;
        state=State.RUN;
        return SUCCESSFUL;
    }
    @Override public boolean onRunningTick(ItemStack stack){
        if(!powered(-lEUt)){state=State.POWER;return false;}
        if(mProgresstime+1>=mMaxProgresstime && !canOutputAll(mOutputItems)){state=State.FULL;return false;}
        state=State.RUN;
        return super.onRunningTick(stack);
    }
    private void saveLevels(NBTTagCompound nbt){
        if(pendingLevels!=null){
            nbt.func_74768_a("stability",pendingLevels[0]);
            nbt.func_74768_a("capacity",pendingLevels[1]);
        }else{
            nbt.func_82580_o("stability");
            nbt.func_82580_o("capacity");
        }
        nbt.func_74768_a("batchLimit",limit);
        nbt.func_74757_a("followTeam",followTeam);
    }
    @Override public void setItemNBT(NBTTagCompound nbt){super.setItemNBT(nbt);saveLevels(nbt);}
    @Override public void saveNBTData(NBTTagCompound nbt){
        super.saveNBTData(nbt);saveLevels(nbt);
        nbt.func_74768_a("batchCells",count);nbt.func_74768_a("batchLP",required);
    }
    @Override public void loadNBTData(NBTTagCompound nbt){
        super.loadNBTData(nbt);
        levels[0]=Math.min(3,Math.max(0,nbt.func_74762_e("stability")));
        levels[1]=Math.min(3,Math.max(0,nbt.func_74762_e("capacity")));
        // In 0.2.0 "limit" was an index into the preset list.
        int legacy=nbt.func_74764_b("limit")?nbt.func_74762_e("limit"):3;
        int requested=nbt.func_74764_b("batchLimit")?nbt.func_74762_e("batchLimit")
            :Ritual.LIMITS[Math.min(3+levels[1],Math.max(0,legacy))];
        pendingLevels=nbt.func_74764_b("stability")||nbt.func_74764_b("capacity")?levels.clone():null;
        limit=Math.max(1,Math.min(pendingLevels==null?Ritual.LIMITS[6]:maxBatch(),requested));
        followTeam=nbt.func_74764_b("followTeam")?nbt.func_74767_n("followTeam"):limit==maxBatch();
        count=nbt.func_74762_e("batchCells");required=nbt.func_74762_e("batchLP");
    }
}
