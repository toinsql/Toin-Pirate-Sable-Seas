package com.toin.piratesableseas.crew;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.*;

/** Chests, barrels and things thrown from one deck to the other. */
final class Goods {
    private Goods() {}
    static IItemHandler of(ServerLevel level,BlockPos pos) { return level.getCapability(Capabilities.ItemHandler.BLOCK,pos,null); }
    /** Every place on a ship that holds items. */
    static List<BlockPos> holds(ServerLevel level,ServerSubLevel ship) {
        var found=new ArrayList<BlockPos>();
        for(var holder:ship.getPlot().getLoadedChunks()) for(var entity:holder.getChunk().getBlockEntities().values())
            if(!(entity instanceof FixtureEntity) && of(level,entity.getBlockPos())!=null) found.add(entity.getBlockPos().immutable());
        return found;
    }
    /** Puts it in the first of those places with room. Returns what is left. */
    static ItemStack stow(ServerLevel level,Collection<BlockPos> holds,ItemStack stack) {
        for(var pos:holds) {
            var room=of(level,pos);
            if(room!=null) stack=ItemHandlerHelper.insertItemStacked(room,stack,false);
            if(stack.isEmpty()) break;
        }
        return stack;
    }
    static List<ItemStack> loot(ServerLevel level,ResourceLocation table,Vec3 at) {
        return level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,table))
                .getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,at).create(LootContextParamSets.CHEST));
    }
    /** An arc that ends in somebody's hands. */
    static ItemEntity toss(ServerLevel level,Mob from,Vec3 to,ItemStack stack) {
        var eye=from.getEyePosition();
        var way=to.subtract(eye);
        double ticks=Math.clamp(way.length()*1.4,8,34),carry=(1-Math.pow(.98,ticks))/.02;
        double fall=0,v=0;
        for(int i=0;i<ticks;i++) { v=(v-.04)*.98; fall+=v; }
        var item=new ItemEntity(level,eye.x,eye.y,eye.z,stack,way.x/carry,(way.y-fall)/carry,way.z/carry);
        item.setPickUpDelay(8);
        level.addFreshEntity(item);
        return item;
    }
    /** "12x Diamond, 3x Bread". */
    static Component list(Collection<ItemStack> stacks) {
        var sums=new LinkedHashMap<net.minecraft.world.item.Item,ItemStack>();
        for(var s:stacks) sums.merge(s.getItem(),s.copy(),(a,b)->a.copyWithCount(a.getCount()+b.getCount()));
        var text=Component.empty();
        int i=0;
        for(var s:sums.values()) {
            if(i==5) { text.append("…"); break; }
            if(i++>0) text.append(", ");
            text.append(s.getCount()+"x ").append(s.getHoverName());
        }
        return text;
    }
    /** North, northeast and so on, in the reader's language. */
    static Component toward(Vec3 from,Vec3 to) {
        double h=Seamanship.heading(to.x-from.x,to.z-from.z);
        return Component.translatable("direction.sableseas."+Math.floorMod((int)Math.round((h+180)/45),8));
    }
}
