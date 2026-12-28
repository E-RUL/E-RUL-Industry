package com.erul.industry;

/** Authoritative effective ticks. Never advance during unknown chunk state. */
public final class PulseTiming {
    public static final int QUIET=60, HIT=70, FRACTURE=100, SPREAD=140, PEEL=200, CRITICAL=260, BREAK=328, TEAR=220, AFTER=340, END=360;
    static final int[] CUES={0,HIT,FRACTURE,SPREAD,164,184,PEEL,230,CRITICAL,292,BREAK};
    static String stage(int age){
        return age<QUIET?"极限压缩":age<HIT?"临界静默":age<FRACTURE?"空间震爆":
            age<SPREAD?"初始裂纹":age<PEEL?"裂纹传播":age<CRITICAL?"晶面剥离":age<BREAK?"临界破碎":age<AFTER?"镜面崩解":"余波消散";
    }
    // Legacy 0.10.0 began tearing at 55 and completed at 160.
    static int migrate(int t){
        if(t>=160)return END;
        return t>=55?TEAR+(t-55)*(END-TEAR)/105:Math.max(0,t)*QUIET/55;
    }
}
