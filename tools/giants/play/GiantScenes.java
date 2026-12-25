package com.toin.piratesableseas.giants;

import static com.toin.piratesableseas.giants.GiantGallery.*;

import com.toin.piratesableseas.giants.body.Shape;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.*;

/** O que cada cena faz. */
final class GiantScenes {
    private GiantScenes() {}
    static void write(String scene) {
        if(scene.startsWith("retrato_")) { portrait(scene.substring(8)); return; }
        if(scene.startsWith("andar_")) { walk(scene.substring(6)); return; }
        if(scene.startsWith("luta_")) { fight(scene.substring(5)); return; }
        if(scene.equals("barriga")) { belly(); return; }
        if(scene.equals("rede")) { lan(); return; }
        if(scene.startsWith("tripulado_")) { crewed(scene.substring(10)); return; }
        if(scene.equals("peso")) { weight(); return; }
        if(scene.equals("segredos")) { secrets(); return; }
        if(scene.equals("bichos")) { animals(); return; }
        if(scene.equals("trofeus")) { trophies(); return; }
        if(scene.equals("sozinho")) { alone(); return; }
        if(scene.equals("memoria")) { memory(); return; }
        if(scene.equals("tripulantes")) { hands(); return; }
        if(scene.equals("abordagem")) { boarding(); return; }
        if(scene.equals("estrelas")) { stars(); return; }
        if(scene.startsWith("evento_")) { event(scene.substring(7)); return; }
        if(scene.startsWith("agua_")) { WaterScenes.write(scene.substring(5)); return; }
        if(scene.startsWith("encontro_")) { JointScenes.write(scene.substring(9)); return; }
        say("FAIL cena desconhecida "+scene);
    }
    /** Every act, seen from a good place. */
    private static void portrait(String name) {
        // Some only make sense in the dark, or under a storm.
        if(List.of("breu","candeeiro","comelua","medusa").contains(name)) at(20,l->l.setDayTime(13150));
        if(name.equals("raijura")) at(20,l->l.setWeatherParameters(0,24000,true,true));
        at(140,l->{ launch(l,name,0,0,-60); g.puppet=true; g.swim(-60,.1,Double.NaN); });
        double r=Kind.get(name).room();
        look(141,by(r*1.1,r*.32,r*.5),by(0,-2,0));
        shot(260,"nadando");
        look(262,by(r*.9,-9,r*.75),by(0,-7,0));
        shot(300,"embaixo");
        look(302,by(r*.5,r*.9,-r*.6),by(0,-2,0));
        shot(330,"alto");
        look(332,by(r*.95,r*.25,r*1.0),by(0,4,0));
        int t=340;
        int[][] acts=switch(name) {
            case "baleia" -> new int[][]{{1,44},{3,60},{4,46},{5,30},{5,44}};
            case "tamarutaca" -> new int[][]{{1,26},{2,17},{3,46},{3,53},{4,40}};
            case "boiuna" -> new int[][]{{1,34},{3,50},{2,20},{2,31}};
            case "krakhul" -> new int[][]{{1,60},{2,22},{2,33},{4,70},{7,30},{6,40}};
            case "bernardo" -> new int[][]{{1,40},{2,22},{2,30},{3,40},{6,17}};
            case "breu" -> new int[][]{{2,60},{4,26},{4,31},{3,46},{6,32}};
            case "raijura" -> new int[][]{{1,40},{6,26},{3,36}};
            case "candeeiro" -> new int[][]{{1,60},{2,24},{3,20},{4,21}};
            case "sorvedouro" -> new int[][]{{1,80},{2,40},{3,30}};
            case "cipactra" -> new int[][]{{1,13},{1,21},{2,34},{3,27},{5,40}};
            case "carranca" -> new int[][]{{1,40},{4,44},{2,24},{2,31},{7,60}};
            case "comelua" -> new int[][]{{1,40},{2,80},{3,70},{5,27}};
            case "tartaruga" -> new int[][]{{1,60},{2,30},{5,30}};
            case "arraia" -> new int[][]{{1,30},{2,40}};
            case "tubarao" -> new int[][]{{1,60},{2,30}};
            case "peixelua" -> new int[][]{{1,90},{2,14}};
            case "baiacu" -> new int[][]{{1,70},{3,12}};
            case "medusa" -> new int[][]{{1,40}};
            case "nautilo" -> new int[][]{{2,40},{1,30}};
            case "cavalo" -> new int[][]{{1,48},{2,60},{3,18}};
            default -> new int[][]{{1,30},{2,30},{3,30},{4,30},{5,30}};
        };
        for(var a:acts) {
            at(t,l->{ var p=hero(l); g.aim(new Vec3(g.getX()-Math.sin(Math.toRadians(g.m.yaw))*30,64,g.getZ()+Math.cos(Math.toRadians(g.m.yaw))*30)); g.act(a[0]); });
            shot(t+a[1],"ato"+a[0]+"_"+a[1]);
            t+=a[1]+30;
        }
        at(t,l->{ g.setHealth(.5f); g.die(g.damageSources().generic()); });
        look(t+1,by(r*.8,r*.3,r*.3),by(0,0,0));
        shot(t+130,"carcaca");
        at(t+132,l->{ for(int c=0;c<g.body.cuts;c+=2) bare(l,c); });
        shot(t+150,"ossos");
        at(t+160,l->{});
    }
    private static void bare(ServerLevel l,int cut) {
        for(var h:g.body.hunks) if(h.cut==cut && !h.bone()) { for(int i=0;i<12 && (g.flensed()&1L<<cut)==0;i++) g.struck(h.index,new Vec3(g.solid.middle(h.index)[0],g.solid.middle(h.index)[1],g.solid.middle(h.index)[2]),g.damageSources().generic(),4); return; }
    }

    /** One event around a ship with somebody aboard. The first pictures are what the player sees, the last ones are from outside. */
    private static void event(String name) {
        at(20,l->{
            l.setDayTime(switch(name) { case "navio_fantasma","mar_de_leite","lanternas" -> 15500; case "fogo_de_santelmo" -> 14500; case "sereias" -> 12700; default -> 4000; });
            if(List.of("granizo","fogo_de_santelmo","tromba_dagua").contains(name)) l.setWeatherParameters(0,24000,true,false);
        });
        at(140,l->notes.put("ship",ship(l,"merchant",0,0,-60)));
        at(190,l->{ for(var e:l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,hull().inflate(6),e->!(e instanceof Giant))) e.discard(); });
        at(200,l->{ aboard(l); hero(l).setInvulnerable(true); });
        at(232,l->{
            notes.put("blocks",blocks(l));
            notes.put("flood",flood(l));
            var e=com.toin.piratesableseas.giants.event.SeaEvents.start(l,name,hero(l),false);
            check("começou",e!=null,name);
            if(e!=null) notes.put("event",e);
            for(var x:Giants.in(l)) if(!x.carcass()) g=x;
        });
        if(!List.of("erupcao","naufrago","cardume_dourado","lanternas","fogo_de_santelmo","sombra").contains(name)) at(234,l->bot=GiantScenes::watcher);
        int[] when=switch(name) {
            case "onda_gigante" -> new int[]{60,140,190,215,235,250,265,290,340,420};
            case "navio_fantasma" -> new int[]{40,80,120,200,300,420,560,720,860,1200};
            case "erupcao" -> new int[]{120,232,250,275,340,440,560,800,1100,1400};
            case "sombra" -> new int[]{100,250,350,420,470,540,640};
            case "sereias" -> new int[]{100,150,330,560,790,1020};
            case "tromba_dagua" -> new int[]{150,260,380,500,640,800,960};
            default -> new int[]{60,140,240,360,520,700,900};
        };
        for(int i=0;i<when.length;i++) shot(232+when[i],String.format("dentro%02d_%d",i,when[i]));
        // Some are better seen from a gull's place.
        if(List.of("erupcao","naufrago","cardume_dourado","lanternas","fogo_de_santelmo","sombra").contains(name)) look(236,()->{
            double[] o=switch(name) { case "erupcao" -> new double[]{44,13}; case "naufrago" -> new double[]{15,6}; case "cardume_dourado" -> new double[]{17,8}; case "lanternas" -> new double[]{20,7}; case "sombra" -> new double[]{40,46}; default -> new double[]{26,20}; };
            double t=(l0()-begun)*.004;
            var c=name.equals("sombra") && g!=null?g.position():name.equals("lanternas")?new Vec3(sea.getX(),64,sea.getZ()):centre(name);
            return new Vec3(c.x+Math.cos(t)*o[0],sea.getY()+o[1],c.z+Math.sin(t)*o[0]);
        },()->name.equals("sombra") && g!=null?g.position():name.equals("lanternas")?new Vec3(sea.getX(),64,sea.getZ()):name.equals("fogo_de_santelmo")?centre(name).add(0,13,0):centre(name).add(0,1.5,0));
        int last=232+when[when.length-1];
        // The noisy half of the Shadow, and the lamps of the ghost ship.
        if(name.equals("sereias")) at(232+300,l->hero(l).getInventory().add(new ItemStack(Items.HONEYCOMB,4)));
        if(name.equals("sombra")) { at(232+430,l->{ if(g instanceof com.toin.piratesableseas.giants.creature.Sombra x) x.noise=100; }); }
        every(240,last,1,l->{
            long t=l.getGameTime()-begun;
            var e=(com.toin.piratesableseas.giants.event.SeaEvent)notes.get("event");
            if(e!=null && t%60==0) say("evento "+e.age()+" a "+(int)e.centre().distanceTo(hero(l).position())+" blocos, custo "+Math.round(com.toin.piratesableseas.giants.event.SeaEvents.cost)+"us, tick "+String.format(Locale.ROOT,"%.1f",l.getServer().getAverageTickTimeNanos()/1e6)+"ms, navio y "+String.format(Locale.ROOT,"%.1f",vessel().logicalPose().position().y())+" blocos "+blocks(l)+" água "+flood(l)+" mobs "+l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,hull().inflate(90),q->!(q instanceof Giant)).size()+" jogador "+hero(l).blockPosition().toShortString()+(hero(l).isInWater()?" na água":""));
            // Straight through the ship and whoever is on her, who has to stay on her.
            if(name.equals("navio_fantasma") && bot!=null && g!=null && g.act()==com.toin.piratesableseas.giants.anim.ShipAnim.PASS && g.getBoundingBox().deflate(2,4,2).contains(hero(l).position())) notes.merge(Ships.under(hero(l))==null?"perdido":"firme",1,(a,b)->(int)a+(int)b);
            if(bot!=null && hero(l).isInWater() && ++wet>80) { wet=0; aboard(l); }
        });
        if(name.equals("navio_fantasma")) { at(last+5,l->check("atravessa sem derrubar",(int)notes.getOrDefault("firme",0)>0 && (int)notes.getOrDefault("perdido",0)==0,notes.get("firme")+" ticks dentro dele, "+notes.get("perdido")+" fora do navio")); lamps(last+10); }
        // From outside
        int out=last+(name.equals("navio_fantasma")?520:10);
        look(out,()->far(name,1),()->centre(name));
        shot(out+30,"fora0");
        look(out+32,()->far(name,2),()->centre(name));
        shot(out+60,"fora1");
        at(out+62,l->say("no fim: blocos "+notes.get("blocks")+" -> "+blocks(l)+", água "+notes.get("flood")+" -> "+flood(l)));
        at(out+70,l->{});
    }
    private static ServerLevel server() { return Minecraft.getInstance().getSingleplayerServer().overworld(); }
    private static long l0() { return server().getGameTime(); }
    private static Vec3 centre(String name) { var e=(com.toin.piratesableseas.giants.event.SeaEvent)notes.get("event"); var c=e==null?new Vec3(sea.getX(),64,sea.getZ()):e.centre(); return name.equals("tromba_dagua")?c.add(0,40,0):c.add(0,6,0); }
    private static Vec3 far(String name,int side) { var c=centre(name); double r=name.equals("tromba_dagua")?120:name.equals("navio_fantasma")?55:70,a=side*1.9; return new Vec3(c.x+Math.cos(a)*r,sea.getY()+(side==1?14:30),c.z+Math.sin(a)*r); }
    private static dev.ryanhcode.sable.sublevel.ServerSubLevel vessel() { return (dev.ryanhcode.sable.sublevel.ServerSubLevel)notes.get("ship"); }
    private static AABB hull() { var b=vessel().boundingBox(); return new AABB(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()); }
    private static int blocks(ServerLevel l) {
        var b=vessel().getPlot().getBoundingBox();
        int n=0;
        for(var p:net.minecraft.core.BlockPos.betweenClosed(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ())) if(!l.getBlockState(p).isAir()) n++;
        return n;
    }
    private static String flood(ServerLevel l) { var h=com.toin.piratesableseas.flood.ShipFloodManager.status(l,vessel().getUniqueId().toString()); return h==null || h.interiorCells()==0?"?":String.format(Locale.ROOT,"%.2f",h.volume()/h.interiorCells()); }
    /** The screen shows a charging ship several blocks behind where the server has it, so a jump by the server's numbers can land in the sea. */
    private static void again(ServerLevel l) {
        if(Footing.under!=null && hero(l).getY()>g.sea()+3) return;
        play(l,waist(),GameType.SURVIVAL);
        hero(l).setInvulnerable(true);
    }
    /** The crew holds still while the deck is on trial: shoving a hero who never moves over the rail is their right, and another matter. */
    private static void still(ServerLevel l,boolean on) {
        for(var x:l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,g.getBoundingBox().inflate(50),q->q.getTags().contains("sableseas_ghost"))) x.setNoAi(on);
    }
    /** The open deck between the masts: as far from every rail as it gets. */
    private static Vec3 waist() {
        double a=Math.toRadians(g.m.yaw),x=g.getX()-Math.sin(a)*3,z=g.getZ()+Math.cos(a)*3;
        double top=g.solid.top(x-.3,z-.3,x+.3,z+.3,g.getY()+4,g.getY()+8.5,null);
        return new Vec3(x,(top<0?g.getY()+7.5:top)+.2,z);
    }
    /** Where the player stands on the ship as the screen shows both: blocks towards the bow, to the side and up. */
    private static void footprint(ServerLevel l) {
        var me=Minecraft.getInstance().player;
        var c=me==null || me.level()==null?null:Giants.in(me.level()).stream().filter(x->x.getId()==g.getId()).findFirst().orElse(null);
        if(c==null) return;
        double a=Math.toRadians(c.m.yaw),x=me.getX()-c.getX(),z=me.getZ()-c.getZ();
        var here=new Vec3(-Math.sin(a)*x+Math.cos(a)*z,0,Math.cos(a)*x+Math.sin(a)*z);
        notes.putIfAbsent("step",here);
        notes.put("slip",here.distanceTo((Vec3)notes.get("step")));
        say(String.format(Locale.ROOT,"pegada %d proa %.1f lado %.1f alto %.1f peça %d dono %b chão %b ato %d vel %.2f passageiro %b",l.getGameTime()-begun,-Math.sin(a)*x+Math.cos(a)*z,Math.cos(a)*x+Math.sin(a)*z,me.getY()-c.getY(),Footing.piece,Footing.under!=null,me.onGround(),g.act(),g.m.speed,g.riders().contains(hero(l))));
    }
    /** Aboard the ghost six times over, while it lies in wait and while it charges through the ship. */
    private static void boarding() {
        event("navio_fantasma");
        cut(450);
        for(int k=0;k<6;k++) {
            final int n=k,t=480+k*190;
            at(t-60,l->{ bot=null; if(n%2==0) g.act(com.toin.piratesableseas.giants.anim.ShipAnim.PASS); });
            at(t,l->{
                notes.put("on",0); notes.put("off",0);
                play(l,waist(),GameType.SURVIVAL);
                hero(l).setInvulnerable(true);
            });
            at(t+29,l->still(l,true));
            at(t+30,l->{ notes.remove("step"); });
            every(t+31,t+150,3,GiantScenes::footprint);
            at(t+152,l->{ still(l,false); check("não escorrega no convés",(double)notes.getOrDefault("slip",99.)<2.2,String.format(Locale.ROOT,"%.1f blocos",notes.getOrDefault("slip",99.))); });
            at(t+8,GiantScenes::again);
            at(t+16,GiantScenes::again);
            every(t+20,t+150,1,l->notes.merge(Footing.aboard(g.solid,hero(l).getBoundingBox())?"on":"off",1,(a,b)->(int)a+(int)b));
            shot(t+30,"abordo"+k+"a"); shot(t+80,"abordo"+k+"b");
            at(t+151,l->check("de pé no navio fantasma, "+(n%2==0?"em investida":"à espreita"),(int)notes.get("on")>120,notes.get("on")+" ticks em cima, "+notes.get("off")+" fora"));
        }
    }
    /** Goes aboard the ghost and puts its lamps out. */
    private static void lamps(int t) {
        at(t,l->{
            var s=g.solid;
            var c=g.at("deck");
            double top=s.top(c.x-.3,c.z-.3,c.x+.3,c.z+.3,g.getY()+4,g.getY()+9,null);
            say("convés do fantasma a "+(top-g.getY())+" da linha d'água; tripulação "+l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,g.getBoundingBox().inflate(50),q->q.getTags().contains("sableseas_ghost")).stream().map(q->q.getType().toShortString()).toList());
            bot=null;
            play(l,waist(),GameType.SURVIVAL);
            hero(l).setInvulnerable(true);
        });
        at(t+8,GiantScenes::again);
        at(t+16,GiantScenes::again);
        at(t+29,l->still(l,true));
        at(t+30,l->{ notes.remove("step"); });
        every(t+31,t+140,3,GiantScenes::footprint);
        at(t+141,l->{ still(l,false); check("não escorrega no convés",(double)notes.getOrDefault("slip",99.)<2.2,String.format(Locale.ROOT,"%.1f blocos",notes.getOrDefault("slip",99.))); });
        at(t+2,l->Minecraft.getInstance().execute(()->Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON)));
        for(int i=1;i<=4;i++) shot(t+i*30,"abordo"+i);
        every(t+25,t+140,1,l->notes.merge(Footing.aboard(g.solid,hero(l).getBoundingBox())?"on":"off",1,(a,b)->(int)a+(int)b));
        at(t+141,l->check("de pé no navio fantasma",(int)notes.getOrDefault("on",0)>95,notes.get("on")+" ticks em cima, "+notes.get("off")+" fora"));
        for(int i=0;i<3;i++) { final int k=i; at(t+150+i*60,l->{ for(int j=0;j<6;j++) { var p=g.at("lamp"+k); Strike.hit(g,p,l.damageSources().playerAttack(hero(l)),9); } say("lanterna "+k+" ato "+g.act()); }); }
        shot(t+176,"lanterna");
        shot(t+330,"sumindo");
        at(t+480,l->check("foi embora",g.isRemoved(),"ato "+g.act()+" itens "+l.getEntitiesOfClass(ItemEntity.class,hero(l).getBoundingBox().inflate(80)).size()));
    }
    /** A manned pirate, a manned merchant and a monster between them. Nobody but the creatures plays. */
    private static int shots;
    private static void crewed(String name) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((com.toin.piratesableseas.api.crew.CrewedShipEvent.Fire e)->{ shots++; });
        at(140,l->{
            for(var id:List.of("corsair","merchant")) {
                var at=new Vec3(sea.getX()+(id.equals("corsair")?-34:40),63,sea.getZ());
                notes.put(id,com.toin.piratesableseas.api.crew.SeaCrewApi.spawn(l,net.minecraft.resources.ResourceLocation.parse("sableseas:"+id),at,20).orElseThrow());
            }
        });
        at(200,l->{
            launch(l,name,0,26,120);
            var c=(com.toin.piratesableseas.api.crew.CrewedShip)notes.get("corsair");
            notes.put("ship",c.ship());
            notes.put("blocks",blocks(l));
            // The hero hangs under a kite over the pirate's masts: bait, and out of reach of most things.
            play(l,c.position().add(0,16,0),GameType.SURVIVAL);
            hero(l).setInvulnerable(true);
            hero(l).setNoGravity(true);
        });
        every(204,2000,1,l->{
            var c=(com.toin.piratesableseas.api.crew.CrewedShip)notes.get("corsair");
            var m=(com.toin.piratesableseas.api.crew.CrewedShip)notes.get("merchant");
            var p=hero(l);
            if(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL && l.getGameTime()%2==0) { var q=c.position().add(0,16,0); p.teleportTo(l,q.x,q.y,q.z,(float)Math.toDegrees(Math.atan2(-(g.getX()-q.x),g.getZ()-q.z)),35); }
            float life=g.getHealth();
            if(lifeBefore>=0 && life<lifeBefore-.01) { darts++; wounds+=lifeBefore-life; }
            lifeBefore=life;
            if((l.getGameTime()-begun)%60==0) say("pirata "+c.mood()+" alvo "+c.target().map(e->e.getType().toShortString()).orElse("-")+" gente "+c.crew().size()+" água "+String.format(Locale.ROOT,"%.2f",c.flooding())+" | mercador "+m.mood()+" gente "+m.crew().size()
                    +" | "+name+" ato "+g.act()+" vida "+Math.round(g.getHealth())+" acertos "+darts+" dano "+Math.round(wounds)+" a "+(int)g.distanceToSqr(c.position())+" tick "+String.format(Locale.ROOT,"%.1f",l.getServer().getAverageTickTimeNanos()/1e6));
        });
        for(int i=0;i<14;i++) shot(330+i*70L,String.format("alto%02d",i));
        at(1400,l->hero(l).setNoGravity(false));
        look(1401,()->g.position().add(46,20,34),()->g.position().add(-8,2,0));
        for(int i=0;i<8;i++) shot(1440+i*70L,String.format("lado%02d",i));
        at(2010,l->{ var c=(com.toin.piratesableseas.api.crew.CrewedShip)notes.get("corsair"); check("tripulação acertou o monstro",darts>0,shots+" tiros, "+darts+" acertos, "+wounds+" de dano; blocos do pirata "+notes.get("blocks")+" -> "+(c.ship().isRemoved()?0:blocks(l))+", vivos a bordo "+c.crew().size()); });
        at(2015,l->{});
    }
    /** What everything costs together: every living giant, then every carcass, then the events one by one. */
    private static void weight() {
        look(141,()->new Vec3(sea.getX(),98,sea.getZ()-94),()->new Vec3(sea.getX(),60,sea.getZ()-14));
        every(150,3000,100,l->say("peso: gigantes "+Giants.in(l).size()+" custo "+Math.round(Giants.cost)+"us eventos "+Math.round(com.toin.piratesableseas.giants.event.SeaEvents.cost)+"us tick "+String.format(Locale.ROOT,"%.2f",l.getServer().getAverageTickTimeNanos()/1e6)+"ms fps "+Minecraft.getInstance().getFps()+" desenho "+com.toin.piratesableseas.client.giants.GiantRenderer.spent/1000+"us vertices "+com.toin.piratesableseas.client.giants.GiantRenderer.drawn));
        int n=0;
        for(var kind:Kind.all()) {
            if(kind.weight()<=0) continue;
            final int k=n++;
            at(300+k*30,l->launch(l,kind.name(),(k%5-2)*46,(k/5-1.2)*44,k*47));
        }
        final int all=n;
        shot(300+n*30+300,"todos");
        at(300+n*30+320,l->{ say("todos vivos: "+Giants.in(l).size()+" de "+all); for(var x:List.copyOf(Giants.in(l))) { x.setHealth(.5f); x.die(x.damageSources().generic()); } });
        shot(300+n*30+620,"carcacas");
        at(300+n*30+640,l->{ for(var x:List.copyOf(Giants.in(l))) x.discard(); });
        int t=300+n*30+760;
        for(var e:com.toin.piratesableseas.giants.event.SeaEvents.types()) {
            final int at0=t;
            at(at0,l->{ hero(l).teleportTo(l,sea.getX(),70,sea.getZ(),0,10); com.toin.piratesableseas.giants.event.SeaEvents.start(l,e.name(),hero(l),false); });
            at(at0+90,l->say("evento "+e.name()+" custo "+Math.round(com.toin.piratesableseas.giants.event.SeaEvents.cost)+"us gigantes "+Math.round(Giants.cost)+"us tick "+String.format(Locale.ROOT,"%.2f",l.getServer().getAverageTickTimeNanos()/1e6)));
            at(at0+92,l->{ com.toin.piratesableseas.giants.event.SeaEvents.stop(l); for(var x:List.copyOf(Giants.in(l))) x.discard(); });
            t+=110;
        }
        at(t+20,l->{});
    }
    /** The world opens to the network and a second player rides, fights, carves, is swallowed and lives through the events. */
    private static void lan() {
        at(100,l->{
            var server=l.getServer();
            server.setUsesAuthentication(false);
            say("rede aberta "+server.publishServer(GameType.CREATIVE,true,25599));
            try { java.nio.file.Files.writeString(java.nio.file.Path.of(System.getProperty("sableseas.lan"),"open"),"25599"); } catch(java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        });
        every(200,14000,1,l->{
            var other=l.getServer().getPlayerList().getPlayerByName("Marujo");
            if(other==null) { if(joined>0) { say("FAIL o convidado saiu com "+joined+" ticks"); done(); } return; }
            if(joined++==0) { say("convidado chegou"); other.setGameMode(GameType.CREATIVE); other.setInvulnerable(true); }
            int j=joined;
            if(j%20==0 && g!=null && !g.isRemoved()) System.out.println(String.format(Locale.ROOT,"REDE dono t=%d %s ato %d vida %.0f pos %.2f %.2f %.2f rumo %.1f convidado %.2f %.2f %.2f no corpo %b dim %s",l.getGameTime(),g.kind.name(),g.act(),g.getHealth(),g.getX(),g.getY(),g.getZ(),g.m.yaw,other.getX(),other.getY(),other.getZ(),
                    g.solid!=null && Footing.under(g.solid,other.getBoundingBox())>=0,other.level().dimension().location()));
            if(j==4) other.teleportTo(l,sea.getX()+30,80,sea.getZ()+30,135,20);
            if(j==20) { launch(l,"baleia",0,0,-60); g.puppet=true; }
            if(j>20 && j<700) { var s=g.solid; if(s!=null) g.swim(g.m.yaw+12,.2,g.sea()-(s.maxY-g.getY())+3.5); if(j<160) other.teleportTo(l,g.getX()+30,80,g.getZ()+30,135,20); }
            if(j==160) { other.setGameMode(GameType.SURVIVAL); other.getInventory().setItem(0,new ItemStack(GiantItems.KNIFE.get())); var top=back(); other.teleportTo(l,top.x,top.y+.3,top.z,0,20); }
            if(j==220) notes.put("ride",0);
            if(j>220 && j<=420) { if(Footing.aboard(g.solid,other.getBoundingBox())) notes.merge("ride",1,(a,b)->(int)a+(int)b); }
            if(j==421) check("convidado fica em cima da baleia que nada",(int)notes.get("ride")>170,notes.get("ride")+" de 200 ticks");
            if(j==440) { g.setHealth(3); notes.put("life",3f); other.getInventory().setItem(1,new ItemStack(Items.STICK)); }
            if(j==600) check("golpe do convidado mata",g.carcass(),"vida "+g.getHealth());
            if(j==601 && !g.carcass()) { g.setHealth(.5f); g.die(g.damageSources().generic()); }
            if(j==820) { var top=back(); other.teleportTo(l,top.x,top.y+.3,top.z,0,20); }
            if(j==1080) { check("convidado carneia",g.flensed()!=0,Long.bitCount(g.flensed())+" cortes, carne na mochila "+other.getInventory().countItem(GiantItems.MEAT.get())); g.discard(); }
            if(j==1100) { launch(l,"baleia",0,0,-60); g.puppet=true; }
            if(j==1140) Belly.swallow((com.toin.piratesableseas.giants.creature.Baleia)g,other);
            if(j==1200) check("convidado dentro da baleia, dono fora",other.level().dimension()==Belly.PLACE && hero(l).level()==l,other.level().dimension().location());
            if(j==1360) Belly.spit((com.toin.piratesableseas.giants.creature.Baleia)g,g.at("head").add(0,9,0),new Vec3(.5,1.1,.2));
            if(j==1420) { check("convidado cuspido",other.level()==l,other.level().dimension().location()+" "+other.position()); g.discard(); other.setGameMode(GameType.CREATIVE); }
            if(j==1620) for(var e:List.of("navio_fantasma","granizo","onda_gigante")) check("evento "+e,com.toin.piratesableseas.giants.event.SeaEvents.start(l,e,other,false)!=null,e);
            if(j>1600 && j<1980 && j%4==0) other.teleportTo(l,sea.getX(),74,sea.getZ(),j*.8f,12);
            if(j%40==0 && j>1620) System.out.println(String.format(Locale.ROOT,"REDE dono mar t=%d %.2f",l.getGameTime(),com.toin.piratesableseas.ocean.GerstnerOcean.getVisualSurfaceHeight(l,sea.getX()+40,sea.getZ()+40,l.getGameTime(),0)));
            // A wave sent on the server reaches the guest's own sea, at the same moment and as tall, and takes their boat.
            if(j==1430) {
                var b=new net.minecraft.world.entity.vehicle.Boat(l,sea.getX()+30.5,63.4,sea.getZ()+30.5); l.addFreshEntity(b); notes.put("boat",b);
                other.setGameMode(GameType.SURVIVAL); other.teleportTo(l,b.getX(),b.getY()+.5,b.getZ(),0,0); other.startRiding(b,true);
            }
            if(j==1480) { notes.put("swim",((net.minecraft.world.entity.Entity)notes.get("boat")).position()); com.toin.piratesableseas.api.water.SeaWater.wave(l,new Vec3(sea.getX()+14.5,63,sea.getZ()+30.5),new Vec3(1,0,0),9,3.2); }
            if(j>1480 && j<=1590 && l.getGameTime()%5==0) System.out.println(String.format(Locale.ROOT,"REDE dono agua t=%d %.2f",l.getGameTime(),com.toin.piratesableseas.water.LiveWater.height(l,sea.getX()+30.5,sea.getZ()+30.5,l.getGameTime())));
            if(j>1480 && j<1590) notes.merge("far",((net.minecraft.world.entity.Entity)notes.get("boat")).getX()-((Vec3)notes.get("swim")).x,(x,y)->Math.max((double)x,(double)y));
            if(j==1590) { check("a onda leva o barco do convidado",(double)notes.get("far")>1.5,String.format(Locale.ROOT,"%.1f blocos",(double)notes.get("far"))); other.stopRiding(); ((net.minecraft.world.entity.Entity)notes.get("boat")).discard(); other.setGameMode(GameType.CREATIVE); }
            if(j==2000) { say("rede fim"); done(); }
        });
        look(201,()->g==null || g.isRemoved()?new Vec3(sea.getX()+40,84,sea.getZ()+40):g.position().add(34,22,34),()->g==null || g.isRemoved()?new Vec3(sea.getX(),66,sea.getZ()):g.position());
    }
    // ------------------------------------------------------------ one check for each thing the guide promises
    private static int clock=160;
    private static String told(String name) { return "segredo de "+name; }
    /** Calls one, does something to it, and looks some ticks later. */
    private static void trial(String name,int settle,java.util.function.Consumer<ServerLevel> deed,int wait,String what,java.util.function.Predicate<ServerLevel> good,java.util.function.Function<ServerLevel,Object> seen) {
        final int t=clock;
        at(t,l->{ for(var x:List.copyOf(Giants.in(l))) x.discard(); for(var i:l.getEntitiesOfClass(ItemEntity.class,new AABB(sea).inflate(200))) i.discard(); var p=hero(l); p.removeAllEffects(); p.getInventory().clearContent(); p.stopRiding(); play(l,new Vec3(sea.getX()+26,72,sea.getZ()),GameType.SURVIVAL); p.setInvulnerable(true); p.setNoGravity(true); launch(l,name,0,0,-90); });
        every(t+1,t+settle+wait,1,l->{ var p=hero(l); if(!p.isPassenger() && notes.get("free")==null) { p.teleportTo(l,g.getX()+(notes.get("near")!=null?(double)notes.get("near"):26),Math.max(66,g.sea()+3),g.getZ(),90,20); } });
        at(t+settle,l->deed.accept(l));
        at(t+settle+wait,l->{ check(what,good.test(l),seen.apply(l)); notes.remove("free"); notes.remove("near"); });
        shot(t+settle+Math.min(wait-2,60),what.replaceAll("[^a-zA-Z0-9]+","-"));
        clock+=settle+wait+12;
    }
    /** The prize flies to whoever earned it: counted on the water and in the pockets. */
    private static int item(ServerLevel l,Item what) { int n=0; for(var i:l.getEntitiesOfClass(ItemEntity.class,new AABB(g.position(),g.position()).inflate(120),i->i.getItem().is(what))) n+=i.getItem().getCount(); return n+hero(l).getInventory().countItem(what); }
    private static String around(ServerLevel l) { var m=new TreeMap<String,Integer>(); for(var i:l.getEntitiesOfClass(ItemEntity.class,new AABB(g.position(),g.position()).inflate(120))) m.merge(i.getItem().getItem().toString().replace("minecraft:","").replace("sableseas:",""),i.getItem().getCount(),Integer::sum); for(var i:hero(l).getInventory().items) if(!i.isEmpty()) m.merge(i.getItem().toString().replace("minecraft:","").replace("sableseas:",""),i.getCount(),Integer::sum); return "ato "+g.act()+" vida "+Math.round(g.getHealth())+(g.isRemoved()?" sumiu":"")+(g.carcass()?" carcaça":"")+" itens "+m; }
    private static net.minecraft.world.InteractionResult use(ServerLevel l,ItemStack with,String part) {
        var p=hero(l);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,with);
        for(var h:g.body.hunks) if(h.part.startsWith(part) && g.solid.reach(h.index)>0) { var m=g.solid.middle(h.index); return g.touched(p,net.minecraft.world.InteractionHand.MAIN_HAND,h,new Vec3(m[0],m[1],m[2])); }
        say("FAIL sem peça "+part);
        return net.minecraft.world.InteractionResult.FAIL;
    }
    private static void toss(ServerLevel l,Item what,Vec3 at) { l.addFreshEntity(new ItemEntity(l,at.x,at.y,at.z,new ItemStack(what))); }
    private static void hush(ServerLevel l) { l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY).set(true,l.getServer()); }
    private static void secrets() {
        at(20,l->{ hush(l); l.setDayTime(15000); });
        trial("boiuna",40,l->use(l,new ItemStack(Items.MILK_BUCKET),"head"),140,told("Boiúna: leite"),l->item(l,Trophies.RING.get())>0,GiantScenes::around);
        trial("tamarutaca",40,l->{ g.aim(hero(l).getEyePosition()); g.act(3); hero(l).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.SPYGLASS)); hero(l).startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND); every(clock0(l)+1,clock0(l)+50,1,q->{ var d=g.at("head").subtract(hero(q).getEyePosition()); hero(q).teleportTo(q,hero(q).getX(),hero(q).getY(),hero(q).getZ(),(float)Math.toDegrees(Math.atan2(-d.x,d.z)),(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance()))); if(!hero(q).isUsingItem()) hero(q).startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND); }); },70,told("Tamarutaca: luneta"),l->g.flag(0) || g.flag(1),GiantScenes::around);
        trial("krakhul",60,l->{ var b=sea.offset(30,14,0); l.setBlock(b.below(),net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(),3); l.setBlock(b,net.minecraft.world.level.block.Blocks.JUKEBOX.defaultBlockState(),3); if(l.getBlockEntity(b) instanceof net.minecraft.world.level.block.entity.JukeboxBlockEntity j) j.setTheItem(new ItemStack(Items.MUSIC_DISC_CAT)); },420,told("Krakhul: vitrola"),l->g.act()==6,GiantScenes::around);
        trial("bernardo",40,l->say("porta "+use(l,ItemStack.EMPTY,"door")),20,told("Bernardo: cabine"),l->item(l,Items.GOLD_BLOCK)+item(l,Items.DIAMOND)+item(l,Items.EMERALD)>0,GiantScenes::around);
        trial("breu",60,l->{ g.act(2); at(clock0(l)+20,q->say("funil "+use(q,new ItemStack(Items.HOPPER),"head"))); },420,told("Breu: funil"),l->item(l,Trophies.LADLE.get())>0 || g.isRemoved(),GiantScenes::around);
        trial("raijura",40,l->{ notes.put("free",1); var c=hero(l).position(); every(clock0(l)+1,clock0(l)+190,1,q->hero(q).teleportTo(q,c.x,c.y,c.z,90,20)); var b=hero(l).blockPosition().offset(-3,7,2); l.setBlock(b.below(),net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(),3); l.setBlock(b,net.minecraft.world.level.block.Blocks.LIGHTNING_ROD.defaultBlockState(),3); every(clock0(l)+1,clock0(l)+120,1,q->{ if(!g.thrown && notes.putIfAbsent("zap",1)==null) { g.flag(0,true); g.act(3); } }); },200,told("Raijura: para-raios"),l->g.act()==5 || item(l,Items.TRIDENT)+item(l,Items.LIGHTNING_ROD)+item(l,Items.DIAMOND)>0 || g.getHealth()<g.getMaxHealth()-30,GiantScenes::around);
        trial("candeeiro",40,l->say("balde "+use(l,new ItemStack(Items.WATER_BUCKET),"lamp")),80,told("Candeeiro: água na lâmpada"),l->g.act()==6,GiantScenes::around);
        trial("sorvedouro",60,l->{ g.act(1); at(clock0(l)+60,q->{ for(int i=0;i<3;i++) toss(q,Items.PUFFERFISH,g.position().add(i-1,Math.max(3,(g.sea()-g.getY())*.4),0)); }); },420,told("Sorvedouro: baiacu"),l->item(l,Items.GOLD_INGOT)+item(l,Items.EMERALD)+item(l,Items.DIAMOND)>0,GiantScenes::around);
        trial("cipactra",40,l->toss(l,Items.LEATHER_BOOTS,g.at("jaw").add(12,8,0)),160,told("Cipactra: botas"),l->item(l,Items.GOLDEN_BOOTS)+item(l,Items.ANCIENT_DEBRIS)+item(l,Items.DIAMOND)>0,GiantScenes::around);
        trial("carranca",40,l->{ notes.put("near",15.); hero(l).setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(Items.CARVED_PUMPKIN)); },260,told("Carranca-Rei: abóbora"),l->g.act()==7 || item(l,Items.TOTEM_OF_UNDYING)+item(l,Items.EMERALD)>0,GiantScenes::around);
        trial("comelua",60,l->every(clock0(l)+1,clock0(l)+300,12,q->q.playSound(null,hero(q).blockPosition(),net.minecraft.sounds.SoundEvents.BELL_BLOCK,net.minecraft.sounds.SoundSource.BLOCKS,2,1)),340,"Come-Lua cospe a lua com barulho",l->g.flag(0),GiantScenes::around);
        trial("comelua",60,l->every(clock0(l)+1,clock0(l)+470,1,q->{
            var p=hero(q); var x=(com.toin.piratesableseas.giants.creature.ComeLua)g;
            if(x.flag(0)) { notes.put("free",1); p.teleportTo(q,x.moon().x+3,x.moon().y+1,x.moon().z,90,10); }
            else if(p.tickCount%12==0) q.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.BELL_BLOCK,net.minecraft.sounds.SoundSource.BLOCKS,2,1);
        }),480,told("Come-Lua: a lua fica com você"),l->item(l,Items.ENCHANTED_GOLDEN_APPLE)>0,GiantScenes::around);
        trial("fantasma",80,l->say("luz "+use(l,new ItemStack(Items.SOUL_LANTERN),"wheel")),200,told("navio fantasma: luz de alma"),l->g.isRemoved() || g.act()==4,GiantScenes::around);
        at(clock+=10,l->{});
    }
    private static long clock0(ServerLevel l) { return l.getGameTime()-begun; }
    private static void animals() {
        at(20,GiantScenes::hush);
        trial("tartaruga",60,l->{ var b=g.at("ruin"); say("alga "+use(l,new ItemStack(Items.KELP,4),"shell")); notes.put("yaw",g.m.yaw); hero(l).setYRot(40); },200,"tartaruga aceita alga",l->hero(l).getMainHandItem().getCount()==3,GiantScenes::around);
        trial("tartaruga",60,l->say("altar "+use(l,new ItemStack(Items.GOLD_INGOT),"ruin")),20,"tartaruga: oferenda no altar",l->hero(l).hasEffect(net.minecraft.world.effect.MobEffects.LUCK) || item(l,Items.GOLDEN_APPLE)+item(l,Items.HEART_OF_THE_SEA)+item(l,Items.ANCIENT_DEBRIS)>0,GiantScenes::around);
        trial("arraia",60,l->l.gameEvent(hero(l),net.minecraft.world.level.gameevent.GameEvent.INSTRUMENT_PLAY,hero(l).position()),110,"arraia salta com o berrante",l->g.act()==1 || g.act()==2 || g.getY()>g.sea()+6,l->around(l)+" altura "+(g.getY()-g.sea()));
        trial("tubarao",60,l->say("bússola "+use(l,new ItemStack(Items.COMPASS),"body")),60,"tubarão responde à bússola num mundo sem naufrágio",l->((com.toin.piratesableseas.giants.creature.Tubarao)g).bound()==null,GiantScenes::around);
        trial("peixelua",60,l->{ g.act(1); for(int i=0;i<14;i++) { final int k=i; at(clock0(l)+60+i*8,q->use(q,new ItemStack(Items.BRUSH),"body")); } },240,"peixe-lua limpo",l->item(l,Items.PRISMARINE_SHARD)+item(l,Items.SLIME_BALL)+item(l,Items.STRING)+item(l,Items.NAUTILUS_SHELL)>0,GiantScenes::around);
        trial("baiacu",40,l->{ notes.put("near",8.); },240,"baiacu infla com susto",l->g.act()!=0,l->around(l)+" altura "+(g.getY()-g.sea()));
        trial("medusa",60,l->l.playSound(null,hero(l).blockPosition(),net.minecraft.sounds.SoundEvents.BELL_BLOCK,net.minecraft.sounds.SoundSource.BLOCKS,2,1),40,"medusa ouve o sino",l->hero(l).hasEffect(net.minecraft.world.effect.MobEffects.CONDUIT_POWER) || item(l,Items.SEA_LANTERN)>0,GiantScenes::around);
        trial("nautilo",40,l->say("troca "+use(l,new ItemStack(Items.EMERALD,3),"body")),100,"náutilo troca",l->!l.getEntitiesOfClass(ItemEntity.class,new AABB(g.position(),g.position()).inflate(60)).isEmpty(),GiantScenes::around);
        trial("cavalo",40,l->{ notes.put("free",1); every(clock0(l),clock0(l)+260,1,q->{ var p=hero(q); var at=new Vec3(g.getX()+11,g.sea()+7,g.getZ()); var d=g.at("head").subtract(at.add(0,1.3,0)); p.teleportTo(q,at.x,at.y,at.z,(float)Math.toDegrees(Math.atan2(-d.x,d.z)),(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance()))); p.setShiftKeyDown(true); }); at(clock0(l)+262,q->{ hero(q).setShiftKeyDown(false); say("montar "+use(q,ItemStack.EMPTY,"head")); }); },300,"cavalo-marinho aceita cavaleiro",l->hero(l).getVehicle()==g,l->around(l)+" montado "+(hero(l).getVehicle()==g));
        at(clock+=10,l->{});
    }
    /** Every trophy in the hand of somebody with a zombie in front, on a floor of planks out at sea. */
    private static void trophies() {
        at(20,GiantScenes::hush);
        at(120,l->{ for(int x=-9;x<=9;x++) for(int z=-9;z<=9;z++) l.setBlock(sea.offset(x,5,z),net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(),2); play(l,Vec3.atBottomCenterOf(sea.offset(0,6,0)),GameType.SURVIVAL); hero(l).setInvulnerable(true); });
        clock=160;
        for(var entry:List.of(Trophies.LANTERN,Trophies.CLUB,Trophies.GRAPPLE,Trophies.CONCH,Trophies.LADLE,Trophies.HARPOON,Trophies.LURE,Trophies.HEART,Trophies.MAW,Trophies.SHARD,Trophies.MASK,Trophies.VEIL,Trophies.CHART,Trophies.BLADDER,Trophies.BAIT,Trophies.AMBERGRIS)) {
            final int t=clock;
            at(t,l->{
                for(var x:l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,new AABB(sea).inflate(60))) x.discard();
                var p=hero(l);
                p.removeAllEffects();
                p.setDeltaMovement(Vec3.ZERO);
                p.teleportTo(l,sea.getX()+.5,69,sea.getZ()-5.5,0,8);
                var z=net.minecraft.world.entity.EntityType.HUSK.create(l);
                z.moveTo(sea.getX()+.5,69,sea.getZ()+.5,180,0);
                l.addFreshEntity(z);
                notes.put("husk",z);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(entry.get()));
            });
            at(t+6,l->{ var p=hero(l); notes.put("from",p.position()); var r=p.getMainHandItem().use(l,p,net.minecraft.world.InteractionHand.MAIN_HAND); notes.put("res",r.getResult()); });
            shot(t+14,entry.getId().getPath());
            at(t+40,l->{ var p=hero(l); var z=(net.minecraft.world.entity.LivingEntity)notes.get("husk"); say("troféu "+entry.getId().getPath()+": "+(notes.get("res")==net.minecraft.world.InteractionResult.FAIL?"precisa de água":notes.get("res"))+" jogador andou "+String.format(Locale.ROOT,"%.1f",p.position().distanceTo((Vec3)notes.get("from")))+" efeitos "+p.getActiveEffects().stream().map(e->e.getDescriptionId().replace("effect.minecraft.","")).toList()+" zumbi vida "+z.getHealth()+" andou "+String.format(Locale.ROOT,"%.1f",z.position().distanceTo(new Vec3(sea.getX()+.5,69,sea.getZ()+.5)))+" efeitos "+z.getActiveEffects().stream().map(e->e.getDescriptionId().replace("effect.minecraft.","")).toList()+" gasto "+p.getMainHandItem().getDamageValue()+" espera "+p.getCooldowns().isOnCooldown(entry.get())); });
            clock+=60;
        }
        at(clock+=10,l->{});
    }
    /** The sea around them goes to sleep and wakes up again: wounds, cuts and bones have to be where they were. */
    private static void memory() {
        at(140,l->{
            launch(l,"krakhul",0,0,30); notes.put("k",g.getUUID()); g.puppet=true; g.setHealth(200); g.lose(2);
            launch(l,"tartaruga",50,40,90); notes.put("t",g.getUUID()); g.setHealth(.5f); g.die(g.damageSources().generic());
        });
        at(300,l->{ for(int c=0;c<3;c++) bare(l,c); notes.put("cuts",g.flensed()); say("cortes "+Long.toBinaryString(g.flensed())); });
        at(320,l->hero(l).teleportTo(l,sea.getX()+900,90,sea.getZ(),0,0));
        at(620,l->{ check("dormiram com o mar",l.getEntity((UUID)notes.get("k"))==null && l.getEntity((UUID)notes.get("t"))==null,Giants.in(l).size()+" acordados"); hero(l).teleportTo(l,sea.getX(),84,sea.getZ(),0,20); });
        at(760,l->{
            var k=(Giant)l.getEntity((UUID)notes.get("k"));
            var t=(Giant)l.getEntity((UUID)notes.get("t"));
            check("krakhul lembra das feridas",k!=null && Math.abs(k.getHealth()-200)<2 && (k.gone()&4)!=0,k==null?"sumiu":k.getHealth()+" perdido "+Long.toBinaryString(k.gone()));
            check("carcaça lembra dos cortes",t!=null && t.carcass() && t.flensed()==(long)notes.get("cuts"),t==null?"sumiu":t.carcass()+" cortes "+Long.toBinaryString(t.flensed()));
        });
        // Over the edge of the loaded sea and back, without its patch ever being stored: it has to come back solid.
        at(780,l->{ launch(l,"arraia",30,0,0); g.puppet=true; });
        at(810,l->{ notes.put("here",g.position()); g.setPos(g.getX()+900,g.getY(),g.getZ()); });
        at(813,l->{ var h=(Vec3)notes.get("here"); g.setPos(h.x,h.y,h.z); });
        at(840,l->{
            var s=g.solid;
            float life=g.getHealth();
            Strike.hit(g,g.at("body"),l.damageSources().playerAttack(hero(l)),9);
            check("volta sólida da beira do mar carregado",!g.isRemoved() && Giants.in(l).contains(g) && s!=null && Math.hypot(s.x-g.getX(),s.z-g.getZ())<4 && g.getHealth()<life,"na lista "+Giants.in(l).contains(g)+" corpo a "+(s==null?-1:Math.hypot(s.x-g.getX(),s.z-g.getZ()))+" vida "+life+" -> "+g.getHealth());
        });
        at(850,l->{});
    }
    /** A compass on the whale shark's back, in a world that has shipwrecks: it has to find one and get closer to it with the player on top. */
    private static void stars() {
        at(140,l->{ launch(l,"tubarao",0,0,90); g.setPos(g.getX(),g.sea()-3.6,g.getZ()); play(l,new Vec3(g.getX(),g.getY()+12,g.getZ()),GameType.SURVIVAL); hero(l).setInvulnerable(true); });
        at(200,l->{
            long t=System.nanoTime();
            say("bússola "+use(l,new ItemStack(Items.COMPASS),"body")+" em "+(System.nanoTime()-t)/1000000+"ms");
            var to=((com.toin.piratesableseas.giants.creature.Tubarao)g).bound();
            check("achou um naufrágio",to!=null,to);
            if(to!=null) notes.put("far",Math.hypot(to.getX()-g.getX(),to.getZ()-g.getZ()));
        });
        shot(230,"estrelas");
        shot(290,"mapa");
        every(300,900,100,l->say("montado "+Footing.aboard(g.solid,hero(l).getBoundingBox())+" passageiros "+g.riders().size()+" em "+g.position()));
        shot(700,"viagem");
        at(910,l->{ var to=((com.toin.piratesableseas.giants.creature.Tubarao)g).bound(); double far=notes.get("far")==null?0:(double)notes.get("far"),now=to==null?0:Math.hypot(to.getX()-g.getX(),to.getZ()-g.getZ()); check("está levando pra lá",far-now>120 && Footing.aboard(g.solid,hero(l).getBoundingBox()),far+" -> "+now); });
        at(920,l->{});
    }
    /** The ghost ship asks who sails on it: the usual crew, then the one a data pack brings with /reload, then the one another mod's code puts in. */
    private static void hands() {
        at(20,l->{ hush(l); l.setDayTime(15000); });
        java.util.function.Function<ServerLevel,Map<String,Integer>> aboard=l->{ var m=new TreeMap<String,Integer>(); for(var x:l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,new AABB(sea).inflate(260),x->x.getTags().contains("sableseas_ghost"))) m.merge(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(x.getType()).getPath()+(x.hasCustomName()?" "+x.getCustomName().getString():""),1,Integer::sum); return m; };
        java.util.function.Consumer<ServerLevel> call=l->{ for(var x:List.copyOf(Giants.in(l))) x.discard(); play(l,new Vec3(sea.getX()+30,74,sea.getZ()),GameType.SURVIVAL); hero(l).setInvulnerable(true); hero(l).setNoGravity(true); launch(l,"fantasma",0,0,-90); };
        at(140,call);
        at(300,l->{ var m=aboard.apply(l); check("tripulação de fábrica",m.values().stream().mapToInt(x->x).sum()==GiantsConfig.get(GiantsConfig.ghostMobs) && Set.of("skeleton","stray","drowned","bogged","wither_skeleton").containsAll(m.keySet()),m); });
        shot(304,"fabrica");
        at(310,l->{
            try {
                var server=l.getServer();
                var pack=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).resolve("outro");
                var data=pack.resolve("data/outromod/sableseas_ghost_crew");
                java.nio.file.Files.createDirectories(data);
                java.nio.file.Files.writeString(pack.resolve("pack.mcmeta"),"{\"pack\":{\"pack_format\":48,\"description\":\"teste\"}}");
                java.nio.file.Files.writeString(data.resolve("fantoches.json"),"{\"replace\":true,\"mobs\":[{\"entity\":\"minecraft:vindicator\",\"weight\":10,\"nbt\":{\"CustomName\":\"\\\"Fantoche\\\"\"}},{\"entity\":\"modquenaoexiste:coisa\",\"weight\":90}]}");
                var repo=server.getPackRepository();
                repo.reload();
                var ids=new ArrayList<>(repo.getSelectedIds());
                if(!ids.contains("file/outro")) ids.add("file/outro");
                server.reloadResources(ids);
            } catch(java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        });
        at(330,call);
        at(490,l->{ var m=aboard.apply(l); check("tripulação de um pacote de dados",m.equals(Map.of("vindicator Fantoche",GiantsConfig.get(GiantsConfig.ghostMobs))),m); });
        shot(494,"pacote");
        at(500,l->net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((com.toin.piratesableseas.api.giants.GhostCrewEvent e)->{ e.pool().clear(); e.pool().add(new com.toin.piratesableseas.giants.event.GhostCrew.Entry(net.minecraft.world.entity.EntityType.PIGLIN_BRUTE,1,null)); e.count(3); }));
        at(502,call);
        at(660,l->{ var m=aboard.apply(l); check("tripulação escolhida por código",m.equals(Map.of("piglin_brute",3)),m); });
        shot(664,"codigo");
        at(670,l->{});
    }
    /** Nobody calls anything: the sea does it by itself, with the clock sped up. */
    private static void alone() {
        at(30,l->{ GiantsConfig.natural.set(true); GiantsConfig.events.set(true); GiantsConfig.monsterMinutes.set(1); GiantsConfig.animalMinutes.set(1); GiantsConfig.eventMinutes.set(1); hush(l); });
        at(140,l->notes.put("ship",ship(l,"merchant",0,0,-60)));
        at(200,l->{ aboard(l); hero(l).setInvulnerable(true); });
        every(240,6000,10,l->{
            for(var x:Giants.in(l)) if(notes.putIfAbsent("g"+x.getId(),1)==null) { say("apareceu "+x.kind.name()+" a "+(int)Math.sqrt(x.distanceToSqr(hero(l)))+" blocos no tick "+(l.getGameTime()-begun)); notes.merge("count",1,(a,b)->(int)a+(int)b); }
            for(var e:com.toin.piratesableseas.giants.event.SeaEvents.in(l)) if(notes.putIfAbsent("e"+System.identityHashCode(e),1)==null) { say("evento "+e.getClass().getSimpleName()+" no tick "+(l.getGameTime()-begun)); notes.merge("events",1,(a,b)->(int)a+(int)b); }
            // Nobody fights here, and a monster on the hunt keeps the events away.
            for(var x:List.copyOf(Giants.in(l))) if(x.kind.monster() && x.tickCount>240) x.discard();
            if((l.getGameTime()-begun)%600==0) { l.setDayTime(l.getDayTime()+3000); say("vivos "+Giants.in(l).size()+" tick "+String.format(Locale.ROOT,"%.1f",l.getServer().getAverageTickTimeNanos()/1e6)+"ms custo "+Math.round(Giants.cost)+"us"); }
            if(hero(l).isInWater()) aboard(l);
        });
        for(int i=0;i<10;i++) shot(900+i*560,"hora"+i);
        at(6005,l->check("o mar se vira sozinho",notes.get("count")!=null && notes.get("events")!=null,notes.get("count")+" criaturas, "+notes.get("events")+" eventos"));
        at(6010,l->{});
    }
    private static int joined;
    private static void watcher(Minecraft mc) {
        var e=(com.toin.piratesableseas.giants.event.SeaEvent)notes.get("event");
        if(e==null || mc.player==null) return;
        var c=e.centre();
        if(!Giants.in(mc.level).isEmpty() && !SCENE.contains("sombra")) c=Giants.in(mc.level).get(0).position().add(0,12,0);
        if(SCENE.contains("onda")) { var w=com.toin.piratesableseas.ocean.SeaSwell.in(mc.level); if(!w.isEmpty()) { var s=w.get(0); double t=Math.max(0,mc.level.getGameTime()-s.start()); c=new Vec3(s.x()+s.dx()*t,70,s.z()+s.dz()*t); if(c.distanceTo(mc.player.position())<16) return; } }
        if(SCENE.contains("sombra")) c=mc.player.position().add(mc.player.getLookAngle().multiply(1,0,1).normalize().scale(4)).add(0,-3.4,0);
        if(SCENE.contains("lanternas") || SCENE.contains("leite") || SCENE.contains("sereias") || SCENE.contains("granizo") || SCENE.contains("santelmo")) { mc.player.setYRot(mc.player.getYRot()+.4f); mc.player.setXRot(SCENE.contains("santelmo")?-38:SCENE.contains("granizo")?14:8); return; }
        if(SCENE.contains("tromba")) c=c.add(0,34,0);
        face(mc,c);
    }

    /** Swallowed, pokes his way out, and is spat back into the sea. */
    private static void belly() {
        at(140,l->{ launch(l,"baleia",0,0,-60); });
        at(200,l->{ play(l,g.at("head").add(0,8,0),GameType.SURVIVAL); hero(l).setInvulnerable(true); hero(l).getInventory().setItem(0,new ItemStack(Items.NETHERITE_SWORD)); });
        at(214,l->Belly.swallow((com.toin.piratesableseas.giants.creature.Baleia)g,hero(l)));
        shot(236,"caindo");
        at(260,l->check("está lá dentro",hero(l).level().dimension()==Belly.PLACE,hero(l).level().dimension().location()+" "+hero(l).position()));
        shot(300,"nave");
        at(310,l->bot=GiantScenes::poker);
        for(int i=0;i<16;i++) shot(340+i*45L,String.format("dentro%02d",i));
        every(300,3000,1,l->{
            var p=hero(l);
            if(notes.containsKey("out")) return;
            if(p.level()==l) { notes.put("out",l.getGameTime()-begun); say((p.getY()>62.5?"PASS":"FAIL")+" cuspido pro alto no tick "+notes.get("out")+" em "+p.position()+" veloz "+p.getDeltaMovement()+" baleia "+g.position()+" cutucadas "+pokes); bot=null; }
            else if((l.getGameTime()-begun)%100==0) for(var b:Giants.in(p.level())) say("dentro: jogador "+p.position()+" vida "+p.getHealth()+" ato "+b.act()+" luzes "+Integer.toBinaryString(b.m.flags)+" cutucadas "+pokes+" itens "+p.getInventory().items.stream().filter(s->!s.isEmpty()).count());
        });
        for(long t=300;t<3000;t+=8) { final long k=t; at(t,l->{ if(notes.get("out") instanceof Long o && k-o>=4 && k-o<100) { wantedNow("cuspido"+(k-o)); } if(notes.get("out") instanceof Long o && k-o>140) done(); }); }
        at(3010,l->check("saiu",notes.containsKey("out"),pokes+" cutucadas"));
    }
    private static int pokes;
    private static void poker(Minecraft mc) {
        var p=mc.player;
        var all=Giants.in(mc.level);
        if(all.isEmpty() || all.get(0).solid==null || !all.get(0).kind.name().equals("barriga")) return;
        var b=all.get(0);
        Vec3 best=null;
        double d=1e9;
        for(int i=0;i<8;i++) if(b.flag(i)) { var q=b.at(String.format("nerve%02d",i)); double k=q.distanceTo(p.position()); if(k<d) { d=k; best=q; } }
        if(best==null) return;
        // The bot has no legs for the ribs: it is set down in front of the light, a step towards the nave.
        if(p.getEyePosition().distanceTo(best)>3.2 && p.tickCount%30==0) {
            var to=best;
            var s=mc.getSingleplayerServer();
            s.execute(()->{ var h=s.getPlayerList().getPlayers().getFirst(); double x=to.x-Math.signum(to.x-b.getX())*2.1; double top=b.solid.top(x-.3,to.z-.3,x+.3,to.z+.3,to.y-7,to.y-.6,null); h.teleportTo((ServerLevel)h.level(),x,top==Double.NEGATIVE_INFINITY?to.y-1.6:top+.05,to.z,0,0); });
        }
        face(mc,best);
        if(p.getAttackStrengthScale(0)>=1 && mc.hitResult instanceof EntityHitResult e && e.getEntity()==b && p.getEyePosition().distanceTo(best)<4) { click(mc); pokes++; }
    }

    /** Stands, sneaks, jumps and strolls on the moving back, then on the carcass, and carves it. */
    private static void walk(String name) {
        at(140,l->{ launch(l,name,0,0,-60); g.puppet=true; });
        // High enough for the back to stay dry, with a turn to be carried around by.
        every(141,508,1,l->{ var s=g.solid; if(s!=null) g.swim(g.m.yaw+20,.24,g.sea()-(s.maxY-g.getY())+3.5); });
        look(141,by(40,20,10),by(0,0,0));
        at(290,l->{
            var top=back();
            play(l,top.add(0,.6,0),GameType.SURVIVAL);
            hero(l).getInventory().setItem(0,new ItemStack(GiantItems.KNIFE.get()));
            hero(l).setInvulnerable(true);
            say("em cima em "+top);
        });
        at(296,l->bot=mc->ride(mc));
        at(297,l->Minecraft.getInstance().execute(()->Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        shot(340,"parado");
        at(370,l->notes.put("do","agachado"));
        at(410,l->notes.put("do","anda"));
        shot(425,"andando");
        at(445,l->notes.put("do","pula"));
        at(500,l->{ notes.put("do","parado"); report(); ticks=lost=inside=ground=stuck=steps=0; worst=0; });
        at(510,l->{ g.setHealth(.5f); g.die(g.damageSources().generic()); });
        at(700,l->{ play(l,back().add(0,.6,0),GameType.SURVIVAL); notes.put("do","carneia"); });
        shot(730,"carneando");
        shot(860,"carneado");
        at(900,l->{
            int got=l.getEntitiesOfClass(ItemEntity.class,g.getBoundingBox().inflate(8)).size()+hero(l).getInventory().items.stream().filter(s->s.is(GiantItems.MEAT) || s.is(GiantItems.BONE)).mapToInt(ItemStack::getCount).sum();
            check("carcaça dá carne e ossos",got>0,got+" itens, cortes "+Long.bitCount(g.flensed())+" ossos tirados "+Long.bitCount(g.gone()));
            report();
        });
        at(905,l->{});
    }
    /** Highest point near the middle of the body. */
    static Vec3 back() {
        var s=g.solid;
        double best=-1e9;
        Vec3 at=null;
        for(int x=-3;x<=3;x++) for(int z=-3;z<=3;z++) {
            double px=g.getX()+x*2,pz=g.getZ()+z*2,h=s.top(px-.3,pz-.3,px+.3,pz+.3,s.minY,s.maxY+1,null);
            if(h>best) { best=h; at=new Vec3(px,h,pz); }
        }
        return at;
    }
    private static int ticks,lost,inside,ground,stuck,steps;
    private static double worst,walked;
    private static Vec3 before;
    private static void ride(Minecraft mc) {
        var p=mc.player;
        var body=Giants.in(mc.level).isEmpty()?null:Giants.in(mc.level).get(0);
        if(body==null || body.solid==null) return;
        var how=(String)notes.getOrDefault("do","parado");
        mc.options.keyShift.setDown(how.equals("agachado"));
        mc.options.keyUp.setDown(how.equals("anda") || how.equals("agachado"));
        mc.options.keyJump.setDown(how.equals("pula") && ticks%16<2);
        ticks++;
        // Hopping is time in the air by definition, and whoever carves the floor away ends up between the ribs.
        boolean stand=!how.equals("pula") && !how.equals("carneia");
        if(stand) steps++;
        var b=p.getBoundingBox();
        double top=body.solid.top(b.minX,b.minZ,b.maxX,b.maxZ,b.minY-2,b.minY+2,null);
        if(top==Double.NEGATIVE_INFINITY) { if(!how.equals("carneia")) lost++; }
        else if(stand) worst=Math.max(worst,Math.abs(top-b.minY));
        if(p.onGround() && stand) ground++;
        if(body.solid.solid(b.minX+.05,b.minY+.35,b.minZ+.05,b.maxX-.05,b.maxY-.05,b.maxZ-.05)>=0) inside++;
        if(how.equals("carneia")) {
            face(mc,p.position().add(p.getLookAngle().multiply(1,0,1).scale(.4)));
            p.setXRot(78);
            if(mc.hitResult instanceof EntityHitResult e && e.getEntity()==body) { if(ticks%10==0) click(mc); } else stuck++;
        }
    }
    private static void report() {
        check("fica de pé em cima",lost<ticks*.05,"fora "+lost+" de "+ticks);
        check("pés na pele",worst<.95,String.format(Locale.ROOT,"maior distância %.2f",worst));
        check("nunca dentro do corpo",inside<=ticks*.02,inside+" ticks");
        if(steps>0) check("conta como chão",ground>steps*.9,ground+" de "+steps);
        else say("sem mira no corpo em "+stuck+" ticks");
    }

    /** A bot in good armour against the living thing, from the deck of a merchant ship that nobody mans any more. */
    private static void fight(String name) {
        if(List.of("breu","candeeiro","comelua").contains(name)) at(20,l->l.setDayTime(14500));
        if(name.equals("raijura")) at(20,l->l.setWeatherParameters(0,24000,true,true));
        // The moon only comes back up with a racket.
        if(name.equals("comelua")) every(420,2600,14,l->l.playSound(null,hero(l).blockPosition(),net.minecraft.sounds.SoundEvents.BELL_BLOCK,net.minecraft.sounds.SoundSource.BLOCKS,2,1));
        at(140,l->{ var s=ship(l,"merchant",0,0,-60); notes.put("ship",s); });
        at(190,l->{
            var s=(dev.ryanhcode.sable.sublevel.ServerSubLevel)notes.get("ship");
            var box=s.boundingBox();
            var all=new AABB(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ()).inflate(6);
            for(var e:l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,all,e->!(e instanceof Giant))) e.discard();
        });
        at(200,l->{
            launch(l,name,55,25,120);
            l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY).set(true,l.getServer());
            l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DO_IMMEDIATE_RESPAWN).set(true,l.getServer());
            var p=hero(l);
            for(var e:List.of(Items.NETHERITE_HELMET,Items.NETHERITE_CHESTPLATE,Items.NETHERITE_LEGGINGS,Items.NETHERITE_BOOTS)) { var st=new ItemStack(e); p.setItemSlot(p.getEquipmentSlotForItem(st),st); }
            var magic=l.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
            var sword=new ItemStack(Items.NETHERITE_SWORD); sword.enchant(magic.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS),4);
            var bow=new ItemStack(Items.BOW); bow.enchant(magic.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.POWER),4); bow.enchant(magic.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.INFINITY),1);
            if(name.equals("breu")) bow.enchant(magic.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.FLAME),1);
            p.getInventory().setItem(0,sword);
            p.getInventory().setItem(1,bow);
            p.getInventory().setItem(9,new ItemStack(Items.ARROW,64));
            aboard(l);
        });
        at(230,l->bot=GiantScenes::duel);
        // Powder over the rail, into the hole in the sea.
        if(name.equals("sorvedouro")) every(400,2700,30,l->{ if(g.act()==1 && g.t()>70) { var p=hero(l); var i=new ItemEntity(l,p.getX(),p.getY()+2,p.getZ(),new ItemStack(Items.TNT)); double x=g.getX()-p.getX(),z=g.getZ()-p.getZ(),d=Math.max(1,Math.hypot(x,z)),v=Math.min(1.1,d*.045); i.setDeltaMovement(x/d*v,.35,z/d*v); i.setPickUpDelay(60); l.addFreshEntity(i); } });
        for(int i=0;i<34;i++) { final int k=i; shot(330+i*70,String.format("%02d",k)); }
        every(300,2700,1,l->watch(l));
        at(2720,l->{ say("fim da luta: vida "+g.getHealth()+" golpes "+blows+" flechas certeiras "+darts+" danos no jogador "+wounds+" mortes "+deaths+" quedas no mar "+falls); });
        at(2730,l->{});
    }
    /** Up on the highest deck that has sky over it, near the middle. */
    private static void aboard(ServerLevel l) {
        var s=(dev.ryanhcode.sable.sublevel.ServerSubLevel)notes.get("ship");
        var box=s.boundingBox();
        play(l,new Vec3((box.minX()+box.maxX())/2,box.maxY()+1,(box.minZ()+box.maxZ())/2),GameType.SURVIVAL);
        hero(l).addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING,80));
    }
    private static int darts,falls,wet;
    private static boolean back;
    private static float lifeBefore=-1;
    private static int blows,deaths,lastAct=-1;
    private static float wounds,held=-1;
    private static void watch(ServerLevel l) {
        var p=hero(l);
        if(g.act()!=lastAct) { say("ato "+lastAct+" -> "+g.act()+" a "+(int)Math.sqrt(g.distanceToSqr(p))+" blocos, vida dele "+Math.round(g.getHealth())); lastAct=g.act(); }
        if(held>=0 && p.getHealth()<held) { wounds+=held-p.getHealth(); say("jogador levou "+(held-p.getHealth())+" no ato "+g.act()); }
        held=p.getHealth();
        if(lifeBefore>=0 && g.getHealth()<lifeBefore-.01) darts++;
        lifeBefore=g.getHealth();
        // Back aboard, as if somebody had thrown a rope.
        if(p.isInWater() && ++wet>90) { wet=0; falls++; aboard(l); } else if(!p.isInWater()) wet=0;
        if(p.isDeadOrDying()) { deaths++; back=true; return; }
        if(back) { back=false; aboard(l); }
        if(p.getHealth()<8) p.setHealth(20);
    }
    private static void duel(Minecraft mc) {
        var p=mc.player;
        var body=Giants.in(mc.level).isEmpty()?null:Giants.in(mc.level).get(0);
        if(body==null || body.solid==null || p==null) return;
        if(p.isDeadOrDying()) { p.respawn(); return; }
        var gap=new double[1];
        var eye=p.getEyePosition();
        int i=body.solid.nearest(eye.x,eye.y,eye.z,gap);
        if(i<0) return;
        var q=body.solid.middle(i);
        face(mc,new Vec3(q[0],q[1],q[2]));
        // Up to the rail on that side, sneaking so as not to walk off it; up to the air when in the water.
        mc.options.keyJump.setDown(p.isInWater());
        mc.options.keyShift.setDown(!p.isInWater() && gap[0]>4);
        mc.options.keyUp.setDown(p.isInWater()?gap[0]>2.5:gap[0]>4);
        if(gap[0]<3.2) {
            p.getInventory().selected=0;
            mc.options.keyUse.setDown(false);
            if(p.getAttackStrengthScale(0)>=1 && mc.hitResult instanceof EntityHitResult e && e.getEntity()==body) { click(mc); blows++; }
        } else {
            p.getInventory().selected=1;
            var head=body.at("head");
            face(mc,head.add(0,eye.distanceTo(head)*.045,0));
            boolean draw=p.tickCount%26<22;
            mc.options.keyUse.setDown(draw);
        }
    }
}
