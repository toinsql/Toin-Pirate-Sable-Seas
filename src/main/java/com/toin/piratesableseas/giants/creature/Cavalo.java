package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.SeahorseAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.SeahorseAnim;
import com.toin.piratesableseas.giants.body.*;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Cavalo-Marinho-Rei. Bow to it and it bows back. Then it is a mount that fights: the tail answers when the rider swings. */
public final class Cavalo extends Giant {
    private UUID friend;
    private int kneel,shy;
    public Cavalo(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new SeahorseAnim());
        width=6; cruise=3; draft=14; turnMost=2.6f; thrust=.035; climb=.3;
    }
    @Override protected double weight() { return 3000; }
    @Override protected double ram() { return .6; }
    @Override protected float pace() { return .06f+m.speed*.3f; }
    @Override protected float deadRoll() { return 8; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) { return h.weak()?1.8f:h.armor()?.45f:.9f; }
    @Override public boolean hurt(DamageSource by,float amount) { return by.getEntity()!=null && by.getEntity()==getFirstPassenger()?false:super.hurt(by,amount); }
    @Override protected InteractionResult touched(Player player,InteractionHand hand,Body.Hunk h,Vec3 at) {
        if(level().isClientSide) return InteractionResult.SUCCESS;
        if(!player.getUUID().equals(friend) || isVehicle() || player.isShiftKeyDown()) return InteractionResult.PASS;
        player.startRiding(this,true);
        GiantSounds.play((ServerLevel)level(),at,GiantSounds.SONG,3,2);
        return InteractionResult.CONSUME;
    }
    /** On the neck, right behind the head. */
    @Override protected void positionRider(Entity e,Entity.MoveFunction move) {
        if(solid==null) { super.positionRider(e,move); return; }
        var own=part("plate1");
        for(int i=0;i<own.length;i++) if(own[i] && solid.reach(i)>0) {
            var c=solid.middle(i);
            var back=ahead();
            move.accept(e,c[0]-back.x*2.9,c[1]+.4,c[2]-back.z*2.9);
            return;
        }
    }
    @Override protected boolean canAddPassenger(Entity e) { return getPassengers().isEmpty(); }
    @Override protected boolean canRide(Entity e) { return false; }
    @Override public LivingEntity getControllingPassenger() { return null; }
    @Override public boolean shouldRiderSit() { return true; }
    @Override public boolean dismountsUnderwater() { return false; }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity e) { return e.position().add(0,1,0); }

    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        int t=t();
        if(shy>0) shy--;
        if(getFirstPassenger() instanceof ServerPlayer p) {
            ride(level,p,sea,t);
            return;
        }
        switch(act()) {
            case SWIM -> {
                roam(shy>0?.5:.12);
                if(pain>14) { pain=0; friend=null; shy=1200; act(WHIP); aimNearest(level); return; }
                if(shy>0 || tickCount%4!=0) return;
                Player near=null;
                for(var p:level.players()) if(!p.isSpectator() && p.distanceToSqr(this)<26*26) near=p;
                if(near==null) { kneel=0; return; }
                // It waits, looking at whoever came, until they show some manners.
                swim(headingTo(near.position()),flat(near.position())>13?.12:0,sea-1);
                boolean bow=near.isShiftKeyDown() && near.getLookAngle().dot(at("head").subtract(near.getEyePosition()).normalize())>.7;
                kneel=bow?kneel+4:0;
                if(kneel>=28) {
                    kneel=0;
                    friend=near.getUUID();
                    act(BOW);
                    GiantSounds.play(level,at("head"),GiantSounds.CHIME,4,.6f);
                    near.displayClientMessage(Component.translatable("message.sableseas.cavalo.bow"),true);
                    if(near instanceof net.minecraft.server.level.ServerPlayer s) com.toin.piratesableseas.giants.Feats.give(s,"amigo_cavalo");
                    loot(level,"secret",at("head"),near);
                }
            }
            case BOW -> { wantSpeed=0; if(t>110) act(SWIM); }
            case WHIP -> { lash(level,t); if(t>44) { act(SWIM); wantYaw+=180; } }
            default -> act(SWIM);
        }
    }
    private void ride(ServerLevel level,ServerPlayer p,double sea,int t) {
        double push=p.zza;
        boolean run=push>.1;
        float look=p.getXRot();
        double y=Math.clamp(getY()+(look>28?-.4*(look-28)*.12:look<-18?.5:0),sea-24,sea+1.5);
        swim(p.getYRot()-p.xxa*35,run?1.15:push<-.1?-.1:0,run || Math.abs(look)>18?y:Math.min(getY(),sea-.5));
        if(act()==WHIP) { lash(level,t); if(t>40) act(run?GALLOP:SWIM); return; }
        if(p.swinging && p.swingTime<2 && t>6) { act(WHIP); return; }
        if(run && act()!=GALLOP) act(GALLOP);
        if(!run && act()==GALLOP) act(SWIM);
        if(run && tickCount%6==0) Fx.send(level,Fx.Kind.SPRAY,new Vec3(getX(),sea,getZ()),ahead().scale(-.4).add(0,.4,0),2,0xffffff,18);
        p.resetFallDistance();
    }
    private void aimNearest(ServerLevel level) { var p=level.getNearestPlayer(this,40); if(p!=null) wantYaw=(float)headingTo(p.position()); }
    private void lash(ServerLevel level,int t) {
        if(t==10) GiantSounds.play(level,position(),GiantSounds.WIND,4,1.3f);
        if(t>=14 && t<=20) {
            // The rider is not in the way of the tail, but anything else is.
            if(getFirstPassenger()!=null) once(getFirstPassenger());
            if(blow("plate7|plate8",1.4,16,2.2)+clash("plate7|plate8|plate6",2.6,34)>0) { Fx.send(level,Fx.Kind.SHAKE,position(),.7); GiantSounds.play(level,at("plate8"),GiantSounds.CRACK,4,1); }
        }
        if(t==16) Fx.send(level,Fx.Kind.SHOCK,at("plate8"),Vec3.ZERO,7,0x9ff0ff,9);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); if(friend!=null) tag.putUUID("Friend",friend); }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); friend=tag.hasUUID("Friend")?tag.getUUID("Friend"):null; }
    @Override protected double born() { return 2; }
}
