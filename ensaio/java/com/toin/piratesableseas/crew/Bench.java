package com.toin.piratesableseas.crew;

import java.util.*;
import java.util.function.IntConsumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.*;
import net.minecraft.server.level.*;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Measures whole server ticks, with or without Calmaria in the mods folder. */
final class Bench {
    static final boolean CALM=ModList.get().isLoaded("calmaria");
    static void say(String f,Object... a) { System.out.println("CALMA "+(a.length==0?f:String.format(Locale.ROOT,f,a))); }
    static boolean skip(GameTestHelper test,String name) {
        if(List.of(System.getProperty("calmaria.trials","").split(",")).contains(name)) return false;
        test.succeed();
        return true;
    }
    static void run(GameTestHelper test,int length,IntConsumer step) { for(int t=0;t<=length;t++) { int now=t; test.runAfterDelay(40+t,()->{ try { step.accept(now); } catch(RuntimeException e) { say("FAIL no tique %d: %s",now,e); e.printStackTrace(System.out); throw e; } }); } }

    // ------------------------------------------------------------ the clock
    private static final com.sun.management.ThreadMXBean THREADS=(com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();
    private static long begun,allocated;
    private static boolean on;
    private static Round open;
    /** One stretch of ticks. */
    static final class Round {
        final String name;
        final List<Double> ms=new ArrayList<>(),kb=new ArrayList<>();
        final Profile profile;
        Round(String name) { this.name=name; watch(); if(CALM) Probe.clear(); profile=new Profile(); open=this; }
        void close(int ships) {
            open=null;
            profile.on=false;
            say("medida;%s;%d;%.3f;%.3f;%.3f;%.3f;%.0f",name,ships,ms.stream().mapToDouble(x->x).average().orElse(0),at(ms,.5),at(ms,.95),at(ms,1),kb.stream().mapToDouble(x->x).average().orElse(0));
            if(CALM) for(var line:Probe.phases(ms.size())) say("parte;%s;%s",name,line);
            profile.tell(name);
        }
    }
    static double at(List<Double> v,double share) { if(v.isEmpty()) return 0; var s=v.stream().sorted().toList(); return s.get(Math.min(s.size()-1,(int)(share*s.size()))); }
    private static void watch() {
        if(on) return;
        on=true;
        long id=Thread.currentThread().threadId();
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,(ServerTickEvent.Pre e)->{ allocated=THREADS.getThreadAllocatedBytes(id); begun=System.nanoTime(); });
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,(ServerTickEvent.Post e)->{
            var r=open;
            if(r!=null && begun!=0) { r.ms.add((System.nanoTime()-begun)/1e6); r.kb.add((THREADS.getThreadAllocatedBytes(id)-allocated)/1024.); }
            answer(e.getServer());
            // A real server rests between two ticks. Work that is done beside it must not pile up here.
            try { Thread.sleep(8); } catch(InterruptedException stop) { Thread.currentThread().interrupt(); }
        });
    }

    // ------------------------------------------------------------ the players
    static final List<ServerPlayer> crowd=new ArrayList<>();
    static ServerPlayer join(GameTestHelper test,double x,double y,double z) {
        var l=test.getLevel();
        var who=new com.mojang.authlib.GameProfile(UUID.randomUUID(),"marujo"+crowd.size());
        var p=new ServerPlayer(l.getServer(),l,who,ClientInformation.createDefault());
        var connection=new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        l.getServer().getPlayerList().placeNewPlayer(connection,p,net.minecraft.server.network.CommonListenerCookie.createInitial(who,false));
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        p.getAbilities().flying=true;
        p.setNoGravity(true);
        p.moveTo(x,y,z,0,0);
        l.getChunkSource().move(p);
        crowd.add(p);
        return p;
    }
    static void leave() { for(var p:List.copyOf(crowd)) p.getServer().getPlayerList().remove(p); crowd.clear(); }
    /** Nobody reads what is sent to a mock player, so it is thrown away here, and the server's question whether they are still there is answered. */
    private static void answer(net.minecraft.server.MinecraftServer server) {
        for(var p:crowd) {
            if(!(p.connection.getConnection().channel() instanceof io.netty.channel.embedded.EmbeddedChannel channel)) continue;
            Object m;
            while((m=channel.readOutbound())!=null) if(m instanceof ClientboundKeepAlivePacket k) p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
        }
    }

    // ------------------------------------------------------------ whose time
    /** Looks at the server thread every two milliseconds and counts every method that is open. */
    static final class Profile extends Thread {
        private final Thread server=Thread.currentThread();
        private final Map<String,Integer> open=new HashMap<>(),leaf=new HashMap<>();
        private int busy;
        volatile boolean on=true;
        Profile() { super("calmaria-amostras"); setDaemon(true); start(); }
        @Override public void run() {
            while(on) {
                try { Thread.sleep(2); } catch(InterruptedException e) { return; }
                var stack=server.getStackTrace();
                boolean ticking=false,idle=false;
                var seen=new HashSet<String>();
                for(var f:stack) {
                    var c=f.getClassName(); var m=f.getMethodName();
                    if(m.contains("waitUntilNextTick") || m.equals("managedBlock") || c.endsWith(".Bench") || c.endsWith("CalmariaTrials") || c.endsWith("OpenSea")) idle=true;
                    if(c.endsWith("MinecraftServer") && m.startsWith("tickServer")) ticking=true;
                    if(c.startsWith("dev.ryanhcode") || c.startsWith("dev.simulated") || c.startsWith("dev.eriksonn") || c.startsWith("com.toin") || c.startsWith("com.simibubi") || c.startsWith("net.minecraft.server.level") || c.startsWith("rbasamoyai")) seen.add(c.substring(c.lastIndexOf('.')+1)+"."+m);
                }
                if(!ticking || idle || stack.length==0) continue;
                busy++;
                for(var s:seen) open.merge(s,1,Integer::sum);
                leaf.merge(stack[0].getClassName().substring(stack[0].getClassName().lastIndexOf('.')+1)+"."+stack[0].getMethodName(),1,Integer::sum);
            }
        }
        void tell(String name) {
            for(var e:List.of(Map.entry("aberto",open),Map.entry("ponta",leaf)))
                say("perfil;%s;%s;%s",name,e.getKey(),e.getValue().entrySet().stream().sorted((a,b)->b.getValue()-a.getValue()).limit(e.getKey().equals("ponta")?18:60).map(x->x.getKey()+" "+Math.round(1000.*x.getValue()/Math.max(1,busy))/10.).toList());
        }
    }
    private Bench() {}
}
