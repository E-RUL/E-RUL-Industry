package com.erul.industry;

import com.erul.industry.MegaLayout.Kind;
import static java.lang.Math.*;

/**
 * World-space artwork, in block centres. Every animation is a single machine-wide
 * cycle, never an estimate of parallel jobs, material flow, or the selected recipe.
 * A stroke samples the centre row of the soft filament. A flare uses the whole disc.
 */
abstract class MegaContours {
    private static final double TAU = 2 * PI;
    private static final int ICE = 0x55e8ff, WHITE = 0xd7ffff, LILAC = 0xb58bff,
        ROSE = 0xff639e, HOT = 0xff601d, GOLD = 0xffcc71, JADE = 0x36ffb3, AQUA = 0x7cffe9;
    private static final int[] SIGNS = {-1, 1};
    private double t;
    private int detail;
    double daylight; // Only nonzero for the new furnace, read from the client's sun brightness.

    abstract void stroke(double x, double y, double z, double u, double v, double w,
                         double width, int rgb, double from, double to);
    abstract void flare(double x, double y, double z, double radius, int rgb, double light);

    final void draw(Kind kind, int generation, double time, int quality) {
        t = time;
        detail = quality;
        if (generation == 26 || generation == 27) {
            archive(kind, generation);
            return;
        }
        if (generation != 28) return;
        switch (kind) {
            case NIGHT: furnace(); break;
            case STAR: focus(); break;
            case SKY: fusion(); break;
            case WORKS: assembly(); break;
            case MATTER: conversion(); break;
            case MAGIC: astrolabe(); break;
        }
    }

    private static double cycle(double f) { return f - floor(f); }
    private static double crest(double f) {
        double x = max(0, 1 - abs(cycle(f + .5) - .5) * 7);
        return x * x * (3 - 2 * x);
    }

    // A moving front with a long dim tail. Never extrapolate past either socket.
    private void pulse(double x, double y, double z, double u, double v, double w,
                       double phase, double width, int rgb, double power) {
        double b = cycle(phase) * 1.38, a = max(0, b - .38);
        double gain = power * min(1, (1.38 - b) * 3);
        b = min(1, b);
        double dx = u-x, dy = v-y, dz = w-z;
        stroke(x+dx*a, y+dy*a, z+dz*a, x+dx*b, y+dy*b, z+dz*b, width, rgb, 0, gain);
    }

    // Parametric orbit in a tilted plane. Negative sweeps reverse the moving head.
    private void orbit(double x, double y, double z, double radius, double yaw, double tilt,
                       double start, double sweep, double width, int rgb, double power, boolean tail) {
        double ca = cos(yaw), sa = sin(yaw), ct = cos(tilt), st = sin(tilt);
        int n = max(3, (int)ceil(abs(sweep) * (3.2 + detail * 1.8 + .27 * radius)));
        double step = sweep / n, c = cos(step), s = sin(step);
        double a = radius*cos(start), b = radius*sin(start);
        double px = x+a*ca-b*sa*ct, py = y+b*st, pz = z+a*sa+b*ca*ct;
        double light = tail ? 0 : power;
        for (int i = 1; i <= n; i++) {
            double next = a*c-b*s;
            b = a*s+b*c;
            a = next;
            double qx = x+a*ca-b*sa*ct, qy = y+b*st, qz = z+a*sa+b*ca*ct;
            double progress = (double)i/n, alpha = tail ? power*progress*progress : power;
            // Cover the thin outer wedge between adjacent camera-facing segments.
            double pad=min(.11,.09*width/(radius*abs(step)));
            stroke(px,py,pz,qx+(qx-px)*pad,qy+(qy-py)*pad,qz+(qz-pz)*pad,width,rgb,light,alpha);
            px = qx; py = qy; pz = qz; light = alpha;
        }
    }

    private void belt(double x, double y, double z, double radius, double angle,
                      double width, int rgb, double intensity) {
        orbit(x,y,z,radius,0,0,angle,TAU,width,rgb,intensity*.36,false);
        for (int d = 0; d < 2; d++)
            orbit(x,y,z,radius,0,0,angle+PI*d-1.6,1.6,width*1.24,rgb,intensity,true);
    }

    private void furnace() {
        double squeeze = .5+.5*cos(t*.103), radius = 4.18-.59*squeeze;
        double centre = 20.55+.23*sin(t*.11);
        flare(0,centre,0,8.2-2.9*daylight, HOT,.63-.35*daylight);
        flare(0,centre,0,5.2-1.7*daylight, 0xff9a41,(.48+.24*squeeze)*(1-.42*daylight));
        // Counter-rotating funnels wrap the hot waist. Two thin cold return streams
        // leave the side nozzles at y=20, away from the upper and lower mouths.
        for (int d : SIGNS) {
            double mouth = d < 0 ? 16.77 : 24.23;
            double phase = t*.057 + d*PI/2;
            if (detail>0) {
                double cool=crest(t/31-.12);
                orbit(d*11.44,20,0,1.17,PI/2,PI/2,t*.068,TAU,.39,ICE,.48+.47*cool,false);
                for(int j=0;j<4;j++) {
                    double a=phase+j*PI/2;
                    double r=4.62-.43*squeeze;
                    orbit(0,mouth,0,r,0,0,a,.83,.48,GOLD,.94,true);
                    flare(r*cos(a+.83),mouth,r*sin(a+.83),.87,GOLD,.52+.32*squeeze);
                }
            }
            stroke(0,mouth,0,0,centre,0,2.26,HOT,.33,.56);
            orbit(0,mouth,0,4.16,0,0,phase,TAU,.72,HOT,.53,false);
            for (int j = 0; j < 3+detail; j++) {
                double a = phase+j*TAU/(3+detail), px = 3.96*cos(a), pz = 3.96*sin(a), py = mouth;
                int n = 6+detail*4;
                for (int i = 1; i <= n; i++) {
                    double q = (double)i/n, f = a + d*2.5*q;
                    double r = 3.96+(radius-3.96)*q-(1.3+.48*squeeze)*sin(PI*q);
                    double x = r*cos(f), y = mouth+(centre-mouth)*q, z = r*sin(f);
                    double heat = .31+.32*q+.23*cos(t*.23-q*7);
                    stroke(px,py,pz,x,y,z,.59+q*.46,j%2==0 ? HOT : 0xffab43,heat*.8,heat);
                    px=x; py=y; pz=z;
                }
            }
            stroke(d*11.6,20,0,d*3.0,centre,0,.69,ICE,.82,.36);
            pulse(d*3.1,centre,0,d*11.55,20,0,t/19,1.02,WHITE,.79);
            if (detail>0) {
                for (int k : SIGNS) {
                    stroke(d*11.5,20,k*.86,d*3.1,centre,k*.4,.29,ICE,.65,.22);
                    pulse(d*21.5,20,k*3.56,d*15,20,k*3.56,t/25,.49,ICE,.88);
                }
            }
        }
        belt(0,centre,0,radius,t*.091,1.14,0xff9834,.71);
        if (detail>0) for (int j=0;j<3;j++)
            orbit(0,centre,0,radius+.88+j*.33,t*.014+j*2.1,.24+j*.12,t*.088+j*2,3.8,.53,HOT,.95,true);
        stroke(0,16.5,0,0,24.5,0,1.02,0xffd073,.72,.72);
    }

    private void focus() {
        // The waist ends inside each physical aperture. Four converging filaments
        // on the last two blocks feed the lens; no equal-width beam end is exposed.
        double phase=cycle(t/72), head=-45.18+87.36*phase;
        stroke(0,17,-43.1,0,17,40.1,1.38,0x329fff,.48,.48);
        stroke(0,17,-43.1,0,17,40.1,.54,WHITE,.88,.88);
        double tail=max(-45.18,head-13);
        stroke(0,17,tail,0,17,head,1.64,ICE,0,.86);
        flare(0,17,head,2.08,WHITE,.84);
        for (int i=0;i<9;i++) {
            double z=-42+10*i, hit=max(0,1-abs(head-z)/9);
            if (detail==0 && hit==0) continue;
            double radius=1.6+.83*(1-hit);
            orbit(0,17,z,radius,0,PI/2,i*.63,TAU,.57,ROSE,.22+.74*hit,false);
            if (hit>0) {
                flare(0,17,z,4,ROSE,.65*hit);
                for (int k=0;k<4;k++)
                    orbit(0,17,z,radius+.54,0,PI/2,t*.091+k*PI/2,1.15,.50,WHITE,hit,true);
            }
        }
        for (int end : SIGNS) {
            double face=end>0?42:-45, lens=face+end*.18;
            double inner=face-end*1.9, rim=end>0?42.57:-45.43;
            double hit=crest(phase), echo=crest(phase-.12), pupil=.82-.26*hit;
            // At grazing angles this short axial taper meets the permanent star.
            stroke(0,17,inner,0,17,lens,.72,ICE,.88,.23);
            stroke(0,17,inner,0,17,lens,.33,WHITE,.66,.9);
            flare(0,17,lens,2.62+.72*hit,0x45bfff,.83);
            flare(0,17,lens,1.24+.4*hit,WHITE,.95);
            orbit(0,17,lens,pupil,0,PI/2,0,TAU,.36,WHITE,.66+.3*hit,false);
            orbit(0,17,rim,2.15,0,PI/2,0,TAU,.55,ICE,.52+.43*echo,false);
            for (int k=0;k<6;k++) {
                double a=TAU*k/6+t*.012*end+.34*hit;
                double x=cos(a),y=sin(a),b=a+.39-.21*hit;
                double u=cos(b),v=sin(b);
                stroke(.13*x,17+.13*y,lens,x*pupil,17+y*pupil,lens,.29,ICE,.96,.26);
                // Blades contract into the pupil, then reflect into the collar.
                stroke(x*pupil,17+y*pupil,lens,1.8*u,17+1.8*v,rim,.37,LILAC,.72,.37+.47*hit);
                orbit(0,17,rim,1.83,0,PI/2,b-.48,.48,.48,ICE,.83,true);
                if (detail>0) {
                    flare(1.83*u,17+1.83*v,rim,.46+.36*echo,WHITE,.81);
                    stroke(.04*x,17+.04*y,inner,.44*u,17+.44*v,face-end*.74,.22,ICE,.28,.73);
                    stroke(.44*u,17+.44*v,face-end*.74,0,17,lens,.22,WHITE,.73,.39);
                }
            }
            if (detail>0) for (int k=0;k<4;k++) {
                double a=t*.036*end+k*PI/2;
                // The back optical plate is flush with the final row of blocks.
                // Keep its moving crown just inside the free bore.
                double radius=end>0?3.94:1.45;
                orbit(0,17,rim,radius,0,PI/2,a,1.22,end>0?.94:.35,ROSE,.73+.25*echo,true);
                double tip=a+1.22;
                flare(radius*cos(tip),17+radius*sin(tip),rim,end>0?.86:.42,ROSE,.86);
            }
        }
        for (int i=0;i<8;i++) {
            double z=-36+i*10, gain=max(0,1-abs(head-z)/8);
            double after=crest(phase-(z+45.18)/87.36-.08);
            if (i==0 || i==7) after=max(after,crest(phase-.08));
            if (gain+after==0) continue;
            for (int s : SIGNS) {
                stroke(s*7,17.7,z,s*14.8,13,z,1.02,ROSE,.94*gain,.54*gain);
                flare(s*15,12.85,z,3.24,ROSE,gain);
                double sweep=z+1.76*sin(TAU*phase*4);
                stroke(s*19.57,6,z-1.84,s*19.57,6,z+1.84,1.08,ROSE,.97*gain,.97*gain);
                flare(s*19.61,6,sweep,1.57,WHITE,.76*max(gain,after));
                stroke(s*19.62,5.63,sweep,s*19.62,6.37,sweep,.44,ICE,.95*after,.95*after);
            }
        }
    }

    private void fusion() {
        double phase = cycle(t/86), power = crest(phase*3-.86);
        for (int sx : SIGNS) for (int sz : SIGNS) {
            double x = 21*sx, z = 21*sz, end = atan2(-sz,-sx), dir = sx*sz;
            double head = end + dir*TAU*phase;
            orbit(x,9,z,13,0,0,0,TAU,1.60,0x24bfff,.64,false);
            for (int k=0;k<3;k++) {
                double theta = head+TAU*k/3;
                orbit(x,9,z,13,0,0,theta-dir*1.87,dir*1.87,1.39,ICE,.99,true);
                if (detail>0) {
                    orbit(x,9.13,z,13.44,0,0,theta-dir*1.12,dir*1.12,.65,WHITE,.97,true);
                    flare(x+13*cos(theta),9,z+13*sin(theta),2.17,WHITE,.80);
                }
            }
            for (int k=0;k<4;k++) {
                double a = k*PI/2, gain = crest((a-head)*3/TAU);
                if (gain>.01)
                    stroke(x+13*cos(a),9,z+13*sin(a),x+13*cos(a),11.6,z+13*sin(a),1.1,LILAC,gain,.49*gain);
            }
            // Branch from the inner tangent, above the diagonal collector rail.
            double u = sx*(21-13/sqrt(2)), v = sz*(21-13/sqrt(2));
            stroke(u,9,v,6.4*sx,8,6.4*sz,.80,ICE,.44,.25);
            pulse(u,9,v,6.4*sx,8,6.4*sz,phase*3,1.27,WHITE,.98);
            pulse(4.8*sx,10,4.8*sz,4.8*sx,22,4.8*sz,phase*3-.44,1.22,LILAC,.96);
        }
        // Stagger a pinch at the collector and the release at its crown.
        if (detail>0) {
            double surge=crest(phase*3-.71);
            for (int k=0;k<4;k++) {
                double a=k*PI/2+PI/4, x=cos(a), z=sin(a);
                orbit(0,22.3,0,5.27,0,0,a-.86,.86,.62,LILAC,.4+.55*surge,true);
                stroke(5.27*x,22.3,5.27*z,2.82*x,24,2.82*z,.75,ICE,.24+.71*surge,.23+.73*power);
                flare(5.27*x,22.3,5.27*z,1.64,WHITE,.25+.7*surge);
            }
            orbit(0,24.12,0,4.6+2*cycle(phase*3-.86),0,0,0,TAU,.47,ICE,.69*power,false);
        }
        flare(0,24,0,7.6,LILAC,.63);
        flare(0,24,0,4.3+power,ICE,.88);
        stroke(0,19.4,0,0,31.65,0,2.12,WHITE,.89,.28);
        belt(0,24,0,3.35+.27*power,-t*.084,1.15,ICE,.78);
        for (int k=0;k<2;k++)
            orbit(0,24,0,4.48,t*.026+k*PI/2,1.19,-t*.073+k*PI,4.9,.91,LILAC,.95,true);
    }

    private void assembly() {
        for (int i=0;i<8;i++) {
            double phase = t/68-i*.089;
            // One calibration sweep through the two tracks. Do not draw a phantom workpiece.
            double gain = .33+.61*crest(phase), shift = 1.16*sin(TAU*phase);
            for (int sign : SIGNS) {
                int x = sign*16, z = -25+7*i;
                double target = z+shift;
                for (int d : SIGNS) {
                    stroke(x,11.55,z,x+1.67*d,9.75,target,.38,ICE,.61*gain,gain);
                    stroke(x+3.58*d,10,z,x+1.67*d,9.75,target,.43,AQUA,.36,gain);
                    if (detail>0) for (int e : SIGNS) {
                        double a = x+1.81*d, b = z+e*1.42;
                        stroke(a,9.71,b,a-d*.58,9.71,b,.28,GOLD,gain,.44);
                        stroke(a,9.71,b,a,9.71,b-e*.6,.28,GOLD,gain,.44);
                    }
                }
                stroke(x-1.67,9.75,target,x+1.67,9.75,target,.56,AQUA,gain,gain);
                // The entry clamps are visible below the cross-member. Run a pair of
                // guide lights along their three-block jaws, tied to the same scan.
                if (i==7) {
                    double lock = .74+.23*cos(TAU*phase*2);
                    double gate=1.46+.78*(1-cos(TAU*phase*2));
                    for(int d:SIGNS) {
                        stroke(x+gate*d,10.04,z+1.63,x+gate*d,10.04,z+.84,.55,WHITE,lock,.48);
                        flare(x+gate*d,10.04,z+1.63,.98,GOLD,lock);
                    }
                    for (int d : SIGNS) {
                        double jaw=x+3.44*d;
                        stroke(jaw,10,z-1.42,jaw,10,z+1.42,.66,ICE,.58,.58);
                        flare(jaw,10,target,1.68,WHITE,lock);
                        stroke(jaw,10,target,x+d*1.46,9.88,target,.83,ICE,lock,.75);
                        flare(x+d*1.46,9.88,target,1.12,AQUA,lock);
                    }
                    stroke(x-1.46,9.88,target,x+1.46,9.88,target,.82,ICE,lock,lock);
                }
                if (detail==2 && gain>.44)
                    for (int d : SIGNS) stroke(x,11.55,z,x+d*.69,9.75,target,.54,ICE,.12*gain,.37*gain);
                flare(x,11.46,z,1.21,WHITE,gain);
            }
        }
    }

    private void conversion() {
        double phase = t/58;
        for (int[] vessel : MegaLayout.RETORTS) {
            double x = vessel[0], z = Kind.MATTER.frontZ-vessel[1];
            belt(x,15,z,5.18,t*.076,.93,JADE,.94);
            if (detail>0) for (int d : SIGNS)
                orbit(x,15+d*1.08,z,5.20,0,0,-t*.047+d*PI/2,3.88,.53,AQUA,.83,true);
            // The six returns share the same clock. The rising pulses meet the common manifold.
            if (detail>0) {
                double compression=crest(phase+.11);
                for(int k=0;k<6;k++) {
                    double a=k*TAU/6+t*.019;
                    double u=x+5.28*cos(a),v=z+5.28*sin(a);
                    double h=1.45-.94*compression;
                    for(int s:SIGNS)
                        stroke(u,15+s*h,v,u,15+s*(h-.46),v,.41,AQUA,.91,.34);
                }
                flare(x,28.75,z,1.83,JADE,.23+.73*crest(phase));
            }
            double px = x*.31, pz = z*.31;
            stroke(x,28.7,z,px,31.68,pz,.82,LILAC,.29,.38);
            pulse(x,28.7,z,px,31.68,pz,phase,1.41,JADE,.98);
            if (detail>0) pulse(px,8.68,pz,x,6.76,z,phase+.46,.69,LILAC,.92);
        }
        int n = 20+detail*14;
        for (int d : SIGNS) {
            double x0=0, y0=0, z0=0;
            for (int i=0;i<=n;i++) {
                double f = (double)i/n, r = 2.62+2.38*sin(PI*f);
                double a = 2.64*PI*f-t*.065+(d<0 ? PI : 0);
                double x = r*cos(a), y = 14.56+11.96*f, z = r*sin(a);
                if (i!=0) {
                    double gain = .62+.36*crest(phase-f);
                    stroke(x0,y0,z0,x,y,z,1.47,d>0 ? JADE : LILAC,gain,gain);
                    if (detail==2) stroke(x0*.9,y0,z0*.9,x*.9,y,z*.9,.46,WHITE,.45,.45);
                }
                x0=x; y0=y; z0=z;
            }
        }
        if (detail>0) {
            double f=cycle(phase-.65),a=2.64*PI*f-t*.065,r=2.62+2.38*sin(PI*f);
            for (int d:SIGNS) flare(d*r*cos(a),14.56+11.96*f,d*r*sin(a),1.68,WHITE,.86*sin(PI*f));
        }
        stroke(0,14.5,0,0,26.5,0,1.47,AQUA,.71,.7);
        flare(0,21,0,7.3,JADE,.69+.23*crest(phase));
    }

    private void astrolabe() {
        // Rotating inner arcs track the three built axes. Never colour by an inferred school.
        for (int k=0;k<3;k++) {
            double a = k*TAU/3+.15, tilt = .58+k*.43;
            double yaw = a+.18*sin(t*.012+k*2);
            double r = 9.48+k*2, angle = t*(k==1 ? -.025 : .018+k*.006)+a;
            int rgb = k==0 ? LILAC : k==1 ? 0xffb5e8 : GOLD;
            orbit(0,23,0,r,yaw,tilt,angle,TAU,.71,rgb,.44,false);
            for (int d=0;d<2;d++) {
                double head = angle+d*PI;
                orbit(0,23,0,r,yaw,tilt,head-1.93,1.93,1.17,rgb,.98,true);
                double u = r*cos(head), v = r*sin(head);
                double x = u*cos(yaw)-v*sin(yaw)*cos(tilt), y = 23+v*sin(tilt),
                    z = u*sin(yaw)+v*cos(yaw)*cos(tilt);
                flare(x,y,z,2.16,rgb,.94);
                if (detail>0) {
                    stroke(x,y-.95,z,x,y+.95,z,.45,WHITE,.76,.76);
                    stroke(x-.63,y,z,x+.63,y,z,.33,GOLD,.67,.67);
                    stroke(x,y,z-.63,x,y,z+.63,.33,GOLD,.67,.67);
                }
            }
        }
        double phase = t/112;
        for (int k=0;k<4;k++) {
            double a = k*PI/2, dx = cos(a), dz = sin(a);
            double x = 21*dx, z = 21*dz, gain = .57+.41*crest(phase-k*.25);
            // A four-sided descending outline around the suspended crystal. Depth
            // hides its back facets. The ridges meet just outside the gold equator.
            double q = phase-k*.25;
            for (int s : SIGNS) {
                double h = 23+9.56*s;
                stroke(dx*1.42,h,dz*1.42,dx*8.04,23,dz*8.04,.62,0xff9df4,.27,.52);
                pulse(dx*1.42,h,dz*1.42,dx*8.04,23,dz*8.04,q,1.02,0xffe4ad,.96);
            }
            double star = .69+.31*crest(q-.76);
            flare(dx*8.04,23,dz*8.04,2.74,0xff94ef,star);
            if (detail>0) {
                stroke(dx*8.09-dz*1.04,23,dz*8.09+dx*1.04,
                       dx*8.09+dz*1.04,23,dz*8.09-dx*1.04,.69,GOLD,star,star);
                stroke(dx*8.09,21.45,dz*8.09,dx*8.09,24.55,dz*8.09,.68,WHITE,star,star);
            }
            // A diamond, twin strokes and a central point over each real altar.
            double y = 7.76+.27*sin(phase*TAU-k*PI/2);
            for (int s : SIGNS) {
                double u = x-s*dz*1.36, v = z+s*dx*1.36;
                stroke(x,y-1.73,z,u,y,v,.44,GOLD,gain,.84);
                stroke(u,y,v,x,y+1.73,z,.44,GOLD,.84,gain);
                if (detail>0) {
                    stroke(x-s*dz*2.28,y+.92,z+s*dx*2.28,u,y,v,.35,LILAC,.37,.97);
                    stroke(x-s*dz*2.28,y-.92,z+s*dx*2.28,u,y,v,.35,LILAC,.37,.97);
                }
            }
            if (detail>0) {
                // The moving rune aligns with its own altar before the light runs inward.
                double awaken=crest(q), heading=phase*TAU+a;
                for(int j=0;j<4;j++) {
                    double start=heading+j*PI/2;
                    orbit(x,5.86,z,1.92+.46*awaken,0,0,start,1.14,.38,GOLD,gain,true);
                    double rad=1.9+.46*awaken;
                    flare(x+rad*cos(start+1.14),5.88,z+rad*sin(start+1.14),.57,LILAC,gain);
                }
                stroke(x,5.86,z,x,y,z,.61,0xffb5fa,.91*awaken,.49*awaken);
                pulse(6.5*dx,5.86,6.5*dz,2.3*dx,10.8,2.3*dz,q-.5,.68,GOLD,.96);
            }
            flare(x,y,z,1.43,0xffb5fa,gain);
            pulse(x,5.86,z,6.5*dx,5.86,6.5*dz,phase-k*.25,.85,LILAC,.92);
            if (detail>0) orbit(0,5.28,0,7.82,0,0,a+t*.015,1.19,.65,GOLD,.79,true);
        }
        belt(0,11,0,3.36,-t*.033,.73,0xffb5fa,.83);
        stroke(0,10.4,0,0,13.2,0,1.53,GOLD,.95,.58);
        flare(0,11.54,0,3.94,LILAC,.78);
        for (int s : SIGNS)
            orbit(0,23.18,0,8.69,0,0,t*.038+s*PI/2,2.7,.71,0xffbcf1,.95,true);
    }

    // The archived plans have their own centre at oldDepth/2. These are local, unobtrusive
    // accents at the original sockets, not a translated copy of the new scene.
    private void archive(Kind kind, int generation) {
        boolean first = generation==26;
        switch (kind) {
            case NIGHT:
                for (int sx : SIGNS) for (int sz : SIGNS) {
                    int x = sx*(first ? 19 : 18), z = sz*(first ? 19 : 14);
                    boolean hot = first || sx<0;
                    belt(x,first ? 22.06 : hot ? 29.7 : 21.74,z,first ? 3.27 : 3.82,
                        t*.059,.72,hot ? HOT : ICE,.81);
                }
                break;
            case STAR:
                double y = first ? 15 : 14;
                stroke(0,y,42,0,y,-46,.84,ICE,.81,.81);
                pulse(0,y,42,0,y,-46,t/80,1.41,WHITE,.91);
                for (int i=0;i<8;i++)
                    orbit(0,y,first ? 40.84-12*i : 38.84-11*i,first ? 8.8 : 1.1,0,PI/2,t*.057+i,2.8,.56,ROSE,.93,true);
                break;
            case SKY:
                for (int sx : SIGNS) for (int sz : SIGNS) {
                    int r = first ? 23 : 21;
                    belt(sx*r,first ? 17.71 : 14.81,sz*r,first ? 11.92 : 13,t*.046*sx*sz,1.08,ICE,.78);
                }
                break;
            case WORKS:
                for (int d : SIGNS) for (int i=0;i<4;i++) {
                    int x = d*17, z = 32-(first ? 15 : 13)-14*i;
                    double v = z+sin(t*.084-i);
                    stroke(x,6.57,z,x-1.25,4.28,v,.51,ICE,.61,.91);
                    stroke(x,6.57,z,x+1.25,4.28,v,.51,ICE,.61,.91);
                    stroke(x-1.25,4.28,v,x+1.25,4.28,v,.44,GOLD,.91,.91);
                }
                break;
            case MATTER:
                for (int[] vessel : MegaLayout.RETORTS)
                    belt(vessel[0],first ? 12 : 13,32-vessel[1],8.39,t*.062,.72,JADE,.76);
                break;
            case MAGIC:
                for (int k=0;k<3;k++)
                    orbit(0,first ? 22 : 29,0,first ? 11.62 : 9.63,k*TAU/3,.46+k*.45,
                        t*(k==1 ? -.036 : .031),4.86,.93,k==0 ? GOLD : LILAC,.95,true);
                break;
        }
    }
}
