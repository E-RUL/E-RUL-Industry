package com.erul.industry;

import static com.erul.industry.MatrixUpgrades.*;
import static com.erul.industry.Industry.Part.*;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.util.StatCollector;

final class MatrixScreen extends IndustryScreen {
    private final MatrixMenu m;
    private final MatrixTile t;
    private boolean editing;
    private String digits="";
    private int selected;
    private static final String[] TIER={"Ⅰ","Ⅱ","Ⅲ"};
    MatrixScreen(MatrixMenu menu){super(menu,1);m=menu;t=m.tile;}
    static String tr(String key){return StatCollector.func_74838_a("erul.matrix."+key);}
    @Override int theme(){return 2;}
    @Override void layout(){slot(0,17,page==1?34+(B-38)/2-8:B+4);editing=false;}
    int proposed(){return !editing||digits.isEmpty()?t.limit:Integer.parseInt(digits);}
    boolean valid(){return proposed()>=1&&proposed()<=t.maxBatch();}
    void commit(){
        if(editing&&!t.busy()&&valid()&&!digits.isEmpty())send(MatrixMenu.LIMIT_BASE+proposed());
        editing=false;
    }
    @Override protected void func_73869_a(char ch,int key){
        if(!editing){super.func_73869_a(ch,key);return;}
        if(key==1)editing=false;
        else if(key==28||key==156)commit();
        else if(key==14&&!digits.isEmpty())digits=digits.substring(0,digits.length()-1);
        else if(ch>='0'&&ch<='9'&&digits.length()<2)digits+=ch;
    }
    @Override protected void func_73864_a(int x,int y,int mouse){
        if(editing && !(x-field_147003_i>=231 && x-field_147003_i<278 && y-field_147009_r>=B && y-field_147009_r<B+21))commit();
        super.func_73864_a(x,y,mouse);
    }
    String percent(int level,int n){return pct(100*(1-Math.pow(1-risk(m.risk,level)/10000d,n)));}
    InventoryPlayer inv(){return field_146297_k.field_71439_g.field_71071_by;}
    void ingredient(Industry.Part part,int need,int y){
        int have=count(inv(),part);
        net.minecraft.item.ItemStack s=part.stack();
        icon(s,155,y);text(s.func_82833_r(),174,y+8,83,ink);
        label(have+" / "+need,257,y+8,43,8.5,have>=need?gold:red,2);
    }
    boolean canBuy(){return !t.busy()&&t.levels[selected/3]==selected%3&&available(inv(),selected);}
    void runes(){
        int h=B-38,tier=selected%3,b=selected/3,level=t.levels[b];
        card(11,34,294,h,face,edge);
        card(16,34+h/2-9,18,18,paper,tint);
        text("◇  符文刻印    /    "+(b==0?"稳态":"扩容")+" "+TIER[tier],39,34+h/3,157,gold);
        text(b==0?"单颗狂暴率    "+percent(tier,1)+"   →   "+percent(tier+1,1):
             "批次上限    "+Ritual.LIMITS[3+tier]+"   →   "+Ritual.LIMITS[4+tier],39,34+2*h/3+1,157,ink);
        heroKind=2;
        card(11,B,133,D,face,edge);
        for(int i=0;i<6;i++){
            final int k=i;
            int x=17+i/3*65,y=B+i%3*D/3+2;
            boolean done=t.levels[i/3]>i%3;
            button(x,y,56,D/3-4,(done?"◆ ":"◇ ")+(i<3?"稳态 ":"扩容 ")+TIER[i%3],()->selected=k,i==selected);
        }
        text("◇  所需材料   /   背包库存",155,B+7,142,gold);
        ingredient(PRIMAL_STEM_CELL,CELLS[tier],B+14+(D-55)/4);
        ingredient(MATERIAL[selected],PARTS[selected],B+34+(D-55)/2);
        text("◇  已刻印  "+(t.levels[0]+t.levels[1])+" / 6",185,I+7,119,gold);
        pair("单颗风险",percent(t.levels[0],1),185,I+23,118,ink);
        pair("批次上限","× "+t.maxBatch(),185,I+39,118,ink);
        String s=level>tier?"已刻印":level<tier?"需先刻印前级":t.busy()?"运行中锁定":canBuy()?"刻印符文":"材料不足";
        button(185,I+53,118,19,s,canBuy()?()->{if(canBuy())send(selected+1);}:null,canBuy());
        button(11,H-22,294,16,"‹    返回生命注入仪式",()->go(0),true);
    }
    @Override boolean meterVisible(){return page!=1;}
    @Override double meter(){return t.busy()&&t.total>0?1-(double)t.remaining/t.total:super.meter();}
    @Override void snapshot(){
        key(m.formed);key(m.enabled);key(m.checkedUntil>System.currentTimeMillis());
        key(t.state.ordinal());key(t.busy());key(t.levels[0]);key(t.levels[1]);key(m.risk);
        if(page==1){
            key(selected);key(count(inv(),PRIMAL_STEM_CELL));key(count(inv(),MATERIAL[selected]));key(canBuy());
        }else{
            key(editing);key(digits);key(t.limit);key(t.count);key(t.stock);key(t.balance);key(t.required);
            key(m.startLP);key(m.unitLP);key((t.remaining+19)/20);key(t.buses);key(MatrixTile.owner(t.getControllerSlot()));
        }
    }
    @Override void content(){
        header(page==1?"RUNE ENGRAVING":"LIFE MATRIX","原初生命赋能矩阵",m.formed,m.checkedUntil>System.currentTimeMillis(),MatrixMenu.CHECK);
        if(t.busy())editing=false;
        if(page==1){runes();return;}
        int limit=valid()?proposed():t.limit;
        int n=t.busy()?t.count:t.stock>0?Math.min(t.stock,limit):limit;
        int lp=t.busy()?t.required:m.startLP+n*m.unitLP;
        String owner=MatrixTile.owner(t.getControllerSlot());
        hero(tr(t.state.name()),"UHV    "+num(BloodsteelRecipes.infusion.mEUt)+" EU/t     "+
            (t.busy()?"本批 ×"+n+"    剩余 "+((t.remaining+19)/20)+" 秒":"批次预览 ×"+n),
            t.busy()&&t.total>0?1-(double)t.remaining/t.total:t.state==MatrixTile.State.COMPLETE?1:0,2,0);
        card(11,B,145,D,face,edge);card(161,B,144,D,face,edge);
        card(16,B+3,18,18,paper,tint);
        text("气血宝珠    "+(owner.isEmpty()?"待绑定":owner),38,B+12,113,gold);
        pair("网络余额",num(t.balance)+" LP",16,B+D*55/100,134,ink);
        pair(t.busy()?"本批已扣":"预计消耗",num(lp)+" LP",16,B+D*81/100,134,!t.busy()&&lp>t.balance?red:gold);
        text("批次上限",166,B+11,42,ink);
        btn(212,B+3,17,16,"−",t.busy()||limit<=1?null:()->send(MatrixMenu.LIMIT_BASE+limit-1));
        btn(231,B+3,46,16,editing?digits+"_":limit+" / "+t.maxBatch(),t.busy()?null:()->{editing=true;digits="";});
        if(!valid())fill(red,231,B+19,46,1);
        btn(279,B+3,18,16,"+",t.busy()||limit>=t.maxBatch()?null:()->send(MatrixMenu.LIMIT_BASE+limit+1));
        pair("单颗狂暴率",percent(t.levels[0],1),166,B+D*55/100,132,soft);
        pair("整批狂暴率",percent(t.levels[0],n),166,B+D*81/100,132,red);
        tooltip("逐颗判定，任意一颗狂暴将影响整批产物",162,B+21,143,D-21);
        int x=185;
        if(page==2){
            text("◇  "+tr(t.state.name()),x,I+6,118,gold);
            String[] parts={"输入总线","输出总线","UHV 能源仓"};
            for(int i=0;i<3;i++){
                boolean ok=(t.buses&1<<i)!=0;
                pair(parts[i],ok?"已连接":"缺少",x,I+20+13*i,118,ok?ink:red);
            }
            text(owner.isEmpty()?"请放入已绑定的宝珠":t.busy()?"已支付本批 LP":lp>t.balance?"预计还需 "+num(lp-t.balance)+" LP":"灵魂网络余额充足",x,I+64,118,gold);
        }else{
            text("◇  仪式流程",x,I+5,118,gold);
            icon(PRIMAL_STEM_CELL.stack(),186,I+16);
            text("→",211,I+24,13,gold);icon(AWAKENED_STEM_CELL.stack(),231,I+16);
            text("或",252,I+24,12,soft);icon(RAMPANT_STEM_CELL.stack(),273,I+16);
            pair("稳态符文",t.levels[0]+" / 3",x,I+48,118,ink);
            pair("扩容符文",t.levels[1]+" / 3",x,I+65,118,ink);
        }
        footer(m.enabled,MatrixMenu.ENABLE,MatrixMenu.DISABLE,"◇   符文升级",()->go(1));
    }
}