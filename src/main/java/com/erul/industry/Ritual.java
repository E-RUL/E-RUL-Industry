package com.erul.industry;

import java.io.File;
import java.util.Random;
import net.minecraftforge.common.config.Configuration;

/** Server owns the outcome and charge. A stored batch never runs the lottery again. */
final class Ritual {
    static int bonus=16;
    static final int[] seconds={20,12,6,3};
    static int discovery, startingLP, unitLP, ticks, risk;
    static final int[] LIMITS = {1,4,8,16,32,48,64};
    static void configure(File file) {
        Configuration c = new Configuration(file);
        c.load();
        discovery = c.getInt("discovery", "bloodsteel", 100, 1, 10000, "Dish discovery chance per 10000 attempts");
        startingLP = c.getInt("startingLP", "matrix", 10000, 0, 1000000, "LP per batch");
        unitLP = c.getInt("unitLP", "matrix", 2500, 1, 1000000, "LP per input");
        ticks = c.getInt("duration", "matrix", 400, 20, 72000, "Ticks per batch");
        risk = c.getInt("risk", "matrix", 100, 0, 10000, "Per-item risk out of 10000, affects the whole batch");
        int[] stages=EdenTile.thresholds;
        if(!c.get("eden","expandedGrowth",false).getBoolean(false)){
            if(c.get("eden","branch",512).getInt()==32 && c.get("eden","mature",8192).getInt()==256
                    && c.get("eden","complete",65536).getInt()==1024){
                c.get("eden","branch",512).set(512);
                c.get("eden","mature",8192).set(8192);
                c.get("eden","complete",65536).set(65536);
            }
            c.get("eden","expandedGrowth",false).set(true);
        }
        stages[1]=c.getInt("branch", "eden",512,1,1000000000,"Net clusters for basic differentiation");
        stages[2]=c.getInt("mature", "eden",8192,stages[1]+1,1500000000,"Net clusters for advanced differentiation");
        stages[3]=c.getInt("complete", "eden",65536,stages[2]+1,2000000000,"Net clusters for full yield");
        bonus=c.getInt("rageBonus","eden",16,1,32,"Extra clusters per rampant cell at full maturity");
        String[] age={"sprout","young","mature","complete"};
        for(int i=0;i<4;i++)seconds[i]=c.getInt(age[i]+"Seconds","eden",seconds[i],1,3600,"Real cycle at 20 TPS, in seconds");
        if (c.hasChanged()) c.save();
    }
    static int cost(int amount) { return startingLP + unitLP * amount; }
    static boolean rampant(Random random, int amount, int level) {
        for (int i = 0; i < amount; i++) if (random.nextInt(10000) < MatrixUpgrades.risk(risk, level)) return true;
        return false;
    }
}
