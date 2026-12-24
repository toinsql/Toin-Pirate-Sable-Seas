package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.hull.*;
import com.toin.piratesableseas.navigation.CrewRig;
import com.toin.piratesableseas.ocean.*;
import com.toin.piratesableseas.registry.ModBlocks;
import com.toin.piratesableseas.surf.*;
import java.util.*;
import java.util.function.IntConsumer;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

/** Uma praia de verdade no servidor de testes: o que a onda faz com gente, bicho, item, barco e navio. */
@GameTestHolder("sableseas_surf")
@PrefixGameTestTemplate(false)
public final class BeachTrials {
    /** The beach runs along x. Sea towards -z, sand from {@link #SHORE} on. */
    private static final int X = 2048, W = 256, D = 288, SHORE = 240, SEA = 63, MIDDLE = X + W / 2;
    private static boolean ready;

    private static void say(String f, Object... a) { System.out.println("PRAIA " + String.format(Locale.ROOT, f, a)); }

    private static boolean skip(GameTestHelper test, String name) {
        var chosen = System.getProperty("sableseas.surfTrials", "");
        if (chosen.isEmpty() || List.of(chosen.split(",")).contains(name)) return false;
        test.succeed();
        return true;
    }

    /** Ground top: 1 block deep at the shore, one more every five, as in the unit tests. Sand rises one every eight. */
    private static int floor(int z) { return z < SHORE ? SEA - Math.min(30, 1 + (SHORE - z) / 5) - 1 : SEA - 1 + (z - SHORE) / 8; }

    private static void sea(ServerLevel l) {
        for (int x = (X >> 4) - 2; x <= (X + W >> 4) + 1; x++) for (int z = -2; z <= (D >> 4) + 1; z++) l.setChunkForced(x, z, true);
        l.setDayTime(3000);
        l.setWeatherParameters(1_000_000, 0, false, false);
        OceanCurrents.resetToDefaults();
        OceanCurrents.setEnabled(false);
        if (ready) return;
        ready = true;
        Holder<Biome> ocean = l.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.OCEAN);
        for (int cx = X >> 4; cx < X + W >> 4; cx++) for (int cz = 0; cz < D >> 4; cz++) {
            var chunk = (LevelChunk) l.getChunk(cx, cz);
            chunk.fillBiomesFromNoise((x, y, z, s) -> ocean, Climate.empty());
            for (int i = 0; i < 256; i++) {
                int x = (cx << 4) + (i & 15), z = (cz << 4) + (i >> 4), f = floor(z);
                boolean edge = x == X || z == 0 || x == X + W - 1;
                for (int y = Math.min(f, SEA) - 3; y <= Math.max(f, SEA - 1); y++) put(chunk, x, y, z, y < f ? Blocks.STONE.defaultBlockState() : y == f ? Blocks.SAND.defaultBlockState()
                        : !edge ? Blocks.WATER.defaultBlockState() : y == SEA - 1 ? Blocks.LADDER.defaultBlockState() : Blocks.STONE.defaultBlockState());
            }
            Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.WORLD_SURFACE, Heightmap.Types.OCEAN_FLOOR, Heightmap.Types.MOTION_BLOCKING, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES));
            chunk.setUnsaved(true);
        }
        OceanEnvironment.clearCache();
    }

    private static void put(LevelChunk chunk, int x, int y, int z, BlockState state) {
        chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x & 15, y & 15, z & 15, state, false);
    }

    /** Counts the ticks from the moment the server knows this beach, which takes the wall clock and not ticks. */
    private static void play(GameTestHelper test, int length, IntConsumer step) {
        var l = test.getLevel();
        sea(l);
        int[] n = {-1, 0};
        for (int t = 1; t <= length + 2400; t++) test.runAfterDelay(t, () -> {
            n[1]++;
            if (n[0] < 0) {
                boolean all = true;
                for (int x = MIDDLE - 100; x <= MIDDLE + 100; x += 40) for (int z = SHORE - 60; z < SHORE + 8; z += 30) {
                    SurfWater.activity(l, x, z);
                    all &= z != SHORE - 30 || SurfWater.activity(l, x, z) > 0.1f;
                }
                if (!all) {
                    if (n[1] == 2300) test.fail("o servidor nao resolveu a praia: " + SurfServer.chunksRead + " chunks, " + SurfServer.squaresSolved + " quadrados");
                    try { Thread.sleep(2); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                    return;
                }
                say("praia pronta em %d ticks: %d chunks lidos, %d quadrados, %.1f ms no servidor, %.0f ms fora dele", n[1], SurfServer.chunksRead,
                        SurfServer.squaresSolved, SurfServer.nanos / 1e6, SurfWorker.nanos / 1e6);
            }
            if (++n[0] < length) step.accept(n[0]);
            else if (n[0] == length) {
                l.setWeatherParameters(1_000_000, 0, false, false);
                step.accept(length);
            }
        });
    }

    private static double off(double z) { return SHORE - z; }

    /** Follows one thing across the beach. */
    private static final class Track {
        final String name;
        final double start;
        double last, nearest = 1e9, farthest = -1e9, fastest, out, in, jump, lastV;
        Vec3 was;
        Track(String name, double off) { this.name = name; start = last = off; }

        void at(Vec3 p) {
            if (was != null) {
                double vx = (p.x - was.x) * 20, vz = (p.z - was.z) * 20;
                fastest = Math.max(fastest, Math.hypot(vx, vz));
                out = Math.max(out, -vz);
                in = Math.max(in, vz);
                jump = Math.max(jump, Math.abs(vz - lastV));
                lastV = vz;
            }
            was = p;
            last = off(p.z);
            nearest = Math.min(nearest, last);
            farthest = Math.max(farthest, last);
        }

        @Override public String toString() {
            return String.format(Locale.ROOT, "%s: solto a %.0f blocos, foi de %.1f a %.1f, acabou a %.1f; puxado ate %.2f, empurrado ate %.2f, no maximo %.2f blocos/s, tranco ate %.2f",
                    name, start, nearest, farthest, last, out, in, fastest, jump);
        }
    }

    private static <T extends Mob> T calm(ServerLevel l, EntityType<T> type, double x, double y, double z) {
        T m = type.create(l);
        m.moveTo(x, y, z, 0, 0);
        m.goalSelector.removeAllGoals(g -> !(g instanceof FloatGoal));
        m.targetSelector.removeAllGoals(g -> true);
        m.setPersistenceRequired();
        m.setInvulnerable(true);
        l.addFreshEntity(m);
        return m;
    }

    /** Two minutes adrift: everything is pulled out and pushed in, what is past the breakers stays, the rest lands. */
    @GameTest(templateNamespace = "minecraft", template = "igloo/top", batch = "praia1", timeoutTicks = 5200)
    public static void soltos(GameTestHelper test) {
        if (skip(test, "soltos")) return;
        var l = test.getLevel();
        var all = new LinkedHashMap<Entity, Track>();
        double[] top = {0, 0, 1e9, -1e9};
        play(test, 2500, n -> {
            if (n == 0) {
                double z0 = SHORE - 150;
                test.assertTrue(SurfWater.activity(l, MIDDLE, z0) == 0, "a praia chega no mar aberto");
                test.assertTrue(GerstnerOcean.getVisualSurfaceHeight(l, MIDDLE, z0, l.getGameTime(), 0) == (float) GerstnerOcean.dampedSample(l, MIDDLE, z0, l.getGameTime(), 0).displacedY()
                        || Math.abs(GerstnerOcean.getVisualSurfaceHeight(l, MIDDLE, z0, l.getGameTime(), 0) - GerstnerOcean.dampedSample(l, MIDDLE, z0, l.getGameTime(), 0).displacedY()) < 0.01, "o mar aberto mudou");
                int i = 0;
                for (int d : new int[] {40, 30, 18, 10}) {
                    var item = new ItemEntity(l, MIDDLE - 40 + 3 * i, SEA, SHORE - d, new ItemStack(Items.OAK_PLANKS));
                    item.setUnlimitedLifetime();
                    item.setNeverPickUp();
                    item.setDeltaMovement(Vec3.ZERO);
                    l.addFreshEntity(item);
                    all.put(item, new Track("item", d));
                    // The last one right where the waves come down.
                    var boat = new Boat(l, MIDDLE - 10 + 6 * i, SEA, SHORE - (d == 10 ? 6 : d));
                    l.addFreshEntity(boat);
                    all.put(boat, new Track("barco vazio", d == 10 ? 6 : d));
                    all.put(calm(l, EntityType.PIG, MIDDLE + 20 + 4 * i, SEA - 0.5, SHORE - d), new Track("porco nadando", d));
                    i++;
                }
                for (int d : new int[] {7, 3, -1, -3}) all.put(calm(l, EntityType.VINDICATOR, MIDDLE + 60 + 4 * d, floor(SHORE - d) + 1, SHORE - d), new Track("pessoa em pe", d));
            }
            if (n % 20 == 0) for (int d = 4; d < 44; d += 4) {
                top[0] = Math.max(top[0], SurfWater.height(l, MIDDLE, SHORE - d, l.getGameTime(), 0));
                double h = GerstnerOcean.getVisualSurfaceHeight(l, MIDDLE, SHORE - d, l.getGameTime(), 0);
                top[2] = Math.min(top[2], h);
                top[3] = Math.max(top[3], h);
            }
            all.forEach((e, t) -> { if (e.isAlive()) t.at(e.position()); });
            if (n < 2500) return;
            say("onda na praia ate %.2f blocos, superficie de %.2f a %.2f", top[0], top[2], top[3]);
            for (var t : all.values()) say("%s", t);
            var bad = new ArrayList<String>();
            all.forEach((e, t) -> {
                if (t.fastest > 7) bad.add("rapido demais " + t);
                if (t.start >= 40 && (t.in < 0.1 || t.out < 0.05 || t.last < 12)) bad.add("nao boia direito " + t);
                if (t.start <= 10 && t.start > 5 && t.last > 4) bad.add("a onda nao trouxe " + t);
                if (t.start < 0 && Math.abs(t.last - t.start) > 3.5) bad.add("nao para em pe na areia " + t);
                e.discard();
            });
            test.assertTrue(top[0] > 0.8, "sem onda na praia");
            test.assertTrue(bad.isEmpty(), bad.toString());
            test.succeed();
        });
    }

    /** Where the hardest breaker of the next two minutes comes down. */
    private static double breakers(ServerLevel l, double x) {
        var water = new SurfMotion.Sample();
        double best = 8, most = 0;
        for (double d = 3; d < 24; d++) for (int t = 0; t < 2300; t += 3)
            if (SurfWater.sample(l, x, SHORE - d, l.getGameTime() + t, 0, water) && water.breaking * water.crest > most) {
                most = water.breaking * water.crest;
                best = d;
            }
        say("quebra mais forte a %.0f blocos: %.2f", best, most);
        return best;
    }

    /** Held in the breakers: broadside it throws its passenger out, head on it does not. */
    @GameTest(templateNamespace = "minecraft", template = "igloo/top", batch = "praia2", timeoutTicks = 5000)
    public static void barco(GameTestHelper test) {
        if (skip(test, "barco")) return;
        var l = test.getLevel();
        var boats = new Boat[2];
        int[] thrown = {-1, -1};
        double[] place = new double[2];
        play(test, 2400, n -> {
            for (int i = 0; i < 2; i++) {
                double x = MIDDLE - 20 + 40 * i;
                if (n == 0) {
                    place[i] = breakers(l, x);
                    double z = SHORE - place[i];
                    boats[i] = new Boat(l, x, SEA, z);
                    l.addFreshEntity(boats[i]);
                    calm(l, EntityType.PIG, x, SEA, z).startRiding(boats[i], true);
                }
                if (thrown[i] < 0 && boats[i].getPassengers().isEmpty()) thrown[i] = n;
                if (thrown[i] >= 0) continue;
                boats[i].setPos(x, boats[i].getY(), SHORE - place[i]);
                boats[i].setYRot(i == 0 ? 90 : 0);
            }
            if (n < 2400) return;
            say("barco de lado a %.0f blocos: virou no tick %d; de frente: %s", place[0], thrown[0], thrown[1] < 0 ? "nao virou" : "virou no tick " + thrown[1]);
            for (var b : boats) { b.getPassengers().forEach(Entity::discard); b.discard(); }
            for (var e : l.getEntities(EntityType.PIG, p -> true)) e.discard();
            test.assertTrue(thrown[0] >= 0, "a onda nao virou o barco de lado");
            test.assertTrue(thrown[1] < 0, "virou o barco de frente");
            test.succeed();
        });
    }

    /** Hulls of every size left in the surf for two minutes, one of them at anchor, first calm and then in a storm. */
    @GameTest(templateNamespace = "minecraft", template = "igloo/top", batch = "praia3", timeoutTicks = 8000)
    public static void cascos(GameTestHelper test) {
        if (skip(test, "cascos")) return;
        var l = test.getLevel();
        var fleet = new LinkedHashMap<OpenSea.Craft, Track>();
        AnchorBlockEntity[] capstan = {null};
        play(test, 5000, n -> {
            if (n == 0) {
                int i = 0;
                for (var kind : List.of("jangada", "bote", "aberto")) {
                    var c = OpenSea.launch(l, kind, new BlockPos(MIDDLE - 100 + 25 * i++, SEA, SHORE - 20), OpenSea.hull(kind));
                    fleet.put(c, new Track(kind, off(c.at().z)));
                }
                var moored = OpenSea.launch(l, "ancorado", new BlockPos(MIDDLE - 20, SEA, SHORE - 34), OpenSea.moored());
                capstan[0] = OpenSea.capstan(l, moored);
                fleet.put(moored, new Track("ancorado", off(moored.at().z)));
                for (int k = 0; k < 2; k++) {
                    var s = ShipLauncher.launch(l, ResourceLocation.parse("sableseas:corsair"), new Vec3(MIDDLE + 25 + 50 * k, SEA, SHORE - 36), k * 90, CrewedShipEvent.Spawning.Reason.API).orElseThrow();
                    s.disband();
                    for (var holder : s.ship.getPlot().getLoadedChunks()) for (var be : holder.getChunk().getBlockEntities().values()) if (CrewRig.canvas(be)) CrewRig.set(be, 0);
                    var c = new OpenSea.Craft("corsario " + (k == 0 ? "de ponta" : "de lado"), s.ship, 1307);
                    fleet.put(c, new Track(c.name, off(c.at().z)));
                }
            }
            if (n == 60) say("ancora: %s", OpenSea.connect(l, capstan[0], ModBlocks.ANCHOR_HEAD_SMALL.get()));
            if (n == 90 && capstan[0].hasRope()) capstan[0].toggle();
            if (n == 2500) l.setWeatherParameters(0, 1_000_000, true, true);
            fleet.forEach((c, t) -> {
                if (c.ship.isRemoved()) return;
                c.watch(l);
                var p = c.at();
                t.at(new Vec3(p.x, p.y, p.z));
                if (n % 500 == 0) say("%d s %s: a %.1f blocos, quilha %.2f, prumo %.3f, agua %.2f", n / 20, c.name, t.last, c.keel(l), c.up(), c.water(l));
            });
            if (n < 5000) return;
            var bad = new ArrayList<String>();
            fleet.forEach((c, t) -> {
                say("%s; y de %.2f a %.2f, inclinou ate %.1f, agua ate %.2f", t, c.low, c.high, c.tilt, c.flood);
                if (t.fastest > 9 || c.high > SEA + 14 || c.ship.isRemoved()) bad.add(c.name + " jogado longe");
                if (c.blocks > 1000 && (c.tilt > 45 || c.up() < 0.7)) bad.add(c.name + " tombou");
                OpenSea.drop(c.ship);
            });
            test.assertTrue(bad.isEmpty(), bad.toString());
            test.succeed();
        });
    }

    /** A crew has to be able to leave a beach under sail, and to hold a course along it. */
    @GameTest(templateNamespace = "minecraft", template = "igloo/top", batch = "praia4", timeoutTicks = 5000)
    public static void tripulado(GameTestHelper test) {
        if (skip(test, "tripulado")) return;
        var l = test.getLevel();
        CrewShip[] ship = {null};
        OpenSea.Craft[] craft = {null};
        var way = new Track("corsario com tripulacao", 45);
        double[] err = {0};
        play(test, 1600, n -> {
            if (n == 0) {
                var s = ship[0] = ShipLauncher.launch(l, ResourceLocation.parse("sableseas:corsair"), new Vec3(X + 60, SEA, SHORE - 45), -90, CrewedShipEvent.Spawning.Reason.API).orElseThrow();
                CrewFleet.command(s, null);
                s.mood(CrewedShip.Mood.MANUAL);
                craft[0] = new OpenSea.Craft("corsario", s.ship, 1307);
            }
            var s = ship[0];
            if (n == 1) s.course(-90, .8, false);
            if (n == 500) s.course(180, .8, false);
            var p = craft[0].at();
            if (n > 40) craft[0].watch(l);
            way.at(new Vec3(p.x, p.y, p.z));
            if (n > 250 && n < 500) err[0] = Math.max(err[0], Math.abs(Seamanship.wrap(s.heading() + 90)));
            if (n % 100 == 0) say("tripulado %d s a %.1f blocos: %s", n / 20, way.last, ShipTrials.state(s));
            if (n < 1600) return;
            say("%s; rumo errou ate %.1f, inclinou ate %.1f, agua ate %.2f", way, err[0], craft[0].tilt, craft[0].flood);
            boolean alive = s.active();
            s.disband();
            OpenSea.drop(s.ship);
            test.assertTrue(alive, "perdeu a tripulacao");
            test.assertTrue(way.last > 70, "nao conseguiu sair da praia: " + way.last);
            test.assertTrue(craft[0].tilt < 30, "inclinou demais: " + craft[0].tilt);
            test.succeed();
        });
    }

    /** The same ship on the beach and far out, and twenty creatures in the surf. */
    @GameTest(templateNamespace = "minecraft", template = "igloo/top", batch = "praia5", timeoutTicks = 4000)
    public static void custo(GameTestHelper test) {
        if (skip(test, "custo")) return;
        var l = test.getLevel();
        var ships = new CrewShip[2];
        var herd = new ArrayList<Mob>();
        var spent = List.of(new ArrayList<Double>(), new ArrayList<Double>(), new ArrayList<Double>(), new ArrayList<Double>());
        long[] was = {0, 0};
        play(test, 1200, n -> {
            if (n == 0) {
                for (int k = 0; k < 2; k++) {
                    ships[k] = ShipLauncher.launch(l, ResourceLocation.parse("sableseas:corsair"), new Vec3(MIDDLE, SEA, SHORE - 34 - 130 * k), 45, CrewedShipEvent.Spawning.Reason.API).orElseThrow();
                    ships[k].disband();
                }
                for (int i = 0; i < 20; i++) herd.add(calm(l, EntityType.PIG, MIDDLE + 30 + 2 * i, SEA - 0.5, SHORE - 4 - i));
            }
            if (n < 200) return;
            if (n == 200) { was[0] = SurfServer.nanos; was[1] = SurfGrid.points; }
            if (n < 1200) {
                for (int k = 0; k < 2; k++) {
                    int which = (k + n) % 2;
                    long begin = System.nanoTime();
                    NavalPhysics.tick(l, ships[which].ship);
                    spent.get(which).add((System.nanoTime() - begin) / 1e6);
                }
                long begin = System.nanoTime();
                for (var e : herd) SurfForces.living(e, true, SEA, 0);
                spent.get(2).add((System.nanoTime() - begin) / 1e6);
                spent.get(3).add((SurfServer.nanos - was[0]) / 1e6);
                was[0] = SurfServer.nanos;
                return;
            }
            String[] names = {"casco na praia", "casco em alto mar", "20 bichos na agua", "cuidar das praias"};
            for (int i = 0; i < 4; i++) say("custo %s: mediana %.3f p95 %.3f pico %.3f ms por tick", names[i], at(spent.get(i), .5), at(spent.get(i), .95), at(spent.get(i), 1));
            say("custo: %.0f pontos da praia por tick de navio", (SurfGrid.points - was[1]) / 2000.0);
            for (var s : ships) OpenSea.drop(s.ship);
            herd.forEach(Entity::discard);
            test.assertTrue(at(spent.get(0), .5) - at(spent.get(1), .5) < 0.2 && at(spent.get(2), .5) < 0.1, "pesado demais");
            test.succeed();
        });
    }

    private static double at(List<Double> v, double share) {
        var s = v.stream().sorted().toList();
        return s.get(Math.min(s.size() - 1, (int) (share * s.size())));
    }

    /** A jetty built in front of the beach changes the waves behind it, without anybody asking. */
    @GameTest(templateNamespace = "minecraft", template = "igloo/top", batch = "praia6", timeoutTicks = 4000)
    public static void obra(GameTestHelper test) {
        if (skip(test, "obra")) return;
        var l = test.getLevel();
        float[] before = {0};
        int x0 = MIDDLE - 24;
        play(test, 900, n -> {
            if (n == 0) {
                before[0] = SurfWater.activity(l, MIDDLE, SHORE - 8);
                for (int x = x0; x < x0 + 48; x++) for (int z = SHORE - 16; z < SHORE - 13; z++) for (int y = floor(z) + 1; y <= SEA + 1; y++) l.setBlock(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState(), 2 | 16);
            }
            if (n < 800) { SurfWater.activity(l, MIDDLE, SHORE - 8); if (n > 100) try { Thread.sleep(1); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } return; }
            if (n > 800) { if (n == 900) test.succeed(); return; }
            float after = SurfWater.activity(l, MIDDLE, SHORE - 8);
            say("quebra-mar: a onda atras dele foi de %.2f para %.2f", before[0], after);
            for (int x = x0; x < x0 + 48; x++) for (int z = SHORE - 16; z < SHORE - 13; z++) for (int y = floor(z) + 1; y <= SEA + 1; y++)
                l.setBlock(new BlockPos(x, y, z), (y < SEA ? Blocks.WATER : Blocks.AIR).defaultBlockState(), 2 | 16);
            test.assertTrue(before[0] > 0.8f && after < before[0] * 0.6f, "o quebra-mar nao segurou a onda: " + before[0] + " " + after);
        });
    }

    private BeachTrials() {}
}
