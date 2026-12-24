package com.toin.piratesableseas.crew;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Milliseconds per frame that the client spends in the mod's own code, by method. Driver calls are left out: the CI has no GPU. */
@EventBusSubscriber(modid="sableseas",value=Dist.CLIENT)
public final class FrameCost {
    private static final int STEP=7;
    private static volatile Thread render;
    private static volatile long frames;
    private static final Map<String,Integer> mine=new TreeMap<>();
    private static int samples;
    private static Thread probe;

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if(System.getProperty("sableseas.shipGallery","").isEmpty() || Minecraft.getInstance().level==null) return;
        frames++;
        if(probe!=null) return;
        render=Thread.currentThread();
        probe=new Thread(FrameCost::watch,"frame-cost");
        probe.setDaemon(true);
        probe.start();
    }
    private static void watch() {
        long from=0,at=System.nanoTime();
        while(true) {
            try { Thread.sleep(STEP); } catch(InterruptedException stop) { return; }
            var stack=render.getStackTrace();
            samples++;
            if(stack.length>0 && !driver(stack[0])) for(var f:stack) if(f.getClassName().startsWith("com.toin.piratesableseas.") && !f.getClassName().contains("ShipGallery")) {
                mine.merge(f.getClassName().substring(26)+"."+f.getMethodName(),1,Integer::sum);
                break;
            } else if(f.getMethodName().contains("sableseas$")) { mine.merge(f.getMethodName().replaceAll(".*sableseas\\$",f.getClassName().replaceAll(".*\\.","")+" "),1,Integer::sum); break; }
            if(samples%4000!=0) continue;
            long now=System.nanoTime(),count=Math.max(1,frames-from);
            double each=(now-at)/1e6/samples/count;
            int all=mine.values().stream().mapToInt(i->i).sum();
            ShipGallery.say(String.format(Locale.ROOT,"quadro: %d em %.0f s, mod %.2f ms por quadro",count,(now-at)/1e9,all*each));
            mine.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).limit(14)
                    .forEach(e->ShipGallery.say(String.format(Locale.ROOT,"quadro   %.3f ms %s",e.getValue()*each,e.getKey())));
            mine.clear(); samples=0; at=System.nanoTime(); from=frames;
        }
    }
    private static boolean driver(StackTraceElement f) { return f.isNativeMethod() || f.getClassName().startsWith("org.lwjgl"); }
}
