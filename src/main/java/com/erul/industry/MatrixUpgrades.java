package com.erul.industry;

import static com.erul.industry.Industry.Part.*;
import com.erul.industry.Industry.Part;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;

// Each node has two distinct ingredients. A button identifies the exact tier,
// so stale views and double-clicks cannot buy the following tier.
final class MatrixUpgrades {
    static final Part[] MATERIAL={MEMBRANE,NEURAL_MESH,SPIRIT_VESSEL,
                                  MUSCLE_BUNDLE,BONE_PLATE,LIVING_BED};
    static final int[] PARTS={4,8,16,4,8,16};
    static final int[] CELLS={16,32,64};
    private static final int[] RISK_PERCENT={100,50,25,10};
    static int risk(int base,int level) {
        return (base*RISK_PERCENT[level]+99)/100;
    }
    static int count(InventoryPlayer inv,Part part) {
        int n=0;
        for(ItemStack stack:inv.field_70462_a)
            if(stack!=null && stack.func_77973_b()==part.item()) n+=stack.field_77994_a;
        return n;
    }
    static boolean available(InventoryPlayer inv,int node) {
        return count(inv,PRIMAL_STEM_CELL)>=CELLS[node%3] && count(inv,MATERIAL[node])>=PARTS[node];
    }
    private static void take(InventoryPlayer inv,Part part,int n) {
        for(int i=0;i<inv.field_70462_a.length && n>0;i++){
            ItemStack s=inv.field_70462_a[i];
            if(s!=null && s.func_77973_b()==part.item()) n-=inv.func_70298_a(i,n).field_77994_a;
        }
    }
    static boolean buy(MatrixTile tile,InventoryPlayer inv,int node) {
        if(node<0 || node>=6 || tile.busy() || tile.levels[node/3]!=node%3 || !available(inv,node))return false;
        take(inv,PRIMAL_STEM_CELL,CELLS[node%3]);
        take(inv,MATERIAL[node],PARTS[node]);
        tile.levels[node/3]++;
        if(node>=3) tile.limit=tile.maxBatch();
        inv.func_70296_d();
        tile.func_70296_d();
        return true;
    }
}
