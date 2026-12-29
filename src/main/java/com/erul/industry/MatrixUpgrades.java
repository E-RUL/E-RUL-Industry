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
    static ItemStack[] cost(int node) {
        return new ItemStack[]{EdenRecipes.stack(PRIMAL_STEM_CELL,CELLS[node%3]),
            EdenRecipes.stack(MATERIAL[node],PARTS[node])};
    }
}
