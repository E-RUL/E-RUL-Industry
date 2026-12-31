package com.erul.industry;

import static java.lang.Math.*;

/**
 * The four schools share one small clock per formed controller. Angles continue
 * across state changes. Only the replicated set of advancing processes can light
 * a layer or add strokes. Nothing here represents a recipe quantity or a hatch.
 */
final class ArcaneCircles {
    static final double TOP = 70;
    private static final double TAU = 2*PI;
    // Bottom to top, in ArcaneState wire order within each of the four bands.
    private static final int[] BITS = {0x70, 0xf, 0xff80, 0x1f0000};
    private static final int[] RADII = {21,23,24,26};
    private static final int[] POINTS = {8,12,8,7};
    private static final int[] LIGHTS = {0xad5262,0x819fb6,0x589986,0xa789b9};
    private static final int[] ELEMENTS = {0xd7b477,0xce7363,0x769ed3,0x83b28c,0xa780bf,0xdbcfbc};
    private static final int IVORY=0xffe4b5, ICE=0xa0c4ce, JADE=0x6db99c, MIST=0xc9b7da;
    private final double[] angles={0,.28,.56,.84}, bloom=new double[4];

    static boolean hot(int mask,int i) { return (mask & BITS[i])!=0; }
    private static double speed(int i,boolean on) {
        return ((i&1)==0?1:-1)*(on?.060-i*.004:.0028+i*.00036);
    }
    void advance(int mask) {
        for(int i=0;i<4;i++){
            boolean on=hot(mask,i);
            angles[i]+=speed(i,on);
            bloom[i]=on?min(1,bloom[i]+.10):max(0,bloom[i]-.14);
        }
    }
    double angle(int i,int mask,double partial) {
        return angles[i]+partial*speed(i,hot(mask,i));
    }
    double radius(int i,int mask,double partial) {
        double k=min(1,max(0,bloom[i]+partial*(hot(mask,i)?.10:-.14)));
        return RADII[i]*(1+.065*k*k*(3-2*k));
    }
    static double height(int i,double time) { return 44+7*i+.17*sin(.044*time+i*1.72); }

    // Per-draw scratch, reused across all of this controller's strokes.
    private MegaContours pen;
    private double t,y,r,a,light;
    private int detail;
    void accents(MegaContours out,int mask,double time,double partial,int quality) {
        pen=out; t=time; detail=quality;
        try {
            for(int i=0;i<4;i++){
                y=height(i,t);
                r=radius(i,mask,partial);
                a=angle(i,mask,partial)-PI/2;
                int jobs=mask & BITS[i];
                int count=Integer.bitCount(jobs);
                // Little upright facets on the *actual* outer divisions remain
                // legible edge-on, even when the engraved surface is foreshortened.
                double turn=-.64*(a+PI/2)-PI/2;
                int n=POINTS[i];
                for(int k=0;k<n;k++){
                    double f=turn+TAU*k/n;
                    double q=count==0?.13:.44+.14*cos(t*.19+k*TAU/n);
                    double u=.87*r*cos(f),v=.87*r*sin(f);
                    pen.flare(u,y,v,count==0?.71:1.28,LIGHTS[i],q);
                    if(detail>0 || count>0){
                        double h=count==0?.42:1.18;
                        pen.stroke(u,y-h,v,u,y,v,.28,LIGHTS[i],0,q);
                        pen.stroke(u,y,v,u,y+h,v,.28,IVORY,q,0);
                    }
                }
                light=.88/sqrt(max(1,count));
                while(jobs!=0){
                    int id=Integer.numberOfTrailingZeros(jobs);
                    process(id);
                    jobs&=jobs-1;
                }
            }
        } finally { pen=null; }
    }

    private static double fract(double x) {return x-floor(x);}
    // All process coordinates are polar, relative to the rotating engraving.
    private void point(double f,double d,double h,double radius,int rgb,double power) {
        pen.flare(cos(f)*d,y+h,sin(f)*d,radius,rgb,power*light);
    }
    private void line(double f,double d,double h,double b,double e,double j,
                      double width,int rgb,double from,double to) {
        pen.stroke(cos(f)*d,y+h,sin(f)*d,cos(b)*e,y+j,sin(b)*e,width,rgb,from*light,to*light);
    }
    private void arc(double start,double length,double d,double h,int color,double width) {
        int n=detail==2?12:detail==1?8:5;
        for(int i=0;i<n;i++){
            double u=(double)i/n,v=(i+1.)/n;
            line(start+u*length,d,h,start+v*length,d,h,width,color,u*.7,v*.7);
        }
        point(start+length,d,h,1.06,color,.96);
    }
    private void polygon(int sides,double start,double d,double h,int color) {
        for(int i=0;i<sides;i++){
            double u=start+i*TAU/sides,v=u+TAU/sides;
            line(u,d,h,v,d,h,.46,color,.54,.54);
            point(u,d,h,.86,color,.95);
        }
    }
    private void process(int id) {
        switch(id){
            case 0: // Arcane worktable: two nested hexagons assemble in opposition.
                polygon(6,a+t*.057,r*.35,.85+.42*sin(t*.14),ICE);
                polygon(6,a-t*.057,r*.23,1.2-.42*sin(t*.14),IVORY);
                break;
            case 1: // Crucible: three interleaved arms drain into a vortex.
                for(int k=0;k<3;k++){
                    int n=detail==2?16:8;
                    double f=a+TAU*k/3-t*.12;
                    for(int i=0;i<n;i++){
                        double u=(double)i/n,v=(i+1.)/n;
                        line(f+3*u,r*(.49-.36*u),1.7*u,f+3*v,r*(.49-.36*v),1.7*v,
                            .73,0x72a5ba,u,v);
                    }
                    point(f+3,r*.13,1.7,1.3,ICE,1);
                }
                break;
            case 2: // Infusion: the six fixed primal nodes feed the open centre.
                for(int k=0;k<6;k++){
                    double f=a+TAU*k/6,q=fract(t/34+(k&1)*.5),d=r*(.583-.473*q);
                    line(f,r*.583,.06,f,d,2.3*q,.57,ELEMENTS[k],.03,.86);
                    point(f,d,2.3*q,1.52,ELEMENTS[k],sin(PI*q));
                }
                break;
            case 3: // Essentia smeltery: separate rising fractions, then diverge.
                for(int k=0;k<6;k++){
                    double f=a+TAU*k/6,q=fract(t/38+k*.38),d=r*(.37+.21*q*q);
                    line(f,r*.37,0,f,d,3.65*q,.89,ELEMENTS[k],.12,1-q*q);
                    point(f,d,3.65*q,1.36,ELEMENTS[k],sin(PI*q));
                }
                break;
            case 4: // Altar: a double heartbeat runs down the four channels.
                for(int k=0;k<4;k++)for(int j=0;j<2;j++){
                    double f=a+PI*k/2,q=fract(t/32+j*.22),d=r*(.57-.42*q);
                    line(f,d+.16*r,.27,f,d,.27,.98,0xbc465e,0,1);
                    point(f,d,.27,1.48,0xd88a76,sin(PI*q));
                }
                break;
            case 5: // Blood alchemy: opposed distillation diamonds exchange height.
                for(int k=0;k<2;k++){
                    double q=sin(t*.128+PI*k);
                    polygon(4,a+PI*k/4,r*(.45+.11*q),q*1.75,k==0?0xc95e6c:IVORY);
                }
                break;
            case 6: // Binding: four closing brackets, each with a descending catch.
                for(int k=0;k<4;k++){
                    double f=a+PI*k/2,q=.5+.5*cos(t*.124),d=r*(.18+q*.38);
                    for(int s=-1;s<=1;s+=2)
                        line(f+s*.28,d*1.3,2.1*q,f,d,.6+q,.65,0xb55b6b,.29,1);
                    line(f,d,.6+q,f,d,-.62,.49,IVORY,.86,.12);
                    point(f,d,.6+q,1.15,IVORY,.95);
                }
                break;
            case 7: // Mana infusion: paired streams climb the curved leaf veins.
                for(int k=0;k<8;k++){
                    double f=a+PI/8+TAU*k/8,q=fract(t/41+k*.5);
                    double b=f+.16*sin(q*PI),d=r*(.26+.43*q);
                    line(f,.26*r,0,b,d,q,.47,JADE,0,.84);
                    point(b,d,q,1.15,JADE,sin(PI*q));
                }
                break;
            case 8: // Mana alchemy: gold and green chase opposite pool rims.
                arc(a+t*.11,2.7,r*.52,1+.54*sin(t*.14),IVORY,.69);
                arc(a-t*.11,-2.7,r*.37,1-.54*sin(t*.14),JADE,.77);
                break;
            case 9: // Conjuration: a petal splits into two mirrored tips.
                for(int k=0;k<4;k++)for(int s=-1;s<=1;s+=2){
                    double f=a+k*PI/2,q=fract(t/36),b=f+s*PI/8*q;
                    line(f,r*.25,0,b,r*(.25+q*.44),1.5*q,.54,ICE,.04,1-q*q);
                    point(b,r*(.25+q*.44),1.5*q,1.15,ICE,sin(PI*q));
                }
                break;
            case 10: // Petal apothecary: the eight lobes open in succession.
                for(int k=0;k<8;k++){
                    double f=a+PI/8+TAU*k/8,q=.5+.5*sin(t*.115-k*PI/4);
                    double d=r*(.35+.34*q),h=.28+2.32*q;
                    for(int s=-1;s<=1;s+=2){
                        line(f,r*.26,0,f+s*.19,d*.78,h*.72,.46,JADE,.18,.75);
                        line(f+s*.19,d*.78,h*.72,f,d,h,.55,JADE,.75,.91);
                    }
                    point(f,d,h,1.29,IVORY,.4+.6*q);
                }
                break;
            case 11: // Runic altar: a travelling chord strikes successive diamonds.
                for(int k=0;k<8;k++){
                    double f=a+PI/8+k*PI/4,q=pow(max(0,cos(t*.136-k*PI/4)),3);
                    line(f,r*.685,.08,f+PI/2,r*.685,.08,.52,IVORY,.16+q*.83,.14);
                    line(f,r*.685,.08,f,r*.685,2.95*q,.6,IVORY,q,0);
                    point(f,r*.685,.1,1.45,IVORY,q);
                }
                break;
            case 12: // Terrestrial agglomeration: an octagon condenses inward.
                double collapse=fract(t/43);
                polygon(8,a+PI/8,r*(.71-.58*collapse),1.75*(1-collapse),0x8ec78a);
                for(int k=0;k<8;k++){
                    double f=a+PI/8+PI*k/4;
                    line(f,r*.71,1.75,f,r*(.71-.58*collapse),1.75*(1-collapse),.6,JADE,0,collapse);
                }
                break;
            case 13: // Elven trade: two opposite gates exchange passing arcs.
                for(int k=0;k<2;k++){
                    double f=a+k*PI;
                    for(int s=-1;s<=1;s+=2)
                        line(f+s*.19,r*.55,0,f,r*.55,2.9,.61,IVORY,.25,.93);
                    arc(f+fract(t/39)*PI-.85,.85,r*.55,2.9,k==0?JADE:IVORY,.66);
                }
                break;
            case 14: // Pure daisy: successive pale fronts wash outward.
                for(int k=0;k<4;k++){
                    double q=fract(t/46+(k%2)*.5);
                    arc(a+k*PI/2,PI*.49,r*(.23+.53*q),.24+.36*q,0xc3d6cc,.68);
                }
                break;
            case 15: // Botanical brewery: bubbles rise on a helix.
                for(int k=0;k<10;k++){
                    double q=fract(t/52+k*.1),f=a+q*TAU*1.6;
                    point(f,r*(.21+.10*q),3.58*q,.55+q,0xa0c97f,sin(PI*q));
                }
                break;
            case 16: // Distillery: mist leaves the intersections between moons.
                for(int k=0;k<7;k++){
                    double f=a+PI/7+k*TAU/7,q=fract(t/49+k*.41);
                    line(f,r*.505,0,f+.12*q,r*.505,3.74*q,.62,MIST,.08,.65*(1-q));
                    point(f+.12*q,r*.505,3.74*q,1+q,MIST,sin(PI*q));
                }
                break;
            case 17: // Spinning wheel: interlaced silver chords on seven shuttles.
                for(int k=0;k<7;k++){
                    double f=a+k*TAU/7,b=f+2*TAU/7;
                    double q=.5+.5*sin(t*.18+k*TAU/7);
                    line(f,r*.568,.09,b,r*.568,.09,.43,MIST,.18+.78*q,.88-.68*q);
                    double x=r*.568*((1-q)*cos(f)+q*cos(b)),z=r*.568*((1-q)*sin(f)+q*sin(b));
                    pen.flare(x,y+.09,z,1.17,IVORY,.92*light);
                }
                break;
            case 18: // Kettle: rocking silver crescents.
                for(int k=0;k<3;k++)
                    arc(a+k*TAU/3+.63*sin(.14*t),1.63,r*.32,.65+.57*cos(.14*t),MIST,.61);
                break;
            case 19: // Cauldron: a descending, widening purple funnel.
                for(int k=0;k<4;k++)
                    arc(a-t*.106+k*PI/2,1.88,r*(.18+.082*k),2.97-.92*k,0xa476c0,.78);
                break;
            case 20: // Oven: seven warm flares travel around the ritual chalk.
                for(int k=0;k<7;k++){
                    double f=a+TAU*k/7,q=.5+.5*sin(.265*t+k*TAU/7);
                    line(f,r*.565,0,f+.08*q,r*.60,2.6*q,1.07,0xc79270,.92,0);
                    point(f,r*.565,0,1.66,0xd47552,.26+.73*q);
                }
                break;
        }
    }
}
