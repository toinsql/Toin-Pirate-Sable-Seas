package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.giants.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.*;

/**
 * Fog, and voices in it. While they sing your feet walk to the rail. What saved the sailors of the old stories saves
 * you too: wax in the ears (honeycomb), being tied to the mast (sneak against it), or playing louder than they sing.
 */
final class Sirens extends SeaEvent implements SeaEvents.Ears {
    private static final int VERSE=230,SUNG=130;
    private float music;
    private boolean beaten;
    private final Set<UUID> waxed=new HashSet<>();
    private final Map<UUID,Integer> tied=new HashMap<>();
    Sirens(ServerLevel level,ServerPlayer p) { super(level,p,VERSE*7+60); radius=85; }
    @Override protected SeaMood.Kind mood() { return SeaMood.Kind.SIRENS; }
    @Override protected boolean begin() { say("sereias.start"); voice(); return true; }
    /** Where this verse comes from. */
    private void voice() { double a=dice.nextDouble()*Math.PI*2; way=new Vec3(Math.cos(a),0,Math.sin(a)); }
    @Override protected void tick() {
        follow(.35);
        int v=t%VERSE;
        boolean sing=v<SUNG && t<VERSE*7 && !beaten;
        power=sing?1:.62f;
        music=Math.max(0,music-.12f);
        if(v==VERSE-1) voice();
        if(beaten) return;
        if(!sing) return;
        if(v==0 || v==62) for(var p:crowd()) GiantSounds.play(level,p.position().add(way.scale(14)).add(0,2,0),GiantSounds.SIREN,3.4f,.92f+dice.nextFloat()*.16f);
        for(var p:crowd()) {
            if(p.isCreative()) continue;
            if(waxed.contains(p.getUUID()) || com.toin.piratesableseas.navigation.Fittings.deaf(level,p)) continue;
            if(v==1) {
                var inv=p.getInventory();
                int slot=inv.findSlotMatchingItem(Items.HONEYCOMB.getDefaultInstance());
                if(slot>=0) {
                    inv.getItem(slot).shrink(1);
                    waxed.add(p.getUUID());
                    p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.sereias.wax"),true);
                    continue;
                }
            }
            if(p.isShiftKeyDown() && mast(p)) {
                int n=tied.merge(p.getUUID(),1,Integer::sum);
                if(n%20==1) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.sereias.tied",Math.min(100,n*100/(SUNG*3))),true);
                if(n==SUNG*3) {
                    // Heard the whole song and lived, like the one in the poem.
                    p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.sereias.heard"),false);
                    p.addEffect(new MobEffectInstance(MobEffects.LUCK,24000,2));
                    p.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER,12000,0));
                    loot("sereias",p.position().add(0,2,0),Vec3.ZERO,.1);
                    p.giveExperiencePoints(120);
                    Feats.give(p,"sereias");
                }
                continue;
            }
            // The feet go by themselves.
            boolean wet=p.isInWater();
            var d=way.scale(wet?.035:.062);
            p.setDeltaMovement(p.getDeltaMovement().add(d.x,!wet && p.horizontalCollision && p.onGround()?.42:0,d.z));
            p.hurtMarked=true;
            if(v%40==0) { p.addEffect(new MobEffectInstance(MobEffects.CONFUSION,90,0,true,false)); p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,50,1,true,false)); }
            if(wet && v%22==0) {
                // Down there they aren't singing any more.
                p.hurt(harm(),force(3));
                p.setDeltaMovement(p.getDeltaMovement().add(0,-.45,0));
                p.setAirSupply(Math.max(0,p.getAirSupply()-40));
                Fx.send(level,Fx.Kind.BUBBLES,p.position(),new Vec3(0,1,0),2,0xffc8e0,20);
                GiantSounds.play(level,p.position(),GiantSounds.HISS,1.4f,1.5f);
            }
        }
    }
    /** A post, a mast or a fence right beside. */
    private boolean mast(ServerPlayer p) {
        var ship=Ships.under(p);
        var at=ship==null?new org.joml.Vector3d(p.getX(),p.getY()+.6,p.getZ()):ship.logicalPose().transformPositionInverse(new org.joml.Vector3d(p.getX(),p.getY()+.6,p.getZ()));
        for(var q:BlockPos.betweenClosed(BlockPos.containing(at.x-.9,at.y,at.z-.9),BlockPos.containing(at.x+.9,at.y+1,at.z+.9))) {
            var s=level.getBlockState(q);
            if(s.is(BlockTags.LOGS) || s.getBlock() instanceof FenceBlock || s.getBlock() instanceof WallBlock || s.getBlock() instanceof ChainBlock) return true;
        }
        return false;
    }
    @Override public void sensed(Holder<GameEvent> what,Vec3 at) {
        if(at.distanceTo(centre)>radius) return;
        if(what.is(GameEvent.NOTE_BLOCK_PLAY)) play(7);
        else if(what.is(GameEvent.INSTRUMENT_PLAY)) play(45);
        else if(what.is(GameEvent.JUKEBOX_PLAY)) play(60);
    }
    @Override public void heard(SoundEvent sound,Vec3 at,float volume) { if(sound.getLocation().getPath().contains("bell") && !sound.getLocation().getNamespace().startsWith("sableseas") && at.distanceTo(centre)<radius) play(16); }
    private void play(float much) {
        if(beaten) return;
        music+=much;
        say("sereias.music",Math.min(100,Math.round(music)));
        if(music<100) return;
        beaten=true;
        life=t+120;
        for(var p:crowd()) {
            GiantSounds.play(level,p.position().add(way.scale(16)),GiantSounds.SCREECH,4,1.5f);
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.sereias.beaten"),false);
            p.giveExperiencePoints(90);
        }
        var p=target();
        var at=p==null?centre:p.position();
        loot("sereias",at.add(way.scale(6)).add(0,5,0),way.scale(-.25),.1);
    }
}
