package com.erul.industry;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GLContext;
import static org.lwjgl.opengl.EXTTextureFilterAnisotropic.*;
import static org.lwjgl.opengl.GL14.GL_TEXTURE_LOD_BIAS;
import static java.lang.Math.*;
import static org.lwjgl.opengl.GL11.*;

/** World-space model. Every branch forks in 3D, with a tapered, faceted cross section. */
public final class EdenRenderer {
    // The GT tile can be culled behind the camera while the camera is inside
    // the chamber. Draw only missed tiles, preserving the normal pre-glass pass.
    private static final java.util.WeakHashMap<EdenTile,Boolean> visible=new java.util.WeakHashMap<>();
    static void track(EdenTile e){visible.put(e,false);}
    @cpw.mods.fml.common.eventhandler.SubscribeEvent
    public void begin(cpw.mods.fml.common.gameevent.TickEvent.RenderTickEvent e){
        if(e.phase==cpw.mods.fml.common.gameevent.TickEvent.Phase.START)visible.replaceAll((tile,drawn)->false);
    }
    @cpw.mods.fml.common.eventhandler.SubscribeEvent
    public void missed(net.minecraftforge.client.event.RenderWorldLastEvent event){
        FaultOverlay.render();
        for(java.util.Map.Entry<EdenTile,Boolean> entry:visible.entrySet()){
            EdenTile tile=entry.getKey();
            if(tile==null || !tile.isValid())continue;
            IGregTechTileEntity b=tile.getBaseMetaTileEntity();
            if(b==null || b.getWorld()!=net.minecraft.client.Minecraft.func_71410_x().field_71441_e)continue;
            double x=b.getXCoord()-net.minecraft.client.renderer.entity.RenderManager.field_78725_b;
            double y=b.getYCoord()-net.minecraft.client.renderer.entity.RenderManager.field_78726_c;
            double z=b.getZCoord()-net.minecraft.client.renderer.entity.RenderManager.field_78723_d;
            if(x*x+y*y+z*z>=tile.getMaxRenderDistanceSquared())continue;
            if(x*x+y*y+z*z<48*48)markers(b,x,y,z);
            if((tile.visual&7)==0)continue;
            if(!entry.getValue())render(tile,x,y,z,event.partialTicks);
            // Above the dome, the sigil must be drawn after translucent glass.
            // Keep depth testing so the seal never shows through solid blocks.
            if((tile.visual>>5)>0)draw(tile,x,y,z,event.partialTicks,true);
        }
    }
    // A decal also marks existing platinum decks. Leave the slot visible until the
    // mount is occupied, independent of the seed and the structure's current state.
    private static void markers(IGregTechTileEntity b,double x,double y,double z){
        ForgeDirection f=b.getFrontFacing();
        if(f.offsetY!=0 || f==ForgeDirection.UNKNOWN)return;
        net.minecraft.world.World world=b.getWorld();
        glPushAttrib(GL_ENABLE_BIT|GL_CURRENT_BIT|GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        try{
            glDisable(GL_TEXTURE_2D);glDisable(GL_LIGHTING);glDisable(GL_CULL_FACE);
            glDisable(GL_ALPHA_TEST);glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
            glDepthMask(false);
            for(int i=0;i<4;i++){
                ForgeDirection side=EdenModule.outward(f,i);
                int dx=f.offsetX*EdenModule.distance(i)+side.offsetX*EdenModule.SIDE;
                int dz=f.offsetZ*EdenModule.distance(i)+side.offsetZ*EdenModule.SIDE;
                int u=b.getXCoord()+dx,h=b.getYCoord(),v=b.getZCoord()+dz;
                if(!world.func_72899_e(u,h,v) || !world.func_147437_c(u,h,v))continue;
                net.minecraft.block.Block block=world.func_147439_a(u,h-1,v);
                if(block!=MatrixBlocks.FRAME && !gregtech.api.casing.Casings.DimensionalInjectionCasing.matches(
                        block,world.func_72805_g(u,h-1,v)))continue;
                glPushMatrix();
                glTranslated(x+dx+.5,y+.012,z+dz+.5);
                glRotated(toDegrees(atan2(side.offsetX,side.offsetZ)),0,1,0);
                glRotated(90,1,0,0);
                glBegin(GL_QUADS);
                color(0x230e10,1,.89);line(-.47,0,.47,0,.47);
                color(0xff8b05,1,1);
                for(int k=-1;k<=1;k+=2)for(int n=-1;n<=1;n+=2){
                    line(.20*k,.419*n,.454*k,.419*n,.035);
                    line(.419*k,.20*n,.419*k,.435*n,.035);
                }
                for(int k=0;k<2;k++){
                    color(k==0?0xff8200:0xffe093,1,1);
                    double a=.25-k*.255;
                    line(-.273,a,.02,a-.18,.048);
                    line(.273,a,-.02,a-.18,.048);
                }
                glEnd();glPopMatrix();
            }
        }finally{glPopAttrib();}
    }
    private static void line(double x,double y,double u,double v,double width){
        double l=hypot(u-x,v-y),a=(y-v)*width/l,b=(u-x)*width/l;
        glVertex3d(x+a,y+b,0);glVertex3d(x-a,y-b,0);
        glVertex3d(u-a,v-b,0);glVertex3d(u+a,v+b,0);
    }
    private static final double TAU=PI*2;
    private static final double[] C=new double[9],S=new double[9];
    static {for(int i=0;i<=8;i++){C[i]=cos(i*PI/4);S[i]=sin(i*PI/4);}}
    private static void color(int c,double brightness,double alpha){
        glColor4d((c>>16)*brightness/255,((c>>8)&255)*brightness/255,(c&255)*brightness/255,alpha);
    }
    private static final net.minecraft.util.ResourceLocation SKIN=new net.minecraft.util.ResourceLocation("erulindustry","textures/model/eden.png");
    private static void uv(P p,double x,double y){glTexCoord2d(x,y);p.put();}
    private static void tube(double x,double y,double z,double X,double Y,double Z,double r,double end,int tint){
        double dx=X-x,dy=Y-y,dz=Z-z,h=sqrt(dx*dx+dz*dz),len=sqrt(h*h+dy*dy);
        if(len<.0001)return;
        double ux=h==0?1:dz/h,uz=h==0?0:-dx/h,vx=dy*uz/len,vy=h/len,vz=-dy*ux/len;
        double a=ux,b=0,c=uz;
        for(int i=1;i<=8;i++){
            double u=ux*C[i]+vx*S[i],v=vy*S[i],w=uz*C[i]+vz*S[i];
            color(tint,.92+.21*v+.18*u-.13*w,1);
            double lo=(i-1)/8.,hi=i/8.,top=min(.748,len*.35+.2);
            glTexCoord2d(lo,0);glVertex3d(x+a*r,y+b*r,z+c*r);glTexCoord2d(hi,0);glVertex3d(x+u*r,y+v*r,z+w*r);
            glTexCoord2d(hi,top);glVertex3d(X+u*end,Y+v*end,Z+w*end);glTexCoord2d(lo,top);glVertex3d(X+a*end,Y+b*end,Z+c*end);
            a=u;b=v;c=w;
        }
    }
    private static void ring(double x,double y,double z,double r,double width,int count){
        double a=r,b=0;
        for(int i=1;i<=count;i++){
            double u=r*cos(TAU*i/count),v=r*sin(TAU*i/count),q=1-width/r;
            glVertex3d(x+a,y+b,z);glVertex3d(x+u,y+v,z);
            glVertex3d(x+u*q,y+v*q,z);glVertex3d(x+a*q,y+b*q,z);
            a=u;b=v;
        }
    }
    static final double[][] nodes={{0,8},{-3,5},{3,5},{-5,1},{5,1},{0,0},{-4,-4},{4,-4},{0,-5},{0,-8}};
    static final int[][] links={{0,1},{0,2},{0,5},{1,2},{1,3},{2,4},{1,5},{2,5},{3,4},{3,5},{4,5},
        {3,6},{4,7},{5,6},{5,7},{5,8},{6,7},{6,8},{7,8},{6,9},{7,9},{8,9}};
    private static final String[] names={"heart","vine","rim","root","bind","crown","chain","oath","altar","orb"};
    private static final net.minecraft.util.ResourceLocation[] SEALS=new net.minecraft.util.ResourceLocation[names.length];
    static {for(int i=0;i<names.length;i++)SEALS[i]=new net.minecraft.util.ResourceLocation("erulindustry","textures/model/seal_"+names[i]+".png");}
    private static void layer(int index,double rotation,double light){
        net.minecraft.client.Minecraft.func_71410_x().func_110434_K().func_110577_a(SEALS[index]);
        // Initialise each newly loaded texture once, including after a resource pack reload.
        if(glGetTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER)!=GL_LINEAR_MIPMAP_LINEAR){
            glTexParameteri(GL_TEXTURE_2D,org.lwjgl.opengl.GL12.GL_TEXTURE_MAX_LEVEL,7);
            org.lwjgl.opengl.GL30.glGenerateMipmap(GL_TEXTURE_2D);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
            // Only these standalone seals use the sharper footprint. Keep the
            // ordinary trilinear chain on hardware without anisotropic filtering.
            if(GLContext.getCapabilities().GL_EXT_texture_filter_anisotropic){
                float maxAniso=glGetFloat(GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT);
                glTexParameterf(GL_TEXTURE_2D,GL_TEXTURE_MAX_ANISOTROPY_EXT,Math.min(16.0f,maxAniso));
                glTexParameterf(GL_TEXTURE_2D,GL_TEXTURE_LOD_BIAS,-.5f);
            }
        }
        glPushMatrix();glRotated(rotation,0,0,1);
        glColor4d(light,light,light,1);
        glBegin(GL_QUADS);
        glTexCoord2d(0,0);glVertex3d(-1024,1024,0);
        glTexCoord2d(1,0);glVertex3d(1024,1024,0);
        glTexCoord2d(1,1);glVertex3d(1024,-1024,0);
        glTexCoord2d(0,1);glVertex3d(-1024,-1024,0);
        glEnd();glPopMatrix();
    }
    private static void plane(int id,double height,double radius,double angle,double light){
        glPushMatrix();
        glTranslated(0,height,0);glRotated(90,1,0,0);
        glScaled(radius/1024,radius/1024,radius/1024);
        layer(id,angle,light);
        glPopMatrix();
    }
    // World units, shared by the two rituals. Lower planes are open annuli.
    static void ritual(double t,boolean matrix,boolean dark,boolean loss,int load){
        double wave=sin(.081*t),speed=loss?.75:dark?.37:.135,turn=t*speed;
        double bottom=(matrix?9.6:42.5)+.16*wave,mid=(matrix?14:49.5)+.18*cos(t*.057);
        double main=(matrix?18.5:57.5)+.13*sin(.066*t),top=(matrix?23:63.5)+.23*cos(.092*t);
        double pulse=loss?.5+.47*sin(t*.59):.94+.055*wave;
        double factor=loss?.88+.12*cos(.24*t):1;
        double r=(matrix?18:24)*factor;
        glEnable(GL_TEXTURE_2D);
        plane(matrix?6:3,bottom,(matrix?19:27)*factor,turn*.63,.97);
        plane(matrix?7:4,mid,(matrix?22:30)*factor,-turn*1.16,pulse);
        if(matrix)plane(8,main,r,turn,.97);
        else{
            plane(0,main,r,0,pulse);
            plane(1,main+.035,r,-turn*.78,1);
            plane(2,main+.06,r,turn,1);
        }
        plane(matrix?9:5,top,(matrix?10:14)*factor,turn*2.3,pulse);
        glDisable(GL_TEXTURE_2D);
        if(matrix)return;
        glPushMatrix();glTranslated(0,main+.09,0);glRotated(90,1,0,0);glScaled(r/1024,r/1024,r/1024);
        double time=t;
        glBegin(GL_QUADS);
        for(int[] e:links){
            double u=(time*(dark?.018:.009)+e[0]*.39+e[1]*.12)%1;
            int[] a=ANCHORS[e[0]],b=ANCHORS[e[1]];
            double x=a[0]+(b[0]-a[0])*u,y=-a[1]-(b[1]-a[1])*u;
            color(0xff0611,1,.29);ring(x,y,0,15,15,16);
            color(0xff3034,1,1);ring(x,y,0,7,7,16);
        }
        glEnd();glPopMatrix();
    }
    private static final int[][] ANCHORS={{0,386},{-149,247},{149,247},{-238,48},{238,48},{0,0},{-182,-193},{182,-193},{0,-250},{0,-386}};
    // Geometry is shared by all control rooms. Only pulses, fruit and the seal change each frame.
    private static final int[] models=new int[14];
    private static final int[] brass={0x8d4525,0xbd7134,0xe39a38,0xe6b654,0xffd981,0xffedb9};
    private static final int[] garnet={0x4b0c29,0x78182e,0xa51a35,0xca1f35,0xf44038,0xff9453};
    private static final class P {
        final double x,y,z;
        P(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
        P offset(double angle,double length,double rise){
            return new P(x+cos(angle)*length,y+rise,z+sin(angle)*length);
        }
        P mix(P other,double f){return new P(x+(other.x-x)*f,y+(other.y-y)*f,z+(other.z-z)*f);}
        void put(){glVertex3d(x,y,z);}
    }
    private static void shaft(P p,P q,double r,double s,int tint){
        tube(p.x,p.y,p.z,q.x,q.y,q.z,r,s,tint);
    }
    private static void leaf(P stem,double angle,double length,double pitch,int tint){
        P tip=stem.offset(angle,length,pitch);
        P spine=stem.mix(tip,.44).offset(angle,0,length*.17);
        P mid=stem.mix(tip,.53);
        P left=mid.offset(angle+PI/2,length*.27,0),right=mid.offset(angle-PI/2,length*.24,0);
        color(tint,1.12,1);uv(stem,0,.875);uv(left,.5,.758);uv(tip,1,.875);uv(spine,.45,.875);
        color(tint,.8,1);uv(stem,0,.875);uv(spine,.45,.875);uv(tip,1,.875);uv(right,.5,.99);
    }
    private static void spray(P p,double angle,java.util.Random rng,boolean dark,int age){
        int[] palette=dark?garnet:brass;
        for(int k=0;k<4+age/2;k++){
            double a=angle+k*2.4+rng.nextDouble()*.6;
            double d=.3+rng.nextDouble()*.79;
            P twig=p.offset(a,d,rng.nextDouble()*.85-.27);
            shaft(p,twig,.073,.021,0x783d37);
            for(int i=-2;i<=2;i++){
                double n=a+i*.77;
                P base=twig.mix(p,abs(i)*.18);
                leaf(base,n,.4+rng.nextDouble()*.55,rng.nextDouble()*.86-.42,
                    palette[min(5,rng.nextInt(4)+(i==0?2:0))]);
            }
        }
    }
    private static P spine(double h){
        return new P(.92*sin(h*.39)-.29*sin(h*.81),h,.77*sin(h*.48+.7));
    }
    private static P fork(int i){
        double a=i*2.39996,h=7.6+i*.59;
        return spine(h).offset(a-.46,2.65,1.93).offset(a+.09,2.85,1.3+sin(i)*.64);
    }
    // A low continuous ridge, with the bottom edge embedded below the pool floor (y=.633).
    private static void ridge(P p,P q,double w,double end,double height,double heightEnd,int iron,int red,int light){
        double a=atan2(q.z-p.z,q.x-p.x)+PI/2;
        P left=p.offset(a,-w,-.34),right=q.offset(a,-end,-.34);
        for(int i=1;i<=8;i++){
            double k=i*PI/8,h=pow(sin(k),1.7),u=-cos(k);
            P l=p.offset(a,w*u,h*height-.34*(1-h)),r=q.offset(a,end*u,h*heightEnd-.34*(1-h));
            color(i==3||i==6?red:iron,.8+.11*i,1);
            uv(left,(i-1)/8.,0);uv(right,(i-1)/8.,.749);uv(r,i/8.,.749);uv(l,i/8.,0);
            left=l;right=r;
        }
        P top=p.offset(a,0,height),tip=q.offset(a,0,heightEnd);
        shaft(top,tip,w*.064,end*.063,light);
    }
    private static void roots(int form,int iron,int red,int light){
        for(int i=0;i<5+form;i++){
            java.util.Random r=new java.util.Random(783+i*63);
            double a=i*2.39996+r.nextDouble()*.6, bend=r.nextDouble()*1.8-.9;
            double length=(3.65+1.15*form)*(.69+.31*r.nextDouble());
            double width=(.63+.116*form)*(.7+.39*r.nextDouble());
            P p=new P(0,.63,.54);
            double w=width*1.5,h=(1.45+.42*form)*(.8+.45*r.nextDouble());
            for(int k=1;k<=10;k++){
                double t=k*.1,b=a+bend*sin(t*4)+.22*sin(i+k*1.9);
                P q=p.offset(b,length*.1,k==10?-.32:0);
                double end=width*pow(1-t,1.22)+.018;
                double nh=h*(k<=3?.62:.84)+.038*sin(k+i);
                if(k==10)nh=0;
                ridge(p,q,w,end,h,nh,iron,red,light);
                if(k==3 || k==5 || k==7){
                    P f=q;
                    double dir=b+((k+i*3)%4<2?1:-1)*(1+r.nextDouble()*.55);
                    for(int n=0;n<5;n++){
                        P g=f.offset(dir+.56*sin(n+i),length*.067,n==4?-.31:0);
                        ridge(f,g,end*(5-n)*.111,end*(4-n)*.111,nh*(5-n)*.13,nh*(4-n)*.13,red,iron,light);
                        f=g;
                    }
                }
                p=q;w=end;h=nh;
            }
        }
    }
    private static final int[] HEIGHT={4,7,10,13,16,18,19};
    private static final int[] BOUGHS={0,0,3,7,11,14,16};
    private static void sculpt(int stage,boolean dark){
        java.util.Random rng=new java.util.Random(31892);
        int iron=dark?0x6d1a40:0x72475a,red=dark?0xe92346:0xc94b43;
        int glow=dark?0xff5465:0xffcd73;
        double thick=.33+stage*.112;
        int height=HEIGHT[stage];
        glBegin(GL_QUADS);
        roots(stage,iron,red,glow);
        for(int k=0;k<height;k++){
            double r=thick*(1.73-1.27*k/height+.96*exp(-k*.51));
            shaft(spine(k),spine(k+1),r,r*.89,iron);
            for(int i=0;i<6+stage;i++){
                double a=i*2.39996+k*.22+.19*sin(i+k*.41),b=a+.22;
                P p=spine(k).offset(a,r*.91,0),q=spine(k+1).offset(b,r*.83,0);
                shaft(p,q,r*.44,r*.4,i%3==0?red:iron);
                shaft(p.offset(a,r*.39,0),q.offset(b,r*.36,0),r*.093,r*.088,i%2==0?0xce7449:red);
                if(i%2==1)shaft(p.offset(a,r*.47,0),q.offset(b,r*.44,0),.056,.048,glow);
            }
        }
        if(stage<=2)for(int i=0;i<4+stage*2;i++){
            double a=i*2.4;
            P start=spine(height-1-i%3),tip=start.offset(a,1+stage*.4,1.15+.53*sin(i));
            shaft(start,tip,.31,.062,red);
            spray(tip,a,rng,dark,stage);
        }
        // Staggered primary boughs, forked secondary limbs and hammered metal sprays.
        for(int i=0;i<BOUGHS[stage];i++){
            double a=i*2.39996,h=7.6+i*.59;
            P p=spine(h),q=p.offset(a-.46,2.65,1.93),elbow=fork(i);
            shaft(p,q,1.04,.66,iron);shaft(q,elbow,.7,.45,iron);
            shaft(q.offset(a,.39,.37),elbow.offset(a,.26,.33),.11,.075,red);
            shaft(q.offset(a,.4,.46),elbow.offset(a,.28,.39),.043,.03,glow);
            for(int k=-1;k<=1;k++){
                double b=a+k*.74+rng.nextDouble()*.25;
                P base=k==0?elbow:q.mix(elbow,.72);
                P knee=base.offset(b,1.47,1.12+rng.nextDouble());
                shaft(base,knee,.4,.22,red);
                for(int n=-1;n<=1;n++){
                    P twig=knee.offset(b+n*.65,1.32,.46+1.06*rng.nextDouble());
                    shaft(knee,twig,.23,.071,iron);
                    if(stage>=4 || n==0)spray(twig,b,rng,dark,stage);
                }
            }
        }
        for(int i=0;i<2+stage*2;i++){
            double a=2.4*i;
            P joint=spine(height-.6).offset(a,1.7,2.9);
            P tip=joint.offset(a+.3,1.7,1.4+sin(i));
            shaft(spine(height-.6),joint,.6,.26,iron);shaft(joint,tip,.3,.05,red);
            spray(tip,a,rng,dark,stage);spray(joint,a,rng,dark,stage);
        }
        glEnd();
    }
    private static void tree(double t,int stage,boolean dark,boolean loss){
        glPushMatrix();
        glEnable(GL_TEXTURE_2D);
        net.minecraft.client.Minecraft.func_71410_x().func_110434_K().func_110577_a(SKIN);
        int slot=stage+(dark?7:0);
        if(models[slot]==0){
            int id=glGenLists(1);
            if(id!=0){
                glNewList(id,GL_COMPILE);sculpt(stage,dark);glEndList();
                models[slot]=id;
            }
        }
        if(models[slot]==0)sculpt(stage,dark);else glCallList(models[slot]);
        glDisable(GL_TEXTURE_2D);
        int gold=dark?0xff4233:0xffcf67;
        glBegin(GL_QUADS);
        if(stage>=4)for(int i=0;i<BOUGHS[stage];i+=stage==4?3:stage==5?2:1){
            double a=i*2.39996;
            P root=fork(i),fruit=root.offset(a,.23,-1.3-.56*cos(i));
            double pulse=.52+.074*sin(t*(dark?.34:.08)+i);
            if(loss)pulse*=.34+.66*abs(sin(.25*t+i));
            shaft(root,fruit,.09,.1,0x91643a);
            P bottom=fruit.offset(0,0,-1.62);
            for(int j=0;j<6;j++){
                double l=j*PI/6;
                shaft(fruit.mix(bottom,j/6.),fruit.mix(bottom,(j+1)/6.),pulse*sin(l),pulse*sin(l+PI/6),
                    j==2||j==3?gold:0xa73632);
                P rail=fruit.mix(bottom,.51).offset(l*2,pulse+.072,0);
                shaft(fruit,rail,.048,.033,0xffdb86);shaft(rail,bottom,.033,.045,0x97653c);
            }
            for(int j=0;j<3;j++){
                double h=(j*.66+t*(dark?.06:.018)+i)%2;
                P drop=bottom.offset(a,h*.08,-h);
                shaft(drop,drop.offset(a,.01,-.18),.044,.002,gold);
            }
        }
        glEnd();glPopMatrix();
    }
    static void render(EdenTile e,double x,double y,double z,float partial){
        visible.put(e,true);
        draw(e,x,y,z,partial,false);
    }
    private static void draw(EdenTile e,double x,double y,double z,float partial,boolean seal){

            IGregTechTileEntity b=e.getBaseMetaTileEntity();
            ForgeDirection f=b.getFrontFacing();
            x+=.5-EdenShape.HEART*f.offsetX;
            z+=.5-EdenShape.HEART*f.offsetZ;
            double t=b.getWorld().func_82737_E()%360000+partial;
            boolean dark=(e.visual&8)!=0,loss=(e.visual&16)!=0;
            int load=e.visual>>5;
            glPushAttrib(GL_TEXTURE_BIT|GL_ENABLE_BIT|GL_CURRENT_BIT|GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
            glPushMatrix();
            try{
                glTranslated(x,y-EdenShape.DECK,z);glRotated(toDegrees(atan2(-f.offsetX,-f.offsetZ)),0,1,0);
            if(!seal)glScaled(19.0/12,1.58,19.0/12);
                glDisable(GL_TEXTURE_2D);glDisable(GL_LIGHTING);glDisable(GL_CULL_FACE);
                glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
                glDisable(GL_ALPHA_TEST);glDepthMask(true);
                if(seal){
                    glDepthMask(false);
                    ritual(t,false,dark,loss,load);
                    return;
                }
                tree(t,(e.visual&7)-1,dark,loss);
                glDepthMask(false);
                int light=dark?0xff183e:0xffdc81;
                glBegin(GL_QUADS);
                color(light,1,loss?.23:dark?.085:.045);
                for(int i=0;i<48;i++){
                    double a=i*TAU/48,u=(i+1)*TAU/48;
                    for(int k=0;k<4;k++){
                        double angle=k==0||k==3?a:u;
                        glVertex3d(cos(angle)*11.35,k<2?1.07:25.6,sin(angle)*11.35);
                    }
                }
                for(int i=0;i<78;i++){
                    double a=i*2.4+.025*sin(t*.07+i),r=3+i%17*.47,h=1.2+(i*5.17+t*(dark?.086:.033))%24;
                    color(light,1,.62);
                    ring(cos(a)*r,h,sin(a)*r,.05+.034*(i%4),.03,8);
                }
                glEnd();
                glRotated(90,1,0,0);glBegin(GL_QUADS);
                color(light,1,.26);ring(0,0,-.64,11.3,.1,96);
                if(load>0){
                    color(light,1,loss?.55+.35*sin(t*.77):.7);
                    ring(0,0,-22.8,16.4,.11,112);ring(0,0,-22.35,16.5,.05,112);
                    for(int i=0;i<16;i++)ring(0,0,-26+i*.19,.8+i*.19,.042,48);
                }
                glEnd();
            }finally{glPopMatrix();glPopAttrib();}
    }
}
