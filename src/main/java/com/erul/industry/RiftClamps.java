package com.erul.industry;

import static java.lang.Math.*;

/** Retained mesh scratch for one rift. The six routes are indexed exactly as the server sockets.
 * The socket plane is at y=0. No orientation, speed or shape is inferred from nearby blocks. */
final class RiftClamps {
    static final int FEED=0, ARM=1, CUFF=2, GRIP=3, FOCUS=4, NODE=5;
    static final class Path {
        final double[] x=new double[19], y=new double[19], z=new double[19];
        final double[] dx=new double[19], dy=new double[19], dz=new double[19];
        int n,kind,slot,side;
        boolean fore;
        double radius,power;

        void point(double a,double b,double c) {
            x[n]=a; y[n]=b; z[n]=c; n++;
        }

        // Shared offsets at the knots avoid cracks and double-bright wedges at bends.
        void face(double u,double v,double w) {
            for(int i=0;i<n;i++) {
                int a=max(0,i-1),b=min(n-1,i+1);
                double tx=x[b]-x[a],ty=y[b]-y[a],tz=z[b]-z[a];
                double xx=v*tz-w*ty,yy=w*tx-u*tz,zz=u*ty-v*tx;
                double scale=radius/max(1e-6,sqrt(xx*xx+yy*yy+zz*zz));
                dx[i]=xx*scale;dy[i]=yy*scale;dz[i]=zz*scale;
            }
        }
    }

    // Closing clears the server's paid mask on the second tick. Only the last confirmed
    // geometry may dissipate. A new observer during closing has no retained paths.
    static int visibleMask(int previous,int mask,int closing,boolean sameFacing) {
        if (closing<=1 || mask!=0) return mask&63;
        return closing<80 && sameFacing ? previous&63 : 0;
    }

    final Path[] paths=new Path[RiftControl.SOCKETS*16];
    private final int[] order=new int[RiftControl.SOCKETS];
    private final double[] depth=new double[RiftControl.SOCKETS];
    int count,split,detail;
    double width,energy;
    private double gain;
    private int slot;
    private boolean fore;

    RiftClamps() {
        for(int i=0;i<paths.length;i++) paths[i]=new Path();
    }

    private Path path(int kind,int side,double scale,double amount) {
        Path p=paths[count++];
        p.n=0;p.kind=kind;p.slot=slot;p.side=side;p.fore=fore;
        p.radius=width*scale*(fore?1:.83);p.power=amount*gain*(fore?1:.83);
        return p;
    }

    private void spark(int kind,int side,double x,double y,double z,double size,double power) {
        path(kind,side,size,power).point(x,y,z);
    }

    private static double unit(double f) { return max(0,min(1,f)); }

    void sample(int mask,int rotation,int flow,double t,double loss,double extent,double open,double distance,
                double pixel,int particles,boolean reduced,boolean closing,double vx,double vy,double vz) {
        count=split=0;
        if ((mask&63)==0 || extent<=0 || open<=0 || rotation<0 || rotation>3 || (flow<=0 && !closing)) return;
        detail=particles>=2 || distance>=280 ? 0 : particles==1 || distance>=128 ? 1 : 2;
        loss=unit(loss);
        double remain=unit(extent);
        double retract=closing?sqrt(remain):1;
        double supply=unit((closing?Integer.bitCount(mask&63):flow)/6.);
        energy=(.69+.31*supply)*min(1,remain*2.4)*(reduced?.82:1);
        // 'pixel' is the world width of a screen pixel at the rift, including FOV/zoom.
        width=min(1.12,max(.395,1.34*pixel))*sqrt(retract);
        int active=0;
        for(int i=0;i<RiftControl.SOCKETS;i++) if ((mask&(1<<i))!=0) {
            depth[i]=RiftControl.x(i,rotation)*vx+RiftControl.z(i,rotation)*vz;
            int j=active++;
            while(j>0 && depth[order[j-1]]>depth[i]) { order[j]=order[j-1]; j--; }
            order[j]=i;
        }
        for(int j=0;j<active;j++) {
            slot=order[j]; fore=depth[slot]>=0;
            route(rotation,t,loss,remain,retract,open,supply,reduced,closing);
            if (!fore) split=count;
        }
        for(int i=0;i<count;i++) if(paths[i].n>1) paths[i].face(vx,vy,vz);
    }

    private void route(int rotation,double t,double loss,double extent,double retract,double open,
                       double supply,boolean reduced,boolean closing) {
        double sx=RiftControl.x(slot,rotation),sz=RiftControl.z(slot,rotation);
        int dx=abs(sx)>abs(sz)?(int)signum(sx):0,dz=dx==0?(int)signum(sz):0;
        double phase=t*(.088+.045*supply)+slot*1.63;
        double drift=loss*loss*(.76*sin(phase*.83+slot)+.53*sin(phase*1.57-slot));
        gain=energy*(.94+(reduced?.018:.06)*sin(phase+drift))*(1-(reduced?.04:.16)*abs(drift));
        double x=sx*retract,z=sz*retract;
        if(!closing) {
            // The original four open channels between the stabilizer's petals.
            for(int a=-1;a<=1;a+=2) for(int b=-1;b<=1;b+=2) {
                double u=x+a*dz*2.32,v=z+a*dx*2.32,y=b*2.32;
                Path feed=path(FEED,b,detail==0?.53:.44,.86);
                feed.point(u+dx*10,y,v+dz*10);
                feed.point(u+dx*3,y,v+dz*3);
                feed.point(x,0,z);
            }
        }
        double theta=atan2(sz,sx),bend=theta+.115+.019*drift;
        double radius=(8+4.35*RiftControl.breadth(loss))*retract;
        double height=RiftControl.height(loss)*extent;
        double jaw=height*(.415+.004*drift);
        double ex=radius*cos(bend),ez=radius*sin(bend);
        int steps=detail==0?7:detail==1?11:17, sectors=detail==0?3:detail==1?5:8;
        spark(FOCUS,0,x,0,z,2.9,1);
        for(int sign=-1;sign<=1;sign+=2) {
            Path arm=path(ARM,sign,1,1);
            for(int i=0;i<=steps;i++) {
                double f=i/(double)steps,g=1-f;
                double a=g*g*(g+3*f*.755),b=3*g*f*f,c=f*f*f;
                arm.point(a*x+b*(x*.585+ex*.09)+c*ex,sign*jaw*(.21*g*g*f+1.08*b+c),
                    a*z+b*(z*.585+ez*.09)+c*ez);
            }
            // Each sector ends before the next socket's bisector, even under maximum jitter.
            Path cuff=path(CUFF,sign,1.12,1);
            for(int i=-sectors;i<=sectors;i++) {
                double turn=.439*i/sectors;
                cuff.point(radius*cos(bend+turn),sign*jaw,radius*sin(bend+turn));
            }
            // Follow the irregular rotating spine where the talon meets the dark body.
            int row=48+sign*(int)round(32*extent);
            double angle=toRadians(RiftControl.angle(t)),scale=RiftControl.breadth(loss);
            double axis=RiftControl.axis(row,t)*scale;
            double tip=.38*RiftControl.width(row,t,open)*scale;
            Path grip=path(GRIP,sign,.62,.89);
            grip.point(ex,sign*jaw,ez);
            grip.point(.73*ex,sign*jaw,.73*ez);
            grip.point(.53*ex,sign*jaw*.9,.53*ez);
            grip.point(cos(angle)*axis+cos(theta)*tip,sign*height/3,-sin(angle)*axis+sin(theta)*tip);
            spark(NODE,sign,ex,sign*jaw,ez,1.55,1);
            if(!closing && detail!=0 && !reduced) {
                double q=phase*.132+drift*.032+sign*.16;
                double u=(q-floor(q))*steps;
                int i=min(steps-1,(int)u); double f=u-i;
                spark(NODE,sign,arm.x[i]*(1-f)+arm.x[i+1]*f,arm.y[i]*(1-f)+arm.y[i+1]*f,
                      arm.z[i]*(1-f)+arm.z[i+1]*f,1.72,.92*sin(PI*u/steps));
            }
        }
    }
}
