package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.anchor.*;
import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.hull.*;
import com.toin.piratesableseas.ocean.*;
import com.toin.piratesableseas.registry.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import java.util.function.Function;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Rafts, heavy hulls, slab hulls, an anchored ship and a pier on a generated ocean. */
@EventBusSubscriber(modid="sableseas",value=Dist.CLIENT)
public final class SeaGallery {
    private static final boolean on=Boolean.getBoolean("sableseas.seaView");
    private static final int END=800;
    private static final class Craft {
        final String name; final ServerSubLevel ship; final int blocks;
        double lx,ly,lz,x,z,low=1e9,high=-1e9,tilt,flood; int gone;
        Craft(String n,ServerSubLevel s,int b){name=n;ship=s;blocks=b;}
    }
    private static final List<Craft> fleet=new ArrayList<>();
    private static final List<BlockPos> berths=new ArrayList<>();
    private static BlockPos pier;
    private static double pierTop=-1e9,seaTop=-1e9;
    private static AnchorBlockEntity capstan;
    private static volatile int age=-1;
    private static int frames,shot;
    private static boolean entered;
    private static long start;

    private static Craft launch(ServerLevel l,String name,BlockPos o,Map<BlockPos,BlockState> blocks){
        int[] a={99,99,99,-99,-99,-99};
        for(var e:blocks.entrySet()){
            var p=e.getKey();
            l.setBlock(o.offset(p),e.getValue(),2|16);
            a[0]=Math.min(a[0],p.getX());a[1]=Math.min(a[1],p.getY());a[2]=Math.min(a[2],p.getZ());
            a[3]=Math.max(a[3],p.getX());a[4]=Math.max(a[4],p.getY());a[5]=Math.max(a[5],p.getZ());
        }
        var list=blocks.keySet().stream().map(o::offset).toList();
        var ship=(ServerSubLevel)dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(l,list.getFirst(),list,
                new dev.ryanhcode.sable.companion.math.BoundingBox3i(o.offset(a[0],a[1],a[2]),o.offset(a[3],a[4],a[5])));
        var craft=new Craft(name,ship,list.size());
        fleet.add(craft);
        System.out.println("SEA_LAUNCH "+name+" blocks="+list.size()+" mass="+ship.getMassTracker().getMass());
        return craft;
    }
    private static Map<BlockPos,BlockState> box(int x,int h,int z,Function<BlockPos,BlockState> shell){
        var map=new LinkedHashMap<BlockPos,BlockState>();
        for(int y=0;y<h;y++)for(int k=0;k<z;k++)for(int i=0;i<x;i++){
            if(y>0 && i>0 && i<x-1 && k>0 && k<z-1)continue;
            var p=new BlockPos(i-x/2,y,k-z/2);
            map.put(p,shell.apply(p));
        }
        return map;
    }
    @SuppressWarnings("unchecked")
    private static Map<BlockPos,BlockState> saved(String id)throws Exception{
        var json=com.google.gson.JsonParser.parseReader(new java.io.FileReader(System.getProperty("sableseas.ships"))).getAsJsonObject();
        for(var e:json.entrySet())if(e.getKey().startsWith(id)){
            var map=new LinkedHashMap<BlockPos,BlockState>();
            int low=99;
            for(var v:e.getValue().getAsJsonArray())low=Math.min(low,v.getAsJsonArray().get(1).getAsInt());
            for(var v:e.getValue().getAsJsonArray()){
                var b=v.getAsJsonArray();
                var block=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(b.get(3).getAsString()));
                if(block==Blocks.AIR){System.out.println("SEA_MISSING "+b.get(3));continue;}
                var state=block.defaultBlockState();
                for(var p:b.get(4).getAsJsonObject().entrySet()){
                    var property=block.getStateDefinition().getProperty(p.getKey());
                    if(property!=null)state=with(state,property,p.getValue().getAsString());
                }
                map.put(new BlockPos(b.get(0).getAsInt()-8,b.get(1).getAsInt()-low,b.get(2).getAsInt()-8),state);
            }
            return map;
        }
        return null;
    }
    private static <T extends Comparable<T>> BlockState with(BlockState s,net.minecraft.world.level.block.state.properties.Property<T> p,String v){
        return p.getValue(v).map(x->s.setValue(p,x)).orElse(s);
    }
    private static void build(ServerLevel l,ServerPlayer player)throws Exception{
        var slab=Blocks.SPRUCE_SLAB.defaultBlockState();
        var top=slab.setValue(net.minecraft.world.level.block.SlabBlock.TYPE,net.minecraft.world.level.block.state.properties.SlabType.TOP);
        var it=berths.iterator();
        var raft=new LinkedHashMap<BlockPos,BlockState>();
        for(int x=0;x<3;x++)for(int z=0;z<5;z++)raft.put(new BlockPos(x,0,z),Blocks.OAK_LOG.defaultBlockState());
        launch(l,"raft",it.next(),raft);
        var hull=box(7,5,15,p->Blocks.OAK_PLANKS.defaultBlockState());
        for(int i=1;i<=3;i++)hull.put(new BlockPos(0,4,-7-i),Blocks.OAK_PLANKS.defaultBlockState());
        hull.put(new BlockPos(0,5,-7),Blocks.OAK_PLANKS.defaultBlockState());
        hull.put(new BlockPos(0,4,-11),ModBlocks.ANCHOR.get().defaultBlockState());
        var berth=it.next();
        // Sand everywhere the head can land: anchors do not bite on bare rock.
        for(int x=-28;x<=28;x++)for(int z=-28;z<=28;z++){
            int floor=l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,berth.getX()+x,berth.getZ()+z)-1;
            if(floor<58)l.setBlock(new BlockPos(berth.getX()+x,floor,berth.getZ()+z),Blocks.SAND.defaultBlockState(),2|16);
        }
        var anchored=launch(l,"anchored",berth,hull);
        var plot=anchored.ship.getPlot().getBoundingBox();
        capstan=(AnchorBlockEntity)l.getBlockEntity(new BlockPos(plot.minX()+3,plot.minY()+4,plot.minZ()));
        launch(l,"heavy",it.next(),box(15,8,41,p->Blocks.BLACKSTONE.defaultBlockState()));
        launch(l,"slabs",it.next(),box(7,5,13,p->p.getY()%2==0?slab:top));
        for(String id:new String[]{"77a85ad1","b6638ebf","abe4c6c3"})if(System.getProperty("sableseas.ships","").length()>0){
            var map=saved(id);
            if(map!=null)launch(l,"save-"+id,it.next(),map);
        }
        // Flat water that the chunk mesh owns: a walled pool, narrow enough to have no waves.
        OceanEnvironment.setFlatRadius(4);
        var pool=it.next();
        for(int x=-4;x<=4;x++)for(int z=-7;z<=7;z++)if(Math.abs(x)==4 || Math.abs(z)==7)
            for(int y=58;y<=65;y++)l.setBlock(new BlockPos(pool.getX()+x,y,pool.getZ()+z),Blocks.STONE.defaultBlockState(),2);
        launch(l,"calm",pool,box(5,5,11,p->p.getY()%2==0?slab:top));
        pier=it.next();
        for(int x=-2;x<=2;x++)for(int z=-8;z<=8;z++)l.setBlock(pier.offset(x,0,z),Blocks.SPRUCE_PLANKS.defaultBlockState(),2);
        OceanEnvironment.clearCache();
    }
    @SubscribeEvent public static void sea(ServerTickEvent.Post event){
        if(!on || age<0 || age>END)return;
        var l=event.getServer().overworld();
        var p=event.getServer().getPlayerList().getPlayers().getFirst();
        int t=age++;
        try{
            if(t==0){build(l,p);return;}
            if(t==80){
                p.getInventory().add(new net.minecraft.world.item.ItemStack(ModItems.STEEL_ROPE.get()));
                var connect=Class.forName("com.toin.piratesableseas.anchor.AnchorAutoConnection").getDeclaredMethod("connect",
                        ServerLevel.class,AnchorBlockEntity.class,net.minecraft.world.entity.player.Player.class,net.minecraft.world.item.ItemStack.class);
                connect.setAccessible(true);
                p.setGameMode(GameType.CREATIVE);
                System.out.println("SEA_ANCHOR "+connect.invoke(null,l,capstan,p,new net.minecraft.world.item.ItemStack(ModBlocks.ANCHOR_HEAD.get())));
                p.setGameMode(GameType.SPECTATOR);
            }
            if(t==130)capstan.toggle();
        }catch(Exception ex){throw new AssertionError(ex);}
        for(var c:fleet){
            if(c.ship.isRemoved()){if(c.gone++==0)System.out.printf(Locale.ROOT,"SEA_REMOVED %s t=%d at=%.0f %.1f %.0f forced=%s%n",c.name,t,c.lx,c.ly,c.lz,l.getForcedChunks().contains(ChunkPos.asLong((int)Math.floor(c.lx)>>4,(int)Math.floor(c.lz)>>4)));continue;}
            var pos=c.ship.logicalPose().position();
            c.lx=pos.x();c.ly=pos.y();c.lz=pos.z();
            double up=c.ship.logicalPose().orientation().transform(new org.joml.Vector3d(0,1,0)).y;
            if(t==160){c.x=pos.x();c.z=pos.z();}
            if(t>=160){
                c.low=Math.min(c.low,pos.y());c.high=Math.max(c.high,pos.y());
                c.tilt=Math.max(c.tilt,Math.toDegrees(Math.acos(Math.clamp(up,-1,1))));
                c.flood=Math.max(c.flood,ShipFloodManager.load(l,c.ship.getUniqueId().toString())[0]);
            }
            if(t%100==0)System.out.printf(Locale.ROOT,"SEA %s t=%d keel=%.2f y=%.2f vy=%.2f v=%.2f%n",c.name,t,
                    c.ship.boundingBox().minY(),pos.y(),c.ship.latestLinearVelocity.y(),
                    Math.hypot(c.ship.latestLinearVelocity.x(),c.ship.latestLinearVelocity.z()));
        }
        if(t%40==0 && t>=80){
            var out=dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(l,net.minecraft.world.phys.Vec3.atCenterOf(capstan.getBlockPos()));
            var head=capstan.getHeadWorldPosition();
            System.out.printf(Locale.ROOT,"SEA_ROPE t=%d %s rope=%.2f depth=%.1f horizontal=%.1f capstan=%.0f %.0f%n",t,capstan.getAnchorState(),
                    capstan.getRopeLength(),out.y-head.y,Math.hypot(out.x-head.x,out.z-head.z),out.x,out.z);
        }
        for(int i=0;i<4;i++){
            pierTop=Math.max(pierTop,GerstnerOcean.getVisualSurfaceHeight(l,pier.getX()-2+i+.5,pier.getZ()+.5,l.getGameTime(),0));
            seaTop=Math.max(seaTop,GerstnerOcean.getVisualSurfaceHeight(l,berths.getFirst().getX()+i,berths.getFirst().getZ()-12,l.getGameTime(),0));
        }
        if(t==END){
            for(var c:fleet)if(!c.ship.isRemoved()){
                var pos=c.ship.logicalPose().position();
                var current=OceanCurrents.sampleWithShore(GerstnerOcean.getConfig().seed(),pos.x(),pos.z(),l.getGameTime(),
                        GerstnerOcean.getWaveFactor(l,pos.x(),pos.z()));
                System.out.printf(Locale.ROOT,"SEA_RESULT %s blocks=%d mass=%.1f y=%.2f..%.2f tilt=%.1f drift=%.2f current=%.2f flood=%.2f%n",
                        c.name,c.blocks,c.ship.getMassTracker().getMass(),c.low,c.high,c.tilt,
                        Math.hypot(pos.x()-c.x,pos.z()-c.z)/30,current.speed()*20,c.flood);
                openings(l,c);
                System.out.println("  "+NavalPhysics.report(l,c.ship,false).replace('\n',' '));
                var times=new double[60];
                for(int i=0;i<60;i++){long n=System.nanoTime();NavalPhysics.tick(l,c.ship);times[i]=(System.nanoTime()-n)/1e6;}
                Arrays.sort(times);
                System.out.printf(Locale.ROOT,"SEA_COST %s median=%.3f p95=%.3f max=%.3f%n",c.name,times[30],times[56],times[59]);
            }
            System.out.printf(Locale.ROOT,"SEA_PIER under=%.3f floor=%d open=%.3f%n",pierTop,pier.getY(),seaTop);
            System.out.printf(Locale.ROOT,"SEA_TICK ms=%.2f%n",event.getServer().getAverageTickTimeNanos()/1e6);
        }
    }
    /** Every opening of the hull, by block height over the lowest block. */
    private static void openings(ServerLevel l,Craft c){
        var map=com.toin.piratesableseas.hull.HullInteriorManager.getOrComputeFloodInterior(l,c.ship,l.getGameTime());
        if(map==null)return;
        var count=new TreeMap<String,Integer>();
        var at=new BlockPos.MutableBlockPos();
        for(int y=map.minY();y<=map.maxY();y++)for(int z=map.minZ();z<=map.maxZ();z++)for(int x=map.minX();x<=map.maxX();x++){
            if(!map.isInterior(x,y,z) || l.getBlockState(at.set(x,y,z)).blocksMotion())continue;
            for(var d:net.minecraft.core.Direction.values()){
                at.set(x+d.getStepX(),y+d.getStepY(),z+d.getStepZ());
                if(map.isInterior(at.getX(),at.getY(),at.getZ()) || l.getBlockState(at).blocksMotion())continue;
                count.merge("y="+(y-map.minY())+" "+d,1,Integer::sum);
            }
        }
        System.out.println("SEA_OPENINGS "+c.name+" "+count);
    }
    /** Tops around hulls that the ocean renderer draws in place of the chunk mesh. */
    private static int calm()throws ReflectiveOperationException{
        var f=Class.forName("com.toin.piratesableseas.client.CalmHullWater").getDeclaredField("HIDDEN");
        f.setAccessible(true);
        var tops=f.get(null);
        var shown=tops.getClass().getDeclaredField("shown");
        shown.setAccessible(true);
        int n=0;
        for(var bits:((Map<?,?>)shown.get(tops)).values())for(long w:(long[])bits)n+=Long.bitCount(w);
        return n;
    }
    /** Looks for sea or hold water that the client would draw over the floor of the slab hull. */
    private static void probe(Minecraft mc,int t){
        var c=fleet.get((t-150)/70);
        var id=c.ship.getUniqueId();
        var flood=com.toin.piratesableseas.flood.ClientFloodCache.get(id.toString());
        float most=0;if(flood!=null)for(float v:flood.levels())most=Math.max(most,v);
        var pose=c.ship.logicalPose();
        var box=c.ship.getPlot().getBoundingBox();
        var hulls=com.toin.piratesableseas.hull.HullInteriorQuery.renderHulls(mc.level,1);
        int wet=0,drawn=0,total=0;
        var mask=new com.toin.piratesableseas.client.HullSurfaceMask();
        for(double x=box.minX()+1.5;x<box.maxX();x++)for(double z=box.minZ()+1.5;z<box.maxZ();z++)for(double y=box.minY()+.6;y<box.minY()+3;y+=.3){
            var q=pose.transformPosition(new net.minecraft.world.phys.Vec3(x,y,z));
            total++;
            if(!com.toin.piratesableseas.hull.HullInteriorQuery.isDryInteriorClientSnapshot(mc.level,q.x,q.y,q.z))wet++;
            mask.sample(hulls,q.x-.05,q.x+.05,q.z-.05,q.z+.05,(float)q.y,(float)q.y,(float)q.y,(float)q.y);
            if(!mask.isEmpty())drawn++;
        }
        System.out.printf(Locale.ROOT,"SEA_PROBE t=%d flood=%.3f points=%d wet=%d drawn=%d%n",t,most,total,wet,drawn);
        try{
            var rebuilt=Class.forName("com.toin.piratesableseas.client.StillSeaTops").getDeclaredMethod("rebuilt");
            rebuilt.setAccessible(true);
            System.out.println("SEA_TOPS t="+t+" rebuilt="+rebuilt.invoke(null)+" calm="+calm());
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }
    private static boolean slabby(int stage){return stage<fleet.size() && (fleet.get(stage).name.equals("slabs") || fleet.get(stage).name.equals("calm"));}
    private static void look(ServerPlayer p,ServerLevel l,double x,double y,double z,double tx,double ty,double tz){
        double dx=tx-x,dy=ty-y,dz=tz-z;
        p.teleportTo(l,x,y-p.getEyeHeight(),z,(float)Math.toDegrees(Math.atan2(-dx,dz)),(float)-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz))));
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(!on)return;
        var mc=Minecraft.getInstance();
        if(start==0)start=System.nanoTime();
        if(System.nanoTime()-start>Long.getLong("sableseas.patience",170)*1_000_000_000L){System.out.println("SEAVIEW TIMEOUT "+age);mc.stop();return;}
        mc.options.pauseOnLostFocus=false;
        if(!entered && mc.screen instanceof TitleScreen && mc.getOverlay()==null){
            entered=true;
            mc.createWorldOpenFlows().createFreshLevel("Sea-"+System.currentTimeMillis(),
                    new LevelSettings("Sea",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                    new WorldOptions(771L,false,false),WorldPresets::createNormalWorldDimensions,mc.screen);
            return;
        }
        if(mc.player==null || mc.level==null || mc.getSingleplayerServer()==null)return;
        var server=mc.getSingleplayerServer();
        frames++;
        if(frames==20){
            mc.options.hideGui=true;
            server.execute(()->{
                var l=server.overworld();
                l.setDayTime(3000);
                var p=server.getPlayerList().getPlayers().getFirst();
                p.setGameMode(GameType.SPECTATOR);
                var o=NavigationGallery.anchorage(l,p.blockPosition());
                // Open, deep water, spaced so that no hull shelters or touches another.
                for(int r=0;r<=7 && berths.size()<9;r++)for(int i=-r;i<=r && berths.size()<9;i++)for(int k=-r;k<=r && berths.size()<9;k++){
                    if(Math.max(Math.abs(i),Math.abs(k))!=r)continue;
                    var q=new BlockPos(o.getX()+i*48,65,o.getZ()+k*48);
                    l.getChunk(q);
                    for(int a=-1;a<=1;a++)for(int b=-1;b<=1;b++)l.getChunk((q.getX()>>4)+a,(q.getZ()>>4)+b);
                    if(l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,q.getX(),q.getZ())<52
                            && OceanEnvironment.getWaveFactor(l,q.getX(),q.getZ())>.99)berths.add(q);
                }
                System.out.println("SEA_BERTHS "+berths);
                for(var q:berths)for(int i=-2;i<=2;i++)for(int k=-2;k<=2;k++)l.setChunkForced((q.getX()>>4)+i,(q.getZ()>>4)+k,true);
                var c=berths.getFirst();
                look(p,l,c.getX()+14,70,c.getZ()+14,c.getX(),63,c.getZ());
            });
        }
        if(frames==90)age=0;
        int t=age;
        if(t<0 || t==shot)return;
        shot=t;
        if(t>=150 && t<=780)server.execute(()->{
            var l=server.overworld();
            var p=server.getPlayerList().getPlayers().getFirst();
            int stage=(t-150)/70;
            if(stage<fleet.size()){
                var c=fleet.get(stage);
                var pos=c.ship.logicalPose().position();
                double d=c.name.equals("heavy") || c.name.contains("abe4")?26:11;
                if(t%70<45 && t%4==0 && !c.name.equals("slabs") && !c.name.equals("calm"))look(p,l,pos.x()+d,pos.y()+d*.45,pos.z()+d*.7,pos.x(),pos.y(),pos.z());
                else if(c.name.equals("slabs") || c.name.equals("calm"))look(p,l,pos.x()+(c.name.equals("calm")?.8:1.5),pos.y()+1.2,pos.z()+4,pos.x(),pos.y()-1,pos.z()-3);
            }else if(t%4==0)look(p,l,pier.getX()+8,66.5,pier.getZ()+10,pier.getX(),63.5,pier.getZ());
        });
        if(t>=150 && t<=780 && ((t-150)%70==38 || (t-150)%70==66 || slabby((t-150)/70) && t%70%6==0)){
            System.out.println("SEA_FPS t="+t+" fps="+mc.getFps());
            if(slabby((t-150)/70))probe(mc,t);
            NavigationGallery.capture(mc,"sea-"+(t-150)/70+((t-150)%70==38?"a":(t-150)%70==66?"b":"-"+t));
        }
        if(t>END){System.out.println("SEAVIEW DONE");mc.stop();}
    }
}
