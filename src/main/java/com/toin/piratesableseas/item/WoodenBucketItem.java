package com.toin.piratesableseas.item;

import com.toin.piratesableseas.entity.ThrowWaterEvents;
import com.toin.piratesableseas.flood.BucketPourMath;
import com.toin.piratesableseas.flood.FloodBucketEvents;
import com.toin.piratesableseas.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/** Own use path: simulated water never passes through vanilla BucketItem fluid placement. */
public final class WoodenBucketItem extends Item {
    private final boolean filled;
    public WoodenBucketItem(boolean filled, Properties properties) { super(properties); this.filled = filled; }
    public static ItemStack filled(float volume) {
        ItemStack stack = new ItemStack(ModItems.WOODEN_WATER_BUCKET.get());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putFloat("SableSeasFloodVolume", BucketPourMath.volume(volume)));
        return stack;
    }
    public static float volume(ItemStack stack) {
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains("SableSeasFloodVolume") ? BucketPourMath.volume(tag.getFloat("SableSeasFloodVolume")) : 1;
    }
    private void interact(Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer server) || player.isSpectator()) return;
        if (filled) { if (player.isShiftKeyDown()) ThrowWaterEvents.pour(server, hand); }
        else FloodBucketEvents.scoop(server, hand, hit);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        interact(player, hand, null);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) { return useOn(context); }
    @Override public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() == null) return InteractionResult.PASS;
        interact(context.getPlayer(), context.getHand(), new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside()));
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }
}
