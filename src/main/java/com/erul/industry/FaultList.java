package com.erul.industry;

import gregtech.api.structure.StructureChecker;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import net.minecraft.world.World;

/** Six positions packed as integer triples and a kind. Revision sent last. */
final class FaultList {
    static final int SIZE=25;
    final int[] data=new int[SIZE];
    int count;
    void reset(){
        java.util.Arrays.fill(data,0,SIZE-1,0);
        count=0;data[SIZE-1]++;
    }
    void mark(int kind,int x,int y,int z){
        if(count>=6)return;
        int i=count++*4;
        data[i]=kind;data[i+1]=x;data[i+2]=y;data[i+3]=z;
    }
    int[] append(int... values){
        int[] all=java.util.Arrays.copyOf(values,values.length+SIZE);
        System.arraycopy(data,0,all,values.length,SIZE);
        return all;
    }
    <T> StructureChecker<T> checker(T machine){
        return new StructureChecker<T>(machine,true,new java.util.ArrayList<>()){
            @Override public boolean visit(IStructureElement<T> element,World w,int x,int y,int z,int a,int b,int c){
                if(super.visit(element,w,x,y,z,a,b,c))return true;
                mark(1,x,y,z);return count<6;
            }
            @Override public boolean blockNotLoaded(IStructureElement<T> e,World w,int x,int y,int z,int a,int b,int c){
                success=false;mark(3,x,y,z);return false;
            }
        };
    }
}
