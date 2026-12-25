package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.navigation.CrewRig;
import it.unimi.dsi.fastutil.longs.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Footing on a ship, in plot coordinates, read lazily. The deck never tilts in its own grid, so a walk
 * between posts is a short search over blocks instead of vanilla navigation on a moving floor.
 */
final class DeckMap {
    private static final float NONE=Float.NaN;
    private static final int[][] AROUND={{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
    private final Level level;
    private final Long2FloatOpenHashMap footing=new Long2FloatOpenHashMap();
    private long readAt;

    DeckMap(Level level) { this.level=level; }
    /** Shot holes and rebuilt decks show up within a few seconds. */
    void refresh() {
        long now=level.getGameTime();
        if(now-readAt>=100 || now<readAt) { footing.clear(); readAt=now; }
    }
    void forget() { footing.clear(); }

    private static boolean soft(BlockState state) {
        return state.getBlock() instanceof DoorBlock || state.getBlock() instanceof FenceGateBlock || state.is(BlockTags.CLIMBABLE);
    }
    /** A trapdoor over a ladder is a way through, open or not. */
    private boolean hatch(BlockPos pos) {
        var state=level.getBlockState(pos);
        return state.getBlock() instanceof TrapDoorBlock && !state.is(Blocks.IRON_TRAPDOOR) && level.getBlockState(pos.below()).is(BlockTags.CLIMBABLE);
    }
    private double top(BlockPos pos) {
        var state=level.getBlockState(pos);
        if(soft(state) || hatch(pos)) return 0;
        // Inside the railing of the crow's nest, not on top of it.
        if(CrewRig.nest(state)) return .125;
        var shape=state.getCollisionShape(level,pos);
        return shape.isEmpty()?0:shape.max(Direction.Axis.Y);
    }
    boolean ladder(BlockPos pos) { return level.getBlockState(pos).is(BlockTags.CLIMBABLE) || hatch(pos); }

    /** Height of the feet inside that cell, 0 to 1, or NaN when nobody can stand there. */
    float foot(BlockPos pos) {
        long key=pos.asLong();
        if(footing.containsKey(key)) return footing.get(key);
        float value=read(pos);
        footing.put(key,value);
        return value;
    }
    private float read(BlockPos pos) {
        if(level.getBlockState(pos).is(BlockTags.FIRE)) return NONE;
        double here=top(pos);
        if(here>.6) return NONE;
        if(top(pos.above())>0) return NONE;
        if(here>.2 && top(pos.above(2))>0) return NONE;
        if(ladder(pos)) return 0;
        if(here>0) return (float)here;
        if(ladder(pos.below())) return 0;
        if(CrewRig.outboard(level.getBlockState(pos.below()))) return NONE;
        double below=top(pos.below());
        return below>.8 && below<=1.01?(float)(below-1):NONE;
    }
    boolean stands(BlockPos pos) { return !Float.isNaN(foot(pos)); }
    Vec3 point(BlockPos pos) { return new Vec3(pos.getX()+.5,pos.getY()+foot(pos),pos.getZ()+.5); }

    /** The standable cell closest to a point, within a few blocks. */
    BlockPos settle(Vec3 at) {
        var base=BlockPos.containing(at.x,at.y+.05,at.z);
        BlockPos best=null;
        double close=9;
        // Nearly everybody stands in the cell they are asked about.
        if(stands(base)) { close=point(base).distanceToSqr(at); if(close<9) best=base; else close=9; }
        for(var pos:BlockPos.betweenClosed(base.offset(-2,-2,-2),base.offset(2,1,2))) {
            // Most cells are too far already across the deck, whatever height they have.
            double dx=pos.getX()+.5-at.x,dz=pos.getZ()+.5-at.z;
            if(dx*dx+dz*dz>=close || !stands(pos)) continue;
            double d=point(pos).distanceToSqr(at);
            if(d<close) { close=d; best=pos.immutable(); }
        }
        return best;
    }

    /**
     * The footing among those cells from which somebody gets their hands on that block. Small hulls have no way below,
     * so for a hole under the deck a board comes up and the work is done from above.
     */
    BlockPos reach(BlockPos at,LongSet cells) { return reach(at,cells,3); }
    BlockPos reach(BlockPos at,LongSet cells,int down) {
        var near=settle(Vec3.atBottomCenterOf(at));
        if(near!=null && !near.equals(at) && cells.contains(near.asLong())) return near;
        BlockPos best=null;
        double close=Double.MAX_VALUE;
        for(var pos:BlockPos.betweenClosed(at.offset(-3,-down,-3),at.offset(3,7,3))) {
            if(pos.equals(at) || pos.equals(at.below()) || !cells.contains(pos.asLong()) || !stands(pos)) continue;
            double dx=pos.getX()-at.getX(),dy=pos.getY()-at.getY(),dz=pos.getZ()-at.getZ(),d=dx*dx+dz*dz+dy*dy*.3;
            if(d<close) { close=d; best=pos.immutable(); }
        }
        return best;
    }

    private record Step(BlockPos pos,double total) {}
    List<Vec3> walk(BlockPos from,BlockPos to) {
        if(from.equals(to)) return List.of(point(to));
        var spent=new Long2DoubleOpenHashMap();
        spent.defaultReturnValue(Double.POSITIVE_INFINITY);
        var came=new Long2LongOpenHashMap();
        var queue=new PriorityQueue<Step>(Comparator.comparingDouble(Step::total));
        spent.put(from.asLong(),0);
        queue.add(new Step(from,0));
        var next=new ArrayList<BlockPos>(12);
        for(int budget=2500;budget>0 && !queue.isEmpty();budget--) {
            var here=queue.poll().pos;
            if(here.equals(to)) {
                var path=new ArrayDeque<Vec3>();
                for(long c=to.asLong();c!=from.asLong();c=came.get(c)) path.addFirst(point(BlockPos.of(c)));
                return new ArrayList<>(path);
            }
            next.clear();
            neighbours(here,next);
            double base=spent.get(here.asLong());
            for(var n:next) {
                double cost=base+Math.sqrt(n.distSqr(here))+(ladder(n)?.6:0);
                if(cost>=spent.get(n.asLong())) continue;
                spent.put(n.asLong(),cost);
                came.put(n.asLong(),here.asLong());
                queue.add(new Step(n,cost+Math.sqrt(n.distSqr(to))));
            }
        }
        return List.of();
    }
    /** Every cell somebody can get to from there without leaving the ship. */
    LongOpenHashSet region(BlockPos from) {
        var seen=new LongOpenHashSet();
        var queue=new ArrayDeque<BlockPos>();
        seen.add(from.asLong());
        queue.add(from);
        var next=new ArrayList<BlockPos>(12);
        while(!queue.isEmpty() && seen.size()<1600) {
            next.clear();
            neighbours(queue.poll(),next);
            for(var n:next) if(seen.add(n.asLong())) queue.add(n);
        }
        return seen;
    }
    private void neighbours(BlockPos here,List<BlockPos> out) {
        double height=here.getY()+foot(here);
        for(var d:AROUND) {
            if(d[0]!=0 && d[1]!=0 && !(open(here.offset(d[0],0,0)) && open(here.offset(0,0,d[1])))) continue;
            for(int dy=1;dy>=-2;dy--) {
                var n=here.offset(d[0],dy,d[1]);
                if(!stands(n)) continue;
                double rise=n.getY()+foot(n)-height;
                if(rise>1.01 || rise<-2.01) continue;
                if(rise>.1 && top(here.above(2))>0) continue;
                if(rise<-.1 && !clear(n,here.getY()+1)) continue;
                out.add(n);
                break;
            }
        }
        if((ladder(here) || ladder(here.above())) && stands(here.above())) out.add(here.above());
        if(ladder(here.below()) && stands(here.below())) out.add(here.below());
    }
    private boolean open(BlockPos pos) { return top(pos)<=.6 && top(pos.above())==0; }
    private boolean clear(BlockPos from,int to) {
        for(int y=from.getY()+1;y<=to;y++) if(top(from.atY(y))>0) return false;
        return true;
    }
}
