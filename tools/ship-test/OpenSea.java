package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.hull.*;
import com.toin.piratesableseas.ocean.*;
import com.toin.piratesableseas.registry.*;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import java.util.function.Function;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;
import org.joml.Vector3d;

/** Mar aberto com ondas e correnteza de verdade, no servidor de testes e mais rápido que o relógio. */
@GameTestHolder("sableseas_sea")
@PrefixGameTestTemplate(false)
public final class OpenSea {
    static final int W=608,D=320,SEA=63;
    private static boolean ready;

    private static void say(String f,Object... a) { System.out.println("MAR "+(a.length==0?f:String.format(Locale.ROOT,f,a))); }
    private static boolean flag(String name) { return List.of(System.getProperty("sableseas.shipTests","").split(",")).contains(name); }
    private static boolean skip(GameTestHelper test,String name) {
        var chosen=System.getProperty("sableseas.shipTests","");
        if(chosen.isEmpty() && Boolean.getBoolean("sableseas.seaSuite") || List.of(chosen.split(",")).contains(name)) return false;
        test.succeed();
        return true;
    }
    /** Shallows, coast, open sea, a trench deeper than any rope and a long slope. */
    static int floor(int x) { return x<96?53:x<192?42:x<320?26:x<416?8:x<512?53-(x-416)*43/96:10; }
    static BlockState ground(int z) {
        return List.of(Blocks.SAND,Blocks.GRAVEL,Blocks.CLAY,Blocks.DIRT,Blocks.STONE).get(Math.clamp(z/64,0,4)).defaultBlockState();
    }
    static void sea(ServerLevel l) {
        for(int x=-2;x<=(W>>4)+1;x++) for(int z=-2;z<=(D>>4)+1;z++) l.setChunkForced(x,z,true);
        l.setDayTime(3000);
        l.setWeatherParameters(1_000_000,0,false,false);
        OceanCurrents.resetToDefaults();
        if(ready) return;
        ready=true;
        long start=System.nanoTime();
        for(int cx=0;cx<W>>4;cx++) for(int cz=0;cz<D>>4;cz++) {
            var chunk=(LevelChunk)l.getChunk(cx,cz);
            for(int i=0;i<256;i++) {
                int x=(cx<<4)+(i&15),z=(cz<<4)+(i>>4),f=floor(x);
                boolean edge=x==0 || z==0 || x==W-1 || z==D-1;
                // Ladders hold the water back without counting as land, so the sea stays open.
                for(int y=f-3;y<SEA;y++) put(chunk,x,y,z,y<f?Blocks.STONE.defaultBlockState():y==f?ground(z):
                        !edge?Blocks.WATER.defaultBlockState():y==SEA-1?Blocks.LADDER.defaultBlockState():Blocks.STONE.defaultBlockState());
            }
            Heightmap.primeHeightmaps(chunk,EnumSet.of(Heightmap.Types.WORLD_SURFACE,Heightmap.Types.OCEAN_FLOOR,Heightmap.Types.MOTION_BLOCKING,Heightmap.Types.MOTION_BLOCKING_NO_LEAVES));
            chunk.setUnsaved(true);
        }
        OceanEnvironment.clearCache();
        say("pronto em %d ms",(System.nanoTime()-start)/1_000_000);
    }
    private static void put(LevelChunk chunk,int x,int y,int z,BlockState state) {
        chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x&15,y&15,z&15,state,false);
    }
    static double height(ServerLevel l,double x,double z) { return GerstnerOcean.getVisualSurfaceHeight(l,x,z,l.getGameTime(),0); }

    // ------------------------------------------------------------ hulls
    static final class Craft {
        final String name; final ServerSubLevel ship; final int blocks;
        double x,z,low=1e9,high=-1e9,tilt,flood,along,flowSum; int samples;
        Craft(String n,ServerSubLevel s,int b) { name=n; ship=s; blocks=b; }
        Vector3d at() { return new Vector3d(ship.logicalPose().position()); }
        double up() { return ship.logicalPose().transformNormal(new Vector3d(0,1,0)).y; }
        double water(ServerLevel l) { return ShipFloodManager.load(l,ship.getUniqueId().toString())[0]; }
        /** Keel over the local surface. */
        double keel(ServerLevel l) { var p=at(); return ship.boundingBox().minY()-height(l,p.x,p.z); }
        /** Centre over the local surface, blind to roll and pitch. */
        double ride(ServerLevel l) { var p=at(); return p.y-height(l,p.x,p.z); }
        void watch(ServerLevel l) {
            var p=at();
            low=Math.min(low,p.y); high=Math.max(high,p.y);
            tilt=Math.max(tilt,Math.toDegrees(Math.acos(Math.clamp(up(),-1,1))));
            flood=Math.max(flood,water(l));
        }
    }
    static Craft launch(ServerLevel l,String name,BlockPos o,Map<BlockPos,BlockState> blocks) {
        int[] a={99,99,99,-99,-99,-99};
        for(var e:blocks.entrySet()) {
            var p=e.getKey();
            l.setBlock(o.offset(p),e.getValue(),2|16);
            a[0]=Math.min(a[0],p.getX()); a[1]=Math.min(a[1],p.getY()); a[2]=Math.min(a[2],p.getZ());
            a[3]=Math.max(a[3],p.getX()); a[4]=Math.max(a[4],p.getY()); a[5]=Math.max(a[5],p.getZ());
        }
        var list=blocks.keySet().stream().map(o::offset).toList();
        var ship=(ServerSubLevel)SubLevelAssemblyHelper.assembleBlocks(l,list.getFirst(),list,
                new BoundingBox3i(o.offset(a[0],a[1],a[2]),o.offset(a[3],a[4],a[5])));
        return new Craft(name,ship,list.size());
    }
    static Map<BlockPos,BlockState> box(int x,int h,int z,Function<BlockPos,BlockState> shell) {
        var map=new LinkedHashMap<BlockPos,BlockState>();
        for(int y=0;y<h;y++) for(int k=0;k<z;k++) for(int i=0;i<x;i++) {
            if(y>0 && i>0 && i<x-1 && k>0 && k<z-1) continue;
            var p=new BlockPos(i-x/2,y,k-z/2);
            map.put(p,shell.apply(p));
        }
        return map;
    }
    static Map<BlockPos,BlockState> box(int x,int h,int z,Block b) { return box(x,h,z,p->b.defaultBlockState()); }
    /** Every kind of hull somebody may try. */
    static Map<BlockPos,BlockState> hull(String kind) {
        var slab=Blocks.SPRUCE_SLAB.defaultBlockState();
        var top=slab.setValue(SlabBlock.TYPE,SlabType.TOP);
        return switch(kind) {
            case "jangada" -> { var m=new LinkedHashMap<BlockPos,BlockState>(); for(int x=0;x<3;x++) for(int z=0;z<5;z++) m.put(new BlockPos(x,0,z),Blocks.OAK_LOG.defaultBlockState()); yield m; }
            case "tabua" -> { var m=new LinkedHashMap<BlockPos,BlockState>(); for(int x=0;x<9;x++) for(int z=0;z<9;z++) m.put(new BlockPos(x,0,z),Blocks.OAK_PLANKS.defaultBlockState()); yield m; }
            case "bote" -> box(5,3,9,Blocks.OAK_PLANKS);
            case "aberto" -> box(7,4,17,Blocks.SPRUCE_PLANKS);
            case "lajes" -> box(7,5,13,p->p.getY()%2==0?slab:top);
            case "escadas" -> box(9,4,15,p->p.getY()==0 || Math.abs(p.getX())<4?Blocks.OAK_PLANKS.defaultBlockState():
                    Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,p.getX()<0?Direction.EAST:Direction.WEST).setValue(StairBlock.HALF,Half.TOP));
            case "catamara" -> { var m=new LinkedHashMap<BlockPos,BlockState>(); for(int s:new int[]{-4,4}) for(int z=-7;z<=7;z++) for(int y=0;y<2;y++) for(int x=0;x<2;x++) m.put(new BlockPos(s+x,y,z),Blocks.OAK_PLANKS.defaultBlockState());
                for(int z=-5;z<=5;z++) for(int x=-4;x<=5;x++) m.put(new BlockPos(x,2,z),slab); yield m; }
            case "vidro" -> box(7,5,13,p->p.getY()==1?Blocks.GLASS.defaultBlockState():Blocks.OAK_PLANKS.defaultBlockState());
            case "forro" -> box(9,5,17,p->{ var f=Math.abs(p.getX())==4?p.getX()<0?Direction.WEST:Direction.EAST:Math.abs(p.getZ())==8?p.getZ()<0?Direction.NORTH:Direction.SOUTH:null;
                return p.getY()==0 || f==null || Math.abs(p.getX())==4 && Math.abs(p.getZ())==8?Blocks.OAK_PLANKS.defaultBlockState():
                        NavalParts.PLANK.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,f); });
            case "pesado" -> box(15,8,41,Blocks.BLACKSTONE);
            case "gigante" -> box(43,12,43,Blocks.OAK_PLANKS);
            default -> throw new IllegalArgumentException(kind);
        };
    }
    /** Out through Sable's own door. A body only marked as removed breaks the next chunk unload. */
    static void drop(ServerSubLevel ship) {
        if(ship!=null && !ship.isRemoved()) SubLevelContainer.getContainer(ship.getLevel()).removeSubLevel(ship,dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
    }
    private static void retire(List<Craft> fleet) { for(var c:fleet) drop(c.ship); fleet.clear(); }

    // ------------------------------------------------------------ trials
    /** The water carries every hull at the same pace, whatever it weighs. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar1",timeoutTicks=1800)
    public static void corrente(GameTestHelper test) {
        if(skip(test,"corrente")) return;
        var l=test.getLevel();
        sea(l);
        var fleet=new ArrayList<Craft>();
        test.runAfterDelay(40,()->{
            double lo=1e9,hi=-1e9;
            for(int t=0;t<400;t+=7) { double h=GerstnerOcean.getVisualSurfaceHeight(l,250,160,l.getGameTime()+t,0); lo=Math.min(lo,h); hi=Math.max(hi,h); }
            say("onda no meio do mar: de %.2f a %.2f, fator %.2f",lo,hi,GerstnerOcean.getWaveFactor(l,250,160));
            test.assertTrue(hi-lo>.4,"o mar de teste esta parado");
            for(int i=0;i<SHAPES.size();i++) fleet.add(launch(l,SHAPES.get(i),new BlockPos(150+(i%5)*52,63,110+(i/5)*90),hull(SHAPES.get(i))));
        });
        for(int t=300;t<=1300;t+=5) test.runAfterDelay(t,()->{
            for(var c:fleet) {
                if(c.ship.isRemoved()) continue;
                var p=c.at();
                var flow=OceanCurrents.sampleWithShore(GerstnerOcean.getConfig().seed(),p.x,p.z,l.getGameTime(),GerstnerOcean.getWaveFactor(l,p.x,p.z));
                double f=flow.speed()*20;
                var v=c.ship.latestLinearVelocity;
                if(f>.05) { c.along+=(v.x()*flow.vx()+v.z()*flow.vz())*20/f; c.flowSum+=f; c.samples++; }
                c.watch(l);
            }
        });
        test.runAfterDelay(1310,()->{
            double least=9,most=0;
            for(var c:fleet) {
                double share=c.along/c.flowSum;
                least=Math.min(least,share); most=Math.max(most,share);
                say("corrente %s: %d blocos, massa %.1f, agua %.2f, casco %.2f, razao %.2f, inclina ate %.1f, agua no porao %.2f",c.name,c.blocks,
                        c.ship.getMassTracker().getMass(),c.flowSum/c.samples,c.along/c.samples,share,c.tilt,c.flood);
            }
            say("corrente: razao de %.2f a %.2f",least,most);
            retire(fleet);
            test.assertTrue(least>.8 && most<1.2,"a correnteza depende do peso: "+least+" a "+most);
            test.succeed();
        });
    }

    /** Who floats the ship when another mod wants to do it too. Skipped unless Create Deep Seas is there. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar12",timeoutTicks=1500)
    public static void outros(GameTestHelper test) {
        if(skip(test,"outros")) return;
        if(!net.neoforged.fml.ModList.get().isLoaded("create_submarine")) { say("outros: sem o Deep Seas"); test.succeed(); return; }
        var l=test.getLevel();
        sea(l);
        OceanCurrents.setEnabled(false);
        var c=new Craft[1];
        double[][] y={{1e9,-1e9},{1e9,-1e9}};
        test.runAfterDelay(40,()->c[0]=launch(l,"aberto",new BlockPos(250,63,160),hull("aberto")));
        for(int t=200;t<=1200;t++) { int now=t; test.runAfterDelay(t,()->{
            if(now==700) com.toin.piratesableseas.SableSeasConfig.displacement.set(false);
            int k=now<700?0:1;
            if(k==1 && now<900) return;
            double at=c[0].at().y;
            y[k][0]=Math.min(y[k][0],at); y[k][1]=Math.max(y[k][1],at);
        }); }
        test.runAfterDelay(1210,()->{
            com.toin.piratesableseas.SableSeasConfig.displacement.set(true);
            say("outros: com a nossa fisica sobe e desce de %.2f a %.2f (%.2f); com ela desligada, so o Deep Seas: de %.2f a %.2f (%.2f)",y[0][0],y[0][1],y[0][1]-y[0][0],y[1][0],y[1][1],y[1][1]-y[1][0]);
            drop(c[0].ship);
            OceanCurrents.setEnabled(true);
            test.assertTrue(y[0][1]-y[0][0]>.5,"o navio nao segue as nossas ondas");
            test.succeed();
        });
    }

    /** Five minutes of waves without current. Open boats may ship water, sound hulls may not sink. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar2",timeoutTicks=7000)
    public static void cascos(GameTestHelper test) {
        if(skip(test,"cascos")) return;
        afloat(test,"cascos",false,6200,SHAPES);
    }
    /** Half an hour adrift. The water in an open boat must settle, not climb until she goes under. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar13",timeoutTicks=37000)
    public static void longo(GameTestHelper test) {
        if(skip(test,"longo")) return;
        afloat(test,"longo",false,36000,List.of("jangada","bote","aberto","lajes","catamara"));
    }
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar3",timeoutTicks=7000)
    public static void temporal(GameTestHelper test) {
        if(skip(test,"temporal")) return;
        afloat(test,"temporal",true,6200,SHAPES);
    }
    private static final List<String> SHAPES=List.of("jangada","tabua","bote","aberto","lajes","escadas","catamara","vidro","forro","pesado");
    private static void afloat(GameTestHelper test,String name,boolean storm,int end,List<String> kinds) {
        var l=test.getLevel();
        sea(l);
        OceanCurrents.setEnabled(false);
        if(storm) l.setWeatherParameters(0,1_000_000,true,true);
        var fleet=new ArrayList<Craft>();
        test.runAfterDelay(storm?200:40,()->{
            for(int i=0;i<kinds.size();i++) fleet.add(launch(l,kinds.get(i),new BlockPos(150+(i%5)*52,63,110+(i/5)*90),hull(kinds.get(i))));
        });
        for(int t=300;t<=end;t+=5) { int now=t; test.runAfterDelay(t,()->{
            for(var c:fleet) if(!c.ship.isRemoved()) c.watch(l);
            if(now%(end/5/100*100)==0) for(var c:fleet) say("%s %d s %s: quilha %.2f, prumo %.3f, agua %.2f de %d",name,now/20,c.name,c.keel(l),c.up(),c.water(l),cells(l,c));
        }); }
        test.runAfterDelay(end+10,()->{
            var bad=new ArrayList<String>();
            for(var c:fleet) {
                boolean sunk=c.ship.isRemoved() || c.ship.boundingBox().maxY()<SEA-1;
                say("%s fim %s: y %.2f a %.2f, inclina ate %.1f, agua maxima %.2f, agora %.2f%s %s",name,c.name,c.low,c.high,c.tilt,c.flood,c.water(l),sunk?" AFUNDOU":"",
                        sunk?"":NavalPhysics.report(l,c.ship,false).replace('\n',' '));
                if(sunk || c.up()<.8) bad.add(c.name);
            }
            retire(fleet);
            OceanCurrents.setEnabled(true);
            l.setWeatherParameters(1_000_000,0,false,false);
            if(storm) test.succeed();
            else test.assertTrue(bad.isEmpty(),"nao ficaram bem no mar: "+bad);
            test.succeed();
        });
    }
    private static int cells(ServerLevel l,Craft c) { var s=ShipFloodManager.status(l,c.ship.getUniqueId().toString()); return s==null?0:s.interiorCells(); }

    // ------------------------------------------------------------ anchors
    private static final class Mooring {
        Craft hull; AnchorBlockEntity capstan; String place; double deepest=1e9,mean,far; int n; String story="",last=""; boolean lost,floating,edge,under; Vector3d was; int rest; double side; final ArrayDeque<String> trail=new ArrayDeque<>();
    }
    static Map<BlockPos,BlockState> moored() {
        var m=box(7,5,15,Blocks.OAK_PLANKS);
        for(int i=1;i<=3;i++) m.put(new BlockPos(0,4,-7-i),Blocks.OAK_PLANKS.defaultBlockState());
        m.put(new BlockPos(0,5,-7),Blocks.OAK_PLANKS.defaultBlockState());
        m.put(new BlockPos(0,4,-11),ModBlocks.ANCHOR.get().defaultBlockState());
        return m;
    }
    static AnchorBlockEntity capstan(ServerLevel l,Craft c) {
        for(var holder:c.ship.getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values()) if(be instanceof AnchorBlockEntity a) return a;
        return null;
    }
    static String connect(ServerLevel l,AnchorBlockEntity a,Block head) {
        try {
            var player=new FakePlayer(l,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"Marujo"));
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            player.getInventory().add(new ItemStack(ModItems.STEEL_ROPE.get()));
            var m=Class.forName("com.toin.piratesableseas.anchor.AnchorAutoConnection").getDeclaredMethod("connect",
                    ServerLevel.class,AnchorBlockEntity.class,net.minecraft.world.entity.player.Player.class,ItemStack.class);
            m.setAccessible(true);
            return (String)m.invoke(null,l,a,player,new ItemStack(head));
        } catch(ReflectiveOperationException e) { return e.toString(); }
    }
    /** Every depth and every kind of bottom, from a ship at rest and from one under way. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar4",timeoutTicks=2600)
    public static void ancora(GameTestHelper test) {
        if(skip(test,"ancora")) return;
        var l=test.getLevel();
        sea(l);
        var all=new ArrayList<Mooring>();
        var free=new ArrayList<Craft>();
        double[] loose={1e9,0,0};
        int[] xs={48,144,256,368,440,470};
        test.runAfterDelay(40,()->{
            for(int x:xs) for(int k=0;k<5;k++) {
                var m=new Mooring();
                int z=32+64*k;
                m.place=ground(z).getBlock().getName().getString()+" a "+(SEA-1-floor(x))+(x>=416?" em ladeira":"");
                m.hull=launch(l,"ancorado",new BlockPos(x,63,z),moored());
                m.capstan=capstan(l,m.hull);
                all.add(m);
            }
            // The same hull with the anchor still on the bow, as a measure of what the waves alone do.
            for(int k=0;k<3;k++) free.add(launch(l,"solto",new BlockPos(210+80*k,63,64+64*k),moored()));
        });
        // Half of them are caught in the middle of a roll, half are making way.
        test.runAfterDelay(120,()->{ for(var m:all) { m.last=connect(l,m.capstan,ModBlocks.ANCHOR_HEAD_SMALL.get()); if(!m.capstan.hasRope()) say("ancora %s nao conectou: %s",m.place,m.last); } });
        test.runAfterDelay(150,()->{
            for(int i=0;i<all.size();i++) {
                var m=all.get(i);
                if(i==0 && m.capstan.hasRope()) say("ancora raio do cabo %.3f",m.capstan.getBehavior().getOwnedStrand().getCollisionRadius());
                if(i%2==1) RigidBodyHandle.of(m.hull.ship).addLinearAndAngularVelocity(new Vector3d(0,0,-4),new Vector3d());
                m.capstan.trial=flag("semtrava")?4:flag("semponta")?3:0;
                if(m.capstan.hasRope() && !flag("quieta")) m.capstan.toggle();
            }
        });
        if(flag("cedo")) test.runAfterDelay(175,()->{ for(var m:all) { var h=body(l,m); if(h!=null) drop(h); drop(m.hull.ship); } retire(free); all.clear(); });
        for(int t=151;t<=2200;t+=1) { int now=t; test.runAfterDelay(t,()->{
            for(var m:all) {
                var s=m.capstan.getAnchorState().name();
                if(!m.story.endsWith(s)) m.story+=(m.story.isEmpty()?"":" > ")+now+" "+s;
                if(!m.capstan.hasRope() && !m.lost) { m.lost=true; m.story+=" > "+now+" SEM CABO"; }
                var deep=m.under?null:head(l,m);
                if(deep!=null && solid(l,deep)==-1) { m.under=true; say("ancora %s atravessou o chao em %d, %s, cabeca %.1f %.1f %.1f",m.place,now,s,deep.x,deep.y,deep.z); }
                if(now<200) continue;
                var at=m.hull.at();
                m.edge|=at.x<14 || at.z<14 || at.x>W-14 || at.z>D-14;
                m.hull.watch(l);
                double ride=m.hull.ride(l);
                m.deepest=Math.min(m.deepest,ride); m.mean+=ride; m.n++;
                if(m.hull.tilt>35 && !m.last.equals("contei")) { m.last="contei"; var h=head(l,m); say("ancora %s inclinou %.0f em %d: navio %.1f %.1f %.1f, cabeca %s, cabo %.1f, %s",m.place,m.hull.tilt,now,at.x,at.y,at.z,h==null?"-":h.toString(new java.text.DecimalFormat("0.0")),m.capstan.getRopeLength(),s); }
                var out=Sable.HELPER.projectOutOfSubLevel(l,Vec3.atCenterOf(m.capstan.getBlockPos()));
                var head=head(l,m);
                if(head!=null) {
                    m.far=Math.max(m.far,Math.hypot(out.x-head.x,out.z-head.z));
                    if(now==2200) {
                        int f=floor((int)Math.clamp(head.x,0,W-1));
                        say("ancora %s: %s; cabo %.1f, cabeca %.1f acima do fundo, longe ate %.1f, flutua %.2f em media e %.2f no pior, inclina ate %.1f, vel %.2f, navio %.0f %.0f, cabeca %.1f %.1f%s",m.place,m.story,m.capstan.getRopeLength(),
                                head.y-(f+1),m.far,m.mean/m.n,m.deepest,m.hull.tilt,Math.hypot(m.hull.ship.latestLinearVelocity.x(),m.hull.ship.latestLinearVelocity.z()),at.x,at.z,head.x,head.z,m.edge?" NA BORDA":"");
                        m.floating=(s.equals("GROUNDED") || s.equals("DRAGGING")) && solid(l,head)>1.6;
                        if(solid(l,head)<-.3) { m.floating=true; say("ancora %s dentro do chao",m.place); }
                    }
                } else if(now==2200) say("ancora %s: %s; SEM CABECA",m.place,m.story);
            }
            if(now>=200) for(var c:free) { c.watch(l); double ride=c.ride(l); loose[0]=Math.min(loose[0],ride); loose[1]+=ride; loose[2]++; }
        }); }
        test.runAfterDelay(2210,()->{
            var bad=new ArrayList<String>();
            if(flag("cedo")) { test.succeed(); return; }
            double mean=loose[1]/loose[2];
            say("ancora soltos: flutuam %.2f em media e %.2f no pior, inclinam ate %.1f %.1f %.1f",mean,loose[0],free.get(0).tilt,free.get(1).tilt,free.get(2).tilt);
            retire(free);
            for(var m:all) {
                if(m.lost) bad.add(m.place+" perdeu o cabo");
                if(flag("corta")) m.capstan.getBehavior().destroyRope(null,null,false);
                if(m.edge) { if(flag("tudo")) { var h=body(l,m); if(h!=null) drop(h); } drop(m.hull.ship); continue; }
                if(m.mean/m.n<mean-.6 || m.deepest<loose[0]-1.5) bad.add(m.place+" puxou o navio pra baixo ("+m.mean/m.n+", "+m.deepest+")");
                if(m.hull.tilt>45) bad.add(m.place+" quase virou ("+m.hull.tilt+")");
                if(m.floating) bad.add(m.place+" ficou presa no meio da agua");
                if(m.under) bad.add(m.place+" atravessou o chao");
                var end=m.capstan.hasRope()?m.capstan.getBehavior().getOwnedStrand().getAttachment(dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachmentPoint.END):null;
                if(flag("antes")) drop(m.hull.ship);
                if(end!=null && Sable.HELPER.getContaining(l,end.blockAttachment()) instanceof ServerSubLevel h) drop(h);
                drop(m.hull.ship);
            }
            bad.forEach(b->say("ancora RUIM %s",b));
            test.assertTrue(bad.isEmpty(),"ancoras: "+bad);
            test.succeed();
        });
    }
    /** Eye of the head over the ground below it. Negative when it is inside a block. */
    private static double solid(ServerLevel l,Vector3d head) {
        var p=BlockPos.containing(head.x,head.y,head.z).mutable();
        if(l.getBlockState(p).isCollisionShapeFullBlock(l,p)) return -1;
        while(p.getY()>0 && l.getBlockState(p).getCollisionShape(l,p).isEmpty()) p.move(Direction.DOWN);
        return head.y-p.getY()-1;
    }
    private static String card(ServerSubLevel s) {
        var b=s.getPlot().getBoundingBox(); var c=s.getMassTracker().getCenterOfMass();
        return String.format(Locale.ROOT,"%d;m%.1f;%dx%dx%d;%d,%d,%d;c%.1f,%.1f,%.1f",s.getRuntimeId(),s.getMassTracker().getMass(),b.maxX()-b.minX()+1,b.maxY()-b.minY()+1,b.maxZ()-b.minZ()+1,b.minX(),b.minY(),b.minZ(),c.x()-b.minX(),c.y()-b.minY(),c.z()-b.minZ());
    }
    private static ServerSubLevel body(ServerLevel l,Mooring m) {
        var strand=m.capstan.hasRope()?m.capstan.getBehavior().getOwnedStrand():null;
        var end=strand==null?null:strand.getAttachment(dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachmentPoint.END);
        return end!=null && Sable.HELPER.getContaining(l,end.blockAttachment()) instanceof ServerSubLevel h?h:null;
    }
    private static Vector3d head(ServerLevel l,Mooring m) {
        var strand=m.capstan.hasRope()?m.capstan.getBehavior().getOwnedStrand():null;
        var end=strand==null?null:strand.getAttachment(dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachmentPoint.END);
        var body=end==null?null:Sable.HELPER.getContaining(l,end.blockAttachment());
        if(body==null) return null;
        var c=end.blockAttachment().getCenter();
        return body.logicalPose().transformPosition(new Vector3d(c.x,c.y,c.z));
    }

    // ------------------------------------------------------------ harbours
    /** What stands over the water lowers the waves under it, and stops doing so when it is taken away. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar5",timeoutTicks=9000)
    public static void porto(GameTestHelper test) {
        if(skip(test,"porto")) return;
        var l=test.getLevel();
        sea(l);
        record Roof(String name,BlockPos at,int half,int up,Block block) {}
        var roofs=List.of(new Roof("cais rente",new BlockPos(224,63,60),3,1,Blocks.SPRUCE_PLANKS),new Roof("cais de laje",new BlockPos(272,63,60),3,1,Blocks.SPRUCE_SLAB),
                new Roof("cais a 3",new BlockPos(224,63,160),3,3,Blocks.OAK_PLANKS),new Roof("galpao a 7",new BlockPos(272,63,160),6,7,Blocks.OAK_PLANKS),
                new Roof("ponte a 14",new BlockPos(224,63,260),3,14,Blocks.STONE_BRICKS));
        test.runAfterDelay(20,()->{
            for(var r:roofs) for(int x=-r.half;x<=r.half;x++) for(int z=-9;z<=9;z++) l.setBlock(r.at.offset(x,r.up,z),r.block.defaultBlockState(),2);
        });
        // The factor cache runs on the real clock, 15 to 20 seconds.
        long[] born={System.nanoTime()};
        boolean[] done={false,false};
        test.onEachTick(()->{
            double age=(System.nanoTime()-born[0])/1e9;
            if(age>=20 && !done[0]) {
                done[0]=true;
                var bad=new ArrayList<String>();
                for(var r:roofs) {
                    double top=-1e9,open=-1e9;
                    for(int t=0;t<1200;t+=3) for(int z=-8;z<=8;z+=4) {
                        top=Math.max(top,GerstnerOcean.getVisualSurfaceHeight(l,r.at.getX()+.5,r.at.getZ()+z+.5,l.getGameTime()+t,0));
                        open=Math.max(open,GerstnerOcean.getVisualSurfaceHeight(l,r.at.getX()-22,r.at.getZ()+z+.5,l.getGameTime()+t,0));
                    }
                    double bottom=r.at.getY()+r.up+l.getBlockState(r.at.above(r.up)).getCollisionShape(l,r.at.above(r.up)).min(Direction.Axis.Y);
                    say("porto %s: onda embaixo ate %.2f, teto em %.2f, mar aberto ate %.2f",r.name,top,bottom,open);
                    if(top>bottom) bad.add(r.name);
                }
                test.assertTrue(bad.isEmpty(),"a onda atravessa: "+bad);
                for(var r:roofs) for(int x=-r.half;x<=r.half;x++) for(int z=-9;z<=9;z++) l.removeBlock(r.at.offset(x,r.up,z),false);
                born[0]=System.nanoTime();
            } else if(age>=20 && done[0] && !done[1]) {
                done[1]=true;
                double f=GerstnerOcean.getWaveFactor(l,224.5,60.5);
                say("porto desmontado: fator de onda %.2f",f);
                test.assertTrue(f>.95,"a onda nao voltou depois de tirar o cais: "+f);
                test.succeed();
            } else if(age<20) try { Thread.sleep(8); } catch(InterruptedException e) { throw new IllegalStateException(e); }
        });
    }

    // ------------------------------------------------------------ cost
    /** The whole sea tick with a fleet, not one hull by itself. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar6",timeoutTicks=1200)
    public static void custo(GameTestHelper test) {
        if(skip(test,"custo")) return;
        var l=test.getLevel();
        sea(l);
        var fleet=new ArrayList<Craft>();
        test.runAfterDelay(40,()->{
            int i=0;
            for(var kind:List.of("gigante","pesado","aberto","forro","lajes","jangada")) { fleet.add(launch(l,kind,new BlockPos(140+(i%3)*90,63,90+(i/3)*130),hull(kind))); i++; }
            for(int k=0;k<2;k++) {
                var s=ShipLauncher.launch(l,ResourceLocation.parse("sableseas:corsair"),new Vec3(180+k*90,SEA,155),-90,CrewedShipEvent.Spawning.Reason.API).orElseThrow();
                s.disband();
                fleet.add(new Craft("corsario",s.ship,1307));
            }
        });
        var total=new ArrayList<Double>();
        var parts=new TreeMap<String,List<Double>>();
        for(int t=400;t<1000;t++) test.runAfterDelay(t,()->{
            long begin=System.nanoTime();
            for(var c:fleet) {
                long n=System.nanoTime();
                ShipFloodManager.tick(l,c.ship,l.getGameTime());
                NavalPhysics.tick(l,c.ship);
                parts.computeIfAbsent(c.name,k->new ArrayList<>()).add((System.nanoTime()-n)/1e6);
            }
            total.add((System.nanoTime()-begin)/1e6);
        });
        test.runAfterDelay(1010,()->{
            parts.forEach((k,v)->say("custo %s: mediana %.3f p95 %.3f pico %.3f ms",k,at(v,.5),at(v,.95),at(v,1)));
            say("custo da frota de %d navios: mediana %.3f p95 %.3f pico %.3f ms por tick",fleet.size(),at(total,.5),at(total,.95),at(total,1));
            retire(fleet);
            test.assertTrue(at(total,.95)<2,"passou de 2 ms: "+at(total,.95));
            test.succeed();
        });
    }
    private static double at(List<Double> v,double share) { var s=v.stream().sorted().toList(); return s.get(Math.min(s.size()-1,(int)(share*s.size()))); }

    /** Eighty-four hulls let go a second after they are fitted, while they still settle. None may stand on her nose. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar14",timeoutTicks=5500)
    public static void largada(GameTestHelper test) {
        if(skip(test,"largada")) return;
        var l=test.getLevel();
        sea(l);
        OceanCurrents.setEnabled(false);
        var all=new ArrayList<Mooring>();
        int phase=0; for(int k=1;k<9;k++) if(flag("fase"+k)) phase=k*430;
        int from=phase;
        test.runAfterDelay(from+20,()->{
            for(int i=0;i<84;i++) { var m=new Mooring(); int x=40+34*(i%12),z=32+44*(i/12); m.place=x+","+z; m.mean=1; m.hull=launch(l,"ancorado",new BlockPos(x,63,z),moored()); all.add(m); }
        });
        test.runAfterDelay(from+80,()->{ for(var m:all) { m.capstan=capstan(l,m.hull); if(flag("fino")) com.toin.piratesableseas.anchor.AnchorRope.thin=.01; if(!flag("sem")) m.last=connect(l,m.capstan,ModBlocks.ANCHOR_HEAD_SMALL.get()); } });
        test.runAfterDelay(from+100,()->{ for(int i=0;i<all.size();i++) { var m=all.get(i); m.capstan.trial=(i/12+i%12)%4; if(!flag("presa") && !flag("sem")) m.capstan.toggle(); } });
        for(int t=101;t<=900;t++) { int now=t; test.runAfterDelay(from+t,()->{ for(var m:all) {
            double up=m.hull.up(); m.mean=Math.min(m.mean,up);
            if(up<.85 && now>=m.n) { if(m.n==0) say("largada %s [%s] tombando: %s",m.place,m.last,String.join(" | ",m.trail)); m.n=now+20; say("largada %s em %d",tale(l,m),now); }
            var h=head(l,m);
            if(h==null || m.under) continue;
            var strand=m.capstan.getBehavior().getOwnedStrand();
            var out=Sable.HELPER.projectOutOfSubLevel(l,m.capstan.getAttachmentPoint(m.capstan.getBlockPos(),m.capstan.getBlockState()));
            var first=strand.getPoints().getFirst(); var last=strand.getPoints().getLast();
            var line=String.format(Locale.ROOT,"%d %s cabo %.1f cabeca %.2f %.2f %.2f prumo %.2f saida %.2f %.2f %.2f ponta %.2f %.2f %.2f inicio %.2f %.2f %.2f nos %d ext %.2f%s",now,m.capstan.getAnchorState(),m.capstan.getRopeLength(),h.x,h.y,h.z,up,
                    out.x,out.y,out.z,last.x,last.y,last.z,first.x,first.y,first.z,strand.getPoints().size(),strand.getExtension(),strand.isActive()?"":" PARADO")+String.format(Locale.ROOT," meio %s sobe %.1f cabeca sobe %.1f",strand.getPoints().stream().skip(1).limit(Math.max(0,strand.getPoints().size()-2)).map(q->String.format(Locale.ROOT,"(%.2f %.2f %.2f)",q.x,q.y,q.z)).toList(),m.hull.ship.latestLinearVelocity.y(),body(l,m).latestLinearVelocity.y());
            if(m.rest==0 && !m.capstan.getAnchorState().name().equals("LOWERING")) m.rest=now;
            m.trail.addLast(line); if(m.trail.size()>24) m.trail.removeFirst();
            if(m.was!=null) m.side=Math.max(m.side,Math.hypot(m.was.x-h.x,m.was.z-h.z)*20);
            boolean flung=m.was!=null && Math.hypot(m.was.x-h.x,m.was.z-h.z)>.8;
            m.was=h;
            if(flung || solid(l,h)==-1) { m.under=true; say("largada %s %s, navio %.1f %.1f %.1f: %s",m.place,flung?"cabeca arremessada":"atravessou o chao",m.hull.at().x,m.hull.at().y,m.hull.at().z,String.join(" | ",m.trail)); }
        } }); }
        if(flag("peso")) {
            var heads=new HashMap<Mooring,ServerSubLevel>(); var sick=new ArrayList<Mooring>(); var well=new ArrayList<Mooring>();
            test.runAfterDelay(from+200,()->{ for(var m:all) { (m.mean<.85?sick:well).add(m); var h=body(l,m); if(h!=null) heads.put(m,h); }
                for(var g:List.of(sick,well)) for(int i=0;i<Math.min(3,g.size());i++) { var m=g.get(i); say("peso %s %s; navio %s",g==sick?"doente":"sadio",tale(l,m),com.toin.piratesableseas.hull.NavalPhysics.report(l,m.hull.ship,false).replace('\n',' ')); }
                for(var m:all) m.capstan.getBehavior().destroyRope(null,null,false); });
            for(int t=190;t<=260;t+=t>198 && t<212?1:4) { int now=t; test.runAfterDelay(from+t,()->{ for(var g:List.of(sick,well)) {
                if(g.isEmpty()) continue;
                say("peso em %d %s %d: navio prumo %.3f y %.2f vy %.2f; cabeca y %.2f vy %.2f vh %.2f",now,g==sick?"doentes":"sadios",g.size(),g.stream().mapToDouble(m->m.hull.up()).average().orElse(0),g.stream().mapToDouble(m->m.hull.at().y).average().orElse(0),g.stream().mapToDouble(m->m.hull.ship.latestLinearVelocity.y()).average().orElse(0),
                        g.stream().mapToDouble(m->heads.get(m).logicalPose().position().y()).average().orElse(0),g.stream().mapToDouble(m->heads.get(m).latestLinearVelocity.y()).average().orElse(0),g.stream().mapToDouble(m->Math.hypot(heads.get(m).latestLinearVelocity.x(),heads.get(m).latestLinearVelocity.z())).average().orElse(0));
            } }); }
        }
        test.runAfterDelay(from+910,()->{
            double[] least=all.stream().mapToDouble(m->m.mean).sorted().toArray();
            for(int k=0;k<4;k++) { int g=k; var some=all.stream().filter(m->m.capstan.trial==g).toList();
                say("largada jeito %d: %d navios, arremessadas %d, prumo pior %.2f, abaixo de .8 %d, viraram %d, lado medio %.1f, desce em %.0f ticks",g,some.size(),some.stream().filter(m->m.under).count(),
                        some.stream().mapToDouble(m->m.mean).min().orElse(0),some.stream().filter(m->m.mean<.8).count(),some.stream().filter(m->m.mean<.5).count(),some.stream().mapToDouble(m->m.side).average().orElse(0),some.stream().mapToInt(m->m.rest-100).average().orElse(0)); }
            long thrown=all.stream().filter(m->m.under).count();
            var ids=new StringBuilder();
            for(var m:all) { var h=body(l,m); ids.append(String.format(Locale.ROOT," %s:%s/%s=%.2f",m.place,card(m.hull.ship),h==null?"-":card(h),m.mean)); }
            say("largada ids%s",ids);
            say("largada: arremessadas %d, lado medio %.1f blocos/s, desce em %.0f ticks, prumo pior %.2f, segundo %.2f, terceiro %.2f, mediana %.2f",thrown,all.stream().mapToDouble(m->m.side).average().orElse(0),
                    all.stream().mapToInt(m->m.rest-100).average().orElse(0),least[0],least[1],least[2],least[42]);
            long down=all.stream().filter(m->m.hull.up()<.6).count();
            for(var m:all) drop(m.hull.ship);
            OceanCurrents.setEnabled(true);
            test.assertTrue(thrown==0 && down==0 && least[0]>.8,thrown+" cabecas arremessadas, "+down+" navios de pe na proa, pior prumo "+least[0]);
            test.succeed();
        });
    }

    // ------------------------------------------------------------ away and back
    /** Water in the hold and an anchor on the bottom survive the chunk going to sleep. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar7",timeoutTicks=3000)
    public static void memoria(GameTestHelper test) {
        if(skip(test,"memoria")) return;
        var l=test.getLevel();
        sea(l);
        OceanCurrents.setEnabled(false);
        int[][] at={{250,200},{250,40},{250,100},{250,290},{150,70},{150,160},{150,250},{440,190}};
        var dry=new Craft[1];
        var all=new ArrayList<Mooring>();
        test.runAfterDelay(20,()->{
            dry[0]=launch(l,"aberto",new BlockPos(300,63,160),hull("aberto"));
            for(var x:at) { var m=new Mooring(); m.place=x[0]+","+x[1]; m.hull=launch(l,"ancorado",new BlockPos(x[0],63,x[1]),moored()); all.add(m); }
        });
        test.runAfterDelay(80,()->{ for(var m:all) { m.capstan=capstan(l,m.hull); m.last=connect(l,m.capstan,ModBlocks.ANCHOR_HEAD_SMALL.get()); if(!m.capstan.hasRope()) say("memoria %s nao conectou: %s",m.place,m.last); } });
        // Five ships let go late and leave while the head is still falling.
        for(int i=0;i<at.length;i++) { int n=i; test.runAfterDelay(i>0 && i<6?610-8*i:100+30*i,()->all.get(n).capstan.toggle()); }
        for(int t=30;t<=600;t+=10) { int now=t; test.runAfterDelay(t,()->{ for(var m:all) if(!m.under && (m.hull.ride(l)<-2 || m.hull.up()<.6)) { m.under=true; say("memoria %s afundou antes de sair, em %d: %s",m.place,now,m.capstan==null?String.format(Locale.ROOT,"flutua %.2f agua %.1f",m.hull.ride(l),m.hull.water(l)):tale(l,m)); } }); }
        double[] was={0};
        var ids=new ArrayList<UUID>();
        test.runAfterDelay(500,()->ShipFloodManager.fill(l,dry[0].ship.getUniqueId().toString(),.15f));
        test.runAfterDelay(610,()->{
            was[0]=dry[0].water(l);
            ids.add(dry[0].ship.getUniqueId());
            for(var m:all) { ids.add(m.hull.ship.getUniqueId()); say("memoria antes %s",tale(l,m)); }
            for(int x=-2;x<=(W>>4)+1;x++) for(int z=-2;z<=(D>>4)+1;z++) l.setChunkForced(x,z,false);
        });
        test.runAfterDelay(900,()->{
            var box=SubLevelContainer.getContainer(l);
            long left=ids.stream().filter(id->box.getSubLevel(id)!=null).count();
            say("memoria longe: %d de %d ainda carregados",left,ids.size());
            test.assertTrue(left==0,"os navios nao foram guardados");
            for(int x=-2;x<=(W>>4)+1;x++) for(int z=-2;z<=(D>>4)+1;z++) l.setChunkForced(x,z,true);
        });
        var bad=new ArrayList<String>();
        for(int t=960;t<=1300;t+=20) { int now=t; test.runAfterDelay(t,()->{
            var box=SubLevelContainer.getContainer(l);
            for(int i=0;i<all.size();i++) {
                var m=all.get(i);
                if(!(box.getSubLevel(ids.get(i+1)) instanceof ServerSubLevel ship)) { if(now==1300) bad.add(m.place+" nao voltou"); continue; }
                m.hull=new Craft("ancorado",ship,0);
                m.capstan=capstan(l,m.hull);
                if(m.capstan==null) continue;
                double ride=m.hull.ride(l);
                m.deepest=Math.min(m.deepest,ride);
                if((ride<-2 || m.hull.up()<.6) && !m.lost) { m.lost=true; say("memoria %s fundo em %d",tale(l,m),now); }
                if(now==1300) {
                    say("memoria depois %s, pior %.2f",tale(l,m),m.deepest);
                    if(!m.capstan.hasRope()) bad.add(m.place+" perdeu o cabo");
                    if(m.under) bad.add(m.place+" afundou antes de sair");
                    if(m.lost) bad.add(m.place+" afundou na volta");
                }
            }
        }); }
        test.runAfterDelay(1310,()->{
            var box=SubLevelContainer.getContainer(l);
            var s0=(ServerSubLevel)box.getSubLevel(ids.get(0));
            test.assertTrue(s0!=null,"o navio com agua nao voltou");
            var b0=new Craft("aberto",s0,0);
            say("memoria depois: agua %.2f de %.2f, quilha %.2f",b0.water(l),was[0],b0.keel(l));
            if(Math.abs(b0.water(l)-was[0])>was[0]*.25+.5) bad.add("a agua do porao mudou de "+was[0]+" para "+b0.water(l));
            if(b0.keel(l)<-4) bad.add("o navio com agua afundou na volta");
            if(flag("tudo")) for(var m:all) { var h=m.capstan==null?null:body(l,m); if(h!=null) drop(h); }
            for(var id:ids) if(box.getSubLevel(id) instanceof ServerSubLevel ship) drop(ship);
            OceanCurrents.setEnabled(true);
            test.assertTrue(bad.isEmpty(),bad.toString());
            test.succeed();
        });
    }
    private static String tale(ServerLevel l,Mooring m) {
        var p=m.hull.at(); var h=head(l,m);
        return String.format(Locale.ROOT,"%s: %s, cabo %.1f, navio %.1f %.1f %.1f, prumo %.2f, agua %.1f, flutua %.2f, cabeca %s",m.place,m.capstan.getAnchorState(),m.capstan.getRopeLength(),
                p.x,p.y,p.z,m.hull.up(),m.hull.water(l),m.hull.ride(l),h==null?"-":String.format(Locale.ROOT,"%.1f %.1f %.1f",h.x,h.y,h.z));
    }

    // ------------------------------------------------------------ the Nether
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar8",timeoutTicks=1500)
    public static void nether(GameTestHelper test) {
        if(skip(test,"nether")) return;
        var l=test.getLevel().getServer().getLevel(Level.NETHER);
        test.assertTrue(l!=null,"sem Nether no servidor de testes");
        for(int x=-1;x<=6;x++) for(int z=-1;z<=6;z++) { l.setChunkForced(x,z,true); l.getChunk(x,z); }
        var p=new BlockPos.MutableBlockPos();
        for(int x=0;x<96;x++) for(int z=0;z<96;z++) for(int y=20;y<48;y++) {
            boolean edge=x==0 || z==0 || x==95 || z==95 || y==20;
            put((LevelChunk)l.getChunk(x>>4,z>>4),x,y,z,(y>31?Blocks.AIR:edge?Blocks.NETHERRACK:Blocks.LAVA).defaultBlockState());
        }
        var facing=NavalParts.Drive.FACING;
        var m=box(7,4,11,NavalParts.PLATE.get());
        m.put(new BlockPos(0,1,5),NavalParts.SEAL.get().defaultBlockState().setValue(facing,Direction.SOUTH));
        m.put(new BlockPos(0,1,6),NavalParts.SCREW.get().defaultBlockState().setValue(facing,Direction.SOUTH));
        m.put(new BlockPos(0,1,4),net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:creative_motor")).defaultBlockState().setValue(facing,Direction.SOUTH));
        var good=new Craft[1]; var wood=new Craft[1];
        test.runAfterDelay(10,()->{ good[0]=launch(l,"obsidiana",new BlockPos(30,32,60),m); wood[0]=launch(l,"madeira",new BlockPos(70,32,30),hull("bote")); });
        double[] start=new double[2];
        test.runAfterDelay(200,()->{
            var c=good[0];
            say("nether obsidiana: y %.2f prumo %.3f %s",c.at().y,c.up(),NavalPhysics.report(l,c.ship,true).replace('\n',' '));
            test.assertTrue(c.up()>.95 && c.ship.boundingBox().maxY()>33,"o casco de obsidiana nao boiou no Nether");
            var wind=com.toin.piratesableseas.navigation.CrewRig.wind(l,new BlockPos(30,40,60));
            say("nether vento %.3f",wind.length());
            test.assertTrue(wind.length()<1e-6,"ventou no Nether");
            for(var h:c.ship.getPlot().getLoadedChunks()) for(var be:h.getChunk().getBlockEntities().values())
                if(be instanceof com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity motor) { motor.generatedSpeed.setValue(192); motor.updateGeneratedRotation(); }
            start[0]=c.at().z;
        });
        test.runAfterDelay(500,()->{
            var c=good[0]; var w=wood[0];
            double way=c.at().z-start[0];
            boolean sunk=w.ship.isRemoved() || w.ship.boundingBox().maxY()<32;
            say("nether andou %.2f em 15 s, vel %.2f; o bote de madeira %s (y %.2f)",way,c.ship.latestLinearVelocity.length(),sunk?"afundou, como deve":"NAO afundou",w.at().y);
            for(var x:List.of(c,w)) if(!x.ship.isRemoved()) drop(x.ship);
            for(int x=-1;x<=6;x++) for(int z=-1;z<=6;z++) l.setChunkForced(x,z,false);
            test.assertTrue(Math.abs(way)>4,"sem propulsao no Nether");
            test.assertTrue(sunk,"madeira boiou na lava");
            test.succeed();
        });
    }

    // ------------------------------------------------------------ crews on the new water
    /** A crewed corsair keeps her heading, her speed and her feet in real waves, then in a storm. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar9",timeoutTicks=3200)
    public static void tripulado(GameTestHelper test) {
        if(skip(test,"tripulado")) return;
        var l=test.getLevel();
        sea(l);
        var s=ShipLauncher.launch(l,ResourceLocation.parse("sableseas:corsair"),new Vec3(240,SEA,60),0,CrewedShipEvent.Spawning.Reason.API).orElseThrow();
        CrewFleet.command(s,null);
        s.mood(CrewedShip.Mood.MANUAL);
        var c=new Craft("corsario",s.ship,1307);
        double[] err={0,0,0};
        // A box around the open sea: south, west, north, east.
        int[] legs={0,90,180,-90};
        for(int t=1;t<=2700;t++) { int now=t; test.runAfterDelay(t,()->{
            if(now==1300) l.setWeatherParameters(0,1_000_000,true,true);
            int leg=legs[(now/330)%4];
            if(now%330==1) s.course(leg,.8,false);
            if(now>40) c.watch(l);
            if(now%330>200) { err[0]=Math.max(err[0],Math.abs(Seamanship.wrap(s.heading()-leg))); err[1]+=s.speed(); err[2]++; }
            if(now%165==0) say("tripulado %d %s",now,ShipTrials.state(s));
        }); }
        test.runAfterDelay(2710,()->{
            say("tripulado fim: rumo errou ate %.1f, media %.2f blocos/s, inclinou ate %.1f, agua no porao ate %.2f",err[0],err[1]/err[2],c.tilt,c.flood);
            boolean alive=s.active();
            s.disband(); drop(s.ship);
            l.setWeatherParameters(1_000_000,0,false,false);
            test.assertTrue(alive,"perdeu a tripulacao sozinho");
            test.assertTrue(err[0]<25,"nao segura o rumo: "+err[0]);
            test.assertTrue(err[1]/err[2]>2.5,"lento demais: "+err[1]/err[2]);
            test.assertTrue(c.tilt<25 && c.flood<20,"mal no mar: "+c.tilt+" graus, "+c.flood+" de agua");
            test.succeed();
        });
    }
    /** The prize, with nobody aboard, five minutes in the waves and then in a storm. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar10",timeoutTicks=8000)
    public static void tomado(GameTestHelper test) {
        if(skip(test,"tomado")) return;
        var l=test.getLevel();
        sea(l);
        OceanCurrents.setEnabled(false);
        var fleet=new ArrayList<Craft>();
        int i=0;
        for(var id:List.of("corsair","merchant","ghost")) {
            var s=ShipLauncher.launch(l,ResourceLocation.parse("sableseas:"+id),new Vec3(130+150*i,SEA,160),0,CrewedShipEvent.Spawning.Reason.API).orElseThrow();
            s.disband();
            fleet.add(new Craft(id,s.ship,1307));
            i++;
        }
        for(int t=100;t<=7000;t+=5) { int now=t; test.runAfterDelay(t,()->{
            // Under sail for a while with nobody at the wheel, then adrift.
            if(now==400) for(var c:fleet) for(var holder:c.ship.getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values())
                if(com.toin.piratesableseas.navigation.CrewRig.canvas(be)) com.toin.piratesableseas.navigation.CrewRig.set(be,0);
            if(now==4000) l.setWeatherParameters(0,1_000_000,true,true);
            for(var c:fleet) if(!c.ship.isRemoved()) {
                c.watch(l);
                double lean=Math.toDegrees(Math.acos(Math.clamp(c.up(),-1,1)));
                if(lean>20 && now%20==0 || now<700 && now%100==0) { var p=c.at(); var v=c.ship.latestLinearVelocity; var w=c.ship.latestAngularVelocity;
                    say("tomado %d %s inclinado %.1f em %.1f %.1f %.1f vel %.2f %.2f %.2f giro %.2f %.2f %.2f agua %.2f mar %.2f",now,c.name,lean,p.x,p.y,p.z,v.x(),v.y(),v.z(),w.x(),w.y(),w.z(),c.water(l),height(l,p.x,p.z)); }
            }
            if(now%1000==0) for(var c:fleet) say("tomado %d s %s: quilha %.2f prumo %.3f agua %.2f",now/20,c.name,c.keel(l),c.up(),c.water(l));
        }); }
        test.runAfterDelay(7010,()->{
            var bad=new ArrayList<String>();
            for(var c:fleet) {
                say("tomado fim %s: inclinou ate %.1f, agua ate %.2f, %s",c.name,c.tilt,c.flood,NavalPhysics.report(l,c.ship,false).replace('\n',' '));
                if(c.up()<.9 || c.tilt>40 || c.keel(l)<-9) bad.add(c.name);
            }
            retire(fleet);
            OceanCurrents.setEnabled(true);
            l.setWeatherParameters(1_000_000,0,false,false);
            test.assertTrue(bad.isEmpty(),"nao aguentaram sozinhos: "+bad);
            test.succeed();
        });
    }
    /** Two enemies in open water. Somebody has to win. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="mar11",timeoutTicks=9000)
    public static void duelo(GameTestHelper test) {
        if(skip(test,"duelo")) return;
        var l=test.getLevel();
        sea(l);
        var a=ShipLauncher.launch(l,ResourceLocation.parse("sableseas:corsair"),new Vec3(200,SEA,90),0,CrewedShipEvent.Spawning.Reason.API).orElseThrow();
        var b=ShipLauncher.launch(l,ResourceLocation.parse("sableseas:merchant"),new Vec3(290,SEA,200),0,CrewedShipEvent.Spawning.Reason.API).orElseThrow();
        int[] shots={0,0},hits={0,0};
        long[] last={0,0};
        java.util.function.Consumer<CrewedShipEvent.Fire> count=e->{ if(e.ship()==a) shots[0]++; if(e.ship()==b) shots[1]++; };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(count);
        double[] worst={1,1};
        test.onEachTick(()->{
            var pair=new CrewShip[]{a,b};
            for(int i=0;i<2;i++) {
                if(pair[i].ship.isRemoved()) continue;
                worst[i]=Math.min(worst[i],ShipTrials.upright(pair[i]));
                long hit=com.toin.piratesableseas.navigation.CrewRig.struck(l,pair[i].ship);
                if(hit>0 && hit!=last[i]) { last[i]=hit; hits[1-i]++; }
            }
            long t=test.getTick();
            if(t%400==0) say("duelo %d a: %s | b: %s | tiros %d e %d, acertos %d e %d",t,ShipTrials.state(a),ShipTrials.state(b),shots[0],shots[1],hits[0],hits[1]);
            boolean over=!a.active() || !b.active() || a.mood()==CrewedShip.Mood.STRUCK || b.mood()==CrewedShip.Mood.STRUCK;
            if(!over && t<8600) return;
            say("duelo fim em %d: %s, tiros %d e %d, acertos %d e %d, pior prumo %.2f e %.2f, custo %d us",t,over?"decidido":"sem vencedor",shots[0],shots[1],hits[0],hits[1],worst[0],worst[1],Math.round(a.fleet.cost));
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(count);
            boolean fair=hits[0]>0 && worst[0]>.7;
            for(var s:pair) { if(s.active()) s.disband(); if(!s.ship.isRemoved()) drop(s.ship); }
            test.assertTrue(fair,"o corsario nao luta no mar de verdade");
            test.succeed();
        });
    }
}
