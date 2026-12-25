package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.crew.CrewPose.Act;
import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.hull.HullDamageData;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.phys.*;

/** Sees who is bleeding or taking water, throws potions over the rail and sends carpenters across to plug the holes. */
class Medics extends Social {
    record Settings(Manner manner,ResourceLocation potion,boolean repair) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Manner.codec(110,12_000).forGetter(Settings::manner),
                ResourceLocation.CODEC.optionalFieldOf("potion",ResourceLocation.withDefaultNamespace("healing")).forGetter(Settings::potion),
                Codec.BOOL.optionalFieldOf("repair",true).forGetter(Settings::repair)).apply(i,Settings::new));
    }
    private final Settings rules;
    private final Map<Sailor,BlockPos> work=new HashMap<>(),stands=new HashMap<>();
    private final Map<Sailor,Integer> done=new HashMap<>();
    protected ServerSubLevel patient;
    private long dose,idle;
    private boolean leaving;

    Medics(CrewedShip ship,Settings rules) { this(ship,rules,"heal"); }
    protected Medics(CrewedShip ship,Settings rules,String kind) { super(ship,rules.manner,kind); this.rules=rules; }

    @Override protected double room() { return 2; }
    private static boolean hurt(ServerPlayer p) { return p.getHealth()<p.getMaxHealth()*.75; }
    protected List<HullDamageData.Damage> leaks(ServerSubLevel ship) {
        if(ship==null || !rules.repair) return List.of();
        var id=ship.getUniqueId().toString();
        return HullDamageData.get(crew.level).damage.values().stream().filter(d->d.shipId().equals(id) && d.leaks()).toList();
    }
    protected double water(ServerSubLevel ship) {
        var hold=ship==null || !rules.repair?null:ShipFloodManager.status(crew.level,ship.getUniqueId().toString());
        return hold==null || hold.interiorCells()==0?0:hold.volume()/hold.interiorCells();
    }
    @Override protected boolean wants(ServerPlayer player,ServerSubLevel under) { return hurt(player) || under!=null && under!=crew.ship && (!leaks(under).isEmpty() || water(under)>.04); }
    @Override protected void arrived() {
        patient=under(guest);
        if(patient==crew.ship) patient=null;
        leaving=false;
        idle=0;
        dose=met+20;
        done.clear();
    }

    @Override protected boolean serve(long now,double gap) {
        gesture(Role.CAPTAIN,Act.WAVE,ItemStack.EMPTY);
        boolean bleeding=nurse(now);
        var leaks=leaks(patient);
        boolean wet=patient!=null && !patient.isRemoved() && (!leaks.isEmpty() || water(patient)>.02);
        leaving|=now-met>2400;
        if(wet && !leaving) {
            var hands=new ArrayList<>(crew.sailors);
            hands.removeIf(s->s.role!=Role.SAILOR || !s.lent && !s.ready());
            for(var s:hands.subList(0,Math.min(3,hands.size()))) { s.lent=true; mend(s,leaks); }
        } else for(var s:List.copyOf(crew.sailors)) if(s.lent && !s.flying() && !s.free()) {
            work.remove(s);
            s.show(Act.NONE,BlockPos.ZERO);
            s.rearm();
            if(crew.cross(s.mob,crew.ship)) s.lent=false;
        }
        boolean away=crew.sailors.stream().anyMatch(Sailor::visiting);
        idle=bleeding || wet || away?now:idle==0?now:idle;
        if(now-idle>60) return after(now);
        return !(leaving && !away) && now-met<3400;
    }
    /** Potions for whoever bleeds. True while somebody does. */
    protected boolean nurse(long now) {
        boolean bleeding=false;
        for(var p:crew.level.players()) {
            if(p.isSpectator() || !p.isAlive() || crew.hostile(p) || !hurt(p) || p.distanceToSqr(crew.position())>24*24) continue;
            bleeding=true;
            if(now>=dose) { dose=now+50; pour(p); }
        }
        return bleeding;
    }
    /** Dry, healed and everybody back aboard. False says goodbye. */
    protected boolean after(long now) { crew.shout("healed"); return false; }
    private void mend(Sailor s,List<HullDamageData.Damage> leaks) {
        if(s.mob==null || s.flying() || s.free()) return;
        if(s.floor()!=patient) { s.show(Act.NONE,BlockPos.ZERO); crew.cross(s.mob,patient); return; }
        var goal=work.get(s);
        var hole=goal==null?null:leaks.stream().filter(d->d.pos()==goal.asLong()).findFirst().orElse(null);
        if(hole==null) {
            work.remove(s);
            for(var d:leaks) {
                var pos=BlockPos.of(d.pos());
                if(work.containsValue(pos)) continue;
                var stand=s.footing(pos.relative(d.outside().getOpposite()));
                if(stand==null) continue;
                work.put(s,pos);
                stands.put(s,stand);
                done.put(s,0);
                return;
            }
            bail(s);
            return;
        }
        var stand=stands.get(s);
        if(stand==null || !s.deck().stands(stand)) { work.remove(s); return; }
        s.go(s.deck().point(stand));
        if(!s.at(s.deck().point(stand))) return;
        s.face(goal.getCenter());
        s.show(Act.HAMMER,goal);
        if(done.merge(s,5,Integer::sum)%15==0) { s.swing(); sound(s,SoundEvents.WOOD_HIT); }
        if(done.get(s)<80) return;
        HullDamageData.get(crew.level).put(hole.repair(hole.outside().getOpposite(),false));
        work.remove(s);
    }
    /** Nothing left to plug within reach, so the buckets come out. */
    private void bail(Sailor s) {
        var id=patient.getUniqueId().toString();
        s.show(Act.HAUL,BlockPos.ZERO);
        s.carry(new ItemStack(Items.BUCKET));
        if(crew.level.getGameTime()%20>=5) return;
        var hold=ShipFloodManager.status(crew.level,id);
        for(int i=0,out=0;hold!=null && i<hold.interiorCells() && out<3;i++) if(ShipFloodManager.drain(crew.level,id,i,1)>0) out++;
        s.swing();
        sound(s,SoundEvents.BUCKET_EMPTY);
    }
    private void sound(Sailor s,SoundEvent sound) { crew.level.playSound(null,s.mob.getX(),s.mob.getY(),s.mob.getZ(),sound,SoundSource.NEUTRAL,.8f,.9f); }
    /** Flies past the healer's own people and breaks where it hits, not where it was a moment before. */
    private static final class Dose extends ThrownPotion {
        Dose(ServerLevel level,LivingEntity from) { super(level,from); }
        @Override protected boolean canHitEntity(Entity e) { return !e.getPersistentData().contains(Sailor.TAG) && super.canHitEntity(e); }
        @Override protected void onHit(HitResult hit) {
            var at=Sable.HELPER.projectOutOfSubLevel(level(),hit.getLocation());
            setPos(at.x,at.y,at.z);
            super.onHit(hit);
        }
    }
    private void pour(ServerPlayer p) {
        var mob=hand(Role.MARINE,Role.CAPTAIN);
        var potion=BuiltInRegistries.POTION.getHolder(rules.potion).orElse(null);
        if(mob==null || potion==null) return;
        var bottle=new Dose(crew.level,mob);
        bottle.setItem(PotionContents.createItemStack(Items.SPLASH_POTION,potion));
        // Harder the farther they are, and high enough to clear the rail.
        double far=Math.hypot(p.getX()-mob.getX(),p.getZ()-mob.getZ()),speed=Math.min(2,.6+far*.065),time=far/speed;
        var lead=crew.motion(p).scale(time);
        double x=p.getX()+lead.x-mob.getX(),y=p.getY()+1+lead.y-mob.getEyeY(),z=p.getZ()+lead.z-mob.getZ();
        bottle.shoot(x,y+.027*time*time,z,(float)speed,1);
        crew.level.addFreshEntity(bottle);
        mob.swing(InteractionHand.MAIN_HAND,true);
        crew.level.playSound(null,mob.blockPosition(),SoundEvents.WITCH_THROW,SoundSource.NEUTRAL,1,1.2f);
    }
    @Override protected void gone() {
        work.clear();
        for(var s:List.copyOf(crew.sailors)) if(s.visiting()) { s.lent=false; s.discharge(); crew.sailors.remove(s); }
        patient=null;
    }
}
