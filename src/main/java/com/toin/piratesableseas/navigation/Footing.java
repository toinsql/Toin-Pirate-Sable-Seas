package com.toin.piratesableseas.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.worldToLocal;

/**
 * Walks a player to a post and keeps them there. Everything is measured the way the ship sees it: she may run at four blocks
 * per second and lean twenty degrees, and in the world's own frame nobody would ever arrive or find room beside a mast.
 */
final class Footing {
    private static final double PACE=.19;
    private final BlockPos post;
    /** Feet, in the coordinates of the ship. Ashore they are the ones of the world. */
    private Vec3 here;
    private int side,stuck;
    boolean arrived;

    Footing(Player p,BlockPos post) { this.post=post.immutable(); here=local(p,post); }

    static Vec3 local(Player p,BlockPos post) {
        var v=worldToLocal(p.level(),p.position(),post);
        return v==null?p.position():new Vec3(v.x,v.y,v.z);
    }
    /** Room for the body, square to the deck. A deck that leans always cuts a little into the feet, so they don't count. */
    static boolean free(Player p,Vec3 feet) {
        return p.level().noCollision(null,new AABB(feet.x-.24,feet.y+.3,feet.z-.24,feet.x+.24,feet.y+1.75,feet.z+.24));
    }
    Vec3 here() { return here; }
    /** How far the player is from where the ship should have carried them. */
    boolean lost(Player p) { return WinchControl.project(p,here).distanceToSqr(p.position())>(arrived?6:12); }

    /** One tick toward the post, or one more tick at it. False when there is no way through. */
    boolean step(ServerPlayer p,Vec3 target) {
        var way=target.subtract(here);
        if(arrived || way.length()<=PACE) { arrived=true; here=target; stuck=0; }
        else {
            var next=around(p,way.normalize().scale(PACE));
            if(next!=null) { here=here.add(next); stuck=0; }
            else if(++stuck>12) return false;
        }
        p.setPos(WinchControl.project(p,here));
        return true;
    }
    /** Past a mast or a cleat that stands in the way. Keeps to one side until the way is free. */
    private Vec3 around(Player p,Vec3 step) {
        if(free(p,here.add(step))) return step;
        for(int s:side!=0?new int[]{side}:new int[]{1,-1}) for(int turn=35;turn<=105;turn+=35) {
            var way=new Vec3(step.x,0,step.z).yRot((float)Math.toRadians(s*turn));
            if(way.lengthSqr()<1e-4 || !free(p,here.add(way))) continue;
            side=s;
            return way;
        }
        side=0;
        return null;
    }
}
