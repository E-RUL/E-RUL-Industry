package com.erul.industry;

final class EdenScreen extends IndustryScreen {
    private final EdenMenu m;
    private final EdenTile t;
    private int focus;
    EdenScreen(EdenMenu menu){super(menu,5);m=menu;t=m.t;}
    @Override int theme(){return t.activeSlots!=0&&t.dark?1:0;}
    @Override void layout(){
        slot(0,16,B+3);
        for(int i=0;i<4;i++)slot(i+1,15+i%2*149,B+24+i/2*(D-23)/2);
    }
    private String issue(){
        if(!m.formed)return status(t.status>=10?t.status:10);
        if(!m.on)return "已停机";
        if(t.failedSlots!=0)return "异常增殖";
        return t.activeSlots!=0?"运行中":status(t.status);
    }
    @Override int view(){return page==3?3+focus:page;}
    @Override void snapshot(){
        key(m.formed);key(m.on);key(m.feedback>System.currentTimeMillis());
        key(m.issue);key(m.issues);key(m.px);key(m.py);key(m.pz);
        key(m.stage);key(m.goal);key(m.seconds);key(m.capacity);key(m.count);key(m.target);
        key(t.activeSlots);key(t.failedSlots);key(t.status);key(t.growth);
        for(int i=0;i<4;i++){
            key(t.modules.func_70301_a(i)!=null);key(m.states[i]);key(m.detail[6*i]);key(m.detail[6*i+1]);
        }
        if(page==0){key(m.lanes);key(m.watts);key(t.docks);}
        if(page==1)for(int age:m.ages)key(age);
        if(page==3){
            int i=focus*6,total=m.detail[i+3];
            key(m.detail[i+4]);key(m.detail[i+5]);key(total==0?-1:100*m.detail[i+2]/total);
        }
    }
    @Override void content(){
        boolean checked=m.feedback>System.currentTimeMillis();
        header(mode==0?"EDEN":"PARADISE LOST","「伊甸园」-「失乐园」",m.formed,checked,1);
        int n=m.count,k=m.stage;
        if(m.issue!=0&&checked){
            hero(EdenCheck.label(m.issue)+(m.issue>=32?"   现为 "+EdenCheck.actual(t.getBaseMetaTileEntity().getWorld(),m.px,m.py,m.pz):""),EdenCheck.pos(m.px,m.py,m.pz)+"   ·   "+m.issues+" 处问题已定位",0,0,k);
        }else{
            hero(STAGE[k]+"    /    "+(mode==0?"伊甸园":"失乐园")+"     "+issue(),
                "累计增殖  "+num(t.growth)+(k<3?" / "+num(m.goal):"")+" 团    "+m.seconds+" 秒    "+(k==3?100:50)+"%",
                k==3?1:(double)t.growth/Math.max(1,m.goal),0,k);
        }
        card(11,B,294,22,face,edge);card(15,B+2,18,18,paper,tint);
        text("母本  "+num(n)+" / 8,192",38,B+11,77,ink);
        text("单模块 ×"+m.capacity,117,B+11,52,gold);
        text("补充目标",178,B+11,38,soft);
        btn(221,B+3,17,16,"−",()->send(func_146272_n()?47:45));
        label(m.target==0?"关闭":num(m.target),239,B+11,43,9,ink,1);
        btn(283,B+3,17,16,"+",()->send(func_146272_n()?48:46));
        tooltip("每次调整 128 团，按住 Shift 调整 1,024 团",178,B,125,22);
        int row=(D-23)/2;
        for(int i=0;i<4;i++){
            final int index=i;
            int x=11+i%2*149,y=B+23+i/2*row,u=m.detail[6*i],state=m.states[i];
            boolean legacy=t.modules.func_70301_a(i)!=null;
            boolean hot=over(x,y,145,row-1)&&u!=0;
            card(x,y,145,row-1,hot?mix(face,tint,.18f):face,hot?tint:edge);
            if(legacy){text("旧模块 · 取出后转换",x+26,y+row/2,113,gold);continue;}
            text(POSITION[i]+"  "+(u==0?"空机位":u==1?"增殖":"分化"),x+6,y+row/2,51,u==0?soft:ink);
            if(u!=0){
                int p=m.detail[6*i+1];
                label(status(state)+(p>0?" ×"+p:"")+"  ›",x+57,y+row/2,82,8.1,state==8?gold:state==6||state==0?soft:red,2);
                action(x,y,145,row-1,()->{focus=index;go(3);});
            }
        }
        int x=186;
        if(page==3){
            int i=focus*6,kind=m.detail[i],id=m.detail[i+5];
            text("◇  "+POSITION[focus]+"   /   "+status(m.states[focus]),x,I+5,117,gold);
            text(kind==0?"未连接":kind==1?"血钢干细胞团":id>=0&&id<EdenRecipes.branches.length?EdenRecipes.branches[id].mOutputs[0].func_82833_r():"等待分化配方",x,I+21,117,ink);
            pair("本批产出",num(m.detail[i+4]),x,I+36,117,ink);
            pair("进度",m.detail[i+3]==0?"待机":100*m.detail[i+2]/m.detail[i+3]+"%",x,I+50,117,ink);
            btn(x,I+58,117,16,"返回总览",()->go(0));
        }else if(page==1){
            text("◇  成长详情",x,I+6,117,gold);
            for(int i=0;i<4;i++)pair(STAGE[i],num(m.ages[i])+" 团 · "+m.ages[4+i]+" 秒",x,I+21+i*15,117,k==i?gold:ink);
        }else if(page==2){
            text("◇  "+issue(),x,I+6,118,gold);
            pair("主体",m.formed?"已成型":"未成型",x,I+22,116,m.formed?ink:red);
            pair("母本",n==0?"缺少母本":"已就绪",x,I+37,116,n==0?red:ink);
            text(m.issue!=0?EdenCheck.label(m.issue):"点击机位查看批次详情",x,I+52,118,ink);
            text(m.issue!=0?EdenCheck.pos(m.px,m.py,m.pz):"右键实体模块调整参数",x,I+67,118,soft);
        }else{
            text("◇  运行总览",x,I+6,118,gold);
            pair("工作模块",Integer.bitCount(t.activeSlots)+" / "+Integer.bitCount((t.docks|t.docks>>1)&85),x,I+21,117,ink);
            pair("总并行","× "+m.lanes,x,I+35,117,ink);
            pair("耗电 EU/t",num(m.watts),x,I+50,117,ink);
            text(n==8192?"母本储备已满":n==0?"请放入母本":"再存 "+(128-n%128)+" 团增加 1 并行",x,I+67,118,gold);
        }
        footer(m.on,2,3,page==1?"返回总览":"◇   成长详情",()->go(page==1?0:1));
    }
}
