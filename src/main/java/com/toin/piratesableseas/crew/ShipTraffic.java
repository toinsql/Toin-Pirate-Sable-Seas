package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.CrewedShipEvent.Spawning.Reason;
import com.toin.piratesableseas.crew.ShipDefinition.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

/** Ships that appear by themselves: on the open sea, beside structures and at fixed points of the map. */
final class ShipTraffic extends SavedData {
    private static final Factory<ShipTraffic> FACTORY=new Factory<>(ShipTraffic::new,ShipTraffic::read);
    /** Game time of the last ship at each fixed place. */
    private final Map<String,Long> sites=new HashMap<>();
    private static final String GHOSTS="ghosts";
    private record Choice(ResourceLocation id,Spawn rule) {}

    static ShipTraffic get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY,"sableseas_ship_traffic"); }
    private static ShipTraffic read(CompoundTag tag,HolderLookup.Provider lookup) {
        var data=new ShipTraffic();
        var sites=tag.getCompound("Sites");
        for(var key:sites.getAllKeys()) data.sites.put(key,sites.getLong(key));
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup) {
        var out=new CompoundTag();
        sites.forEach(out::putLong);
        tag.put("Sites",out);
        return tag;
    }

    static void tick(CrewFleet fleet) {
        var level=fleet.level;
        long now=level.getGameTime();
        if(!CrewConfig.natural.get() || level.players().isEmpty() || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        if(now%100==7) places(fleet);
        if(now%CrewConfig.interval.get()!=0 || fleet.ships().size()>=CrewConfig.limit.get()) return;
        for(var player:level.players()) {
            if(player.isSpectator() || level.random.nextDouble()>=CrewConfig.chance.get()) continue;
            if(sea(fleet,player)) return;
        }
    }
    private static boolean allowed(ResourceLocation id,Spawn rule,ServerLevel level) {
        // Peaceful worlds would strip a pirate ship of its crew on the first tick.
        if(level.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL && ShipDefinitions.get(id).stream().flatMap(d->d.crew().stream())
                .anyMatch(h->!net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(h.entity()).getCategory().isFriendly())) return false;
        // One haunted ship at a time: the cursed crew stays away while the translucent one is about.
        if(ShipDefinitions.get(id).filter(d->d.allegiance().faction().equals(GHOSTS)).isPresent()
                && com.toin.piratesableseas.giants.event.SeaEvents.in(level).stream().anyMatch(e->"navio_fantasma".equals(e.name))) return false;
        if(!rule.months().isEmpty() && !rule.months().contains(java.time.LocalDate.now().getMonthValue())) return false;
        return rule.weight()>0 && rule.dimension().equals(level.dimension().location()) && !(rule.nightOnly() && !level.isNight())
                && !CrewConfig.blocked.get().contains(id.toString());
    }

    /** Far enough to come over the horizon, close enough to be loaded. */
    static boolean sea(CrewFleet fleet,ServerPlayer player) {
        var level=fleet.level;
        double view=Math.min(180,level.getServer().getPlayerList().getViewDistance()*16-40);
        for(int i=0;i<12;i++) {
            double angle=level.random.nextDouble()*Math.PI*2,far=view*(.7+.3*level.random.nextDouble());
            double x=player.getX()+Math.cos(angle)*far,z=player.getZ()+Math.sin(angle)*far;
            if(level.players().stream().anyMatch(p->p.distanceToSqr(x,p.getY(),z)<72*72) || crowded(fleet,x,z)) continue;
            if(!loaded(level,x,z)) continue;
            var biome=level.getBiome(BlockPos.containing(x,level.getSeaLevel()-1,z));
            var choices=new ArrayList<Choice>();
            int total=0;
            for(var ship:ShipDefinitions.all().entrySet()) for(var rule:ship.getValue().spawns()) {
                if(rule.place()!=Place.SEA || !allowed(ship.getKey(),rule,level) || rule.biomes().stream().noneMatch(b->matches(biome,b))) continue;
                if(!deep(fleet,x,z,ship.getValue().handling().draft())) continue;
                choices.add(new Choice(ship.getKey(),rule));
                total+=rule.weight();
            }
            if(total==0) continue;
            int left=level.random.nextInt(total);
            for(var choice:choices) if((left-=choice.rule.weight())<0)
                return ShipLauncher.convoy(level,choice.id,new Vec3(x,level.getSeaLevel(),z),level.random.nextInt(360)-180,Reason.NATURAL).isPresent();
        }
        return false;
    }
    /** The whole hull has to land on loaded water, not only its middle. */
    private static boolean loaded(ServerLevel level,double x,double z) {
        for(int dx=-24;dx<=24;dx+=16) for(int dz=-24;dz<=24;dz+=16)
            if(level.getChunkSource().getChunkNow((int)Math.floor(x+dx)>>4,(int)Math.floor(z+dz)>>4)==null) return false;
        return true;
    }
    private static boolean matches(Holder<net.minecraft.world.level.biome.Biome> biome,String rule) {
        if(rule.startsWith("#")) { var id=ResourceLocation.tryParse(rule.substring(1)); return id!=null && biome.is(TagKey.create(Registries.BIOME,id)); }
        var id=ResourceLocation.tryParse(rule);
        return id!=null && biome.is(id);
    }
    private static boolean crowded(CrewFleet fleet,double x,double z) {
        double far=CrewConfig.distance.get();
        return fleet.ships().stream().anyMatch(s->Math.hypot(s.position().x-x,s.position().z-z)<far);
    }
    /** Room for the whole hull and for the first turn. */
    static boolean deep(CrewFleet fleet,double x,double z,double draft) {
        for(int dx=-24;dx<=24;dx+=8) for(int dz=-24;dz<=24;dz+=8)
            if(!fleet.chart.known(x+dx,z+dz) || !fleet.chart.water(x+dx,z+dz,draft+1)) return false;
        return true;
    }

    // ------------------------------------------------------------ harbours, wrecks and marked spots
    private static void places(CrewFleet fleet) {
        var level=fleet.level;
        var data=get(level);
        for(var ship:ShipDefinitions.all().entrySet()) {
            int index=0;
            for(var rule:ship.getValue().spawns()) {
                index++;
                if(rule.place()==Place.SEA || !allowed(ship.getKey(),rule,level)) continue;
                for(var site:rule.place()==Place.POSITION?List.of(new BlockPos(rule.x(),level.getSeaLevel(),rule.z())):structures(level,rule)) {
                    var key=ship.getKey()+"/"+index+"/"+site.getX()+","+site.getZ();
                    var last=data.sites.get(key);
                    if(last!=null && level.getGameTime()-last<rule.respawn()) continue;
                    if(fleet.ships().size()>=CrewConfig.limit.get()) return;
                    if(level.players().stream().noneMatch(p->Math.hypot(p.getX()-site.getX(),p.getZ()-site.getZ())<170)) continue;
                    var water=water(fleet,site,rule.radius(),ship.getValue().handling().draft());
                    if(water==null) continue;
                    if(ShipLauncher.convoy(level,ship.getKey(),water,level.random.nextInt(360)-180,Reason.SITE).isPresent()) {
                        data.sites.put(key,level.getGameTime());
                        data.setDirty();
                        return;
                    }
                }
            }
        }
    }
    private static Vec3 water(CrewFleet fleet,BlockPos site,double radius,double draft) {
        var random=fleet.level.random;
        for(int i=0;i<40;i++) {
            double angle=random.nextDouble()*Math.PI*2,far=radius*Math.sqrt(random.nextDouble());
            double x=site.getX()+Math.cos(angle)*far,z=site.getZ()+Math.sin(angle)*far;
            if(deep(fleet,x,z,draft)) return new Vec3(x,fleet.level.getSeaLevel(),z);
        }
        return null;
    }
    private static List<BlockPos> structures(ServerLevel level,Spawn rule) {
        var registry=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var found=new LinkedHashMap<ChunkPos,BlockPos>();
        for(var player:level.players()) {
            var here=player.chunkPosition();
            for(int x=-9;x<=9;x++) for(int z=-9;z<=9;z++) {
                var chunk=level.getChunkSource().getChunkNow(here.x+x,here.z+z);
                if(chunk==null) continue;
                for(var start:chunk.getAllStarts().entrySet()) {
                    if(!start.getValue().isValid()) continue;
                    var holder=registry.wrapAsHolder(start.getKey());
                    for(var name:rule.structures()) {
                        var id=ResourceLocation.tryParse(name.startsWith("#")?name.substring(1):name);
                        if(id!=null && (name.startsWith("#")?holder.is(TagKey.create(Registries.STRUCTURE,id)):holder.is(id)))
                            found.put(chunk.getPos(),start.getValue().getBoundingBox().getCenter());
                    }
                }
            }
        }
        return List.copyOf(found.values());
    }
}
