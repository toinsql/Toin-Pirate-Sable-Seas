package com.toin.piratesableseas.navigation;

import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid="sableseas",value=Dist.CLIENT)
public final class NavigationGallery {
    static final boolean moving=Boolean.getBoolean("sableseas.trial");
    static volatile SeaTrial trial;
    static volatile int elapsed;
    static int next=65;

    @SubscribeEvent public static void sail(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if(moving && trial!=null && elapsed<520) {
            if (elapsed==0 || elapsed==330)
                com.toin.piratesableseas.ocean.GerstnerOcean.setWind(0,-1);
            if (elapsed==125)
                com.toin.piratesableseas.ocean.GerstnerOcean.setWind(0,1);
            trial.step(++elapsed);
            if(elapsed%2==0 && !event.getServer().getPlayerList().getPlayers().isEmpty()) {
                var pos=trial.vessel.logicalPose().position();
                var p=event.getServer().getPlayerList().getPlayers().getFirst();
                double d=12+4*Math.clamp((Math.abs(elapsed-255)-100)/55.,0,1);
                p.teleportTo(trial.level,pos.x()+d*.71,pos.y()+6,pos.z()-d*1.19,31,5);
            }
        }
    }

    static int frames,lastShot;
    static boolean entered;
    static long start;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("sableseas.gallery")) return;
        Minecraft mc=Minecraft.getInstance();
        if (start==0) start=System.nanoTime();
        if (System.nanoTime()-start>180_000_000_000L) { mc.stop(); return; }
        mc.options.pauseOnLostFocus=false;
        if (!entered && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            entered=true;
            var settings=new LevelSettings("Gallery",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,
                    new GameRules(),WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Rig-"+System.currentTimeMillis(),settings,
                    new WorldOptions(771L,false,false),WorldPresets::createNormalWorldDimensions,mc.screen);
            return;
        }
        if (mc.player==null || mc.level==null || mc.getSingleplayerServer()==null) return;
        var server=mc.getSingleplayerServer();
        if (++frames==20) {
            mc.options.hideGui=true;
            server.execute(() -> {
                var l=server.overworld();
                l.setDayTime(3000);
                var p=server.getPlayerList().getPlayers().getFirst();
                origin=anchorage(l,p.blockPosition());
                if (!moving) trial=new SeaTrial(l,origin,false);
                else {
                    for(int x=-1;x<=1;x++) for(int z=-3;z<=1;z++)
                        l.setChunkForced((origin.getX()>>4)+x,(origin.getZ()>>4)+z,true);
                }
                p.setGameMode(GameType.SPECTATOR);
                p.getAbilities().flying=true;
                p.onUpdateAbilities();
                p.teleportTo(l,origin.getX()+15,origin.getY()+7,origin.getZ()-18,40,5);
            });
        }
        if(moving) {
            if(frames==105) server.execute(()->trial=new SeaTrial(server.overworld(),origin,true));
            if(Boolean.getBoolean("sableseas.movie") && elapsed>=50 && elapsed>=lastShot+2 && elapsed<515) {
                lastShot=elapsed;
                inspect(mc);
                capture(mc,"windDone"+lastShot);
            }
            if(elapsed>=next && next<=505) {
                if(!Boolean.getBoolean("sableseas.movie")) inspect(mc);
                capture(mc,"sea"+next);
                next+=40;
            }
            if(elapsed>=520) mc.stop();
            return;
        }
        if (frames==100) server.execute(()->server.getPlayerList().getPlayers().getFirst()
                .teleportTo(server.overworld(),origin.getX()+15,origin.getY()+7,origin.getZ()-18,40,5));
        if (frames==150) capture(mc,"fleet");
        if (frames==160) server.execute(()-> {
            var p=server.getPlayerList().getPlayers().getFirst();
            p.teleportTo(server.overworld(),origin.getX()+7,origin.getY()+4,origin.getZ()-12,43,-4);
        });
        if (frames==200) capture(mc,"reach");
        if (frames==210) server.execute(()->{
            var yard=(RigEntity)server.overworld().getBlockEntity(origin.offset(0,5,-6));
            yard.target=0;
            yard.sync();
        });
        if (frames==242) capture(mc,"reef");
        if (frames==285) capture(mc,"furled");
        if (frames==300) {
            var loft=new RigEntity(mc.player.blockPosition(),Rig.SAIL_LOFT.block.get().defaultBlockState());
            loft.cut=3;
            LoftScreen.open(loft);
        }
        if (frames==322 && mc.screen instanceof LoftScreen editor) {
            int x=editor.width/2-148,y=editor.height/2-100;
            editor.mouseClicked(x+215,y+100,0);
            editor.mouseClicked(x+32,y+31,0);
            editor.mouseClicked(x+128,y+31,0);
            editor.mouseClicked(x+16,y+158,0);
            editor.mouseClicked(x+132,y+158,0);
        }
        if (frames==335) capture(mc,"loft");
        if (frames==345 && mc.screen instanceof LoftScreen editor) editor.page(1);
        if (frames==352 && mc.screen instanceof LoftScreen editor) editor.mouseClicked(editor.width/2-72,editor.height/2-5,0);
        if (frames==360) capture(mc,"paint");
        if (frames==365 && mc.screen instanceof LoftScreen editor) editor.page(2);
        if (frames==395) capture(mc,"preview");
        if (frames==410) mc.stop();
    }

    @SuppressWarnings("unchecked")
    static void inspect(Minecraft mc) { inspect(mc,trial.deck,elapsed); }

    @SuppressWarnings("unchecked")
    static void inspect(Minecraft mc,BlockPos deck,int elapsed) {
        if (!(mc.level.getBlockEntity(deck.offset(0,5,-6)) instanceof RigEntity fore)) {
            System.out.println("FRAME "+elapsed+" not tracked");
            return;
        }
        var renderer=mc.getBlockEntityRenderDispatcher().getRenderer(fore);
        try {
            var a=RigRenderer.class.getDeclaredField("meshes");
            var b=RigRenderer.class.getDeclaredField("lines");
            var c=RigRenderer.class.getDeclaredField("motions");
            c.setAccessible(true);
            var motions=(java.util.Map<RigEntity,RigMotion>)c.get(renderer);
            a.setAccessible(true);
            b.setAccessible(true);
            var meshes=(java.util.Map<RigEntity,CanvasMesh>)a.get(renderer);
            var lines=(java.util.Map<RigEntity,LinePhysics.Span[]>)b.get(renderer);
            double sag=0,bulge=0,gap=0,min=Double.POSITIVE_INFINITY;
            var autoField=RigRenderer.class.getDeclaredField("clewlines");
            autoField.setAccessible(true);
            var tackles=(java.util.Map<RigEntity,LinePhysics.Span[]>)autoField.get(renderer);
            int live=0,returns=0;
            // Weak references may outlive disassembly until the next collection.
            for(var entry:meshes.entrySet()) {
                var yard=entry.getKey();
                if(yard.isRemoved() || !yard.hasSail || yard.getLevel()!=mc.level
                        || mc.level.getBlockEntity(yard.getBlockPos())!=yard
                        || !RunningRigging.sameShip(mc.level,deck, yard.getBlockPos())) continue;
                live++;
                var canvas=entry.getValue();
                var pair=tackles.get(yard);
                if(pair!=null) for(int j=0;j<2;j++) {
                    var cable=pair[j];
                    int k=canvas.corner(j==0?-1:1),n=cable.count;
                    if(n==0) continue;
                    double dx=canvas.p.x[k]-cable.p.x[n],dy=-canvas.p.y[k]-.07-cable.p.y[n],
                            dz=.41+canvas.p.z[k]-cable.p.z[n];
                    gap=Math.max(gap,Math.sqrt(dx*dx+dy*dy+dz*dz));
                    returns++;
                }
                int side=canvas.resolution()+1;
                for(int i=0;i<side*side;i++) min=Math.min(min,canvas.p.z[i]);
            }
            int sheets=0,active=0;
            for(var entry:lines.entrySet()) {
                var w=entry.getKey();
                if(w.isRemoved() || w.getLevel()!=mc.level || mc.level.getBlockEntity(w.getBlockPos())!=w
                        || !RunningRigging.sameShip(mc.level,deck,w.getBlockPos())) continue;
                var end=SheetTool.endpoint(w);
                if(end==null) continue;
                active++;
                if(!w.rigging.sheet || !meshes.containsKey(end)) continue;
                var line=entry.getValue()[w.rigging.guides.length];
                if(line==null) continue;
                var m=meshes.get(end);
                int k=m.corner(w.rigging.arm),n=line.count;
                var tip=RunningRigging.tip(w,m.p.x[k],-m.p.y[k]-.07,.41+m.p.z[k],
                        Math.toRadians(end.facing().toYRot()+motions.get(end).angle));
                gap=Math.max(gap,tip.distanceTo(new net.minecraft.world.phys.Vec3(line.p.x[n],line.p.y[n],line.p.z[n])));
                for(int i=1;i<n;i++) sag=Math.max(sag,line.p.y[0]+(line.p.y[n]-line.p.y[0])*i/n-line.p.y[i]);
                sheets++;
            }
            var mesh=meshes.get(fore);
            if(mesh!=null) bulge=mesh.z(mesh.resolution()/2,mesh.resolution()/2);
            System.out.printf(java.util.Locale.ROOT,"FRAME t=%d meshes=%d ropes=%d sheets=%d gap=%.6f sag=%.3f belly=%.3f min=%.6f angle=%d open=%d returns=%d cached=%d%n",
                    elapsed,live,active,sheets,gap,sag,bulge,min,fore.angle,fore.opening,returns,meshes.size());
        } catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
    }

    private static BlockPos anchorage(net.minecraft.server.level.ServerLevel l,BlockPos spawn) {
        var source=l.getChunkSource();
        var generator=source.getGenerator();
        if (moving) spawn=new BlockPos(1818,65,3);
        search: for(int i=1;i<120;i++) {
            int x=spawn.getX()+i*48,z=spawn.getZ();
            int depth=generator.getBaseHeight(x,z,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,
                    l,source.randomState());
            if (depth<46 && depth>0) {
                if(moving) for(int dx=-12;dx<=12;dx+=6) for(int dz=-48;dz<=12;dz+=6) {
                    if(generator.getBaseHeight(x+dx,z+dz,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,
                            l,source.randomState())>50) continue search;
                }
                System.out.println("Trial anchorage "+x+" "+z);
                return new BlockPos(x,65,z);
            }
        }
        if(moving) throw new IllegalStateException("No deep route");
        return new BlockPos(spawn.getX(),205,spawn.getZ());
    }

    static BlockPos origin;

    static void capture(Minecraft mc,String name) {
        Screenshot.grab(mc.gameDirectory,name+".png",mc.getMainRenderTarget(),c -> {});
    }

}
