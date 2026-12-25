package com.toin.calmaria.sea;

import com.toin.calmaria.CalmariaMod;
import com.toin.calmaria.rest.RestKeeper;
import com.toin.piratesableseas.crew.CrewFleet;
import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.navigation.*;
import com.toin.piratesableseas.ocean.*;
import com.toin.piratesableseas.water.LiveWater;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** The sea of Toin Pirate Sable Seas. Only loaded when that mod is there. */
final class SableSeasSea implements Sea {
    /** Added height, in blocks, that a sleeper may still ride: of a wave that is passing through, and of water that something stirred up. */
    private static final double RIDE=.8,STIR=1.5;
    @Override public double height(ServerLevel level,double x,double z) { return GerstnerOcean.getVisualSurfaceHeight(level,x,z,level.getGameTime(),0); }
    @Override public String busy(ServerLevel level,ServerSubLevel ship) {
        if(CrewRig.piloted(ship)) return "alguém no timão";
        if(CrewFleet.crew(ship)!=null) return "tripulação a bordo";
        return RestKeeper.asleep(ship) || steady(ship,ShipFloodManager.load(level,ship.getUniqueId().toString())[0],level.getGameTime())?null:"água no porão";
    }
    private static final class Hold { double load; long since; }
    private final Map<ServerSubLevel,Hold> holds=new WeakHashMap<>();
    /** Water that lies in the hold lets her sleep. Water that runs in, out or through a pump does not. */
    private boolean steady(ServerSubLevel ship,double load,long now) {
        var h=holds.get(ship);
        if(h==null) { if(load<.05) return true; holds.put(ship,h=new Hold()); h.load=load; h.since=now; }
        if(Math.abs(load-h.load)>Math.max(.5,.02*h.load)) { h.load=load; h.since=now; }
        return load<.05 || now-h.since>=160;
    }
    @Override public String rough(ServerLevel level,BoundingBox3dc b) {
        // The wake of a ship that sails past and the splash of a shot are ridden. What a monster throws up is not.
        double stir=LiveWater.peak(level,b.minX()-8,b.minZ()-8,b.maxX()+8,b.maxZ()+8);
        if(stir>STIR) return String.format(Locale.ROOT,"água revolta, %.1f blocos",stir);
        if(SeaSwell.in(level).isEmpty()) return null;
        // A giant wave runs up to twenty blocks in a second. Look four seconds ahead, so that the ship is up before it comes.
        double x=(b.minX()+b.maxX())/2,z=(b.minZ()+b.maxZ())/2,reach=8+Math.max(b.maxX()-b.minX(),b.maxZ()-b.minZ())/2;
        for(int ahead=0;ahead<=80;ahead+=20) for(int k=0;k<5;k++) {
            double px=x+(k==1?reach:k==2?-reach:0),pz=z+(k==3?reach:k==4?-reach:0);
            if(Math.abs(SeaSwell.height(level,px,pz,level.getGameTime()+ahead))>RIDE) return "onda grande";
        }
        return null;
    }
    /** The other bollard of a mooring rope. Not public in Sable Seas. */
    private static final Field MOOR;
    static {
        Field f=null;
        try { f=RigEntity.class.getDeclaredField("moor"); f.setAccessible(true); } catch(ReflectiveOperationException | RuntimeException changed) { CalmariaMod.LOG.warn("Não achei o cabo de amarração do Sable Seas: navios amarrados vão se acordar um ao outro",changed); }
        MOOR=f;
    }
    @Override public List<ServerSubLevel> tied(ServerSubLevel ship) {
        if(MOOR==null || ship.getPlot()==null) return List.of();
        List<ServerSubLevel> out=List.of();
        for(var chunk:ship.getPlot().getLoadedChunks()) for(var part:chunk.getChunk().getBlockEntities().values()) {
            if(!(part instanceof RigEntity r)) continue;
            try {
                if(!(MOOR.get(r) instanceof BlockPos other) || !(Sable.HELPER.getContaining(ship.getLevel(),other) instanceof ServerSubLevel o) || o==ship || o.isRemoved()) continue;
                if(out.isEmpty()) out=new ArrayList<>();
                out.add(o);
            } catch(IllegalAccessException closed) { return List.of(); }
        }
        return out;
    }
}
