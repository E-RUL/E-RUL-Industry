package com.erul.industry;

import java.util.Arrays;
import static java.lang.Math.*;

/** Coordinates run from the controller to the rear. Y starts at the bottom of each blueprint. */
final class PlantLayout {
    static final int MIN_COMBS = 3, MAX_COMBS = 12;

    enum Kind {
        DISH(31899, "void_collector", "Void Particle Radio Telescope", 53, 61, 49, 'P', SubspaceBlocks.Front.DISH),
        REACTOR(31900, "void_reactor", "Hyperdimensional Void Reactor", 81, 81, 81, 'Q', SubspaceBlocks.Front.REACTOR),
        SIPHON(31901, "yazi_siphon", "Anomalous Particle Siphon Array", 33, 29, 25, 'S', SubspaceBlocks.Front.SIPHON),
        ACCELERATOR(31902, "mobius_accelerator", "Mobius Accelerator", 225, 41, 113, 'H', SubspaceBlocks.Front.MOBIUS);

        final int id, width, height, depth;
        final String key, title;
        final char service;
        final SubspaceBlocks.Front front;

        Kind(int id, String key, String title, int width, int height, int depth, char service, SubspaceBlocks.Front front) {
            this.front = front;
            this.id = id;
            this.key = key;
            this.title = title;
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.service = service;
        }

        int depth(int groups) { return this == SIPHON ? 1 + groups * 8 : depth; }
        int controlX() { return this == DISH ? -18 : this == REACTOR ? 11 : this == SIPHON ? -11 : 0; }
        int controlY() { return this == ACCELERATOR ? 11 : 2; }
        int controlZ() { return this == ACCELERATOR ? 36 : this == DISH ? 20 : 0; }
        int slice() { return this == SIPHON ? 8 : 16; }
        String piece(int z) { return key + "_" + z; }
    }

    private final Kind kind;
    private final char[][][] blocks;

    private PlantLayout(Kind kind, int groups) {
        this.kind = kind;
        blocks = new char[kind.height][kind.depth(groups)][kind.width];
        for (char[][] floor : blocks) for (char[] row : floor) Arrays.fill(row, ' ');
    }

    private void put(int x, int y, int z, char part) {
        blocks[kind.height - 1 - y][z][x + kind.width / 2] = part;
    }

    static String[][] rows(Kind kind, int groups) {
        PlantLayout layout = new PlantLayout(kind, groups);
        switch (kind) {
            case DISH: layout.dish(); break;
            case REACTOR: layout.reactor(); break;
            case SIPHON: layout.siphon(groups); break;
            case ACCELERATOR: layout.accelerator(); break;
        }
        layout.put(kind.controlX(), kind.controlY(), kind.controlZ(), '~');
        String[][] rows = new String[kind.height][kind.depth(groups)];
        for (int y = 0; y < rows.length; y++) for (int z = 0; z < rows[y].length; z++)
            rows[y][z] = new String(layout.blocks[y][z]);
        return rows;
    }

    private void box(int x, int y, int z, int right, int top, int back, char part) {
        for (int i=x; i<=right; i++) for (int j=y; j<=top; j++) for (int k=z; k<=back; k++) put(i,j,k,part);
    }

    // Fill each axial step so a diagonal truss can be assembled face by face.
    private void beam(int x, int y, int z, int a, int b, int c, char part) {
        int n = max(1, max(abs(a-x), max(abs(b-y), abs(c-z))));
        int u=x, v=y, w=z;
        for (int i=0; i<=n; i++) {
            u = x + (a-x)*i/n; put(u,v,w,part);
            v = y + (b-y)*i/n; put(u,v,w,part);
            w = z + (c-z)*i/n; put(u,v,w,part);
        }
    }

    private static final int[] SIGNS = {-1,1};
    static int bowl(int r2) { return 39 - (int)round(r2/36.0); }
    private void dish() {
        // Four broken annuli, with exposed radial pickup strips and a recessed rim.
        for (int x=-24;x<=24;x++) for (int y=-24;y<=24;y++) {
            int square=x*x+y*y;
            if (square>576) continue;
            double r=sqrt(square), angle=atan2(y,x);
            int ring=(int)(r/6), z=bowl(square);
            double sector=abs(sin(angle*8+ring*.19));
            boolean spine=abs(x)==abs(y) || min(abs(x),abs(y))==0;
            if (!spine && r>4 && (sector<.14 || r%6<.66 && r<24)) continue;
            char face=r<4?'V':spine?'T':sector<.39?'j':r%6>4.8?'s':r%6<2?'a':'G';
            put(x,36+y,z,face);
            put(x,36+y,z+1,r<5?'j':spine?'U':'a');
            if (spine || r>22) put(x,36+y,z+2,r>22?'T':'F');
        }
        for (int sx:SIGNS) for (int sy:SIGNS) {
            for (int n=0;n<23;n++) {
                int x=(int)round(1+16*pow(n/22.,.78));
                int y=(int)round(1+16*pow(n/22.,1.18));
                put(sx*x,36+sy*y,2+n,n%6==4?'n':'T');
                put(sx*(x+1),36+sy*y,2+n,n%6==4?'s':'a');
                put(sx*x,36+sy*(y+1),2+n,'j');
            }
            box(15*sx-1,36+16*sy-1,23,15*sx+1,36+16*sy+1,25,'P');
        }
        for (int x=-6;x<=6;x++) for (int y=-6;y<=6;y++) {
            int d=abs(x)+abs(y);
            if (d<=3) box(x,36+y,d,x,36+y,6-d,d==0?'L':d==1?'p':'G');
            if (d<=6) box(x,36+y,43+d/3,x,36+y,48-d/2,d<=2?'P':d==5?'s':'a');
        }
        for (int sign:SIGNS) for (int dy=-7;dy<=7;dy++) {
            int inset=abs(dy)/3;
            int z=23+inset;
            put(sign*(26-inset),36+dy,z,'T');
            put(sign*(25-inset),36+dy,z+1,dy==0?'R':'a');
            put(sign*(25-inset),36+dy,z+2,abs(dy)==3?'B':'j');
            if (abs(dy)<3) put(sign*26,36+dy,z+1,'P');
        }
        // The low service vane follows the dish's left edge. All ports face clear space.
        for (int i=0;i<=26;i++) {
            int x=-18+(int)round(14*pow(i/26.,2));
            int y=2+(int)round(9*pow(i/26.,1.5));
            if (i==9 || i==10 || i==20) continue;
            int width=1+(int)round(5*pow(1-i/26.,1.4));
            for (int dx=-width;dx<=width;dx++) {
                int h=y+abs(dx)/3;
                put(x+dx,h,20+i,abs(dx)==width?'T':dx==0?'U':'a');
                put(x+dx,h+1,20+i,dx==0?(i%6==4?'D':'j'):'a');
                if (abs(dx)<width) put(x+dx,h-1,20+i,'F');
            }
        }
        box(-24,0,20,-12,4,20,'P');
        for (int dx=-7;dx<=7;dx++) {
            put(-18+dx,5+abs(dx)/4,20,'T');
            if (abs(dx)>4) box(-18+dx,6,20,-18+dx,abs(dx)+2,20,'a');
            if (abs(dx)<=4) put(-18+dx,6,20,dx==0?'R':'n');
        }
    }

    private void axis(int axis,int u,int v,int w,char material) {
        if (axis==0) put(w,40+u,40+v,material);
        if (axis==1) put(v,40+w,40+u,material);
        if (axis==2) put(u,40+v,40+w,material);
    }

    private void reactor() {
        for (int plane=0;plane<3;plane++) for(int sign:SIGNS) {
            // A crescent in the plane of each emitter. Thinner ends turn in towards the star.
            for (int u=-22;u<=22;u++) {
                double span=u/22.;
                int back=32-(int)round(11*span*span);
                int sweep=(int)round(8*span*span+sign*span*3);
                int width=1+(int)round(5*(1-span*span));
                for (int v=-width;v<=width;v++) {
                    int edge=width-abs(v);
                    if (abs(u)%8==5 && edge<3) continue;
                    int t=back+min(edge,2);
                    axis(plane,u,sweep+v,sign*t,edge==0?'T':v==0?'j':'a');
                    axis(plane,u,sweep+v,sign*(t-1),edge==0?'a':edge==1?'s':abs(u)%9==4?'n':'F');
                    if (edge>=2) axis(plane,u,sweep+v,sign*(t-2),v==0?'U':abs(v)==2?'j':'a');
                    if (edge>=2 && abs(u)>9 && abs(u)%6==0) {
                        axis(plane,u,sweep+v,sign*(t-2),'j');
                        axis(plane,u,sweep+v,sign*(t-3),'p');
                    }
                }
            }
            // Nested annular throats, a clear gap, then an independent outer anchor.
            for (int u=-9;u<=9;u++) for(int v=-9;v<=9;v++) {
                double r=hypot(u,v);
                if (r>8.6) continue;
                for (int d=15;d<=30;d++) {
                    int ridge=(d-15)%5;
                    double radius=3+(d-15)/5+ridge*.59;
                    if (r>radius || r<radius-1.6) continue;
                    char part=ridge==0?'T':ridge==1?'k':ridge==4?'j':'a';
                    axis(plane,u,v,d*sign,part);
                }
                if (r<2.5) {
                    axis(plane,u,v,15*sign,'j');
                    axis(plane,u,v,14*sign,r<1?'L':'p');
                }
                if (r<=7 && r>=5.4) axis(plane,u,v,37*sign,'a');
                if (abs(u)+abs(v)<=4) {
                    axis(plane,u,v,38*sign,r<2?'D':'a');
                    axis(plane,u,v,39*sign,r<2?'n':'T');
                    if (r<=2.5) axis(plane,u,v,40*sign,'Q');
                }
            }
        }
        // Offset arcs orbit outside the six wings. Leave the diagonals open for flight.
        for (int x=-38;x<=38;x++) for (int z=-38;z<=38;z++) {
            double a=atan2(z,x),r=hypot(x,z), taper=abs(sin(4*a));
            if (taper<.42 || abs(r-36)>2*taper) continue;
            int y=40+(int)round(8*sin(2*a));
            put(x,y,40+z,r>37?'T':r<35?'j':'a');
            if (abs(r-36)<.9) put(x,y+1,40+z,taper>.95?'s':'F');
        }
        // Front service lip curls under the lower pole. Preserve the old controller and side sockets.
        for (int z=1;z<=35;z++) {
            if (z==10 || z==11 || z==22 || z==23) continue;
            int x=(int)round(11*cos(z*.041)), y=3+(int)round(6*sin(z*.10));
            int span=12-(z/12)*3;
            for (int u=-span;u<=span;u++) {
                int edge=span-abs(u);
                int h=y+(int)round(8*pow((double)u/span,2));
                put(x+u,h,z,edge==0?'T':u==0?'n':edge==2?'j':'a');
                if (edge>0) put(x+u,h-1,z,abs(u)==1?'j':edge==1?'T':'F');
                if (edge>=2 && z%12==4) put(x+u,h+1,z,abs(u)==3?'R':'B');
            }
        }
        box(4,1,0,18,4,0,'Q');
        box(4,1,1,4,3,7,'Q');
        box(18,1,1,18,3,7,'Q');
        for (int u=-9;u<=9;u++) {
            put(11+u,5+abs(u)/4,0,'T');
            if (abs(u)>7) box(11+u,2,0,11+u,5,0,'a');
        }
    }

    static int combRise(int x) { return (int)round(4*pow(abs(x)/16.,2)); }
    private void siphon(int groups) {
        for (int n=0;n<groups;n++) {
            int z=5+n*8;
            for (int x=-16;x<=16;x++) {
                int u=abs(x), rise=combRise(x);
                for (int side:SIGNS) {
                    int lip=14+side*(13-rise);
                    int depth=z+(side>0?1:-1);
                    put(x,lip,z,u%6==0?'n':'U');
                    put(x,lip+side,z,'a');
                    put(x,lip,depth,u%3==0?'s':'T');
                    if (u>13) continue;
                    int length=3+(13-u)/2+u%3;
                    for(int j=1;j<=length;j++) {
                        char panel=u%6==0?'V':u%3==0?'j':j==length?'a':'G';
                        put(x,lip-side*j,z,panel);
                        if (u%6==0) put(x,lip-side*j,depth,j==length?'p':j%2==0?'s':'G');
                    }
                }
                if (u<=12 && u%6==0) {
                    put(x,14,z,'L');
                    put(x,14,z+1,'j');
                }
            }
            // Marker at y=1 is also used when detecting optional extensions.
            box(-2,1,z-3,2,1,z+3,'a');
            box(0,1,z-3,0,1,z+3,'U');
            box(-2,0,z-1,2,0,z+1,'S');
            box(-2,26,z+3,2,27,z+3,'S');
        }
        for (int sign:SIGNS) {
            box(sign*11-4,1,0,sign*11+4,3,0,'S');
            box(sign*11-3,4,0,sign*11+3,4,0,'T');
            beam(sign*11,5,0,sign*4,2,4,'a');
            beam(sign*11,6,0,sign*4,3,4,'j');
        }
    }

    // One continuous circuit. Opposite slopes cross at the same X/Z but twelve blocks apart.
    static double[] track(double phase) {
        phase -= floor(phase);
        int sign = phase<.5 ? 1 : -1;
        double f = (phase*2)%1, a0=asin(20.0/54), angle=a0+min(1,f/.88)*(2*PI-2*a0);
        double x=55-54*cos(angle), z=54*sin(angle);
        double y=20;
        if (f>.88) {
            double t=(f-.88)/.12;
            x*=1-2*t;
            z=-20+40*t;
            y+=sign*6*pow(sin(PI*t),2);
        }
        return new double[]{sign*x,y,56+z};
    }

    private void accelerator() {
        int lastX=-999, lastZ=-999, lastY=-999;
        for(int i=0;i<=4096;i++) {
            double[] p=track(i/4096.0);
            int x=(int)round(p[0]), y=(int)round(p[1]), z=(int)round(p[2]);
            if (x==lastX && z==lastZ && y==lastY) continue;
            lastX=x; lastZ=z; lastY=y;
            boolean alongX=abs(z-56)>abs(abs(x)-55);
            int sector=(int)round(atan2(z-56,abs(x)-55)*36/PI);
            for (int a=-3;a<=3;a++) for (int b=-3;b<=3;b++) {
                int u=x+(alongX?0:a), w=z+(alongX?a:0);
                if (w<0 || w>=113) continue;
                int edge=max(abs(a),abs(b));
                if (edge==3 && (min(abs(a),abs(b))>=2 || sector%5==0)) continue;
                if (edge==2 && abs(a)==2 && abs(b)==2) continue;
                char layer;
                if (edge==3) layer=sector%6==0?'h':b==0?'T':a==0?'j':'a';
                else if (edge==2) layer=sector%4==0?'s':b==0?'G':'a';
                else layer=edge==1?'G':'X';
                put(u,y+b,w,layer);
            }
        }
        // Four floating octagonal lenses and service ports on the outside of each lobe.
        for (int sign:SIGNS) {
            box(sign*112,19,52,sign*112,21,60,'H');
            for(int side:SIGNS) {
                for(int u=-9;u<=9;u++) for(int v=-9;v<=9;v++) {
                    double r=hypot(u,v);
                    if (r<5 || r>9 || abs(v)<2) continue;
                    int x=sign*(93+u),z=56+side*(38-u);
                    for (int t=-2;t<=2;t++) put(x,20+v,z+t,abs(t)==2?'T':r<6?'s':t==0?'j':'a');
                }
                box(sign*55-4,18,56+side*56,sign*55+4,21,56+side*56,'H');
            }
        }
        // Split toroids surround the collision point, with polar tips at y=0 and y=40.
        for (int x=-20;x<=20;x++) for(int z=-20;z<=20;z++) {
            int d=abs(x)+abs(z);
            double r=hypot(x,z);
            for(int sign:SIGNS) {
                if (r<18 && r>=13 && abs(x)>3 && abs(z)>3) {
                    int y=20+sign*(11+(int)round(3*sin(atan2(z,x)*2)));
                    put(x,y,56+z,r<14?'j':r>=17?'T':'a');
                    if (r>14 && r<16) put(x,y+sign,56+z,'s');
                }
                if (d<=7) {
                    int y=20+sign*(20-d);
                    put(x,y,56+z,d<2?'L':d%3==0?'n':'a');
                    if (d==3) put(x,y-sign,56+z,'p');
                }
            }
            if (abs(r-19)<1.3 && abs(x)>9) {
                for(int y=11;y<=29;y++) {
                    if (abs(y-20)<5 && abs(x)<15) continue;
                    put(x,y,56+z,abs(y-20)%5==0?'T':abs(z)<2?'n':'a');
                }
            }
        }
        for(int side:SIGNS) {
            box(-10,10,56+20*side,10,12,56+20*side,'H');
            box(-10,13,56+20*side,10,13,56+20*side,'T');
            for(int i=-9;i<=9;i++) put(i,9,56+20*side,abs(i)%5==0?'n':'a');
        }
        for(int i=0;i<=4096;i++) {
            double[] p=track(i/4096.0);
            int x=(int)round(p[0]),y=(int)round(p[1]),z=(int)round(p[2]);
            put(x,y,z,'X');
            if (i%128==0) put(x,y+1,z,'O');
        }
        box(-4,20,56,4,20,56,'G');
        put(0,20,56,'L');
    }
}
