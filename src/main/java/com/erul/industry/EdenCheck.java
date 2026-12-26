package com.erul.industry;

import static com.erul.industry.EdenShape.*;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.structure.StructureChecker;
import gregtech.api.structure.error.StructureError;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/** Manual runs keep the native element checks, including the real GT hatch adders.
 * Continue after the first failure only for an explicit inspection. */
final class EdenCheck extends StructureChecker<EdenTile> {
    private static final int LIMIT=6;
    static final int POWER=1,LOW=2,UNLOADED=3,OUTPUT=4,MISPLACED=5,FACING=6,PORTS=7,PART=8;
    final FaultList faults=new FaultList();
    private final EntityPlayer player;
    private final EdenTile machine;
    private final String[] messages=new String[LIMIT];
    int count,first,x,y,z;
    EdenCheck(EdenTile tile,EntityPlayer p,List<StructureError> errors){
        super(tile,true,errors);machine=tile;player=p;
    }
    static String label(int code){
        switch(code){
            case POWER:return "缺少 UEV 或更高等级的能源仓";
            case LOW:return "能源仓等级不足，最低 UEV";
            case OUTPUT:return "旧批次需要物品输出总线";
            case UNLOADED:return "区块未加载，请加载后重试";
            case MISPLACED:return "模块主机偏位，请移到标记处";
            case FACING:return "模块正面应朝绿色走道";
            case PORTS:return "模块缺仓室，详见聊天栏";
            case PART:return "模块结构有误，检查模块投影";
            case 'F':return "白金矩阵外壳或可用仓室";
            case 'A':return "空气，清除此处的方块";
            case 'I':return "维度注入机械方块";
            case 'G':return "电子束透明中子镀层玻璃";
            case 'H':return "高能机械方块";
            case 'T':return "神秘水晶管道机械方块";
            case 'P':return "聚变机械方块 Mk IV";
            case 'D':return "维度注入机械方块或白金矩阵外壳";
            default:return "请检查投影";
        }
    }
    static String pos(int x,int y,int z){return "("+x+", "+y+", "+z+")";}
    static String actual(World w,int x,int y,int z){
        if(!w.func_72899_e(x,y,z))return "未加载";
        Block block=w.func_147439_a(x,y,z);
        if(w.func_147437_c(x,y,z))return "空气";
        String key=Block.field_149771_c.func_148750_c(block);
        if("appliedenergistics2:tile.BlockCableBus".equals(key))return "AE2 线缆或部件";
        if("appliedenergistics2:tile.BlockWireless".equals(key))return "AE2 无线访问点";
        TileEntity te=w.func_147438_o(x,y,z);
        if(te instanceof IGregTechTileEntity){
            IGregTechTileEntity gt=(IGregTechTileEntity)te;
            if(gt.getMetaTileEntity()!=null)return gt.getMetaTileEntity().getLocalName();
        }
        int meta=w.func_72805_g(x,y,z);
        try{
            ItemStack s=new ItemStack(block,1,meta);
            if(s.func_77973_b()!=null)return s.func_82833_r();
        }catch(RuntimeException ignored){}
        return key+" @"+meta;
    }
    private void note(int code,int a,int b,int c,String message){
        if(code>=32 || code==UNLOADED || code==MISPLACED || code==FACING || code==PORTS)
            faults.mark(code==MISPLACED || code==FACING || code==PORTS?2:code==UNLOADED?3:1,a,b,c);
        if(count==0){first=code;x=a;y=b;z=c;}
        if(count<LIMIT)messages[count]=message;
        count++;
    }
    private void block(int code,World w,int a,int b,int c){
        note(code,a,b,c,"§e"+pos(a,b,c)+" §f应为"+label(code)+" §7现为"+actual(w,a,b,c));
    }
    @Override public boolean visit(IStructureElement<EdenTile> e,World w,int x,int y,int z,int a,int b,int c){
        if(super.visit(e,w,x,y,z,a,b,c))return true;
        block(at(a,DECK-b,c-HEART),w,x,y,z);
        return count<=LIMIT;
    }
    @Override public boolean blockNotLoaded(IStructureElement<EdenTile> e,World w,int x,int y,int z,int a,int b,int c){
        success=false;
        note(UNLOADED,x,y,z,"§e"+pos(x,y,z)+" §f"+label(UNLOADED));
        return false;
    }
    void condition(int code){
        IGregTechTileEntity b=machine.getBaseMetaTileEntity();
        note(code,b.getXCoord(),b.getYCoord(),b.getZCoord(),label(code));
    }
    private static EdenModule bay(World w,int x,int y,int z){
        if(!w.func_72899_e(x,y,z))return null;
        TileEntity te=w.func_147438_o(x,y,z);
        if(!(te instanceof IGregTechTileEntity))return null;
        Object m=((IGregTechTileEntity)te).getMetaTileEntity();
        return m instanceof EdenModule?(EdenModule)m:null;
    }
    private void modules(){
        IGregTechTileEntity b=machine.getBaseMetaTileEntity();
        World w=b.getWorld();
        ForgeDirection f=b.getFrontFacing();
        if(f.offsetY!=0)return;
        for(int i=0;i<4 && count<=LIMIT;i++){
            ForgeDirection side=EdenModule.outward(f,i);
            int u=b.getXCoord()+f.offsetX*EdenModule.distance(i)+side.offsetX*EdenModule.SIDE;
            int v=b.getZCoord()+f.offsetZ*EdenModule.distance(i)+side.offsetZ*EdenModule.SIDE;
            int h=b.getYCoord();
            String target="§e"+pos(u,h,v)+" §f";
            EdenModule m=bay(w,u,h,v);
            if(m==null){
                for(ForgeDirection dir:ForgeDirection.VALID_DIRECTIONS){
                    int a=u+dir.offsetX,d=h+dir.offsetY,c=v+dir.offsetZ;
                    if(bay(w,a,d,c)==null)continue;
                    note(MISPLACED,u,h,v,"模块 "+pos(a,d,c)+" 移至 "+target+"正面朝走道");break;
                }
            }else if(m.getBaseMetaTileEntity().getFrontFacing()!=side.getOpposite()){
                note(FACING,u,h,v,target+label(FACING));
            }else if(!m.inspect(faults)){
                String missing=m.missing();
                if(!m.shell)note(PART,u,h,v,target+label(PART));
                else note(PORTS,u,h,v,target+"模块缺"+missing);
            }
        }
    }
    void report(boolean formed){
        modules();
        if(player==null)return;
        String header=formed?"§a主体已成型":"§c主体未成型";
        if(count>0)header+=" §e"+Math.min(count,LIMIT)+(count>LIMIT?" 处以上":" 处")+"需检查";
        player.func_145747_a(new ChatComponentText("§6[伊甸园] "+header));
        for(int i=0;i<Math.min(count,LIMIT);i++)player.func_145747_a(new ChatComponentText(messages[i]));
    }
}
