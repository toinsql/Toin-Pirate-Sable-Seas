package com.toin.calmaria.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.toin.calmaria.*;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.*;
import dev.ryanhcode.sable.sublevel.storage.holding.*;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelStorage;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sable writes every ship of a world within one tick. Here the server's own save takes them one by one, a few milliseconds a
 * tick, and Sable's own method closes the round. A save that has to be complete at once still is.
 */
@Mixin(value=SubLevelHoldingChunkMap.class,remap=false)
public abstract class ShipStoreMixin implements Slices.Queue {
    @Shadow @Final private ServerSubLevelContainer container;
    @Shadow @Final private SubLevelStorage storage;
    @Shadow @Final private Long2ObjectMap<SubLevelHoldingChunk> loadedHoldingChunks;
    @Shadow protected abstract void moveAndSaveSubLevel(ServerSubLevel ship,ChunkPos to,List<UUID> together);
    @Shadow public abstract void saveAll();

    @Unique private ArrayDeque<ServerSubLevel> calmaria$turns;
    @Unique private final Set<ServerSubLevel> calmaria$done=Collections.newSetFromMap(new IdentityHashMap<>());
    @Unique private boolean calmaria$closing;

    @Override public boolean calmaria$waiting() { return calmaria$turns!=null; }
    @WrapMethod(method="saveAll")
    private void calmaria$round(Operation<Void> original) {
        if(Slices.now()) { if(calmaria$turns==null) calmaria$turns=new ArrayDeque<>(container.getAllSubLevels()); return; }
        long begin=System.nanoTime();
        calmaria$turns=null;
        calmaria$done.clear();
        original.call();
        Meter.add(Meter.Phase.SAVE,Meter.since(begin));
    }
    @Override public void calmaria$turn() {
        if(calmaria$turns==null) return;
        long begin=System.nanoTime(),end=begin+Settings.sliceTime()*1_000_000L;
        while(!calmaria$turns.isEmpty()) {
            var ship=calmaria$turns.poll();
            if(ship.isRemoved() || calmaria$done.contains(ship) || container.getSubLevel(ship.getUniqueId())!=ship) continue;
            calmaria$write(ship);
            if(System.nanoTime()>=end) { Meter.add(Meter.Phase.SAVE,Meter.since(begin)); return; }
        }
        // Every ship is on disk. The rest of the round is for the ships that are not in the world right now.
        calmaria$closing=true;
        try { saveAll(); } finally { calmaria$closing=false; }
    }
    @WrapOperation(method="saveAll",at=@At(value="INVOKE",target="Ldev/ryanhcode/sable/api/sublevel/ServerSubLevelContainer;getAllSubLevels()Ljava/util/List;"))
    private List<ServerSubLevel> calmaria$left(ServerSubLevelContainer ships,Operation<List<ServerSubLevel>> original) { return calmaria$closing?List.of():original.call(ships); }

    /** One ship, with all that has to be loaded together with it. */
    @Unique private void calmaria$write(ServerSubLevel ship) {
        var p=ship.logicalPose().position();
        var to=new ChunkPos(BlockPos.containing(p.x,p.y,p.z));
        var together=SubLevelHelper.getLoadingDependencyChain(ship);
        var ids=together.stream().map(SubLevel::getUniqueId).toList();
        for(var s:together) {
            var before=s.getLastSerializationPointer();
            moveAndSaveSubLevel(s,to,ids);
            calmaria$done.add(s);
            loadedHoldingChunks.get(to.toLong()).markKeepLoaded();
            // The list of who lies in which chunk goes to disk right behind the ship, so that a crash between two turns loses nobody.
            calmaria$index(to);
            if(before!=null && !before.chunkPos().equals(to)) calmaria$index(before.chunkPos());
        }
    }
    @Unique private void calmaria$index(ChunkPos at) {
        var chunk=loadedHoldingChunks.get(at.toLong());
        if(chunk==null) return;
        if(chunk.isEmpty()) storage.attemptRemoveHoldingChunk(at); else storage.attemptSaveHoldingChunk(at,chunk);
    }
}
