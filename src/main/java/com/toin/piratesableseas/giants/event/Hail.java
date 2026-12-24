package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.giants.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;

/**
 * Stones of ice as big as a fist, then as big as a head. Planks crack where they are hit and give in after a while; glass
 * and sails go first. A roof, or the deck below, keeps you whole.
 */
final class Hail extends SeaEvent {
    private final Long2IntOpenHashMap worn=new Long2IntOpenHashMap();
    private int broken;
    /** Hail comes in squalls: half of the stones fall around one spot of each deck, and the spot moves. */
    private final Map<UUID,BlockPos> squall=new HashMap<>();
    Hail(ServerLevel level,ServerPlayer p) { super(level,p,1700); radius=95; way=new Vec3(dice.nextGaussian()*.25,0,dice.nextGaussian()*.25); }
    @Override protected SeaMood.Kind mood() { return SeaMood.Kind.HAIL; }
    @Override protected boolean begin() { say("granizo.start"); return true; }
    @Override protected void tick() {
        follow(.5);
        power=(float)Math.clamp(Math.min(t/300.,(life-t)/200.),0,1);
        if(t<80) return;
        for(var s:ships()) {
            var box=s.boundingBox();
            // Stones per second grow with the deck, up to a point.
            double area=Math.min(700,(box.maxX()-box.minX())*(box.maxZ()-box.minZ())),each=area*.0016*power;
            if(t%90==0 || !squall.containsKey(s.getUniqueId())) squall.put(s.getUniqueId(),Ships.crown(level,s,dice));
            for(int i=(int)each+(dice.nextDouble()<each%1?1:0);i>0;i--) strike(s);
        }
        if(t%11==0) for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(centre,centre).inflate(radius,40,radius),SeaEvent::fair)) {
            if(dice.nextFloat()>.35f*power || e.isUnderWater() || !level.canSeeSky(BlockPos.containing(e.getEyePosition())) || Math.hypot(e.getX()-centre.x,e.getZ()-centre.z)>radius) continue;
            var ship=Ships.under(e);
            if(ship!=null && Ships.covered(level,ship,e)) continue;
            // A helmet takes it, for a while.
            var head=e.getItemBySlot(EquipmentSlot.HEAD);
            if(!head.isEmpty() && head.isDamageableItem()) { head.hurtAndBreak(3,e,EquipmentSlot.HEAD); level.playSound(null,e.blockPosition(),SoundEvents.ANVIL_LAND,SoundSource.WEATHER,.25f,1.8f); if(dice.nextInt(3)>0) continue; }
            if(e.isBlocking() && e.getXRot()<-40) continue;
            e.hurt(harm(),force(2.5));
            Fx.send(level,Fx.Kind.DEBRIS,e.getEyePosition(),new Vec3(0,.5,0),.5,0xdff4ff,14);
        }
        // Once in a while a really big one, with something frozen inside.
        if(power>.7f && t%260==0 && ship() instanceof ServerSubLevel s) {
            var pos=Ships.crown(level,s,dice);
            if(pos==null) return;
            var at=Ships.out(s,pos,1.1);
            GiantSounds.play(level,at,GiantSounds.BOOM,3,1.5f);
            Fx.send(level,Fx.Kind.DEBRIS,at,new Vec3(0,1,0),3,0xdff4ff,40);
            Fx.send(level,Fx.Kind.SHAKE,at,.5);
            loot("granizo",at.add(0,.4,0),new Vec3(0,.25,0),.08);
            for(int i=0;i<4;i++) strike(s);
        }
    }
    private void strike(ServerSubLevel ship) {
        var eye=squall.get(ship.getUniqueId());
        var pos=eye!=null && dice.nextBoolean()?Ships.crown(level,ship,eye.getX()+(int)Math.round(dice.nextGaussian()*1.6),eye.getZ()+(int)Math.round(dice.nextGaussian()*1.6)):Ships.crown(level,ship,dice);
        if(pos==null) return;
        var s=level.getBlockState(pos);
        var at=Ships.out(ship,pos,1);
        Fx.send(level,Fx.Kind.DEBRIS,at,new Vec3(0,.6,0),.55,0xe6f7ff,14);
        if(dice.nextInt(3)==0) level.playSound(null,at.x,at.y,at.z,s.getSoundType().getHitSound(),SoundSource.WEATHER,.9f,.8f+dice.nextFloat()*.5f);
        if(!GiantsConfig.get(GiantsConfig.hurtShips) || s.hasBlockEntity() || s.getDestroySpeed(level,pos)<0) return;
        double hard=s.getDestroySpeed(level,pos);
        // Whatever drives the ship is left alone, and so is stone and metal.
        if(hard>3.5 || !s.getFluidState().isEmpty()) return;
        boolean frail=s.is(BlockTags.WOOL) || s.is(BlockTags.WOOL_CARPETS) || s.getBlock() instanceof TransparentBlock || s.getBlock() instanceof IronBarsBlock || s.is(BlockTags.LEAVES) || hard<=.8;
        int bite=frail?6:1+dice.nextInt(3),now=worn.addTo(pos.asLong(),bite)+bite;
        int stage=Math.min(9,now);
        var crack=new ClientboundBlockDestructionPacket(pos.hashCode(),pos,now>=10?-1:stage);
        for(var p:level.players()) if(p.position().distanceToSqr(at)<90*90) p.connection.send(crack);
        if(now<10) return;
        worn.remove(pos.asLong());
        if(++broken>45) return;
        level.levelEvent(2001,pos,Block.getId(s));
        level.destroyBlock(pos,true);
        GiantSounds.play(level,at,GiantSounds.CRACK,1.6f,1.1f);
        Fx.send(level,Fx.Kind.DEBRIS,at,new Vec3(0,.7,0),1.1,0x9a7650,24);
    }
    @Override protected void end() {
        // Cracks close again: the wood that held, held.
        for(long k:worn.keySet()) { var pos=BlockPos.of(k); var clear=new ClientboundBlockDestructionPacket(pos.hashCode(),pos,-1); for(var p:level.players()) p.connection.send(clear); }
        for(var s:ships()) for(int i=0;i<3;i++) { var pos=Ships.crown(level,s,dice); if(pos==null) continue; var at=Ships.out(s,pos,1.2); level.addFreshEntity(new ItemEntity(level,at.x,at.y,at.z,new ItemStack(dice.nextInt(4)==0?Items.BLUE_ICE:Items.PACKED_ICE,1+dice.nextInt(3)))); }
        say("granizo.end");
    }
}
