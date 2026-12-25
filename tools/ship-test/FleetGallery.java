package com.toin.piratesableseas.crew;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.*;
import static com.toin.piratesableseas.crew.ShipGallery.*;

/** Cenas da frota de navios pequenos. */
final class FleetGallery {
    private static final Map<String,CrewShip> fleet=new LinkedHashMap<>();
    private FleetGallery() {}
    private static CrewShip of(String id) { return fleet.get(id); }

    static boolean scene(String name) {
        switch(name) {
            case "frota1" -> portraits("canoe","skiff","fisher","thief","courier");
            case "frota2" -> portraits("trader","cutter","healer","gunboat","fireship");
            case "frota3" -> portraits("hunter","bards","noel","smuggler");
            case "leva1" -> portraits("junk","galley","longship");
            case "leva2" -> portraits("schooner","dhow","galleon");
            case "leva3" -> portraits("tug","racer","solo","lightship");
            case "guarda" -> portraits("cutter");
            case "assalto" -> robbery("trader",false);
            case "abordagem" -> robbery("noel",true);
            case "festa" -> visit("bards",13_600,900,Items.AIR);
            case "correio" -> visit("courier",3500,700,Items.AIR);
            case "natal" -> visit("noel",12_900,700,Items.AIR);
            case "loja" -> visit("trader",3500,700,Items.AIR);
            case "cura" -> visit("healer",3500,900,Items.AIR);
            case "cacada" -> monster();
            case "brulote" -> fire();
            case "esquadra" -> parade();
            case "ancorado" -> anchored();
            case "conserto" -> repairs();
            case "esporao" -> clash("galley","merchant",66,16,0,-19,8,33,2,2,17,40,24);
            case "saque" -> clash("longship","trader",60,26,-60,-13,8,-15,2,2,3,60,20);
            case "mergulho" -> pearls();
            case "reboque" -> towed();
            case "regata" -> race();
            case "farol" -> night();
            default -> { return false; }
        }
        return true;
    }
    /** Four views of each, one at a time, crew at work. */
    private static void portraits(String... ids) {
        long t=200;
        for(var id:ids) {
            at(t,l->{ var old=List.copyOf(CrewFleet.of(l).ships()); for(var s:old) { s.disband(); s.ship.markRemoved(); }
                for(var m:l.getEntitiesOfClass(Mob.class,new AABB(sea).inflate(300))) m.discard(); });
            // A plot used again right away keeps the old picture on a slow client.
            t+=60;
            at(t,l->fleet.put(id,launch(l,id,0,0,-60)));
            double r=switch(id) { case "canoe" -> .5; case "skiff","gunboat" -> .58; case "fisher","fireship" -> .68; case "hunter","cutter","racer" -> .95; case "tug","solo" -> .8; case "junk","galley","longship","schooner","lightship" -> 1.12; case "galleon" -> 1.6; default -> .78; };
            look(t+1,()->of(id),21*r,8*r,9*r,0,3.2*r,0);
            shot(t+230,id+"-lado");
            look(t+232,()->of(id),-13*r,6*r,20*r,0,3*r,1);
            shot(t+262,id+"-proa");
            look(t+264,()->of(id),-9*r,10*r,-17*r,0,2*r,0);
            shot(t+294,id+"-popa");
            look(t+296,()->of(id),5*r,7.5*r,-7*r,-.5,1,2.5);
            shot(t+326,id+"-conves");
            t+=330;
        }
    }
    private static Vec3 spot;
    /** On top of the wheelhouse, with nothing in the way. */
    private static Vec3 roof(ServerLevel l,CrewShip on) {
        var box=on.ship.getPlot().getBoundingBox();
        var tops=new ArrayList<Vec3>();
        for(int x=box.minX();x<=box.maxX();x++) for(int z=box.minZ();z<=box.maxZ();z++) for(int y=on.anchor.getY()+5;y>on.anchor.getY()+1;y--) {
            var pos=new BlockPos(x,y,z);
            var shape=l.getBlockState(pos).getCollisionShape(l,pos);
            if(shape.isEmpty()) continue;
            if(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(pos).getBlock()).getPath().contains("mangrove")) tops.add(new Vec3(x+.5,y+shape.max(net.minecraft.core.Direction.Axis.Y),z+.5));
            break;
        }
        double mx=tops.stream().mapToDouble(v->v.x).average().orElse(on.anchor.getX()),mz=tops.stream().mapToDouble(v->v.z).average().orElse(on.anchor.getZ());
        say("telhado "+tops.size()+" blocos");
        return tops.stream().min(Comparator.comparingDouble(v->Math.hypot(v.x-mx,v.z-mz))).orElse(on.anchor.getCenter().add(0,4,0));
    }
    private static void aboard(ServerLevel l,CrewShip on) {
        var p=hero(l);
        var at=Sailor.world(on.ship,spot);
        p.teleportTo(l,at.x,at.y,at.z,p.getYRot(),0);
    }
    /** Thieves at a player's boat. */
    private static void robbery(String victim,boolean close) {
        at(200,l->{
            l.setDayTime(close?11_800:12_700);
            CrewConfig.witness.set(false);
            var shop=launch(l,victim,0,0,-60);
            fleet.put("loja",shop);
            for(var man:List.copyOf(shop.sailors)) man.mob.discard();
            shop.disband();
            for(var pos:Goods.holds(l,shop.ship)) Goods.stow(l,List.of(pos),new ItemStack(Items.DIAMOND_BLOCK,12));
            fleet.put("ladroes",launch(l,"thief",-34,40,-60));
        });
        look(201,()->of("ladroes"),-20,13,-14,3,2,2);
        // Over the thieves' shoulders, whichever side they came from.
        if(close) for(int t=300;t<1300;t++) at(t,l->{
            var from=of("ladroes");
            double h=from.heading(),fx=Seamanship.x(h),fz=Seamanship.z(h),dx=of("loja").position().x-from.position().x,dz=of("loja").position().z-from.position().z,far=Math.max(1,Math.hypot(dx,dz));
            double ahead=(dx*fx+dz*fz)/far,side=(-dx*fz+dz*fx)/far;
            // From behind, along the strip of water between the two hulls.
            eye=new Vec3(side*3.5,6.5,-17);
            aim=new Vec3(side*3.5,1.5,4);
        });
        for(int i=0;i<(close?60:34);i++) shot(close?520+i*12:300+i*30,"a"+(char)('a'+i/26)+(char)('a'+i%26));
        for(int i=0;i<20;i++) at(260+i*60,l->say("assalto "+of("ladroes").habits.values()+" "+ShipTrials.state(of("ladroes"))));
    }
    /** A friendly ship beside a player who stands on a boat of their own. */
    private static void visit(String id,int hour,int length,Item gift) {
        at(200,l->{
            l.setDayTime(hour);
            var home=launch(l,"fisher",0,0,-60);
            fleet.put("casa",home);
            spot=roof(l,home);
            for(var man:List.copyOf(home.sailors)) man.mob.discard();
            home.disband();
            fleet.put(id,launch(l,id,-50,52,-60));
            var p=hero(l);
            p.setGameMode(GameType.ADVENTURE);
            if(id.equals("healer")) {
                p.setHealth(5);
                var box=home.ship.getPlot().getBoundingBox();
                for(int z=box.minZ()+6;z<box.maxZ()-4;z+=3) com.toin.piratesableseas.hull.HullDamageManager.impact(l,new BlockPos(box.minX(),box.minY()+4,z),null,3,1);
            }
        });
        for(int t=202;t<260+length;t++) at(t,l->{
            var p=hero(l);
            aboard(l,of("casa"));
            var c=of(id).position();
            p.connection.teleport(p.getX(),p.getY(),p.getZ(),(float)Seamanship.heading(c.x-p.getX(),c.z-p.getZ()),(float)Math.clamp(Math.toDegrees(Math.atan2(p.getEyeY()-c.y-2.5,Math.hypot(c.x-p.getX(),c.z-p.getZ()))),-10,35));
        });
        for(int i=0;i<length/50;i++) shot(260+i*50,"a"+(char)('a'+i));
        for(int i=0;i<length/100;i++) at(262+i*100,l->say("visita "+id+" a "+(int)of(id).position().distanceTo(hero(l).position())+" vida "+hero(l).getHealth()+" "+ShipTrials.state(of(id))));
        // The same from outside.
        long t=260+length;
        at(t,l->{ hero(l).setGameMode(GameType.SPECTATOR); });
        look(t+1,()->of(id),-19,11,-15,4,2.5,2);
        for(int i=0;i<4;i++) shot(t+30+i*25,"b"+(char)('a'+i));
    }
    private static void monster() {
        at(200,l->{
            fleet.put("hunter",launch(l,"hunter",0,0,-60));
            var g=com.toin.piratesableseas.giants.Giants.spawn(l,com.toin.piratesableseas.giants.creature.Creatures.KRAKHUL,new Vec3(sea.getX()+60,55,sea.getZ()+20),0,true);
            say("cacada "+g);
        });
        look(201,()->of("hunter"),-22,14,-20,6,4,10);
        for(int i=0;i<24;i++) shot(260+i*45,"a"+(char)('a'+i));
        for(int i=0;i<14;i++) at(262+i*80,l->say("cacada "+ShipTrials.state(of("hunter"))+" alvo "+(of("hunter").quarry==null?"-":(int)of("hunter").quarry.range()+" "+of("hunter").quarry.body)));
    }
    private static void fire() {
        at(200,l->{
            l.setDayTime(12_900);
            fleet.put("alvo",launch(l,"merchant",66,26,-60));
            CrewFleet.command(of("alvo"),null);
            of("alvo").course(-60,.2,true);
            fleet.put("brulote",launch(l,"fireship",0,0,-90));
        });
        look(201,()->of("brulote"),-12,9,-18,0,2,8);
        for(int i=0;i<30;i++) shot(300+i*16,"a"+(char)('a'+i/26)+(char)('a'+i%26));
    }
    /** One goes for the other, seen from close to the first. */
    private static void clash(String id,String prey,double dx,double dz,float lie,double ex,double ey,double ez,double ax,double ay,double az,int shots,int every) {
        at(200,l->{
            l.setDayTime(3000);
            var other=launch(l,prey,dx,dz,lie);
            fleet.put("presa",other);
            CrewFleet.command(other,null);
            fleet.put(id,launch(l,id,0,0,-90));
        });
        for(int t=205;t<300+shots*every;t+=5) at(t,l->{ if(of("presa").active()) of("presa").course(lie,0,true); });
        look(201,()->of(id),ex,ey,ez,ax,ay,az);
        for(int i=0;i<shots;i++) shot(300+i*every,"a"+(char)('a'+i/26)+(char)('a'+i%26));
        for(int i=0;i<shots*every/60;i++) at(302+i*60,l->say("investida "+of(id).habits.values()+" a "+(int)of(id).position().distanceTo(of("presa").position())+" "+ShipTrials.state(of(id))));
    }
    /** The divers of the dhow from outside, then down where the pearls are. */
    private static void pearls() {
        at(200,l->{ l.setDayTime(5000); fleet.put("dhow",launch(l,"dhow",0,0,-60)); });
        look(201,()->of("dhow"),-13,7,-9,0,1,0);
        for(int i=0;i<20;i++) shot(500+i*20,"a"+(char)('a'+i));
        look(902,()->of("dhow"),-9,-6,-8,-3,-9,0);
        for(int i=0;i<30;i++) shot(930+i*20,"b"+(char)('a'+i/26)+(char)('a'+i%26));
        for(int i=0;i<16;i++) at(500+i*60,l->say("perola "+of("dhow").habits.values()+" embaixo "+of("dhow").sailors.stream().filter(Sailor::under).count()+" "+ShipTrials.state(of("dhow"))));
    }
    /** A boat of the player without a crew and with the canvas rolled up. */
    private static CrewShip home(ServerLevel l,String id,double dx,double dz) {
        var home=launch(l,id,dx,dz,-60);
        fleet.put("casa",home);
        for(var e:home.machines()) if(com.toin.piratesableseas.navigation.CrewRig.canvas(e)) com.toin.piratesableseas.navigation.CrewRig.set(e,0);
        spot=home.stations.stream().filter(x->x instanceof Station.Post || x instanceof Station.Wheel).findFirst().orElseThrow().stand;
        for(var man:List.copyOf(home.sailors)) man.mob.discard();
        home.disband();
        var p=hero(l);
        p.setGameMode(GameType.ADVENTURE);
        return home;
    }
    /** On deck by themselves, so the game knows which ship they stand on. Back there when a wave throws them off. */
    private static void keep(ServerLevel l,int tick) {
        if(tick<230 || tick%20==0 && Sailor.world(of("casa").ship,spot).distanceTo(hero(l).position())>5) aboard(l,of("casa"));
    }
    private static void ask(ServerLevel l,String id) {
        var s=of(id);
        var p=hero(l);
        var habit=s.habits.values().stream().filter(h->h instanceof Social).map(h->(Social)h).findFirst().orElseThrow();
        if(s.position().distanceTo(p.position())<26) habit.talk(s,s.sailors.getFirst().mob,p,net.minecraft.world.InteractionHand.MAIN_HAND);
    }
    private static void towed() {
        at(200,l->{
            l.setDayTime(10_800);
            var home=home(l,"fisher",0,0);
            var box=home.ship.getPlot().getBoundingBox();
            var map=new DeckMap(l);
            for(var at:BlockPos.betweenClosed(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY()-4,box.minZ()+4))
                if(l.isEmptyBlock(at) && l.getBlockState(at.below()).isSolid() && map.stands(at)) { l.setBlockAndUpdate(at.immutable(),com.toin.piratesableseas.navigation.Rig.BOLLARD.block.get().defaultBlockState()); break; }
            hero(l).setRespawnPosition(l.dimension(),BlockPos.containing(sea.getX()+600,64,sea.getZ()),0,true,false);
            for(int z=box.minZ()+6;z<box.maxZ()-4;z+=4) com.toin.piratesableseas.hull.HullDamageManager.impact(l,new BlockPos(box.minX(),box.minY()+4,z),null,3,1);
            fleet.put("tug",launch(l,"tug",-44,30,-60));
        });
        for(int t=202;t<3000;t++) { int tick=t; at(t,l->{ keep(l,tick); if(tick%40==0 && !of("tug").tow) ask(l,"tug"); }); }
        look(201,()->of("tug"),-17,9,-19,3,2,-4);
        for(int i=0;i<44;i++) shot(500+i*50,"a"+(char)('a'+i/26)+(char)('a'+i%26));
        for(int i=0;i<24;i++) at(502+i*100,l->say("reboque "+of("tug").habits.values()+" a "+(int)of("tug").position().distanceTo(hero(l).position())+" "+ShipTrials.state(of("tug"))));
    }
    private static void race() {
        at(200,l->{
            l.setDayTime(3500);
            home(l,"skiff",0,0);
            fleet.put("racer",launch(l,"racer",-40,34,-60));
        });
        for(int t=202;t<1700;t++) { int tick=t; at(t,l->{ keep(l,tick); if(tick>700 && tick%40==0) ask(l,"racer"); }); }
        look(201,()->of("racer"),-15,7,-15,1,3,3);
        for(int i=0;i<40;i++) shot(420+i*30,"a"+(char)('a'+i/26)+(char)('a'+i%26));
        for(int i=0;i<14;i++) at(422+i*80,l->say("regata "+Social.under(hero(l))+" "+of("racer").habits.values()+" a "+(int)of("racer").position().distanceTo(hero(l).position())+" "+ShipTrials.state(of("racer"))));
    }
    /** The light at sea after sunset. */
    private static void night() {
        at(200,l->{ l.setDayTime(12_700); fleet.put("lightship",launch(l,"lightship",0,0,-60)); });
        look(201,()->of("lightship"),23,7,15,0,6,0);
        for(int i=0;i<8;i++) shot(420+i*40,"a"+(char)('a'+i));
        at(760,l->l.setDayTime(14_500));
        for(int i=0;i<12;i++) shot(800+i*20,"b"+(char)('a'+i));
        look(1045,()->of("lightship"),-8,8,14,0,7,-4);
        for(int i=0;i<8;i++) shot(1080+i*20,"c"+(char)('a'+i));
        for(int i=0;i<8;i++) at(422+i*100,l->say("farol "+of("lightship").habits.values()+" "+ShipTrials.state(of("lightship"))));
    }
    /** All of them in one picture. */
    private static void parade() {
        String[] ids={"hunter","cutter","trader","thief","healer","bards","noel","courier","fisher","gunboat","fireship","skiff","canoe"};
        at(200,l->{
            for(int i=0;i<ids.length;i++) {
                int row=i/5,col=i%5;
                var s=launch(l,ids[i],(col-2)*17+row*5,row*29-26,0);
                CrewFleet.command(s,null);
                s.mood(com.toin.piratesableseas.api.crew.CrewedShip.Mood.MANUAL);
                s.course(0,.12,false);
                fleet.put(ids[i],s);
            }
        });
        // The sea bed takes a while to load on a slow machine.
        look(201,()->of("bards"),-34,17,-46,2,0,6);
        shot(1300,"a");
        look(1302,()->of("bards"),38,15,44,-4,0,-4);
        shot(1360,"b");
        look(1362,()->of("bards"),-52,12,4,0,1,2);
        shot(1420,"c");
        at(1422,l->l.setDayTime(12_600));
        look(1423,()->of("bards"),-30,11,-44,6,2,10);
        shot(1500,"d");
    }
    /** Dusk, the anchor goes down and the candles come on. In the morning two hands walk it home. The others ride out the same waves. */
    private static void anchored() {
        var low=new TreeMap<String,Double>();
        at(200,l->{
            l.setDayTime(12_400);
            fleet.put("bards",launch(l,"bards",0,0,-60));
            fleet.put("fisher",launch(l,"fisher",56,10,-60));
            fleet.put("cutter",launch(l,"cutter",-20,70,-60));
            fleet.put("healer",launch(l,"healer",-60,10,-60));
            fleet.put("courier",launch(l,"courier",46,70,-60));
        });
        look(201,()->of("bards"),-9,7,17,0,2.5,4);
        at(260,l->l.setDayTime(13_050));
        for(int i=0;i<16;i++) shot(300+i*25,"a"+(char)('a'+i));
        look(702,()->of("bards"),-4,6.5,-9,0,1.2,1);
        for(int i=0;i<4;i++) shot(730+i*25,"b"+(char)('a'+i));
        at(832,l->l.setDayTime(100));
        look(833,()->of("bards"),-4.5,5.5,1,0,1,7);
        for(int i=0;i<24;i++) shot(850+i*20,"c"+(char)('a'+i));
        for(int t=262;t<1500;t+=5) at(t,l->fleet.forEach((id,s)->low.merge(id,ShipTrials.upright(s),Math::min)));
        for(int i=0;i<30;i++) at(263+i*40,l->{
            fleet.forEach((id,s)->say("ancorado "+id+" "+s.stations.stream().filter(x->x instanceof Station.Capstan).map(x->((com.toin.piratesableseas.anchor.AnchorBlockEntity)l.getBlockEntity(x.pos)).getAnchorState()+(x.worker!=null?"+":"")).toList()+" "+ShipTrials.state(s)));
            say("ancorado pior prumo "+low);
        });
    }
    /** A piece of the side shot away, a yard gone and fire on deck, and what they do about it. */
    private static void repairs() {
        at(200,l->{
            l.setDayTime(3500);
            fleet.put("cutter",launch(l,"cutter",0,0,-60));
        });
        look(201,()->of("cutter"),11,8,-4,0,2,-1);
        // The slow client needs the whole ship on screen before anything happens to it.
        at(430,l->{
            var s=of("cutter");
            var box=s.ship.getPlot().getBoundingBox();
            var deck=BlockPos.containing(s.stations.stream().filter(x->x instanceof Station.Post).findFirst().orElseThrow().stand);
            int rail=0,lit=0;
            for(int z=box.minZ()+12;z<box.maxZ()-3;z++) for(int y=1;y>=-1;y--) {
                var at=new BlockPos(s.anchor.getX(),deck.getY()+y,z);
                for(int x=box.maxX();x>s.anchor.getX();x--) if(!l.isEmptyBlock(at.offset(x-at.getX(),0,0))) {
                    var hit=new BlockPos(x,at.getY(),z);
                    var id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(hit).getBlock()).getPath();
                    if(rail<16 && (id.contains("birch") || id.contains("warped"))) { l.destroyBlock(hit,false); rail++; }
                    break;
                }
            }
            for(var at:BlockPos.betweenClosed(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ()))
                if(l.getBlockEntity(at)!=null && com.toin.piratesableseas.navigation.CrewRig.canvas(l.getBlockEntity(at))) { l.destroyBlock(at.immutable(),false); break; }
            for(var st:s.stations) if(st instanceof Station.Post && lit<3) for(var at:BlockPos.betweenClosed(BlockPos.containing(st.stand).offset(-1,0,-1),BlockPos.containing(st.stand).offset(1,0,1)))
                if(lit<3 && l.isEmptyBlock(at) && l.getBlockState(at.below()).isSolid()) { l.setBlockAndUpdate(at.immutable(),net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState()); lit++; }
            say("conserto borda "+rail+" fogo "+lit);
        });
        for(int i=0;i<44;i++) shot(424+i*25,"a"+(char)('a'+i/26)+(char)('a'+i%26));
        for(int i=0;i<27;i++) at(434+i*40,l->say("conserto "+of("cutter").stations.stream().filter(x->x instanceof Station.Errand).map(Object::toString).toList()+" "+of("cutter").house+" "+ShipTrials.state(of("cutter"))));
    }
}
