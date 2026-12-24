package com.toin.piratesableseas.client.giants;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.event.SeaMood;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** What the events of the sea look and sound like from here: fog, ice, light in the water, a column up to the clouds. */
public final class SeaMoods {
    private static final RandomSource R=RandomSource.create();
    private static final class Live { SeaMood m; float k,near; int left,age; double x,y,z,ox,oy,oz; final List<float[]> bits=new ArrayList<>(); }
    private static final Map<Integer,Live> ALL=new LinkedHashMap<>();
    /** Strength of each here and now, 0 to 1. */
    private static final float[] here=new float[SeaMood.Kind.values().length];
    private static int time;
    private SeaMoods() {}

    static void show(SeaMood m) {
        var l=ALL.get(m.id());
        if(m.left()<=0) { if(l!=null) l.left=0; return; }
        if(l==null) { ALL.put(m.id(),l=new Live()); l.x=l.ox=m.centre().x; l.y=l.oy=m.centre().y; l.z=l.oz=m.centre().z; }
        l.m=m;
        l.left=Math.min(m.left(),45);
    }
    static void clear() { ALL.clear(); Arrays.fill(here,0); }
    public static float of(SeaMood.Kind kind) { return here[kind.ordinal()]; }

    // ------------------------------------------------------------ hooks of the ocean
    /** The sea in milk: every vertex lit from below. */
    public static int light(int light) { float k=of(SeaMood.Kind.MILK); return k<=.01f?light:Math.max(light&0xffff,(int)(k*14)<<4)|light&0xffff0000; }
    public static int water(int rgb) {
        float k=of(SeaMood.Kind.MILK),s=of(SeaMood.Kind.SHADOW)*.75f,h=Math.max(of(SeaMood.Kind.HAIL),of(SeaMood.Kind.SPOUT))*.45f;
        if(k<=.01f && s<=.01f && h<=.01f) return rgb;
        rgb=mix(rgb,0x46545e,h);
        rgb=mix(rgb,0x05090f,s);
        return mix(rgb,0xb4fff2,k*.92f);
    }
    private static int mix(int a,int b,float k) {
        int o=0;
        for(int s=0;s<24;s+=8) { float x=a>>s&255,y=b>>s&255; o|=(int)(x+(y-x)*k)<<s; }
        return o;
    }

    static void tick(Minecraft mc) {
        time++;
        var level=mc.level;
        var eye=mc.gameRenderer.getMainCamera().getPosition();
        var now=new float[here.length];
        for(var it=ALL.values().iterator();it.hasNext();) {
            var l=it.next();
            l.age++;
            if(l.left>0) l.left--;
            float want=l.left>0?l.m.power():0;
            l.k+=Mth.clamp(want-l.k,-.02f,.02f);
            if(l.left<=0 && l.k<=.01f) { it.remove(); continue; }
            l.ox=l.x; l.oy=l.y; l.oz=l.z;
            // The middle moves on between two messages.
            var c=l.m.centre();
            l.x+=(c.x-l.x)*.08; l.y+=(c.y-l.y)*.08; l.z+=(c.z-l.z)*.08;
            double d=Math.hypot(eye.x-l.x,eye.z-l.z);
            l.near=(float)Mth.clamp(1-(d-l.m.radius()*.8)/(l.m.radius()*.5),0,1)*l.k;
            int i=l.m.kind().ordinal();
            now[i]=Math.max(now[i],l.near);
            if(l.near>.02f && level.dimensionType().hasSkyLight()) run(mc,level,l,eye);
        }
        for(int i=0;i<here.length;i++) here[i]+=(now[i]-here[i])*.12f;
    }
    private static void sound(ClientLevel level,Vec3 at,java.util.function.Supplier<net.minecraft.sounds.SoundEvent> s,float volume,float pitch) { level.playLocalSound(at.x,at.y,at.z,s.get(),SoundSource.WEATHER,volume,pitch,false); }

    private static void run(Minecraft mc,ClientLevel level,Live l,Vec3 eye) {
        float k=l.near;
        boolean under=mc.gameRenderer.getMainCamera().getFluidInCamera()==FogType.WATER;
        double sea=Waters.surface(level,eye.x,eye.z);
        switch(l.m.kind()) {
            case HAIL -> {
                if(under) return;
                var wind=l.m.way();
                int n=(int)(34*k);
                for(int i=0;i<n;i++) {
                    double a=R.nextDouble()*6.28,r=Math.sqrt(R.nextDouble())*30,x=eye.x+Math.cos(a)*r,z=eye.z+Math.sin(a)*r,fast=1.25+R.nextDouble()*.35;
                    var from=new Vec3(x,Math.max(eye.y,sea)+20+R.nextDouble()*6,z);
                    var way=new Vec3(wind.x,-1,wind.z).normalize().scale(fast);
                    double fall=(from.y-sea)/-way.y;
                    var to=from.add(way.scale(fall));
                    // Only the ones close enough to be seen landing look for what they land on.
                    boolean close=r<20;
                    if(close) { var hit=level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player)); if(hit.getType()!=HitResult.Type.MISS) to=hit.getLocation(); }
                    int life=Math.max(2,(int)(to.distanceTo(from)/fast));
                    SeaFx.stone(from,way,.07f+R.nextFloat()*.09f,life,to,close,to.y<sea+.4);
                }
                if(time%16==0) sound(level,eye.add(R.nextGaussian()*6,2,R.nextGaussian()*6),GiantSounds.HAIL,.75f*k,.9f+R.nextFloat()*.2f);
                if(time%70==0) sound(level,eye.add(0,8,0),GiantSounds.WIND,.7f*k,.8f);
            }
            case GHOST -> {
                if(!under) for(int i=0;i<2;i++) { double a=R.nextDouble()*6.28,r=8+R.nextDouble()*46,x=l.x+Math.cos(a)*r,z=l.z+Math.sin(a)*r; if(R.nextFloat()<k) SeaFx.mist(new Vec3(x,Waters.surface(level,x,z)+.8+R.nextDouble()*2,z),new Vec3(R.nextGaussian()*.02,.01,R.nextGaussian()*.02),3.4+R.nextDouble()*4,110,0x8fc9be,.34f*k); }
                if(time%3==0) { double a=R.nextDouble()*6.28,r=6+R.nextDouble()*24; SeaFx.ember(new Vec3(l.x+Math.cos(a)*r,l.y+1+R.nextDouble()*18,l.z+Math.sin(a)*r),new Vec3(R.nextGaussian()*.02,.03,R.nextGaussian()*.02),.22+R.nextDouble()*.2,60,0x7fffe0); }
                if(time%230==40) sound(level,new Vec3(l.x,l.y+10,l.z),GiantSounds.WHISPER,2.4f*k,.6f);
            }
            case SIRENS -> {
                if(under) return;
                for(int i=0;i<3;i++) { double a=R.nextDouble()*6.28,r=6+R.nextDouble()*38,x=eye.x+Math.cos(a)*r,z=eye.z+Math.sin(a)*r; if(R.nextFloat()<k*1.6f) SeaFx.mist(new Vec3(x,Waters.surface(level,x,z)+.5+R.nextDouble()*3,z),new Vec3(R.nextGaussian()*.02,.004,R.nextGaussian()*.02),4+R.nextDouble()*5,120,0xcfc4d6,.42f*k); }
                // Lights where the voices are.
                var w=l.m.way();
                if(l.m.power()>.6f) for(int i=0;i<3;i++) {
                    double b=Math.atan2(w.z,w.x)+(i-1)*.30+.05*Math.sin(time*.03+i*2),r=26+5*Math.sin(time*.021+i),x=eye.x+Math.cos(b)*r,z=eye.z+Math.sin(b)*r;
                    double y=Waters.surface(level,x,z)+1.6+.5*Math.sin(time*.07+i*2);
                    SeaFx.ember(new Vec3(x,y,z),Vec3.ZERO,1.5+.6*Math.sin(time*.18+i),5,0xffb0d8);
                    if(time%5==0) SeaFx.ember(new Vec3(x,y,z),new Vec3(R.nextGaussian()*.05,.05,R.nextGaussian()*.05),.25,40,0xffd8f0);
                }
            }
            case MILK -> {
                for(int i=0;i<(int)(9*k);i++) {
                    double a=R.nextDouble()*6.28,r=Math.sqrt(R.nextDouble())*46,x=eye.x+Math.cos(a)*r,z=eye.z+Math.sin(a)*r;
                    SeaFx.ember(new Vec3(x,Waters.surface(level,x,z)+.1,z),new Vec3(0,.012+R.nextDouble()*.03,0),.12+R.nextDouble()*.16,50+R.nextInt(40),R.nextInt(4)==0?0xffffff:0x8ffff0);
                }
                if(time%4==0) { double a=R.nextDouble()*6.28,r=10+R.nextDouble()*60,x=eye.x+Math.cos(a)*r,z=eye.z+Math.sin(a)*r; SeaFx.ember(new Vec3(x,Waters.surface(level,x,z)-.4,z),Vec3.ZERO,5+R.nextDouble()*6,46,0x2f8f86); }
                if(time%190==0) sound(level,eye.add(0,-2,0),GiantSounds.HUM,.5f*k,.5f);
            }
            case SPOUT -> {
                if(time%60==0) sound(level,new Vec3(l.x,eye.y,l.z),GiantSounds.WIND,3.2f*k,.62f);
                for(int i=0;i<3;i++) { double a=R.nextDouble()*6.28,r=4+R.nextDouble()*11; var p=new Vec3(l.x+Math.cos(a)*r,Waters.surface(level,l.x,l.z)+.5,l.z+Math.sin(a)*r); SeaFx.drop(p,new Vec3(-Math.sin(a)*.6,.35+R.nextDouble()*.5,Math.cos(a)*.6),.12+R.nextDouble()*.14,34,0xe6f4fa); }
            }
            case SHADOW -> {
                if(time%84==0) sound(level,eye.add(0,-10,0),GiantSounds.DRONE,1.1f*k,.4f);
                if(time%44==0) sound(level,eye,GiantSounds.HEART,.55f*k,.6f);
            }
            case ELMO -> { if(time%8==0) { double a=R.nextDouble()*6.28,r=R.nextDouble()*16; SeaFx.ember(new Vec3(l.x+Math.cos(a)*r,l.y+4+R.nextDouble()*22,l.z+Math.sin(a)*r),new Vec3(0,.03,0),.2,40,0xa8b8ff); } }
            case SHOAL -> {
                // Backs and tails breaking the surface, all turning together.
                for(int i=0;i<4;i++) {
                    double a=R.nextDouble()*6.28,r=Math.sqrt(R.nextDouble())*13,x=l.x+Math.cos(a)*r,z=l.z+Math.sin(a)*r,y=Waters.surface(level,x,z),h=time*.012;
                    SeaFx.ember(new Vec3(x,y+.05,z),Vec3.ZERO,.2+R.nextDouble()*.35,10+R.nextInt(10),0xffd24a);
                    if(R.nextInt(3)==0) SeaFx.fish(new Vec3(x,y,z),new Vec3(Math.cos(h+a*.2)*.17,.20+R.nextDouble()*.12,Math.sin(h+a*.2)*.17),.42+R.nextDouble()*.25,24+R.nextInt(8));
                }
            }
            case BOIL -> { if(time%2==0) { double a=R.nextDouble()*6.28,r=R.nextDouble()*17*k; SeaFx.ember(new Vec3(l.x+Math.cos(a)*r,l.y+.1,l.z+Math.sin(a)*r),new Vec3(0,.05,0),.5+R.nextDouble()*.9,26,0xff6a20); } }
            default -> {}
        }
    }

    // ------------------------------------------------------------ air
    private static float air() { return Math.max(Math.max(of(SeaMood.Kind.SIRENS),of(SeaMood.Kind.GHOST)*.8f),Math.max(of(SeaMood.Kind.HAIL)*.85f,Math.max(of(SeaMood.Kind.SHADOW)*.7f,of(SeaMood.Kind.SPOUT)*.55f))); }
    static void fog(ViewportEvent.RenderFog event) {
        if(event.getCamera().getFluidInCamera()!=FogType.NONE) return;
        float s=of(SeaMood.Kind.SIRENS),g=of(SeaMood.Kind.GHOST),h=of(SeaMood.Kind.HAIL),d=of(SeaMood.Kind.SHADOW),w=of(SeaMood.Kind.SPOUT);
        float far=event.getFarPlaneDistance(),want=far;
        want=Math.min(want,Mth.lerp(s,far,46));
        want=Math.min(want,Mth.lerp(g,far,125));
        want=Math.min(want,Mth.lerp(h,far,100));
        want=Math.min(want,Mth.lerp(d,far,150));
        want=Math.min(want,Mth.lerp(w,far,210));
        if(want>=far-1) return;
        float k=1-want/far;
        event.setFarPlaneDistance(want);
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(),Mth.lerp(k,event.getNearPlaneDistance(),want*.08f)));
        event.setCanceled(true);
    }
    static void tone(ViewportEvent.ComputeFogColor event) {
        if(event.getCamera().getFluidInCamera()!=FogType.NONE) return;
        var c=new float[]{event.getRed(),event.getGreen(),event.getBlue()};
        float light=Math.max(.16f,(c[0]+c[1]+c[2])/3);
        blend(c,of(SeaMood.Kind.SIRENS)*.8f,.80f*light+.10f,.72f*light+.08f,.86f*light+.12f);
        blend(c,of(SeaMood.Kind.GHOST)*.75f,.34f*light+.02f,.62f*light+.05f,.58f*light+.06f);
        blend(c,of(SeaMood.Kind.HAIL)*.85f,.56f*light,.62f*light,.70f*light);
        blend(c,of(SeaMood.Kind.SPOUT)*.6f,.42f*light,.47f*light,.52f*light);
        blend(c,of(SeaMood.Kind.SHADOW)*.85f,.05f,.08f,.12f);
        blend(c,of(SeaMood.Kind.MILK)*.4f,.18f,.42f,.42f);
        event.setRed(c[0]); event.setGreen(c[1]); event.setBlue(c[2]);
    }
    private static void blend(float[] c,float k,float r,float g,float b) { c[0]+=(r-c[0])*k; c[1]+=(g-c[1])*k; c[2]+=(b-c[2])*k; }
    /** Darker sky and screen edges under the hail and over the Shadow. */
    static float gloom() { return Math.max(of(SeaMood.Kind.SHADOW)*.34f,of(SeaMood.Kind.HAIL)*.10f); }

    // ------------------------------------------------------------ shapes, drawn with everything else of SeaFx
    static boolean any() { return !ALL.isEmpty(); }
    static void draw(float partial) {
        for(var l:ALL.values()) {
            if(l.k<.02f) continue;
            double x=Mth.lerp(partial,l.ox,l.x),y=Mth.lerp(partial,l.oy,l.y),z=Mth.lerp(partial,l.oz,l.z);
            double t=l.age+partial;
            if(l.m.kind()==SeaMood.Kind.SPOUT) spout(x,z,t,l.k);
            else if(l.m.kind()==SeaMood.Kind.LANTERNS) lanterns(l,t);
        }
    }
    /** Rings of cloud, each one turning, thin at the waist and open at both ends. */
    private static void spout(double x,double z,double t,float k) {
        var level=Minecraft.getInstance().level;
        double foot=Waters.surface(level,x,z);
        int rows=30;
        for(int i=0;i<rows;i++) {
            double s=i/(rows-1.),h=Math.pow(s,1.25)*118*(.35+.65*k);
            double wide=(3.4+17*Math.pow(s,2.6)+5.5*Math.exp(-s*13))*(.5+.5*k);
            double bx=x+Math.sin(t*.021+s*3.1)*9*s+Math.sin(t*.047+s*6)*2.2*s,bz=z+Math.cos(t*.017+s*2.6)*9*s;
            int n=8+(int)(5*s);
            for(int j=0;j<n;j++) {
                double a=j*Math.PI*2/n+t*(.30-.16*s)+i*1.7;
                float shade=.62f+.38f*(float)Math.cos(a+1);
                int c=(int)(150*shade)+50<<16|(int)(162*shade)+54<<8|(int)(172*shade)+58;
                SeaFx.puff(bx+Math.cos(a)*wide,foot+h,bz+Math.sin(a)*wide,wide*.62+1.7,c,(float)(.52*k*(1-.55*s*s)),i*13+j,(float)(t*.004%1));
            }
        }
    }
    /** Paper lanterns along the way they go, always a few ahead of you. */
    private static void lanterns(Live l,double t) {
        var level=Minecraft.getInstance().level;
        var eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        var way=l.m.way();
        double len=Math.hypot(way.x,way.z);
        if(len<1) return;
        double fx=way.x/len,fz=way.z/len;
        int n=(int)(len/3.1);
        for(int i=0;i<n;i++) {
            double a=Mth.frac(Math.sin(i*12.9898)*43758.5453),b=Mth.frac(Math.sin(i*78.233)*12543.123);
            double s=((i+t*.006*(.7+a*.6))%n)*3.1,side=(a-.5)*16*(1-.7*s/len)+Math.sin(t*.01+i)*1.2;
            double x=l.m.centre().x+fx*s-fz*side,z=l.m.centre().z+fz*s+fx*side;
            if((x-eye.x)*(x-eye.x)+(z-eye.z)*(z-eye.z)>200*200) continue;
            double y=Waters.surface(level,x,z)+.62;
            float dim=(float)(l.k*Math.min(1,Math.min(s/8,(len-s)/8+.3))*(.85+.15*Math.sin(t*.31+i*3)));
            int c=b<.62?0xffb055:b<.86?0xff7a5a:0x9fe0ff;
            SeaFx.lantern(x,y,z,.62+.2*b,c,dim,i,(float)(Math.sin(t*.05+i)*.09));
        }
        // And a pale light where they stop.
        SeaFx.puffGlow(l.m.centre().x+way.x,Waters.calm(level)+2,l.m.centre().z+way.z,9+Math.sin(t*.06),0xffe0a8,.55f*l.k);
    }
}
