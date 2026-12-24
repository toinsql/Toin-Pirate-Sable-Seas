package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.SharkAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.SharkAnim;
import com.toin.piratesableseas.giants.body.Body;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Tubarão-Constelação. The spots on its back are a chart, and it knows where every wreck lies. */
public final class Tubarao extends Giant {
    private BlockPos wreck;
    private int guide,asked;
    public Tubarao(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new SharkAnim());
        width=12; cruise=5.2; draft=14; turnMost=.9f; thrust=.01; climb=.14;
    }
    /** The shipwreck it is on its way to, or null. */
    public net.minecraft.core.BlockPos bound() { return guide>0?wreck:null; }
    @Override protected double weight() { return 30000; }
    @Override protected double ram() { return .3; }
    @Override protected float pace() { return .035f+m.speed*.24f; }
    @Override protected float deadRoll() { return 30; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) { return h.weak()?1.6f:.75f; }
    @Override protected InteractionResult touched(Player player,InteractionHand hand,Body.Hunk h,Vec3 at) {
        var stack=player.getItemInHand(hand);
        if(!(stack.is(Items.COMPASS) || stack.is(Items.SPYGLASS) || stack.is(Items.MAP) || stack.is(Items.RECOVERY_COMPASS)) || tickCount<asked) return InteractionResult.PASS;
        if(level() instanceof ServerLevel level) {
            asked=tickCount+600;
            wreck=level.findNearestMapStructure(StructureTags.DOLPHIN_LOCATED,blockPosition(),12,false);
            if(wreck==null) { player.displayClientMessage(Component.translatable("message.sableseas.tubarao.nothing"),true); return InteractionResult.SUCCESS; }
            guide=4800;
            act(POINT);
            int far=(int)Math.hypot(wreck.getX()-getX(),wreck.getZ()-getZ());
            player.displayClientMessage(Component.translatable("message.sableseas.tubarao.wreck",far),true);
            GiantSounds.play(level,at,GiantSounds.CHIME,5,.6f);
            // The chart lights up, star by star, and points.
            var way=new Vec3(wreck.getX()-getX(),0,wreck.getZ()-getZ()).normalize();
            var from=position().add(0,9,0);
            for(int i=0;i<7;i++) {
                var a=from.add(way.scale(i*7)).add(-way.z*Math.sin(i*2.1)*3,Math.sin(i*1.4)*1.5,way.x*Math.sin(i*2.1)*3);
                var b=from.add(way.scale((i+1)*7)).add(-way.z*Math.sin((i+1)*2.1)*3,Math.sin((i+1)*1.4)*1.5,way.x*Math.sin((i+1)*2.1)*3);
                Fx.send(level,Fx.Kind.GLOW,a,Vec3.ZERO,1.3,0xbfe0ff,150);
                if(i<6) Fx.send(level,Fx.Kind.BEAM,a,b.subtract(a),.14,0x9fd0ff,150);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        int t=t();
        if(guide>0 && wreck!=null) {
            guide--;
            double d=Math.hypot(wreck.getX()-getX(),wreck.getZ()-getZ());
            if(d<34) {
                guide=0;
                for(int i=0;i<5;i++) Fx.send(level,Fx.Kind.GLOW,new Vec3(wreck.getX()+.5,level.getSeaLevel()-4-i*4,wreck.getZ()+.5),Vec3.ZERO,3,0xbfe0ff,300);
                for(var p:riders()) { p.displayClientMessage(Component.translatable("message.sableseas.tubarao.here"),true); com.toin.piratesableseas.giants.Feats.give(p,"amigo_tubarao"); }
                GiantSounds.play(level,position(),GiantSounds.SONG,6,.9f);
            }
        }
        switch(act()) {
            case SWIM,POINT,FEED -> {
                if(guide>0) swim(headingTo(Vec3.atCenterOf(wreck)),riders().isEmpty()?.34:.62,sea-3.6);
                else if(!riders().isEmpty()) { roam(.24); wantY=sea-3.6; }
                else roam(.24);
                if(act()==POINT && t>60 || act()==FEED && t>400) act(SWIM);
                if(act()==SWIM && dice.nextInt(1800)==0) act(FEED);
                if(pain>26) { pain=0; act(ROLL); GiantSounds.play(level,position(),GiantSounds.GROWL,6,.5f); }
            }
            case ROLL -> {
                if(t==20 || t==40) { Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,12,0xffffff,40); GiantSounds.play(level,position(),GiantSounds.CRASH,6,.7f); }
                if(t>14 && t<50) blow("fin|fluke|body",.6,7,1.8);
                if(t>72) { act(SWIM); swim(m.yaw+120,.6,sea-20); guide=0; }
            }
            default -> act(SWIM);
        }
    }
}
