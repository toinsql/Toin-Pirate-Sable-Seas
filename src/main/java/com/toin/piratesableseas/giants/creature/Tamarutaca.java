package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.MantisAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.MantisAnim;
import com.toin.piratesableseas.giants.body.Body;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Tamarutaca-Trovão. Armour all over; the belly shows when it stands up, and the hammers crack if they are hit while they
 * charge. It sees sixteen colours and has never seen itself: a spyglass in its eyes makes it punch its own reflection.
 */
public final class Tamarutaca extends Giant {
    private float left,right;
    @Override protected float[] wear() { return new float[]{left,right}; }
    @Override protected void wear(float[] kept) { left=kept[0]; right=kept[1]; }
    private int side=1,blows;
    public Tamarutaca(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new MantisAnim());
        width=9; cruise=5; draft=14; turnMost=2.2f; thrust=.05; climb=.3;
    }
    @Override protected double weight() { return 9000; }
    @Override protected double ram() { return act()==DASH?2.4:.7; }
    @Override protected BossEvent.BossBarColor colour() { return BossEvent.BossBarColor.GREEN; }
    @Override public int blood() { return 0x2a6f9a; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) {
        if(h.part.startsWith("club")) return .5f;
        if(h.weak() || h.part.startsWith("eye")) return 1.8f;
        boolean up=act()==REAR || act()==JAB || act()==THUNDER || act()==FLURRY || act()==STUCK;
        if(h.armor()) return Strike.blunt(by)?.7f:up && h.part.startsWith("front")?.8f:.22f;
        return up?1.15f:.6f;
    }
    @Override protected void hurtAt(Body.Hunk h,Vec3 at,DamageSource by,float took) {
        if(!h.part.startsWith("club")) return;
        int q=h.part.endsWith("_l")?0:1;
        if(flag(q)) return;
        float hurt=took*(act()==THUNDER?2.2f:1);
        if((q==0?left+=hurt:(right+=hurt))<34) return;
        crack(q,at);
    }
    private void crack(int q,Vec3 at) {
        var level=(ServerLevel)level();
        flag(q,true);
        Fx.send(level,Fx.Kind.BLAST,at,Vec3.ZERO,4,0x9fe8ff,24);
        Fx.send(level,Fx.Kind.SHOCK,at,Vec3.ZERO,12,0xbff4ff,14);
        Fx.send(level,Fx.Kind.SHAKE,at,1);
        GiantSounds.play(level,at,GiantSounds.CRACK,5,.6f);
        GiantSounds.play(level,at,GiantSounds.SCREECH,6,1.1f);
        setHealth(Math.max(1,getHealth()-45));
        act(STUCK);
    }
    private Vec3 fist(int q) { return at(q==0?"club_l":"club_r"); }

    @Override protected void think() {
        var level=(ServerLevel)level();
        var foe=prey(90);
        if(foe==null) { if(act()!=SWIM) act(SWIM); roam(.16); return; }
        var ship=ship(foe);
        Vec3 goal=ship!=null?Ships.centre(ship):foe.position();
        double gap=water(foe,ship),hull=ship==null?0:Ships.half(ship);
        double sea=sea();
        boolean rage=getHealth()<getMaxHealth()*.5;
        boolean armed=!flag(CRACK_L) || !flag(CRACK_R);
        int t=t();
        wait--;
        switch(act()) {
            case SWIM -> {
                aim(foe.getEyePosition());
                if(wait>0) { circle(goal,22+hull,.42,side,sea-4.5); return; }
                if(gap>(ship==null?15:9)) { swim(headingTo(foe.position()),gap<14?.3:.55,sea-4); if(gap<42 && gap>22 && dice.nextInt(50)==0) { act(DASH); wait=90; } return; }
                if(!armed) { act(dice.nextBoolean()?DASH:TAIL); wait=50; return; }
                act(REAR);
                GiantSounds.play(level,position(),GiantSounds.CHARGE,4,1.3f);
            }
            case REAR -> {
                hold(goal,sea);
                aim(foe.getEyePosition());
                if(t<26) return;
                int pick=dice.nextInt(rage?4:3);
                act(gap>19?TAIL:pick==0?THUNDER:pick==3?FLURRY:blows++%4==3?TAIL:JAB);
            }
            case JAB -> {
                hold(goal,sea);
                if(t<JAB_HIT-5) aim(foe.getEyePosition());
                if(t==JAB_HIT) punch(level,ship,0,aim(),4.2,13,16,3);
                if(t>44) next(24,rage);
            }
            case THUNDER -> {
                hold(goal,sea);
                if(t<THUNDER_HIT-9) aim(foe.getEyePosition());
                if(t==4) GiantSounds.play(level,fist(0),GiantSounds.CHARGE,6,.7f);
                if(t>10 && t<THUNDER_HIT && t%3==0) for(int q=0;q<2;q++) if(!flag(q)) Fx.send(level,Fx.Kind.GLOW,fist(q),Vec3.ZERO,1.2+t*.05,0x9feaff,8);
                // Somebody holds a lens to its eyes: it strikes at the thing in there, which is itself.
                if(t>14 && t<THUNDER_HIT-4 && t%4==0) for(var p:level.players()) if(p.isUsingItem() && p.getUseItem().is(Items.SPYGLASS) && gazed(p)) {
                    int q=flag(CRACK_L)?1:0;
                    if(!flag(q)) { crack(q,fist(q)); if(p instanceof ServerPlayer seen) Feats.give(seen,"segredo_tamarutaca"); return; }
                }
                if(t==THUNDER_HIT) {
                    punch(level,ship,flag(CRACK_L)?1:0,aim(),7.5,24,34,8);
                    Fx.send(level,Fx.Kind.FLASH,aim(),Vec3.ZERO,.8,0xd8fbff,9);
                }
                // The echo: the hole in the water shuts and strikes a second time.
                if(t==THUNDER_HIT+9) { Fx.send(level,Fx.Kind.SHOCK,aim(),Vec3.ZERO,15,0x86d8ff,16); burst(aim(),9,8,.8); GiantSounds.play(level,aim(),GiantSounds.BOOM,5,1.5f); }
                if(t>THUNDER_HIT+14) { if(ship!=null && flat(aim())<30 && dice.nextInt(2)==0) act(STUCK); else next(50,rage); }
            }
            case FLURRY -> {
                hold(goal,sea);
                if(t>=14 && t<74 && (t-14)%6==2) {
                    aim(foe.getEyePosition().add(dice.nextGaussian()*1.6,dice.nextGaussian()*.5,dice.nextGaussian()*1.6));
                    int q=(t-14)/6%2;
                    if(!flag(q)) punch(level,ship,q,aim(),2.8,7,9,1.2);
                }
                if(t>92) next(60,true);
            }
            case DASH -> {
                double a=headingTo(goal);
                if(t==1) GiantSounds.play(level,position(),GiantSounds.HISS,4,1.2f);
                if(t<9) { wantYaw=(float)a; wantSpeed=.1; }
                else if(t<30) { wantSpeed=1.5; speed=Math.max(speed,1.2); wantY=sea-3.5; blow("front|a|head",.8,12,1.4); if(t%2==0) Fx.send(level,Fx.Kind.BUBBLES,position(),ahead().scale(-.2),4,0xffffff,24); }
                else { wantSpeed=.3; if(t>50) next(30,rage); }
            }
            case TAIL -> {
                hold(goal,sea);
                if(t==TAIL_HIT) {
                    var fan=at("fan");
                    GiantSounds.play(level,fan,GiantSounds.CRASH,5,1);
                    Fx.send(level,Fx.Kind.SPLASH,new Vec3(fan.x,sea,fan.z),Vec3.ZERO,8,0xffffff,34);
                    var to=goal.subtract(fan).multiply(1,0,1).normalize();
                    for(int i=1;i<5;i++) Fx.send(level,Fx.Kind.SPRAY,fan.add(to.scale(i*3)).add(0,2,0),to.scale(.9).add(0,.35,0),3,0xffffff,26);
                    burst(fan.add(to.scale(9)),13,9,2.2);
                    if(ship!=null) Ships.push(ship,fan.lerp(goal,.7),to.scale(3.4).add(0,.8,0));
                }
                if(t>58) next(36,rage);
            }
            case STUCK -> {
                wantSpeed=0; wantY=sea-2.6;
                if(t>84) next(30,rage);
            }
            default -> act(SWIM);
        }
    }
    private void next(int rest,boolean rage) {
        act(SWIM);
        wait=rage?rest/2:rest;
        side=dice.nextBoolean()?1:-1;
    }
    /** Stays up in front of its prey. */
    private void hold(Vec3 goal,double sea) { wantYaw=(float)headingTo(getTarget()!=null?getTarget().position():goal); wantSpeed=0; speed*=.9; wantY=sea-3; }
    private boolean gazed(ServerPlayer p) {
        var hit=Strike.ray(this,p.getEyePosition(),p.getEyePosition().add(p.getLookAngle().scale(70)));
        return hit!=null && (body.hunks[hit.hunk()].part.startsWith("eye") || body.hunks[hit.hunk()].part.startsWith("head"));
    }
    private void punch(ServerLevel level,ServerSubLevel ship,int q,Vec3 to,double wide,double damage,double hull,double shove) {
        var from=fist(q);
        var way=to.subtract(from);
        double reach=16;
        if(way.length()>reach) to=from.add(way.normalize().scale(reach));
        var dir=way.normalize();
        GiantSounds.play(level,to,GiantSounds.BOOM,5,1.15f);
        GiantSounds.play(level,from,GiantSounds.CRACK,4,1.3f);
        Fx.send(level,Fx.Kind.SHOCK,to,Vec3.ZERO,wide*1.6,0xcdf6ff,12);
        Fx.send(level,Fx.Kind.BEAM,from,to.subtract(from),.9,0xbdf2ff,7);
        Fx.send(level,Fx.Kind.SHAKE,to,.5+shove*.08);
        double sea=sea();
        if(to.y<sea+5) {
            Fx.send(level,Fx.Kind.SPLASH,new Vec3(to.x,sea,to.z),Vec3.ZERO,wide,0xffffff,26);
            com.toin.piratesableseas.api.water.SeaWater.wave(level,to,dir,wide*.8,Math.min(3,wide*.35));
        }
        burst(to,wide,damage,1.1+shove*.12);
        blow("club",1.2,damage,1.2);
        if(ship==null) for(var s:Ships.near(level,new net.minecraft.world.phys.AABB(to,to).inflate(wide))) ship=s;
        if(ship!=null && Ships.smash(level,ship,to,Math.min(3.4,wide*.55),hull,this)>0) Ships.push(ship,to,dir.multiply(1,.35,1).scale(shove));
    }
}
