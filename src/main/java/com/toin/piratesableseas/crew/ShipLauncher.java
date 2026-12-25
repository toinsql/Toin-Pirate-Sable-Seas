package com.toin.piratesableseas.crew;

import com.mojang.logging.LogUtils;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.api.crew.CrewedShipEvent.Spawning.Reason;
import com.toin.piratesableseas.navigation.CrewRig;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.*;
import org.slf4j.Logger;

/** Turns a ship file into a hull on the water with its crew at their posts. */
public final class ShipLauncher {
    private static final Logger LOGGER=LogUtils.getLogger();
    /** No neighbour updates and no drops: the structure is already whole. */
    private static final int QUIET=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
    private ShipLauncher() {}

    /** The ship and whoever travels with her. */
    public static Optional<CrewShip> convoy(ServerLevel level,ResourceLocation id,Vec3 at,float heading,Reason reason) {
        var first=launch(level,id,at,heading,reason);
        if(first.isEmpty() || first.get().def==null) return first;
        int berth=0;
        for(var escort:first.get().def.escorts()) for(int i=0;i<escort.count();i++) {
            if(level.random.nextDouble()>=escort.chance()) continue;
            var def=ShipDefinitions.get(escort.ship()).orElse(null);
            if(def==null) continue;
            double wide=(berth%2==0?1:-1)*30,back=26+18*(berth/2);
            var spot=at.add(-Seamanship.x(heading)*back-Seamanship.z(heading)*wide,0,-Seamanship.z(heading)*back+Seamanship.x(heading)*wide);
            if(!ShipTraffic.deep(CrewFleet.of(level),spot.x,spot.z,def.handling().draft())) continue;
            int place=berth++;
            launch(level,escort.ship(),spot,heading,reason).ifPresent(s->{ s.leader=first.get().ship.getUniqueId(); s.berth=place; CrewFleet.saving(s.ship); });
        }
        return first;
    }
    public static Optional<CrewShip> launch(ServerLevel level,ResourceLocation id,Vec3 at,float heading,Reason reason) {
        var def=ShipDefinitions.get(id).orElse(null);
        var container=SubLevelContainer.getContainer(level);
        if(def==null || container==null || !CrewConfig.on()) return Optional.empty();
        if(NeoForge.EVENT_BUS.post(new CrewedShipEvent.Spawning(level,id,at,reason)).isCanceled()) return Optional.empty();
        var model=def.model();
        var structure=pick(model.structures(),level.random);
        var template=level.getStructureManager().get(structure).orElse(null);
        if(template==null || template.getSize().getX()==0) { LOGGER.error("Ship {} has no structure",id); return Optional.empty(); }

        var pose=new Pose3d();
        pose.position().set(at.x,at.y,at.z);
        // Minecraft headings grow clockwise seen from above, rotations about +Y the other way.
        pose.orientation().set(new Quaterniond().rotationY(java.lang.Math.toRadians(model.bow().toYRot()-heading)));
        var ship=(ServerSubLevel)container.allocateNewSubLevel(pose);
        try {
            var size=template.getSize();
            var plot=ship.getPlot();
            var anchor=plot.getCenterBlock();
            var corner=new BlockPos(-size.getX()/2,-size.getY()/2,-size.getZ()/2);
            var from=anchor.offset(corner);
            var min=new ChunkPos(from.offset(-2,0,-2));
            var max=new ChunkPos(from.offset(size.getX()+2,0,size.getZ()+2));
            for(int x=min.x;x<=max.x;x++) for(int z=min.z;z<=max.z;z++) {
                var chunk=new ChunkPos(x,z);
                if(plot.getChunkHolder(plot.toLocal(chunk))==null) plot.newEmptyChunk(chunk);
            }
            var settings=new StructurePlaceSettings().setIgnoreEntities(false).setKnownShape(false)
                    .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING).addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
            if(!model.replace().isEmpty()) settings.addProcessor(new Swap(model.replace()));
            if(!template.placeInWorld(level,from,from,settings,level.random,QUIET)) throw new IllegalStateException("structure would not place");

            for(var pair:model.glue()) if(pair.size()==2) {
                var glue=com.simibubi.create.content.contraptions.glue.SuperGlueEntity.span(from.offset(pair.get(0)),from.offset(pair.get(1)));
                level.addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(level,glue));
            }
            for(var holder:plot.getLoadedChunks()) for(var entity:List.copyOf(holder.getChunk().getBlockEntities().values()))
                if(CrewRig.canvas(entity)) model.sails().ifPresent(cloth->CrewRig.dye(entity,cloth.color(),cloth.fabric()));

            var center=ship.getMassTracker().getCenterOfMass();
            if(center==null) throw new IllegalStateException("structure has no mass");
            var fleet=CrewFleet.of(level);
            double water=fleet.surface(at.x,at.y,at.z);
            double keel=model.waterline().orElse(def.handling().draft());
            var target=new Vector3d(at.x,water+center.y()-(from.getY()+keel),at.z);
            ship.logicalPose().position().set(target);
            container.physicsSystem().getPipeline().teleport(ship,ship.logicalPose().position(),ship.logicalPose().orientation());
            ship.updateLastPose();

            var crew=new CrewShip(fleet,ship,id,def,def.allegiance().faction(),model.bow(),corner);
            crew.house.model=structure;
            fleet.add(crew);
            enlist(crew,def);
            crew.pilot.order(heading,.4,true);
            CrewFleet.saving(ship);
            NeoForge.EVENT_BUS.post(new CrewedShipEvent.Spawned(crew));
            return Optional.of(crew);
        } catch(RuntimeException failed) {
            LOGGER.error("Could not launch {}",id,failed);
            container.removeSubLevel(ship,SubLevelRemovalReason.REMOVED);
            return Optional.empty();
        }
    }
    private static ResourceLocation pick(List<ShipDefinition.Variant> all,RandomSource random) {
        int left=random.nextInt(all.stream().mapToInt(ShipDefinition.Variant::weight).sum());
        for(var v:all) if((left-=v.weight())<0) return v.id();
        return all.getFirst().id();
    }

    static BlockState swap(BlockState state,Map<ResourceLocation,ResourceLocation> swaps) {
        var other=swaps.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if(other==null || !BuiltInRegistries.BLOCK.containsKey(other)) return state;
        var next=BuiltInRegistries.BLOCK.get(other).defaultBlockState();
        for(var property:state.getProperties()) next=Swap.copy(state,next,property);
        return next;
    }
    /** Swaps blocks and keeps every property both have, so one hull can sail in oak or in mangrove. */
    private static final class Swap extends StructureProcessor {
        private final Map<ResourceLocation,ResourceLocation> swaps;
        Swap(Map<ResourceLocation,ResourceLocation> swaps) { this.swaps=swaps; }
        @Override public StructureTemplate.StructureBlockInfo processBlock(LevelReader level,BlockPos offset,BlockPos pos,
                StructureTemplate.StructureBlockInfo raw,StructureTemplate.StructureBlockInfo info,StructurePlaceSettings settings) {
            var next=swap(info.state(),swaps);
            return next==info.state()?info:new StructureTemplate.StructureBlockInfo(info.pos(),next,info.nbt());
        }
        private static <T extends Comparable<T>> BlockState copy(BlockState from,BlockState to,Property<T> property) {
            return to.hasProperty(property)?to.setValue(property,from.getValue(property)):to;
        }
        @Override protected StructureProcessorType<?> getType() { return StructureProcessorType.NOP; }
    }

    // ------------------------------------------------------------ crew
    private static void enlist(CrewShip crew,ShipDefinition def) {
        for(var hand:def.crew()) for(int i=0;i<hand.count();i++) {
            var mob=create(crew.level,hand);
            if(mob==null) { LOGGER.warn("Ship {} asks for {}, which is not a mob",crew.id,hand.entity()); break; }
            var spot=spot(crew,hand.role());
            if(spot==null) continue;
            var world=crew.ship.logicalPose().transformPosition(new Vector3d(spot.x,spot.y,spot.z));
            mob.moveTo(world.x,world.y,world.z,0,0);
            crew.enlist(new Sailor(crew,mob,hand.role(),spot));
            crew.level.addFreshEntity(mob);
        }
    }
    private static Mob create(ServerLevel level,ShipDefinition.Hand hand) {
        var type=BuiltInRegistries.ENTITY_TYPE.getOptional(hand.entity()).orElse(null);
        if(type==null || !(type.create(level) instanceof Mob mob)) return null;
        mob.finalizeSpawn(level,level.getCurrentDifficultyAt(BlockPos.ZERO),MobSpawnType.MOB_SUMMONED,null);
        if(!hand.nbt().isEmpty()) {
            var id=mob.getUUID();
            var tag=mob.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            tag.merge(hand.nbt());
            mob.load(tag);
            mob.setUUID(id);
        }
        hand.equipment().forEach((slot,item)->{
            for(var s:EquipmentSlot.values()) if(s.getName().equals(slot)) mob.setItemSlot(s,new ItemStack(BuiltInRegistries.ITEM.get(item)));
        });
        if(!hand.names().isEmpty()) {
            mob.setCustomName(Component.literal(hand.names().get(level.random.nextInt(hand.names().size()))));
            mob.setCustomNameVisible(hand.role()==Role.CAPTAIN);
        }
        var life=mob.getAttribute(Attributes.MAX_HEALTH);
        if(hand.health()>0 && life!=null) { life.setBaseValue(hand.health()); mob.setHealth((float)hand.health()); }
        return mob;
    }
    /** Starts everybody close to their work, so the ship is ready when she comes into view. */
    private static Vec3 spot(CrewShip crew,Role role) {
        var random=crew.level.random;
        var wishes=new ArrayList<Vec3>();
        for(var s:crew.stations) switch(s) {
            case Station.Wheel w when role==Role.HELMSMAN || role==Role.CAPTAIN -> wishes.add(w.stand);
            case Station.Gun g when role==Role.GUNNER || role==Role.MARINE -> wishes.add(g.stand);
            case Station.Winch w when role==Role.SAILOR || role==Role.MARINE -> wishes.add(w.stand);
            case Station.Post p when p.role==role -> { wishes.clear(); return p.stand; }
            default -> {}
        }
        if(wishes.isEmpty()) for(var s:crew.stations) wishes.add(s.stand);
        for(int i=0;i<30 && !wishes.isEmpty();i++) {
            var at=wishes.get(random.nextInt(wishes.size())).add(random.nextInt(5)-2,0,random.nextInt(5)-2);
            var cell=crew.deck.settle(at);
            if(cell!=null && !crew.deck.ladder(cell)) return crew.deck.point(cell);
        }
        // A ship without machines still gets a crew somewhere on its deck.
        var box=crew.ship.getPlot().getBoundingBox();
        if(box!=null) for(int i=0;i<400;i++) {
            var pos=new BlockPos(box.minX()+random.nextInt(box.maxX()-box.minX()+1),box.minY()+random.nextInt(box.maxY()-box.minY()+1),
                    box.minZ()+random.nextInt(box.maxZ()-box.minZ()+1));
            if(crew.deck.stands(pos)) return crew.deck.point(pos);
        }
        return null;
    }
}
