package com.erul.industry;

import static com.erul.industry.BayMenu.*;

final class BayScreen extends IndustryScreen {
    final BayMenu m;
    final boolean grow;
    final int[] v;
    BayScreen(BayMenu menu){super(menu,0);m=menu;v=m.data;grow=m.bay.grow;}
    boolean has(int mask){return (v[FLAGS]&mask)!=0;}
    @Override boolean compact(){return !grow;}
    @Override int theme(){return has(DARK)?1:0;}
    String state(){
        if(!has(FORMED))return (v[PORTS]&1)!=0?"缺输入总线":(v[PORTS]&2)!=0?"缺输出总线":(v[PORTS]&4)!=0?"缺流体输入仓":"结构未成型";
        if(!has(LINK))return "未连接主控";
        if(!has(ENABLED))return "模块已关闭";
        if(!has(READY))return v[CAP]==0?"缺少母本":"主控未就绪";
        if(v[COOL]>0)return "失控冷却 "+((v[COOL]+19)/20)+" 秒";
        return status(v[STATE]);
    }
    void adjust(int y,String name,int value,int min,int max,int id){
        text(name,16,y+7,47,ink);
        btn(65,y,17,15,"−",value>min?()->send(id+value-1):null);
        label(""+value,84,y+7,23,9.5,gold,1);
        btn(108,y,17,15,"+",value<max?()->send(id+value+1):null);
    }
    int fluid(){return EdenBatch.stabilizerFor(v[RAGE],v[INPUT]);}
    int wanted(){return EdenBatch.stabilizerFor(v[RAGE],v[DEMAND]);}
    void grow(){
        int a=Math.max(1,v[BASE]),r=v[RAGE],p=v[CAP],gap=(D-55)/3;
        card(11,B,119,D,face,edge);card(135,B,170,D,face,edge);
        adjust(B+3+gap,"活化投料",a,1,16,10);
        adjust(B+20+gap*2,"狂暴投料",r,0,a/4,30);
        btn(16,B+D-18,109,15,has(GUARD)?"安全保护   /   开":"保护关闭 · 有失控风险",()->send(has(GUARD)?5:4));
        text("下批   "+a+" ∶ "+r+"    × "+p,141,B+8+gap,72,ink);
        label("预计 "+num(v[NEXT_OUT])+" 团",213,B+8+gap,85,9.4,gold,2);
        text("基础 "+num(2*a*p)+"   ×   "+pct(100+50d*v[BONUS]*r/a)+"   ×   "+(v[BayMenu.STAGE]==3?100:50)+"%",141,B+20+gap,158,soft);
        int y=B+D-25-gap;
        boolean ok=r==0||v[INPUT]>0&&Math.abs(v[DEMAND]-v[INPUT])<=2;
        text("下批信号    目标 "+v[DEMAND]+"   实收 "+v[INPUT],141,y,115,ok?ink:red);
        label(r==0?"普通":ok?"稳定":"偏离",257,y,41,8,ok?gold:red,2);
        for(int i=1;i<=15;i++){
            int x=141+(i-1)*10;
            fill(i<=v[INPUT]?ok?tint:red:edge,x,y+7,9,3);
            if(i==v[DEMAND])fill(red,x+3,y+5,3,7);
        }
        text("目标用量  "+num(wanted())+" mB    实收折算  "+num(fluid())+" mB",141,B+D-6,158,gold);
        tooltip("红标为目标等级，已点亮格数为实际信号\n按目标值供液 "+num(wanted())+" mB / 批，稳定剂只扣一次",135,y-6,170,34);
    }
    void supplies(){
        int n=v[BASE]*v[CAP];
        String[] what={"活化细胞","狂暴细胞","水晶粉","原液","熔融基底","稳定剂"};
        int[] need={n,v[RAGE]*v[CAP],n,250*n,EdenRecipes.BASE_MB*n,wanted()};
        int[] key={ACTIVE,RAMPANT,CRYSTAL,SERUM,METAL,STABLE};
        text("◇  下批需求   /   流体 mB",186,I+4,118,gold);
        for(int i=0;i<6;i++){
            int have=v[key[i]];
            pair(what[i],num(need[i]),186,I+16+i*11,117,have<need[i]?red:ink);
            tooltip(what[i]+"    配方可用 "+quantity(have)+"    缺少 "+num(Math.max(0,need[i]-have)),182,I+11+i*11,123,11);
        }
    }
    String quantity(int amount){
        return amount==Integer.MAX_VALUE?"2.14G+":amount>=1000000?String.format(java.util.Locale.ROOT,"%.2f%s",
            amount>=1000000000?amount/1e9:amount/1e6,amount>=1000000000?"G":"M"):num(amount);
    }
    void diagnostic(){
        if(grow){
            int p=v[CAP],n=p*v[BASE];
            String[] what={"活化细胞","狂暴细胞","神秘水晶粉","原液 mB","基底 mB","稳定剂 mB"};
            int[] need={n,p*v[RAGE],n,n*250,n*EdenRecipes.BASE_MB,wanted()};
            int[] key={ACTIVE,RAMPANT,CRYSTAL,SERUM,METAL,STABLE};
            for(int i=0;i<6;i++){
                int x=15+149*(i/3),y=B+(2*(i%3)+1)*D/6,have=v[key[i]];
                pair(what[i],quantity(have)+" / "+num(need[i]),x,y,138,have<need[i]?red:ink);
                tooltip("配方可用 "+num(have)+(have==Integer.MAX_VALUE?" 以上":"")+"    下批缺少 "+num(Math.max(0,need[i]-have))+(i>2?" mB":""),x,y-8,138,16);
            }
        }
        text(grow?"◇  "+state():"◇  生产诊断",185,I+6,118,gold);
        pair("主控",has(READY)?"就绪":has(LINK)?"等待":"断开",185,I+21,118,has(READY)?ink:red);
        pair("可用 EU/t",num(m.availablePower()),185,I+35,118,ink);
        pair("输出",v[STATE]==7?"空间不足":"按批检查",185,I+49,118,v[STATE]==7?red:soft);
        text(grow?"目标信号 "+v[DEMAND]+"    实收 "+v[INPUT]:"强化体需主控接入 UMV 能源仓",185,I+66,118,ink);
    }
    @Override void snapshot(){
        key(m.feedback>System.currentTimeMillis());
        for(int i=0;i<OFFSET;i++){
            if(i==PROGRESS||i==ACTIVITY||i==COOL)continue;
            if(i>=ACTIVE&&i<=STABLE&&!grow)continue;
            key(v[i]);
        }
        key((v[COOL]+19)/20);
        if(!grow && page==0)key((v[TOTAL]-v[PROGRESS]+19)/20);
    }
    @Override double meter(){return v[TOTAL]>0?(double)v[PROGRESS]/v[TOTAL]:0;}
    @Override void content(){
        String pos=has(LINK)&&v[DOCK]>=0?POSITION[v[DOCK]]:"未连接";
        header(grow?"PROLIFERATION":"DIFFERENTIATION",(grow?"血钢增殖模块":"血钢分化模块")+"    /    "+pos,has(FORMED),m.feedback>System.currentTimeMillis(),1);
        boolean live=v[TOTAL]>0;
        String desc=live?"本批锁定  "+num(v[BATCH_OUT])+(grow?" 团    "+num(v[BATCH_MB])+" mB    信号 "+v[BATCH_LEVEL]:" 件"):
            STAGE[v[BayMenu.STAGE]]+"    "+v[SECONDS]+" 秒 / 批    "+(v[BayMenu.STAGE]==3?"全额产出":"产出减半");
        hero(state()+"     "+v[USED]+" / "+v[CAP]+" 并行",desc,live?(double)v[PROGRESS]/v[TOTAL]:0,grow?1:0,v[BayMenu.STAGE]);
        if(page==2)diagnostic();
        else if(page==1){
            String[] lines={"01    状态检测仓接在本模块，切换至自动模式。","02    从走道正对模块，向主机右邻外壳正面送入等强信号。",
                    "03    二档起逐批跟随信号，一档固定 5 级。避免线路衰减。","04    按狂暴投料量 × 信号 × 50 mB 供液，每批只扣一次。"};
            for(int i=0;i<4;i++)text(lines[i],14,B+(i*2+1)*D/8,285,i%2==0?gold:ink);
            supplies();
        }else if(grow){grow();supplies();}else{
            int id=v[RECIPE];
            if(live&&id>=0&&id<EdenRecipes.branches.length){
                net.minecraft.item.ItemStack product=EdenRecipes.branches[id].mOutputs[0];
                icon(product,185,I+1);text(product.func_82833_r(),204,I+9,99,gold);
            }else text("◇  运行概况",185,I+9,118,gold);
            pair("主控",has(READY)?"就绪":has(LINK)?"等待":"断开",185,I+29,118,has(READY)?ink:red);
            pair("本批 EU/t",live?num(m.batchPower()):"—",185,I+47,118,ink);
            pair("剩余时间",live?(v[TOTAL]-v[PROGRESS]+19)/20+" 秒":"—",185,I+65,118,ink);
        }
        if(grow)footer(has(ENABLED),2,3,page==1?"返回总览":"◇   自动化指南",()->go(page==1?0:1));
        else{
            button(11,H-22,145,16,has(ENABLED)?"■   停止运行":"▷   启动运行",()->send(has(ENABLED)?3:2),true);
            btn(160,H-22,145,16,page==2?"返回总览":"◇   生产诊断",()->go(page==2?0:2));
        }
    }
}
