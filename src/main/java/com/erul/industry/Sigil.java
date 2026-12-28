package com.erul.industry;

import java.awt.*;
import java.awt.geom.*;

/** Geometry in local GUI units, independent of the player's GUI scale. */
final class Sigil {
    static void line(Graphics2D g,double... xy){
        Path2D p=new Path2D.Double();p.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)p.lineTo(xy[i],xy[i+1]);g.draw(p);
    }
    static void ring(Graphics2D g,double r){g.draw(new Ellipse2D.Double(-r,-r,r*2,r*2));}
    static void jewel(Graphics2D g,double r){
        Path2D p=new Path2D.Double();p.moveTo(0,-r);p.lineTo(.64*r,0);p.lineTo(0,r);p.lineTo(-.64*r,0);p.closePath();
        g.setColor(new Color(0xe2ad4e));g.fill(p);g.scale(.69,.69);
        g.setPaint(new GradientPaint((float)-r,0,new Color(0xff5369),(float)r,0,new Color(0x800c26)));g.fill(p);
        g.setColor(new Color(0xffbbb0));line(g,0,-r*.75,-r*.36,0,0,r*.75);g.scale(1/.69,1/.69);
    }
    static void brand(Graphics2D gg,int x,int y,int mode,Color ink,Color metal){
        Graphics2D g=(Graphics2D)gg.create();g.translate(x,y);
        g.setStroke(new BasicStroke(1.45f,1,1));g.setColor(ink);
        for(int i=0;i<2;i++){
            line(g,-3,-5.6,0,-11,6.4,0,9.4,-5.6,2.9,-5.6);
            line(g,-6.4,0,-9.4,-5.6,-5.7,-5.6);g.rotate(Math.PI);
        }
        g.setStroke(new BasicStroke(.8f));g.setColor(metal);
        for(int i=0;i<2;i++){line(g,-11.8,0,-4.5,0,-2.5,-3.5,1.2,-3.5);g.rotate(Math.PI);}
        g.setStroke(new BasicStroke(.35f));
        if(mode==2){ring(g,12);for(int i=0;i<12;i++){line(g,0,11,0,13);g.rotate(Math.PI/6);}}
        else for(int i=0;i<2;i++){line(g,5,3,10,2,8,4,5,3);g.rotate(Math.PI);}
        jewel(g,3.4);g.dispose();
    }
}
