package com.toin.piratesableseas.leve;

import com.sun.management.OperatingSystemMXBean;
import com.sun.management.ThreadMXBean;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.event.*;
import com.toin.piratesableseas.ocean.SeaSwell;
import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import jdk.jfr.Recording;
import jdk.jfr.consumer.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.lwjgl.opengl.*;

/**
 * Mede, no mesmo mundo e na mesma câmera, quanto o jogo gasta por quadro e por tique, e em que parte do mod.
 * Só usa o que já existia na versão de antes, para rodar igual nas duas.
 */
@EventBusSubscriber(modid="sableseas",value=Dist.CLIENT)
public final class LeveBench {
    private static final String PLAN=System.getProperty("sableseas.leve",""),VARIANT=System.getProperty("sableseas.leve.variante","agora");
    private static final boolean PHOTOS=Boolean.getBoolean("sableseas.leve.fotos");
    private static final long BORN=System.nanoTime();
    private static final ThreadMXBean CPU=(ThreadMXBean)ManagementFactory.getThreadMXBean();
    private static final Deque<String> left=new ArrayDeque<>(List.of(PLAN.split(",")));
    private static boolean entered,built;
    private static volatile boolean over;
    private static volatile String photo;
    private static BlockPos sea;
    private static final BlockPos BEACH=new BlockPos(-4294,63,1699);
    private static String scene;
    private static long begun;
    private static final TreeMap<Long,List<Consumer<ServerLevel>>> script=new TreeMap<>();
    private static LongFunction<Vec3> eye,aim;

    /** Ships, giants and storms that come by chance would weigh on one side of the comparison only. */
    private static void still() {
        for(var name:List.of("crew.CrewConfig.natural","giants.GiantsConfig.natural","giants.GiantsConfig.events")) try {
            int cut=name.lastIndexOf('.');
            var f=Class.forName("com.toin.piratesableseas."+name.substring(0,cut)).getDeclaredField(name.substring(cut+1));
            f.setAccessible(true);
            ((net.neoforged.neoforge.common.ModConfigSpec.BooleanValue)f.get(null)).set(false);
        } catch(ReflectiveOperationException | RuntimeException e) { say("FAIL acaso ligado "+name+" "+e); }
    }
    private static int bodies(ServerLevel l) { var c=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(l); int n=0; for(var ignored:c.getAllSubLevels()) n++; return n; }

    static void say(String text) { System.out.println("LEVE "+VARIANT+" "+text); }
    private static void at(long tick,Consumer<ServerLevel> act) { script.computeIfAbsent(tick,k->new ArrayList<>()).add(act); }

    // ------------------------------------------------------------ the clock and what it counts
    private static final int CAP=40000;
    private static final class Series {
        final long[] v=new long[CAP]; int n;
        void add(long x) { if(n<CAP) v[n++]=x; }
        double at(double share) { if(n==0) return 0; var s=Arrays.copyOf(v,n); Arrays.sort(s); return s[Math.min(n-1,(int)(share*n))]; }
        double mean() { double sum=0; for(int i=0;i<n;i++) sum+=v[i]; return n==0?0:sum/n; }
    }
    private static volatile Window window;
    private static final class Window {
        final String name; final long start=System.nanoTime();
        final Series frameCpu=new Series(),frameWall=new Series(),frameBytes=new Series(),tickCpu=new Series(),tickBytes=new Series(),server=new Series(),serverBytes=new Series(),between=new Series();
        final Series fragments=new Series(),vertices=new Series();
        final Map<Long,Long> threads=new HashMap<>();
        final long process=((OperatingSystemMXBean)ManagementFactory.getOperatingSystemMXBean()).getProcessCpuTime();
        final Map<String,Long> gc=new HashMap<>();
        Recording jfr;
        Window(String name) {
            this.name=name;
            for(long id:CPU.getAllThreadIds()) threads.put(id,CPU.getThreadCpuTime(id));
            for(var b:ManagementFactory.getGarbageCollectorMXBeans()) gc.put(b.getName(),b.getCollectionTime());
            try {
                jfr=new Recording();
                jfr.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(10));
                jfr.enable("jdk.NativeMethodSample").withPeriod(java.time.Duration.ofMillis(10));
                jfr.enable("jdk.ObjectAllocationSample").with("throttle","400/s").withStackTrace();
                jfr.start();
            } catch(RuntimeException broken) { say("sem JFR "+broken); jfr=null; }
        }
    }
    private static long frameCpu,frameWall,frameBytes,tickCpu,tickBytes,lastFrame;
    private static int[] queries; private static boolean counting;
    private static boolean stats;

    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void frameBegins(RenderFrameEvent.Pre event) {
        var w=window;
        if(PLAN.isEmpty() || w==null) return;
        if(queries==null) {
            stats=GL.getCapabilities().GL_ARB_pipeline_statistics_query || GL.getCapabilities().OpenGL46;
            queries=new int[2];
            GL15C.glGenQueries(queries);
        }
        if(stats && w.frameCpu.n%8==0) { // Asking for the answer stalls, so only now and then.
            GL15C.glBeginQuery(ARBPipelineStatisticsQuery.GL_FRAGMENT_SHADER_INVOCATIONS_ARB,queries[0]);
            GL15C.glBeginQuery(ARBPipelineStatisticsQuery.GL_VERTICES_SUBMITTED_ARB,queries[1]);
            counting=true;
        }
        frameWall=System.nanoTime(); frameBytes=CPU.getCurrentThreadAllocatedBytes(); frameCpu=CPU.getCurrentThreadCpuTime();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void frameEnds(RenderFrameEvent.Post event) {
        var w=window;
        long now=System.nanoTime();
        if(w!=null && frameWall!=0) {
            w.frameCpu.add(CPU.getCurrentThreadCpuTime()-frameCpu);
            w.frameBytes.add(CPU.getCurrentThreadAllocatedBytes()-frameBytes);
            w.frameWall.add(now-frameWall);
            if(lastFrame!=0) w.between.add(now-lastFrame);
            lastFrame=now;
        } else lastFrame=0;
        if(counting) {
            counting=false;
            GL15C.glEndQuery(ARBPipelineStatisticsQuery.GL_FRAGMENT_SHADER_INVOCATIONS_ARB);
            GL15C.glEndQuery(ARBPipelineStatisticsQuery.GL_VERTICES_SUBMITTED_ARB);
            long f=GL33C.glGetQueryObjectui64(queries[0],GL15C.GL_QUERY_RESULT),v=GL33C.glGetQueryObjectui64(queries[1],GL15C.GL_QUERY_RESULT);
            if(w!=null) { w.fragments.add(f); w.vertices.add(v); }
        }
        frameWall=0;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void tickBegins(ClientTickEvent.Pre event) {
        if(PLAN.isEmpty()) return;
        tickBytes=CPU.getCurrentThreadAllocatedBytes(); tickCpu=CPU.getCurrentThreadCpuTime();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void tickEnds(ClientTickEvent.Post event) {
        if(PLAN.isEmpty()) return;
        var w=window;
        if(w!=null && tickCpu!=0) { w.tickCpu.add(CPU.getCurrentThreadCpuTime()-tickCpu); w.tickBytes.add(CPU.getCurrentThreadAllocatedBytes()-tickBytes); }
        client();
    }
    private static long serverBegan,serverBytes;
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void serverBegins(ServerTickEvent.Pre event) { serverBegan=System.nanoTime(); serverBytes=PLAN.isEmpty()?0:CPU.getCurrentThreadAllocatedBytes(); }

    private static void open(String name) { window=null; lastFrame=0; for(var b:ManagementFactory.getMemoryPoolMXBeans()) if(b.getType()==MemoryType.HEAP) b.resetPeakUsage(); window=new Window(name); }
    private static void close() {
        var w=window;
        window=null;
        if(w==null) return;
        double seconds=(System.nanoTime()-w.start)/1e9;
        long process=((OperatingSystemMXBean)ManagementFactory.getOperatingSystemMXBean()).getProcessCpuTime()-w.process;
        var row=new TreeMap<String,Object>();
        row.put("quadros",w.frameCpu.n); row.put("segundos",round(seconds));
        row.put("quadro_cpu_med",round(w.frameCpu.at(.5)/1e6)); row.put("quadro_cpu_p95",round(w.frameCpu.at(.95)/1e6)); row.put("quadro_cpu_media",round(w.frameCpu.mean()/1e6));
        row.put("quadro_tela_med",round(w.between.at(.5)/1e6)); row.put("quadro_tela_p95",round(w.between.at(.95)/1e6));
        row.put("quadro_kb",round(w.frameBytes.mean()/1024));
        row.put("tique_cpu_med",round(w.tickCpu.at(.5)/1e6)); row.put("tique_cpu_p95",round(w.tickCpu.at(.95)/1e6)); row.put("tique_cpu_media",round(w.tickCpu.mean()/1e6)); row.put("tique_kb",round(w.tickBytes.mean()/1024)); row.put("tiques",w.tickCpu.n);
        row.put("servidor_med",round(w.server.at(.5)/1e6)); row.put("servidor_p95",round(w.server.at(.95)/1e6)); row.put("servidor_max",round(w.server.at(1)/1e6)); row.put("servidor_kb",round(w.serverBytes.mean()/1024)); row.put("servidor_tiques",w.server.n);
        row.put("pixels_mil",round(w.fragments.at(.5)/1000)); row.put("vertices_mil",round(w.vertices.at(.5)/1000));
        // What a second at 60 pictures and 20 ticks would cost the thread that draws.
        row.put("segundo_a_60fps_ms",round((w.frameCpu.mean()*60+w.tickCpu.mean()*20)/1e6));
        long pause=0; for(var b:ManagementFactory.getGarbageCollectorMXBeans()) pause+=b.getCollectionTime()-w.gc.getOrDefault(b.getName(),0L);
        row.put("gc_ms_por_s",round(pause/seconds)); row.put("processo_nucleos",round(process/1e9/seconds));
        var threads=new TreeMap<String,Double>();
        for(var info:CPU.getThreadInfo(CPU.getAllThreadIds())) if(info!=null) {
            double spent=(CPU.getThreadCpuTime(info.getThreadId())-w.threads.getOrDefault(info.getThreadId(),0L))/1e6/seconds;
            if(spent>1) threads.merge(info.getThreadName().replaceAll("[0-9#]+","N"),spent,Double::sum);
        }
        threads.replaceAll((k,v)->round(v));
        row.put("fios_ms_por_s",threads);
        say("medida "+scene+"."+w.name+" "+json(row));
        if(w.jfr!=null) try {
            w.jfr.stop();
            var file=Path.of("leve.jfr");
            w.jfr.dump(file); w.jfr.close();
            // Reading it takes a while, and the next part of the scene must not pay for that.
            read(file,scene+"."+w.name,w);
        } catch(Exception broken) { say("JFR "+broken); }
    }
    private static double round(double v) { return Math.round(v*1000)/1000.; }
    private static String json(Object o) {
        if(o instanceof Map<?,?> m) { var parts=new ArrayList<String>(); m.forEach((k,v)->parts.add("\""+k+"\":"+json(v))); return "{"+String.join(",",parts)+"}"; }
        return o instanceof Number?o.toString():"\""+o+"\"";
    }

    // ------------------------------------------------------------ whose code
    private static boolean ours(String c) { return c.startsWith("com.toin.piratesableseas.") && !c.contains(".leve."); }
    private static String name(RecordedMethod m) {
        var c=m.getType().getName();
        var n=m.getName();
        if(n.contains("sableseas$")) return "~"+c.substring(c.lastIndexOf('.')+1)+"."+n.replaceAll(".*sableseas\\$","");
        return c.substring(c.lastIndexOf('.')+1)+"."+n;
    }
    private static void read(Path file,String what,Window w) throws java.io.IOException {
        record Key(String thread,boolean tick) {}
        Map<Key,Map<String,Integer>> root=new HashMap<>(),leaf=new HashMap<>(),whose=new HashMap<>(),top=new HashMap<>(),through=new HashMap<>(),drawn=new HashMap<>(),within=new HashMap<>();
        Map<Key,Integer> all=new HashMap<>(),mine=new HashMap<>();
        Map<String,Map<String,Long>> bytes=new HashMap<>();
        try(var in=new RecordingFile(file)) {
            while(in.hasMoreEvents()) {
                var e=in.readEvent();
                var kind=e.getEventType().getName();
                if(kind.equals("jdk.ObjectAllocationSample")) {
                    var stack=e.getStackTrace(); var thread=e.getThread();
                    if(stack==null || thread==null || thread.getJavaName()==null) continue;
                    String at=null;
                    for(var f:stack.getFrames()) if(ours(f.getMethod().getType().getName()) || f.getMethod().getName().contains("sableseas$")) { at=name(f.getMethod()); break; }
                    if(at!=null) bytes.computeIfAbsent(thread.getJavaName(),k->new HashMap<>()).merge(at,e.getLong("weight"),Long::sum);
                    continue;
                }
                if(!kind.endsWith("Sample")) continue;
                var thread=e.getThread("sampledThread");
                var stack=e.getStackTrace();
                if(thread==null || stack==null || thread.getJavaName()==null) continue;
                var t=thread.getJavaName().replaceAll("[0-9#]+","N");
                if(!t.equals("Render thread") && !t.equals("Server thread") && !t.contains("Sable Seas") && !t.contains("sableseas")) continue;
                boolean tick=false,rest=false; String outer=null,inner=null,lib=null,asked=null;
                var passed=new HashSet<String>(); var own=new HashSet<String>();
                for(var f:stack.getFrames()) {
                    var m=f.getMethod(); var c=m.getType().getName();
                    if(c.contains(".leve.")) rest=true;
                    if(!c.startsWith("java.") && !c.startsWith("jdk.") && !c.startsWith("it.unimi") && !c.startsWith("org.joml")) passed.add(name(m));
                    if(t.equals("Render thread") && c.equals("net.minecraft.client.Minecraft") && m.getName().equals("tick")) tick=true;
                    if(t.equals("Server thread") && (m.getName().equals("waitUntilNextTick") || m.getName().equals("managedBlock"))) rest=true;
                    if(ours(c)) own.add(name(m));
                    if(ours(c) || m.getName().contains("sableseas$")) { if(inner==null) inner=name(m); outer=name(m); }
                    // Who waits for the driver, past the layers that everybody draws through.
                    if("driver".equals(lib) && asked==null && !c.startsWith("org.lwjgl") && !c.startsWith("com.mojang.blaze3d") && !c.contains("MultiBufferSource") && !c.endsWith("RenderType") && !c.contains("ShaderInstance")) asked=name(m)+":"+f.getLineNumber();
                    if(lib==null && !c.startsWith("java.") && !c.startsWith("jdk.") && !c.startsWith("sun.") && !c.startsWith("it.unimi") && !c.startsWith("org.joml") && !c.startsWith("com.google")) lib=m.getName().contains("sableseas$")?"sableseas":family(c);
                }
                if(rest) continue;
                var key=new Key(t,tick);
                all.merge(key,1,Integer::sum);
                for(var p:own) within.computeIfAbsent(key,k->new HashMap<>()).merge(p,1,Integer::sum);
                for(var p:passed) through.computeIfAbsent(key,k->new HashMap<>()).merge(p,1,Integer::sum);
                if(inner!=null) { mine.merge(key,1,Integer::sum); root.computeIfAbsent(key,k->new HashMap<>()).merge(outer,1,Integer::sum); leaf.computeIfAbsent(key,k->new HashMap<>()).merge(inner,1,Integer::sum); }
                whose.computeIfAbsent(key,k->new HashMap<>()).merge(lib==null?"?":lib,1,Integer::sum);
                if(asked!=null) drawn.computeIfAbsent(key,k->new HashMap<>()).merge(asked,1,Integer::sum);
                var tip=stack.getFrames().getFirst().getMethod();
                top.computeIfAbsent(key,k->new HashMap<>()).merge(name(tip),1,Integer::sum);
            }
        }
        for(var key:all.keySet()) {
            int n=all.get(key); if(n<20) continue;
            // Samples become milliseconds through the time that the thread really spent.
            double ms=switch(key.thread) {
                case "Render thread" -> key.tick?w.tickCpu.mean()/1e6:w.frameCpu.mean()/1e6;
                case "Server thread" -> w.server.mean()/1e6;
                default -> 0;
            };
            var where=what+(key.thread.equals("Render thread")?key.tick?" tique":" quadro":key.thread.equals("Server thread")?" servidor":" "+key.thread.replace(' ','_'));
            say(String.format(Locale.ROOT,"parte %s amostras %d, do mod %.1f%% = %.3f ms",where,n,100.*mine.getOrDefault(key,0)/n,ms*mine.getOrDefault(key,0)/n));
            tell(where+" de_quem",whose.get(key),n,ms,12);
            if(drawn.containsKey(key)) tell(where+" driver_de",drawn.get(key),n,ms,22);
            tell(where+" entrada",root.get(key),n,ms,26);
            tell(where+" metodo",leaf.get(key),n,ms,34);
            tell(where+" ponta",top.get(key),n,ms,14);
            tell(where+" passa_por",through.get(key),n,ms,50);
            if(within.containsKey(key)) tell(where+" por_dentro",within.get(key),n,ms,60);
        }
        double seconds=(double)Math.max(1,w.tickCpu.n)/20;
        bytes.forEach((t,map)->{ if(t.equals("Render thread") || t.equals("Server thread")) map.entrySet().stream().sorted(Map.Entry.<String,Long>comparingByValue().reversed()).limit(12)
                .forEach(e->say(String.format(Locale.ROOT,"bytes %s %s %.2f MB/s %s",what,t.replace(' ','_'),e.getValue()/1e6/seconds,e.getKey()))); });
    }
    private static String family(String c) {
        if(c.startsWith("com.toin.")) return "sableseas";
        if(c.startsWith("net.minecraft.") || c.startsWith("com.mojang.")) return "minecraft";
        if(c.startsWith("org.lwjgl")) return "driver";
        var p=c.split("\\.");
        return p.length>2?p[0]+"."+p[1]+"."+p[2]:c;
    }
    private static void tell(String where,Map<String,Integer> map,int n,double ms,int most) {
        if(map!=null) map.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).limit(most)
                .forEach(e->say(String.format(Locale.ROOT,"perfil %s %.1f%% %.3f %s",where,100.*e.getValue()/n,ms*e.getValue()/n,e.getKey())));
    }

    // ------------------------------------------------------------ memory
    private static void memory(String when) {
        for(int i=0;i<3;i++) { System.gc(); try { Thread.sleep(150); } catch(InterruptedException e) { return; } }
        long heap=ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(),off=ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage().getUsed();
        long direct=0; for(var p:ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class)) direct+=p.getMemoryUsed();
        long resident=0;
        try { for(var l:Files.readAllLines(Path.of("/proc/self/status"))) if(l.startsWith("VmRSS")) resident=Long.parseLong(l.replaceAll("[^0-9]",""))*1024; } catch(Exception absent) { /* not Linux */ }
        say(String.format(Locale.ROOT,"memoria %s heap %.1f MB, fora %.1f MB, buffers %.1f MB, processo %.0f MB",when,heap/1048576.,off/1048576.,direct/1048576.,resident/1048576.));
        try {
            var text=(String)ManagementFactory.getPlatformMBeanServer().invoke(new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand"),"gcClassHistogram",new Object[]{null},new String[]{String[].class.getName()});
            long own=0; int shown=0;
            var big=new ArrayList<String>();
            for(var line:text.split("\n")) {
                var c=line.trim().split("\\s+");
                if(c.length<4 || !c[0].endsWith(":")) continue;
                if(shown++<14) big.add(c[3]+" "+Long.parseLong(c[2])/1024+"K");
                if(c[3].contains("com.toin.piratesableseas")) own+=Long.parseLong(c[2]);
            }
            say("memoria "+when+" objetos do mod "+own/1024+"K; maiores "+big);
        } catch(Exception broken) { say("histograma "+broken); }
    }
    /** Bytes that the mod's pictures take in video memory, which on a laptop is the same memory as everything else. */
    private static void textures() {
        long sum=0,every=0; var all=new TreeMap<Long,String>(Comparator.reverseOrder());
        try {
            java.lang.reflect.Field f=null;
            for(var x:net.minecraft.client.renderer.texture.TextureManager.class.getDeclaredFields()) if(Map.class.isAssignableFrom(x.getType())) { f=x; break; }
            f.setAccessible(true);
            int before=GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
            for(var e:((Map<?,?>)f.get(Minecraft.getInstance().getTextureManager())).entrySet()) {
                int id=((net.minecraft.client.renderer.texture.AbstractTexture)e.getValue()).getId();
                GL11C.glBindTexture(GL11C.GL_TEXTURE_2D,id);
                long bytes=0;
                for(int level=0;level<14;level++) {
                    int width=GL11C.glGetTexLevelParameteri(GL11C.GL_TEXTURE_2D,level,GL11C.GL_TEXTURE_WIDTH);
                    if(width==0) break;
                    if(GL11C.glGetTexLevelParameteri(GL11C.GL_TEXTURE_2D,level,GL13C.GL_TEXTURE_COMPRESSED)!=0) { bytes+=GL11C.glGetTexLevelParameteri(GL11C.GL_TEXTURE_2D,level,GL13C.GL_TEXTURE_COMPRESSED_IMAGE_SIZE); continue; }
                    int bits=0; for(int p:new int[]{GL11C.GL_TEXTURE_RED_SIZE,GL11C.GL_TEXTURE_GREEN_SIZE,GL11C.GL_TEXTURE_BLUE_SIZE,GL11C.GL_TEXTURE_ALPHA_SIZE}) bits+=GL11C.glGetTexLevelParameteri(GL11C.GL_TEXTURE_2D,level,p);
                    bytes+=(long)width*GL11C.glGetTexLevelParameteri(GL11C.GL_TEXTURE_2D,level,GL11C.GL_TEXTURE_HEIGHT)*bits/8;
                }
                every+=bytes;
                if(e.getKey().toString().contains("sableseas")) { sum+=bytes; all.merge(bytes,e.getKey().toString(),(a,b)->a+"+"+b); }
            }
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D,before);
            say(String.format(Locale.ROOT,"texturas do mod %.1f MB de %.1f MB; %s",sum/1048576.,every/1048576.,all.entrySet().stream().limit(40).map(e->e.getValue().replace("sableseas:","")+" "+e.getKey()/1024+"K").toList()));
        } catch(Exception broken) { say("texturas "+broken); }
    }
    private static volatile String remember;

    // ------------------------------------------------------------ the game
    private static void client() {
        var mc=Minecraft.getInstance();
        if(System.nanoTime()-BORN>2_300_000_000_000L) { say("FAIL tempo esgotado"); mc.stop(); return; }
        mc.options.pauseOnLostFocus=false;
        mc.options.hideGui=true;
        if(!entered && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            entered=true;
            say("menu em "+(System.nanoTime()-BORN)/1_000_000+" ms desde a primeira classe");
            remember="no menu";
            profile();
            mc.createWorldOpenFlows().createFreshLevel("Leve-"+System.currentTimeMillis(),
                    new LevelSettings("Leve",GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                    new WorldOptions(771L,false,false),WorldPresets::createNormalWorldDimensions,mc.screen);
        }
        var when=remember;
        if(when!=null) {
            memory(when); textures(); remember=null;
            var heap=System.getProperty("sableseas.leve.heap","");
            if(!heap.isEmpty()) try {
                var file=Path.of(heap,VARIANT+"-"+when.replace(' ','-')+".hprof");
                Files.deleteIfExists(file);
                ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class).dumpHeap(file.toString(),true);
            } catch(java.io.IOException broken) { say("sem foto da memoria "+broken); }
        }
        var name=photo;
        if(name!=null) { photo=null; Screenshot.grab(mc.gameDirectory,VARIANT+"-"+name+".png",mc.getMainRenderTarget(),c->{}); }
        if(over) mc.stop();
    }
    /** The profile of the new version, by the name of its setting, so the same file still compiles against the old one. */
    private static void profile() {
        var wanted=System.getProperty("sableseas.leve.perfil","");
        if(wanted.isEmpty()) return;
        try {
            Class.forName("com.toin.piratesableseas.client.Quality").getMethod("force",String.class).invoke(null,wanted);
            say("perfil "+wanted);
        } catch(ReflectiveOperationException absent) {
            try { var f=com.toin.piratesableseas.SableSeasConfig.preset; f.set(Enum.valueOf(com.toin.piratesableseas.client.GraphicsPreset.class,wanted)); say("preset antigo "+wanted); }
            catch(RuntimeException broken) { say("FAIL sem perfil "+wanted); }
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void server(ServerTickEvent.Post event) {
        if(PLAN.isEmpty()) return;
        var w=window;
        if(w!=null) { w.server.add(System.nanoTime()-serverBegan); w.serverBytes.add(CPU.getCurrentThreadAllocatedBytes()-serverBytes); }
        var level=event.getServer().overworld();
        var players=event.getServer().getPlayerList().getPlayers();
        if(players.isEmpty()) return;
        var player=players.getFirst();
        if(!built) {
            built=true;
            var server=event.getServer();
            for(var rule:List.of(GameRules.RULE_DOMOBSPAWNING,GameRules.RULE_WEATHER_CYCLE,GameRules.RULE_DAYLIGHT)) level.getGameRules().getRule(rule).set(false,server);
            level.setDayTime(3500);
            var found=level.findClosestBiome3d(x->x.is(BiomeTags.IS_DEEP_OCEAN),new BlockPos(1866,60,3),6000,64,64);
            sea=found==null?new BlockPos(1866,63,3):found.getFirst().atY(63);
            player.setGameMode(GameType.SPECTATOR);
        }
        if(remember!=null) return;
        if(script.isEmpty()) {
            if(left.isEmpty()) { over=true; return; }
            scene=left.poll();
            begun=level.getGameTime();
            eye=aim=null;
            still();
            write(scene);
            return;
        }
        long t=level.getGameTime()-begun;
        while(!script.isEmpty() && script.firstKey()<=t) for(var act:script.pollFirstEntry().getValue()) {
            try { act.accept(level); } catch(RuntimeException broken) { say("FAIL cena "+scene+" "+broken); broken.printStackTrace(); }
        }
        if(eye!=null) {
            var from=eye.apply(t); var d=aim.apply(t).subtract(from);
            player.teleportTo(level,from.x,from.y-player.getEyeHeight(),from.z,(float)Math.toDegrees(Math.atan2(-d.x,d.z)),(float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
        }
        for(var p:crowd) p.move(level);
    }

    // ------------------------------------------------------------ the scenes
    private static CrewedShip sail(ServerLevel l,String id,Vec3 at,float heading) {
        for(int x=-3;x<=3;x++) for(int z=-3;z<=3;z++) l.getChunk(((int)Math.floor(at.x)>>4)+x,((int)Math.floor(at.z)>>4)+z);
        return SeaCrewApi.spawn(l,ResourceLocation.parse("sableseas:"+id),at,heading).orElseThrow(()->new IllegalStateException("sem navio "+id));
    }
    private static Vec3 open(double x,double y,double z) { return new Vec3(sea.getX()+x,63+y,sea.getZ()+z); }
    /** The camera travels like somebody at the rail of a ship that makes six metres a second. */
    private static void ride(Vec3 from,Vec3 to,double dx,double dz) { eye=t->from.add(dx*t,.3*Math.sin(t*.06),dz*t); aim=t->to.add(dx*t,0,dz*t); }
    private static void measure(long from,long length,String name) { at(from,l->{ say("corpos em "+scene+"."+name+" "+bodies(l)); open(name); }); at(from+length,l->close()); if(PHOTOS) at(from+length/2,l->photo=scene+"."+name); }

    private static void write(String name) {
        switch(name) {
            // The sea alone, deep water, from the height of a deck.
            case "mar" -> {
                at(1,l->ride(open(0,6,0),open(40,-2,60),.17,.25));
                measure(500,600,"navegando");
                at(1110,l->{ var here=eye.apply(1110); var there=aim.apply(1110); eye=t->here; aim=t->there; });
                measure(1160,400,"parado");
                at(1570,l->remember="mar aberto");
                at(1580,l->{});
            }
            case "praia" -> {
                at(1,l->{ var shore=Vec3.atLowerCornerOf(BEACH).add(.5,0,.5); eye=t->shore.add(9-.02*Math.max(0,t-500),4.5,-18); aim=t->shore.add(-26,-1,16); });
                measure(700,600,"rebentacao");
                at(1310,l->remember="praia");
                at(1320,l->{});
            }
            // Four hulls with crews and all their canvas, seen from close by, as in a fight.
            case "navios" -> {
                var fleet=new ArrayList<CrewedShip>();
                at(1,l->ride(open(-34,9,-46),open(0,5,0),0,0));
                at(300,l->{ int i=0; for(var id:List.of("corsair","merchant","galleon","longship")) fleet.add(sail(l,id,open((i%2)*46-10,0,(i/2)*44-10),90*i++)); });
                at(302,l->{ eye=t->middle(fleet).add(-34,11,-48); aim=t->middle(fleet).add(0,4,0); });
                measure(620,600,"quatro");
                at(1230,l->remember="navios");
                at(1240,l->drop(l,fleet));
                at(1300,l->{});
            }
            case "tudo" -> {
                var fleet=new ArrayList<CrewedShip>(); var beasts=new ArrayList<Giant>();
                at(1,l->ride(open(-34,9,-46),open(0,5,0),0,0));
                at(300,l->{ int i=0; for(var id:List.of("corsair","galleon","thief","junk")) fleet.add(sail(l,id,open((i%2)*52-10,0,(i/2)*50-10),90*i++)); });
                at(302,l->{ eye=t->middle(fleet).add(-36,13,-52); aim=t->middle(fleet).add(0,4,0); });
                at(420,l->{ int i=0; for(var id:List.of("baleia","cipactra","krakhul","raijura")) { var g=Giants.spawn(l,Kind.get(id),open(90*Math.cos(i*1.57),0,90*Math.sin(i*1.57)),i*80,true); i++; if(g!=null) beasts.add(g); } });
                at(620,l->{ long born=l.getGameTime()+20; SwellCue.send(l,new SeaSwell.Swell(900_001,SeaSwell.Shape.WALL,sea.getX()-190,sea.getZ(),.82,0,15,24,150,born,590)); SeaEvents.start(l,"granizo",l.players().getFirst(),false); });
                for(int k=0;k<6;k++) { int n=k; at(640+k*100,l->{ for(var g:beasts) if(!g.isRemoved()) g.act(1+n%3); }); }
                measure(640,600,"tudo");
                at(1250,l->remember="tudo");
                at(1260,l->{ drop(l,fleet); for(var g:beasts) g.discard(); SeaSwell.forget(l); });
                at(1320,l->{});
            }
            case "servidor" -> crowd();
            default -> say("FAIL cena desconhecida "+name);
        }
    }
    private static Vec3 middle(List<CrewedShip> fleet) {
        double x=0,z=0; int n=0;
        for(var s:fleet) if(!s.ship().isRemoved()) { x+=s.position().x; z+=s.position().z; n++; }
        return n==0?open(0,0,0):new Vec3(x/n,63,z/n);
    }
    private static void drop(ServerLevel l,List<CrewedShip> fleet) {
        var container=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(l);
        for(var s:fleet) if(!s.ship().isRemoved()) { s.disband(); container.removeSubLevel(s.ship(),dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED); }
        fleet.clear();
    }

    // ------------------------------------------------------------ a full server: eight people, each on a ship of their own, far apart
    private static final List<Guest> crowd=new ArrayList<>();
    private static final class Guest {
        final FakePlayer body; CrewedShip ship; Vec3 at; final double dx,dz;
        Guest(ServerLevel l,int i,Vec3 at) {
            this.at=at; double a=i*.785; dx=.22*Math.cos(a); dz=.22*Math.sin(a);
            body=new FakePlayer(l,new com.mojang.authlib.GameProfile(new UUID(77,i),"Marujo"+i));
            body.setPos(at.x,at.y,at.z);
            // Like somebody who joined: the chunks around come with the player, and every system sees one more of them.
            body.setServerLevel(l);
            try {
                var list=net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
                list.setAccessible(true);
                @SuppressWarnings("unchecked") var players=(List<ServerPlayer>)list.get(l.getServer().getPlayerList());
                players.add(body);
            } catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
            // Mods ask the connection what the other side understands. Nobody is there, but the line has to exist.
            var line=body.connection.getConnection();
            if(line.channel()==null) new io.netty.channel.embedded.EmbeddedChannel(line);
            l.addNewPlayer(body);
        }
        void move(ServerLevel l) {
            if(ship!=null && !ship.ship().isRemoved()) at=ship.position().add(0,4,0); else at=at.add(dx,0,dz);
            body.setPos(at.x,at.y,at.z);
            l.getChunkSource().move(body);
        }
    }
    private static void quit(ServerLevel l,FakePlayer body) {
        try {
            var list=net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
            list.setAccessible(true);
            ((List<?>)list.get(l.getServer().getPlayerList())).remove(body);
        } catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static void crowd() {
        var kinds=List.of("corsair","galleon","junk","longship","schooner","cutter","merchant","dhow");
        var fleet=new ArrayList<CrewedShip>();
        at(1,l->{ Minecraft.getInstance().execute(()->Minecraft.getInstance().options.framerateLimit().set(10)); ride(open(0,30,0),open(0,0,10),0,0); });
        // Nobody looks. The picture would take the cores away from the server.
        at(60,l->Minecraft.getInstance().noRender=true);
        measure(400,300,"um_jogador");
        at(720,l->{
            int found=0;
            // Only on deep water, as far apart as their view reaches.
            for(int ring=1;ring<9 && found<8;ring++) for(int a=0;a<8*ring && found<8;a++) {
                double x=sea.getX()+ring*420*Math.cos(a*Math.PI/4/ring),z=sea.getZ()+ring*420*Math.sin(a*Math.PI/4/ring);
                boolean deep=true; for(int k=0;k<5 && deep;k++) deep=l.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(((int)x>>2)+(k==1?12:k==2?-12:0),13,((int)z>>2)+(k==3?12:k==4?-12:0),l.getChunkSource().randomState().sampler()).is(BiomeTags.IS_DEEP_OCEAN);
                if(deep && crowd.stream().noneMatch(g->Math.hypot(g.at.x-x,g.at.z-z)<390)) { crowd.add(new Guest(l,found++,new Vec3(x,67,z))); }
            }
            say("servidor com "+(1+crowd.size())+" jogadores");
        });
        measure(1900,400,"oito_sem_navio");
        at(2310,l->{ int i=0; for(var g:crowd) { g.ship=sail(l,kinds.get(i%8),new Vec3(g.at.x,63,g.at.z),45*i++); var hands=g.ship.crew(); g.ship.disband(); hands.forEach(net.minecraft.world.entity.Entity::discard); } });
        measure(2700,500,"oito_navios");
        at(3210,l->{ int i=0; for(var g:crowd) if(!g.ship.ship().isRemoved()) { var p=g.ship.position(); fleet.add(sail(l,kinds.get((i+3)%8),new Vec3(p.x+60,63,p.z+20),45*i++)); } });
        measure(3500,500,"mais_oito_npc");
        // The same eight crews, but out where nobody can make out a face.
        at(4005,l->{ drop(l,fleet); int i=0; for(var g:crowd) if(!g.ship.ship().isRemoved()) { var p=g.ship.position(); fleet.add(sail(l,kinds.get((i+3)%8),new Vec3(p.x+118,63,p.z+20),45*i++)); } });
        measure(4300,500,"oito_npc_longe");
        at(4810,l->{
            say("navios vivos "+crowd.stream().filter(g->!g.ship.ship().isRemoved()).count()+" e "+fleet.stream().filter(CrewedShip::active).count());
            remember="servidor cheio";
        });
        at(4820,l->{ for(var g:crowd) { quit(l,g.body); l.removePlayerImmediately(g.body,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED); } crowd.clear(); });
        at(4840,l->Minecraft.getInstance().noRender=false);
    }
}
