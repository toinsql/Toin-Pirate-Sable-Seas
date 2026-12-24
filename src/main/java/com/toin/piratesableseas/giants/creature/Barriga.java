package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.BellyAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.BellyAnim;
import com.toin.piratesableseas.giants.body.Body;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What the whale is like from the inside. Poke the nerves that come out of the wall and she laughs; laugh enough and she
 * sneezes. Fire makes smoke and smoke tickles more. Gunpowder up the throat is the short way out.
 */
public final class Barriga extends Giant {
    private float tickle;
    private int combo,quiet,tide=500,open=30;
    private boolean told,met;
    private final ServerBossEvent laugh=new ServerBossEvent(Component.translatable("bossbar.sableseas.tickle"),BossEvent.BossBarColor.YELLOW,BossEvent.BossBarOverlay.NOTCHED_12);
    public Barriga(EntityType<? extends Giant> type,Level level,Kind kind) { super(type,level,kind,new BellyAnim()); }

    @Override protected void move(ServerLevel level) {}
    @Override protected boolean meets() { return false; }
    @Override public void checkDespawn() {}
    @Override public int ember() { return 9; }
    @Override public float shine() { return .9f; }
    @Override protected float pace() { return .02f; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void bar(ServerLevel level) {
        laugh.setProgress(Math.clamp(tickle/100,0,1));
        if(tickCount%10!=0) return;
        for(var p:List.copyOf(laugh.getPlayers())) if(p.level()!=level || p.isRemoved()) laugh.removePlayer(p);
        for(var p:guests()) laugh.addPlayer(p);
    }
    @Override public void remove(RemovalReason why) { laugh.removeAllPlayers(); super.remove(why); }
    public List<ServerPlayer> guests() {
        var out=new ArrayList<ServerPlayer>();
        for(var p:((ServerLevel)level()).players()) if(!p.isSpectator() && p.distanceToSqr(this)<120*120) out.add(p);
        return out;
    }
    /** Where someone who was just swallowed lands. */
    public Vec3 throat() { return position().add(0,9.5,27); }

    @Override protected void think() {
        var level=(ServerLevel)level();
        var guests=guests();
        if(tickCount%34==0) GiantSounds.play(level,position().add(0,12,-20),GiantSounds.HEART,3,.55f+tickle*.004f);
        if(act()==SNEEZE) { sneeze(level,guests); return; }
        // A pearl through the wall ends up in nothing at all: back down the throat with whoever tries.
        if(tickCount%10==0) for(var p:guests) if(!p.isCreative() && (p.getY()<getY()-6 || p.getY()>getY()+26 || Math.abs(p.getX()-getX())>22 || Math.abs(p.getZ()-getZ())>46)) {
            var t=throat();
            p.teleportTo(level,t.x,t.y,t.z,180,12);
            p.setDeltaMovement(0,-.2,-1.15);
            p.hurtMarked=true;
            p.fallDistance=0;
        }
        if(act()==POKE && t()>30) act(REST);
        if(++quiet>100) { combo=0; tickle=Math.max(0,tickle-.035f); }
        // Three nerves out at a time, never the same place twice in a row. Only one of them up on the vault, where it takes a
        // bow, and none stays out for good: whoever has nothing but a stick always finds something to poke.
        for(int i=0;i<NERVES;i++) if(!flag(i)) since[i]=0; else if(++since[i]>520) { flag(i,false); last=i; }
        int out=Integer.bitCount(nerves());
        if(out<3 && --open<=0) {
            open=14+dice.nextInt(22);
            for(int i=0;i<20;i++) {
                int n=dice.nextInt(NERVES);
                if(!flag(n) && n!=last && (n<VAULT || nerves()>>VAULT==0)) { flag(n,true); GiantSounds.play(level,at(name(n)),GiantSounds.CHIME,1.6f,.8f+n*.05f); break; }
            }
        }
        if(!guests.isEmpty()) juices(level,guests);
        if(!told && tickCount>60 && !guests.isEmpty()) {
            told=true;
            for(var p:guests) p.displayClientMessage(Component.translatable("message.sableseas.belly.hint"),false);
        }
        if(tickle>=100) Belly.sneeze(this);
    }
    private static final int VAULT=8;
    private final int[] since=new int[NERVES];
    private int last=-1;
    private int nerves() { int f=0; for(int i=0;i<NERVES;i++) if(flag(i)) f|=1<<i; return f; }
    private static String name(int n) { return String.format("nerve%02d",n); }

    /** The floor stops being a good place to stand. */
    private void juices(ServerLevel level,List<ServerPlayer> guests) {
        tide--;
        if(tide==60) {
            for(var p:guests) p.displayClientMessage(Component.translatable("message.sableseas.belly.tide"),true);
            GiantSounds.play(level,position().add(0,2,-10),GiantSounds.GROWL,4,.45f);
        }
        if(tide==0) flag(TIDE,true);
        if(tide<-250) { flag(TIDE,false); tide=560+dice.nextInt(300); }
        double top=getY()+BellyAnim.level(m);
        if(top<getY()+.1) return;
        if(tickCount%9==0) Fx.send(level,Fx.Kind.BUBBLES,new Vec3(getX()+dice.nextGaussian()*7,top,getZ()-8+dice.nextGaussian()*14),new Vec3(0,1,0),1.2,0xd8ff5a,20);
        if(tickCount%12!=0) return;
        for(var p:guests) if(fair(p) && p.getY()<top-.15 && Math.abs(p.getZ()-getZ())<34) {
            p.hurt(wrath(),force(2.4));
            Fx.send(level,Fx.Kind.SPRAY,p.position(),new Vec3(0,.3,0),.7,0xc8f03a,10);
        }
    }
    private void tickle(ServerPlayer by,Vec3 at,float much) {
        var level=(ServerLevel)level();
        quiet=0;
        combo=Math.min(9,combo+1);
        tickle=Math.min(100,tickle+much*(1+combo*.06f));
        mark(at);
        act(POKE);
        GiantSounds.play(level,at,GiantSounds.SQUISH,1.4f,1.1f);
        // She laughs, and it gets higher the closer she is to losing it.
        GiantSounds.play(level,position().add(0,10,0),GiantSounds.SONG,5,1.05f+tickle*.007f);
        Fx.send(level,Fx.Kind.SPARKS,at,Vec3.ZERO,1.3,0xffd86a,20,by==null?0:by.getId());
        Fx.send(level,Fx.Kind.SHAKE,at,.25+much*.02);
        if(by!=null) by.displayClientMessage(Component.translatable("message.sableseas.belly.laugh",Math.round(tickle)),true);
    }
    private void sneeze(ServerLevel level,List<ServerPlayer> guests) {
        int t=t();
        var throat=throat();
        if(t==1 || t==21) GiantSounds.play(level,throat,GiantSounds.BREATH,6,1.2f);
        if(t==1) for(var p:guests) p.displayClientMessage(Component.translatable("message.sableseas.belly.sneeze"),true);
        if(t<OUT) for(var p:guests) {
            if(p.getAbilities().flying) continue;
            // Two gulps of air pull everybody to the back. Then the other way, with interest.
            var d=t<34?new Vec3(0,0,-.05):throat.subtract(p.position()).normalize().scale(.55);
            p.setDeltaMovement(p.getDeltaMovement().add(d));
            p.hurtMarked=true;
        }
        if(t%4==0) for(int i=0;i<3;i++) Fx.send(level,Fx.Kind.SPRAY,position().add(dice.nextGaussian()*6,3+dice.nextInt(9),t<34?24:-24),new Vec3(0,0,t<34?-1.6:2.6),1.6,0xffe2dc,20);
        if(t==36) {
            GiantSounds.play(level,position().add(0,8,0),GiantSounds.SNEEZE,8,.7f);
            Fx.send(level,Fx.Kind.SHAKE,position(),2);
            Fx.send(level,Fx.Kind.FLASH,throat,Vec3.ZERO,.9,0xffffff,24);
        }
    }

    @Override protected boolean struck(int hunk,Vec3 at,DamageSource by,float amount) {
        if(carcass() || act()==SNEEZE) return false;
        var part=body.hunks[hunk].part;
        var who=by.getEntity() instanceof ServerPlayer p?p:null;
        if(part.startsWith("nerve")) return poke(Integer.parseInt(part.substring(5)),who);
        if(part.startsWith("uvula")) { if(quiet>12) tickle(who,at,6); return true; }
        if(part.startsWith("crate")) {
            var level=(ServerLevel)level();
            lose(body.hunks[hunk].cut);
            GiantSounds.play(level,at,GiantSounds.CRACK,1.6f,1.3f);
            Fx.send(level,Fx.Kind.DEBRIS,at,new Vec3(0,1,0),1.2,0x9a7650,24);
            loot(level,"crate",at,who);
            return true;
        }
        if(body.hunks[hunk].part.equals("wall") || part.startsWith("fold")) {
            GiantSounds.play((ServerLevel)level(),at,GiantSounds.SQUISH,1,.8f+dice.nextFloat()*.3f);
            if(quiet>16) { quiet=Math.min(quiet,60); tickle=Math.min(99,tickle+.5f); mark(at); act(POKE); }
            return true;
        }
        GiantSounds.play((ServerLevel)level(),at,GiantSounds.CHIP,1,1);
        return true;
    }
    private boolean poke(int n,ServerPlayer who) {
        if(n>=NERVES || !flag(n) || m.mem==null || m.mem[n]<.45f) return false;
        flag(n,false);
        last=n;
        open=Math.min(open,10);
        // The ones up on the vault are worth the shot.
        tickle(who,at(name(n)),n>=VAULT?15:9);
        return true;
    }
    @Override protected InteractionResult touched(Player player,InteractionHand hand,Body.Hunk hunk,Vec3 at) {
        if(act()==SNEEZE) return InteractionResult.PASS;
        var item=player.getItemInHand(hand);
        var part=hunk.part;
        if(part.startsWith("guest")) {
            if(level().isClientSide || met) return InteractionResult.sidedSuccess(level().isClientSide);
            met=true;
            var book=new ItemStack(Items.WRITTEN_BOOK);
            var pages=new ArrayList<net.minecraft.server.network.Filterable<Component>>();
            for(int i=1;i<=4;i++) pages.add(net.minecraft.server.network.Filterable.passThrough(Component.translatable("book.sableseas.guest."+i)));
            book.set(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT,new net.minecraft.world.item.component.WrittenBookContent(
                    net.minecraft.server.network.Filterable.passThrough(Component.translatable("book.sableseas.guest").getString()),"Jonas",0,pages,true));
            if(!player.getInventory().add(book)) player.drop(book,false);
            GiantSounds.play((ServerLevel)level(),at,GiantSounds.WHISPER,1.4f,1);
            return InteractionResult.SUCCESS;
        }
        if(part.startsWith("nerve")) {
            if(level().isClientSide) return InteractionResult.SUCCESS;
            return poke(Integer.parseInt(part.substring(5)),(ServerPlayer)player)?InteractionResult.SUCCESS:InteractionResult.PASS;
        }
        boolean powder=item.is(Items.GUNPOWDER) && part.startsWith("uvula");
        boolean fire=item.is(Items.CAMPFIRE) || item.is(Items.SOUL_CAMPFIRE) || item.is(Items.FLINT_AND_STEEL) || item.is(Items.TORCH) || item.is(Items.SOUL_TORCH) || item.is(Items.FIRE_CHARGE);
        if(!powder && !fire) return InteractionResult.PASS;
        if(level().isClientSide) return InteractionResult.SUCCESS;
        var level=(ServerLevel)level();
        if(item.isDamageableItem()) item.hurtAndBreak(4,player,net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
        else item.consume(1,player);
        if(powder) {
            // The short way out, and she coughs up something she had been saving.
            Fx.send(level,Fx.Kind.BLAST,at,Vec3.ZERO,2,0xc8c0b0,24);
            GiantSounds.play(level,at,GiantSounds.HISS,2,1.4f);
            loot(level,"secret",at,player);
            tickle=100;
        } else {
            boolean camp=item.is(Items.CAMPFIRE) || item.is(Items.SOUL_CAMPFIRE);
            Fx.send(level,Fx.Kind.MIST,at,new Vec3(0,1,0),camp?7:3,0x4a4640,160);
            GiantSounds.play(level,at,GiantSounds.HISS,1.6f,.8f);
            tickle((ServerPlayer)player,at,camp?34:12);
        }
        return InteractionResult.SUCCESS;
    }
    @Override protected double born() { return 0; }
}
