package com.erul.industry.nac;

import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizons.modularui.api.screen.*;
import com.gtnewhorizons.modularui.common.builder.*;
import com.gtnewhorizons.modularui.common.internal.wrapper.ModularUIContainer;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/** The GT base owns the one live dispatcher. The delegate never enters the world's ticking list. */
public final class DispatchMachine extends MetaTileEntity implements ISurvivalConstructable {
    public static final int ID=31897;
    private static final String NAME="erulindustry.nac_dispatch";
    private static ItemStack item;
    private static UIInfo<?,?> ui;
    private final DispatchTile logic=new DispatchTile();
    private int lastDisplay=-1;
    private int[] lastLayout;

    public static void register(){
        if(GregTechAPI.METATILEENTITIES[ID]!=null)throw new IllegalStateException("Occupied NAC ID "+ID);
        item=new DispatchMachine(ID).getStackForm(1);
        ui=UIBuilder.of().gui((p,w,x,y,z)->client(p,w,x,y,z)).container(DispatchMachine::container).build();
        DispatchState.init();
    }
    public static ItemStack stack(){return item.func_77946_l();}
    private DispatchMachine(int id){super(id,NAME,"纳米芯片智能分配模块",0);}
    private DispatchMachine(){super(NAME,0);}
    @Override public DispatchMachine newMetaEntity(IGregTechTileEntity b){return new DispatchMachine();}
    @Override public byte getTileEntityBaseType(){return 0;}
    @Override public boolean isElectric(){return false;}
    @Override public boolean isFacingValid(ForgeDirection f){return f!=ForgeDirection.UNKNOWN && f.offsetY==0;}
    @Override public boolean allowPutStack(IGregTechTileEntity b,int i,ForgeDirection f,ItemStack s){return false;}
    @Override public boolean allowPullStack(IGregTechTileEntity b,int i,ForgeDirection f,ItemStack s){return false;}
    @Override public String[] getDescription(){return new String[0];}

    static DispatchTile resolve(TileEntity b){
        if(b instanceof DispatchTile)return (DispatchTile)b;
        if(!(b instanceof IGregTechTileEntity))return null;
        Object m=((IGregTechTileEntity)b).getMetaTileEntity();
        return m instanceof DispatchMachine?((DispatchMachine)m).attach():null;
    }
    private DispatchTile attach(){
        IGregTechTileEntity b=getBaseMetaTileEntity();
        if(b!=null){
            logic.host=b;
            logic.func_145834_a(b.getWorld());
            logic.field_145851_c=b.getXCoord();logic.field_145848_d=b.getYCoord();logic.field_145849_e=b.getZCoord();
        }
        return logic;
    }
    @Override public void saveNBTData(NBTTagCompound tag){
        NBTTagCompound data=new NBTTagCompound();
        logic.func_145841_b(data);
        tag.func_74782_a("ErulDispatch",data);
    }
    @Override public void loadNBTData(NBTTagCompound tag){
        if(tag.func_74764_b("ErulDispatch"))logic.func_145839_a(tag.func_74775_l("ErulDispatch"));
    }
    @Override public void onPostTick(IGregTechTileEntity b,long t){
        if(!b.isServerSide())return;
        attach().func_145845_h();
        if(lastDisplay!=logic.display || lastLayout!=logic.goldLayout || t%60==1){
            lastDisplay=logic.display;lastLayout=logic.goldLayout;
            DispatchState.send(logic);
        }
    }
    @Override public boolean onRightclick(IGregTechTileEntity b,EntityPlayer p,ForgeDirection f,float x,float y,float z){
        if(b.isServerSide())ui.open(p,b.getWorld(),b.getXCoord(),b.getYCoord(),b.getZCoord());
        return true;
    }
    private static ModularUIContainer container(EntityPlayer p,World w,int x,int y,int z){
        DispatchTile d=resolve(w.func_147438_o(x,y,z));
        if(d==null || !d.accessible(p))return null;
        UIBuildContext ctx=new UIBuildContext(p);
        ModularWindow window=d.createWindow(ctx);
        return new ModularUIContainer(new ModularUIContext(ctx,d::func_70296_d),window);
    }
    @SideOnly(Side.CLIENT)
    private static Object client(EntityPlayer p,World w,int x,int y,int z){
        ModularUIContainer c=container(p,w,x,y,z);
        return c==null?null:new com.gtnewhorizons.modularui.common.internal.wrapper.ModularGui(c);
    }
    @Override public ITexture[] getTexture(IGregTechTileEntity b,ForgeDirection side,ForgeDirection front,int c,boolean active,boolean redstone){
        return DispatchView.textures(b,side,front);
    }
    // GT's NEI handler prefers survivalConstruct. Its empty world has no NAC to locate.
    private boolean preview(DispatchTile d,ItemStack trigger){
        World w=d.func_145831_w();
        if(w==null || !w.getClass().getName().startsWith("blockrenderer6343.client.world."))return false;
        DispatchRoom.preview(d,trigger,w,d.field_145851_c,d.field_145848_d,d.field_145849_e);
        return true;
    }
    @Override public void construct(ItemStack s,boolean hints){
        DispatchTile d=attach();
        if(d.func_145831_w()!=null && !preview(d,s))d.construct(s,hints);
    }
    @Override public int survivalConstruct(ItemStack s,int budget,ISurvivalBuildEnvironment env){
        DispatchTile d=attach();
        return d.func_145831_w()==null || preview(d,s)?-1:d.survivalConstruct(s,budget,env);
    }
    @Override public String[] getStructureDescription(ItemStack s){return DispatchRoom.description();}
    @Override public void getWailaBody(ItemStack stack,java.util.List<String> lines,mcp.mobius.waila.api.IWailaDataAccessor a,mcp.mobius.waila.api.IWailaConfigHandler c){
        super.getWailaBody(stack,lines,a,c);
        RoomWaila.describe(attach(),lines);
    }
}
