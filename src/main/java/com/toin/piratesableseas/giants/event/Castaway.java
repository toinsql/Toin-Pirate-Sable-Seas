package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.creature.*;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Somebody on a raft, waving. Bring food. Look at the feet first: the ones that drip aren't waiting to be saved. */
final class Castaway extends SeaEvent {
    static final String TAG="sableseas_castaway";
    private Jangada raft;
    private Villager man;
    private boolean trap,sprung,saved;
    Castaway(ServerLevel level,ServerPlayer p) { super(level,p,6000); radius=60; }
    @Override protected boolean begin() {
        var at=place(48,72,5);
        if(at==null) return false;
        raft=(Jangada)Giants.spawn(level,Creatures.JANGADA,at,dice.nextFloat()*360,true);
        if(raft==null) return false;
        trap=dice.nextInt(100)<28;
        man=EntityType.VILLAGER.create(level);
        man.moveTo(at.x,at.y+1.6,at.z,0,0);
        man.setVillagerData(man.getVillagerData().setProfession(List.of(VillagerProfession.CARTOGRAPHER,VillagerProfession.FISHERMAN,VillagerProfession.CLERIC,VillagerProfession.WEAPONSMITH).get(dice.nextInt(4))).setLevel(3));
        man.setCustomName(Component.translatable("entity.sableseas.castaway"));
        man.setPersistenceRequired();
        man.addTag(TAG);
        man.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,MobEffectInstance.INFINITE_DURATION,0,false,false));
        level.addFreshEntity(man);
        centre=at;
        for(var p:level.players()) if(p.distanceToSqr(at)<120*120) p.displayClientMessage(Component.translatable("message.sableseas.naufrago.start"),true);
        return true;
    }
    @Override protected void tick() {
        if(raft.isRemoved()) { stop(); return; }
        centre=raft.position();
        if(!man.isAlive() || man.isRemoved()) { if(!sprung) life=Math.min(life,t+1200); return; }
        // He stays on it, waves, and drips if he isn't what he seems.
        if(!saved && raft.solid!=null && Footing.under(raft.solid,man.getBoundingBox())<0 && t%10==0) man.teleportTo(raft.getX()+.9,raft.getY()+1.1,raft.getZ()+1.2);
        if(!saved && t%70==0) { man.swing(InteractionHand.MAIN_HAND); level.broadcastEntityEvent(man,(byte)14); }
        if(trap && t%12==0) Fx.send(level,Fx.Kind.SPRAY,man.position().add(0,.4,0),new Vec3(0,-.1,0),.45,0x5aa0b0,12);
        if(trap && !sprung) for(var p:level.players()) if(fair(p) && p.distanceToSqr(man)<5*5) { spring(p); break; }
    }
    private void spring(ServerPlayer p) {
        sprung=true;
        var at=man.position();
        man.discard();
        GiantSounds.play(level,at,GiantSounds.SCREECH,4,1.3f);
        Fx.send(level,Fx.Kind.MIST,at.add(0,1,0),Vec3.ZERO,3,0x2f5a5a,50);
        Fx.send(level,Fx.Kind.SPLASH,on(at.x,at.z),Vec3.ZERO,6,0xffffff,30);
        for(int i=0;i<4;i++) {
            var d=EntityType.DROWNED.create(level);
            d.moveTo(at.x+dice.nextGaussian()*2.4,at.y+.6,at.z+dice.nextGaussian()*2.4,0,0);
            if(i==0) { d.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.TRIDENT)); d.setDropChance(EquipmentSlot.MAINHAND,.35f); }
            d.setTarget(p);
            level.addFreshEntity(d);
        }
        p.displayClientMessage(Component.translatable("message.sableseas.naufrago.trap"),true);
        life=Math.min(life,t+900);
    }
    /** Food goes a long way. */
    static void feed(PlayerInteractEvent.EntityInteract event) {
        if(!event.getTarget().getTags().contains(TAG) || !(event.getLevel() instanceof ServerLevel level)) return;
        var item=event.getItemStack();
        if(!item.has(DataComponents.FOOD)) return;
        for(var e:SeaEvents.in(level)) if(e instanceof Castaway c && c.man==event.getTarget() && !c.saved && !c.trap) {
            c.saved=true;
            item.consume(1,event.getEntity());
            c.man.removeTag(TAG);
            c.man.eat(level,item.copyWithCount(1));
            GiantSounds.play(level,c.man.position(),GiantSounds.CHIME,1.6f,1.1f);
            level.broadcastEntityEvent(c.man,(byte)14);
            c.loot("naufrago",c.man.position().add(0,1.2,0),event.getEntity().position().subtract(c.man.position()).normalize().scale(.2),.05);
            ((ServerPlayer)event.getEntity()).giveExperiencePoints(80);
            Feats.give((ServerPlayer)event.getEntity(),"naufrago");
            event.getEntity().displayClientMessage(Component.translatable("message.sableseas.naufrago.saved"),false);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            c.life=Math.min(c.life,c.t+2400);
            return;
        }
    }
    @Override protected void end() {
        raft.sinking=true;
        if(man.isAlive() && !saved) man.discard();
        else if(saved && man.isAlive() && raft.solid!=null && Footing.under(raft.solid,man.getBoundingBox())>=0) { var p=target(); if(p!=null && p.distanceToSqr(man)<60*60) man.teleportTo(p.getX(),p.getY()+.2,p.getZ()); }
    }
}
