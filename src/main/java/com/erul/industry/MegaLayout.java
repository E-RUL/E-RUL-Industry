package com.erul.industry;

import java.util.Arrays;
import static java.lang.Math.*;

/** Block centres in the plant's frame. Ground is y=0, +z is the entrance.
 * Only put() converts into StructureLib's top-down, front-to-back coordinates. */
final class MegaLayout {
    enum Kind {
        NIGHT(31913, "polar_night", "Extreme Temperature Metallurgical Complex", 57,42,53,29, 61,37,61, 11),
        STAR(31914, "star_etch", "Beam Microfabrication and Nanofabrication Center", 41,32,93,47, 41,27,95, 11),
        SKY(31915, "firmament", "Multi-Chamber Fusion Cluster", 83,33,84,42, 85,31,85, 12),
        WORKS(31918, "artificer", "Imperial Precision Assembly Plant", 65,28,62,32, 73,29,65, 11),
        MATTER(31919, "myriad", "Six-Vessel Matter Reconstruction Plant", 65,40,62,32, 65,41,65, 11),
        MAGIC(31920, "arcana", "Extraterrestrial Spell Replication Center", 67,42,70,36, 77,45,77, 11);

        final int id, width, height, depth, frontZ, oldWidth, oldHeight, oldDepth, tier;
        final String key, title;

        Kind(int id, String key, String title, int width, int height, int depth, int frontZ,
             int oldWidth, int oldHeight, int oldDepth, int tier) {
            this.id=id; this.key=key; this.title=title; this.tier=tier;
            this.width=width; this.height=height; this.depth=depth; this.frontZ=frontZ;
            this.oldWidth=oldWidth; this.oldHeight=oldHeight; this.oldDepth=oldDepth;
        }
        int top() { return height - 3; }
        int top(int gen) { return gen == 28 ? top() : oldHeight - 3; }
        int half(int gen) { return (gen == 28 ? width : oldWidth) / 2; }
        int depth(int gen) { return gen == 28 ? depth : oldDepth; }
        String piece(int gen) { return gen == 28 ? key : key + "_0" + gen; }
    }

    // Shared ABC locations. The six heaters have deliberately not moved.
    static final int RETORT_HEATER_Y = 8;
    static final int[][] RETORTS = {{-24,32},{-12,11},{-12,53},{24,32},{12,11},{12,53}};
    private static final int[] SIDES = {-1,1};
    private static final char ARMOUR='a', BLUE='c', SILVER='f', VIOLET='m', TEAL='p', ICE='s',
        PURPLE='t', VOID='U', PALE='N', RED='O', GOLD='W', GLASS='g';
    private final char[][][] blocks;
    private final Kind kind;

    private MegaLayout(Kind kind) {
        this.kind=kind;
        blocks=new char[kind.height][kind.depth][kind.width];
        for (char[][] layer : blocks) for (char[] row : layer) Arrays.fill(row,' ');
    }

    static String[][] layers(Kind kind) {
        MegaLayout m=new MegaLayout(kind);
        switch (kind) {
            case NIGHT: m.night(); break;
            case SKY: m.fusion(); break;
            case MAGIC: m.magic(); break;
            case STAR: m.etch(); break;
            case WORKS: m.works(); break;
            case MATTER: m.matter(); break;
        }
        m.desk();
        String[][] result=new String[kind.height][kind.depth];
        for(int y=0;y<kind.height;y++) for(int z=0;z<kind.depth;z++) result[y][z]=new String(m.blocks[y][z]);
        return result;
    }

    private void put(int x,int y,int z,char c) {
        // Inert backing below the process deck. Reserve radiant alloy for the
        // exposed crowns, the upper press and the rail above the assembly heads.
        if (c == ARMOUR && y >= (kind == Kind.SKY ? 12 : kind == Kind.WORKS ? 18 : 16)) c='v';
        blocks[kind.height-1-y][kind.frontZ-z][kind.width/2+x]=c;
    }

    private void box(int x,int y,int z,int u,int v,int w,char c) {
        for(int a=min(x,u);a<=max(x,u);a++) for(int b=min(y,v);b<=max(y,v);b++)
            for(int d=min(z,w);d<=max(z,w);d++) put(a,b,d,c);
    }

    private void slab(int x,int y,int z,int rx,int rz,char c) {
        box(x-rx,y,z-rz,x+rx,y,z+rz,c);
    }

    private static int near(double n) { return (int)round(n); }

    // Face-connected inclines. Only fill the joints, never the entire bounding box.
    private void pipe(int x,int y,int z,int u,int v,int w,char c) {
        int n=max(1,max(abs(u-x),max(abs(v-y),abs(w-z))));
        int a=x,b=y,d=z;
        for(int i=1;i<=n;i++) {
            double f=i/(double)n;
            int p=x+near((u-x)*f),q=y+near((v-y)*f),r=z+near((w-z)*f);
            put(a,b,d,c); put(p,b,d,c); put(p,q,d,c); put(p,q,r,c);
            a=p; b=q; d=r;
        }
    }

    private static int oct(int x,int z) {
        return max(max(abs(x),abs(z)),near((abs(x)+abs(z))/sqrt(2)));
    }

    private void ring(int x,int y,int z,int r,int t,char c) {
        for(int i=-r;i<=r;i++) for(int j=-r;j<=r;j++) {
            int d=oct(i,j);
            if(d<=r && d>r-t) put(x+i,y,z+j,c);
        }
    }

    // 56 front sockets, same three rows and relative coordinates as both older desks.
    // Every hatch keeps its own backing. Only the fixed controller has a logic station behind it.
    private void desk() {
        boolean magic=kind==Kind.MAGIC;
        char frame=magic?VOID:ARMOUR, band=magic?GOLD:SILVER;
        char accent=magic?PALE:kind==Kind.SKY?VIOLET:kind==Kind.MATTER?TEAL:kind==Kind.WORKS?RED:BLUE;
        int z=kind.frontZ;
        int reach=kind==Kind.NIGHT?16:kind==Kind.SKY?9:kind==Kind.MATTER?9:kind==Kind.MAGIC?31:z-6;
        for(int s:SIDES) {
            box(4*s,0,reach,4*s,0,z-2,frame);
            box(4*s,1,reach,4*s,1,z-3,accent);
            for(int h=reach;h<=z-3;h+=5) box(-3,0,h,3,0,h,frame);
            box(10*s,0,z-2,10*s,4,z,frame);
            box(11*s,0,z-2,11*s,3,z-1,accent);
            put(10*s,2,z,magic?'e':'n');
            put(10*s,4,z,band);
        }
        box(-9,0,z-1,9,0,z,frame);
        box(-9,1,z-1,9,3,z-1,magic?'u':'4');
        box(-9,1,z,9,3,z,'S');
        box(-9,4,z-1,9,4,z,band);
        box(-2,4,z,2,4,z,accent);
        box(-1,5,z-1,1,5,z,frame);
        put(0,5,z,band);
        put(0,2,z-1,'n');
        put(0,2,z,'~');
    }
    // Open toroids. The four large bridges per ring carry the actual ignition assemblies,
    // the eight narrower pairs are cut off at the vacuum gap.
    private void fusion() {
        for(int sx:SIDES) for(int sz:SIDES) {
            int x=21*sx,z=21*sz;
            for(int u=-20;u<=20;u++) for(int v=-20;v<=20;v++) {
                int r=near(hypot(u,v)),a=x+u,b=z+v;
                if(r<7 || r>20) continue;
                double angle=atan2(u,v);
                int joint=near(angle*6/PI);
                double off=abs(u*cos(joint*PI/6)-v*sin(joint*PI/6));
                boolean main=joint%3==0, rib=off<(main?2.1:1.24);
                if(r==8 || r==17) {
                    if(off<2.4) put(a,0,b,ARMOUR);
                    if(off<2.4) box(a,1,b,a,3,b,BLUE);
                }
                if(r>=9 && r<=16 && rib) put(a,1,b,ARMOUR);
                if(r>=10 && r<=16) put(a,5,b,r==13?VIOLET:ARMOUR);
                if(r==10 || r==16) put(a,6,b,BLUE);
                if(r==11 || r==15) put(a,6,b,VIOLET);
                if(r==13) { put(a,6,b,'G'); put(a,7,b,'G'); }
                if(r==9 || r==17) {
                    put(a,4,b,SILVER);
                    put(a,5,b,BLUE);
                    if(off<2.5) put(a,8,b,SILVER);
                }
                if(r==8 || r==18) {
                    put(a,4,b,ARMOUR);
                    if(off<2.6) {
                        put(a,5,b,BLUE); put(a,6,b,'d');
                        put(a,7,b,VIOLET); put(a,8,b,ARMOUR);
                    }
                }
                if(!rib) continue;
                if(r<=8 || r>=18) {
                    if(r==20 && !main) continue;
                    if(r==8 || r==18 || off<.9) {
                        box(a,1,b,a,10,b,BLUE);
                        put(a,6,b,main?SILVER:VIOLET);
                        put(a,3,b,ARMOUR);
                    }
                }
                if((r>=8 && r<=10) || (r>=16 && r<=19)) {
                    if(r==8 || r==18 || off<.9) {
                        box(a,9,b,a,11,b,ARMOUR);
                        put(a,11,b,VIOLET);
                        put(a,12,b,SILVER);
                        if(off<.85) put(a,13,b,ARMOUR);
                    }
                }
                if(main && r>=8 && r<=18) {
                    put(a,12,b,ARMOUR);
                    put(a,13,b,off>1.5?SILVER:BLUE);
                    if(r>=11 && r<=15) put(a,14,b,VIOLET);
                    if(r>=11 && r<=15) {
                        put(a,15,b,ARMOUR); put(a,16,b,VIOLET);
                        if(off<1.1) put(a,17,b,r==13?'d':SILVER);
                    }
                }
            }
            for(int d:SIDES) for(int axis=0;axis<2;axis++) {
                int i=axis==0?d:0,k=axis==0?0:d;
                int a=x+13*i,b=z+13*k;
                put(a,12,b,'K'); put(a,13,b,'R'); put(a,14,b,'X');
                put(a,15,b,'M'); put(a,16,b,'l');
                put(x+i*9,10,z+k*9,'I'); put(x+i*19,9,z+k*19,'V');
            }
            for(int h:new int[]{3,5,7}) pipe(sx*15,h,sz*15,0,h,0,h==5?'G':ARMOUR);
            for(int d:SIDES) pipe(sx*13+d,4,sz*13-d,d,4,-d,VIOLET);
        }
        for(int y=0;y<=19;y++) {
            int r=y<3?11:y<6?9:y<10?8:y<14?6:4;
            ring(0,y,0,r,y%4==0?3:1,y==5||y==13?SILVER:y==9||y==18?'G':y<6?ARMOUR:VIOLET);
        }
        for(int s:SIDES) for(int d:SIDES) for(int y=4;y<=32;y++) {
            int r=5+near(2*sin((y-5)*PI/25));
            slab(s*r,y,d*r,1,1,y==13||y==27||y==32?SILVER:y>=29?VIOLET:ARMOUR);
            put(s*(r-1),y,d*(r-1),'G');
            if(y<28) put(s*(r+1),y,d*(r+1),VIOLET);
        }
        ring(0,13,0,5,2,SILVER);
        ring(0,27,0,9,2,ARMOUR); ring(0,28,0,9,1,VIOLET);
        ring(0,29,0,9,1,SILVER); ring(0,29,0,8,1,'G');
    }

    // Paired throats and eight heat exchangers, not a filled blast furnace.
    private void night() {
        for(int s:SIDES) {
            for(int d:SIDES) {
                int x=20*s,z=16*d;
                for(int y=0;y<16;y++) {
                    int r=y<2?7:y<5||y==10||y==11?6:y<14?5:y==14?4:3;
                    ring(x,y,z,r,y==1||y==4||y==11||y>=13?2:1,
                        y==4||y==11?SILVER:y==14?GOLD:y<4||y==10||y==15?ARMOUR:BLUE);
                }
                for(int i:SIDES) {
                    box(x+i*5,5,z,x+i*5,9,z,ARMOUR);
                    box(x,5,z+i*5,x,9,z+i*5,'G');
                }
                box(x,5,z-5*d,x,10,4*d,ARMOUR);
                box(x,8,z-5*d,x,8,4*d,SILVER);
                for(int h:new int[]{1,3,5}) pipe(10*s,h,10*d,x,h,z,h==3?BLUE:ARMOUR);
                put(x,11,z-5*d,'M'); put(x,13,z-5*d,'V');
                put(x,12,z-5*d,'l'); put(x,9,z-5*d,ICE);
            }
            for(int y=0;y<=35;y++) {
                int p=near(21+2*sin(PI*(max(y,8)-8)/25)-max(0,y-25)*.95);
                int w=y<3?6:y<6?5:y<9?4:3, r=y<3?9:y<6?7:5;
                char c=y<3||y==7?ARMOUR:y==6||y==34?SILVER:BLUE;
                for(int d:SIDES) {
                    box(s*(p-w),y,r*d,s*(p+w),y,r*d,c);
                    box(s*(p+w*d),y,-r,s*(p+w*d),y,r,c);
                    if(y>8 && y<33) {
                        box(s*(p-1),y,r*d,s*(p+1),y,r*d,ARMOUR);
                        if(y<30) put(s*p,y,r*d,y%9==0?ICE:'G');
                        put(s*(p+w),y,3*d,SILVER);
                        put(s*(p-w),y,4*d,ARMOUR);
                    }
                    if(y>=29 && y<=33) pipe(15*s,y,5*d,10*s,y,7*d,y==32?SILVER:ARMOUR);
                }
                if(y>=8 && y<33) box(s*(p+4),y,-2,s*(p+4),y,2,y%7==1?SILVER:ARMOUR);
                if(y==0 || y==7 || y==35) slab(s*p,y,0,w,r,c);
            }
            for(int y=17;y<=23;y++) {
                int p=14+max(0,abs(y-20)-1);
                box(p*s,y,-2,p*s,y,2,SILVER);
                for(int d:SIDES) box((p+1)*s,y,3*d,21*s,y,3*d,y==20?ICE:BLUE);
                if(y==17||y==23) box(p*s,y,-2,21*s,y,2,ARMOUR);
            }
            box(13*s,18,-2,13*s,22,2,ARMOUR);
            box(14*s,18,0,21*s,22,0,BLUE);
            box(12*s,19,-1,12*s,21,1,'8');
        }
        int[] radii={17,17,16,16,16,16,16,15,14,14,14,13,12,11,9,8,7,
            0,0,0,0,0,0,0,0,6,7,8,10,12,13,13,13,13,13,12,10,10,9,8};
        for(int y=0;y<radii.length;y++) {
            int r=radii[y];
            if(r==0) continue;
            char c=y==15||y==26?'8':y==6||y==11||y==28||y==35?SILVER:
                y==7||y==13||y==29||y==38?GOLD:y==4||y==12||y>=30&&y<=33?BLUE:ARMOUR;
            ring(0,y,0,r,2,c);
            if(y<17) ring(0,y,0,5+max(0,13-y)/2,2,y>=10?'8':ARMOUR);
            else ring(0,y,0,5+(y-25)/5,2,y==26?'8':ARMOUR);
        }
        for(int i=0;i<8;i++) {
            double f=(i+.5)*PI/4;
            for(int y=1;y<=41;y++) {
                if(y>=17 && y<28) continue;
                int r=y<8?16:y<12?15:y<15?13:y<17?10:y<35?14:y<38?13:10;
                int x=near(r*sin(f)),z=near(r*cos(f));
                slab(x,y,z,1,1,y==7||y==15||y==34||y==37?SILVER:y==12||y>=38?ARMOUR:BLUE);
                if(y==3 || y==11 || y==31 || y==35) pipe(x,y,z,near(6*sin(f)),y,near(6*cos(f)),ARMOUR);
            }
            int x=near(7*sin(f)),z=near(7*cos(f));
            put(x,15,z,'H'); put(x,16,z,'X'); put(x,26,z,'I');
            put(near(14*sin(f)),32,near(14*cos(f)),ICE);
        }
        for(int d:SIDES) {
            box(d*4,3,0,d*16,3,0,ARMOUR);
            box(d*4,11,0,d*13,11,0,ARMOUR);
            box(d*4,27,0,d*8,27,0,ARMOUR);
            box(d*4,28,0,d*11,28,0,BLUE);
            box(d*4,31,0,d*15,31,0,BLUE);
            box(d*4,35,0,d*12,35,0,BLUE);
            for(int y:new int[]{14,29,36}) ring(0,y,0,radii[y]+1,3,ARMOUR);
        }
        for(int h:new int[]{5,10,31,33,36}) {
            int r=radii[h];
            for(int x=-r;x<=r;x++) for(int z=-r;z<=r;z++)
                if(oct(x,z)==r && abs(sin(4*atan2(x,z)))<.47) put(x,h,z,h<11?'8':'G');
        }
    }

    // Leave the front arch split. Only the three interlocking orbital tracks and
    // the crystal are suspended. Four cardinal process tables each carry four eyes.
    private void magic() {
        ring(0,0,0,33,2,VOID); ring(0,1,0,32,1,GOLD);
        ring(0,0,0,26,2,VOID); ring(0,0,0,20,2,VOID);
        ring(0,1,0,25,2,VIOLET); ring(0,1,0,21,2,VIOLET);
        ring(0,2,0,24,1,PALE); ring(0,2,0,21,1,GOLD);
        for(int y=0;y<11;y++) {
            int r=y<4?12-y:y<7?6:12-y;
            ring(0,y,0,r,2,y==2?PALE:y==4||y==7||y==10?GOLD:VOID);
        }
        for(int s:SIDES) for(int d:SIDES) {
            int x=s*21,z=d*21;
            pipe(0,0,0,s*23,0,d*23,PURPLE);
            for(int y=0;y<38;y++) {
                int r=y<3?6:y<6?5:y==6||y>=21&&y<=23?4:y<26?3:y<31?2:y<35?1:0;
                ring(x,y,z,r,2,y==3||y==21||y==26||y>=31?GOLD:y==6||y==24?PALE:y<7?VOID:y<21?VIOLET:PURPLE);
                if(y>=7 && y<=20) for(int k:SIDES) {
                    put(x+3*k,y,z,GOLD); put(x,y,z+3*k,GOLD);
                    for(int n:SIDES) put(x+2*k,y,z+2*n,PALE);
                }
                if(y>=5 && y<=30) {
                    int g=near(24-14*pow((y-5)/26.,2));
                    slab(g*s,y,g*d,1,1,PALE);
                    put((g+1)*s,y,(g+1)*d,GOLD);
                }
            }
            box(x,38,z,x,41,z,'e');
            slab(x,39,z,1,0,'d'); slab(x,39,z,0,1,'d'); put(x,39,z,'e');
        }
        for(int s:SIDES) for(int axis=0;axis<2;axis++) {
            for(int i=-2;i<=2;i++) {
                path(axis,i,0,s*3,i,0,s*32,VOID);
                if(abs(i)<2) path(axis,i,1,s*4,i,1,s*30,PALE);
                path(axis,i,3,s*19,i,3,s*23,'r');
            }
            path(axis,0,2,s*5,0,2,s*29,GOLD);
            path(axis,0,3,s*11,0,3,s*12,'w');
            path(axis,0,3,s*11,0,3,s*11,'V');
            path(axis,0,4,s*12,0,4,s*12,'M');
            for(int d:SIDES) {
                for(int k=1;k<=2;k++) {
                    int x=k*d;
                    path(axis,x,4,s*21,x,4,s*21,'w');
                    path(axis,x,4,s*20,x,4,s*20,'B');
                    path(axis,x,4,s*22,x,4,s*22,'B');
                    path(axis,x,5,s*21,x,5,s*21,'X');
                    path(axis,x,5,s*22,x,5,s*22,'h');
                }
                int p=d*14;
                path(axis,p-2,0,s*19,p+2,1,s*23,VOID);
                path(axis,p,1,s*21,p,15,s*21,PURPLE);
                path(axis,p-2,6,s*21,p+2,6,s*21,GOLD);
                path(axis,p-1,7,s*21,p+1,7,s*21,PALE);
                for(int y=2;y<=15;y++) {
                    int w=y<=6||y==15?2:1;
                    for(int k:SIDES) {
                        path(axis,p-w,y,s*21+k*w,p+w,y,s*21+k*w,y==6||y==15?GOLD:y<6?PURPLE:PALE);
                        path(axis,p+k*w,y,s*21-w,p+k*w,y,s*21+w,y==6||y==15?GOLD:y<6?PURPLE:PALE);
                    }
                }
                for(int i=axis==0&&s==1?10:0;i<=14;i++) {
                    int y=near(16+13*sqrt(max(0,1-pow((i+5)/19.,2))));
                    if(i==14) path(axis,i*d,15,s*21-1,i*d,21,s*21+1,PALE);
                    path(axis,i*d,y-1,s*21-1,i*d,y+1,s*21+1,PALE);
                    path(axis,i*d,y+2,s*21,i*d,y+3,s*21,PURPLE);
                    path(axis,i*d,y+4,s*21,i*d,y+4,s*21,GOLD);
                }
            }
        }
        ring(0,4,0,9,4,GOLD);
        ring(0,5,0,6,2,VOID);
        ring(0,6,0,6,2,VOID);
        for(int t=0;t<3;t++) {
            int x=0,y=0,z=0;
            for(int i=0;i<=360;i++) {
                double a=i*PI/180,f=t*2*PI/3+.15,b=.58+t*.43,r=11+2*t;
                int u=near(r*(cos(a)*cos(f)-sin(a)*sin(f)*cos(b)));
                int v=23+near(r*sin(a)*sin(b));
                int w=near(r*(cos(a)*sin(f)+sin(a)*cos(f)*cos(b)));
                if(i>0) pipe(x,y,z,u,v,w,t==2?GOLD:t==1?PALE:SILVER);
                x=u; y=v; z=w;
            }
        }
        for(int y=13;y<=33;y++) {
            int r=near(6*(1-abs(y-23)/10.));
            ring(0,y,0,r,2,y==23?GOLD:'d');
            for(int s:SIDES) { put(s*r,y,0,PURPLE); put(0,y,s*r,GOLD); }
        }
        ring(0,23,0,7,2,GOLD);
        box(0,14,0,0,32,0,'e');
    }

    private void path(int axis,int x,int y,int z,int u,int v,int w,char c) {
        if(axis==0) box(x,y,z,u,v,w,c);
        else box(z,y,x,w,v,u,c);
    }

    private void etch() {
        for(int s:SIDES) {
            for(int x:new int[]{2,5,7}) box(s*x,0,-45,s*x,0,44,ARMOUR);
            box(6*s,2,-42,6*s,2,41,VIOLET);
            box(4*s,5,-43,4*s,5,41,ARMOUR);
            box(4*s,6,-43,4*s,6,41,'d');
            for(int n=0;n<8;n++) {
                int z=-36+n*10,x=15*s;
                for(int y=0;y<=10;y++) {
                    int w=y<=1?5:y<10?4:3;
                    char c=y<3||y==9?ARMOUR:y==10?SILVER:PALE;
                    for(int d:SIDES) {
                        box(x+w*d,y,z-4,x+w*d,y,z+4,c);
                        box(x-w,y,z+4*d,x+w,y,z+4*d,c);
                        if(y>=4&&y<=7) box(x-2,y,z+4*d,x+2,y,z+4*d,y==6?'d':ARMOUR);
                    }
                }
                box(x+4*s,4,z-3,x+4*s,8,z+3,ARMOUR);
                box(x+4*s,6,z-2,x+4*s,6,z+2,'d');
                if(n<7) {
                    box(19*s,3,z-1,19*s,4,z+1,'4');
                    box(20*s,3,z-1,20*s,4,z+1,'S');
                    box(20*s,2,z-1,20*s,2,z+1,SILVER);
                }
                for(int i:new int[]{-3,0,3}) {
                    box(4*s,1,z+i,15*s,1,z+i,ARMOUR);
                    pipe(x,11,z+i,s*7,16,z+i,i==0?'G':SILVER);
                }
                box(s*7,2,z-1,s*7,15,z+1,ARMOUR);
                box(s*7,7,z-1,s*7,9,z+1,SILVER);
                box(s*9,11,z,s*9,18,z,VIOLET);
                slab(x,11,z,2,2,ARMOUR);
                slab(x,12,z,1,1,SILVER);
                put(x,12,z,'X'); put(x,11,z,'M');
                put(7*s,14,z,'J'); put(7*s,15,z,'l');
                put(7*s,16,z,'L');
                if(n<7) { put(9*s,17,z,'F'); put(9*s,18,z,'P'); }
                put(x,9,z+4,'n');
            }
            for(int y:new int[]{11,23}) {
                box(5*s,y,-43,5*s,y,39,ARMOUR);
                box(6*s,y,-43,6*s,y,39,y==23?'G':SILVER);
            }
        }
        for(int n=0;n<9;n++) {
            int z=-42+n*10,r=n==0?13:n==8?12:n%2==1?9:11;
            for(int u=-r-1;u<=r+1;u++) for(int v=-r-1;v<=r+1;v++) {
                int d=oct(u,v),y=17+v;
                if(d>r+1 || d<r-5) continue;
                boolean clamp=abs(sin(4*atan2(u,v)-PI/2))<.36;
                if(d==r+1 && !clamp) continue;
                if(d==r||d==r-3||d==r-5)
                    put(u,y,z,d==r-3?PALE:d==r-5?SILVER:ARMOUR);
                if(d>=r-3) put(u,y,z,d==r-2?SILVER:ARMOUR);
                if(d>=r-2 && clamp) box(u,y,z,u,y,z+2,d==r+1?SILVER:VIOLET);
                if(d==r-3) box(u,y,z+1,u,y,z+2,SILVER);
                if(d==r-4) { put(u,y,z,PALE); put(u,y,z+1,'d'); }
            }
            for(int s:SIDES) {
                box(5*s,0,z-1,6*s,10,z+1,ARMOUR);
                box(5*s,3,z-1,6*s,4,z+1,SILVER);
                box(6*s,6,z+1,6*s,9,z+1,'G');
            }
        }
        for(int z:new int[]{-45,42}) {
            for(int x=-7;x<=7;x++) for(int y=-7;y<=7;y++) {
                int r=oct(x,y);
                if(r<3||r>7) continue;
                put(x,17+y,z,r==6?SILVER:r==4?'d':r==3?PALE:ARMOUR);
                if(r==7) box(x,17+y,z,x,17+y,z<0?-42:40,PALE);
            }
            for(int s:SIDES) {
                put(s*5,17,z,'V');
                if(z>0) box(s*5,12,38,s*5,12,42,SILVER);
            }
        }
        // The optical axis must remain clear, even when the beam is off.
        box(0,17,-45,0,17,43,'-');
    }

    private void works() {
        for(int s:SIDES) {
            int x=16*s;
            for(int d:SIDES) {
                for(int t:new int[]{2,6,10}) box(x+d*t,0,-29,x+d*t,0,29,ARMOUR);
                box(x+d*6,4,-28,x+d*6,6,28,RED);
                box(x+d*6,7,-28,x+d*6,7,28,SILVER);
                box(x+d*4,5,-28,x+d*4,5,28,'G');
                box(x+d*10,16,-27,x+d*10,18,27,ARMOUR);
                box(x+d*10,17,-27,x+d*10,17,27,GOLD);
            }
            for(int n=0;n<8;n++) {
                int z=-25+n*7;
                box(x-10,1,z-1,x+10,1,z+1,ARMOUR);
                for(int y=2;y<=5;y++) {
                    box(x-7,y,z,x+7,y,z,y==4?SILVER:ARMOUR);
                    box(x,y,z-2,x,y,z+2,RED);
                }
                slab(x,6,z,3,2,ARMOUR); slab(x,7,z,3,2,SILVER);
                slab(x,8,z,2,1,RED); slab(x,9,z,1,1,GOLD);
                for(int d:SIDES) {
                    box(x+d*9,1,z-1,x+d*10,9,z+1,ARMOUR);
                    box(x+d*9,8,z-1,x+d*10,9,z+1,SILVER);
                    box(x+d*5,8,z-1,x+d*6,10,z+1,ARMOUR);
                    box(x+d*4,10,z-1,x+d*4,10,z+1,'G');
                    for(int i=-1;i<=1;i++) pipe(x+d*10,18,z+i,x+d*4,21,z+i,RED);
                    pipe(x+d*10,19,z,x+d*4,22,z,SILVER);
                    pipe(x+d*3,18,z,x+d*2,14,z,SILVER);
                    if(n%2==0 || n==7) {
                        int u=x+d*13;
                        slab(u,0,z,3,2,ARMOUR);
                        for(int i=-1;i<=1;i++) {
                            pipe(u,1,z+i,u,8,z+i,RED);
                            pipe(u,8,z+i,u+d*2,14,z+i,ARMOUR);
                            pipe(u+d*2,14,z+i,u-d*3,21,z+i,i==0?GOLD:ARMOUR);
                            pipe(u,14,z+i,x+d*6,15,z+i,ARMOUR);
                            pipe(u+d,8,z+i,u+d*3,14,z+i,RED);
                        }
                        slab(u-3*d,21,z,1,2,SILVER);
                        box(u+d,3,z,u+d,7,z,'8');
                        box(u-d,2,z-1,u-d,8,z+1,RED);
                        put(u,8,z,'B');
                    }
                }
                // Recessed exterior service strip. Nothing crosses the outward normal.
                int h=n%2==0?0:1;
                box(x+s*14,1,z-1,x+s*14,3,z+h,'4');
                box(x+s*15,1,z-1,x+s*15,3,z+h,'S');
                box(x+s*15,4,z-1,x+s*15,4,z+h,SILVER);
                box(x+s*10,1,z,x+s*13,1,z,ARMOUR);
                slab(x,19,z,4,2,ARMOUR); slab(x,20,z,4,1,RED); slab(x,21,z,3,1,RED);
                slab(x,22,z,3,1,ARMOUR); slab(x,23,z,2,1,SILVER);
                if(n%2==1) {
                    box(x-1,24,z-1,x+1,26,z+1,RED);
                    slab(x,27,z,1,1,SILVER); put(x,27,z,'G');
                    for(int d:SIDES) pipe(x+2*d,25,z,x+7*d,21,z,SILVER);
                }
                box(x-1,13,z-1,x+1,18,z+1,RED);
                slab(x,15,z,2,1,GOLD); slab(x,18,z,2,1,ARMOUR);
                put(x,12,z,'G'); put(x,13,z,'X'); put(x,14,z,'M'); put(x,16,z,'J');
                put(x,23,z,'n');
                if(n%2==1) {
                    put(x,17,z,'D'); put(x,8,z,'Z'); put(x,3,z,'Y'); put(x,7,z,'l');
                }
                for(int i=-2;i<=2;i++) put(x+i,20,z,'F');
            }
        }
        for(int z:new int[]{-24,0,23}) {
            box(-6,0,z,6,0,z,ARMOUR);
            for(int s:SIDES) {
                box(s*2,1,z,s*2,11,z,RED);
                pipe(s*2,11,z,s*6,17,z,ARMOUR);
            }
            box(-2,12,z,2,12,z,GOLD);
        }
    }

    private void matter() {
        for(int[] center:RETORTS) {
            int x=center[0],z=kind.frontZ-center[1];
            double a=atan2(x,z);
            for(int d:SIDES) pipe(d,1,-d,x+d,1,z-d,ARMOUR);
            pipe(0,2,0,x,2,z,TEAL);
            for(int y=0;y<=25;y++) {
                int r=y<2?8:y<4?7:y==4||y==7||y==8||y==20||y==21?6:
                    y<=9||y>=19&&y<=23?5:y==25?3:4;
                char c=y==4||y==12||y==18||y==21?SILVER:y==8||y==24?TEAL:
                    y>=13&&y<=17?y%2==1?'G':GLASS:y<2||y==5||y==9||y>=22?ARMOUR:TEAL;
                ring(x,y,z,r,y==1||y==7||y==9||y==20||y==22||y==25?2:1,c);
            }
            for(int i=0;i<4;i++) {
                double b=a+PI/4+i*PI/2;
                int u=x+near(6*sin(b)),v=z+near(6*cos(b));
                box(u,4,v,u,21,v,ARMOUR);
                for(int y:new int[]{5,8,10,11,12,17,18,19,20}) slab(u,y,v,1,1,y==8||y==20?SILVER:TEAL);
                pipe(u,21,v,x+near(2*sin(b)),26,z+near(2*cos(b)),ARMOUR);
                pipe(u,26,v,x,26,z,TEAL);
            }
            int endX=near(x*.3),endZ=near(z*.3);
            for(int y:new int[]{26,27,28,6}) {
                pipe(x,y,z,endX,y+(y==6?2:3),endZ,y==27?'G':y==6?TEAL:ARMOUR);
                if(y==26 || y==28) slab(x,y,z,1,1,SILVER);
            }
            for(double t:new double[]{.54,.78}) slab(near(x*t),near(28+3*(1-t)),near(z*t),1,1,TEAL);
            ring(x,24,z,4,2,TEAL);
            ring(x,10,z,4,2,TEAL);
            box(x,3,z,x,25,z,ARMOUR);
            box(x-5,8,z,x+5,8,z,TEAL);
            box(x-3,10,z+3,x-3,10,z+4,TEAL);
            put(x-3,10,z+4,'i');
            put(x,RETORT_HEATER_Y,z,'E');
            put(x,7,z,'V'); put(x,10,z,'Q'); put(x,25,z,'T');
            for(int d:SIDES) {
                put(x+d*4,8,z,'I'); put(x+d*4,12,z,'X'); put(x+d*4,18,z,'M');
            }
        }
        for(int y=0;y<40;y++) {
            if(y>14 && y<27) continue;
            int r=y<6?10:y<=14?13-y/2:y<29?6:y<32?8:39-y+1;
            ring(0,y,0,r,2,y==8||y==14||y==31?SILVER:y==11||y==34?'G':y%7<3?ARMOUR:TEAL);
        }
        for(int i=0;i<6;i++) {
            int x=0,z=0;
            for(int y=6;y<=36;y++) {
                double a=i*PI/3+(y-12)*.068,r=7.7+1.1*cos(y*.32);
                int u=near(r*sin(a)),v=near(r*cos(a));
                if(y!=6) pipe(x,y-1,z,u,y,v,ARMOUR);
                slab(u,y,v,1,1,y%10==0?SILVER:ARMOUR);
                put(u+near(sin(a)),y,v+near(cos(a)),i%2==0?'G':TEAL);
                x=u; z=v;
            }
        }
    }
}
