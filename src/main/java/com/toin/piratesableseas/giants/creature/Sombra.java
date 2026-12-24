package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.ShadowAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.ShadowAnim;
import com.toin.piratesableseas.giants.body.Body;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** The Shadow. It can't be fought, only waited out. It goes by what it hears. */
public final class Sombra extends Giant {
    /** What it has heard so far, 0 to 100. */
    public float noise;
    public boolean woken,gone;
    public UUID prey;
    private int near;
    public Sombra(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new ShadowAnim());
        width=34; cruise=30; draft=12; turnMost=.35f; thrust=.006; climb=.16;
    }
    @Override protected double weight() { return 400000; }
    @Override protected double ram() { return .25; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public float shine() { return .1f; }
    @Override protected float pace() { return .022f+m.speed*.05f; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) { return h.weak()?.2f:0; }
    @Override protected void hurtAt(Body.Hunk h,Vec3 at,DamageSource by,float took) { noise=100; }
    @Override public void heard(SoundEvent sound,Vec3 at,float volume) {
        var id=sound.getLocation();
        if(woken || id.getNamespace().startsWith("sableseas") || flat(at)>90) return;
        var name=id.getPath();
        // Waves, rain and its own water don't count. Neither does somebody sneaking.
        if(name.contains("ambient") || name.contains("weather") || name.startsWith("music") || name.contains("swim") || name.startsWith("entity.fish") || name.startsWith("entity.boat")) return;
        double k=name.contains("explode") || name.contains("cannon") || name.contains("bell") || name.contains("horn") || name.contains("firework")?45:name.contains("step")?.6:name.contains("break") || name.contains("place")?3:2;
        noise=(float)Math.min(100,noise+k*Math.min(2,volume));
    }
    @Override protected void think() {
        var level=(ServerLevel)level();
        int t=t();
        var p=prey==null?null:level.getServer().getPlayerList().getPlayer(prey);
        if(p!=null && (p.level()!=level || !p.isAlive())) p=null;
        noise=Math.max(0,noise-.04f);
        switch(act()) {
            case PASS -> {
                wantY=sea()-cruise;
                wantSpeed=.30;
                if(p!=null && near==0) { wantYaw=(float)headingTo(p.position()); if(flat(p.position())<14) near=tickCount; }
                if(p!=null && p.isInWater() && flat(p.position())<70) noise+=.35f;
                if(near>0 && !woken && tickCount-near>420) { act(LEAVE); return; }
                if(tickCount%110==0) GiantSounds.play(level,position(),GiantSounds.DRONE,9,.35f);
                if(noise>=100 && !woken && p!=null && flat(p.position())<110) {
                    woken=true;
                    flag(AWAKE,true);
                    GiantSounds.play(level,at("head"),GiantSounds.ROAR,10,.25f);
                    act(RISE);
                }
            }
            case RISE -> {
                if(p==null || t>260) { act(LEAVE); return; }
                wantYaw=(float)headingTo(p.position());
                wantSpeed=t<60?.12:.42;
                climb=.34;
                wantY=sea()-(t<60?22:15);
                if(t%30==0) Fx.send(level,Fx.Kind.RING,new Vec3(at("head").x,sea(),at("head").z),Vec3.ZERO,44,0x9fb8c0,60);
                if(t%16==0) { Fx.send(level,Fx.Kind.SHAKE,p.position(),.7); GiantSounds.play(level,p.position(),GiantSounds.HEART,2.4f,.5f); }
                if(t==120) {
                    // It puts its back under whatever made the noise, once.
                    GiantSounds.play(level,p.position(),GiantSounds.CRASH,8,.4f);
                    Fx.send(level,Fx.Kind.SHAKE,p.position(),2);
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,140,0,false,false));
                    for(int i=0;i<3;i++) Fx.send(level,Fx.Kind.SPLASH,new Vec3(p.getX()+dice.nextGaussian()*14,sea(),p.getZ()+dice.nextGaussian()*14),Vec3.ZERO,14,0xffffff,44);
                    for(var s:Ships.near(level,new AABB(p.position(),p.position()).inflate(24))) { Ships.push(s,Ships.centre(s).add(dice.nextGaussian()*4,-2,dice.nextGaussian()*4),new Vec3(0,6.5,0)); Ships.pour(level,s,.10); }
                    burst(new Vec3(p.getX(),sea()-1,p.getZ()),18,9,1.6);
                }
            }
            case LEAVE -> {
                flag(AWAKE,false);
                wantSpeed=.4; climb=.12; wantY=sea()-70;
                if(t>260) { gone=true; discard(); }
            }
            default -> act(PASS);
        }
    }
    @Override protected double born() { return 34; }
}
