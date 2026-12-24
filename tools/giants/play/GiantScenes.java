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
            if(p.level()==l) { notes.put("out",l.getGameTime()-begun); say("PASS cuspido no tick "+notes.get("out")+" em "+p.position()+" veloz "+p.getDeltaMovement()+" baleia "+g.position()+" cutucadas "+pokes); bot=null; }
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
        mc.options.keyUp.setDown(best!=null && d>2.6);
        mc.options.keyJump.setDown(best!=null && p.horizontalCollision || p.isInWater());
        if(best==null) return;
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
        at(500,l->{ notes.put("do","parado"); report(); ticks=lost=inside=ground=stuck=0; worst=0; });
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
    private static int ticks,lost,inside,ground,stuck;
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
        var b=p.getBoundingBox();
        double top=body.solid.top(b.minX,b.minZ,b.maxX,b.maxZ,b.minY-2,b.minY+2,null);
        if(top==Double.NEGATIVE_INFINITY) lost++;
        else if(!how.equals("pula")) worst=Math.max(worst,Math.abs(top-b.minY));
        if(p.onGround()) ground++;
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
        check("conta como chão",ground>ticks*.6,ground+" de "+ticks);
        check("mira acha o corpo",stuck<60,stuck+" ticks sem mira");
    }

    /** A bot in good armour against the living thing, from the deck of a merchant ship that nobody mans any more. */
    private static void fight(String name) {
        at(140,l->{ var s=ship(l,"merchant",0,0,-60); notes.put("ship",s); });
        at(190,l->{
            var s=(dev.ryanhcode.sable.sublevel.ServerSubLevel)notes.get("ship");
            var box=s.boundingBox();
            var all=new AABB(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ()).inflate(6);
            for(var e:l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,all,e->!(e instanceof Giant))) e.discard();
        });
        at(200,l->{
            launch(l,name,55,25,120);
            var p=hero(l);
            for(var e:List.of(Items.NETHERITE_HELMET,Items.NETHERITE_CHESTPLATE,Items.NETHERITE_LEGGINGS,Items.NETHERITE_BOOTS)) { var st=new ItemStack(e); p.setItemSlot(p.getEquipmentSlotForItem(st),st); }
            var magic=l.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
            var sword=new ItemStack(Items.NETHERITE_SWORD); sword.enchant(magic.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS),4);
            var bow=new ItemStack(Items.BOW); bow.enchant(magic.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.POWER),4); bow.enchant(magic.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.INFINITY),1);
            p.getInventory().setItem(0,sword);
            p.getInventory().setItem(1,bow);
            p.getInventory().setItem(9,new ItemStack(Items.ARROW,64));
            aboard(l);
        });
        at(230,l->bot=GiantScenes::duel);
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
        if(p.isDeadOrDying()) deaths++;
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
