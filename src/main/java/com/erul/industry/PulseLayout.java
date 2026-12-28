package com.erul.industry;

import static java.lang.Math.*;

/** Half-height measured from the equatorial service deck. All eight bows are fixed radial sections. */
public final class PulseLayout {
    public static final int R=47, DECK=20, HEIGHT=2*DECK+1, ABOVE=DECK;
    public static final int NODES=32, DOCKS=8, INNER=37, OUTER=44, BAND=23, FOCUS=0;
    static final String KEYS="CFTGBDRVOLUX";
    public static final int[] nx=new int[NODES], nz=new int[NODES], dx=new int[DOCKS], dz=new int[DOCKS];
    static final int[][] bx=new int[8][DECK+1], bz=new int[8][DECK+1];
    static final String[][] MAP;
    // The inner channel and the outer armour converge independently.
    static int inside(int h){return (int)round(38.0-10.0*pow(h/(double)DECK,2.03));}
    static int depth(int h){return 8-(int)round(5*pow(h/(double)DECK,1.15));}
    static int span(int h){return 7-(int)round(5.5*pow(h/(double)DECK,1.12));}
    static {
        for(int i=0;i<NODES;i++){
            double a=2*PI*i/NODES;
            nx[i]=(int)round(INNER*sin(a)); nz[i]=(int)round(-INNER*cos(a));
            if(i%4==0){dx[i/4]=(int)round(56*sin(a));dz[i/4]=(int)round(-56*cos(a));}
        }
        MAP=generate();
        for(int i=0;i<8;i++)for(int h=0;h<=DECK;h++){
            int sx=Integer.signum(dx[i]), sz=Integer.signum(dz[i]);
            for(int r=1;r<=R;r++)if(at(r*sx,h+DECK,r*sz)!=' '){
                bx[i][h]=r*sx;bz[i][h]=r*sz;break;
            }
        }
    }
    private static String[][] generate(){
        String[][] rows=new String[HEIGHT][2*R+1];
        for(int y=0;y<HEIGHT;y++)for(int z=-R;z<=R;z++){
            StringBuilder row=new StringBuilder();
            for(int x=-R;x<=R;x++)row.append(at(x,y,z));
            rows[HEIGHT-1-y][z+R]=row.toString();
        }
        return rows;
    }
    static char at(int x,int y,int z){
        int ax=abs(x),h=abs(y-DECK),v=y-DECK;
        if(z>=-R && z<=-44 && ax<=6 && v>=-2 && v<=3){
            if(z==-R && v==0 && x==0)return '~';
            if(v==-2 || v==3)return ax>=4?'T':'F';
            if(ax==6)return 'F';
            if(z==-R){
                if(ax==5)return v==0||v==1?' ':'F';
                if(v==0 || v==1 && ax>=3)return 'P';
                return v==2 && ax<=3?'G':'C';
            }
            return v==-1?'C':z==-44?'F':' ';
        }
        double r=hypot(x,z);
        if(r<27||r>47)return ' ';
        int k=(int)round(r);
        double a=atan2(x,-z)*16/PI;
        int n=(int)round(a);
        if(h==0 && x==nx[n&31] && z==nz[n&31])return 'L';
        double d=abs(a-n)*r*PI/16;
        // Rotate the sample into the closest of eight bow planes.
        double angle=(a-4*round(a/4))*PI/16;
        double u=r*cos(angle),w=abs(r*sin(angle));
        int t=(int)round(w),s=span(h),p=(int)round(u)-inside(h),b=depth(h);
        if(t<=s && p>=0 && p<b){
            if(h==DECK)return t==0 && p==0?'L':p==1?'O':'F';
            if(h>=DECK-2 && t<2)return p==0?'L':p==1?'O':'T';
            if(p==0)return t==0?'U':t==1?'O':t==s?'F':h%6==0?'C':'T';
            if(p==b-1)return t==s||h%6==4?'F':t==1?'C':t==0?'U':'T';
            if(t==s)return p==1?'B':h%5==2?'F':p==b-2?'T':'C';
            if(h<=4)return t<=2?p==1?'R':p==b-2?'B':p==2?'D':'F':p%2==0?'F':'C';
            if(t==0)return p==1?'B':'U';
            if(p==1 && t==1)return 'B';
            if(h%4==0||t>=s-1||h>=9||p>=b-2)return 'F';
            return ' ';
        }
        if(k<INNER||k>OUTER||h>3)return ' ';
        boolean bridge=d<=1.46;
        if(k==37)return !bridge?' ':h==0?'R':h==1?'F':' ';
        if(k==38||k==39){
            if(h<2)return k==38?'O':bridge?'U':'F';
            if(h==2)return bridge?'F':k==38?'C':' ';
            return bridge && k==39?'T':' ';
        }
        if(k<=42){
            if(bridge)return h==0?'D':h==1?'B':h==2?'F':k==41?'R':' ';
            
            return ' ';
        }
        if(k==43)return h==0?'U':h==1?'F':bridge&&h==2?'T':' ';
        if(h==0)return d<2?'B':d<3?'G':'F';
        if(h==1)return d<3.2?'T':'C';
        if(h==2 && d<2.4)return 'T';
        return ' ';
    }
}
