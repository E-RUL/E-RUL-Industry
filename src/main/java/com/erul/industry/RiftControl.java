package com.erul.industry;

import java.util.Random;
import static java.lang.Math.*;

/** Shared geometry and first-pass tuning. S uses 12 units per percent, time uses effective ticks. */
final class RiftControl {
    static final int FULL=1200, DEFAULT_TARGET=60, GRACE=80, RECHECK=40, CLOSE=100;
    static final int MIN_RADIUS=192, MAX_RADIUS=384, TIDE=6000;
    static final int WARN_TICKS=200, FINAL_WARN_TICKS=60;
    static final long YAZI_PER_AREA=1000L;

    // First-pass tuning. An unsupported default rift reaches zero at the minimum radius.
    // One further long pressure cycle takes a maintained rift to the maximum.
    static int radius(long clock){
        long excess=Math.max(0,Math.min(TIDE,clock-GRACE-DEFAULT_TARGET*12));
        return MIN_RADIUS+(int)((MAX_RADIUS-MIN_RADIUS)*excess/TIDE);
    }
    static long release(int radius){return YAZI_PER_AREA*radius*radius;}
    static final int CAPACITY=7_500_000, BASE_EU=3_200_000, EU_PER_PERCENT=30_000;
    static final int HALF=26, OUTER=24, THROAT=16, SOCKETS=6;
    static final int[] X={-23,23,-46,46,-23,23}, Z={-39,-39,0,0,39,39};
    static int rotation(net.minecraftforge.common.util.ForgeDirection front){
        switch(front){
            case EAST:return 1;
            case SOUTH:return 2;
            case WEST:return 3;
            default:return 0;
        }
    }
    static int x(int slot,int rotation){
        int dx=(rotation&1)==0?X[slot]:-Z[slot];
        return rotation>=2?-dx:dx;
    }
    static int z(int slot,int rotation){
        int dz=(rotation&1)==0?Z[slot]:X[slot];
        return rotation>=2?-dz:dz;
    }
    static int cores(int stability){
        if(stability>=840)return 1;
        if(stability>=480)return 2;
        if(stability>=240)return 4;
        return stability>=60?8:16;
    }
    static double pressure(long tick){
        return 1+.28*sin(2*PI*tick/TIDE)+.11*sin(2*PI*tick/1360)+.045*sin(2*PI*tick/460);
    }
    static int demand(long tick,int target){return (int)round((BASE_EU+target*EU_PER_PERCENT)*pressure(tick));}
    static long escape(int loss){return 1000L+loss*10L;}
    static double correction(int error,int power,int load,long clock){
        double capacity=power*(double)CAPACITY;
        double speed=min(6,.85*capacity/load);
        double tide=.55*(pressure(clock)-1)/power;
        double deficit=max(0,1-capacity/load);
        return max(-speed,min(speed,error*.025))-tide-deficit;
    }
    static double height(double loss){return 32+20*loss;}
    static double breadth(double loss){return .67+.72*loss;}
    // A fixed spine is shared by picking and rendering. Instability affects both ends equally.
    private static final double[] noise=new double[218];
    static {
        Random random=new Random(31896);
        for(int i=0;i<noise.length;i++)noise[i]=random.nextDouble()-.5;
    }
    static double axis(int i,double t){
        double center=1.35*sin(48*.13+t*.012)+.7*cos(48*.34)+noise[48]*1.5;
        return 1.35*sin(i*.13+t*.012)+.7*cos(i*.34)+noise[i]*1.5-center*exp(-abs(i-48)/8.);
    }
    static double width(int i,double t,double open){
        return .045+open*pow(max(0,sin(PI*i/96)),.73)*(5.8+1.25*cos(i*.17+t*.026)+noise[i+121]*2.8);
    }
    static double angle(double t){return 28+3*sin(t*.01);}
    static double distance(double x,double y,double z,double loss,double t){
        double index=48+96*y/height(loss);
        if(index<0 || index>96)return Double.POSITIVE_INFINITY;
        int i=min(95,(int)index);
        double f=index-i;
        double a=toRadians(angle(t)),scale=breadth(loss);
        double center=(1-f)*axis(i,t)+f*axis(i+1,t);
        double width=(1-f)*width(i,t,1)+f*width(i+1,t,1);
        double u=(x*cos(a)-z*sin(a))/scale-center;
        double v=(x*sin(a)+z*cos(a))/(scale*.55);
        return (hypot(u,v)-width)*scale;
    }
}
