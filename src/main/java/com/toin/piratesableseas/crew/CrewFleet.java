package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.*;
import dev.ryanhcode.sable.sublevel.*;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import com.toin.piratesableseas.navigation.CrewRig;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Every crewed ship of one dimension. */
public final class CrewFleet {
    private static final Map<ServerLevel,CrewFleet> FLEETS=new IdentityHashMap<>();
    private static final Map<ResourceLocation,CaptainBrain.Factory> BRAINS=new ConcurrentHashMap<>();
    static { BRAINS.put(ShipDefinition.Behavior.CAPTAIN,ship->new Captain()); }

    final ServerLevel level;
    final SeaChart chart;
    private final Map<UUID,CrewShip> ships=new LinkedHashMap<>();
    private boolean observed;
    /** Microseconds per tick that every crew of this dimension takes together, smoothed. */
    double cost;

    private CrewFleet(ServerLevel level) { this.level=level; chart=new SeaChart(level); }
    public static CrewFleet of(ServerLevel level) { return FLEETS.computeIfAbsent(level,CrewFleet::new); }
    static void unload(ServerLevel level) {
        var fleet=FLEETS.remove(level);
        if(fleet!=null) fleet.ships.clear();
        CannonBridge.forget();
    }

    public Collection<CrewShip> ships() { return List.copyOf(ships.values()); }
    CrewShip at(SubLevel ship) { return ships.get(ship.getUniqueId()); }
    CrewShip ship(UUID id) { return ships.get(id); }

    /** Somebody lawful is under attack. foe is the ship or the player that did it. */
    record Call(Vec3 at,long time,UUID foe) {}
    Call call;
    private long flare;
    /** Red over the horizon. The guard comes when it is near enough to see it. */
    void distress(CrewShip victim,Entity by) {
        long now=level.getGameTime();
        if(by==null || !CrewConfig.lawful(victim.faction())) return;
        var foe=crewOf(by) instanceof CrewShip c?c.ship.getUniqueId():by.getUUID();
        if(foe.equals(victim.ship.getUniqueId())) return;
        call=new Call(victim.position(),now,foe);
        if(now-flare<500 && now>=flare || victim.mark()==null && !victim.underFire()) return;
        flare=now;
        victim.shout("help");
        Fireworks.flare(level,victim.position().add(0,6,0),0xff3020);
    }
    // ------------------------------------------------------------ combat mode
    /** Hulls in a fight with a crew, and when it was last seen going on. */
    private final Map<UUID,Long> fights=new HashMap<>();
    private static final int CALM=200;
    void fighting(SubLevel hull) {
        CrewRig.engage(level,hull);
        if(fights.put(hull.getUniqueId(),level.getGameTime())==null) call(hull,"begin",SoundEvents.BELL_BLOCK,.7f);
    }
    /** Once nobody has fought for a while the repairs may start, without the wait that a duel between players has. */
    private void peace(SubLevelContainer container) {
        long now=level.getGameTime();
        for(var it=fights.entrySet().iterator();it.hasNext();) {
            var fight=it.next();
            if(now-fight.getValue()<CALM) continue;
            it.remove();
            if(container.getSubLevel(fight.getKey()) instanceof SubLevel hull && CrewRig.settle(level,hull)) call(hull,"end",SoundEvents.PLAYER_LEVELUP,.8f);
        }
    }
    private void call(SubLevel hull,String word,net.minecraft.sounds.SoundEvent sound,float pitch) {
        for(var player:level.players()) {
            if(Sable.HELPER.getTrackingOrVehicleSubLevel(player)!=hull) continue;
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.battle."+word),true);
            player.playNotifySound(sound,net.minecraft.sounds.SoundSource.PLAYERS,.7f,pitch);
        }
    }
    /** The hull under whoever attacked, when it is not the victim's own. */
    private void battle(CrewShip crew,Entity by) {
        if(!(by instanceof ServerPlayer player) || player.isCreative() || player.isSpectator() || crew.resting()) return;
        fighting(crew.ship);
        var under=Sable.HELPER.getTrackingOrVehicleSubLevel(player);
        if(under!=null && under!=crew.ship) fighting(under);
    }
    /** Whether a blow on that block came from a crew. Grapeshot and shells may not tell whose they are, and then the fight that is going on does. */
    public static boolean blow(ServerLevel level,BlockPos pos,Entity by) {
        if(by!=null) return by.getPersistentData().contains(Sailor.TAG);
        var fleet=FLEETS.get(level);
        var hull=fleet==null || fleet.fights.isEmpty()?null:Sable.HELPER.getContaining(level,pos);
        return hull!=null && fleet.fights.containsKey(hull.getUniqueId());
    }

    public static CrewedShip crew(SubLevel ship) {
        return ship.getLevel() instanceof ServerLevel level && FLEETS.containsKey(level)?of(level).at(ship):null;
    }
    public static void registerRobbery(ResourceLocation id,Robbery robbery) { Thieves.register(id,robbery); }
    public static double wanted(ServerPlayer player) { return SeaLedger.points(player.serverLevel(),player.getUUID()); }
    public static void accuse(ServerPlayer player,double points) { SeaLedger.crime(player,points); }
    public static void registerBrain(ResourceLocation id,CaptainBrain.Factory brain) { BRAINS.put(id,brain); }
    public static boolean command(CrewedShip ship,ResourceLocation id) {
        if(!(ship instanceof CrewShip crew)) return false;
        var factory=id==null?null:BRAINS.get(id);
        crew.brain=factory==null?null:factory.create(ship);
        crew.brainId=factory==null?null:id;
        if(factory==null) crew.mood(CrewedShip.Mood.MANUAL);
        else if(crew.mood()==CrewedShip.Mood.MANUAL) crew.mood(CrewedShip.Mood.PATROL);
        return factory!=null || id==null;
    }

    /** A crew without orders on any ship. */
    public CrewedShip open(ServerSubLevel ship,String faction) {
        var known=at(ship);
        if(known!=null && known.active()) return known;
        var crew=new CrewShip(this,ship,null,null,faction,null,null);
        add(crew);
        return crew;
    }
    void add(CrewShip crew) { ships.put(crew.ship.getUniqueId(),crew); }
    void dismiss(CrewShip crew) { ships.remove(crew.ship.getUniqueId(),crew); }

    double surface(double x,double y,double z) {
        double at=SableSubLevelHandler.floodWaterSurface(level,x,y,z,level.getGameTime());
        return Double.isFinite(at) && Math.abs(at-level.getSeaLevel())<24?at:level.getSeaLevel()-.1;
    }

    // ------------------------------------------------------------ life of a dimension
    static void tick(ServerLevel level) {
        var container=SubLevelContainer.getContainer(level);
        if(container==null) return;
        var fleet=of(level);
        if(!fleet.observed) {
            fleet.observed=true;
            container.addObserver(new SubLevelObserver() {
                @Override public void onSubLevelRemoved(SubLevel ship,SubLevelRemovalReason reason) { fleet.removed(ship,reason); }
            });
        }
        if(!CrewConfig.on()) {
            for(var crew:fleet.ships()) crew.disband();
            return;
        }
        long begun=System.nanoTime();
        if(level.getGameTime()%10==0) fleet.adopt(container);
        if(!fleet.ships.isEmpty()) fleet.chart.tick();
        for(var crew:fleet.ships()) if(crew.active()) crew.tick();
        if(level.getGameTime()%20==0) fleet.peace(container);
        ShipTraffic.tick(fleet);
        fleet.cost+=((System.nanoTime()-begun)/1000.-fleet.cost)*.02;
    }
    /** Ships that came back from disk bring their crew in the user data that Sable keeps for them. */
    private void adopt(SubLevelContainer container) {
        for(var each:container.getAllSubLevels()) {
            if(!(each instanceof ServerSubLevel ship) || ship.isRemoved() || ships.containsKey(ship.getUniqueId())) continue;
            var data=ship.getUserDataTag();
            if(data==null || !data.contains(CrewShip.DATA)) continue;
            var tag=data.getCompound(CrewShip.DATA);
            var id=tag.contains("Ship")?ResourceLocation.tryParse(tag.getString("Ship")):null;
            var def=id==null?null:ShipDefinitions.get(id).orElse(null);
            var crew=new CrewShip(this,ship,id,def,tag.getString("Faction"),Direction.from2DDataValue(tag.getInt("Bow")),
                    tag.contains("Corner")?BlockPos.of(tag.getLong("Corner")):null);
            add(crew);
            crew.restore(tag);
            if(tag.contains("Brain")) command(crew,ResourceLocation.tryParse(tag.getString("Brain")));
            if(crew.sailors.isEmpty() && def!=null) crew.disband();
        }
    }
    private void removed(SubLevel ship,SubLevelRemovalReason reason) {
        var crew=ships.remove(ship.getUniqueId());
        if(crew==null) return;
        if(reason==SubLevelRemovalReason.UNLOADED) crew.unload();
        else crew.finish(CrewedShipEvent.Defeated.Cause.SUNK);
    }
    /** Called right before Sable writes a ship, so the crew on disk is never older than the hull. */
    public static void saving(ServerSubLevel ship) {
        if(!(crew(ship) instanceof CrewShip crew) || !crew.active() || crew.sailors.isEmpty()) return;
        var data=ship.getUserDataTag();
        data=data==null?new CompoundTag():data.copy();
        data.put(CrewShip.DATA,crew.save());
        ship.setUserDataTag(data);
    }

    // ------------------------------------------------------------ events
    /** The ship's save owns the crew. A second copy from the chunk must not come in. */
    static void joined(EntityJoinLevelEvent event) {
        if(event.loadedFromDisk() && !event.getLevel().isClientSide() && event.getEntity() instanceof Mob mob
                && mob.getPersistentData().contains(Sailor.TAG)) event.setCanceled(true);
    }
    static void seen(PlayerEvent.StartTracking event) {
        if(!(event.getEntity() instanceof ServerPlayer player) || !(event.getTarget() instanceof Mob mob)) return;
        var crew=crewOf(mob);
        var sailor=crew==null?null:crew.sailor(mob);
        if(sailor!=null && sailor.busy()) PacketDistributor.sendToPlayer(player,sailor.packet());
    }
    static CrewShip crewOf(Entity entity) {
        if(!(entity.level() instanceof ServerLevel level) || !entity.getPersistentData().contains(Sailor.TAG)) return null;
        return of(level).ships.get(entity.getPersistentData().getCompound(Sailor.TAG).getUUID("Ship"));
    }
    static void hurt(LivingDamageEvent.Post event) {
        var crew=crewOf(event.getEntity());
        if(crew==null) return;
        var by=event.getSource().getEntity();
        crew.provoke(by);
        crew.fleet.battle(crew,by);
        if(by instanceof ServerPlayer player && CrewConfig.lawful(crew.faction())) SeaLedger.crime(player,event.getEntity().isDeadOrDying()?4:.5);
        // One pirate less at sea makes up for something.
        else if(by instanceof ServerPlayer player && crew.def!=null && event.getEntity().isDeadOrDying()) SeaLedger.crime(player,-1);
        if(by instanceof LivingEntity foe && crewOf(foe)==null && foe.distanceToSqr(event.getEntity())<64) crew.defend(foe);
    }
    static void impact(ProjectileImpactEvent event) {
        if(event.getProjectile().level() instanceof ServerLevel level && event.getRayTraceResult() instanceof BlockHitResult hit)
            struck(level,hit.getBlockPos(),event.getProjectile());
    }
    /** Something hit a block. Big cannon rounds come here on their own road, without the vanilla event. */
    public static void struck(ServerLevel level,BlockPos pos,Entity shot) {
        var fleet=FLEETS.get(level);
        if(fleet==null || fleet.ships.isEmpty() || shot instanceof net.minecraft.world.entity.projectile.ThrownPotion bottle && kind(bottle)) return;
        var ship=Sable.HELPER.getContaining(level,pos);
        var crew=ship==null?null:fleet.at(ship);
        if(crew==null) return;
        var by=shot instanceof net.minecraft.world.entity.projectile.Projectile p?p.getOwner():shot;
        crew.provoke(by);
        fleet.battle(crew,by);
        if(by instanceof ServerPlayer player && CrewConfig.lawful(crew.faction())) SeaLedger.crime(player,.5);
    }
    private static boolean kind(net.minecraft.world.entity.projectile.ThrownPotion bottle) {
        var potion=bottle.getItem().getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS,net.minecraft.world.item.alchemy.PotionContents.EMPTY);
        for(var effect:potion.getAllEffects()) if(!effect.getEffect().value().isBeneficial()) return false;
        return true;
    }
    /** Somebody used a crew member. Whoever has nothing to say about it leaves the vanilla answer alone. */
    static void talked(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        var crew=event.getLevel().isClientSide()?null:crewOf(event.getTarget());
        if(crew==null || !(event.getTarget() instanceof Mob mob) || crew.resting()) return;
        for(var h:crew.habits.values()) if(h.talk(crew,mob,event.getEntity(),event.getHand())) {
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
    }
    /** Hands in somebody else's chest while they look on. */
    static void opened(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if(!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) return;
        var ship=Sable.HELPER.getContaining(level,event.getPos());
        var crew=ship==null?null:crew(ship) instanceof CrewShip c?c:null;
        if(crew==null || crew.def==null || crew.resting() || !CrewConfig.lawful(crew.faction()) || Goods.of(level,event.getPos())==null) return;
        crew.shout("mine");
        SeaLedger.crime(player,1);
    }
}
