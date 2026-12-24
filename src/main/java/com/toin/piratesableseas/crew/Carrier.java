package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.crew.CrewPose.Act;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

/** Throws things over the rail: the news of the day, letters from other players, presents. */
final class Carrier extends Social {
    record Settings(Manner manner,boolean news,boolean letters,Optional<ResourceLocation> gifts,int count) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Manner.codec(110,36_000).forGetter(Settings::manner),
                Codec.BOOL.optionalFieldOf("news",false).forGetter(Settings::news),
                Codec.BOOL.optionalFieldOf("letters",false).forGetter(Settings::letters),
                ResourceLocation.CODEC.optionalFieldOf("gifts").forGetter(Settings::gifts),
                Codec.intRange(1,32).optionalFieldOf("gift_count",1).forGetter(Settings::count)).apply(i,Settings::new));
    }
    private final Settings rules;
    private final ArrayDeque<ItemStack> sack=new ArrayDeque<>();
    private long next;

    Carrier(CrewedShip ship,Settings rules) { super(ship,rules.manner,"deliver"); this.rules=rules; }

    @Override protected double room() { return 7; }
    @Override protected boolean wants(ServerPlayer player,ServerSubLevel under) {
        return rules.news || rules.gifts.isPresent() || rules.letters && SeaLedger.of(crew.level).waiting(player.getGameProfile().getName());
    }
    @Override protected void arrived() {
        next=met+20;
        sack.clear();
        if(rules.letters && CrewConfig.letters.get()) for(var letter:SeaLedger.of(crew.level).collect(guest.getGameProfile().getName())) {
            sack.add(letter.item());
            guest.displayClientMessage(Component.translatable("message.sableseas.mail.from",letter.from()),false);
        }
        if(rules.news) sack.add(Gazette.print(crew,guest));
        for(int i=0;i<rules.count;i++) rules.gifts.ifPresent(table->sack.addAll(Goods.loot(crew.level,table,crew.position())));
    }
    @Override protected boolean serve(long now,double gap) {
        // Somebody drifted off: wait until they are close enough to catch it.
        if(!sack.isEmpty() && gap>20) return now-met<1200;
        gesture(Role.CAPTAIN,Act.WAVE,ItemStack.EMPTY);
        if(!sack.isEmpty()) gesture(Role.MARINE,Act.THROW,sack.peek()); else gesture(Role.MARINE,Act.WAVE,ItemStack.EMPTY);
        if(!sack.isEmpty() && now>=next) {
            next=now+20;
            var mob=hand(Role.MARINE,Role.CAPTAIN,Role.SAILOR);
            if(mob==null) return false;
            var lead=crew.motion(guest).scale(16);
            Goods.toss(crew.level,mob,guest.position().add(lead.x,.9,lead.z),sack.poll());
            mob.swing(InteractionHand.MAIN_HAND,true);
            crew.level.playSound(null,mob.blockPosition(),SoundEvents.SNOWBALL_THROW,SoundSource.NEUTRAL,.8f,.7f);
            if(sack.isEmpty()) met=now;
        }
        return !sack.isEmpty() || now-met<100;
    }
    @Override protected void gone() {
        // Undelivered letters go back in the bag.
        if(guest!=null) for(var left:sack) if(!left.is(Items.WRITTEN_BOOK) || !left.has(DataComponents.ITEM_NAME))
            SeaLedger.of(crew.level).post(guest.getGameProfile().getName(),"",left);
        sack.clear();
    }

    /** An item named after somebody is a letter for them. */
    @Override public boolean talk(CrewedShip ship,Mob mob,Player player,InteractionHand hand) {
        if(!rules.letters || !CrewConfig.letters.get() || hand!=InteractionHand.MAIN_HAND) return false;
        var item=player.getMainHandItem();
        var name=item.get(DataComponents.CUSTOM_NAME);
        if(item.isEmpty() || name==null) {
            if(item.is(Items.WRITTEN_BOOK) || item.is(Items.PAPER)) { player.displayClientMessage(Component.translatable("message.sableseas.mail.hint"),true); return true; }
            return false;
        }
        var to=name.getString().trim();
        var known=crew.level.getServer().getProfileCache();
        if(crew.level.getServer().getPlayerList().getPlayerByName(to)==null && (known==null || known.get(to).isEmpty())) {
            player.displayClientMessage(Component.translatable("message.sableseas.mail.nobody"),true);
            return true;
        }
        SeaLedger.of(crew.level).post(to,player.getGameProfile().getName(),item.copy());
        item.setCount(0);
        mob.swing(InteractionHand.MAIN_HAND,true);
        crew.level.playSound(null,mob.blockPosition(),SoundEvents.BOOK_PUT,SoundSource.NEUTRAL,1,1);
        player.displayClientMessage(Component.translatable("message.sableseas.mail.sent",mob.getDisplayName(),to),true);
        return true;
    }
}
