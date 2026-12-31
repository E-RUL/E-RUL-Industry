import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.File;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/**
 * Offline construction of the four geometric seals. Run from the project root:
 * java -Djava.awt.headless=true tools/ArcaneArt.java
 * Separate the two rotating bands at r=298. All colours are premultiplied
 * emission, alpha is optical coverage. No runtime drawing or source images.
 */
public final class ArcaneArt {
    // Work in compass units, rasterise paths at their final native resolution.
    static final int MAIN=4096, TRANSIT=2048;
    static final double T=2*PI;
    static final String[] names={"blood","thaum","botany","witch","transit"};
    static final int[][] colors={
        {0xff2440,0xff8660,0xffdf86,0xb50930},
        {0x4084ff,0x56edff,0xffc456,0x7845e9},
        {0x09e88e,0x80ffac,0xffdc53,0x00a076},
        {0xb452ff,0xf0c9ff,0xffdd9a,0x7532d2},
        {0xffca5f,0xffedb5,0xffeca2,0xff9053}
    };
    static Graphics2D g;
    static int main,ice,gold,shade;
    static void ink(int c,double w){
        g.setColor(new Color(c));
        g.setStroke(new BasicStroke((float)(w>=1?w*1.24:w),BasicStroke.CAP_ROUND,BasicStroke.JOIN_MITER));
    }
    static void path(double... v){
        Path2D.Double p=new Path2D.Double();
        p.moveTo(v[0],v[1]);
        for(int k=2;k<v.length;k+=2)p.lineTo(v[k],v[k+1]);
        g.draw(p);
    }
    static Shape disc(double x,double y,double r){return new Ellipse2D.Double(x-r,y-r,r*2,r*2);}
    static void ring(double r){g.draw(disc(0,0,r));}
    static void arc(double r,double a,double b){
        g.draw(new Arc2D.Double(-r,-r,2*r,2*r,-toDegrees(a),-toDegrees(b-a),Arc2D.OPEN));
    }
    static void cut(double r){
        g.setComposite(AlphaComposite.Clear);g.fill(disc(0,0,r));
        g.setComposite(AlphaComposite.SrcOver);
    }
    static void poly(int n,double r,double a,int step){
        for(int i=0;i<n;i++){
            double u=a+i*T/n, v=u+step*T/n;
            path(cos(u)*r,sin(u)*r,cos(v)*r,sin(v)*r);
        }
    }
    static void repeat(int n,double a,Runnable f){
        AffineTransform save=g.getTransform();
        for(int i=0;i<n;i++){
            g.setTransform(save);g.rotate(a+T*i/n);f.run();
        }
        g.setTransform(save);
    }
    static void lozenge(double x,double a,double b){path(x-a,0,x,-b,x+a,0,x,b,x-a,0);}
    static void gem(double x,double r){
        ink(main,2.5);lozenge(x,r*1.32,r);
        ink(gold,1.5);lozenge(x,r*.82,r*.57);
        ink(ice,1);g.fill(disc(x,0,r*.25));
    }
    static void rim(int n){
        ink(shade,4);ring(310);ring(350);
        ink(main,2.6);ring(305);ring(357);
        ink(ice,1.1);ring(316);ring(363);
        repeat(12*n,0,()->{
            ink(main,1.4);path(342,0,349,0);
            ink(ice,1);path(309,0,313,0);
        });
        repeat(n,0,()->{
            double h=PI/n;
            ink(gold,2.4);arc(352,.053,2*h-.053);
            ink(main,1.6);arc(367,.105,2*h-.105);
            ink(shade,1.4);arc(331,.074,2*h-.074);
            g.translate(334,0);cut(18);
            ink(ice,1.8);ring(15.5);ink(main,2.7);ring(11);
            ink(gold,1.8);poly(4,18,0,1);g.fill(disc(0,0,3));
            g.translate(-334,0);
            for(int s:new int[]{-1,1}){
                ink(main,1.8);path(307,0,330,s*28,356,0);
                ink(ice,1.25);path(313,0,330,s*20,350,0);
                ink(gold,1.9);path(351,s*5,366,s*5,376,0);
            }
            g.rotate(h);gem(332,9); ink(ice,1.7);path(344,0,356,0);
            // Inscribed intersections of chord, fork and point, not a font.
            for(int s:new int[]{-1,1})for(int j=1;j<=3;j++){
                g.rotate(s*h*j*.159);
                ink(j==2?gold:ice,1.5);
                path(323,-3,328,2,339,-2);
                if(j==1)path(324,3,337,3,333,-3);
                if(j==2)path(327,-4,334,4,338,3);
                if(j==3)g.draw(disc(337,2,2.4));
                g.rotate(-s*h*j*.159);
            }
        });
    }
    static void blood(){
        // Two crossing frames and four stepped channels, with square seals.
        ink(shade,3);ring(282);ring(196);ring(117);
        ink(main,3.2);poly(4,281,0,1);poly(4,281,PI/4,1);
        ink(ice,1.2);poly(4,271,0,1);poly(4,263,PI/4,1);
        ink(main,2);ring(191);ring(163);poly(8,150,PI/8,1);
        ink(gold,1.6);poly(4,174,PI/4,1);poly(4,108,0,1);
        repeat(4,0,()->{
            ink(gold,1.5);arc(276,.085,.308);arc(276,-.308,-.085);
            for(int s:new int[]{-1,1}){
                ink(shade,4);path(93,0,93,s*49,123,s*49,123,s*83,177,s*83,177,s*31,203,s*31);
                ink(main,3);path(86,s*9,86,s*59,114,s*59,114,s*91,184,s*91,184,s*40,211,s*40,211,s*20,254,s*20);
                ink(ice,1.5);path(78,s*15,78,s*66,108,s*66,108,s*97,192,s*97);
                ink(gold,1.8);path(79,s*27,68,s*27,68,s*12,58,s*12);
                ink(ice,2);path(135,s*8,135,s*22,154,s*22,154,s*46,170,s*46,170,s*36);
                ink(main,2.2);path(57,s*18,57,s*50,45,s*50);
            }
            ink(main,5);path(75,0,230,0);
            ink(ice,1.4);path(91,0,230,0);
            gem(126,12);
            g.translate(220,0);cut(37);ink(main,3.6);poly(4,44,0,1);poly(4,39,PI/4,1);
            ink(ice,1.4);poly(4,32,PI/4,1);ring(18);
            ink(gold,2);poly(4,12,0,1);g.fill(disc(0,0,3));
        });
        repeat(4,PI/4,()->{gem(246,14);ink(gold,1.5);path(265,0,285,0);});
        ink(main,2);poly(4,73,PI/4,1);ring(46);
        ink(gold,1.2);ring(40);
    }
    static void thaum(){
        // Each pair of opposite chords skirts the open hexagonal pupil.
        ink(shade,2);ring(264);poly(6,275,0,1);poly(6,198,PI/6,2);
        ink(main,3.1);poly(6,232,0,2);poly(6,275,PI/6,2);
        ink(ice,1.3);poly(6,219,0,2);poly(6,261,PI/6,2);ring(158);
        ink(gold,1.6);poly(6,232,0,1);poly(6,102,0,1);
        ink(main,2.7);poly(6,83,PI/6,1);ring(62);
        ink(ice,1.1);ring(56);
        repeat(6,PI/6,()->{
            ink(ice,1.7);path(69,0,144,0,183,-20,217,0,183,20,144,0);
            ink(main,2);path(205,0,282,0);gem(193,11);gem(262,9);
            for(int i=0;i<3;i++){g.translate(0,i==0?0:i==1?-27:54);ink(gold,1.6);g.draw(disc(i==0?159:232,0,3));}
        });
        int[] node={0xffdc66,0xff6043,0x549fff,0x68e370,0xb46edd,0xffefbe};
        for(int i=0;i<6;i++){
            int c=node[i];g.translate(224,0);cut(49);
            ink(c,3);ring(46);ink(gold,1.4);ring(40);
            ink(c,2.2);poly(6,33,0,1);poly(6,28,PI/6,2);
            ink(ice,1.6);ring(12);ink(c,1);g.fill(disc(0,0,7));
            repeat(6,0,()->{ink(c,2.2);path(38,0,52,0);});
            g.translate(-224,0);ink(c,3);arc(283,-.23,.23);g.rotate(T/6);
        }
    }
    static void botany(){
        ink(shade,1.7);ring(267);poly(8,260,0,3);ring(150);
        repeat(8,0,()->{
            ink(main,2.8);g.draw(disc(176,0,107));
            ink(ice,1.2);g.draw(disc(176,0,101));
            ink(gold,1.7);g.draw(disc(137,0,79));
            ink(main,2);g.draw(disc(149,0,66));
        });
        repeat(8,PI/8,()->{
            for(int s:new int[]{-1,1}){
                ink(main,2.4);g.draw(new QuadCurve2D.Double(65,0,165,89*s,276,0));
                ink(ice,1.6);g.draw(new QuadCurve2D.Double(115,0,190,56*s,247,0));
                ink(gold,1.7);path(141,0,171,18*s);path(169,0,193,15*s);path(198,0,214,10*s);
            }
            ink(gold,2.1);path(99,0,253,0);
            gem(263,12);gem(101,6);
        });
        repeat(8,0,()->{
            ink(gold,1.8);arc(287,-.108,.108);
            ink(ice,1.5);g.draw(disc(239,0,9));g.fill(disc(239,0,3));
            ink(gold,1.6);path(239,10,254,0,239,-10,224,0,239,10);
        });
        ink(gold,1.6);ring(52);ink(ice,1.4);ring(46);
    }
    static void witch(){
        ink(shade,2.4);ring(279);ring(176);poly(7,281,PI/7,2);
        ink(main,3.0);poly(7,226,0,2);
        ink(ice,1.35);poly(7,213,0,2);ring(136);ring(73);
        ink(gold,1.45);ring(143);poly(7,84,PI/7,1);
        repeat(7,PI/7,()->{
            ink(main,2);g.draw(disc(179,0,102));
            ink(ice,1.2);g.draw(disc(182,0,94));
            ink(gold,1.3);path(148,0,171,0);path(211,0,269,0);
            gem(234,8);gem(94,7);
            ink(main,1.5);g.draw(disc(193,0,13));g.draw(disc(186,0,13));
        });
        for(int i=0;i<7;i++){
            g.translate(218,0);cut(57);
            ink(main,3);ring(54);ink(ice,1.5);ring(48);
            double a=T*(i+1)/8;
            // A family of circles cut by an eccentric elliptical terminator.
            Area phase=new Area(disc(0,0,36));
            double shift=38*sin(a), w=36*abs(cos(a));
            phase.subtract(new Area(disc(shift,0,36)));
            ink(main,1);g.fill(phase);
            ink(ice,1.8);ring(36);g.draw(new Ellipse2D.Double(-w,-36,w*2,72));
            ink(gold,1.4);arc(42,-a/2,a/2);
            g.translate(-218,0);ink(ice,1.2);arc(286,-.235,.235);
            ink(gold,1.9);path(268,0,289,0);g.rotate(T/7);
        }
        ink(main,2);ring(62);ink(ice,1);ring(56);
    }
    // Fine secondary cuts. Line weights down to two native texels, in
    // separate constructions for the square, hexagon, rosette and heptagon.
    static void engraving(int id,int n){
        repeat(n,0,()->{
            double unit=TAU/n;
            ink(ice,.48);arc(360,.056,unit-.056);
            for(int i=1;i<48;i++){
                if(i%4==0)continue;
                double a=i*unit/48;
                g.rotate(a);ink((i&1)==0?ice:gold,.44);
                path(346,0,(i&1)==0?350:348,0);
                if(i>5 && i<43)path(319,0,i%3==0?323:320.5,0);
                g.rotate(-a);
            }
            ink(gold,.56);
            for(int side=-1;side<=1;side+=2){
                path(318,side*2,332,side*16,347,side*2);
                path(326,side*30,333,side*23,339,side*30);
                g.draw(disc(334,side*30,1.22));
            }
            g.translate(334,0);
            repeat(16,0,()->{ink(gold,.61);path(6,0,8,0);});
            ink(ice,.48);ring(4.7);
        });
        switch(id){
            case 0:
                repeat(4,0,()->{
                    ink(ice,.58);path(105,7,105,55,118,55,118,85,180,85,180,36,193,36);
                    ink(gold,.5);path(105,-7,105,-55,118,-55,118,-85,180,-85,180,-36,193,-36);
                    for(int k=0;k<6;k++)for(int sign=-1;sign<=1;sign+=2) {
                        double x=148+7*k;
                        ink(main,.9);path(x,sign*4,x+3,sign*9,x,sign*14);
                        ink(ice,.5);g.draw(disc(98,sign*(10+6*k),1.1));
                    }
                    g.translate(220,0);ink(ice,.56);ring(15);
                    repeat(4,0,()->{ink(gold,.69);path(22,-5,26,-5,26,5,22,5);});
                    g.translate(-220,0);
                    ink(ice,.45);path(226,42,205,62,205,80,188,98);
                    path(226,-42,205,-62,205,-80,188,-98);
                });
                break;
            case 1:
                repeat(6,PI/6,()->{
                    ink(ice,.6);path(218,0,244,0);
                    for(int k=0;k<8;k++){
                        double x=94+k*5;
                        ink(k%2==0?ice:gold,.65);path(x,-2,x+2,0,x,2);
                    }
                    ink(gold,.6);lozenge(231,12,5);
                    g.rotate(PI/6); g.translate(224,0);
                    repeat(36,0,()->{ink(ice,.59);path(34,0,38,0);});
                    ink(gold,.8);ring(49);
                });
                break;
            case 2:
                repeat(8,PI/8,()->{
                    for(int side=-1;side<=1;side+=2){
                        ink(ice,.54);g.draw(new QuadCurve2D.Double(96,0,165,81*side,265,0));
                        for(int k=0;k<9;k++){
                            double x=127+k*11;
                            ink(k%3==0?gold:main,.65);
                            path(x,side*2,x+12,side*(11+4*sin(PI*k/9)));
                        }
                    }
                    g.rotate(PI/8);ink(gold,.55);g.draw(disc(167,0,92));
                    ink(ice,.65);g.draw(disc(238,0,4.9));
                    ink(main,.58);path(60,0,101,0,145,-21,189,0,145,21,101,0);
                });
                break;
            case 3:
                repeat(7,0,()->{
                    g.translate(218,0);
                    repeat(56,0,()->{ink(ice,.56);path(43,0,46,0);});
                    ink(gold,.59);ring(39);ring(50.7);
                    g.translate(-218,0);g.rotate(PI/7);
                    ink(ice,.61);g.draw(disc(196,0,19));
                    ink(gold,.64);path(141,0,190,26,220,0,190,-26,141,0);
                    ink(ice,.61);path(104,4,137,4);path(104,-4,137,-4);
                });
                break;
        }
    }

    // A small shared counter-running vernier, with bright tapered transits.
    static void transit(){
        repeat(3,0,()->{
            for(int k=0;k<36;k++){
                double a=.036*k;
                ink(k<19?shade:k<30?main:ice,.45+2.1*k/36.);
                arc(298,a,a+.037);
            }
            g.rotate(.036*36);
            for(int k=0;k<7;k++){
                g.rotate(.030);
                ink(k%3==0?ice:main,.78);
                path(293,0,303,0);
            }
            g.rotate(.06);gem(298,5.6);
            ink(gold,.74);arc(298,.04,.42);
        });
    }

    // Two separable, constant-cost box pairs on an auxiliary radiance field.
    // Only the glow is softened. The primary line work is never resampled.
    static void smooth(float[] values,int size,int radius){
        float[] temp=new float[size*size];
        int n=radius*2+1;
        for(int p=0;p<4;p++){
            float[] src=(p&1)==0?values:temp, dst=(p&1)==0?temp:values;
            for(int y=0;y<size;y++){
                int at=y*size;
                double sum=0;
                for(int x=-radius;x<size;x++){
                    if(x+radius<size)sum+=src[at+x+radius];
                    if(x>radius)sum-=src[at+x-radius-1];
                    if(x>=0)dst[x*size+y]=(float)(sum/n);
                }
            }
        }
    }
    static double sample(float[] field,int n,double x,double y){
        int i=(int)x,j=(int)y;double u=x-i,v=y-j;
        int k=j*n+i;
        return (1-v)*(field[k]+u*(field[k+1]-field[k]))
            +v*(field[k+n]+u*(field[k+n+1]-field[k+n]));
    }
    static int channel(int bit,int c,int fire,double line,double shine,double shadow){
        int base=(c>>bit)&255, glow=(fire>>bit)&255;
        return min(255,max(0,(int)round(base*line+glow*shine+shadow*(5+glow*.09))));
    }
    static void illuminate(BufferedImage image,int id){
        int size=image.getWidth(),n=size/2;
        int[] px=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
        float[] near=new float[n*n];
        for(int j=0;j<n;j++)for(int i=0;i<n;i++){
            int k=2*(j*size+i);
            near[j*n+i]=((px[k]>>>24)+(px[k+1]>>>24)+(px[k+size]>>>24)+(px[k+size+1]>>>24))/1020f;
        }
        float[] far=near.clone();
        smooth(near,n,id==4?2:4);smooth(far,n,id==4?6:13);
        double unit=768./size;
        for(int y=0;y<size;y++)for(int x=0;x<size;x++){
            int p=y*size+x, c=px[p];
            double dx=(x+.5)*unit-384,dy=(y+.5)*unit-384;
            double r=sqrt(dx*dx+dy*dy);
            if(r>=381.5||r<32){px[p]=0;continue;}
            double f=sample(near,n,x*.5-.25,y*.5-.25);
            double v=sample(far,n,x*.5-.25,y*.5-.25);
            // Pigmented foundation under the outer script, open space elsewhere.
            double belt=id==4?0:min(1,max(0,min((r-301)/5,(363-r)/5)));
            double core=(c>>>24)/255.;
            double edge=min(1,max(0,(381.5-r)/2.5));
            if(id!=4)edge*=min(1,max(0,(abs(r-298)-1.5)/3.3));
            double cover=min(1,belt+f*1.75+v*.56+core)*edge;
            // All solid strokes block the background, even in idle or daylight.
            if(core==1 && edge<1)throw new AssertionError("clipped core at "+x+","+y+" r="+r);
            if(cover<.008){px[p]=0;continue;}
            double under=(1-core)*cover;
            double shine=(.37*f+.28*v)*(1-core*.67)*edge;
            if(id==4)shine*=1.36;
            double line=core*edge;
            int fire=main;
            int b=channel(0,c,fire,line,shine,under);
            int g=channel(8,c,fire,line,shine,under);
            int a=channel(16,c,fire,line,shine,under);
            int alpha=max(max(a,max(b,g)),(int)round(255*cover));
            px[p]=(alpha<<24)|(a<<16)|(g<<8)|b;
        }
    }
    static BufferedImage seal(int id){
        main=colors[id][0];ice=colors[id][1];gold=colors[id][2];shade=colors[id][3];
        int size=id==4?TRANSIT:MAIN;
        BufferedImage sheet=new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
        g=sheet.createGraphics();g.translate(size*.5,size*.5);g.scale(size/768.,size/768.);g.rotate(-PI/2);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
        if(id==4)transit();
        else{
            int count=new int[]{8,12,8,7}[id];
            rim(count);
            switch(id){case 0:blood();break;case 1:thaum();break;case 2:botany();break;case 3:witch();break;}
            engraving(id,count);
        }
        g.dispose();
        illuminate(sheet,id);
        return sheet;
    }
    public static void main(String[] args)throws Exception{
        File dir=new File(args.length>0?args[0]:"src/main/resources/assets/erulindustry/textures/effects/ritual");
        dir.mkdirs();ImageIO.setUseCache(false);
        for(int i=0;i<names.length;i++){
            BufferedImage sheet=seal(i);
            ImageIO.write(sheet,"png",new File(dir,names[i]+".png"));
            System.out.println(names[i]+" "+sheet.getWidth()+"x"+sheet.getHeight());
        }
    }
}
