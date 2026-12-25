package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.navigation.CrewRig;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** What the carpenters know by heart: every plank, mast and rope of a ship from a file. Shared by all ships of that model. */
final class Blueprint {
    /** Rigging keeps its data, so a yard comes back with its sail and its lines. */
    record Part(BlockPos at,BlockState state,CompoundTag data) {}
    private static final Map<List<Object>,Blueprint> READY=new ConcurrentHashMap<>();
    /** From the keel up, counted from the corner of the structure. */
    final List<Part> parts;
    private final Map<BlockPos,Part> index=new HashMap<>();
    private final Optional<ShipDefinition.Sailcloth> sails;

    private Blueprint(List<Part> parts,Optional<ShipDefinition.Sailcloth> sails) {
        this.parts=parts;
        this.sails=sails;
        for(var part:parts) index.put(part.at,part);
    }
    Part at(BlockPos pos) { return index.get(pos); }
    static void forget() { READY.clear(); }

    static Blueprint of(ServerLevel level,ResourceLocation structure,ShipDefinition.Model model) {
        return READY.computeIfAbsent(List.of(structure,model.replace(),model.glue(),model.sails()),key->read(level,structure,model));
    }
    private static Blueprint read(ServerLevel level,ResourceLocation structure,ShipDefinition.Model model) {
        var template=level.getStructureManager().get(structure).orElse(null);
        if(template==null) return new Blueprint(List.of(),model.sails());
        var tag=template.save(new CompoundTag());
        var blocks=level.registryAccess().lookupOrThrow(Registries.BLOCK);
        var palette=new ArrayList<BlockState>();
        var colors=tag.contains("palettes")?tag.getList("palettes",Tag.TAG_LIST).getList(0):tag.getList("palette",Tag.TAG_COMPOUND);
        for(var each:colors) palette.add(ShipLauncher.swap(NbtUtils.readBlockState(blocks,(CompoundTag)each),model.replace()));
        var parts=new ArrayList<Part>();
        for(var each:tag.getList("blocks",Tag.TAG_COMPOUND)) {
            var block=(CompoundTag)each;
            var state=palette.get(block.getInt("state"));
            var pos=block.getList("pos",Tag.TAG_INT);
            var at=new BlockPos(pos.getInt(0),pos.getInt(1),pos.getInt(2));
            // What the rudder bearing carries is not lost, it is only somewhere else.
            if(!craft(state) || model.glue().stream().anyMatch(pair->pair.size()==2 && within(at,pair.get(0),pair.get(1)))) continue;
            parts.add(new Part(at,state,block.contains("nbt")?block.getCompound("nbt"):null));
        }
        parts.sort(Comparator.comparingInt(p->p.at.getY()));
        return new Blueprint(List.copyOf(parts),model.sails());
    }
    private static boolean within(BlockPos p,BlockPos a,BlockPos b) {
        return p.getX()>=Math.min(a.getX(),b.getX()) && p.getX()<=Math.max(a.getX(),b.getX()) && p.getY()>=Math.min(a.getY(),b.getY())
                && p.getY()<=Math.max(a.getY(),b.getY()) && p.getZ()>=Math.min(a.getZ(),b.getZ()) && p.getZ()<=Math.max(a.getZ(),b.getZ());
    }
    /** Timber, cloth and rigging. Machines, guns and anything that holds goods is beyond a ship's carpenter. */
    private static boolean craft(BlockState state) {
        if(state.isAir() || !state.getFluidState().isEmpty() && state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) return false;
        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if(id.getNamespace().equals("sableseas")) return rigging(id.getPath());
        return id.getNamespace().equals("minecraft")?!state.hasBlockEntity() && !state.canBeReplaced():!state.hasBlockEntity() && state.blocksMotion()
                && !Set.of("create","createbigcannons","simulated","aeronautics").contains(id.getNamespace());
    }
    private static boolean rigging(String path) {
        return switch(path) { case "rudder","helm","deck_wheel","crew_fixture","anchor","anchor_head","anchor_head_small","anchor_head_large" -> false; default -> true; };
    }
    void place(ServerLevel level,BlockPos pos,Part part) {
        level.setBlock(pos,part.state,Block.UPDATE_ALL|Block.UPDATE_KNOWN_SHAPE);
        var entity=part.data==null?null:level.getBlockEntity(pos);
        if(entity==null) return;
        var tag=part.data.copy();
        tag.putInt("x",pos.getX());
        tag.putInt("y",pos.getY());
        tag.putInt("z",pos.getZ());
        entity.loadWithComponents(tag,level.registryAccess());
        if(CrewRig.canvas(entity)) sails.ifPresent(cloth->CrewRig.dye(entity,cloth.color(),cloth.fabric()));
        entity.setChanged();
        level.sendBlockUpdated(pos,part.state,part.state,Block.UPDATE_ALL);
    }
}
