package com.erul.industry;

import java.util.Arrays;
import static java.lang.Math.*;

import com.erul.industry.MegaLayout.Kind;

/** Frozen 0.27.0 architecture. */
final class ArchiveMegaLayout {
    private static final int[] SIDES = {-1, 1};
    // The same centers drive both the projection and the thermal check. B increases downwards.
    static final int RETORT_HEATER_Y = 8;
    static final int[][] RETORTS = {{-24, 32}, {-12, 11}, {-12, 53}, {24, 32}, {12, 11}, {12, 53}};
    private final char[][][] blocks;
    private final Kind kind;

    private ArchiveMegaLayout(Kind kind) {
        this.kind = kind;
        blocks = new char[kind.oldHeight][kind.oldDepth][kind.oldWidth];
        for (char[][] floor : blocks) for (char[] row : floor) Arrays.fill(row, ' ');
    }

    static String[][] layers(Kind kind) {
        ArchiveMegaLayout layout = new ArchiveMegaLayout(kind);
        switch (kind) {
            case NIGHT: layout.night(); break;
            case STAR: layout.etch(); break;
            case SKY: layout.fusion(); break;
            case WORKS: layout.works(); break;
            case MATTER: layout.matter(); break;
            case MAGIC: layout.magic(); break;
        }
        layout.gallery();
        String[][] shape = new String[kind.oldHeight][kind.oldDepth];
        for (int y = 0; y < kind.oldHeight; y++) {
            for (int z = 0; z < kind.oldDepth; z++) shape[y][z] = new String(layout.blocks[y][z]);
        }
        return shape;
    }

    // A single array is the source for construction, validation, item counts and previews.
    // x is signed. The operating floor is y=0, the controller looks out through z=0.
    private void put(int x,int y,int z,char c) {
        blocks[kind.oldHeight-1-y][z][kind.oldWidth/2+x]=c;
    }

    private void box(int x,int y,int z,int u,int v,int w,char c) {
        int left=kind.oldWidth/2+min(x,u),right=kind.oldWidth/2+max(x,u)+1;
        for(int h=min(y,v);h<=max(y,v);h++)
            for(int k=min(z,w);k<=max(z,w);k++) Arrays.fill(blocks[kind.oldHeight-1-h][k],left,right,c);
    }

    // Bridge successive steps, so that diagonal pipes never meet only at their corners.
    private void link(int x,int y,int z,int u,int v,int w,char c) {
        int n=max(1,max(abs(x-u),max(abs(y-v),abs(z-w))));
        int a=x,b=y,d=z;
        for(int i=1;i<=n;i++) {
            double f=i/(double)n;
            int p=x+(int)round((u-x)*f),q=y+(int)round((v-y)*f),r=z+(int)round((w-z)*f);
            box(a,b,d,p,b,d,c);
            box(p,b,d,p,q,d,c);
            box(p,q,d,p,q,r,c);
            a=p;b=q;d=r;
        }
    }

    private void band(int x,int y,int z,int radius,int width,char c) {
        double outer=pow(radius+.5,2),inner=pow(max(0,radius-width+.5),2);
        for(int i=-radius;i<=radius;i++) for(int j=-radius;j<=radius;j++) {
            int r=i*i+j*j;
            if(r<=outer && r>=inner) put(x+i,y,z+j,c);
        }
    }

    // All service ports have a solid, identifiable backplane. Never use the facing of a hatch to
    // infer its building: the same socket can carry an ordinary GT hatch or a bound ME mirror.
    private void gallery() {
        boolean magic=kind==Kind.MAGIC;
        char beam=magic?'U':'1',trim=magic?'W':'2',wall=magic?'A':'0',glass=magic?'d':'g';
        char stripe=magic?'e':kind==Kind.NIGHT?'8':kind==Kind.STAR?'9':kind==Kind.SKY?'o':kind==Kind.WORKS?'x':'y';
        box(-10,0,0,10,0,3,beam);
        box(-9,1,1,9,3,1,magic?'u':'4');
        box(-9,1,0,9,3,0,'S');
        box(-10,4,0,10,4,3,trim);
        box(-9,5,1,9,6,1,glass);
        box(-10,7,0,10,7,3,wall);
        box(-9,7,0,9,7,0,stripe);
        box(-6,8,1,6,8,3,beam);
        for(int s:SIDES) {
            box(10*s,1,0,10*s,6,3,beam);
            box(9*s,4,0,9*s,7,0,wall);
            box(3*s,5,0,3*s,6,1,beam);
            box(8*s,1,2,8*s,3,3,trim);
            box(4*s,2,2,4*s,2,9,magic?'W':'1');
            if(!magic) {
                box(10*s,1,0,10*s,3,0,'n');
                put(4*s,2,3,'V');
            }
        }
        // An inset lintel over the central desk, and two walk-through doors beside it.
        box(-2,4,0,2,4,0,stripe);
        box(-1,4,0,1,4,0,magic?'e':'j');
        box(-1,0,0,1,0,0,trim);
        for(int s:SIDES) {
            box(11*s,0,0,13*s,0,3,magic?'A':'3');
            box(13*s,1,0,13*s,4,1,beam);
            box(11*s,5,0,13*s,5,1,trim);
            put(12*s,4,0,stripe);
            box(11*s,6,0,11*s,6,1,wall);
        }
        put(0,2,0,'~');
    }

    // Two refractory stacks opposite two finned cold boxes. Both circuits terminate at the
    // central hyperboloid. Its flared foot is open between the eight buttresses.
    private void night() {
        for(int s:SIDES) {
            int x=18*s;
            boolean hot=s<0;
            char duct=hot?'8':'7';
            for(int z:new int[]{16,44}) {
                int top=hot?21:17;
                band(x,0,z,11,12,'1');
                band(x,1,z,10,11,'3');
                for(int y=2;y<=top;y++) {
                    boolean collar=y==2 || y==8 || y==top-2 || y==top;
                    band(x,y,z,collar?9:8,collar?2:1,collar?(y==8?'1':'2'):hot?'6':'0');
                    if(!collar && (y==6||y==7||y==top-3))band(x,y,z,8,1,hot?'8':'g');
                }
                for(int y=4;y<=top-3;y+=4) band(x,y,z,4,1,hot?'o':'7');
                for(int d:SIDES) {
                    for(int j:SIDES) box(x+d*6,2,z+j*6,x+d*6,top,z+j*6,'1');
                    box(x+8*d,3,z,x+8*d,top-2,z,hot?'q':'2');
                    box(x+8*d,5,z,x+8*d,top-3,z,duct);
                    box(x+4*d,2,z,x+4*d,top,z,'1');
                    box(x,3,z+4*d,x,top,z+4*d,'2');
                    put(x+4*d,4,z,'H');
                    put(x,3,z+4*d,'X');
                    put(x+8*d,8,z,'I');
                }
                band(x,top,z,7,8,'2');
                if(hot) {
                    for(int i=-4;i<=4;i+=4) {
                        int face=z-(i==0?9:8);
                        box(x+i,4,face,x+i,18,face,'8');
                        for(int h:new int[]{5,13,18})put(x+i,h,face,'5');
                    }
                    for(int y=21;y<=28;y++) {
                        int r=7-(y-21)/2;
                        band(x,y,z,r,2,y==28?'8':y==21||y==26?'1':'6');
                    }
                    band(x,29,z,4,1,'2');
                } else {
                    for(int i=-5;i<=5;i+=2) {
                        int front=z-(abs(i)==5?7:9);
                        box(x+i,4,front,x+i,13,front+1,'j');
                        box(x+i,4,front,x+i,4,front,'7');
                    }
                    for(int i=-4;i<=4;i+=4) {
                        box(x+i-1,18,z-4,x+i+1,20,z+4,'2');
                        box(x+i,21,z-4,x+i,21,z+4,'7');
                    }
                }
                int y=hot?24:20;
                // Two risers per vessel. Shorter cold head and offset returns keep pipes apart.
                box(x-s*6,top-1,z,x-s*6,y,z+1,duct);
                box(x-s*6,y,z,3*s,y,z+1,duct);
                box(3*s,y,z,3*s,y,30,duct);
                for(int i:new int[]{6,11}) box(s*i,y,z,s*i,y,z+1,'5');
                put(x-s*6,top,z,'V');
                put(x-s*6,y,z,'M');
            }
            box(s*27,17,9,s*27,18,52,'1');
            for(int z:new int[]{9,30,52}) {
                box(27*s,0,z-1,28*s,18,z+1,'1');
                box(27*s,14,z-1,28*s,15,z+1,'2');
                link(30*s,0,z,27*s,7,z,'1');
            }
            box(4*s,2,9,4*s,2,30,duct);
            box(4*s,2,16,18*s,2,16,'2');
        }
        for(int y=0;y<=36;y++) {
            int r=(int)round(6+5*pow((y-22)/22.,2));
            boolean rim=y==35 || y==36;
            if(y==0||y>=7) band(0,y,30,rim?9:r,2,rim||y==7?'1':y==31||y==32?'6':y%7==0?'2':'0');
            else for(int a=0;a<8;a++) {
                int dx=(int)round((r-1)*cos(a*PI/4)),dz=(int)round((r-1)*sin(a*PI/4));
                box(dx-1,y,29+dz,dx+1,y,31+dz,'1');
            }
        }
        band(0,35,30,7,2,'7');
        for(int s:SIDES) {
            box(3*s,4,30,3*s,33,30,s<0?'8':'7');
            box(3*s,32,30,6*s,32,30,'5');
            box(6*s,32,30,6*s,35,30,'7');
            box(4*s,0,54,4*s,1,60,'1');
            box(4*s,2,44,4*s,2,60,'2');
            box(4*s,2,44,18*s,2,44,'3');
            box(4*s,3,57,4*s,5,59,'j');
            put(4*s,5,58,'l');put(4*s,5,59,'l');
        }
    }

    // The clean corridor is continuous inside the transverse octagons. Four pairs of clean
    // rooms have independent exterior service pads, connected through short air locks.
    private void etch() {
        box(-6,0,3,6,0,94,'1');
        box(-6,1,3,6,1,94,'3');
        for(int z=4;z<=94;z++) {
            box(-5,3,z,5,3,z,'2');
            box(-5,17,z,5,17,z,'2');
            box(-2,18,z,2,18,z,'g');
            put(0,19,z,'7');
            for(int s:SIDES) {
                box(s*5,4,z,s*5,16,z,'0');
                box(s*5,9,z,s*5,11,z,'g');
                box(s*6,12,z,s*6,13,z,'9');
                box(s*3,4,z,s*3,4,z,'k');
                put(6*s,2,z,'1');
                if(z%4==0) box(s*5,2,z,s*5,3,z,'1');
            }
        }
        for(int s:SIDES) for(int i=0;i<4;i++) {
            int x=14*s,z=14+21*i,end=z+(i==0||i==3?2:3);
            box(x-6,0,z-6,x+6,0,z+6,'1');
            box(x-5,1,z-6,x+5,1,z+6,'3');
            for(int dir:SIDES) {
                box(x+5*dir,2,z-6,x+5*dir,12,z+6,'0');
                box(x+5*dir,7,z-6,x+5*dir,9,z+6,'g');
                box(x-5,2,z+6*dir,x+5,12,z+6*dir,'0');
                box(x-4,7,z+6*dir,x+4,9,z+6*dir,'g');
                box(x-6,10,z+6*dir,x+6,10,z+6*dir,'9');
                box(19*s,2,z+6*dir,19*s,12,z+6*dir,'2');
                box(19*s,4,z+4*dir,19*s,7,z+4*dir,'n');
            }
            box(x-5,13,z-6,x+5,13,z+6,'2');
            for(int j=-4;j<=4;j+=4)box(x-3,14,z+j,x+3,14,z+j+1,'j');
            for(int step=0;step<3;step++)box(20*s,step,z-4+step,20*s,step,z-3+step,'3');
            box(20*s,3,z-1,20*s,3,end+1,'2');
            box(19*s,4,z,19*s,6,end,'4');
            box(20*s,4,z,20*s,6,end,'S');
            box(s*6,5,z-1,s*9,5,z+1,'2');
            box(s*6,6,z,s*9,6,z,'7');
        }
        for(int z:new int[]{5,21,37,53,69,85}) {
            for(int u=-12;u<=12;u++) for(int v=-12;v<=12;v++) {
                int r=max(max(abs(u),abs(v)),(int)round((abs(u)+abs(v))*.70710678));
                if(r>=10 && r<=11)box(u,14+v,z,u,14+v,z+2,'1');
                if(r==12) put(u,14+v,z+1,'2');
                if(r==10) put(u,14+v,z,'9');
            }
            for(int s:SIDES) {
                box(10*s,0,z,11*s,10,z+2,'1');
                box(10*s,1,z,11*s,2,z+2,'2');
                box(10*s,13,z,11*s,15,z,'z');
            }
        }
        for(int z:new int[]{4,94})for(int i=-7;i<=7;i++)for(int j=-7;j<=7;j++){
            double r=hypot(i,j);
            if(r<7.5)put(i,14+j,z,r>6.5?'2':r>5.5?'9':r>3.5?'1':r>1.5?'g':'z');
        }
        for(int i=0;i<8;i++) for(int s:SIDES) {
            int z=9+i*11;
            box(2*s,4,z,2*s,14,z,'1');
            box(s,14,z,5*s,14,z,'k');
            put(s,14,z,'L');
            put(s*2,14,z,'X');
            put(s*3,14,z,'M');
            put(s*4,14,z,'l');
            put(s*2,4,z,'J');put(s*2,5,z,'n');
            if(i<7) { put(s*4,3,z,'P');put(s*4,17,z,'F'); }
        }
    }
    // Four independent toroidal vacuum chambers and a stepped central combiner. The hollow
    // winding is visible through the spaces between the twelve armour shoes on each torus.
    private void fusion() {
        for(int sx:SIDES)for(int sz:SIDES) {
            int cx=21*sx,cz=42+21*sz;
            band(cx,0,cz,20,16,'1');
            band(cx,1,cz,19,14,'3');
            for(int y=2;y<=12;y++) {
                int r=y<4?17:18;
                char skin=y==2||y==12?'2':y==6||y==7||y==11?'o':'q';
                band(cx,y,cz,r,1,skin);
                band(cx,y,cz,8,1,y==6||y==7?'7':skin);
                if(y==2||y==12)band(cx,y,cz,r,r-7,y==2?'1':'o');
            }
            for(int i=-19;i<=19;i++)for(int j=-19;j<=19;j++) {
                double r=hypot(i,j),seg=abs(sin(6*atan2(j,i)));
                if(r<7.5||r>19.4||seg>.70) continue;
                int x=cx+i,z=cz+j;
                if(r<8.5||r>18.4)box(x,2,z,x,13,z,'1');
                else if(r<9.5 || r>17.4)box(x,3,z,x,13,z,'q');
                put(x,13,z,seg>.48?'2':'0');
                if(seg<.19)put(x,14,z,'2');
                if(r>12 && r<14 && seg<.5)put(x,14,z,'q');
            }
            for(int y=0;y<=15;y++) {
                band(cx,y,cz,y==0||y==12?5:4,2,y==5||y==13?'8':y<3?'1':'2');
                if(y==15)band(cx,y,cz,3,2,'7');
            }
            band(cx,16,cz,3,2,'o');
            for(int i=0;i<4;i++) {
                int a=i<2?SIDES[i]:0,b=i<2?0:SIDES[i-2];
                box(cx+a*3,9,cz+b*3,cx+a*17,9,cz+b*17,'2');
                box(cx+a*13,3,cz+b*13,cx+a*13,13,cz+b*13,'q');
                put(cx+a*7,9,cz+b*7,'X');
                put(cx+a*8,9,cz+b*8,'I');
                put(cx+a*12,9,cz+b*12,'V');
                put(cx+a*13,9,cz+b*13,'K');
                put(cx+a*13,10,cz+b*13,'R');
                put(cx+a*13,11,cz+b*13,'M');
                put(cx+a*4,12,cz+b*4,'l');
            }
            // Radial feeds below the copper windings leave the service port faces free.
            link(cx,4,cz,0,4,42,'2');
            link(cx,5,cz,0,5,42,'8');
            box(42*sx,0,cz,40*sx,1,cz,'1');
            box(cx,0,cz+19*sz,cx,1,cz+21*sz,'1');
        }
        for(int y=0;y<=30;y++){
            int r=y<4?9:y<27?7:y<29?6:4;
            boolean rib=y==9||y==17||y==25;
            band(0,y,42,rib?9:r,rib?3:2,y==30?'8':rib||y<3?'1':y%8==2?'2':y%8==5?'g':'0');
            if(y<27)band(0,y,42,3,2,'o');
            if(y==28)band(0,y,42,5,2,'2');
            if(y==25)band(0,y,42,6,4,'q');
        }
        for(int s:SIDES){
            for(int t:SIDES)box(5*s,4,42+t*5,5*s,27,42+t*5,'8');
            box(3*s,2,6,3*s,2,36,'2');
            box(4*s,2,9,4*s,2,36,'7');
            box(3*s,1,6,3*s,1,35,'1');
        }
    }

    // Two longitudinal assembly cells with separate clean ceilings. The gantry spans both
    // buildings and carries its trolley, suspended hook and spreader over the open centre aisle.
    private void works() {
        for(int s:SIDES){
            int x=17*s;
            for(int z=8;z<=64;z++){
                boolean bay=(z-8)%7==0;
                box(x-10,0,z,x+10,0,z,'1');
                for(int side:SIDES) {
                    int wall=x+10*side;
                    box(x+6*side,1,z,x+6*side,2,z,'1');
                    box(wall,1,z,wall,14,z,'0');
                    box(wall,5,z,wall,8,z,'g');
                    if(bay)box(wall,1,z,wall,15,z,'1');
                    put(wall+side,13,z,'2');
                    put(wall+side,14,z,'2');
                    put(x+2*side,4,z,'k');
                    box(x+7*side,3,z,x+7*side,9,z,bay?'2':'g');
                }
                box(x-7,2,z,x+7,2,z,'C');
                box(x-7,10,z,x+7,10,z,'C');
                box(x-2,3,z,x+2,3,z,'k');
                if((z-8)%3==1)for(int side:SIDES)put(x+side*3,10,z,'F');
                box(x-10,15,z,x+10,15,z,bay?'1':'0');
                for(int a=-8;a<=8;a+=4){
                    box(x+a-1,16,z,x+a+1,16,z,'2');
                    box(x+a-1,17,z,x+a+1,17,z,bay?'1':'g');
                }
                if(z==8||z==64) {
                    box(x-9,1,z,x+9,14,z,'0');
                    box(x-7,1,z,x+7,11,z,'1');
                    box(x-6,3,z,x+6,9,z,'g');
                    for(int a=-7;a<=7;a+=14)box(x+a,2,z,x+a,11,z,'x');
                    box(x-7,11,z,x+7,11,z,'x');
                    box(x-7,2,z,x+7,2,z,'C');
                    box(x-7,10,z,x+7,10,z,'C');
                    box(x-5,12,z,x+5,13,z,'j');
                }
            }
            box(31*s,18,8,31*s,19,64,'1');
            box(31*s,20,8,31*s,20,64,'k');
            for (int z:new int[]{13,27,41,55}){
                box(4*s,2,z,x,2,z,'2');
                box(4*s,2,9,4*s,2,55,'1');
                box(30*s,0,z-1,32*s,22,z+1,'1');
                box(30*s,4,z-1,32*s,5,z+1,'x');
                link(31*s,14,z,23*s,22,z,'x');
                box(36*s,0,z+2,28*s,0,z+6,'3');
                box(35*s,1,z+2,35*s,3,z+6,'4');
                box(36*s,1,z+2,36*s,3,z+6,'S');
                box(28*s,2,z+4,34*s,2,z+4,'k');
                box(x-1,8,z-1,x+1,10,z+1,'2');
                box(x-1,11,z-1,x+1,14,z+1,'q');
                put(x,11,z,'D');put(x,8,z,'Z');put(x,3,z,'Y');put(x,7,z,'l');
                for(int side:SIDES){
                    int arm=x+side*4;
                    box(arm,3,z,arm,7,z,'k');
                    box(arm,7,z,x+side*2,7,z,'n');
                    put(x+side*2,4,z,'J');
                    put(x+side*2,6,z,'X');
                    put(x+side*2,12,z,'M');
                }
                box(x-3,13,z,x+3,13,z,'n');
            }
        }
        for(int z:new int[]{13,27,41,55}) {
            box(-34,22,z-1,34,22,z+1,'1');
            box(-34,23,z-1,34,24,z-1,'x');
            box(-34,23,z+1,34,24,z+1,'x');
            box(-34,25,z-1,34,25,z+1,'k');
            for(int x=-32;x<=32;x+=4)box(x,23,z,x,24,z,'1');
            box(-4,22,z-2,4,26,z+2,'2');
            box(-3,27,z-1,3,28,z+1,'0');
            box(-3,24,z-2,3,25,z-2,'g');
            for(int s:SIDES)box(s*2,13,z,s*2,21,z,'1');
            box(-2,12,z-1,2,13,z,'x');
            box(0,10,z,0,12,z,'q');
            put(1,10,z,'q');put(1,11,z,'q');
        }
    }

    private void matter() {
        for(int y=0;y<=40;y++) {
            boolean brace=y==11||y==19||y==27||y==35;
            int r=y<3?9:y<36?7:y<38?6:4;
            band(0,y,32,brace?9:r,brace||y==37||y==2?3:2,brace||y<2?'1':y==40||y%8==6?'y':y%8==4?'2':'0');
            if(y<38)band(0,y,32,3,2,'2');
        }
        for(int i=0;i<6;i++) {
            int x=RETORTS[i][0],z=RETORTS[i][1];
            for(int y=0;y<=26;y++){
                int r=y<=2?8:y<22?7:new int[]{7,6,5,3,2}[y-22];
                boolean ring=y==7||y==15||y==21;
                band(x,y,z,ring?8:r,y<=1?r+1:y==24?3:ring||y>=22?2:1,ring||y<=2?'1':y==23||y==24||y%8==0?'2':'0');
                if(y>=4 && y<=19 && !ring)for(int dir:SIDES) {
                    box(x+2*dir,y,z-7,x+3*dir,y,z-7,'g');
                    put(x+dir*4,y,z-6,'2');
                }
            }
            for(int dir:SIDES){
                box(x+5*dir,0,z-5,x+5*dir,21,z-5,'1');
                box(x+5*dir,0,z+5,x+5*dir,21,z+5,'1');
                int a=x+2*dir,h=dir<0?28:32;
                char c=dir<0?'2':'y';
                box(a,23,z,a,h,z,c);
                link(a,h,z,2*dir,h,32,c);
                put(a,26,z,'5');put(a,h,z,'5');
                box(x,12,z,x+dir*7,12,z,'2');
                put(x+dir*4,12,z,'X');put(x+dir*3,12,z,'M');
            }
            for(int y=0;y<=21;y++)put(x,y,z,'y');
            put(x,RETORT_HEATER_Y,z,'E');
            put(x-3,10,z-7,'i');
            put(x,7,z,'V');
            put(x,9,z+7,'I');put(x,14,z-7,'I');
            put(x,12,z,'Q');put(x,21,z,'T');
            for(int y=5;y<20;y+=2)put(x+6,y,z+4,'5');
        }
        // Ring mains pass beside the front glass test sockets, not through them.
        int[] order={0,1,4,3,5,2,0};
        for(int k=1;k<order.length;k++) {
            int[] a=RETORTS[order[k-1]],b=RETORTS[order[k]];
            link(a[0],3,a[1],b[0],3,b[1],'2');
            link(a[0],5,a[1],b[0],5,b[1],'y');
        }
        // Shared return header and a rear service walk between the two rearmost vessels.
        box(-14,0,62,14,0,64,'3');
        box(-12,4,63,12,4,63,'y');
        for(int s:SIDES) {
            box(4*s,2,9,4*s,2,31,'y');
            box(12*s,4,60,12*s,4,63,'y');
            box(12*s,0,61,12*s,0,63,'3');
            box(s*12,1,63,s*12,3,63,'1');
            box(s*4,1,63,s*4,3,63,'1');
            put(12*s,4,63,'5');
            put(4*s,4,63,'5');
        }
    }

    // Rotate each sanctuary around the courtyard; the stairs climb from four different streets.
    private void sacred(int dir,int x,int y,int z,char c) {
        for(int i=0;i<dir;i++){int old=x;x=z;z=-old;}
        put(x,y,z+38,c);
    }

    private void magic() {
        for(int r:new int[]{15,22,31,38}) {
            band(0,0,38,r,2,'U');
            band(0,1,38,r,1,'W');
        }
        for(int y=0;y<=6;y++) band(0,y,38,11-y,12-y,y==1||y==5?'W':'U');
        for(int i=0;i<4;i++) {
            for(int x=-11;x<=11;x++)for(int z=17;z<=31;z++){
                for(int y=0;y<=6;y++)if(y==0||y==6||abs(x)==11||z==17||z==31)
                    sacred(i,x,y,z,y==6?'A':y==4?'W':'U');
            }
            for(int z=5;z<=18;z++)for(int x=-4;x<=4;x++)sacred(i,x,6,z,abs(x)==4?'W':'A');
            for(int z=30;z<=37;z++)for(int x=-5;x<=5;x++)for(int y=0;y<=37-z;y++)
                sacred(i,x,y,z,y==37-z?'A':'U');
            for(int x=-2;x<=2;x++)for(int z=22;z<=26;z++)sacred(i,x,7,z,'r');
            sacred(i,0,6,24,'w');
            sacred(i,0,6,16,'M');sacred(i,0,6,15,'V');
            for(int z:new int[]{19,29})for(int s:SIDES) {
                // Splayed jambs narrow into pointed arches with two colours of leaded glass.
                for(int y=7;y<=29;y++) {
                    int a=8-(int)round(8*pow(max(0,y-18)/11.,2));
                    for(int dx=0;dx<3;dx++)for(int dz=-1;dz<=1;dz++)
                        sacred(i,s*(a+dx),y,z+dz,dx==2?'W':'A');
                    if(y<=18) {
                        sacred(i,s*11,y,z,'U');
                        for(int dx=4;dx<=7;dx++)sacred(i,s*dx,y,z,y==18?'W':dx==5||dx==6?'d':'G');
                    }
                }
                for(int y=19;y<=35;y++){
                    int r=(35-y)/6;
                    for(int u=-r;u<=r;u++)for(int v=-r;v<=r;v++)if(abs(u)+abs(v)<=r+1)
                        sacred(i,10*s+u,y,z+v,y%5==0?'W':'U');
                }
                sacred(i,10*s,36,z,'e');
                sacred(i,9*s,12,z,'X');sacred(i,9*s,11,z,'B');sacred(i,9*s,13,z,'B');
                sacred(i,9*s,12,z+1,'w');sacred(i,9*s,18,z,'h');
            }
        }
        for(int s:SIDES) {
            box(s*5,0,38,s*5,6,38,'U');
            box(s*3,4,37,s*3,4,39,'n');
            for(int t:SIDES)link(9*s,1,38+9*t,26*s,1,38+26*t,'A');
        }
        // An intentionally suspended armillary, with a spell focus on the common axis.
        for(int a=0;a<3;a++){
            int ox=0,oy=0,oz=0;
            for(int j=0;j<=144;j++) {
                double t=j*PI/72;
                int x=(int)round((a==2?15:13)*cos(t));
                int y=29+(int)round(a==2?4*cos(t):13*sin(t));
                int z=38+(int)round((a==0?-8:a==1?8:15)*sin(t));
                if(j>0)link(ox,oy,oz,x,y,z,a==2?'A':'W');
                ox=x;oy=y;oz=z;
            }
        }
        for(int y=-12;y<=12;y++){
            int r=(int)round(5*(1-abs(y)/12.));
            band(0,29+y,38,r,r+1,y==0?'W':y>0?'d':'G');
            put(0,29+y,38,'e');
            put(r,29+y,38,'W');
        }
        for(int y=41;y<=44;y++)put(0,y,38,y==44?'e':'W');
    }
}
