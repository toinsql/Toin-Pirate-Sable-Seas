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
    private static final Map<String,Integer> mine=new TreeMap<>(),from_=new TreeMap<>();
    private static int samples;
    private static Thread probe;

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if(System.getProperty("sableseas.shipGallery","").isEmpty() && !Boolean.getBoolean("sableseas.frameCost") || Minecraft.getInstance().level==null) return;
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
            if(stack.length>0 && !driver(stack[0])) for(int i=0;i<stack.length;i++) if(ours(stack[i])) {
                int out=i;
                while(out<stack.length-1 && (ours(stack[out]) || stack[out].getMethodName().equals("getFluidState"))) out++;
                mine.merge(name(stack[i]),1,Integer::sum);
                from_.merge(name(stack[out-1])+" <- "+name(stack[out]),1,Integer::sum);
                break;
            }
            var ask=asked;
            if(ask==null && (samples%4000!=0 || Boolean.getBoolean("sableseas.frameCost"))) continue;
            asked=null;
            long now=System.nanoTime(),count=Math.max(1,frames-from);
            double each=(now-at)/1e6/samples/count;
            int all=mine.values().stream().mapToInt(i->i).sum();
            ShipGallery.say(String.format(Locale.ROOT,"quadro%s: %d em %.0f s, mod %.2f ms por quadro",ask==null?"":" "+ask,count,(now-at)/1e9,all*each));
            for(var map:List.of(mine,from_)) map.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).limit(14)
                    .forEach(e->ShipGallery.say(String.format(Locale.ROOT,"quadro   %.3f ms %s",e.getValue()*each,e.getKey())));
            mine.clear(); from_.clear(); samples=0; at=System.nanoTime(); from=frames;
        }
    }
    private static volatile String asked;
    /** Prints what was gathered since the last time, under a name, and starts over. An empty name only starts over. */
    public static void mark(String name) { asked=name; }
    private static boolean ours(StackTraceElement f) { return (f.getClassName().startsWith("com.toin.piratesableseas.") || f.getMethodName().contains("sableseas$")) && !f.getClassName().contains("Gallery") && !f.getClassName().contains("Scenes"); }
    private static String name(StackTraceElement f) { return f.getClassName().replaceAll(".*\\.","")+"."+f.getMethodName().replaceAll(".*sableseas\\$","~"); }
    private static boolean driver(StackTraceElement f) { return f.isNativeMethod() || f.getClassName().startsWith("org.lwjgl"); }
}
