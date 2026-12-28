package com.erul.industry;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.*;
import net.minecraft.util.ResourceLocation;
import static com.erul.industry.PulseTiming.*;

/** One envelope per batch, with explicit distance gain instead of a 16-block cutoff. */
final class PulseAudio {
    private static final String[] KEYS={"collapse","impact","shear0","shear1","split","shear2","peel","strain","breach","stress","shatter"};
    private static final float[] GAIN={.52f,.86f,.44f,.38f,.41f,.46f,.49f,.55f,.58f,.64f,.89f};
    private final List<Voice> voices=new ArrayList<>();
    private int last=-1,scan=-1;
    private Voice bed;
    private int previous=-1,drop,previousClose;
    private boolean mapped;
    private float envelope;
    void fade(){
        envelope*=.67f;
        for(Voice v:voices)v.fade();
    }
    boolean quiet(){
        for(Voice v:voices)if(v.gain>.002f)return false;
        return true;
    }
    private final class Voice extends MovingSound {
        final String key;float gain;int ticks,checks;
        Voice(String k,float g,boolean loop){
            super(new ResourceLocation("erulindustry","pulse."+k));
            key=k;gain=g;field_147659_g=loop;
            // Position the emitter one metre along the source vector for OpenAL panning.
        }
        public void func_73660_a(){ticks++;}
        void fade(){
            gain*=.67f;
            field_147662_b*=.67f;
        }
        void move(PulseSignal s,double dist){
            net.minecraft.entity.player.EntityPlayer p=Minecraft.func_71410_x().field_71439_g;
            double k=1/Math.max(1,dist);
            field_147660_d=(float)(p.field_70165_t+(s.x+.5-p.field_70165_t)*k);
            field_147661_e=(float)(p.field_70163_u+(s.y+.5-p.field_70163_u)*k);
            field_147658_f=(float)(p.field_70161_v+(s.z+.5-p.field_70161_v)*k);
            double range=key.equals("void")?126:232;
            field_147662_b=gain*(float)Math.max(0,(1-dist/range)/(1+dist*dist/24000));
            if(key.equals("charge"))field_147663_c+=.22f*((s.phase==PulseTile.SHOT?1.28f:.78f+.00005f*s.progress)-field_147663_c);
        }
        void lowerPitch(){field_147663_c=.58f;}
        void stop(){field_147668_j=true;handler().func_147683_b(this);}
    }
    private static SoundHandler handler(){return Minecraft.func_71410_x().func_147118_V();}
    void stop(){for(Voice a:voices)a.stop();voices.clear();bed=null;}
    private Voice play(PulseSignal s,double d,String k,float gain,boolean loop){
        Voice a=new Voice(k,gain,loop);a.move(s,d);voices.add(a);handler().func_147682_a(a);return a;
    }
    void update(PulseSignal s,double d){
        for(Iterator<Voice> it=voices.iterator();it.hasNext();){
            Voice a=it.next();
            if(++a.checks%20==0 && !handler().func_147692_c(a)){
                if(a==bed)bed=null;
                it.remove();
            }else if(a!=bed)a.move(s,d);
        }
        boolean shot=s.phase==PulseTile.SHOT;
        if(s.phase==PulseTile.MAPPED && previous==PulseTile.SURVEY && !mapped){
            mapped=true;
            play(s,d,"mapped",.54f,false);
        }
        previous=s.phase;
        if(s.closing>0 && s.closing<=4 && previousClose==0)play(s,d,"collapse",.42f,false);
        if(previousClose>0 && previousClose<78 && s.closing>=78 && s.closing<=82){
            Voice echo=play(s,d,"impact",.34f,false);
            echo.lowerPitch();
        }
        previousClose=s.closing;
        boolean ambience=shot && s.age>=AFTER;
        boolean audible=d<124 && s.closing<68 && s.progress<RiftLedger.LIMIT;
        boolean charge=s.phase==PulseTile.CHARGE && s.flow>0;
        drop=charge?0:Math.min(drop+1,40);
        float target=charge?(float)(.2+.000023*s.progress):s.phase==PulseTile.READY?.235f:
            s.phase==PulseTile.CHARGE && drop<=7?envelope:0;
        if(shot && s.age<QUIET && bed!=null)
            target=.23f*Math.max(0,1-s.age/26f);
        if(ambience && audible)target=.18f*Math.min(1,(68-s.closing)/32f);
        envelope+=(target-envelope)*(target>envelope?.18f:.21f);
        String loop=ambience?"void":"charge";
        if(bed!=null && (!loop.equals(bed.key)||envelope<.004f||shot && !ambience && s.age>=QUIET)){
            bed.stop();voices.remove(bed);bed=null;envelope=0;
        }
        if(bed==null && target>0 && envelope>.004f && Minecraft.func_71410_x().field_71474_y.func_151438_a(SoundCategory.MASTER)>0 && Minecraft.func_71410_x().field_71474_y.func_151438_a(SoundCategory.BLOCKS)>0)
            bed=play(s,d,loop,envelope,true);
        if(bed!=null){bed.gain=envelope;bed.move(s,d);}
        if(s.phase==PulseTile.SURVEY && s.flow>0 && s.age/40>scan){
            scan=s.age/40;play(s,d,"sweep",.47f,false);
        }
        if(!shot)return;
        if(last<0)last=s.age<=1?-1:s.age;
        for(int i=0;i<CUES.length;i++)if(last<CUES[i]&&s.age>=CUES[i]&&s.age-CUES[i]<=4)
            play(s,d,KEYS[i],GAIN[i],false);
        last=Math.max(last,s.age);
    }
}
