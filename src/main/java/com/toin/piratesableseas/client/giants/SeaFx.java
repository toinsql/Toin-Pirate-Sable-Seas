package com.toin.piratesableseas.client.giants;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.toin.piratesableseas.giants.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.util.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/** Water crowns, foam, lightning, pressure, clouds and chips. One buffer, one draw, one shader. */
public final class SeaFx {
    private static final int PUFF=0,GLOW=1,SHEET=2,FOAM=3,BOLT=4,BEAM=5,SHELL=6,DROP=7,COLUMN=8,CHIP=9,FIRE=10,LANTERN=11,FISH=12,STONE=13;
    private static final RandomSource R=RandomSource.create();
    private static final List<Piece> PIECES=new ArrayList<>();
    private static final List<Cue> CUES=new ArrayList<>();
    private static float shake,flash,flashFade;
    private static int flashColor,tintColor,tintLeft,tintLife;
    private static float tintPower;
    private static int time;
    private SeaFx() {}

    /** A loose bit of something. */
    private static final class Piece {
        int kind,color,life,age,seed;
        double x,y,z,ox,oy,oz,vx,vy,vz;
        float size,grow,fall,drag,alpha=1,angle,spin;
        boolean lit,lands,wets;
        Vec3 to;
    }
    /** A shape that opens and closes by itself. */
    private static final class Cue {
        final Fx f;
        int age;
        final int seed=R.nextInt(900);
        Cue(Fx f) { this.f=f; }
        float t(float partial) { return Mth.clamp((age+partial)/Math.max(1,f.life()),0,1); }
    }

    public static void clear() { PIECES.clear(); CUES.clear(); shake=flash=0; tintLeft=0; }

    public static Object bit(int kind,Vec3 at,Vec3 way,float size,int life,int color) {
        if(PIECES.size()>5200) return new Piece();
        var p=new Piece();
        p.kind=kind; p.color=color; p.life=Math.max(1,life); p.seed=R.nextInt(900);
        p.x=p.ox=at.x; p.y=p.oy=at.y; p.z=p.oz=at.z;
        p.vx=way.x; p.vy=way.y; p.vz=way.z;
        p.size=size; p.drag=.98f; p.angle=R.nextFloat()*6.28f;
        PIECES.add(p);
        return p;
    }
    private static Piece add(int kind,Vec3 at,Vec3 way,double size,int life,int color) {
        // Water is made of so many of these that part of them can stay away. The rest means something.
        double share=(kind==DROP || kind==PUFF)?com.toin.piratesableseas.client.Quality.now().drops():1;
        if(share<1 && (R.nextDouble()>=share || PIECES.size()>5200*share)) return new Piece();
        return (Piece)bit(kind,at,way,(float)size,life,color);
    }
    private static Vec3 any(double k) { return new Vec3(R.nextGaussian()*k,R.nextGaussian()*k,R.nextGaussian()*k); }

    /** Puffs, bubbles and glints a creature leaves by itself. */
    public static void bubble(Vec3 at,double size) { var p=add(DROP,at,new Vec3(0,.05+R.nextDouble()*.06,0).add(any(.01)),size,40+R.nextInt(30),0xd6f4ff); p.fall=-.002f; p.alpha=.55f; }
    public static void ember(Vec3 at,Vec3 way,double size,int life,int color) { var p=add(GLOW,at,way,size,life,color); p.lit=true; }
    public static void mist(Vec3 at,Vec3 way,double size,int life,int color,float alpha) { var p=add(PUFF,at,way,size,life,color); p.alpha=alpha; p.grow=.02f; }

    public static void drop(Vec3 at,Vec3 way,double size,int life,int color) { var p=add(DROP,at,way,size,life,color); p.fall=.028f; }
    static void fish(Vec3 at,Vec3 way,double size,int life) { var p=add(FISH,at,way,size,life,0xffc83a); p.fall=.028f; p.drag=1; p.lit=true; }
    /** A hailstone that knows where it will land. */
    static void stone(Vec3 at,Vec3 way,float size,int life,Vec3 to,boolean lands,boolean wets) { var p=add(STONE,at,way,size,life,0xf2fbff); p.drag=1; p.to=to; p.lands=lands; p.wets=wets; }
    private static void landed(Piece p) {
        if(p.wets) { for(int i=0;i<2;i++) { var d=add(DROP,p.to,new Vec3(R.nextGaussian()*.05,.12+R.nextDouble()*.12,R.nextGaussian()*.05),.05,14,0xeaf8ff); d.fall=.03f; } return; }
        // Bounces once, in pieces.
        for(int i=0;i<2;i++) { var d=add(STONE,p.to.add(0,.05,0),new Vec3(R.nextGaussian()*.09,.12+R.nextDouble()*.14,R.nextGaussian()*.09),p.size*(i==0?.9:.5),16+R.nextInt(8),0xe6f4ff); d.fall=.045f; }
    }
    /** For shapes that SeaMoods draws every frame. */
    static void puff(double x,double y,double z,double size,int color,float alpha,int seed,float age) { flat(x-cam.x,y-cam.y,z-cam.z,size,0,rgba(color,alpha,false),PUFF,seed%900,age*.3f,1); }
    static void puffGlow(double x,double y,double z,double size,int color,float alpha) { flat(x-cam.x,y-cam.y,z-cam.z,size,0,rgba(color,alpha,true),GLOW,7,0,1); }
    static void lantern(double x,double y,double z,double size,int color,float k,int seed,float lean) {
        flat(x-cam.x,y-cam.y,z-cam.z,size*2.6,0,rgba(color,.34f*k,true),GLOW,seed%900,0,1);
        flat(x-cam.x,y-cam.y,z-cam.z,Math.cos(lean)*size,Math.sin(lean)*size,rgba(color,k,true),LANTERN,seed%900,0,1);
    }

    static void show(Fx f) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null) return;
        double far=mc.gameRenderer.getMainCamera().getPosition().distanceTo(f.a());
        float w=f.power();
        switch(f.kind()) {
            case SHAKE -> shake=Math.max(shake,(float)(w*Mth.clamp(1.25-far/75,0,1)));
            case FLASH -> { float s=(float)(w*Mth.clamp(1.4-far/90,0,1)); if(s>flash) { flash=Math.min(1,s); flashFade=flash/Math.max(1,f.life()); flashColor=f.color(); } }
            case TINT -> { tintColor=f.color(); tintLeft=tintLife=Math.max(1,f.life()); tintPower=w; }
            case SPLASH -> {
                CUES.add(new Cue(f));
                CUES.add(new Cue(new Fx(Fx.Kind.RING,f.a(),Vec3.ZERO,w*2.6f,0xffffff,(int)(f.life()*1.9),0)));
                int n=(int)Math.min(150,26+w*9);
                for(int i=0;i<n;i++) {
                    double a=R.nextDouble()*6.283,r=w*(.55+.5*R.nextDouble()),up=.28+Math.sqrt(w)*.17*R.nextDouble()+w*.012;
                    var p=add(DROP,f.a().add(Math.cos(a)*r,.4,Math.sin(a)*r),new Vec3(Math.cos(a)*w*.014*(1+R.nextDouble()),up,Math.sin(a)*w*.014*(1+R.nextDouble())),.10+R.nextDouble()*.05*Math.sqrt(w),70,0xf2fbff);
                    p.fall=.042f;
                }
                for(int i=0;i<w*1.6;i++) {
                    double a=R.nextDouble()*6.283,r=w*(.5+.6*R.nextDouble());
                    var p=add(PUFF,f.a().add(Math.cos(a)*r,1+R.nextDouble()*w*.35,Math.sin(a)*r),new Vec3(Math.cos(a)*.03,.03+R.nextDouble()*.06,Math.sin(a)*.03),1+w*.16*R.nextDouble(),40+R.nextInt(34),0xeaf5fa);
                    p.grow=.035f; p.alpha=.38f;
                }
            }
            case SPRAY -> {
                for(int i=0;i<26+w*10;i++) {
                    var p=add(DROP,f.a().add(any(w*.32)),f.b().scale(.55+R.nextDouble()*.8).add(any(.05)),.08+R.nextDouble()*.15,50,0xf2fbff);
                    p.fall=.035f;
                }
                for(int i=0;i<3+w;i++) { var p=add(PUFF,f.a().add(any(w*.3)),f.b().scale(.4).add(any(.02)),w*(.35+.3*R.nextDouble()),26+R.nextInt(18),0xeef8fc); p.grow=.05f; p.alpha=.42f; p.drag=.93f; }
            }
            case BUBBLES -> { for(int i=0;i<14+w*5;i++) { var p=add(DROP,f.a().add(any(w*.4)),f.b().add(0,.03+R.nextDouble()*.08,0).add(any(.02)),.07+R.nextDouble()*.14,f.life()+R.nextInt(26),0xdcf6ff); p.fall=-.002f; p.alpha=.6f; } }
            case INK,MIST -> {
                boolean ink=f.kind()==Fx.Kind.INK;
                for(int i=0;i<8+w*3;i++) {
                    var p=add(PUFF,f.a().add(any(w*.42)),f.b().scale(.5+R.nextDouble()).add(any(.02)),w*(.35+.4*R.nextDouble()),f.life()/2+R.nextInt(Math.max(1,f.life())),f.color());
                    p.grow=.03f; p.alpha=ink?.86f:.34f; p.drag=.96f;
                }
            }
            case BLOOD -> {
                for(int i=0;i<4+w*5;i++) { var p=add(PUFF,f.a().add(any(w*.28)),f.b().scale(.06).add(any(.03)),w*(.22+.3*R.nextDouble()),f.life()+R.nextInt(20),f.color()); p.grow=.022f; p.alpha=.6f; p.drag=.92f; }
                for(int i=0;i<6+w*7;i++) { var p=add(DROP,f.a(),f.b().scale(.16+.2*R.nextDouble()).add(any(.09)).add(0,.1,0),.05+R.nextDouble()*.07,34,f.color()); p.fall=.04f; }
            }
            case DEBRIS -> { for(int i=0;i<8+w*9;i++) { var p=add(CHIP,f.a().add(any(w*.16)),f.b().scale(.18+.24*R.nextDouble()).add(any(.12)).add(0,.12,0),.06+R.nextDouble()*.13*Math.sqrt(w),50+R.nextInt(40),shade(f.color(),.7f+.5f*R.nextFloat())); p.fall=.045f; p.spin=(R.nextFloat()-.5f)*.8f; } }
            case SPARKS -> { for(int i=0;i<10+w*8;i++) { var p=add(GLOW,f.a(),f.b().scale(.12).add(any(.13*Math.sqrt(w))),.10+R.nextDouble()*.13,f.life()/2+R.nextInt(Math.max(1,f.life())),f.color()); p.fall=.02f; p.lit=true; } }
            case BLAST -> {
                for(int i=0;i<10+w*4;i++) { var p=add(FIRE,f.a().add(any(w*.26)),any(.05).add(0,.03,0),w*(.38+.4*R.nextDouble()),f.life()/2+R.nextInt(Math.max(1,f.life())),f.color()); p.grow=.04f; p.lit=true; p.drag=.9f; }
                CUES.add(new Cue(new Fx(Fx.Kind.GLOW,f.a(),Vec3.ZERO,w*2.6f,f.color(),9,0)));
                show(new Fx(Fx.Kind.SPARKS,f.a(),Vec3.ZERO,w,f.color(),26,0));
            }
            default -> { if(CUES.size()<260) CUES.add(new Cue(f)); }
        }
    }
    private static int shade(int c,float k) { return Math.min(255,(int)((c>>16&255)*k))<<16|Math.min(255,(int)((c>>8&255)*k))<<8|Math.min(255,(int)((c&255)*k)); }

    static void tick(Minecraft mc) {
        time++;
        shake*=.88f;
        flash=Math.max(0,flash-flashFade);
        if(tintLeft>0) tintLeft--;
        double sea=Waters.calm(mc.level)-.2;
        for(int i=PIECES.size()-1;i>=0;i--) {
            var p=PIECES.get(i);
            if(p.kind==STONE && p.lands && p.age+1>=p.life) landed(p);
            if(++p.age>=p.life || p.fall>0 && p.y<sea && p.kind==DROP && p.vy<0) { var last=PIECES.removeLast(); if(i<PIECES.size()) PIECES.set(i,last); continue; }
            p.ox=p.x; p.oy=p.y; p.oz=p.z;
            p.vy-=p.fall;
            p.x+=p.vx; p.y+=p.vy; p.z+=p.vz;
            p.vx*=p.drag; p.vy*=p.drag; p.vz*=p.drag;
            p.size+=p.grow;
            p.angle+=p.spin;
            if(p.kind==CHIP && p.y<sea) { p.vy=p.vy*.6+.03; p.vx*=.8; p.vz*=.8; p.spin*=.8f; }
        }
        for(int i=CUES.size()-1;i>=0;i--) if(++CUES.get(i).age>CUES.get(i).f.life()) CUES.remove(i);
    }
    static void shake(ViewportEvent.ComputeCameraAngles event) {
        if(shake<.01f) return;
        double t=time+event.getPartialTick();
        event.setPitch(event.getPitch()+shake*2.2f*(float)Math.sin(t*2.9));
        event.setYaw(event.getYaw()+shake*1.6f*(float)Math.sin(t*3.7+1));
        event.setRoll(event.getRoll()+shake*2.6f*(float)Math.sin(t*2.3+2));
    }
    static void veil(RenderGuiEvent.Pre event) {
        var g=event.getGuiGraphics();
        float gloom=SeaMoods.gloom();
        if(gloom>.01f) g.fill(0,0,g.guiWidth(),g.guiHeight(),(int)(gloom*255)<<24|0x02060a);
        if(tintLeft>0) {
            float k=tintPower*Mth.clamp(Math.min(tintLeft,tintLife-tintLeft)/20f,0,1);
            g.fill(0,0,g.guiWidth(),g.guiHeight(),(int)(k*255)<<24|tintColor&0xffffff);
        }
        if(flash>.01f) g.fill(0,0,g.guiWidth(),g.guiHeight(),(int)(flash*220)<<24|flashColor&0xffffff);
    }

    // ------------------------------------------------------------ drawing
    private static BufferBuilder out;
    private static Vec3 cam;
    private static Vector3f right,up,front;
    private static float day,partial;
    private static int used;

    static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL || GiantClient.fx==null) return;
        if(PIECES.isEmpty() && CUES.isEmpty() && !SeaMoods.any()) return;
        var mc=Minecraft.getInstance();
        if(mc.level==null) return;
        var camera=event.getCamera();
        cam=camera.getPosition();
        right=new Vector3f(camera.getLeftVector()).negate();
        up=new Vector3f(camera.getUpVector());
        front=new Vector3f(camera.getLookVector());
        partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        day=mc.level.dimensionType().hasSkyLight()?.18f+.82f*(mc.level.getSkyDarken(partial)-.2f)/.8f:.5f;
        out=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.NEW_ENTITY);
        used=0;
        SeaMoods.draw(partial);
        for(var c:CUES) cue(c);
        for(var p:PIECES) piece(p);
        var mesh=out.build();
        if(mesh==null) return;
        var stack=RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity().mul(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(event.getProjectionMatrix(),VertexSorting.DISTANCE_TO_ORIGIN);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,GlStateManager.SourceFactor.ZERO,GlStateManager.DestFactor.ONE);
        RenderSystem.setShaderColor(1,1,1,1);
        GiantClient.fx.safeGetUniform("Seconds").set((time%24000+partial)/20f);
        // The fog of the level is off by now, so the distance is given by hand.
        GiantClient.fx.safeGetUniform("FogStart").set(150f);
        RenderSystem.setShader(()->GiantClient.fx);
        float start=RenderSystem.getShaderFogStart(),end=RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(140);
        RenderSystem.setShaderFogEnd(260);
        BufferUploader.drawWithShader(mesh);
        RenderSystem.setShaderFogStart(start);
        RenderSystem.setShaderFogEnd(end);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.restoreProjectionMatrix();
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }
    private static int rgba(int color,float alpha,boolean lit) {
        float k=lit?1:day;
        return Mth.clamp((int)(alpha*255),0,255)<<24|(int)((color>>16&255)*k)<<16|(int)((color>>8&255)*k)<<8|(int)((color&255)*k);
    }
    /** A corner, relative to the camera. */
    private static void v(double x,double y,double z,int color,float u,float w,int kind,int seed,float age,float extra,float ny) {
        out.addVertex((float)x,(float)y,(float)z,color,u,w,kind|seed<<16,(int)(age*1000)&0xffff|((int)(extra*1000)&0xffff)<<16,0,ny,0);
        used++;
    }
    private static void piece(Piece p) {
        double x=Mth.lerp(partial,p.ox,p.x)-cam.x,y=Mth.lerp(partial,p.oy,p.y)-cam.y,z=Mth.lerp(partial,p.oz,p.z)-cam.z;
        float t=(p.age+partial)/p.life,fade=p.kind==PUFF || p.kind==FIRE?Math.min(1,t*8)*(1-t*t):Math.min(1,(1-t)*3);
        int c=rgba(p.color,p.alpha*fade,p.lit);
        double s=p.size;
        if(p.kind==DROP || p.kind==FISH || p.kind==STONE && !p.lands && p.fall==0 || p.kind==STONE && p.lands) {
            // Stretched along its way, always facing the eye.
            double vx=p.vx,vy=p.vy,vz=p.vz,l=Math.sqrt(vx*vx+vy*vy+vz*vz);
            double k=p.kind==FISH?s*1.7:p.kind==STONE?s*(1+l*2.2):s*(1+Math.min(3.5,l*4.5));
            double ax=l<.02?up.x:vx/l,ay=l<.02?up.y:vy/l,az=l<.02?up.z:vz/l;
            double bx=ay*z-az*y,by=az*x-ax*z,bz=ax*y-ay*x,m=Math.sqrt(bx*bx+by*by+bz*bz)+1e-6;
            bx*=s/m; by*=s/m; bz*=s/m;
            ax*=k; ay*=k; az*=k;
            v(x-ax-bx,y-ay-by,z-az-bz,c,-1,-1,p.kind,p.seed,t,0,1);
            v(x-ax+bx,y-ay+by,z-az+bz,c,1,-1,p.kind,p.seed,t,0,1);
            v(x+ax+bx,y+ay+by,z+az+bz,c,1,1,p.kind,p.seed,t,0,1);
            v(x+ax-bx,y+ay-by,z+az-bz,c,-1,1,p.kind,p.seed,t,0,1);
            return;
        }
        double cos=Math.cos(p.angle)*s,sin=Math.sin(p.angle)*s;
        flat(x,y,z,cos,sin,c,p.kind,p.seed,t,p.kind==CHIP?(float)Math.sin(p.angle*1.7):1);
    }
    /** A square that faces the camera. */
    private static void flat(double x,double y,double z,double cos,double sin,int c,int kind,int seed,float age,float ny) {
        double ax=right.x*cos+up.x*sin,ay=right.y*cos+up.y*sin,az=right.z*cos+up.z*sin,bx=-right.x*sin+up.x*cos,by=-right.y*sin+up.y*cos,bz=-right.z*sin+up.z*cos;
        v(x-ax-bx,y-ay-by,z-az-bz,c,-1,-1,kind,seed,age,0,ny);
        v(x+ax-bx,y+ay-by,z+az-bz,c,1,-1,kind,seed,age,0,ny);
        v(x+ax+bx,y+ay+by,z+az+bz,c,1,1,kind,seed,age,0,ny);
        v(x-ax+bx,y-ay+by,z-az+bz,c,-1,1,kind,seed,age,0,ny);
    }
    private static void cue(Cue q) {
        var f=q.f;
        float t=q.t(partial),w=f.power();
        double x=f.a().x-cam.x,y=f.a().y-cam.y,z=f.a().z-cam.z;
        var level=Minecraft.getInstance().level;
        switch(f.kind()) {
            case SPLASH -> {
                // Two crowns, the inner one taller and later.
                for(int layer=0;layer<2;layer++) {
                    float s=Mth.clamp(layer==0?t*1.15f:t*1.3f-.14f,0,1);
                    if(s<=0 || s>=1) continue;
                    double foot=w*(layer==0?.62+.62*Math.sqrt(s):.34+.34*Math.sqrt(s)),high=w*(layer==0?.95:1.5)*Math.pow(Math.sin(Math.pow(s,.62)*Math.PI),.9)+.2;
                    double lip=foot+w*(layer==0?.62:.22)*s+high*.16;
                    int n=Mth.clamp((int)(w*3),18,56),c=rgba(f.color(),.92f,false);
                    for(int i=0;i<n;i++) {
                        double a=i*Math.PI*2/n,b=(i+1)*Math.PI*2/n;
                        double h0=high*(.82+.18*Math.sin(a*5+q.seed)+.10*Math.sin(a*11+q.seed*2)),h1=high*(.82+.18*Math.sin(b*5+q.seed)+.10*Math.sin(b*11+q.seed*2));
                        double mid=(foot+lip)*.5-w*.03;
                        float u0=i/(float)n,u1=(i+1)/(float)n;
                        for(int k=0;k<2;k++) {
                            double r0=k==0?foot:mid,r1=k==0?mid:lip,e0=k==0?-.4:.55,e1=k==0?.55:1;
                            float v0=k==0?0:.55f,v1=k==0?.55f:1;
                            v(x+Math.cos(a)*r0,y+(k==0?e0:h0*e0),z+Math.sin(a)*r0,c,u0,v0,SHEET,q.seed+layer*31,s,0,1);
                            v(x+Math.cos(b)*r0,y+(k==0?e0:h1*e0),z+Math.sin(b)*r0,c,u1,v0,SHEET,q.seed+layer*31,s,0,1);
                            v(x+Math.cos(b)*r1,y+h1*e1,z+Math.sin(b)*r1,c,u1,v1,SHEET,q.seed+layer*31,s,0,1);
                            v(x+Math.cos(a)*r1,y+h0*e1,z+Math.sin(a)*r1,c,u0,v1,SHEET,q.seed+layer*31,s,0,1);
                        }
                    }
                }
            }
            case RING -> {
                double far=w*(.35+.65*Math.sqrt(t)),near=far*(.35+.45*t);
                int n=Mth.clamp((int)(far*1.6),20,64),c=rgba(f.color(),.8f*(1-t*t),false);
                double[] h=new double[(n+1)*3];
                double[] r={near,(near+far)*.5,far};
                for(int i=0;i<=n;i++) for(int k=0;k<3;k++) {
                    double a=i%n*Math.PI*2/n;
                    h[i*3+k]=Waters.surface(level,f.a().x+Math.cos(a)*r[k],f.a().z+Math.sin(a)*r[k])+.12-cam.y;
                }
                for(int i=0;i<n;i++) for(int k=0;k<2;k++) {
                    double a=i*Math.PI*2/n,b=(i+1)*Math.PI*2/n;
                    sea(x,z,a,r[k],h[i*3+k],c,q.seed,t,k*.5f);
                    sea(x,z,b,r[k],h[i*3+3+k],c,q.seed,t,k*.5f);
                    sea(x,z,b,r[k+1],h[i*3+4+k],c,q.seed,t,k*.5f+.5f);
                    sea(x,z,a,r[k+1],h[i*3+1+k],c,q.seed,t,k*.5f+.5f);
                }
            }
            case GLOW -> { double s=w*(1-.25*t); flat(x,y,z,s,0,rgba(f.color(),1-t*t,true),GLOW,q.seed,t,1); }
            case SHOCK -> { double s=w*(1-Math.pow(1-t,2.6)); flat(x,y,z,s,0,rgba(f.color(),(1-t)*1.0f,true),SHELL,q.seed,t,1); }
            case BEAM -> ribbon(x,y,z,f.b(),w,rgba(f.color(),1-t*t,true),BEAM,q.seed,t);
            case JET -> {
                float s=Math.min(1,t*4),fade=1-Mth.clamp((t-.5f)*2,0,1);
                for(int i=0;i<3;i++) ribbon(x,y,z,f.b().scale(s*(1-.13*i)).add(Math.sin(q.seed+i*2.1)*w*.3,0,Math.cos(q.seed+i*2.1)*w*.3),w*(1+.45*i)*(.6+.8*t),rgba(f.color(),.8f*fade*(1-.2f*i),false),COLUMN,q.seed+i*17,t);
                if(q.age<f.life()*.55 && partial<.5f && R.nextInt(2)==0) { var p=add(DROP,f.a().add(any(w*.25)),f.b().normalize().scale(.5+R.nextDouble()*.7).add(any(.09)),.1+R.nextDouble()*.12,60,0xf2fbff); p.fall=.035f; }
            }
            case SHOT -> {
                double rise=w*4*t*(1-t),bx=f.b().x*t,by=f.b().y*t+rise,bz=f.b().z*t;
                flat(x+bx,y+by,z+bz,1.1,0,rgba(f.color(),1,false),PUFF,q.seed,.1f,1);
                flat(x+bx,y+by,z+bz,1.9,0,rgba(f.color(),.7f,true),GLOW,q.seed,t,1);
                if(partial<.5f) { var p=add(PUFF,f.a().add(bx,by,bz),any(.02),.7,26,0xcfd4d8); p.alpha=.4f; p.grow=.03f; }
            }
            case BOLT -> bolt(x,y,z,f.b(),w,rgba(f.color(),1-t*t,true),q.seed+q.age/2*7);
            default -> {}
        }
    }
    private static void sea(double x,double z,double a,double r,double h,int c,int seed,float t,float band) {
        double px=Math.cos(a)*r,pz=Math.sin(a)*r;
        v(x+px,h,z+pz,c,(float)px*.55f,(float)pz*.55f,FOAM,seed,t,band,1);
    }
    /** A band from a point along a vector, turned to the eye. */
    private static void ribbon(double x,double y,double z,Vec3 d,double w,int c,int kind,int seed,float t) {
        var side=d.cross(new Vec3(x+d.x*.5,y+d.y*.5,z+d.z*.5));
        if(side.lengthSqr()<1e-6) side=new Vec3(1,0,0);
        side=side.normalize().scale(w);
        v(x-side.x,y-side.y,z-side.z,c,0,-1,kind,seed,t,0,1);
        v(x+side.x,y+side.y,z+side.z,c,0,1,kind,seed,t,0,1);
        v(x+d.x+side.x,y+d.y+side.y,z+d.z+side.z,c,1,1,kind,seed,t,0,1);
        v(x+d.x-side.x,y+d.y-side.y,z+d.z-side.z,c,1,-1,kind,seed,t,0,1);
    }
    private static void bolt(double x,double y,double z,Vec3 d,double w,int c,int seed) {
        var dice=RandomSource.create(seed*341873L);
        int n=Mth.clamp((int)(d.length()*.6),4,26);
        var at=Vec3.ZERO;
        double wild=d.length()/n*.42;
        for(int i=1;i<=n;i++) {
            var to=d.scale(i/(double)n);
            if(i<n) to=to.add(dice.nextGaussian()*wild,dice.nextGaussian()*wild,dice.nextGaussian()*wild);
            ribbon(x+at.x,y+at.y,z+at.z,to.subtract(at),w,c,BOLT,seed%900,0);
            if(i>1 && i<n && dice.nextInt(3)==0) {
                var off=to.add(dice.nextGaussian()*wild*3,dice.nextGaussian()*wild*3,dice.nextGaussian()*wild*3);
                ribbon(x+to.x,y+to.y,z+to.z,off.subtract(to),w*.55,c,BOLT,seed%900,0);
            }
            at=to;
        }
    }
    public static String count() { return PIECES.size()+" soltos, "+CUES.size()+" formas"; }
}
