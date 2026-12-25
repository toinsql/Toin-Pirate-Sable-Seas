package com.toin.calmaria.sea;

import com.toin.calmaria.rest.RestKeeper;
import com.toin.piratesableseas.crew.CrewFleet;
import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.navigation.CrewRig;
import com.toin.piratesableseas.ocean.*;
import com.toin.piratesableseas.water.LiveWater;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.server.level.ServerLevel;

/** The sea of Toin Pirate Sable Seas. Only loaded when that mod is there. */
final class SableSeasSea implements Sea {
    /** Added height, in blocks, that a sleeper may still ride. */
    private static final double RIDE=.8;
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
    @Override public boolean rough(ServerLevel level,BoundingBox3dc b) {
        if(LiveWater.peak(level,b.minX()-16,b.minZ()-16,b.maxX()+16,b.maxZ()+16)>RIDE) return true;
        if(SeaSwell.in(level).isEmpty()) return false;
        // A giant wave runs up to twenty blocks in a second. Look four seconds ahead, so that the ship is up before it comes.
        double x=(b.minX()+b.maxX())/2,z=(b.minZ()+b.maxZ())/2,reach=8+Math.max(b.maxX()-b.minX(),b.maxZ()-b.minZ())/2;
        for(int ahead=0;ahead<=80;ahead+=20) for(int k=0;k<5;k++) {
            double px=x+(k==1?reach:k==2?-reach:0),pz=z+(k==3?reach:k==4?-reach:0);
            if(Math.abs(SeaSwell.height(level,px,pz,level.getGameTime()+ahead))>RIDE) return true;
        }
        return false;
    }
}
