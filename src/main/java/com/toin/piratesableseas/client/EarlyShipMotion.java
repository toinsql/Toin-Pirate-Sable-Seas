package com.toin.piratesableseas.client;

import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.network.packets.ClientboundSableSnapshotDualPacket.Entry;
import dev.ryanhcode.sable.network.packets.PacketReceiveMode;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import java.util.*;

/** Client thread only. UDP positions may overtake TCP start-tracking on a new plot. */
public final class EarlyShipMotion {
    private record Pending(int tick,Entry entry,PacketReceiveMode mode,long expires) {}
    private static final Map<Level,LinkedHashMap<Long,Pending>> pending=new WeakHashMap<>();
    private EarlyShipMotion() {}

    public static List<Entry> ready(List<Entry> entries,Level level,int tick,PacketReceiveMode mode) {
        var container=SubLevelContainer.getContainer(level);
        if (!(container instanceof ClientSubLevelContainer)) return entries;
        List<Entry> ready=null;
        for(int i=0;i<entries.size();i++) {
            var entry=entries.get(i);
            long key=entry.plotCoordinate();
            if(container.getSubLevel(ChunkPos.getX(key),ChunkPos.getZ(key))!=null) {
                if(ready!=null) ready.add(entry);
                continue;
            }
            if(ready==null) ready=new ArrayList<>(entries.subList(0,i));
            var queue=pending.computeIfAbsent(level,k->new LinkedHashMap<>());
            long now=level.getGameTime();
            var old=queue.get(key);
            if(old==null || old.expires<now || tick-old.tick>0) {
                queue.put(key,new Pending(tick,entry,mode,now+20));
                if(queue.size()>128) queue.pollFirstEntry();
                if(Boolean.getBoolean("sableseas.traceMotion"))
                    System.out.println("CREW early plot="+key+" tick="+tick+" mode="+mode);
            }
        }
        return ready==null?entries:ready;
    }

    public static void tracked(Level level,long key,int initial,UUID id) {
        var queue=pending.get(level);
        if(queue==null) return;
        var item=queue.remove(key);
        if(item==null || level.getGameTime()>item.expires) return;
        if(!(SubLevelContainer.getContainer(level) instanceof ClientSubLevelContainer container)
                || !(container.getSubLevel(ChunkPos.getX(key),ChunkPos.getZ(key)) instanceof ClientSubLevel ship)
                || !ship.getUniqueId().equals(id)) return;
        // Start-tracking already installs the last two poses. Never replay a duplicate or older pose.
        if(item.tick-initial>0)
            container.getInterpolation().receiveSnapshot(ship,item.tick,item.entry.pose(),item.mode);
        if(Boolean.getBoolean("sableseas.traceMotion"))
            System.out.println("CREW tracked plot="+key+" initial="+initial+" pending="+item.tick);
    }
}
