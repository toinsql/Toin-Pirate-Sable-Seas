package com.toin.piratesableseas.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How each block looks when the sea has just run over it. Read from {@code assets/<any mod>/surf_looks/*.json},
 * so another mod or a resource pack can add its own blocks. Purely visual: the world keeps its blocks.
 */
final class SurfLooks {
    /**
     * @param darken how much darker it gets, 0 to 1
     * @param sprite texture that replaces the block's own, or null to keep it
     * @param cover  how much of it the replacement hides, 0 to 1
     * @param gloss  how much sky the film of water mirrors, 0 to 1
     */
    record Look(double darken, TextureAtlasSprite sprite, double cover, double gloss) {}

    private record Rule(List<String> blocks, double darken, ResourceLocation texture, double cover, double gloss) {}

    static final Look NONE = new Look(0, null, 0, 0);
    private static final Look PLAIN = new Look(0.30, null, 0, 0.45);
    static final Loader LOADER = new Loader();
    private static List<Rule> rules = List.of();
    private static final Reference2ObjectOpenHashMap<Block, Look> cache = new Reference2ObjectOpenHashMap<>();

    private SurfLooks() {}

    static Look of(BlockState state) {
        if (state.isAir()) return NONE;
        var known = cache.get(state.getBlock());
        if (known != null) return known;
        var look = PLAIN;
        // The last rule that names the block wins, so a pack can override the ones before it.
        for (var rule : rules) if (names(rule, state)) look = look(rule);
        cache.put(state.getBlock(), look);
        return look;
    }

    static void forget() {
        cache.clear();
    }

    private static boolean names(Rule rule, BlockState state) {
        for (var name : rule.blocks) {
            var id = ResourceLocation.tryParse(name.startsWith("#") ? name.substring(1) : name);
            if (id == null) continue;
            if (name.startsWith("#") ? state.is(TagKey.create(Registries.BLOCK, id))
                    : BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id)) return true;
        }
        return false;
    }

    private static Look look(Rule rule) {
        var sprite = rule.texture == null ? null
                : Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS).getSprite(rule.texture);
        return new Look(rule.darken, sprite, rule.cover, rule.gloss);
    }

    static final class Loader extends SimpleJsonResourceReloadListener {
        private Loader() {
            super(new Gson(), "surf_looks");
        }

        @Override protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            var found = new ArrayList<Rule>();
            // The mod's own list first, then everyone else's by name.
            files.entrySet().stream().sorted(java.util.Comparator
                    .comparing((Map.Entry<ResourceLocation, JsonElement> e) -> !e.getKey().getNamespace().equals("sableseas"))
                    .thenComparing(Map.Entry::getKey)).forEach(file -> {
                try {
                    for (var each : GsonHelper.getAsJsonArray(file.getValue().getAsJsonObject(), "looks")) {
                        var json = each.getAsJsonObject();
                        var blocks = new ArrayList<String>();
                        for (var block : GsonHelper.getAsJsonArray(json, "blocks")) blocks.add(block.getAsString());
                        var texture = json.has("becomes") ? ResourceLocation.parse(GsonHelper.getAsString(json, "becomes")) : null;
                        found.add(new Rule(blocks, part(json, "darken", texture == null ? 0.30 : 0.10), texture,
                                part(json, "cover", 0.92), part(json, "gloss", 0.45)));
                    }
                } catch (RuntimeException broken) {
                    LogUtils.getLogger().warn("Ignoring surf look {}: {}", file.getKey(), broken.toString());
                }
            });
            rules = found;
            SurfWorld.repaint();
        }

        private static double part(com.google.gson.JsonObject json, String key, double usual) {
            return Math.clamp(GsonHelper.getAsDouble(json, key, usual), 0, 1);
        }
    }
}
