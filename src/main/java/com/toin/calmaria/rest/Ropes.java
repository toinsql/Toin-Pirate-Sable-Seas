package com.toin.calmaria.rest;

import dev.ryanhcode.sable.api.physics.object.rope.RopePhysicsObject;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;

/** Which hulls hang on the same rope. Sable only remembers one end of each. */
public final class Ropes {
    private static final Map<RopePhysicsObject,ServerSubLevel[]> ENDS=new WeakHashMap<>();
    public static void tie(RopePhysicsObject rope,boolean start,ServerSubLevel ship) {
        var ends=ENDS.computeIfAbsent(rope,r->new ServerSubLevel[2]);
        ends[start?0:1]=ship;
        // A rope that gets hold of a resting ship pulls at her from now on.
        if(ship!=null && RestKeeper.asleep(ship)) RestKeeper.wake(ship,"cabo novo");
    }
    public static void cut(RopePhysicsObject rope) { ENDS.remove(rope); }
    static List<ServerSubLevel> tied(ServerSubLevel ship) {
        List<ServerSubLevel> out=List.of();
        for(var ends:ENDS.values()) {
            if(ends[0]!=ship && ends[1]!=ship) continue;
            var other=ends[0]==ship?ends[1]:ends[0];
            if(other==null || other.isRemoved()) continue;
            if(out.isEmpty()) out=new ArrayList<>();
            out.add(other);
        }
        return out;
    }
    public static boolean any(ServerSubLevel ship) { for(var ends:ENDS.values()) if(ends[0]==ship || ends[1]==ship) return true; return false; }
    private Ropes() {}
}
