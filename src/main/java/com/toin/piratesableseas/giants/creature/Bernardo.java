package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.HermitAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.HermitAnim;
import com.toin.piratesableseas.giants.body.Body;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/**
 * Bernardo, o Eremita. Sink the galleon off its back and what is left is a very large, very pink, very embarrassed crab.
 * Or board it: the captain's cabin is still locked from the outside.
 */
public final class Bernardo extends Giant {
    private float galleon=300;
    private int round,side=1;
    private boolean looted;
    @Override protected float[] wear() { return new float[]{galleon,looted?1:0}; }
    @Override protected void wear(float[] kept) { galleon=kept[0]; looted=kept[1]>0; }
    private final List<Integer> guns=new ArrayList<>();
    public Bernardo(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new HermitAnim());
        width=19; cruise=.4; draft=16; turnMost=1.5f; thrust=.02; climb=.2;
        for(int i=0;i<body.hunks.length;i++) if(body.hunks[i].part.equals("gun") && !body.hunks[i].bone() && (guns.isEmpty() || i%3==guns.get(0)%3)) guns.add(i);
    }
    private boolean bare() { return flag(BARE); }
    @Override protected double weight() { return bare()?9000:46000; }
    @Override protected double ram() { return act()==SPIN?2.2:.8; }
    @Override protected BossEvent.BossBarColor colour() { return BossEvent.BossBarColor.RED; }
    @Override protected float pace() { return .06f+m.speed*.5f; }
    @Override public int blood() { return 0x3a7ab0; }
    @Override protected float deadRoll() { return 14; }
    @Override protected double deadDepth() { return 1.5; }
    private static boolean wood(Body.Hunk h) { return h.cut>=6; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) {
        if(wood(h)) {
            boolean axe=by.getEntity() instanceof LivingEntity e && by.getDirectEntity()==e && e.getMainHandItem().is(ItemTags.AXES);
            wreck(amount*(Strike.blunt(by)?1.8f:axe?1.7f:by.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) || by.getDirectEntity()!=null && by.getDirectEntity().isOnFire()?1.2f:.45f),by);
            return 0;
        }
        if(act()==HIDE || act()==SPIN) return h.weak()?.5f:.08f;
        if(bare()) return h.weak()?2.4f:h.armor()?.7f:1.3f;
        return h.weak()?1.7f:h.armor()?.35f:.8f;
    }
    private void wreck(float amount,DamageSource by) {
        if(bare() || carcass()) return;
        float before=galleon;
        galleon-=amount;
        var level=(ServerLevel)level();
        Fx.send(level,Fx.Kind.DEBRIS,any("hull|deck|cabin"),new Vec3(0,1,0),1.2,0x76583a,24);
        if((int)(before/75)!=(int)(Math.max(0,galleon)/75)) { GiantSounds.play(level,at("mast"),GiantSounds.CRACK,7,.5f); if(galleon>0 && galleon<150) lose(11); }
        if(galleon>0) return;
        // The whole ship comes down.
        for(int c=6;c<=11;c++) lose(c);
        flag(BARE,true);
        for(int i=0;i<7;i++) { var p=position().add(dice.nextGaussian()*7,8+dice.nextGaussian()*5,dice.nextGaussian()*8); Fx.send(level,Fx.Kind.DEBRIS,p,new Vec3(0,1,0),5,0x76583a,70); if(i%2==0) Fx.send(level,Fx.Kind.BLAST,p,Vec3.ZERO,5,0xffa040,30); }
        Fx.send(level,Fx.Kind.SHAKE,position(),1.8);
        GiantSounds.play(level,position(),GiantSounds.BOOM,9,.5f);
        GiantSounds.play(level,position(),GiantSounds.CRACK,9,.4f);
        GiantSounds.play(level,position(),GiantSounds.SCREECH,9,1.3f);
        loot(level,"galleon",position().add(0,12,0),by.getEntity());
        act(NAKED);
        for(var p:level.players()) if(p.distanceToSqr(this)<100*100) p.displayClientMessage(Component.translatable("message.sableseas.bernardo.bare"),true);
    }
    @Override protected InteractionResult touched(Player player,InteractionHand hand,Body.Hunk h,Vec3 at) {
        if(!h.part.equals("door") || looted) return InteractionResult.PASS;
        if(level() instanceof ServerLevel level) {
            looted=true;
            for(int i=0;i<2;i++) loot(level,"secret",at,player);
            GiantSounds.play(level,at,GiantSounds.CHIP,3,.6f);
            player.displayClientMessage(Component.translatable("message.sableseas.bernardo.cabin"),true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override protected void think() {
        var level=(ServerLevel)level();
        var foe=prey(100);
        double sea=sea();
        int t=t();
        wait--;
        wantY=sea+(bare()?-1.4:-.4);
        if(foe==null) { if(act()!=SWIM) act(SWIM); roam(.16); wantY=sea-.4; return; }
        var ship=ship(foe);
        Vec3 goal=ship!=null?Ships.centre(ship):foe.position();
        double gap=water(foe,ship),size=ship==null?0:Ships.half(ship);
        switch(act()) {
            case SWIM -> {
                aim(foe.getEyePosition());
                if(!bare() && pain>70) { act(HIDE); GiantSounds.play(level,position(),GiantSounds.CLANG,7,.4f); return; }
                if(wait>0) { circle(goal,(bare()?20:30)+size,bare()?.8:.32,side,wantY); return; }
                int n=round;
                if(!bare() && n%3!=2) {
                    if(gap>40 || gap<12) { swim(headingTo(goal)+(gap<12?150:0),.38,wantY); if(gap<12) { round++; } return; }
                    round++;
                    act(BROADSIDE);
                    return;
                }
                if(gap>(ship==null?17:13)) { swim(headingTo(foe.position()),bare()?.75:.4,wantY); return; }
                round++;
                act(dice.nextInt(3)==0?SNIP:CRUSH);
            }
            case BROADSIDE -> {
                // Turns its side first; the lids go up, and then all at once.
                if(t<30) wantYaw=(float)headingTo(goal)+90*side;
                wantSpeed=.05;
                if(t==6) GiantSounds.play(level,position(),GiantSounds.WHISPER,6,.6f);
                if(t>=30 && t<=72 && t%7==2) fire(level,foe,(t-30)/7);
                if(t>96) next(60);
            }
            case CRUSH -> {
                wantYaw=(float)headingTo(foe.position())-20; wantSpeed=0;
                if(t<20) aim(foe.position());
                if(t==12) GiantSounds.play(level,position(),GiantSounds.CHARGE,5,.5f);
                if(t>=CRUSH_HIT-3 && t<=CRUSH_HIT+2) blow("claw|arm",1.4,18,1.8);
                if(t==CRUSH_HIT) {
                    var at=at("claw");
                    GiantSounds.play(level,at,GiantSounds.CRASH,7,.7f);
                    Fx.send(level,Fx.Kind.SHAKE,at,1.3);
                    if(at.y<sea+4) Fx.send(level,Fx.Kind.SPLASH,new Vec3(at.x,sea,at.z),Vec3.ZERO,10,0xffffff,38);
                    wash(at,10);
                    burst(at,6,10,1.6);
                    for(var s:Ships.near(level,new AABB(at,at).inflate(6))) for(int i=0;i<5;i++) { var p=at.lerp(Ships.centre(s),i*.13); if(Ships.smash(level,s,p,3,34,this)>0) { Ships.push(s,p,new Vec3(0,-3.4,0)); Fx.send(level,Fx.Kind.DEBRIS,p,new Vec3(0,1,0),2.6,0x9a7650,34); break; } }
                }
                if(t>66) next(bare()?14:40);
            }
            case SNIP -> {
                wantYaw=(float)headingTo(foe.position())+16; wantSpeed=0;
                if(t>=SNIP_HIT-3 && t<=SNIP_HIT+3) blow("claw",1.5,14,1.3);
                if(t==SNIP_HIT) GiantSounds.play(level,at("claw"),GiantSounds.CLANG,6,1.1f);
                if(t>34) { if(bare() && dice.nextInt(2)==0) act(SNIP); else next(20); }
            }
            case HIDE -> { wantSpeed=0; if(t>70) { act(SPIN); GiantSounds.play(level,position(),GiantSounds.ROAR,8,.7f); } }
            case SPIN -> {
                // A galleon spinning like a top, looking for company.
                wantSpeed=.9; speed=Math.max(speed,.5);
                double to=headingTo(goal);
                m.yaw+=17; wantYaw=m.yaw;
                double a=Math.toRadians(to);
                shove=shove.add(-Math.sin(a)*.11,0,Math.cos(a)*.11); speed=0; wantSpeed=0;
                if(t%4==0) Fx.send(level,Fx.Kind.SPRAY,new Vec3(getX(),sea,getZ()).add(dice.nextGaussian()*8,.5,dice.nextGaussian()*8),new Vec3(0,.5,0),4,0xffffff,20);
                if(t%16==0) act0();
                blow("hull|leg|claw|gun",.6,9,2.6);
                if(t>110) next(80);
            }
            case NAKED -> { wantSpeed=.5; wantYaw=(float)headingTo(foe.position())+180; if(t>70) next(10); }
            default -> act(SWIM);
        }
    }
    private void act0() { GiantSounds.play((ServerLevel)level(),position(),GiantSounds.WIND,6,.8f); }
    private void next(int rest) { act(SWIM); wait=rest; side=dice.nextBoolean()?1:-1; }
    private void fire(ServerLevel level,ServerPlayer foe,int n) {
        // Only the guns that look at the prey.
        var to=foe.position().add(foe.getDeltaMovement().multiply(14,0,14)).add(dice.nextGaussian()*3.6,.6,dice.nextGaussian()*3.6);
        Vec3 best=null;
        double d=1e9;
        int k=0;
        for(int i:guns) {
            if(solid.reach(i)==0) continue;
            var c=solid.middle(i);
            var p=new Vec3(c[0],c[1],c[2]);
            double q=p.distanceTo(to)+(k++%4==n%4?0:9);
            if(q<d) { d=q; best=p; }
        }
        if(best==null) return;
        Fx.send(level,Fx.Kind.BLAST,best,to.subtract(best).normalize(),3,0xffb050,16);
        Fx.send(level,Fx.Kind.MIST,best,to.subtract(best).normalize().scale(.4),3.4,0xd8d8d0,60);
        GiantSounds.play(level,best,GiantSounds.BOOM,7,.9f+dice.nextFloat()*.2f);
        lob(best,to,2+best.distanceTo(to)*.09,(int)Math.max(10,best.distanceTo(to)/1.7),4,12,30,0x2a2a2e);
    }
    @Override protected double born() { return 1; }
}
