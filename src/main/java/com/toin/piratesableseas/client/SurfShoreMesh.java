package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.toin.piratesableseas.surf.SurfShore;
import com.toin.piratesableseas.surf.SurfTile;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/** The strip of one tile the swash runs over, on the graphics card. It is uploaded once and the shader moves the water. */
final class SurfShoreMesh {
    /** Its own order of elements, so shader packs do not take it for an entity. */
    static final VertexFormat FORMAT = VertexFormat.builder().add("Position", VertexFormatElement.POSITION)
            .add("UV1", VertexFormatElement.UV1).add("UV2", VertexFormatElement.UV2).add("Color", VertexFormatElement.COLOR)
            .add("UV0", VertexFormatElement.UV0).add("Normal", VertexFormatElement.NORMAL).padding(1).build();
    private static final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private static ByteBufferBuilder memory;
    private static final int[] SIDE_X = {-1, 1, 0, 0}, SIDE_Z = {0, 0, -1, 1};

    final VertexBuffer buffer;
    /** Highest ground above the sea plane, for culling. */
    final float top;

    private SurfShoreMesh(VertexBuffer buffer, float top) {
        this.buffer = buffer;
        this.top = top;
    }

    void close() {
        buffer.close();
    }

    static SurfShoreMesh build(ClientLevel level, SurfTile tile, int sea) {
        if (tile.shoreCount == 0) return null;
        if (memory == null) memory = new ByteBufferBuilder(1 << 18);
        var out = new BufferBuilder(memory, VertexFormat.Mode.QUADS, FORMAT);
        var paint = new Paint(level, tile, sea, out);
        SurfShore.build(tile, paint);
        var mesh = out.build();
        if (mesh == null) return null;
        var buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(mesh);
        VertexBuffer.unbind();
        return new SurfShoreMesh(buffer, paint.top);
    }

    /** Looks up block and light once per face. */
    private static final class Paint implements SurfShore.Sink {
        private final ClientLevel level;
        private final SurfTile tile;
        private final int sea;
        private final BufferBuilder out;
        private float top;
        private int face = -1, light;
        private SurfLooks.Look look;

        Paint(ClientLevel level, SurfTile tile, int sea, BufferBuilder out) {
            this.level = level;
            this.tile = tile;
            this.sea = sea;
            this.out = out;
        }

        @Override public void vertex(int cell, int kind, int side, float x, float y, float z, float run, float u, float v) {
            int id = cell * 5 + side + 1;
            if (id != face) {
                face = id;
                float ground = tile.shoreTop[cell];
                int bx = tile.x + tile.shoreCell[cell] / SurfTile.N, bz = tile.z + tile.shoreCell[cell] % SurfTile.N;
                light = LevelRenderer.getLightColor(level, pos.set(bx, sea + Mth.ceil(ground - 0.01f), bz));
                if (kind == SurfShore.WATER) look = SurfLooks.NONE;
                else if (side < 0) look = SurfLooks.of(level.getBlockState(pos.set(bx, sea + Mth.ceil(ground) - 1, bz)));
                else look = SurfLooks.of(level.getBlockState(pos.set(bx + SIDE_X[side],
                        sea + Mth.floor(ground + tile.shoreWall[cell * 4 + side] * 0.5f), bz + SIDE_Z[side])));
            }
            top = Math.max(top, y);
            var sprite = look.sprite();
            int c = SurfShore.corner(tile, x, z);
            out.addVertex(x, y, z)
                    .setUv1(Math.round(run * 256), kind)
                    .setLight(light)
                    .setColor(FastColor.ARGB32.color(byteOf(look.gloss()), byteOf(c < 0 ? tile.shoreEnergy[cell] : tile.energy[c]),
                            byteOf(look.darken()), sprite == null ? 0 : byteOf(look.cover())))
                    .setUv(sprite == null ? 0 : sprite.getU(u), sprite == null ? 0 : sprite.getV(v))
                    .setNormal(c < 0 ? tile.shoreToX[cell] : tile.toX[c], 0, c < 0 ? tile.shoreToZ[cell] : tile.toZ[c]);
        }

        private static int byteOf(double v) {
            return Math.clamp(Math.round(v * 255), 0, 255);
        }
    }
}
