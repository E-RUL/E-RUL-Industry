package com.erul.industry;

import gregtech.api.enums.Textures.BlockIcons;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.render.TextureFactory;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.ForgeDirection;
import java.lang.ref.WeakReference;

/** Dedicated bounded GT endpoints. Only a formed, loaded plant may move the inventory. */
public class VoidHatch extends MTEHatch {
    static final int CAPACITY = 2400, INTERVAL = 5;
    static ItemStack outputItem, inputItem, wirelessOutputItem, wirelessInputItem;
    final boolean output;
    final TransferMeter traffic = new TransferMeter();
    int stored;
    private WeakReference<SubspacePlant> owner;

    static void register() {
        for (int id : new int[]{31904,31905,31909,31910}) {
            if (gregtech.api.GregTechAPI.METATILEENTITIES[id]!=null) throw new IllegalStateException("Occupied hatch "+id);
        }
        outputItem = new VoidHatch(31904,true).getStackForm(1);
        inputItem = new VoidHatch(31905,false).getStackForm(1);
        wirelessOutputItem = new WirelessVoidHatch(31909, true).getStackForm(1);
        wirelessInputItem = new WirelessVoidHatch(31910, false).getStackForm(1);
    }
    private VoidHatch(int id,boolean output) {
        this(id,output,11,output?"erulindustry.void_output":"erulindustry.void_input",output?"虚能输出仓":"虚能输入仓",
            new String[]{output?"可换捕捉器提示点 1 的任意亚空间机械外壳":"可换反应堆提示点 1 的任意亚空间机械外壳", "正面接空间管道 · 缓存 2,400 虚能"});
    }
    VoidHatch(int id, boolean output, int tier, String name, String title, String[] desc) {
        super(id, name, title, tier, 0, desc);
        this.output=output;
    }
    VoidHatch(String name,String[] desc,ITexture[][][] textures,boolean output, int tier) {
        super(name,tier,0,desc,textures);
        this.output=output;
    }
    @Override public VoidHatch newMetaEntity(IGregTechTileEntity b) {
        return new VoidHatch(mName,mDescriptionArray,mTextures,output,11);
    }
    int capacity() { return CAPACITY; }
    static long serverTick(IGregTechTileEntity base) {
        World overworld = DimensionManager.getWorld(0);
        return (overworld == null ? base.getWorld() : overworld).func_82737_E();
    }
    void bind(SubspacePlant plant) { owner=new WeakReference<>(plant); }
    boolean attachedTo(SubspacePlant plant) { return owner != null && owner.get() == plant; }
    boolean operational() {
        SubspacePlant plant=owner==null?null:owner.get();
        return plant != null && isValid() && plant.accepts(this);
    }
    boolean enabled() { return true; }
    int receive(int amount) {
        if (output || amount <= 0 || !operational()) return 0;
        int accepted=Math.min(amount,capacity()-stored);
        if (accepted>0) change(accepted);
        return accepted;
    }
    void service(long now) {
        if (!output || stored == 0) return;
        int sent = SpatialPipe.deliver(getBaseMetaTileEntity(), stored);
        if (sent > 0) {
            change(-sent);
            traffic.record(now, sent);
        }
    }
    void change(int delta) {
        stored+=delta;
        func_70296_d();
    }
    @Override public void saveNBTData(NBTTagCompound n) {
        super.saveNBTData(n);
        n.func_74768_a("voidStock",stored);
    }
    @Override public void loadNBTData(NBTTagCompound n) {
        super.loadNBTData(n);
        stored=Math.max(0,Math.min(capacity(),n.func_74762_e("voidStock")));
    }
    @Override public boolean onRightclick(IGregTechTileEntity b,EntityPlayer player) {
        if (b.isServerSide()) player.func_145747_a(new ChatComponentText("虚能 · "+stored+" / "+CAPACITY));
        return true;
    }
    @Override public boolean isFacingValid(ForgeDirection d){return d!=ForgeDirection.UNKNOWN;}
    @Override public boolean isAccessAllowed(EntityPlayer player){return true;}
    @Override public boolean doesFillContainers(){return false;}
    @Override public boolean doesEmptyContainers(){return false;}
    @Override public boolean canTankBeFilled(){return false;}
    @Override public boolean canTankBeEmptied(){return false;}
    @Override public boolean isValidSlot(int i){return false;}
    @Override public ITexture[] getTexturesInactive(ITexture base){
        return new ITexture[]{base,TextureFactory.of(output?BlockIcons.OVERLAY_PIPE_OUT:BlockIcons.OVERLAY_PIPE_IN)};
    }
    @Override public ITexture[] getTexturesActive(ITexture base){
        return getTexturesInactive(base);
    }
}
