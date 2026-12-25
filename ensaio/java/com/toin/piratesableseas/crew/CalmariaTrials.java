package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.CrewedShipEvent;
import com.toin.piratesableseas.navigation.CrewRig;
import com.toin.piratesableseas.ocean.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import org.joml.Vector3d;
import static com.toin.piratesableseas.crew.Bench.*;

/** O mesmo mar e os mesmos navios, com e sem o Calmaria. */
@GameTestHolder("calmaria")
@PrefixGameTestTemplate(false)
public final class CalmariaTrials {
    private static final int SEA=63;
    private static final List<String> KINDS=List.of("corsair","galleon","longship","thief","fisher","cutter","junk","tug","schooner","merchant");

    private static CrewShip crewed(ServerLevel l,String kind,double x,double z,float heading) {
        return ShipLauncher.launch(l,ResourceLocation.parse("sableseas:"+kind),new Vec3(x,SEA,z),heading,CrewedShipEvent.Spawning.Reason.API).orElseThrow();
    }
    /** A ship as a player leaves it: nobody at the wheel, sails furled. */
    static CrewShip parked(ServerLevel l,String kind,double x,double z,float heading) {
        var s=crewed(l,kind,x,z,heading);
        s.disband();
        for(var holder:s.ship.getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values()) if(CrewRig.canvas(be)) CrewRig.set(be,0);
        return s;
    }
    private static int blocks(CrewShip s) {
        int n=0; var b=s.ship.getPlot().getBoundingBox();
        for(var p:BlockPos.betweenClosed(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ())) if(!s.ship.getLevel().getBlockState(p).isAir()) n++;
        return n;
    }

    /** Ten ships that lie in the swell with one player watching, then five, then one, then the empty sea. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="calma1",timeoutTicks=4000)
    public static void navios(GameTestHelper test) {
        if(skip(test,"navios")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        var fleet=new ArrayList<CrewShip>();
        Round[] round={null};
        run(test,2600,t->{
            if(t==0) { for(int i=0;i<10;i++) fleet.add(parked(l,KINDS.get(i),70+(i%5)*110,90+(i/5)*130,i*36)); join(test,300,75,160); say("frota: %d blocos em 10 navios",fleet.stream().mapToInt(CalmariaTrials::blocks).sum()); }
            for(int r=0;r<4;r++) {
                int from=600+r*500,left=List.of(10,5,1,0).get(r);
                if(t==from) round[0]=new Round("parados "+left);
                if(t==from+200) say("seres;parados %d;%s",left,beings(l));
                if(t!=from+400) continue;
                round[0].close(left);
                int next=r==3?0:List.of(5,1,0).get(r);
                while(fleet.size()>next) OpenSea.drop(fleet.removeLast().ship);
            }
            if(t<2600) return;
            if(CALM) say("contas;%s",Probe.counters(l));
            leave();
            test.succeed();
        });
    }
    /** Who is about, and who of them stands on a ship. */
    static Map<String,Integer> beings(ServerLevel l) {
        var m=new TreeMap<String,Integer>();
        for(var e:l.getAllEntities()) m.merge(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath()+(dev.ryanhcode.sable.Sable.HELPER.getTrackingSubLevel(e)!=null?"*":""),1,Integer::sum);
        return m;
    }
    /** The worst hour: eight crews at war all over the map, two more hulls, and a player beside each of eight ships. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="calma2",timeoutTicks=4000)
    public static void batalha(GameTestHelper test) {
        if(skip(test,"batalha")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        var fleet=new ArrayList<CrewShip>();
        var hulls=new ArrayList<OpenSea.Craft>();
        Round[] round={null};
        run(test,1500,t->{
            if(t==0) {
                for(int i=0;i<8;i++) { fleet.add(crewed(l,KINDS.get(i),90+(i%4)*130,80+(i/4)*150,i*45)); join(test,90+(i%4)*130,70,95+(i/4)*150); }
                hulls.add(OpenSea.launch(l,"aberto",new BlockPos(330,SEA,155),OpenSea.hull("aberto")));
                hulls.add(OpenSea.launch(l,"lajes",new BlockPos(210,SEA,155),OpenSea.hull("lajes")));
            }
            // Everybody stays at the rail of a ship, so no ship is far from a player.
            if(t>0) for(int i=0;i<crowd.size();i++) { var s=fleet.get(i); if(!s.ship.isRemoved()) { var p=s.ship.logicalPose().position(); crowd.get(i).moveTo(p.x+6,SEA+8,p.z+6,0,0); } }
            if(t%200==100) for(var s:fleet) if(!s.ship.isRemoved()) CrewRig.engage(l,s.ship);
            if(t==1000) say("seres;batalha;%s",beings(l));
            if(t==600) round[0]=new Round("batalha");
            if(t==1400) round[0].close(10);
            if(t<1500) return;
            for(var s:fleet) if(!s.ship.isRemoved()) { s.disband(); OpenSea.drop(s.ship); }
            for(var c:hulls) OpenSea.drop(c.ship);
            leave();
            test.succeed();
        });
    }
    /** Twenty ships at rest in a harbour, a player strolling forty blocks off. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="calma5",timeoutTicks=4000)
    public static void porto(GameTestHelper test) {
        if(skip(test,"porto")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        OceanCurrents.setEnabled(false);
        var fleet=new ArrayList<CrewShip>();
        Round[] round={null};
        run(test,1900,t->{
            if(t==0) { for(int i=0;i<20;i++) fleet.add(parked(l,KINDS.get(i%10),60+(i%5)*110,45+(i/5)*75,90)); join(test,300,75,300); }
            if(CALM && t%200==0) say("porto %d: %s",t,Probe.report(l));
            if(t==1000) round[0]=new Round("porto");
            if(t==1800) {
                round[0].close(20);
                var map=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(l).getHoldingChunkMap();
                for(int k=0;k<4;k++) { long begin=System.nanoTime(); map.saveAll(); say("salvar;20;%.1f",(System.nanoTime()-begin)/1e6); }
            }
            if(t<1900) return;
            for(var s:fleet) if(!s.ship.isRemoved()) OpenSea.drop(s.ship);
            OceanCurrents.setEnabled(true);
            leave();
            test.succeed();
        });
    }

    /** What one ship did around a change of state: the worst jump of a single tick, against the worst in ordinary swell. */
    private static final class Trace {
        final String name; final dev.ryanhcode.sable.sublevel.ServerSubLevel ship;
        final Vector3d last=new Vector3d(),step=new Vector3d(); org.joml.Quaterniond turned; double spin; int n;
        int mute=-1; String worst=""; double jerk,jerkAwake,jerkChange,twist,twistAwake,twistChange,ride,ride2,rideAsleep,rideAsleep2; int awake,asleep; int since=1000; String state="",story="";
        Trace(String name,dev.ryanhcode.sable.sublevel.ServerSubLevel ship) { this.name=name; this.ship=ship; }
        void at(ServerLevel l,int t) {
            if(ship.isRemoved()) { if(!story.endsWith("sumiu")) story+=" > "+t+" sumiu"; return; }
            var p=ship.logicalPose().position(); var q=ship.logicalPose().orientation();
            var now=Probe.rest(ship);
            if(!now.equals(state)) { story+=(story.isEmpty()?"":" > ")+t+" "+now+(now.equals("AWAKE")?" ("+Probe.why(ship)+")":""); state=now; since=0; if(now.equals("AWAKE") && mute!=t && Probe.why(ship).matches("empurr.o de ([1-9]|0\\.[5-9]).*")) mute=t; /* A real blow jolts her, and should. */ } else since++;
            var move=new Vector3d(p).sub(last);
            double a=n>1?move.distance(step)*20:0,w=turned==null?0:2*Math.acos(Math.min(1,Math.abs(q.dot(turned))))*20,b=n>1?Math.abs(w-spin):0;
            if(t>=mute && t<mute+(state.equals("AWAKE") && mute!=1500?20:4)) { step.set(move); last.set(p); turned=new org.joml.Quaterniond(q); spin=w; n++; return; }
            if(since<15 && n>40 && a>jerkChange) worst=t+" "+state;
            if(since<15 && n>40) { jerkChange=Math.max(jerkChange,a); twistChange=Math.max(twistChange,b); }
            else if(n>40 && now.equals("AWAKE")) { jerkAwake=Math.max(jerkAwake,a); twistAwake=Math.max(twistAwake,b); }
            else if(n>40) { jerk=Math.max(jerk,a); twist=Math.max(twist,b); }
            double r=p.y-OpenSea.height(l,p.x,p.z);
            if(now.equals("AWAKE") && since>60) { ride+=r; ride2+=r*r; awake++; } else if(now.equals("AFLOAT")) { rideAsleep+=r; rideAsleep2+=r*r; asleep++; }
            step.set(move); last.set(p); turned=new org.joml.Quaterniond(q); spin=w; n++;
        }
        private static String spread(double s,double s2,int n) { return n==0?"-":String.format(Locale.ROOT,"%.2f+-%.2f",s/n,Math.sqrt(Math.max(0,s2/n-s/n*s/n))); }
        @Override public String toString() { return String.format(Locale.ROOT,"%s: %s; tranco por tique na troca %.2f m/s (em %s) e %.2f rad/s, acordado %.2f e %.2f, dormindo %.2f e %.2f; altura sobre o mar acordado %s, dormindo %s",name,story,jerkChange,worst,twistChange,jerkAwake,twistAwake,jerk,twist,spread(ride,ride2,awake),spread(rideAsleep,rideAsleep2,asleep)); }
    }
    /** Ships that go to rest and what wakes them: a visitor, a shot, a giant wave, a crew at war beside them. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="calma6",timeoutTicks=6000)
    public static void dormir(GameTestHelper test) {
        if(skip(test,"dormir") || !CALM) { if(!CALM) test.succeed(); return; }
        var l=test.getLevel();
        OpenSea.sea(l);
        var all=new ArrayList<Trace>();
        var anchored=new ArrayList<OpenSea.Craft>();
        CrewShip[] tied=new CrewShip[2]; CrewShip[] war=new CrewShip[1];
        var bad=new ArrayList<String>();
        BlockPos[] ends=new BlockPos[2]; int[] loose={0}; double[] before={0};
        run(test,3400,t->{
            if(t==0) {
                for(int k=0;k<3;k++) { var c=OpenSea.launch(l,"ancorado",new BlockPos(120+k*60,SEA,80),OpenSea.moored()); anchored.add(c); all.add(new Trace("ancorado "+k,c.ship)); }
                all.add(new Trace("solto longe",parked(l,"galleon",520,250,0).ship));
                all.add(new Trace("solto perto",parked(l,"cutter",330,120,0).ship));
                tied[0]=parked(l,"tug",200,200,90); tied[1]=parked(l,"junk",200,222,90);
                all.add(new Trace("amarrado A",tied[0].ship)); all.add(new Trace("amarrado B",tied[1].ship));
                war[0]=crewed(l,"corsair",90,260,0); all.add(new Trace("tripulado",war[0].ship));
                // Dry land for one of them.
                for(int x=0;x<24;x++) for(int z=0;z<14;z++) for(int y=54;y<64;y++) l.setBlock(new BlockPos(20+x,y,130+z),Blocks.STONE.defaultBlockState(),2|16);
                var c=OpenSea.launch(l,"bote",new BlockPos(31,65,137),OpenSea.hull("bote")); all.add(new Trace("em terra",c.ship));
                join(test,260,75,110);
            }
            if(t==60) for(var c:anchored) OpenSea.connect(l,OpenSea.capstan(l,c),com.toin.piratesableseas.registry.ModBlocks.ANCHOR_HEAD_SMALL.get());
            if(t==90) for(var c:anchored) { var a=OpenSea.capstan(l,c); if(a.hasRope()) a.toggle(); else bad.add("ancora sem cabo"); }
            if(t==150) {
                double best=1e9;
                for(var a:bollards(tied[0])) for(var b:bollards(tied[1])) { double d=post(tied[0],a).distance(post(tied[1],b)); if(d<best) { best=d; ends[0]=a; ends[1]=b; } }
                if(ends[0]==null || !CrewRig.moor(l,ends[0],ends[1])) bad.add("nao amarrou");
            }
            if(t>0) for(var x:all) x.at(l,t);
            if(t>160 && ends[0]!=null && loose[0]==0 && !CrewRig.moored(l,ends[0])) { loose[0]=t; say("dormir %d: o cabo entre os dois soltou, a %.1f blocos, %s e %s",t,post(tied[0],ends[0]).distance(post(tied[1],ends[1])),Probe.rest(tied[0].ship),Probe.rest(tied[1].ship)); }
            if(t%200==0) say("dormir %d: %s",t,Probe.report(l));
            // A visitor comes aboard the first anchored ship and walks off again.
            if(t>=1200 && t<1400) { var p=all.get(0).ship.logicalPose().position(); crowd.get(0).moveTo(p.x,p.y+3,p.z,0,0); }
            if(t==1400) crowd.get(0).moveTo(260,75,110,0,0);
            if(t==1210 && !Probe.rest(all.get(0).ship).equals("AWAKE")) bad.add("nao acordou com gente a bordo");
            // A shove, as a shot or a monster gives.
            if(t==1500) { before[0]=all.get(1).ship.latestLinearVelocity.x; all.get(1).mute=1500; say("dormir: empurrao no %s, que esta %s",all.get(1).name,Probe.rest(all.get(1).ship)); dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(all.get(1).ship).addLinearAndAngularVelocity(new Vector3d(2,1,0),new Vector3d()); if(!Probe.rest(all.get(1).ship).equals("AWAKE")) bad.add("nao acordou com o empurrao"); }
            if(t==1502) { double now=all.get(1).ship.latestLinearVelocity.x; say("dormir: ia a %.2f antes do empurrao de 2 m/s e a %.2f depois",before[0],now); if(now-before[0]<.8) bad.add("o empurrao sumiu: "+before[0]+" > "+now); }
            // A hole in the side.
            if(t==1600) { var b=all.get(2).ship.getPlot().getBoundingBox(); var at=new BlockPos(b.minX(),b.minY(),(b.minZ()+b.maxZ())/2); say("dormir: buraco no %s, que esta %s",all.get(2).name,Probe.rest(all.get(2).ship)); l.setBlock(at,Blocks.AIR.defaultBlockState(),3); if(!Probe.rest(all.get(2).ship).equals("AWAKE")) bad.add("nao acordou com o buraco"); }
            // The giant wave.
            if(t==2500) { say("dormir: onda gigante, e agora %s",Probe.report(l)); SeaSwell.add(l,new SeaSwell.Swell(900_001,SeaSwell.Shape.WALL,10,160,.82,0,12,24,150,l.getGameTime()+20,590)); }
            if(t>2500 && t<3100 && t%10==0) for(var x:all) { if(x.ship.isRemoved() || !Probe.rest(x.ship).equals("AFLOAT")) continue; /* STILL is out of everybody's sight, and sleeps through it on purpose. */ var p=x.ship.logicalPose().position(); double h=SeaSwell.height(l,p.x,p.z,l.getGameTime()); if(Math.abs(h)>1.5) bad.add(x.name+" dormiu com a onda gigante em cima, "+Math.round(h)+" blocos"); }
            if(t<3400) return;
            for(var x:all) say("dormir: %s",x);
            for(var x:all) {
                if(x.name.equals("tripulado") && x.story.contains("AFLOAT")) bad.add("dormiu com tripulacao");
                if(!x.name.equals("tripulado") && !x.story.contains("AFLOAT") && !x.story.contains("STILL")) bad.add(x.name+" nunca dormiu");
                if(x.jerkChange>1.2*Math.max(.8,x.jerkAwake)) bad.add(x.name+" deu tranco de "+x.jerkChange);
                if(!x.ship.isRemoved()) OpenSea.drop(x.ship);
            }
            // With the giant wave it also parts between ships that never rest.
            if(loose[0]>0 && loose[0]<2500) bad.add("o cabo soltou no mar normal");
            leave(); SeaSwell.forget(l);
            test.assertTrue(bad.isEmpty(),"dormir: "+bad);
            test.succeed();
        });
    }
    /** Everybody awake and nobody at peace: does the hull stay whole and on the water with one step a tick? Runs once with ajuste/acordado and once with ajuste/aperto. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="calma8",timeoutTicks=4000)
    public static void firme(GameTestHelper test) {
        if(skip(test,"firme")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        var all=new ArrayList<Trace>(); var war=new ArrayList<CrewShip>(); var anchored=new ArrayList<OpenSea.Craft>();
        double[] tilt=new double[16];
        run(test,2200,t->{
            if(t==0) {
                for(int i=0;i<8;i++) { var s=crewed(l,KINDS.get(i),90+(i%4)*60,90+(i/4)*70,i*45); war.add(s); all.add(new Trace(KINDS.get(i),s.ship)); }
                for(int k=0;k<2;k++) { var c=OpenSea.launch(l,"ancorado",new BlockPos(400+k*60,SEA,80),OpenSea.moored()); anchored.add(c); all.add(new Trace("ancorado "+k,c.ship)); }
                join(test,220,75,130);
            }
            if(t==60) for(var c:anchored) OpenSea.connect(l,OpenSea.capstan(l,c),com.toin.piratesableseas.registry.ModBlocks.ANCHOR_HEAD_SMALL.get());
            if(t==90) for(var c:anchored) { var a=OpenSea.capstan(l,c); if(a.hasRope()) a.toggle(); }
            if(t>=500 && t%200==100) for(var s:war) if(!s.ship.isRemoved()) CrewRig.engage(l,s.ship);
            if(t==1400) SeaSwell.add(l,new SeaSwell.Swell(900_001,SeaSwell.Shape.WALL,10,160,.82,0,8,24,150,l.getGameTime()+20,590));
            for(int i=0;i<all.size();i++) { var x=all.get(i); if(t>0) x.at(l,t); if(t>60 && t<1400 && !x.ship.isRemoved()) tilt[i]=Math.max(tilt[i],Math.toDegrees(Math.acos(Math.max(-1,Math.min(1,x.ship.logicalPose().orientation().transform(new Vector3d(0,1,0)).y))))); }
            if(t<2200) return;
            for(int i=0;i<all.size();i++) { var x=all.get(i); say("firme;%s;inclinou ate %.0f graus antes da onda gigante, tranco %.2f m/s e %.2f rad/s, altura %s, %s",x.name,tilt[i],x.jerkAwake,x.twistAwake,Trace.spread(x.ride,x.ride2,x.awake),x.ship.isRemoved()?"sumiu":"no mar com "+(i<8?blocks(war.get(i))+" blocos":"ancora")); }
            for(var s:war) if(!s.ship.isRemoved()) { s.disband(); OpenSea.drop(s.ship); }
            for(var c:anchored) if(!c.ship.isRemoved()) OpenSea.drop(c.ship);
            leave(); SeaSwell.forget(l);
            test.succeed();
        });
    }
    /** Pairs that lie side by side on one rope, close enough to touch in their sleep, called up over and over. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="calma9",timeoutTicks=6000)
    public static void lado(GameTestHelper test) {
        if(skip(test,"lado") || !CALM) { if(!CALM) test.succeed(); return; }
        var l=test.getLevel();
        OpenSea.sea(l);
        var fleet=new ArrayList<CrewShip>(); var all=new ArrayList<Trace>(); var bad=new ArrayList<String>(); int[] slept={0};
        var pairs=List.of("tug","junk","cutter","fisher","thief","longship"); int[] apart={20,15,17};
        run(test,4000,t->{
            if(t==0) { for(int i=0;i<3;i++) for(int k=0;k<2;k++) { var s=parked(l,pairs.get(i*2+k),120+i*110,150+k*apart[i],90); fleet.add(s); all.add(new Trace(pairs.get(i*2+k),s.ship)); } join(test,230,75,190); }
            if(t==150) for(int i=0;i<3;i++) {
                double best=1e9; BlockPos from=null,to=null;
                for(var a:bollards(fleet.get(i*2))) for(var b:bollards(fleet.get(i*2+1))) { double d=post(fleet.get(i*2),a).distance(post(fleet.get(i*2+1),b)); if(d<best) { best=d; from=a; to=b; } }
                say("lado: par %d, cabo de %.1f blocos, %s",i,best,from!=null && CrewRig.moor(l,from,to)?"amarrado":"solto");
            }
            if(t>0) for(var x:all) x.at(l,t);
            if(t>=900 && t%500==400) for(int i=0;i<3;i++) {
                var a=fleet.get(i*2).ship; var b=fleet.get(i*2+1).ship;
                if(Probe.rest(a).equals("AWAKE")) continue;
                slept[0]++;
                var p=a.boundingBox(); var q=b.boundingBox();
                say("lado %d: par %d acorda, folga de %.2f blocos entre as caixas",t,i,Math.max(Math.max(p.minX()-q.maxX(),q.minX()-p.maxX()),Math.max(p.minZ()-q.maxZ(),q.minZ()-p.maxZ())));
                Probe.wake(a);
            }
            if(t<4000) return;
            for(var x:all) { say("lado: %s",x); if(x.jerkChange>1.2*Math.max(.8,x.jerkAwake)) bad.add(x.name+" deu tranco de "+x.jerkChange); if(!x.ship.isRemoved()) OpenSea.drop(x.ship); }
            if(slept[0]<6) bad.add("quase nao dormiram: "+slept[0]);
            leave();
            test.assertTrue(bad.isEmpty(),"lado: "+bad);
            test.succeed();
        });
    }
    private static Vector3d post(CrewShip s,BlockPos at) { return s.ship.logicalPose().transformPosition(new Vector3d(at.getX()+.5,at.getY()+.5,at.getZ()+.5)); }
    private static List<BlockPos> bollards(CrewShip s) {
        var out=new ArrayList<BlockPos>();
        for(var holder:s.ship.getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values()) if(CrewRig.free(be)) out.add(be.getBlockPos());
        return out;
    }

    /** Where every hull goes in the same water. The two runs are compared from outside. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="calma3",timeoutTicks=2000)
    public static void rota(GameTestHelper test) {
        if(skip(test,"rota")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        var all=new ArrayList<OpenSea.Craft>();
        double[] worst={0,0};
        int[] checked={0};
        // The waves follow the clock of the world, so both runs start at the same time.
        run(test,1500,late->{
            int t=(int)(l.getGameTime()-1700);
            if(t<0) return;
            if(t==0) { int i=0; for(var kind:List.of("jangada","tabua","bote","aberto","lajes","escadas","catamara","vidro","forro","pesado")) { all.add(OpenSea.launch(l,kind,new BlockPos(120+(i%5)*85,SEA+1,80+(i/5)*140),OpenSea.hull(kind))); i++; } }
            if(t==200) for(var c:all) dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(c.ship).addLinearAndAngularVelocity(new Vector3d(4,0,-3),new Vector3d(0,.6,0));
            if(t>0 && t%20==0) for(var c:all) { var p=c.at(); say("rota;%s;%d;%.4f;%.4f;%.4f;%.4f",c.name,t,p.x,p.y,p.z,c.up()); }
            if(CALM && t>20 && t%25==0) for(var c:all) { var g=Probe.gap(l,c.ship); if(g==null) continue; checked[0]++; worst[0]=Math.max(worst[0],g[0]); worst[1]=Math.max(worst[1],g[1]); if(g[0]>.02 || g[1]>.02) say("conta;%s;%d;%s",c.name,t,Arrays.toString(g)); }
            if(t!=900) return;
            if(CALM) say("conta: a forca difere ate %.5f e o momento ate %.5f da soma bloco a bloco, em %d contas",worst[0],worst[1],checked[0]);
            for(var c:all) OpenSea.drop(c.ship);
            test.assertTrue(!CALM || checked[0]>50,"poucas contas: "+checked[0]);
            test.assertTrue(worst[0]<.03 && worst[1]<.03,"a agua nao bate com a soma bloco a bloco");
            test.succeed();
        });
    }
    /** The server's own save, and a ship that leaves the world asleep and comes back. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="calma7",timeoutTicks=4000)
    public static void guardar(GameTestHelper test) {
        if(skip(test,"guardar")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        var fleet=new ArrayList<CrewShip>();
        var map=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(l).getHoldingChunkMap();
        double[] ms=new double[4]; int[] turns={0}; long[] last={0}; boolean[] done={false};
        UUID[] away=new UUID[1]; Vector3d from=new Vector3d();
        var bad=new ArrayList<String>();
        run(test,1700,t->{
            if(t==0) { for(int i=0;i<12;i++) fleet.add(parked(l,KINDS.get(i%10),60+(i%4)*110,45+(i/4)*75,90)); join(test,300,75,320); }
            if(t==600) { long begin=System.nanoTime(); l.getServer().saveEverything(true,true,true); ms[0]=(System.nanoTime()-begin)/1e6; }
            if(t==640) { long begin=System.nanoTime(); l.getServer().saveEverything(true,true,true); ms[0]=(System.nanoTime()-begin)/1e6; }
            if(t==700) { long begin=System.nanoTime(); l.getServer().saveEverything(true,false,false); ms[1]=(System.nanoTime()-begin)/1e6; }
            if(t>700 && !done[0]) {
                double step=(System.nanoTime()-last[0])/1e6; if(t>701) ms[2]=Math.max(ms[2],step);
                if(!CALM || !Probe.saving(l)) done[0]=true; else turns[0]++;
            }
            last[0]=System.nanoTime();
            if(t==800) {
                say("guardar: tudo de uma vez %.1f ms, salvamento automatico %.1f ms no tique dele e mais %d tiques, o pior com %.1f ms no total",ms[0],ms[1],turns[0],ms[2]);
                if(!done[0]) bad.add("nao terminou de salvar em 100 tiques");
                for(var s:fleet) {
                    var at=s.ship.getLastSerializationPointer();
                    if(at==null) { bad.add("navio sem lugar no disco"); continue; }
                    var data=map.getStorage().attemptLoadSubLevel(at.chunkPos(),at.local());
                    if(data==null || !data.uuid().equals(s.ship.getUniqueId())) bad.add("o disco tem outro navio no lugar");
                    var index=map.getStorage().attemptLoadHoldingChunk(at.chunkPos());
                    if(index==null || !index.getSubLevelPointers().contains(at.local())) bad.add("o navio nao esta na lista do chunk");
                }
            }
            if(t==900) {
                var s=fleet.get(4).ship; away[0]=s.getUniqueId(); from.set(s.logicalPose().position());
                say("guardar: sai do mundo %s com %d blocos",CALM?Probe.rest(s):"acordado",blocks(fleet.get(4)));
                map.moveToUnloaded(s,s.getLastSerializationPointer().chunkPos());
            }
            if(t==960 || t==1690) {
                var back=(dev.ryanhcode.sable.sublevel.ServerSubLevel)dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(l).getSubLevel(away[0]);
                if(back==null) { bad.add("o navio nao voltou"); return; }
                var p=back.logicalPose().position();
                say("guardar %d: voltou %s, a %.2f blocos de onde saiu, %.2f acima do mar",t,CALM?Probe.rest(back)+" ("+Probe.why(back)+")":"",p.distance(from),p.y-OpenSea.height(l,p.x,p.z));
                if(p.distance(from)>6) bad.add("voltou longe");
                if(t==1690) OpenSea.drop(back);
            }
            if(t<1700) return;
            for(var s:fleet) if(!s.ship.isRemoved() && !s.ship.getUniqueId().equals(away[0])) OpenSea.drop(s.ship);
            leave();
            test.assertTrue(bad.isEmpty(),"guardar: "+bad);
            test.succeed();
        });
    }
    /** The quick reading of terrain against Sable's own rule. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="calma4",timeoutTicks=400)
    public static void terreno(GameTestHelper test) {
        if(skip(test,"terreno") || !CALM) { if(!CALM) test.succeed(); return; }
        var l=test.getLevel();
        OpenSea.sea(l);
        var random=net.minecraft.util.RandomSource.create(5);
        var some=List.of(Blocks.STONE,Blocks.OAK_STAIRS,Blocks.KELP,Blocks.WATER,Blocks.AIR,Blocks.OAK_FENCE,Blocks.GLASS,Blocks.OAK_SLAB,Blocks.SEAGRASS,Blocks.TORCH,Blocks.LAVA,Blocks.MOVING_PISTON,Blocks.STONE,Blocks.DIRT);
        for(int i=0;i<30000;i++) l.setBlock(new BlockPos(16+random.nextInt(48),random.nextInt(70),16+random.nextInt(48)),some.get(random.nextInt(some.size())).defaultBlockState(),2|16);
        var said=Probe.scan(l,1,30);
        say("terreno: %s",said);
        if(CALM) { var boxes=Probe.boxes(); say("caixas: %s",boxes); if(boxes.contains("ERRO")) { test.fail(boxes); return; } }
        test.assertTrue(said.contains(" 0 blocos diferentes"),said);
        test.succeed();
    }
    private CalmariaTrials() {}
}
