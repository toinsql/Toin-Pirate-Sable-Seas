package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.navigation.*;
import com.toin.piratesableseas.crew.Station.Errand;
import com.toin.piratesableseas.crew.Station.Errand.Job;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/** The jobs nobody has to order: fires to put out, lamps to light, the bell to ring and planks that are gone. */
final class Housekeeping {
    private static final int STOCK=96;
    private final CrewShip crew;
    /** Which of its structures this ship was built from. */
    net.minecraft.resources.ResourceLocation model;
    private Blueprint plan;
    private int cursor,sweep;
    /** Spare timber. It runs out in a long fight and grows back slowly. Planks from the hold do as well. */
    private int timber=STOCK;
    private long grown;
    private final Set<BlockPos> lamps=new LinkedHashSet<>(),bells=new LinkedHashSet<>(),kindled=new HashSet<>();
    /** When the bell last rang. */
    long rung=-10_000;
    private long burning=-10_000;
    private boolean toll;
    /** Somebody has to go and ring, whatever the hour. */
    void toll() { toll=true; }

    Housekeeping(CrewShip crew) { this.crew=crew; }
    void save(CompoundTag tag) {
        if(model!=null) tag.putString("Model",model.toString());
        tag.putInt("Timber",timber);
    }
    void load(CompoundTag tag) {
        if(tag.contains("Model")) model=net.minecraft.resources.ResourceLocation.tryParse(tag.getString("Model"));
        if(tag.contains("Timber")) timber=tag.getInt("Timber");
    }

    /** Whatever cannot wait, also in a fight. Returns how many of the free hands it asks for. */
    int alarm(int room,Set<BlockPos> taken) {
        int open=0;
        for(var at:fires()) {
            if(open>=room) break;
            if(taken.contains(at)) continue;
            var stand=near(at);
            if(stand==null) continue;
            crew.stations.add(new Errand(crew,Job.DOUSE,at,stand));
            open++;
            long now=crew.level.getGameTime();
            if(now-burning>400) crew.shout("fire");
            burning=now;
        }
        long now=crew.level.getGameTime();
        if(open<room && (toll || now-rung>1200 && (crew.quarry!=null && crew.alarmed() || now-burning<40))) for(var at:bells) {
            if(taken.contains(at) || !bell(at)) continue;
            var stand=beside(at);
            if(stand==null) continue;
            rung=now;
            toll=false;
            crew.stations.add(new Errand(crew,Job.RING,at,stand));
            open++;
            break;
        }
        return open;
    }
    /** The rest of the list, for quiet waters. */
    int rounds(int room,Set<BlockPos> taken) {
        survey();
        int open=0;
        for(var at:lamps) {
            if(open>=Math.min(room,2)) return open;
            if(taken.contains(at) || !dusk(at)) continue;
            var stand=beside(at);
            if(stand==null) continue;
            crew.stations.add(new Errand(crew,Job.LIGHT,at,stand));
            open++;
        }
        // Winches, sweeps and whatever else took a hit. Torn canvas is for the hands at the winch.
        for(var entity:crew.machines()) {
            var at=entity.getBlockPos();
            if(open>=room) return open;
            if(taken.contains(at) || CrewRig.damage(entity)<=0 || CrewRig.canvas(entity)) continue;
            var stand=near(at);
            if(stand==null) continue;
            crew.stations.add(new Errand(crew,Job.MEND,at.immutable(),stand));
            open++;
        }
        long now=crew.level.getGameTime();
        if(now-grown>600) { grown=now; timber=Math.min(STOCK,timber+1); }
        var plan=plan();
        if(plan==null || plan.parts.isEmpty()) return open;
        // From the keel up, the way she was built, a stretch at a time.
        for(int i=0;i<900 && open<room;i++) {
            if(cursor>=plan.parts.size()) { cursor=0; break; }
            var part=plan.parts.get(cursor++);
            var at=crew.corner().offset(part.at());
            if(taken.contains(at) || !gone(at) && !loose(part,at)) continue;
            if(timber<=0 && !planks(true)) return open;
            // Spars go up on a line, from the deck below.
            var cell=crew.deck.reach(at,crew.walkable(),18);
            if(cell==null) continue;
            crew.stations.add(new Errand(crew,Job.REBUILD,at,crew.deck.point(cell)));
            open++;
        }
        return open;
    }
    boolean needed(Errand e) {
        var state=crew.level.getBlockState(e.pos);
        return switch(e.job) {
            case DOUSE -> state.is(BlockTags.FIRE);
            case RING -> bell(e.pos);
            case MEND -> CrewRig.damage(crew.level.getBlockEntity(e.pos))>0;
            case LIGHT -> dusk(e.pos) && crew.quarry==null;
            case REBUILD -> crew.quarry==null && (gone(e.pos)?timber>0 || planks(true):plan!=null && loose(plan.at(e.pos.subtract(crew.corner())),e.pos));
            default -> false;
        };
    }
    void finished(Errand e) {
        var level=crew.level;
        e.over=true;
        switch(e.job) {
            case DOUSE -> {
                for(var at:BlockPos.betweenClosed(e.pos.offset(-1,-1,-1),e.pos.offset(1,1,1))) if(level.getBlockState(at).is(BlockTags.FIRE)) level.removeBlock(at.immutable(),false);
                var at=Sailor.world(crew.ship,e.pos.getCenter());
                level.sendParticles(ParticleTypes.CLOUD,at.x,at.y,at.z,14,.4,.3,.4,.03);
                level.sendParticles(ParticleTypes.SPLASH,at.x,at.y+.3,at.z,30,.5,.2,.5,.1);
                e.sound(SoundEvents.FIRE_EXTINGUISH,.8f,1);
                crew.deck.forget();
            }
            case RING -> {
                if(level.getBlockState(e.pos).getBlock() instanceof BellBlock bell) bell.attemptToRing(level,e.pos,null);
                else ShipControls.ring(level,e.pos);
            }
            case MEND -> CrewRig.mend(level.getBlockEntity(e.pos));
            case LIGHT -> {
                var lamp=level.getBlockState(e.pos);
                if(!lamp.hasProperty(BlockStateProperties.LIT)) return;
                boolean on=!lamp.getValue(BlockStateProperties.LIT);
                level.setBlockAndUpdate(e.pos,lamp.setValue(BlockStateProperties.LIT,on));
                if(on) kindled.add(e.pos); else kindled.remove(e.pos);
                e.sound(on?SoundEvents.FLINTANDSTEEL_USE:SoundEvents.CANDLE_EXTINGUISH,.8f,1);
            }
            case REBUILD -> {
                var plan=plan();
                if(plan==null) return;
                var part=plan.at(e.pos.subtract(crew.corner()));
                if(part==null || gone(e.pos) && timber--<=0 && !planks(false)) return;
                timber=Math.max(0,timber);
                plan.place(level,e.pos,part);
                e.sound(part.state().getSoundType().getPlaceSound(),.9f,.9f);
                crew.deck.forget();
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------ looking around
    private Blueprint plan() {
        if(plan!=null || crew.def==null || crew.corner()==null) return plan;
        var all=crew.def.model().structures();
        if(model==null && all.size()==1) model=all.getFirst().id();
        if(model!=null) plan=Blueprint.of(crew.level,model,crew.def.model());
        return plan;
    }
    /** Planks and logs from the hold. */
    private boolean planks(boolean look) {
        for(var pos:Goods.holds(crew.level,crew.ship)) {
            var hold=Goods.of(crew.level,pos);
            for(int i=0;i<hold.getSlots();i++) if(hold.getStackInSlot(i).is(ItemTags.PLANKS) || hold.getStackInSlot(i).is(ItemTags.LOGS))
                if(!hold.extractItem(i,1,look).isEmpty()) return true;
        }
        return false;
    }
    /** Still there, but its line went with the yard. */
    private boolean loose(Blueprint.Part part,BlockPos at) {
        return part!=null && part.data()!=null && part.data().contains("Line") && CrewRig.loose(crew.level.getBlockEntity(at),part.data());
    }
    private boolean gone(BlockPos at) {
        var state=crew.level.getBlockState(at);
        return state.isAir() || state.canBeReplaced();
    }
    /** Dark at night, or still burning from last night. */
    private boolean dusk(BlockPos at) {
        var state=crew.level.getBlockState(at);
        return crew.level.isNight()?dark(state):kindled.contains(at) && state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT);
    }
    private static boolean dark(BlockState state) {
        return (state.is(BlockTags.CAMPFIRES) || state.is(BlockTags.CANDLES)) && !state.getValue(BlockStateProperties.LIT)
                && !(state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED));
    }
    /** Chunk sections know what they are made of, so a ship that is not on fire costs a handful of questions. */
    private List<BlockPos> fires() {
        var found=new ArrayList<BlockPos>();
        for(var holder:crew.ship.getPlot().getLoadedChunks()) {
            var chunk=holder.getChunk();
            for(int i=0;i<chunk.getSectionsCount();i++) {
                var section=chunk.getSection(i);
                if(section.hasOnlyAir() || !section.maybeHas(s->s.is(BlockTags.FIRE))) continue;
                int y0=net.minecraft.core.SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
                for(int x=0;x<16;x++) for(int y=0;y<16;y++) for(int z=0;z<16;z++)
                    if(section.getBlockState(x,y,z).is(BlockTags.FIRE)) found.add(new BlockPos(chunk.getPos().getMinBlockX()+x,y0+y,chunk.getPos().getMinBlockZ()+z));
            }
        }
        return found;
    }
    /** Lamps and bells, a slice of the ship at a time. */
    private void survey() {
        var box=crew.ship.getPlot().getBoundingBox();
        if(box==null) return;
        int wide=box.maxX()-box.minX()+1,tall=box.maxY()-box.minY()+1,all=wide*tall*(box.maxZ()-box.minZ()+1);
        for(int i=0;i<700;i++) {
            if(sweep>=all) { sweep=0; lamps.removeIf(p->!lamp(p)); bells.removeIf(p->!bell(p)); break; }
            var at=new BlockPos(box.minX()+sweep%wide,box.minY()+sweep/wide%tall,box.minZ()+sweep/(wide*tall));
            sweep++;
            if(lamp(at)) lamps.add(at);
            else if(bell(at)) bells.add(at);
        }
    }
    private boolean bell(BlockPos at) { return crew.level.getBlockState(at).getBlock() instanceof BellBlock || CrewRig.part(crew.level.getBlockEntity(at))==CrewRig.Part.BELL; }
    private boolean lamp(BlockPos at) { var s=crew.level.getBlockState(at); return s.is(BlockTags.CAMPFIRES) || s.is(BlockTags.CANDLES); }
    /** Footing next to a thing, never in it. */
    private Vec3 beside(BlockPos at) {
        Vec3 best=null;
        double close=99;
        for(var cell:BlockPos.betweenClosed(at.offset(-2,-3,-2),at.offset(2,1,2))) {
            if(cell.equals(at) || !crew.deck.stands(cell) || !crew.walkable().contains(cell.asLong())) continue;
            double d=cell.distSqr(at);
            if(d>=close) continue;
            close=d;
            best=crew.deck.point(cell);
        }
        return best;
    }
    private Vec3 near(BlockPos at) {
        var cell=crew.deck.reach(at,crew.walkable());
        return cell==null?null:crew.deck.point(cell);
    }
    @Override public String toString() { return "madeira "+timber+" lampioes "+lamps.size()+" sinos "+bells.size()+" pecas "+(plan==null?0:plan.parts.size()); }
}
