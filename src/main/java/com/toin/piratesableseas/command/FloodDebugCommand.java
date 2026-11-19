package com.toin.piratesableseas.command;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.flood.ShipFloodManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

final class FloodDebugCommand {
    private FloodDebugCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("flood").requires(source -> source.hasPermission(2))
                .then(Commands.literal("fill").then(Commands.argument("amount", DoubleArgumentType.doubleArg(0, 1))
                        .executes(ctx -> fill(ctx.getSource(), (float) DoubleArgumentType.getDouble(ctx, "amount")))))
                .then(Commands.literal("clear").executes(ctx -> fill(ctx.getSource(), 0)))
                .then(Commands.literal("status").executes(ctx -> status(ctx.getSource())))
                .then(Commands.literal("puncture").executes(ctx -> puncture(ctx.getSource())))
                .then(Commands.literal("rate").then(Commands.argument("value", DoubleArgumentType.doubleArg(0, 10))
                        .executes(ctx -> setRate(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))))
                .then(Commands.literal("weight").then(Commands.argument("value", DoubleArgumentType.doubleArg(0, 1_000_000))
                        .executes(ctx -> setWeight(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));
    }

    private static int puncture(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = source.getPlayerOrException();
        var level = source.getLevel();
        Vec3 eye = player.getEyePosition();
        try { eye = dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level, eye); } catch (Throwable ignored) {}
        var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, eye.add(player.getLookAngle().scale(6)),
                net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK
                || !com.toin.piratesableseas.hull.HullDamageManager.puncture(level, hit.getBlockPos(), hit.getDirection(), true)) {
            source.sendFailure(Component.literal("[SableSeas] Look at a ship hull wall bordering its interior, within 6 blocks."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("[SableSeas] Hull punctured at " + hit.getBlockPos().toShortString()
                + ". Repair with a Hull Repair Plank."), true);
        return 1;
    }

    private static String nearest(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        Vec3 position = source.getPosition();
        try { position = dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level, position); }
        catch (Throwable ignored) {}
        return ShipFloodManager.nearest(level, position.x, position.y, position.z, 32);
    }

    private static int fill(CommandSourceStack source, float amount) {
        String id = nearest(source);
        if (id == null || !ShipFloodManager.fill(source.getLevel(), id, amount)) {
            source.sendFailure(Component.literal("[SableSeas] No active floodable ship within 32 blocks."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("[SableSeas] Ship " + id + " flood level set to " + amount), true);
        return 1;
    }

    private static int status(CommandSourceStack source) {
        String id = nearest(source);
        ShipFloodManager.DebugStatus status = id == null ? null : ShipFloodManager.status(source.getLevel(), id);
        if (status == null) {
            source.sendFailure(Component.literal("[SableSeas] No active floodable ship within 32 blocks."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("[SableSeas] Ship " + status.id() + ": " + status.interiorCells()
                + " interior cells, volume " + status.volume() + ", " + status.openings()
                + " open faces (including dry openings and open decks)."), false);
        return 1;
    }

    private static int setRate(CommandSourceStack source, double value) {
        SableSeasConfig.floodRate.set(value);
        source.sendSuccess(() -> Component.literal("[SableSeas] Flood rate set to " + value), true);
        return 1;
    }

    private static int setWeight(CommandSourceStack source, double value) {
        SableSeasConfig.waterMassPerCell.set(value);
        source.sendSuccess(() -> Component.literal("[SableSeas] Flood water mass scale set to " + value), true);
        return 1;
    }
}
