package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.OarfishAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.OarfishAnim;
import com.toin.piratesableseas.giants.body.Body;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;

/**
 * Raijura. Only comes with the storm. While it holds its charge steel slides off and bites back; the charge ends when it
 * lets it go, or when a lightning rod drinks it, which leaves it limp.
 */
public final class Raijura extends Giant {
    private int side=1,empty,arches;
    private boolean splashed;
    public Raijura(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new OarfishAnim());
        width=7; cruise=3; draft=13; turnMost=2.8f; thrust=.045; climb=.35;
        flag(CHARGED,true);
    }
    @Override protected double weight() { return 7000; }
    @Override protected double ram() { return .5; }
    @Override protected BossEvent.BossBarColor colour() { return BossEvent.BossBarColor.WHITE; }
    @Override public int blood() { return 0x6ad0ff; }
    @Override protected float pace() { return .06f+m.speed*.32f; }
    @Override public float glow() { return carcass()?0:flag(CHARGED)?1.25f:.22f; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) {
        if(act()==STUNNED) return h.weak()?3:2;
        if(flag(CHARGED)) return h.weak()?1.4f:Strike.blunt(by)?.9f:.5f;
        return h.weak()?2.4f:1.4f;
    }
    @Override protected void hurtAt(Body.Hunk h,Vec3 at,DamageSource by,float took) {
        if(!flag(CHARGED) || !(by.getDirectEntity() instanceof LivingEntity e) || e instanceof Giant) return;
        var level=(ServerLevel)level();
        Fx.send(level,Fx.Kind.BOLT,at,e.getEyePosition().subtract(at),.35,0xaee8ff,6);
        GiantSounds.play(level,at,GiantSounds.ZAP,1.5f,1.4f);
        e.hurt(wrath(),force(4));
    }
    private void charge(boolean on) { flag(CHARGED,on); if(!on) empty=340; }

    @Override protected void think() {
        var level=(ServerLevel)level();
        var foe=prey(100);
        double sea=sea();
        int t=t();
        wait--;
        if(!flag(CHARGED) && act()!=STUNNED && (--empty<=0 || level.isThundering() && dice.nextInt(400)==0)) {
            charge(true);
            sky(level,at("ember"),0);
        }
        if(thrown) { arch(level,sea,t); return; }
        if(foe==null) { if(act()!=SWIM) act(SWIM); roam(.35); wantY=sea-3; return; }
        var ship=ship(foe);
        Vec3 goal=ship!=null?Ships.centre(ship):foe.position();
        double size=ship==null?0:Ships.half(ship),gap=water(foe,ship);
        boolean rage=getHealth()<getMaxHealth()*.45;
        switch(act()) {
            case SWIM -> {
                aim(foe.getEyePosition());
                circle(goal,26+size,.95,side,sea-2.2);
                if(wait>0) return;
                int n=arches++;
                if(n%3!=2) {
                    // Over the ship and into the water on the other side.
                    if(gap<34 && gap>10) hurl(goal,size); else swim(headingTo(goal),gap<=10?.9:.8,sea-2.4);
                    if(!thrown) arches--;
                } else if(flag(CHARGED) && dice.nextInt(2)==0) { act(RING); GiantSounds.play(level,position(),GiantSounds.HUM,8,1.3f); }
                else if(gap>11) { swim(headingTo(foe.position()),gap<16?.3:.7,sea-2); arches--; }
                else act(RISE);
            }
            case RISE -> {
                hold(foe,sea);
                aim(foe.getEyePosition());
                if(t>26) act(flag(CHARGED) && arches%2==0?DISCHARGE:LASH);
            }
            case LASH -> {
                hold(foe,sea);
                if(t<20) aim(foe.position());
                if(t==18) GiantSounds.play(level,at("head"),GiantSounds.HISS,5,1.5f);
                if(t>=23 && t<=30) blow("head|jaw|tooth",1.4,13,1.4);
                if(t==26) for(var s:Ships.near(level,new AABB(at("jaw"),at("jaw")).inflate(4))) if(Ships.smash(level,s,at("jaw"),2.2,16,this)>0) Ships.push(s,at("jaw"),ahead().scale(2));
                if(t>58) next(rage?16:40);
            }
            case DISCHARGE -> {
                hold(foe,sea);
                if(t==2) GiantSounds.play(level,at("head"),GiantSounds.CHARGE,8,.8f);
                if(t<40 && t%3==0) for(int i=0;i<2;i++) { var p=at("ember").add(dice.nextGaussian()*3,dice.nextGaussian()*2,dice.nextGaussian()*3); Fx.send(level,Fx.Kind.BOLT,at("ember"),p.subtract(at("ember")).scale(1.6),.3,0xaee8ff,4); }
                if(t==40) release(level,foe,ship,sea);
                if(t>66 && act()==DISCHARGE) next(40);
            }
            case RING -> {
                circle(goal,Math.max(11,size+9),1.15,side,sea-1.8);
                if(t>16 && t%14==0) {
                    var from=any("mane");
                    var to=ship==null?foe.position().add(dice.nextGaussian()*4,0,dice.nextGaussian()*4):goal.add((dice.nextDouble()-.5)*size*1.6,2,(dice.nextDouble()-.5)*size*1.6);
                    strike(level,from.add(0,3,0),to,8,7);
                }
                if(t>190) next(40);
            }
            case STUNNED -> {
                wantSpeed=0; speed*=.9; wantY=sea-1.6;
                if(t%16==0) Fx.send(level,Fx.Kind.SPARKS,at("head"),new Vec3(0,1,0),1.2,0xaee8ff,20);
                if(t>150) next(30);
            }
            default -> act(SWIM);
        }
    }
    private void next(int rest) { act(SWIM); wait=rest; side=dice.nextBoolean()?1:-1; }
    private void hold(ServerPlayer foe,double sea) { wantYaw=(float)headingTo(foe.position()); wantSpeed=0; speed*=.9; wantY=sea-2; }
    private void hurl(Vec3 goal,double size) {
        double d=flat(goal),up=Math.sqrt(2*.042*(20+size*.4)),ticks=2*up/.042;
        wantYaw=(float)headingTo(goal);
        m.yaw=wantYaw;
        thrown=true; splashed=false;
        way=ahead().scale(Math.clamp(d*2.05/ticks,.4,1.7)).add(0,up,0);
        act(ARCH);
        var level=(ServerLevel)level();
        GiantSounds.play(level,position(),GiantSounds.SCREECH,8,1.4f);
        Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea(),getZ()),Vec3.ZERO,7,0xffffff,36);
    }
    /** Seventy metres of silver over the masts, raining sparks. */
    private void arch(ServerLevel level,double sea,int t) {
        if(flag(CHARGED) && t>8 && t%7==0) {
            var from=any("body");
            var ship=Ships.near(level,new AABB(from,from).inflate(6,40,6)).stream().findFirst().orElse(null);
            double floor=ship==null?Waters.surface(level,from.x,from.z):ship.boundingBox().maxY()*.35+ship.boundingBox().minY()*.65;
            strike(level,from,new Vec3(from.x+dice.nextGaussian()*3,floor+(ship==null?0:3),from.z+dice.nextGaussian()*3),7,6);
        }
        if(way.y<0 && getY()<sea+1 && !splashed) {
            splashed=true;
            GiantSounds.play(level,position(),GiantSounds.SPLASH,7,.8f);
            Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,9,0xffffff,40);
        }
        if(splashed && getY()<sea-6) { thrown=false; speed=.9; next(getHealth()<getMaxHealth()*.45?14:50); }
    }
    private void strike(ServerLevel level,Vec3 from,Vec3 to,double damage,double hull) {
        Fx.send(level,Fx.Kind.BOLT,from,to.subtract(from),.8,0xbfe8ff,8);
        Fx.send(level,Fx.Kind.SHOCK,to,Vec3.ZERO,5,0xbfe8ff,9);
        GiantSounds.play(level,to,GiantSounds.ZAP,4,.9f+dice.nextFloat()*.3f);
        for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(to,to).inflate(3.6),this::fair)) { e.hurt(wrath(),force(damage)); fling(e,e.position().subtract(to).normalize(),.5); }
        for(var s:Ships.near(level,new AABB(to,to).inflate(3))) Ships.smash(level,s,to,1.6,hull,this);
    }
    /** Lightning from the clouds into the crown. */
    private void sky(ServerLevel level,Vec3 at,float hurt) {
        Fx.send(level,Fx.Kind.BOLT,at.add(dice.nextGaussian()*12,60,dice.nextGaussian()*12),new Vec3(0,-60,0),1.6,0xd8f4ff,10);
        Fx.send(level,Fx.Kind.FLASH,at,Vec3.ZERO,.4,0xe0f4ff,8);
        GiantSounds.play(level,at,GiantSounds.ZAP,8,.6f);
    }
    private void release(ServerLevel level,ServerPlayer foe,ServerSubLevel ship,double sea) {
        charge(false);
        var from=at("ember");
        var rod=ship!=null?Ships.seek(level,ship,foe.position(),14,s->s.getBlock() instanceof LightningRodBlock):null;
        if(rod==null) { var c=foe.blockPosition(); for(var q:BlockPos.betweenClosed(c.offset(-12,-8,-12),c.offset(12,12,12))) if(level.getBlockState(q).getBlock() instanceof LightningRodBlock) { rod=Vec3.atCenterOf(q); break; } }
        if(rod!=null) {
            // The rod drinks it all.
            for(int i=0;i<3;i++) Fx.send(level,Fx.Kind.BOLT,from,rod.subtract(from),1.4,0xffffff,14);
            Fx.send(level,Fx.Kind.SPARKS,rod,new Vec3(0,1,0),4,0xfff0a0,40);
            GiantSounds.play(level,rod,GiantSounds.ZAP,8,.5f);
            GiantSounds.play(level,position(),GiantSounds.SCREECH,8,.6f);
            loot(level,"secret",rod.add(0,1.5,0),foe);
            hurt(level.damageSources().magic(),1);
            setHealth(Math.max(1,getHealth()-40));
            act(STUNNED);
            return;
        }
        Fx.send(level,Fx.Kind.FLASH,from,Vec3.ZERO,.8,0xe0f8ff,14);
        Fx.send(level,Fx.Kind.SHOCK,position(),Vec3.ZERO,34,0x9fe4ff,20);
        Fx.send(level,Fx.Kind.RING,new Vec3(getX(),sea,getZ()),Vec3.ZERO,40,0xaee8ff,34);
        Fx.send(level,Fx.Kind.SHAKE,position(),1.4);
        GiantSounds.play(level,position(),GiantSounds.BOOM,9,1.2f);
        for(int i=0;i<12;i++) { double a=i*Math.PI/6; var to=new Vec3(getX()+Math.cos(a)*26,sea,getZ()+Math.sin(a)*26); Fx.send(level,Fx.Kind.BOLT,from,to.subtract(from),.7,0xaee8ff,10); }
        for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(position(),position()).inflate(30),this::fair)) {
            double d=e.distanceTo(this);
            if(d<30) { e.hurt(wrath(),force((e.isInWater()?22:12)*(1-d/45))); fling(e,e.position().subtract(position()).normalize(),.6); }
        }
        for(var s:Ships.near(level,new AABB(position(),position()).inflate(24))) for(int i=0;i<3;i++) Ships.smash(level,s,Ships.centre(s).add((dice.nextDouble()-.5)*12,2,(dice.nextDouble()-.5)*12),2,12,this);
    }
}
