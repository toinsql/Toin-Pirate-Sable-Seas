package com.toin.piratesableseas.client;

import com.toin.piratesableseas.surf.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Praias de um mundo de verdade, fotografadas e medidas. Só entra no jogo pela tarefa runSurfGallery. */
@EventBusSubscriber(modid = "sableseas", value = Dist.CLIENT)
public final class SurfGallery {
    private static final String SCENE = System.getProperty("sableseas.surfGallery", "");
    private static final long BORN = System.nanoTime();
    private static final ArrayDeque<String> wanted = new ArrayDeque<>();
    private static final TreeMap<Long, List<Consumer<ServerLevel>>> script = new TreeMap<>();
    private static boolean entered, built, framed;
    private static volatile boolean finished;
    private static long begun;
    private static final List<BlockPos> tries = new ArrayList<>();
    /** Shoreline found: position and unit vector towards the sea. */
    private static Coast coast;
    private static Vec3 eye, aim;

    private record Coast(int x, int z, int dx, int dz, double score) {}

    static void say(String text) { System.out.println("ONDAS " + text); }
    private static void at(long tick, Consumer<ServerLevel> act) { script.computeIfAbsent(tick, k -> new ArrayList<>()).add(act); }
    private static void shot(long tick, String name) { at(tick, l -> { synchronized (wanted) { wanted.add(name); } }); }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) {
        if (SCENE.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (System.nanoTime() - BORN > 2_200_000_000_000L) { say("tempo esgotado"); mc.stop(); return; }
        mc.options.pauseOnLostFocus = false;
        if (!entered && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            entered = true;
            say("maquina " + Runtime.getRuntime().availableProcessors() + " nucleos, " + org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER));
            mc.createWorldOpenFlows().createFreshLevel("Ondas-" + System.currentTimeMillis(),
                    new LevelSettings("Ondas", GameType.SPECTATOR, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(771L, false, false), WorldPresets::createNormalWorldDimensions, mc.screen);
            return;
        }
        if (mc.player != null) mc.options.hideGui = true;
        if (floating) mc.options.keyJump.setDown(true);
        if (finished) mc.stop();
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (SCENE.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Measure.frame();
        String name;
        synchronized (wanted) { name = wanted.poll(); }
        if (name == null) return;
        var m = SurfRenderer.MESHER;
        Screenshot.grab(mc.gameDirectory, SCENE + "-" + name + ".png", mc.getMainRenderTarget(), c -> say(String.format(Locale.ROOT,
                "foto %s fps %d altura %.2f tiles %d cristas %d fatias %d espuma %d malha %.2f ms desenho %.2f ms", name, mc.getFps(), SurfRenderer.TRAIN.height[1],
                SurfWorld.FIELD.tiles().size(), m.frames, m.slices, m.quads, SurfRenderer.meshNanos / 1e6, SurfRenderer.drawNanos / 1e6)));
    }

    @SubscribeEvent public static void server(ServerTickEvent.Post event) {
        if (SCENE.isEmpty() || finished) return;
        var level = event.getServer().overworld();
        var players = event.getServer().getPlayerList().getPlayers();
        if (players.isEmpty()) return;
        var player = players.getFirst();
        if (!built) {
            built = true;
            rule(level, GameRules.RULE_DOMOBSPAWNING);
            rule(level, GameRules.RULE_WEATHER_CYCLE);
            rule(level, GameRules.RULE_DAYLIGHT);
            level.setDayTime(3200);
            player.setGameMode(GameType.SPECTATOR);
            candidates(level);
            next(level, player);
            return;
        }
        long t = level.getGameTime() - begun;
        if (coast == null) {
            if (t < 120) return;
            coast = search(level, player.blockPosition());
            if (!settled && (coast == null || coast.score < 0.72)) {
                say("sem praia boa em " + player.blockPosition().toShortString() + " nota " + (coast == null ? 0 : coast.score));
                if (coast != null && (best == null || coast.score > best.score)) best = coast;
                coast = null;
                if (tries.isEmpty()) {
                    if (best == null) { say("nenhuma praia"); finished = true; return; }
                    settled = true;
                    tries.add(new BlockPos(best.x, 63, best.z));
                }
                next(level, player);
                return;
            }
            say("praia " + coast);
            begun = level.getGameTime();
            level.getServer().tickRateManager().setTickRate(Float.parseFloat(System.getProperty("sableseas.surfRate", "20")));
            stand(-2, 2.2, -10, 10, 1.2, 14);
            scene();
            return;
        }
        while (!script.isEmpty() && script.firstKey() <= t) for (var act : script.pollFirstEntry().getValue()) {
            try { act.accept(level); } catch (RuntimeException broken) { say("cena falhou " + broken); broken.printStackTrace(); finished = true; }
        }
        if (eye != null) {
            var d = aim.subtract(eye);
            player.teleportTo(level, eye.x, eye.y - player.getEyeHeight(), eye.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)),
                    (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
        }
        if (script.isEmpty()) {
            boolean left;
            synchronized (wanted) { left = !wanted.isEmpty(); }
            if (!left) finished = true;
        }
    }
    private static Coast best;
    private static boolean settled;

    private static void rule(ServerLevel l, GameRules.Key<GameRules.BooleanValue> key) {
        l.getGameRules().getRule(key).set(false, l.getServer());
    }

    private static void next(ServerLevel l, ServerPlayer p) {
        var to = tries.removeFirst();
        p.teleportTo(l, to.getX(), 90, to.getZ(), 0, 30);
        begun = l.getGameTime();
    }

    /** Beaches of the world's biome map, a few hundred blocks apart. */
    private static void candidates(ServerLevel l) {
        // Já conferidas na semente 771.
        tries.addAll(List.of(new BlockPos(-4261, 63, 1699), new BlockPos(3891, 63, 1488), new BlockPos(2027, 63, -1406)));
        for (int i = 0; i < 14; i++) {
            double a = i * 2.399, r = 500 + 420 * i;
            var from = new BlockPos((int) (Math.cos(a) * r), 63, (int) (Math.sin(a) * r));
            var found = l.findClosestBiome3d(b -> b.is(BiomeTags.IS_BEACH) && !b.is(ResourceKey.create(Registries.BIOME, ResourceLocation.withDefaultNamespace("snowy_beach"))), from, 900, 32, 64);
            if (found != null && tries.stream().noneMatch(p -> p.distManhattan(found.getFirst()) < 200)) tries.add(found.getFirst().atY(63));
        }
        say("candidatas " + tries.size());
        if (tries.isEmpty()) finished = true;
    }

    private static int depth(ServerLevel l, int x, int z) {
        for (int d = 0; d < 12; d++) if (!l.getFluidState(new BlockPos(x, 62 - d, z)).is(Fluids.WATER)) return d;
        return 12;
    }

    /** A sandy beach with nothing but open sea in front of it. */
    private static Coast search(ServerLevel l, BlockPos c) {
        Coast top = null;
        for (int x = c.getX() - 72; x <= c.getX() + 72; x += 3) for (int z = c.getZ() - 72; z <= c.getZ() + 72; z += 3) {
            if (depth(l, x, z) != 0 || l.getBlockState(new BlockPos(x, 62, z)).isAir()) continue;
            for (int side = 0; side < 4; side++) {
                int dx = side == 0 ? 1 : side == 1 ? -1 : 0, dz = side == 2 ? 1 : side == 3 ? -1 : 0;
                if (depth(l, x + dx, z + dz) == 0) continue;
                double score = 0;
                // A fan of rays: every step over ocean counts, land in the way ends the ray.
                for (int ray = -3; ray <= 3; ray++) for (int k = 6; k <= 72; k += 6) {
                    double turn = Math.toRadians(ray * 20), out = k * Math.cos(turn), along = k * Math.sin(turn);
                    int px = (int) (x + dx * out - dz * along), pz = (int) (z + dz * out + dx * along);
                    if (depth(l, px, pz) == 0) break;
                    if (k < 16 || l.getBiome(new BlockPos(px, 62, pz)).is(BiomeTags.IS_OCEAN)) score += 0.6 / 84;
                }
                for (int along = -24; along <= 24; along += 6) {
                    int sx = x - dz * along, sz = z + dx * along;
                    for (int k = -8; k <= 8; k++) {
                        int px = sx + dx * k, pz = sz + dz * k;
                        if (depth(l, px, pz) != 0 || depth(l, px + dx, pz + dz) == 0) continue;
                        for (int in = 0; in < 6; in++) {
                            var p = new BlockPos(px - dx * in, 62, pz - dz * in);
                            if (l.getBlockState(p).is(Blocks.SAND) && l.getBlockState(p.above(2)).isAir()) score += 0.007;
                        }
                        break;
                    }
                }
                if (top == null || score > top.score) top = new Coast(x, z, dx, dz, score);
            }
        }
        return top;
    }

    /** Camera and target as blocks out to sea, height over the sea plane, and blocks along the beach. */
    private static void stand(double out, double up, double along, double out2, double up2, double along2) {
        eye = place(out, up, along);
        aim = place(out2, up2, along2);
        // Never inside the ground.
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer().overworld();
        var at = BlockPos.containing(eye);
        while (!server.getBlockState(at).getCollisionShape(server, at).isEmpty()) {
            at = at.above();
            eye = new Vec3(eye.x, at.getY() + 1.6, eye.z);
        }
    }
    private static Vec3 place(double out, double up, double along) {
        return new Vec3(coast.x + 0.5 + coast.dx * out - coast.dz * along, 63 + up, coast.z + 0.5 + coast.dz * out + coast.dx * along);
    }
    private static void look(long tick, double out, double up, double along, double out2, double up2, double along2) {
        at(tick, l -> stand(out, up, along, out2, up2, along2));
    }
    /** Pictures a fixed number of ticks apart. A wave takes about 170. */
    private static void series(long tick, String name, int count, int every) {
        for (int i = 0; i < count; i++) shot(tick + (long) i * every, name + (char) ('a' + i));
    }

    private static void film(long tick, int first, int count) {
        for (int i = 0; i < count; i++) shot(tick + i * 2L, String.format("%03d", first + i));
    }

    private static void scene() {
        at(200, l -> say(String.format(Locale.ROOT, "leitura %d chunks %.1f ms, %d tiles resolvidos em %.1f ms, fora da thread do jogo",
                SurfWorld.chunksRead, SurfWorld.readNanos / 1e6, SurfWorld.tilesSolved, com.toin.piratesableseas.surf.SurfWorker.nanos / 1e6)));
        switch (SCENE) {
            case "praia" -> {
                look(1, -3, 2.4, -12, 9, 1.0, 10);
                series(320, "beira", 9, 20);
                look(520, 9, 1.9, -13, 13, 1.1, 9);
                series(560, "tubo", 14, 9);
                look(710, 26, 3.4, -16, 4, 1.2, 6);
                series(750, "mar", 5, 34);
                look(930, -14, 17, -18, 10, 0, 12);
                series(970, "alto", 5, 34);
                look(1150, -4.5, 1.7, -4, 3, 0.2, 3);
                series(1180, "areia", 9, 20);
            }
            case "falesia" -> {
                at(20, SurfGallery::quay);
                look(1, 13, 5, -24, 6, 1.5, 4);
                series(320, "lado", 14, 12);
                look(510, 2, 9, -10, 8, 0, 6);
                series(550, "cima", 8, 20);
            }
            // Dez quadros por segundo de jogo, para montar um vídeo. Rodar com -Prate=5.
            case "filme" -> {
                look(1, -3, 2.4, -12, 9, 1.0, 10);
                film(260, 0, 110);
                look(500, -14, 17, -18, 10, 0, 12);
                film(520, 110, 90);
            }
            // Barcos, bichos, caixotes e um corsário solto na arrebentação. Rodar com -Prate=5.
            case "fisica" -> {
                look(1, 4, 3.6, -15, 11, 0.9, 1);
                at(200, SurfGallery::wreck);
                film(230, 0, 130);
                at(500, l -> { stand(4, 4.2, -26, 21, 3.4, 4); corsair(l); });
                film(560, 130, 150);
                at(870, l -> { for (var e : flotsam) say("no fim " + e.getType().toShortString() + " a " + out(e) + " blocos"); });
            }
            // Um jogador de verdade, no sobrevivência e de cara para a onda: parado com água na cintura, depois só boiando.
            case "mergulho" -> {
                look(1, 1, 1.8, 0, 14, 0.6, 0);
                at(200, l -> wade(l, 0));
                for (int i = 0; i < 48; i++) at(205 + i * 10L, l -> where(l));
                film(210, 0, 90);
                at(400, l -> swim(l, 15));
                film(420, 90, 130);
                // A mesma boia no mar aberto, para comparar o sobe e desce.
                at(700, l -> { bob("a 15 blocos"); swim(l, 90); });
                for (int i = 0; i < 280; i++) { if (i >= 20) at(400 + i, l -> bob(l)); if (i >= 20) at(720 + i, l -> bob(l)); }
                at(1001, l -> bob("a 90 blocos"));
            }
            case "vitrine" -> {
                look(1, -3, 2.4, -12, 9, 1.0, 10);
                series(260, "beira", 5, 34);
                look(420, -14, 17, -18, 10, 0, 12);
                series(450, "alto", 3, 34);
                look(550, -4.5, 1.7, -4, 3, 0.2, 3);
                series(570, "areia", 3, 34);
            }
            case "terra" -> {
                at(20, SurfGallery::patchwork);
                look(1, -9, 4.6, 0, 2, 0, 0);
                series(320, "blocos", 9, 20);
                look(520, -3, 2.0, -14, -2, 0, 6);
                series(560, "lado", 9, 20);
            }
            case "clima" -> {
                look(1, -3, 2.6, -12, 9, 1.2, 10);
                at(5, l -> l.setDayTime(12700));
                series(320, "tarde", 5, 34);
                at(500, l -> l.setDayTime(24000 * 4 + 18000));
                series(560, "noite", 5, 34);
                at(740, l -> { l.setDayTime(5000); l.setWeatherParameters(0, 100000, true, true); });
                series(1100, "tempestade", 5, 34);
            }
            case "medida" -> {
                look(1, -3, 2.4, -12, 9, 1.0, 10);
                Measure.plan();
            }
            default -> say("cena desconhecida " + SCENE);
        }
    }

    private static final List<net.minecraft.world.entity.Entity> flotsam = new ArrayList<>();
    private static String out(net.minecraft.world.entity.Entity e) {
        return String.format(Locale.ROOT, "%.1f", (e.getX() - coast.x) * coast.dx + (e.getZ() - coast.z) * coast.dz);
    }
    private static void wreck(ServerLevel l) {
        for (int i = 0; i < 4; i++) {
            var at = place(7 + 4 * i, 0, -4 + 4 * i);
            var boat = new net.minecraft.world.entity.vehicle.Boat(l, at.x, at.y, at.z);
            boat.setYRot(i * 50);
            float yaw = (float) Math.toDegrees(Math.atan2(coast.dx, -coast.dz));
            if (i % 2 == 0) boat.setYRot(yaw);
            l.addFreshEntity(boat);
            flotsam.add(boat);
            var sailor = net.minecraft.world.entity.EntityType.VILLAGER.create(l);
            sailor.moveTo(at.x, at.y, at.z);
            sailor.getBrain().removeAllBehaviors();
            l.addFreshEntity(sailor);
            sailor.startRiding(boat, true);
        }
        for (int i = 0; i < 6; i++) {
            var at = place(4 + 2.5 * i, -0.5, 9 - 3 * i);
            var pig = net.minecraft.world.entity.EntityType.PIG.create(l);
            pig.moveTo(at.x, at.y, at.z, i * 60, 0);
            pig.goalSelector.removeAllGoals(g -> !(g instanceof net.minecraft.world.entity.ai.goal.FloatGoal));
            l.addFreshEntity(pig);
            flotsam.add(pig);
        }
        for (int i = 0; i < 16; i++) {
            var at = place(4 + 1.6 * i, 0.2, -8 + i * 7 % 18);
            var item = new net.minecraft.world.entity.item.ItemEntity(l, at.x, at.y, at.z, new net.minecraft.world.item.ItemStack(i % 2 == 0 ? Blocks.BARREL : Blocks.OAK_LOG, 32));
            item.setDeltaMovement(Vec3.ZERO);
            l.addFreshEntity(item);
            if (i % 5 == 0) flotsam.add(item);
        }
        say("naufrágio na água");
    }
    private static void corsair(ServerLevel l) {
        var at = place(24, 0, 6);
        float yaw = (float) Math.toDegrees(Math.atan2(-coast.dz, coast.dx));
        var ship = com.toin.piratesableseas.crew.ShipLauncher.launch(l, ResourceLocation.parse("sableseas:corsair"), at, yaw,
                com.toin.piratesableseas.api.crew.CrewedShipEvent.Spawning.Reason.API);
        say("corsario " + (ship.isPresent() ? "no mar, fundo de " + depth(l, (int) at.x, (int) at.z) + " blocos" : "nao saiu"));
    }

    private static Vec3 seen;
    private static void wade(ServerLevel l, int along) {
        var player = l.players().getFirst();
        int off = 2;
        for (int k = 2; k < 30; k++) { var at = BlockPos.containing(place(k, 0, along)); if (depth(l, at.getX(), at.getZ()) == 1) off = k; else if (depth(l, at.getX(), at.getZ()) > 1) break; }
        var at = place(off, -0.9, along);
        eye = null;
        player.setGameMode(GameType.SURVIVAL);
        player.setInvulnerable(true);
        player.teleportTo(l, at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-coast.dx, coast.dz)), -4);
        say("jogador com agua na cintura a " + off + " blocos");
    }
    private static volatile boolean floating;
    private static void swim(ServerLevel l, int off) {
        var player = l.players().getFirst();
        var at = place(off, -0.7, 0);
        player.teleportTo(l, at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-coast.dx, coast.dz)), -4);
        seen = null;
        floating = true;
        say("jogador boiando a " + off + " blocos");
    }
    private static double over, least = 9, most = -9;
    private static int bobs, out;
    private static void bob(ServerLevel l) {
        var player = l.players().getFirst();
        double above = player.getY() - com.toin.piratesableseas.ocean.GerstnerOcean.getVisualSurfaceHeight(l, player.getX(), player.getZ(), l.getGameTime(), 0);
        over += above;
        least = Math.min(least, above);
        most = Math.max(most, above);
        bobs++;
        if (above > 0) out++;
    }
    private static void bob(String place) {
        say(String.format(Locale.ROOT, "boiando %s: pes de %.2f a %.2f da superficie, media %.2f, fora d'agua %d%% do tempo", place, least, most, over / bobs, out * 100 / bobs));
        over = bobs = out = 0;
        least = 9;
        most = -9;
    }
    private static void where(ServerLevel l) {
        var player = l.players().getFirst();
        var p = player.position();
        double moved = seen == null ? 0 : (p.x - seen.x) * coast.dx + (p.z - seen.z) * coast.dz;
        seen = p;
        say(String.format(Locale.ROOT, "jogador a %s blocos, altura %.2f, %s %.2f blocos/s, %s", out(player), p.y - 63, moved < 0 ? "empurrado a" : "puxado a", Math.abs(moved) * 2,
                player.isUnderWater() ? "cabeca debaixo d'agua" : player.isInWater() ? "na agua" : "no seco"));
    }

    /** A tall quay along the beach, for the waves to run into. */
    private static void quay(ServerLevel l) {
        for (int along = -30; along <= 30; along++) for (int out = -8; out <= 7; out++) {
            var at = BlockPos.containing(place(out, 0, along));
            for (int y = 44; y <= 69; y++) l.setBlock(at.atY(y), (y > 66 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState(), 2);
        }
        say("muralha pronta");
    }

    /** A strip of beach in other materials: grass, dirt, stone, planks, wool, gravel and concrete. */
    private static void patchwork(ServerLevel l) {
        var blocks = List.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.STONE_BRICKS, Blocks.OAK_PLANKS, Blocks.WHITE_WOOL, Blocks.GRAVEL,
                Blocks.LIGHT_BLUE_CONCRETE, Blocks.COARSE_DIRT);
        for (int along = -16; along < 16; along++) for (int in = 0; in < 14; in++) {
            var at = BlockPos.containing(place(-in, 0, along));
            for (int y = 66; y >= 61; y--) {
                var p = at.atY(y);
                if (l.getBlockState(p).isCollisionShapeFullBlock(l, p)) l.setBlock(p, blocks.get(Math.floorDiv(along + 16, 4) % blocks.size()).defaultBlockState(), 3);
            }
        }
        say("blocos trocados");
    }

    /** The same view with and without the surf, taken in turns so the machine's mood hits both. */
    private static final class Measure {
        private static final long[][] frames = new long[2][20000];
        private static final long[] mesh = new long[20000], draw = new long[20000];
        private static final int[] count = new int[2];
        private static volatile int mode = -1;
        private static long before;

        static void plan() {
            long t = 400;
            for (int round = 0; round < 5; round++) for (int on = 1; on >= 0; on--) {
                int now = on;
                at(t, l -> { mode = -1; enable(now == 1); });
                at(t + 100, l -> mode = now);
                t += 340;
            }
            shot(t - 350, "com");
            shot(t - 10, "sem");
            at(t, l -> { mode = -1; report(); });
        }

        private static void enable(boolean on) {
            try {
                var field = SurfConfig.class.getDeclaredField("enabled");
                field.setAccessible(true);
                @SuppressWarnings("unchecked") var value = (net.neoforged.neoforge.common.ModConfigSpec.BooleanValue) field.get(null);
                value.set(on);
            } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        }

        static void frame() {
            long now = System.nanoTime(), spent = now - before;
            before = now;
            int m = mode;
            if (m < 0 || count[m] == 20000) return;
            if (m == 1) { mesh[count[1]] = SurfRenderer.meshNanos; draw[count[1]] = SurfRenderer.drawNanos; }
            frames[m][count[m]++] = spent;
        }

        private static void report() {
            for (int m = 1; m >= 0; m--) line(m == 1 ? "quadro com ondas" : "quadro sem ondas", frames[m], count[m]);
            line("malha por quadro", mesh, count[1]);
            line("envio por quadro", draw, count[1]);
        }

        private static void line(String name, long[] v, int n) {
            var s = Arrays.copyOf(v, n);
            Arrays.sort(s);
            if (n == 0) { say(name + " sem amostras"); return; }
            say(String.format(Locale.ROOT, "medida %s: %d amostras, mediana %.3f ms, p95 %.3f ms", name, n, s[n / 2] / 1e6, s[(int) (n * 0.95)] / 1e6));
        }
    }
}
