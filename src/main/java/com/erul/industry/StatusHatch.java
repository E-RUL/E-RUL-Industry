package com.erul.industry;

import gregtech.api.enums.Textures.BlockIcons;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.GTStructureUtility;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.common.util.ForgeDirection;
import java.lang.ref.WeakReference;

/** Optional read-only GT hatch. The link is re-established only by a real structure check. */
public final class StatusHatch extends MTEHatch {
    public static final int ID=31895;
    static ItemStack item;
    private static final String[] MODES={"自动 · 抑制需求或运行","运行中","等待物料","异常或缺电","加工进度","生命活性","已成型"};
    private int mode;
    private byte output;
    private WeakReference<MTEMultiBlockBase> link;
    private long generation;
    static void register(){
        if(gregtech.api.GregTechAPI.METATILEENTITIES[ID]!=null)throw new IllegalStateException("Occupied status hatch ID "+ID);
        item=new StatusHatch(ID).getStackForm(1);
    }
    private StatusHatch(int id){
        super(id,"erulindustry.status_hatch","状态检测仓",10,0,new String[]{
            "可换伊甸园、模块、生命矩阵的白金外壳或震爆器面板仓位",
            "正面输出红石。右键读数，螺丝刀切换模式，潜行逆序切换",
            "自动模式 · 增殖模块输出下一批抑制需求，其他机器输出运行状态"});
    }
    private StatusHatch(String name,String[] desc,ITexture[][][] textures){super(name,10,0,desc,textures);}
    @Override public StatusHatch newMetaEntity(IGregTechTileEntity b){return new StatusHatch(mName,mDescriptionArray,mTextures);}
    @Override public boolean isFacingValid(ForgeDirection d){return d!=ForgeDirection.UNKNOWN;}
    @Override public boolean isAccessAllowed(EntityPlayer player){return true;}
    @Override public boolean doesFillContainers(){return false;}
    @Override public boolean doesEmptyContainers(){return false;}
    @Override public boolean canTankBeFilled(){return false;}
    @Override public boolean canTankBeEmptied(){return false;}
    @Override public boolean isValidSlot(int i){return false;}
    @Override public ITexture[] getTexturesInactive(ITexture base){
        return new ITexture[]{base,TextureFactory.of(BlockIcons.OVERLAY_ACTIVITYDETECTOR)};
    }
    @Override public ITexture[] getTexturesActive(ITexture base){
        return new ITexture[]{base,TextureFactory.of(BlockIcons.OVERLAY_ACTIVITYDETECTOR),
            TextureFactory.builder().addIcon(BlockIcons.OVERLAY_ACTIVITYDETECTOR_GLOW).glow().build()};
    }
    static <T extends MTEMultiBlockBase> IStructureElement<T> optional(IStructureElement<T> normal){
        return com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain(
            GTStructureUtility.<T>ofHatchAdder((controller,b,id)->{
                if(!(b.getMetaTileEntity() instanceof StatusHatch))return false;
                StatusHatch h=(StatusHatch)b.getMetaTileEntity();
                if(b.isServerSide()){
                    h.link=new WeakReference<MTEMultiBlockBase>(controller);
                    h.generation=epoch(controller);
                    h.updateTexture(controller instanceof PulseTile?PulseTile.skin:MatrixBlocks.textureId);
                }
                return true;
            },MatrixBlocks.textureId,1),normal);
    }
    private static long epoch(MTEMultiBlockBase m){
        return m instanceof PulseTile?((PulseTile)m).scan:m instanceof EdenModule?((EdenModule)m).scan:m instanceof EdenTile?((EdenTile)m).scan:((MatrixTile)m).scan;
    }
    private MTEMultiBlockBase owner(){
        MTEMultiBlockBase m=link==null?null:link.get();
        return m!=null && m.isValid() && epoch(m)==generation && m.getBaseMetaTileEntity().getWorld()==getBaseMetaTileEntity().getWorld()?m:null;
    }
    private int sample(){
        MTEMultiBlockBase m=owner();
        if(m==null || !m.mMachine)return 0;
        EdenModule bay=m instanceof EdenModule?(EdenModule)m:null;
        EdenTile tree=m instanceof EdenTile?(EdenTile)m:bay==null?null:bay.parent();
        MatrixTile matrix=m instanceof MatrixTile?(MatrixTile)m:null;
        boolean running=m.getBaseMetaTileEntity().isAllowedToWork() && m.mMaxProgresstime>0;
        boolean wait=false,bad=false;
        int dur=m.mMaxProgresstime,done=m.mProgresstime;
        if(bay!=null){
            running=running && tree!=null && tree.ready() && tree.now()-bay.lastWork<=1;
            wait=bay.status==6 || bay.status==3;
            bad=bay.status==3 || bay.status==5 || bay.status==7 || bay.status==9 || bay.status==13 || bay.cooldown>0 || tree==null;
        }else if(tree!=null){
            running=tree.work!=0;dur=tree.progressTotal;done=dur-tree.progressLeft;
            wait=tree.displayStatus==1;
            for(int i=0;i<4;i++){
                EdenModule child=tree.child(i);
                if(child==null)continue;
                wait|=child.status==6 || child.status==3;
                bad|=!child.mMachine || child.status==3 || child.status==5 || child.status==7 ||
                     child.status==9 || child.status==13 || child.cooldown>0;
            }
        }else if(m instanceof PulseTile){
            PulseTile p=(PulseTile)m;
            running=p.rate>0||p.phase==PulseTile.SHOT;
            wait=p.phase==PulseTile.READY||p.phase==PulseTile.MAPPED;
            bad=p.problem!=0 || p.phase==PulseTile.OPEN && RiftLedger.count(p.ports,RiftLedger.ACTIVE)==0;
            done=(int)(p.eu*10000/PulseTile.TARGET);dur=10000;
        }else{
            wait=matrix.state==MatrixTile.State.INPUT || matrix.state==MatrixTile.State.ORB;
            bad=matrix.state==MatrixTile.State.LOW || matrix.state==MatrixTile.State.POWER ||
                matrix.state==MatrixTile.State.FULL || matrix.state==MatrixTile.State.RAMPANT || matrix.state==MatrixTile.State.BIND;
            running&=matrix.state==MatrixTile.State.RUN;
        }
        switch(mode){
            case 0:if(bay!=null && bay.grow)return tree!=null && tree.ready()?bay.demand(tree):0;
            case 1:return running?15:0;
            case 2:return wait?15:0;
            case 3:return bad?15:0;
            case 4:return dur<=0?0:Math.min(15,1+(int)(14L*Math.max(0,done)/dur));
            case 5:return bay!=null && bay.grow?Math.round(bay.activity*.15f):0;
            default:return 15;
        }
    }
    @Override public boolean allowGeneralRedstoneOutput(){return true;}
    @Override public byte getComparatorValue(ForgeDirection side){return output;}
    @Override public void onPostTick(IGregTechTileEntity b,long tick){
        super.onPostTick(b,tick);
        if(!b.isServerSide())return;
        output=(byte)sample();
        ForgeDirection front=b.getFrontFacing();
        for(ForgeDirection face:ForgeDirection.VALID_DIRECTIONS)
            b.setInternalOutputRedstoneSignal(face,face==front?output:(byte)0);
        b.setActive(output!=0);
    }
    private void tell(EntityPlayer p){
        p.func_145747_a(new ChatComponentText("§6[状态检测仓] §f"+MODES[mode]+"  §c"+sample()+" / 15"+
            (owner()==null?"  §7未连接，检查主体结构":"")));
    }
    @Override public boolean onRightclick(IGregTechTileEntity b,EntityPlayer p){
        if(b.isServerSide())tell(p);return true;
    }
    @Override public void onScrewdriverRightClick(ForgeDirection side,EntityPlayer p,float x,float y,float z,ItemStack tool){
        if(!getBaseMetaTileEntity().isServerSide())return;
        mode=Math.floorMod(mode+(p.func_70093_af()?-1:1),MODES.length);
        func_70296_d();tell(p);
    }
    @Override public void setItemNBT(NBTTagCompound n){super.setItemNBT(n);n.func_74768_a("detectorMode",mode);}
    @Override public void saveNBTData(NBTTagCompound n){super.saveNBTData(n);n.func_74768_a("detectorMode",mode);}
    @Override public void loadNBTData(NBTTagCompound n){super.loadNBTData(n);mode=Math.floorMod(n.func_74762_e("detectorMode"),MODES.length);}
}
