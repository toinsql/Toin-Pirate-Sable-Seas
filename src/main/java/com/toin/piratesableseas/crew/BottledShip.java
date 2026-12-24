package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.CrewedShipEvent.Spawning.Reason;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Throws a crewed ship on the water ahead. Sneak and use to pick which one, every mod's ships included. */
public final class BottledShip extends Item {
    BottledShip(Properties properties) { super(properties); }

    static ItemStack of(ResourceLocation id) {
        var stack=new ItemStack(CrewModule.BOTTLE.get());
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putString("Ship",id.toString()));
        return stack;
    }
    private static ResourceLocation chosen(ItemStack stack) {
        CompoundTag tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        var id=ResourceLocation.tryParse(tag.getString("Ship"));
        return id!=null && ShipDefinitions.get(id).isPresent()?id:null;
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if(!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer captain)) return InteractionResultHolder.success(stack);
        var ids=new ArrayList<>(ShipDefinitions.all().keySet());
        if(ids.isEmpty()) { tell(player,"empty"); return InteractionResultHolder.fail(stack); }
        var id=chosen(stack);
        if(player.isShiftKeyDown() || id==null) {
            id=ids.get((ids.indexOf(id)+1)%ids.size());
            var pick=id;
            CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putString("Ship",pick.toString()));
            player.displayClientMessage(Component.translatable("message.sableseas.bottled_ship.pick",ShipDefinitions.get(id).orElseThrow().name()),true);
            if(player.isShiftKeyDown()) return InteractionResultHolder.success(stack);
        }
        var fleet=CrewFleet.of(server);
        var draft=ShipDefinitions.get(id).orElseThrow().handling().draft();
        float look=captain.getYRot();
        for(double far=48;far<=96;far+=12) {
            var at=new Vec3(player.getX()+Seamanship.x(look)*far,server.getSeaLevel(),player.getZ()+Seamanship.z(look)*far);
            if(!ShipTraffic.deep(fleet,at.x,at.z,draft)) continue;
            if(ShipLauncher.launch(server,id,at,(float)Seamanship.wrap(look+90),Reason.ITEM).isEmpty()) break;
            stack.consume(1,player);
            level.playSound(null,player.blockPosition(),SoundEvents.SPLASH_POTION_THROW,SoundSource.PLAYERS,1,.7f);
            return InteractionResultHolder.consume(stack);
        }
        tell(player,"no_water");
        return InteractionResultHolder.fail(stack);
    }
    private static void tell(Player player,String key) { player.displayClientMessage(Component.translatable("message.sableseas.bottled_ship."+key),true); }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable("item.sableseas.bottled_ship.hint").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
