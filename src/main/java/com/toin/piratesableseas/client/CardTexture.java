package com.toin.piratesableseas.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

/** A picture that lives on the graphics card alone. The game's own dynamic textures keep a second copy in memory. */
public final class CardTexture extends AbstractTexture {
    public final int width, height;

    /** Takes the image over and closes it. */
    public CardTexture(NativeImage image, boolean mipmaps) {
        try (image) {
            width = image.getWidth();
            height = image.getHeight();
            TextureUtil.prepareImage(getId(), width, height);
            image.upload(0, 0, 0, false);
        }
        if (mipmaps) {
            bind();
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 31 - Integer.numberOfLeadingZeros(Math.max(width, height)));
            GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        }
        setFilter(true, mipmaps);
    }
    @Override public void load(ResourceManager manager) {}
    @Override public void close() { releaseId(); }

    /** The same picture for a profile that spends less memory on it. Closes the original when it makes a new one. */
    public static NativeImage fit(NativeImage image) { return fit(image, Quality.now().looks()); }
    static NativeImage fit(NativeImage image, int times) {
        int w = image.getWidth() / times, h = image.getHeight() / times;
        if (times <= 1 || w < 16 || h < 16) return image;
        var small = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int a = 0, r = 0, g = 0, b = 0;
            for (int j = 0; j < times; j++) for (int i = 0; i < times; i++) {
                int c = image.getPixelRGBA(x * times + i, y * times + j), alpha = c >>> 24;
                a += alpha;
                // Clear texels must not darken the edge of the ones beside them.
                r += (c & 255) * alpha; g += (c >> 8 & 255) * alpha; b += (c >> 16 & 255) * alpha;
            }
            int all = times * times, half = a / 2;
            small.setPixelRGBA(x, y, a == 0 ? 0 : a / all << 24 | (b + half) / a << 16 | (g + half) / a << 8 | (r + half) / a);
        }
        image.close();
        return small;
    }
}
