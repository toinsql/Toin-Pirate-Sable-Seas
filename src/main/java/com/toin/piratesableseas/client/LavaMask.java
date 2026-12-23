package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.AABB;

/** Lava stays in chunk meshes. Rebuild the few sections a hull enters or leaves so its hold looks dry. */
final class LavaMask {
    private static final Map<Object,AABB> meshed=new IdentityHashMap<>();
    private LavaMask(){}
    static void clear(){meshed.clear();}
    static void tick(Minecraft mc){
        if(mc.level==null){clear();return;}
        if(mc.level.getGameTime()%4!=0)return;
        var hulls=HullInteriorQuery.clientHullBounds();
        for(var it=meshed.entrySet().iterator();it.hasNext();){
            var entry=it.next();
            if(!hulls.containsKey(entry.getKey())){refresh(mc,entry.getValue());it.remove();}
        }
        hulls.forEach((ship,box)->{
            var last=meshed.get(ship);
            if(last!=null && near(last,box))return;
            meshed.put(ship,box);
            if(last!=null)refresh(mc,last);
            refresh(mc,box);
        });
    }
    private static boolean near(AABB a,AABB b){
        return Math.abs(a.minX-b.minX)<.4 && Math.abs(a.minY-b.minY)<.4 && Math.abs(a.minZ-b.minZ)<.4
                && Math.abs(a.maxX-b.maxX)<.4 && Math.abs(a.maxY-b.maxY)<.4 && Math.abs(a.maxZ-b.maxZ)<.4;
    }
    private static void refresh(Minecraft mc,AABB b){
        for(int x=SectionPos.blockToSectionCoord(b.minX);x<=SectionPos.blockToSectionCoord(b.maxX);x++)
            for(int z=SectionPos.blockToSectionCoord(b.minZ);z<=SectionPos.blockToSectionCoord(b.maxZ);z++){
                if(!mc.level.hasChunk(x,z))continue;
                var chunk=mc.level.getChunk(x,z);
                for(int y=SectionPos.blockToSectionCoord(b.minY);y<=SectionPos.blockToSectionCoord(b.maxY);y++){
                    int index=chunk.getSectionIndexFromSectionY(y);
                    if(index<0 || index>=chunk.getSectionsCount())continue;
                    // The palette rejects ordinary water and air sections without scanning blocks.
                    if(chunk.getSection(index).maybeHas(s->s.getFluidState().is(FluidTags.LAVA)))
                        mc.levelRenderer.setSectionDirty(x,y,z);
                }
            }
    }
}
