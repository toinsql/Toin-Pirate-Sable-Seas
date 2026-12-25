package com.toin.piratesableseas.water;

import com.toin.piratesableseas.api.water.SeaWater;
import com.toin.piratesableseas.giants.Fx;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.registry.ModItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredItem;

/** The sea answers the beat: a wave the way its player looks, or all around when they crouch. */
final class TideDrum extends Item {
    static final DeferredItem<Item> ITEM=ModItems.ITEMS.register("tide_drum",()->new TideDrum(new Item.Properties().durability(160).rarity(Rarity.UNCOMMON)));
    static void init() { ModItems.TAB_ITEMS.add(ITEM); }
    private TideDrum(Properties p) { super(p); }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand) {
        var stack=p.getItemInHand(hand);
        if(!(level instanceof ServerLevel server)) return InteractionResultHolder.sidedSuccess(stack,true);
        var look=p.getLookAngle();
        double l=Math.hypot(look.x,look.z);
        var way=l<.05?Vec3.directionFromRotation(0,p.getYRot()):new Vec3(look.x/l,0,look.z/l);
        var at=p.position().add(p.isShiftKeyDown()?Vec3.ZERO:way.scale(7));
        double sea=level.dimension()==Level.OVERWORLD && LiveWater.sea(level,at.x,at.z)?GerstnerOcean.getVisualSurfaceHeight(level,at.x,at.z,level.getGameTime(),0):-1e9;
        if(!WaterConfig.on() || Math.abs(p.getY()-sea)>12) {
            level.playSound(null,p.blockPosition(),SoundEvents.NOTE_BLOCK_BASEDRUM.value(),SoundSource.PLAYERS,.6f,1.3f);
            p.displayClientMessage(Component.translatable("item.sableseas.tide_drum.dry"),true);
            p.getCooldowns().addCooldown(this,10);
            return InteractionResultHolder.fail(stack);
        }
        level.playSound(null,p.blockPosition(),SoundEvents.NOTE_BLOCK_BASEDRUM.value(),SoundSource.PLAYERS,3,.5f);
        level.playSound(null,p.blockPosition(),SoundEvents.PLAYER_SPLASH_HIGH_SPEED,SoundSource.PLAYERS,1.6f,.55f);
        if(p.isShiftKeyDown()) SeaWater.splash(server,at,8,2.6);
        else {
            SeaWater.wave(server,at,way,8,3.2);
            Fx.send(server,Fx.Kind.SPRAY,new Vec3(at.x,sea+.6,at.z),way.scale(.55).add(0,.45,0),4,0xffffff,24);
        }
        Fx.send(server,Fx.Kind.RING,new Vec3(at.x,sea,at.z),10);
        stack.hurtAndBreak(1,p,LivingEntity.getSlotForHand(hand));
        p.getCooldowns().addCooldown(this,p.isCreative()?12:70);
        p.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(stack,false);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext c,List<Component> out,TooltipFlag flag) {
        out.add(Component.translatable("item.sableseas.tide_drum.tip").withStyle(ChatFormatting.GRAY));
    }
}
