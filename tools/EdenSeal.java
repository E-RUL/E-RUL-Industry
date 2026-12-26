import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Original ritual engravings. Coordinates use a 2048-unit square. */
class EdenSeal {
    static final int HOT=0xff2027, FIRE=0xff070f, RED=0xb40515, INK=0x37030d, PLUM=0x240d30;
    static final double TAU=2*PI;
    static Graphics2D g;
    static final String[] runes={"1d13792a","0c042848","1d04284846","0d2d489b","1d03254679","06267d8e",
        "048c42ae","1d027379","06266e8c","1d04357b","0c2e357b","1d04357b9d","0424488c8e","1d343859","0c042e4a","0626688e",
        "046848ae","1d37289b","0c184dbd","1d0435798e","1d064286","1d386c8e","032514ad","048468ac"};
    static void ink(int c,int a){g.setColor(new Color(c>>16,c>>8&255,c&255,a));}
    static void pen(int c,double w){ink(c,255);g.setStroke(new BasicStroke((float)w,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));}
    static void disc(double x,double y,double r,int c,int alpha){ink(c,alpha);g.fill(new Ellipse2D.Double(x-r,y-r,r*2,r*2));}
    static void ring(double r){g.draw(new Ellipse2D.Double(-r,-r,r*2,r*2));}
    static void line(double x,double y,double X,double Y){g.draw(new Line2D.Double(x,y,X,Y));}
    static void poly(int n,double r,double rotation,int step){
        for(int i=0;i<n;i++){
            double u=rotation+TAU*i/n,v=u+TAU*step/n;
            line(cos(u)*r,sin(u)*r,cos(v)*r,sin(v)*r);
        }
    }
    static void mark(int id,double size){
        String s=runes[id%runes.length];
        for(int i=0;i<s.length();i+=2){
            int u=Character.digit(s.charAt(i),16),v=Character.digit(s.charAt(i+1),16);
            line((u%3-1)*size*.64,(u/3-2)*size*.50,(v%3-1)*size*.64,(v/3-2)*size*.50);
        }
    }
    static void around(int n,Runnable draw){
        AffineTransform origin=g.getTransform();
        for(int i=0;i<n;i++){draw.run();g.rotate(TAU/n);}
        g.setTransform(origin);
    }
    static void lens(double r,double h,double w){
        Path2D p=new Path2D.Double();p.moveTo(0,-r);
        p.quadTo(w,-r-h*.5,0,-r-h);p.quadTo(-w,-r-h*.5,0,-r);
        g.draw(p);
    }
    static void blossom(double r){
        ring(r);
        around(6,()->{g.translate(0,-r);ring(r);g.translate(0,r);});
    }
    static void halo(double r,double w,int count){
        pen(PLUM,w+8);ring(r);
        pen(INK,w);ring(r);
        pen(FIRE,6);ring(r-w/2);ring(r+w/2);
        pen(RED,3);ring(r-w/2-10);ring(r+w/2+10);
        AffineTransform t=g.getTransform();
        for(int i=0;i<count;i++){
            g.translate(0,-r);
            if(i%6==0){
                pen(FIRE,5);poly(4,w*.42,0,1);disc(0,0,w*.134,HOT,255);
            }else{
                pen(i%3==0?0xff131b:HOT,w*.083);
                mark((i*7+count/6)%24,w*.322);
                disc(0,-w*.397,2.3,FIRE,255);
            }
            g.translate(0,r);g.rotate(TAU/count);
        }
        g.setTransform(t);
    }
    static void rim(){
        halo(918,84,96);
        pen(FIRE,3);ring(983);
        around(192,()->line(0,-970,0,-983));
        around(24,()->{
            pen(INK,10);lens(948,68,32);
            pen(HOT,4);lens(948,68,32);
            disc(0,-978,6,FIRE,255);pen(RED,4);line(0,-870,0,-854);
        });
    }
    static void vine(){
        halo(767,60,72);
        around(48,()->{
            pen(INK,10);lens(803,66,47);
            pen(FIRE,4);lens(803,66,47);
            pen(RED,3);line(0,-817,0,-855);
            disc(0,-836,6,HOT,255);
            pen(FIRE,3);g.draw(new QuadCurve2D.Double(0,-804,36,-864,55,-828));
            g.draw(new QuadCurve2D.Double(0,-804,-36,-864,-55,-828));
        });
        pen(HOT,3);ring(718);
        around(144,()->line(0,-711,0,-724));
    }
    static final int[][] points={{0,386},{-149,247},{149,247},{-238,48},{238,48},{0,0},{-182,-193},{182,-193},{0,-250},{0,-386}};
    static final int[][] paths={{0,1},{0,2},{0,5},{1,2},{1,3},{2,4},{1,5},{2,5},{3,4},{3,5},{4,5},
        {3,6},{4,7},{5,6},{5,7},{5,8},{6,7},{6,8},{7,8},{6,9},{7,9},{8,9}};
    static void centre(){
        disc(0,0,705,INK,38);
        pen(RED,4);ring(695);
        around(12,()->{
            pen(FIRE,3);lens(487,192,128);
            pen(RED,4);lens(520,131,87);
            pen(RED,5);line(0,-500,0,-677);
            disc(0,-614,8,HOT,255);
            pen(FIRE,3);g.draw(new QuadCurve2D.Double(0,-554,94,-676,175,-645));
            g.draw(new QuadCurve2D.Double(0,-554,-94,-676,-175,-645));
        });
        // Nineteen interlocking circles form six radial petals around each seed.
        pen(0xc40510,4.5);
        for(int j=-2;j<=2;j++)for(int i=-2;i<=2;i++)if(abs(i+j)<=2){
            double x=(i+j*.5)*142,y=j*sqrt(3)*71;
            g.translate(x,y);ring(142);g.translate(-x,-y);
        }
        halo(480,60,48);
        for(int k=0;k<3;k++){
            pen(k==0?INK:k==1?FIRE:0x710311,k==0?30:k==1?16:7);
            poly(6,668,PI/2,2);
        }
        pen(HOT,4);poly(6,637,PI/2,2);
        around(6,()->{
            g.translate(0,-659);
            disc(0,0,39,INK,255);pen(FIRE,6);ring(36);pen(HOT,3);blossom(13);
            g.translate(0,659);
        });
        for(int k=0;k<3;k++){
            pen(k==0?PLUM:k==1?INK:HOT,k==0?25:k==1?20:8);
            for(int[] edge:paths){
                int[] a=points[edge[0]],b=points[edge[1]];
                line(a[0],a[1],b[0],b[1]);
            }
        }
        for(int i=0;i<points.length;i++){
            AffineTransform t=g.getTransform();
            g.translate(points[i][0],points[i][1]);
            if(i==5)g.scale(1.52,1.52);
            disc(0,0,49,PLUM,255);pen(RED,6);ring(46);
            pen(HOT,4);ring(39);pen(FIRE,2.8);ring(31);
            around(8,()->disc(0,-46,4,HOT,255));
            if(i==5){pen(FIRE,3.2);blossom(13);}
            else{pen(HOT,5);mark(i+2,20);}
            g.setTransform(t);
        }
    }
    static final int BRASS=0xffb64c;
    static void braid(boolean blood){
        halo(918,77,blood?84:108);
        int color=blood?BRASS:HOT;
        pen(color,4);ring(989);ring(810);
        around(blood?32:48,()->{
            pen(INK,13);lens(815,58,69);
            pen(color,5);lens(815,58,69);
            if(blood){
                g.translate(0,-843);pen(FIRE,7);
                g.draw(new RoundRectangle2D.Double(-77,-14,154,28,25,25));
                g.translate(0,843);
            }else{
                pen(RED,6);g.draw(new CubicCurve2D.Double(-57,-823,-40,-887,25,-796,64,-844));
                pen(FIRE,4);lens(954,65,42);line(0,-970,0,-1013);
            }
            disc(0,-844,7,color,255);
        });
    }
    static void bind(boolean blood){
        halo(878,68,84);halo(982,39,144);
        around(blood?8:12,()->{
            pen(RED,9);lens(744,216,171);
            pen(blood?BRASS:HOT,5);lens(789,146,102);
            g.translate(0,-848);disc(0,0,89,INK,245);
            pen(FIRE,6);ring(87);ring(77);
            pen(blood?BRASS:HOT,6);poly(blood?8:6,69,PI/2,blood?3:2);ring(23);
            g.translate(0,848);
        });
        pen(FIRE,5);ring(755);
        around(192,()->line(0,-759,0,-789));
    }
    static void drop(double size){
        Path2D p=new Path2D.Double();p.moveTo(0,-size);
        p.curveTo(size*.15,-size*.38,size*.62,-size*.17,size*.62,size*.25);
        p.curveTo(size*.62,size*1.2,-size*.62,size*1.2,-size*.62,size*.25);
        p.curveTo(-size*.62,-size*.17,-size*.15,-size*.38,0,-size);
        ink(RED,217);g.fill(p);pen(BRASS,7);g.draw(p);
        pen(HOT,12);g.draw(new QuadCurve2D.Double(-size*.36,0,-size*.62,size*.38,0,size*.65));
    }
    static void altar(){
        halo(935,100,96);halo(740,56,72);
        pen(BRASS,5);ring(1008);ring(840);
        around(36,()->{pen(HOT,5);lens(763,100,74);disc(0,-816,8,BRASS,255);});
        for(int i=0;i<2;i++){
            pen(i==0?INK:FIRE,i==0?32:15);poly(6,764,PI/2,2);
        }
        pen(BRASS,4);poly(6,726,PI/2,2);
        around(6,()->{
            pen(RED,9);lens(154,529,223);
            g.translate(0,-675);disc(0,0,92,INK,255);pen(FIRE,7);ring(92);ring(81);
            drop(62);g.translate(0,675);
        });
        halo(364,72,36);pen(FIRE,8);poly(8,311,0,3);ring(297);
        disc(0,0,139,INK,238);pen(BRASS,5);ring(137);drop(106);
    }
    static void crown(boolean blood){
        halo(925,101,72);
        pen(RED,18);poly(6,899,PI/2,2);
        pen(blood?BRASS:HOT,6);poly(6,899,PI/2,2);poly(6,811,PI/2,2);
        pen(FIRE,9);poly(6,751,0,2);ring(659);ring(645);
        around(6,()->{
            g.translate(0,-812);disc(0,0,80,INK,255);
            pen(HOT,8);ring(79);poly(4,66,0,1);mark(blood?7:11,30);g.translate(0,812);
        });
        halo(369,66,36);pen(FIRE,7);blossom(143);
        if(blood)drop(110);else{pen(HOT,9);poly(6,267,PI/2,2);}
    }
    public static void main(String[] args)throws Exception{
        for(String layer:new String[]{"heart","vine","rim","root","bind","crown","chain","oath","altar","orb"}){
            int size=layer.equals("heart")||layer.equals("altar")?4096:2048;
            BufferedImage buf=new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
            g=buf.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
            g.scale(size/2048.,size/2048.);g.translate(1024,1024);
            switch(layer){
                case "heart":centre();break;
                case "vine":vine();break;
                case "rim":rim();break;
                case "root":braid(false);break;
                case "chain":braid(true);break;
                case "bind":bind(false);break;
                case "oath":bind(true);break;
                case "altar":altar();break;
                default:crown(layer.equals("orb"));
            }
            g.dispose();
            ImageIO.write(buf,"png",new File(args[0],"seal_"+layer+".png"));
        }
    }
}
