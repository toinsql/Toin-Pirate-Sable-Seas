package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.SunfishAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.SunfishAnim;
import com.toin.piratesableseas.giants.body.Body;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Peixe-Lua-Jangada. Lies on its side in the sun, flat as a deck, waiting for somebody to brush the itch off. */
public final class PeixeLua extends Giant {
    private int brushed,lazy=300;
    public PeixeLua(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new SunfishAnim());
        width=9; cruise=12; draft=15; turnMost=1.1f; thrust=.012; climb=.16;
    }
    @Override protected double weight() { return 8000; }
    @Override protected double ram() { return .2; }
    @Override protected float pace() { return .05f+m.speed*.3f; }
    @Override protected float deadRoll() { return 0; }
    @Override protected double deadDepth() { return .6; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) { return h.weak()?1.8f:.8f; }
    @Override protected InteractionResult touched(Player player,InteractionHand hand,Body.Hunk h,Vec3 at) {
        var stack=player.getItemInHand(hand);
        if(!stack.is(Items.BRUSH) && !stack.is(GiantItems.KNIVES)) return InteractionResult.PASS;
        if(level() instanceof ServerLevel level && act()==BASK) {
            stack.hurtAndBreak(1,player,LivingEntity.getSlotForHand(hand));
            loot(level,"parasite",at,player);
            GiantSounds.play(level,at,GiantSounds.CHIP,1,1.4f);
            Fx.send(level,Fx.Kind.DEBRIS,at,new Vec3(0,1,0),.5,0xb8c4c0,16);
            if(++brushed==12) {
                player.displayClientMessage(Component.translatable("message.sableseas.peixelua.clean"),true);
                loot(level,"secret",at,player);
                act(FLIP);
                GiantSounds.play(level,at,GiantSounds.SONG,5,1.7f);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        int t=t();
        lazy--;
        if(thrown) {
            if(way.y<-.2 && getY()<sea+1) {
                thrown=false; speed=.3; climb=.16; lazy=700; act(SWIM);
                GiantSounds.play(level,position(),GiantSounds.CRASH,7,.8f);
                Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,15,0xffffff,44);
                Fx.send(level,Fx.Kind.RING,new Vec3(getX(),sea,getZ()),Vec3.ZERO,40,0xffffff,60);
                burst(position(),13,8,1.8);
                for(var s:Ships.near(level,getBoundingBox().inflate(12,4,12))) { var d=Ships.centre(s).subtract(position()).multiply(1,0,1).normalize(); Ships.push(s,Ships.centre(s).subtract(d.scale(3)),d.scale(3).add(0,1.4,0)); }
            }
            return;
        }
        switch(act()) {
            case SWIM -> {
                roam(.16);
                if(lazy<200) wantY=sea-3;
                if(pain>16) { leap(level,sea); return; }
                if(lazy<=0 && getY()>sea-5 && level.isDay()) act(BASK);
                else if(lazy<=0 && !level.isDay()) lazy=600;
            }
            case BASK -> {
                wantSpeed=0; wantY=sea-1.2;
                if(tickCount%300==0) GiantSounds.play(level,position(),GiantSounds.BREATH,3,1.6f);
                if(pain>0) { act(FLIP); return; }
                if(t>3600 && riders().isEmpty()) { lazy=2400; act(SWIM); }
            }
            case FLIP -> {
                wantSpeed=0;
                if(t>4 && t<24) for(var p:riders()) if(once(p)) fling(p,new Vec3(0,1,0),1.4);
                if(t==10) { Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,10,0xffffff,36); GiantSounds.play(level,position(),GiantSounds.SPLASH,6,.7f); }
                if(t>28) leap(level,sea);
            }
            case JUMP -> act(SWIM);
            default -> act(SWIM);
        }
    }
    private void leap(ServerLevel level,double sea) {
        if(Waters.depth(level,getX(),getZ())<draft) { act(SWIM); lazy=900; pain=0; return; }
        thrown=true;
        way=ahead().scale(.4).add(0,1.15,0);
        act(JUMP);
        Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,11,0xffffff,40);
        GiantSounds.play(level,position(),GiantSounds.SPLASH,7,.6f);
    }
    @Override protected double born() { return 3; }
}
