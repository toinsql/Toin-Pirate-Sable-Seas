package com.toin.piratesableseas.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

final class SubLevelDebugCommand {
    private SubLevelDebugCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("debug")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("blocks").executes(context -> countBlocks(context.getSource())));
    }

    private static int countBlocks(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("[SableSeas] Este comando precisa ser executado por um jogador."));
            return 0;
        }

        HitResult hit = player.pick(64.0, 1.0F, false);
        SubLevel subLevel = hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK
                ? Sable.HELPER.getContaining(source.getLevel(), blockHit.getBlockPos()) : null;
        if (subLevel == null || subLevel.isRemoved()) {
            source.sendFailure(Component.literal("[SableSeas] Mire em um bloco de um sublevel Sable a ate 64 blocos."));
            return 0;
        }

        long count = 0;
        var chunks = subLevel.getPlot().getLoadedChunks();
        if (chunks.isEmpty()) {
            source.sendFailure(Component.literal("[SableSeas] Os chunks do sublevel nao estao disponiveis."));
            return 0;
        }
        for (var holder : chunks) {
            LevelChunk chunk = holder.getChunk();
            if (chunk == null) {
                source.sendFailure(Component.literal("[SableSeas] Um chunk do sublevel nao esta disponivel; contagem cancelada."));
                return 0;
            }
            for (LevelChunkSection section : chunk.getSections()) {
                if (section.hasOnlyAir()) continue;
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            if (!section.getBlockState(x, y, z).isAir()) count++;
                        }
                    }
                }
            }
        }
        long total = count;
        source.sendSuccess(() -> Component.literal("[SableSeas] Blocos no sublevel: " + total), false);
        return 1;
    }
}
