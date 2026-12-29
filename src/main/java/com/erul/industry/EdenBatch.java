package com.erul.industry;

import static com.erul.industry.EdenRecipes.*;
import static com.erul.industry.Industry.Part.*;
import static gregtech.api.recipe.check.CheckRecipeResultRegistry.*;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.util.GTRecipe;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** Reserve one module transaction on copies, including ME shadow stacks. */
final class EdenBatch {
    private final EdenModule tile;
    private final EdenTile parent;
    private final ItemStack[] live;
    private final FluidStack[] tanks;
    private final List<ItemStack> outputs=new ArrayList<>();
    private final long budget;
    private int damage,activity=50,added,lanes,missing,kind=-1;
    private long cost;
    private Stock stock;

    static final class Stock {
        ItemStack[] items;
        FluidStack[] fluids;
        Stock(ItemStack[] input,FluidStack[] fluid){
            items=new ItemStack[input.length];
            for(int i=0;i<input.length;i++)if(input[i]!=null)items[i]=input[i].func_77946_l();
            fluids=new FluidStack[fluid.length];
            for(int i=0;i<fluid.length;i++)if(fluid[i]!=null)fluids[i]=fluid[i].copy();
        }
        boolean take(GTRecipe g,int count){
            return count==0 || g.mEnabled && g.isRecipeInputEqual(true,false,count,fluids,items);
        }
        int available(){
            long n=0;
            for(FluidStack f:fluids)if(f!=null && f.getFluid()==Industry.STABILIZER)n+=f.amount;
            return (int)Math.min(Integer.MAX_VALUE,n);
        }
    }
    EdenBatch(EdenModule t,EdenTile p){
        parent=p;
        tile=t;
        live=t.getStoredInputs().toArray(new ItemStack[0]);
        tanks=t.getStoredFluids().toArray(new FluidStack[0]);
        stock=new Stock(live,tanks);
        budget=p.available(t);
    }
    private boolean spaceFor(ItemStack extra){
        ItemStack[] test=outputs.toArray(new ItemStack[outputs.size()+(extra!=null?1:0)]);
        if(extra!=null)test[test.length-1]=extra;
        return tile.space(test);
    }
    // Calculate one batch as a rational multiplier, rounding only after growth efficiency.
    static int yieldFor(int a,int r,int parallel,int stage,int bonus){
        int base=2*a*parallel;
        return (int)((long)base*(2*a+bonus*r)/(2*a*(stage==3?1:2)));
    }
    static int stabilizerFor(int r,int level){return 50*r*level;}
    private boolean grow(int parallel){
        int a=tile.setting(parent),r=tile.dose(parent);
        int input=tile.input(parent),requested=stabilizerFor(r,input);
        int actual=Math.min(requested,stock.available());
        // The recipe in NEI shows the level-one dose. Meter the real fluid separately.
        Stock next=new Stock(stock.items,stock.fluids);
        if(r>0){
            GTRecipe batch=boost.copy();
            batch.mFluidInputs=new FluidStack[]{boost.mFluidInputs[0].copy(), boost.mFluidInputs[1].copy()};
            if(!next.take(batch,r*parallel))return false;
            int left=actual;
            for(FluidStack f:next.fluids)if(f!=null && f.getFluid()==Industry.STABILIZER){
                int take=Math.min(left,f.amount);f.amount-=take;left-=take;
            }
        }
        if(!next.take(normal,(a-4*r)*parallel))return false;
        int end=r==0?50:Math.min(100,Math.max(0,50+5*tile.demand(parent)-actual/(10*r)));
        int fault=r>0 && (actual<requested || input==0)?(end>=100?4:3):
            end>=100?4:end<20 || end>80?3:end>60?2:end<40?1:0;
        if(tile.safe(parent) && fault!=0){
            missing|=actual<requested?1:8;return false;
        }
        int n=yieldFor(a,r,parallel,parent.stage(),Ritual.bonus);
        int spoiled=fault==2?Math.max(1,n/4):0;
        n=fault>=3?0:fault==1?n*3/4:n-spoiled;
        int returned=fault>=2?Math.min(Math.max(0,(r-1)*parallel),fault>=3?r*parallel:spoiled):0;
        int size=outputs.size();
        for(int i=returned;i>0;i-=64)outputs.add(stack(RAMPANT_STEM_CELL,Math.min(64,i)));
        for(int i=n;i>0;i-=64)outputs.add(stack(BLOODSTEEL_CLUSTER,Math.min(64,i)));
        if(!spaceFor(null)){
            outputs.subList(size,outputs.size()).clear();missing|=16;return false;
        }
        activity=end;damage=fault;added=n;
        stock=next;cost=(long)normal.mEUt*parallel;
        tile.batchFluid=actual;tile.batchSignal=input;
        return true;
    }
    private boolean branch(){
        int stage=parent.stage();
        if(stage==0){missing|=2;return false;}
        for(int i=0;i<branches.length;i++){
            if(kind>=0 && i!=kind)continue;
            GTRecipe g=branches[i];
            Stock next=new Stock(stock.items,stock.fluids);
            if(!next.take(g,1))continue;
            if(i>=4 && stage<2){missing|=2;continue;}
            if(kind<0 && i==YARONG_BRANCH && !parent.supportsReinforcement()){
                tile.needsUmv=true;missing|=4;return false;
            }
            // The cost belongs to this matched branch, including every additional parallel lane.
            if(budget-cost<g.mEUt){missing|=4;return false;}
            ItemStack result=g.mOutputs[0].func_77946_l();
            if(stage<3)result.field_77994_a/=2;
            if(!spaceFor(result)){missing|=16;return false;}
            stock=next;kind=i;cost+=g.mEUt;
            outputs.add(result);
            return true;
        }
        return false;
    }
    CheckRecipeResult start(){
        int cap=parent.parallel();
        if(tile.grow){
            if(cap<1)return tile.waitFor(1);
            if(budget<(long)normal.mEUt*cap)return tile.waitFor(5);
            if(grow(cap))lanes=cap;
        }else while(lanes<cap && branch())lanes++;
        if(lanes==0)return tile.waitFor((missing&16)!=0?7:(missing&8)!=0?13:(missing&1)!=0?3:
            (missing&2)!=0?4:(missing&4)!=0?5:6);
        ItemStack[] result=outputs.toArray(new ItemStack[0]);
        for(int i=0;i<live.length;i++)if(live[i]!=null)
            live[i].field_77994_a=stock.items[i]==null?0:stock.items[i].field_77994_a;
        for(int i=0;i<tanks.length;i++)if(tanks[i]!=null)
            tanks[i].amount=stock.fluids[i]==null?0:stock.fluids[i].amount;
        tile.updateSlots();
        tile.failed=damage!=0;tile.damage=damage;
        tile.lanes=lanes;tile.recipe=kind;
        tile.batchYield=tile.grow?added:outputs.stream().mapToInt(s->s.field_77994_a).sum();
        tile.pending=added;
        tile.dark=tile.grow && tile.dose(parent)>0;
        if(tile.grow){tile.activity=activity;if(tile.dark)tile.serial++;}
        tile.status=tile.failed?9:8;
        tile.mOutputItems=result;
        tile.lEUt=-cost;
        tile.mMaxProgresstime=20*Ritual.seconds[parent.stage()];
        tile.mEfficiency=tile.mEfficiencyIncrease=10000;
        return SUCCESSFUL;
    }
}
