package com.toin.piratesableseas.anchor;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.toin.piratesableseas.registry.ModItems;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.jetbrains.annotations.Nullable;

/** Uses Simulated's rope lifecycle while returning the steel coupling on breakage. */
public class SteelRopeHolderBehavior extends RopeStrandHolderBehavior {
    public SteelRopeHolderBehavior(SmartBlockEntity blockEntity) { super(blockEntity); }

    @Override
    public void destroyRope(@Nullable ServerPlayer player, @Nullable Vec3 dropPos, boolean returnItem) {
        ServerRopeStrand strand = getOwnedStrand();
        boolean drop = returnItem && ownsRope() && strand != null;
        Vec3 location = dropPos;
        if (drop && location == null && !strand.getPoints().isEmpty()) {
            Vector3d point = strand.getPoints().get(strand.getPoints().size() / 2);
            location = new Vec3(point.x, point.y, point.z);
        }
        Level level = blockEntity.getLevel();
        super.destroyRope(player, dropPos, false);
        if (!drop || level == null || level.isClientSide) return;
        ItemStack stack = new ItemStack(ModItems.STEEL_ROPE.get());
        if (player != null) {
            if (!player.hasInfiniteMaterials() || !player.getInventory().contains(stack)) player.getInventory().placeItemBackInInventory(stack);
        } else if (location != null) {
            level.addFreshEntity(new ItemEntity(level, location.x, location.y, location.z, stack));
        }
    }
}
