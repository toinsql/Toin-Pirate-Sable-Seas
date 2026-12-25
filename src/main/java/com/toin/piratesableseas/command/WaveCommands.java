package com.toin.piratesableseas.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.client.GraphicsPreset;
import com.toin.piratesableseas.network.CurrentConfigSyncPayload;
import com.toin.piratesableseas.network.FoamConfigSyncPayload;
import com.toin.piratesableseas.ocean.RegionalSea;
import com.toin.piratesableseas.ocean.EnclosureMath;
import com.toin.piratesableseas.ocean.CoastalWaveField;
import com.toin.piratesableseas.ocean.CoastalWaveMath;
import com.toin.piratesableseas.ocean.ReturnCurrentMath;
import com.toin.piratesableseas.ocean.ShoreFoamMath;
import com.toin.piratesableseas.ocean.FoamSettings;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanConfig;
import com.toin.piratesableseas.ocean.OceanCurrents;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import com.toin.piratesableseas.ocean.StormFoamMath;
import com.toin.piratesableseas.ocean.WaterEnclosureDetector;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * In-game command handler for Toin Pirate Sable Seas.
 * <p>
 * Provides interactive control over ocean wave height, propagation speed, steepness/strength,
 * wind direction and speed, spectral octave count, stochastic randomness, spatial distance, seed, and atmospheric presets.
 */
public final class WaveCommands {

    private static final String[] PRESET_NAMES = Arrays.stream(OceanConfig.Preset.values())
            .map(p -> p.name().toLowerCase(Locale.ROOT))
            .toArray(String[]::new);

    private static final String[] CARDINAL_DIRECTIONS = {
            "N", "NE", "E", "SE", "S", "SW", "W", "NW",
            "NORTH", "NORTHEAST", "EAST", "SOUTHEAST", "SOUTH", "SOUTHWEST", "WEST", "NORTHWEST"
    };

    private WaveCommands() {}

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("sableseas")
                .executes(ctx -> showStatus(ctx.getSource()));

        // /sableseas info | status
        for(String weather:new String[]{"clear","rain","thunder"}) {
            root.then(Commands.literal("event").requires(src->src.hasPermission(2))
                    .then(Commands.literal(weather).then(Commands.argument("preset",StringArgumentType.word())
                    .suggests((ctx,b)->SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(
                            java.util.Arrays.stream(PRESET_NAMES),java.util.stream.Stream.of("reset")),b))
                    .executes(ctx->{
                        var src=ctx.getSource();
                        String name=StringArgumentType.getString(ctx,"preset");
                        String key=biome(src)+"@"+weather;
                        try {
                            RegionalSea.change(key,name.equals("reset")?null:
                                    OceanConfig.Preset.valueOf(name.toUpperCase(Locale.ROOT)).applyTo(local(src)));
                        } catch(IllegalArgumentException ex) {src.sendFailure(Component.literal("Preset inválido"));return 0;}
                        src.sendSuccess(()->Component.literal(key+" → "+name),true);
                        return 1;
                    }))));
        }
        root.then(Commands.literal("info").executes(ctx -> showStatus(ctx.getSource())));
        root.then(Commands.literal("status").executes(ctx -> showStatus(ctx.getSource())));
        root.then(Commands.literal("coastal").executes(ctx -> showCoastalStatus(ctx.getSource())));
        root.then(SubLevelDebugCommand.build());
        root.then(FloodDebugCommand.build());

        // /sableseas preset <calm|gentle|normal|rough|stormy|hurricane>
        root.then(Commands.literal("preset")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(PRESET_NAMES, builder))
                        .executes(ctx -> setPreset(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));

        // /sableseas reset
        root.then(Commands.literal("reset")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> resetDefaults(ctx.getSource())));

        // /sableseas wave ...
        LiteralArgumentBuilder<CommandSourceStack> wave = Commands.literal("wave")
                .requires(src -> src.hasPermission(2));

        // /sableseas wave height <0.0 - 5.0>
        wave.then(Commands.literal("height")
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 5.0))
                        .executes(ctx -> setHeight(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));

        // /sableseas wave speed <0.1 - 4.0>
        wave.then(Commands.literal("speed")
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.1, 4.0))
                        .executes(ctx -> setSpeed(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));

        // /sableseas wave strength | steepness <0.0 - 1.5>
        wave.then(Commands.literal("strength")
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 1.5))
                        .executes(ctx -> setSteepness(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));
        wave.then(Commands.literal("steepness")
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 1.5))
                        .executes(ctx -> setSteepness(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));

        // /sableseas wave wind <degrees | direction>
        wave.then(Commands.literal("wind")
                .then(Commands.argument("heading", StringArgumentType.string())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(CARDINAL_DIRECTIONS, builder))
                        .executes(ctx -> setWind(ctx.getSource(), StringArgumentType.getString(ctx, "heading")))));

        // /sableseas wave windspeed <1.0 - 50.0>
        wave.then(Commands.literal("windspeed")
                .then(Commands.argument("speed", DoubleArgumentType.doubleArg(1.0, 50.0))
                        .executes(ctx -> setWindSpeed(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "speed")))));

        // /sableseas wave octaves <4 - 16>
        wave.then(Commands.literal("octaves")
                .then(Commands.argument("count", IntegerArgumentType.integer(4, 16))
                        .executes(ctx -> setOctaves(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "count")))));

        // /sableseas wave randomness <0.0+> (unbounded upper limit)
        wave.then(Commands.literal("randomness")
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0))
                        .executes(ctx -> setRandomness(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));

        // /sableseas wave distance <2.0 - 500.0>
        wave.then(Commands.literal("distance")
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(2.0, 500.0))
                        .executes(ctx -> setDistance(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));

        // /sableseas wave width <0.5 - 3.0> (widens base/trough without blunting crest)
        wave.then(Commands.literal("width")
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.5, 3.0))
                        .executes(ctx -> setWidth(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));

        // /sableseas wave sharpness <0.5 - 3.0> (sharpens crests)
        wave.then(Commands.literal("sharpness")
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.5, 3.0))
                        .executes(ctx -> setSharpness(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));

        // /sableseas wave seed <number | random>
        wave.then(Commands.literal("seed")
                .then(Commands.argument("value", StringArgumentType.word())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(new String[]{"random", "123456789"}, builder))
                        .executes(ctx -> setSeed(ctx.getSource(), StringArgumentType.getString(ctx, "value")))));

        root.then(wave);

        // /sableseas foam <density|opacity|contrast|scale|height|concentration|spacing|lifetime|strength> <value>
        // /sableseas foam storm <threshold>
        // /sableseas foam reset | status
        LiteralArgumentBuilder<CommandSourceStack> foam = Commands.literal("foam")
                .executes(ctx -> showFoam(ctx.getSource()));
        foam.then(Commands.literal("status").executes(ctx -> showFoam(ctx.getSource())));
        foam.then(Commands.literal("reset").requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    broadcastFoam(FoamSettings.DEFAULT);
                    StormFoamMath.resetTriggerThreshold();
                    SableSeasConfig.whitecapsDensity.set(1.0);
                    SableSeasConfig.whitecapsQuantity.set(1.0);
                    SableSeasConfig.whitecapsConcentration.set(1.0);
                    SableSeasConfig.whitecapsSeparation.set(1.0);
                    SableSeasConfig.enableWhitecaps.set(true);
                    try {
                        SableSeasConfig.CLIENT_SPEC.save();
                    } catch (Throwable ignored) {}
                    ctx.getSource().sendSuccess(() -> Component.literal("§a[SableSeas] Ocean foam settings reset to default."), true);
                    return 1;
                }));
        foam.then(Commands.literal("storm").requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    double current = StormFoamMath.getTriggerThreshold();
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                            "§a[SableSeas] Storm whitecap trigger threshold is §f%.2fx §7(default 0.50x)", current)), false);
                    return 1;
                })
                .then(Commands.argument("threshold", DoubleArgumentType.doubleArg(0.1, 10.0))
                        .executes(ctx -> setStormThreshold(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "threshold")))));
        for (String key : FoamSettings.KEYS) {
            foam.then(Commands.literal(key).requires(src -> src.hasPermission(2))
                    .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0))
                            .executes(ctx -> setFoam(ctx.getSource(), key, DoubleArgumentType.getDouble(ctx, "value")))));
        }
        foam.then(buildWhitecapsCommand());

        foam.then(Commands.literal("whitecapsdensity")
                .executes(ctx -> showWhitecapsDensity(ctx.getSource()))
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 2.0))
                        .executes(ctx -> setWhitecapsDensity(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));
        foam.then(Commands.literal("whitecapsquantity")
                .executes(ctx -> showWhitecapsQuantity(ctx.getSource()))
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 3.0))
                        .executes(ctx -> setWhitecapsQuantity(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));
        foam.then(Commands.literal("whitecapsconcentration")
                .executes(ctx -> showWhitecapsConcentration(ctx.getSource()))
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.1, 3.0))
                        .executes(ctx -> setWhitecapsConcentration(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));
        foam.then(Commands.literal("whitecapsseparation")
                .executes(ctx -> showWhitecapsSeparation(ctx.getSource()))
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.2, 3.0))
                        .executes(ctx -> setWhitecapsSeparation(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));

        root.then(buildWhitecapsCommand());
        root.then(foam);

        // /sableseas lake <maxreduction|status|clear>
        LiteralArgumentBuilder<CommandSourceStack> lake = Commands.literal("lake")
                .requires(src -> src.hasPermission(2));
        lake.then(Commands.literal("status")
                .executes(ctx -> showLakeStatus(ctx.getSource())));
        lake.then(Commands.literal("clear")
                .executes(ctx -> clearLakeCache(ctx.getSource())));
        lake.then(Commands.literal("maxreduction")
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.90, 1.00))
                        .executes(ctx -> setMaxLakeReduction(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));
        root.then(lake);

        // /sableseas current <on|off|strength|scale|status>
        LiteralArgumentBuilder<CommandSourceStack> current = Commands.literal("current")
                .executes(ctx -> showCurrentStatus(ctx.getSource()));
        current.then(Commands.literal("status")
                .executes(ctx -> showCurrentStatus(ctx.getSource())));
        current.then(Commands.literal("on").requires(src -> src.hasPermission(2))
                .executes(ctx -> setCurrentEnabled(ctx.getSource(), true)));
        current.then(Commands.literal("off").requires(src -> src.hasPermission(2))
                .executes(ctx -> setCurrentEnabled(ctx.getSource(), false)));
        current.then(Commands.literal("strength").requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                            "§a[SableSeas] Ocean current strength is §f%.3f b/t §7(range 0.00..0.30)",
                            OceanCurrents.getStrength())), false);
                    return 1;
                })
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 0.3))
                        .executes(ctx -> setCurrentStrength(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));
        current.then(Commands.literal("scale").requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                            "§a[SableSeas] Ocean current scale is §f%.1f blocks §7(range 100..4000)",
                            OceanCurrents.getScale())), false);
                    return 1;
                })
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(100.0, 4000.0))
                        .executes(ctx -> setCurrentScale(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));
        root.then(current);

        dispatcher.register(root);
    }

    private static int showCoastalStatus(CommandSourceStack src) {
        Vec3 pos = src.getPosition();
        ServerLevel level = src.getLevel();
        double[] sample = new double[CoastalWaveMath.SAMPLE_SIZE];
        GerstnerOcean.sampleCoastalSurface(level, pos.x, pos.z, level.getGameTime(), 0.0f, sample);
        String type = switch ((int) sample[13]) {
            case CoastalWaveMath.LOW_SHORE -> "low shore";
            case CoastalWaveMath.HIGH_WALL -> "high wall";
            default -> "unknown / no eligible shore";
        };
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "[SableSeas] Coast: %s, distance=%.2f, activity=%.3f, height=%.3f, confidence=%.3f, return=%.4f blocks/tick; %s",
                type, sample[10], sample[4], sample[0], sample[12], ReturnCurrentMath.speed(sample),
                CoastalWaveField.describe(level, pos.x, pos.z))), false);
        return 1;
    }

    private static void broadcastFoam(FoamSettings settings) {
        FoamSettings.set(settings);
        try {
            PacketDistributor.sendToAllPlayers(new FoamConfigSyncPayload(settings));
        } catch (Throwable ignored) {}
    }

    private static int setFoam(CommandSourceStack src, String key, double value) {
        FoamSettings next = FoamSettings.get().with(key, value);
        broadcastFoam(next);
        double applied = next.get(key);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean foam %s set to §f%.2f §7(clamped to valid range)", key, applied)), true);
        return 1;
    }

    private static int setStormThreshold(CommandSourceStack src, double value) {
        StormFoamMath.setTriggerThreshold(value);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Storm foam trigger threshold set to §f%.2fx §7(active when heightMultiplier >= %.2fx)",
                value, value)), true);
        return 1;
    }

    private static int showFoam(CommandSourceStack src) {
        FoamSettings f = FoamSettings.get();
        src.sendSuccess(() -> Component.literal("=== Ocean Foam ===").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Density: §f%.2f  §7Opacity: §f%.2f  §7Brightness: §f%.2f  §7Contrast: §f%.2f  §7Texture scale: §f%.2f",
                f.density(), f.opacity(), f.brightness(), f.contrast(), f.textureScale())), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Height gain: §f%.2f  §7Concentration: §f%.2f  §7Patch spacing: §f%.1f blocks  §7Lifetime: §f%.2fx  §7Strength: §f%.2fx",
                f.heightGain(), f.concentration(), f.spacing(), f.lifetime(), f.strength())), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Wave drift: §f%.2fx  §7Foam mixing: §f%.2fx  §7Wave stretch: §f%.2fx  §7Storm threshold: §f%.2fx",
                f.drift(), f.mixing(), f.stretch(), StormFoamMath.getTriggerThreshold())), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Ambient whitecaps: §f%s  §7Density: §f%.2fx  §7Quantity: §f%.2fx  §7Concentration: §f%.2fx  §7Separation: §f%.2fx",
                SableSeasConfig.Resolved.enableWhitecaps() ? "ON" : "OFF",
                SableSeasConfig.Resolved.whitecapsDensity(),
                SableSeasConfig.Resolved.whitecapsQuantity(),
                SableSeasConfig.Resolved.whitecapsConcentration(),
                SableSeasConfig.Resolved.whitecapsSeparation())), false);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildWhitecapsCommand() {
        return Commands.literal("whitecaps")
                .executes(ctx -> showWhitecaps(ctx.getSource()))
                .then(Commands.literal("density")
                        .executes(ctx -> showWhitecapsDensity(ctx.getSource()))
                        .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 2.0))
                                .executes(ctx -> setWhitecapsDensity(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))))
                .then(Commands.literal("quantity")
                        .executes(ctx -> showWhitecapsQuantity(ctx.getSource()))
                        .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 3.0))
                                .executes(ctx -> setWhitecapsQuantity(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))))
                .then(Commands.literal("concentration")
                        .executes(ctx -> showWhitecapsConcentration(ctx.getSource()))
                        .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.1, 3.0))
                                .executes(ctx -> setWhitecapsConcentration(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))))
                .then(Commands.literal("separation")
                        .executes(ctx -> showWhitecapsSeparation(ctx.getSource()))
                        .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.2, 3.0))
                                .executes(ctx -> setWhitecapsSeparation(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))))
                .then(Commands.argument("enabled", BoolArgumentType.bool())
                        .executes(ctx -> setFoamWhitecaps(ctx.getSource(), BoolArgumentType.getBool(ctx, "enabled"))));
    }

    private static int showWhitecaps(CommandSourceStack src) {
        boolean enabled = SableSeasConfig.Resolved.enableWhitecaps();
        double density = SableSeasConfig.Resolved.whitecapsDensity();
        double quantity = SableSeasConfig.Resolved.whitecapsQuantity();
        double concentration = SableSeasConfig.Resolved.whitecapsConcentration();
        double separation = SableSeasConfig.Resolved.whitecapsSeparation();
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ambient whitecaps are §f%s §7(density: §f%.2fx§7, quantity: §f%.2fx§7, concentration: §f%.2fx§7, separation: §f%.2fx§7)",
                enabled ? "ENABLED" : "DISABLED", density, quantity, concentration, separation)), false);
        return 1;
    }

    private static int showWhitecapsDensity(CommandSourceStack src) {
        double current = SableSeasConfig.Resolved.whitecapsDensity();
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ambient whitecaps density is §f%.2fx §7(range 0.00..2.00, default 1.00x)",
                current)), false);
        return 1;
    }

    private static int setWhitecapsDensity(CommandSourceStack src, double density) {
        double clamped = Math.max(0.0, Math.min(2.0, density));
        SableSeasConfig.whitecapsDensity.set(clamped);
        try {
            SableSeasConfig.CLIENT_SPEC.save();
        } catch (Throwable ignored) {}
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ambient whitecaps density set to §f%.2fx §7(range 0.00..2.00)",
                clamped)), true);
        return 1;
    }

    private static int showWhitecapsQuantity(CommandSourceStack src) {
        double current = SableSeasConfig.Resolved.whitecapsQuantity();
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ambient whitecaps quantity is §f%.2fx §7(range 0.00..3.00, default 1.00x)",
                current)), false);
        return 1;
    }

    private static int setWhitecapsQuantity(CommandSourceStack src, double quantity) {
        double clamped = Math.max(0.0, Math.min(3.0, quantity));
        SableSeasConfig.whitecapsQuantity.set(clamped);
        try {
            SableSeasConfig.CLIENT_SPEC.save();
        } catch (Throwable ignored) {}
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ambient whitecaps quantity set to §f%.2fx §7(range 0.00..3.00)",
                clamped)), true);
        return 1;
    }

    private static int showWhitecapsConcentration(CommandSourceStack src) {
        double current = SableSeasConfig.Resolved.whitecapsConcentration();
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ambient whitecaps concentration is §f%.2fx §7(range 0.10..3.00, default 1.00x)",
                current)), false);
        return 1;
    }

    private static int setWhitecapsConcentration(CommandSourceStack src, double concentration) {
        double clamped = Math.max(0.1, Math.min(3.0, concentration));
        SableSeasConfig.whitecapsConcentration.set(clamped);
        try {
            SableSeasConfig.CLIENT_SPEC.save();
        } catch (Throwable ignored) {}
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ambient whitecaps concentration set to §f%.2fx §7(range 0.10..3.00)",
                clamped)), true);
        return 1;
    }

    private static int showWhitecapsSeparation(CommandSourceStack src) {
        double current = SableSeasConfig.Resolved.whitecapsSeparation();
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ambient whitecaps separation is §f%.2fx §7(range 0.20..3.00, default 1.00x)",
                current)), false);
        return 1;
    }

    private static int setWhitecapsSeparation(CommandSourceStack src, double separation) {
        double clamped = Math.max(0.2, Math.min(3.0, separation));
        SableSeasConfig.whitecapsSeparation.set(clamped);
        try {
            SableSeasConfig.CLIENT_SPEC.save();
        } catch (Throwable ignored) {}
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ambient whitecaps separation set to §f%.2fx §7(range 0.20..3.00)",
                clamped)), true);
        return 1;
    }

    private static int setFoamWhitecaps(CommandSourceStack src, boolean enabled) {
        SableSeasConfig.enableWhitecaps.set(enabled);
        try {
            SableSeasConfig.CLIENT_SPEC.save();
        } catch (Throwable ignored) {}
        src.sendSuccess(() -> Component.literal(
                "§a[SableSeas] Ambient whitecaps " + (enabled ? "enabled" : "disabled") + "."), true);
        return 1;
    }

    private static void broadcastCurrent() {
        try {
            PacketDistributor.sendToAllPlayers(CurrentConfigSyncPayload.current());
        } catch (Throwable ignored) {}
    }

    private static int setCurrentEnabled(CommandSourceStack src, boolean enabled) {
        OceanCurrents.setEnabled(enabled);
        broadcastCurrent();
        src.sendSuccess(() -> Component.literal(
                "§a[SableSeas] Ocean currents " + (enabled ? "enabled" : "disabled") + "."), true);
        return 1;
    }

    private static int setCurrentStrength(CommandSourceStack src, double value) {
        OceanCurrents.setStrength(value);
        broadcastCurrent();
        double applied = OceanCurrents.getStrength();
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean current strength set to §f%.3f b/t §7(~%.1f m/s)",
                applied, applied * 20.0)), true);
        return 1;
    }

    private static int setCurrentScale(CommandSourceStack src, double value) {
        OceanCurrents.setScale(value);
        broadcastCurrent();
        double applied = OceanCurrents.getScale();
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean current scale set to §f%.1f blocks",
                applied)), true);
        return 1;
    }

    private static int showCurrentStatus(CommandSourceStack src) {
        ServerLevel level = src.getLevel();
        Vec3 pos = src.getPosition();
        long seed = RegionalSea.config(pos.x,pos.z).seed();
        double timeTicks = level != null ? level.getGameTime() : GerstnerOcean.getCurrentWorldTime();
        float waveFactor = level != null ? OceanEnvironment.getWaveFactor(level, pos.x, pos.z) : 1.0f;
        OceanCurrents.Current c = OceanCurrents.sampleWithShore(seed, pos.x, pos.z, timeTicks, waveFactor);
        double speed = c.speed();
        double speedMps = speed * 20.0;
        double headingDeg = (Math.toDegrees(Math.atan2(c.vz(), c.vx())) + 360.0) % 360.0;

        src.sendSuccess(() -> Component.literal("=== Ocean Current Status ===")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Enabled: %s  §7Strength: §f%.3f b/t §7(~%.1f m/s)  §7Scale: §f%.1f blocks  §7TimeScale: §f%.6f",
                OceanCurrents.isEnabled() ? "§aON" : "§cOFF",
                OceanCurrents.getStrength(), OceanCurrents.getStrength() * 20.0,
                OceanCurrents.getScale(), OceanCurrents.getTimeScale())), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Position: §f(%.1f, %.1f)  §7Wave factor: §f%.2f",
                pos.x, pos.z, waveFactor)), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Current Vector: §f(%.4f, %.4f) b/t  §7Speed: §f%.3f b/t §7(§f%.2f m/s§7)  §7Heading: §f%.1f°",
                c.vx(), c.vz(), speed, speedMps, headingDeg)), false);
        return 1;
    }

    private static String biome(CommandSourceStack src) {
        return RegionalSea.key(src.getLevel(),net.minecraft.core.BlockPos.containing(src.getPosition()));
    }
    private static OceanConfig local(CommandSourceStack src) { return RegionalSea.base(biome(src)); }
    private static void broadcast(CommandSourceStack src,OceanConfig config) {
        String key=biome(src);
        RegionalSea.change(key,config);
        src.sendSuccess(()->Component.literal("§b[SableSeas] "+key),false);
    }

    private static int showStatus(CommandSourceStack src) {
        OceanConfig cfg = RegionalSea.effective(biome(src));
        String cardinal = getCardinalDirection(cfg.windAngle());

        src.sendSuccess(() -> Component.literal("=== Sable Seas • "+biome(src)+" ===")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Wave Height: §f%.2fx  §7Wave Speed: §f%.2fx  §7Steepness/Strength: §f%.2fx",
                cfg.heightScale(), cfg.speedScale(), cfg.steepnessScale())), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Wind Heading: §f%.1f° (%s)  §7Wind Speed: §f%.1f m/s",
                cfg.windAngle(), cardinal, cfg.windSpeed())), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Octaves: §f%d  §7Randomness: §f%.2fx  §7Distance: §f%.1f blocks  §7Width: §f%.2fx  §7Sharpness: §f%.2fx",
                cfg.octaves(), cfg.randomness(), cfg.distance(), cfg.widthScale(), cfg.sharpnessScale())), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Seed: §f0x%X  §7Weather Factor: §f%.2fx  §7Sea Level: §fY=%.1f",
                cfg.seed(), GerstnerOcean.getWeatherIntensity(), GerstnerOcean.getSeaLevel())), false);

        return 1;
    }

    private static int setHeight(CommandSourceStack src, double value) {
        OceanConfig next = local(src).withHeightScale(value);
        broadcast(src,next);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean wave height scale set to §f%.2fx", value)), true);
        return 1;
    }

    private static int setSpeed(CommandSourceStack src, double value) {
        OceanConfig next = local(src).withSpeedScale(value);
        broadcast(src,next);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean wave speed scale set to §f%.2fx", value)), true);
        return 1;
    }

    private static int setSteepness(CommandSourceStack src, double value) {
        OceanConfig next = local(src).withSteepnessScale(value);
        broadcast(src,next);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean wave steepness/strength set to §f%.2fx", value)), true);
        return 1;
    }

    private static int setWindSpeed(CommandSourceStack src, double value) {
        OceanConfig next = local(src).withWindSpeed(value);
        broadcast(src,next);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean wind speed set to §f%.1f m/s (spectral peak wavelength updated)", value)), true);
        return 1;
    }

    private static int setOctaves(CommandSourceStack src, int value) {
        OceanConfig next = local(src).withOctaves(value);
        broadcast(src,next);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean spectral octave count set to §f%d", value)), true);
        return 1;
    }

    private static int setRandomness(CommandSourceStack src, double value) {
        OceanConfig next = local(src).withRandomness(value);
        broadcast(src,next);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean wave randomness & spread set to §f%.2fx", value)), true);
        return 1;
    }

    private static int setDistance(CommandSourceStack src, double value) {
        OceanConfig next = local(src).withDistance(value);
        broadcast(src,next);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean wave variation distance set to §f%.1f blocks", value)), true);
        return 1;
    }

    private static int setWidth(CommandSourceStack src, double value) {
        OceanConfig next = local(src).withWidthScale(value);
        broadcast(src,next);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean wave base/trough width set to §f%.2fx §7(crest curvature preserved)", value)), true);
        return 1;
    }

    private static int setSharpness(CommandSourceStack src, double value) {
        OceanConfig next = local(src).withSharpnessScale(value);
        broadcast(src,next);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean wave crest sharpness scale set to §f%.2fx", next.sharpnessScale())), true);
        return 1;
    }

    private static int setSeed(CommandSourceStack src, String input) {
        long seed;
        if (input.equalsIgnoreCase("random")) {
            seed = new Random().nextLong();
        } else {
            try {
                if (input.startsWith("0x") || input.startsWith("0X")) {
                    seed = Long.parseUnsignedLong(input.substring(2), 16);
                } else {
                    seed = Long.parseLong(input);
                }
            } catch (NumberFormatException e) {
                src.sendFailure(Component.literal("§c[SableSeas] Invalid seed format. Provide a number or 'random'."));
                return 0;
            }
        }
        OceanConfig next = local(src).withSeed(seed);
        broadcast(src,next);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean spectrum seed set to §f0x%X", seed)), true);
        return 1;
    }

    private static int setWind(CommandSourceStack src, String input) {
        Double angle = parseWindAngle(input);
        if (angle == null) {
            src.sendFailure(Component.literal("§c[SableSeas] Invalid wind direction: " + input + ". Use degrees (0-360) or N/NE/E/SE/S/SW/W/NW."));
            return 0;
        }

        OceanConfig next = local(src).withWindAngle(angle);
        broadcast(src,next);
        String cardinal = getCardinalDirection(angle);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Ocean wind direction set to §f%.1f° (%s)", angle, cardinal)), true);
        return 1;
    }

    private static int setPreset(CommandSourceStack src, String name) {
        OceanConfig.Preset preset;
        try {
            preset = OceanConfig.Preset.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            src.sendFailure(Component.literal("§c[SableSeas] Unknown preset: " + name + ". Available: calm, gentle, normal, rough, stormy, hurricane."));
            return 0;
        }

        OceanConfig next = preset.applyTo(local(src));
        broadcast(src,next);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Applied ocean preset: §e%s §7(Height: %.2fx, Speed: %.2fx, Steepness: %.2fx, Distance: %.1fb, Width: %.2fx, Wind: %.1f m/s)",
                preset.name(), next.heightScale(), next.speedScale(), next.steepnessScale(), next.distance(), next.widthScale(), next.windSpeed())), true);
        return 1;
    }

    private static int resetDefaults(CommandSourceStack src) {
        broadcast(src,null);
        src.sendSuccess(() -> Component.literal("§a[SableSeas] Ocean wave settings reset to default."), true);
        return 1;
    }

    private static Double parseWindAngle(String str) {
        String clean = str.trim().toUpperCase(Locale.ROOT);
        return switch (clean) {
            case "E", "EAST" -> 0.0;
            case "SE", "SOUTHEAST" -> 45.0;
            case "S", "SOUTH" -> 90.0;
            case "SW", "SOUTHWEST" -> 135.0;
            case "W", "WEST" -> 180.0;
            case "NW", "NORTHWEST" -> 225.0;
            case "N", "NORTH" -> 270.0;
            case "NE", "NORTHEAST" -> 315.0;
            default -> {
                try {
                    double deg = Double.parseDouble(clean);
                    yield ((deg % 360.0) + 360.0) % 360.0;
                } catch (NumberFormatException ignored) {
                    yield null;
                }
            }
        };
    }

    private static String getCardinalDirection(double angleDeg) {
        double normalized = ((angleDeg % 360.0) + 360.0) % 360.0;
        if (normalized >= 337.5 || normalized < 22.5) return "E";
        if (normalized < 67.5) return "SE";
        if (normalized < 112.5) return "S";
        if (normalized < 157.5) return "SW";
        if (normalized < 202.5) return "W";
        if (normalized < 247.5) return "NW";
        if (normalized < 292.5) return "N";
        return "NE";
    }

    private static int setMaxLakeReduction(CommandSourceStack src, double value) {
        OceanEnvironment.setMaxLakeReduction(value);
        SableSeasMod.resyncAllPlayers(src.getServer());
        float applied = OceanEnvironment.getMaxLakeReduction();
        float multiplier = EnclosureMath.amplitudeMultiplier(applied);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "§a[SableSeas] Lake enclosure maximum reduction set to §f%.1f%% §7(amplitude multiplier: §f%.2fx§7). Resynced to clients.",
                applied * 100.0f, multiplier)), true);
        return 1;
    }

    private static int clearLakeCache(CommandSourceStack src) {
        OceanEnvironment.clearCache();
        SableSeasMod.resyncAllPlayers(src.getServer());
        src.sendSuccess(() -> Component.literal(
                "§a[SableSeas] Lake enclosure cache cleared and resynced to clients."), true);
        return 1;
    }

    private static int showLakeStatus(CommandSourceStack src) {
        ServerLevel level = src.getLevel();
        Vec3 pos = src.getPosition();
        int chunkX = ((int) Math.floor(pos.x)) >> 4;
        int chunkZ = ((int) Math.floor(pos.z)) >> 4;

        WaterEnclosureDetector.EnclosureResult result =
                WaterEnclosureDetector.evaluateChunkEnclosure(level, chunkX, chunkZ, OceanEnvironment.getMaxLakeReduction());

        int count = (result.north() ? 1 : 0) + (result.south() ? 1 : 0) + (result.east() ? 1 : 0) + (result.west() ? 1 : 0);
        List<String> hitList = new ArrayList<>();
        if (result.north()) hitList.add(result.distNorth() >= 0 ? "North (" + result.distNorth() + "m)" : "North");
        if (result.south()) hitList.add(result.distSouth() >= 0 ? "South (" + result.distSouth() + "m)" : "South");
        if (result.east()) hitList.add(result.distEast() >= 0 ? "East (" + result.distEast() + "m)" : "East");
        if (result.west()) hitList.add(result.distWest() >= 0 ? "West (" + result.distWest() + "m)" : "West");
        String dirText = hitList.isEmpty() ? "None (Open Ocean)" : String.join(", ", hitList);

        String depthText;
        if (result.waterDepth() < 0) {
            depthText = "Unknown";
        } else if (result.waterDepth() <= EnclosureMath.SHALLOW_WATER_DEPTH_THRESHOLD) {
            depthText = String.format(Locale.ROOT, "%d blocks (Shallow <= %dm -> 95%% dampening)", result.waterDepth(), EnclosureMath.SHALLOW_WATER_DEPTH_THRESHOLD);
        } else {
            depthText = String.format(Locale.ROOT, "%d blocks (Deep > %dm)", result.waterDepth(), EnclosureMath.SHALLOW_WATER_DEPTH_THRESHOLD);
        }

        src.sendSuccess(() -> Component.literal("=== Lake Enclosure Status ===")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Chunk: §f[%d, %d]  §7Position: §f(%.1f, %.1f)",
                chunkX, chunkZ, pos.x, pos.z)), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Water Depth: §f%s",
                depthText)), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Directions with land: §f%d / 4 §7[%s]",
                count, dirText)), false);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                " §7Detected Reduction: §f%.1f%%  §7Wave Amplitude Multiplier: §f%.2fx",
                result.reduction() * 100.0f, result.amplitude())), false);

        return 1;
    }

    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("sableseas");
        root.then(Commands.literal("coastclient").executes(ctx -> showClientCoastalStatus(ctx.getSource())));
        root.then(Commands.literal("quality")
                .executes(ctx -> showQuality(ctx.getSource()))
                .then(Commands.argument("preset", StringArgumentType.word())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(new String[]{"auto", "fraco", "medio", "bonito", "ultra", "personalizado"}, builder))
                        .executes(ctx -> setQuality(ctx.getSource(), StringArgumentType.getString(ctx, "preset")))));

        LiteralArgumentBuilder<CommandSourceStack> clientFoam = Commands.literal("foam");
        clientFoam.then(buildWhitecapsCommand());

        clientFoam.then(Commands.literal("whitecapsdensity")
                .executes(ctx -> showWhitecapsDensity(ctx.getSource()))
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 2.0))
                        .executes(ctx -> setWhitecapsDensity(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));
        clientFoam.then(Commands.literal("whitecapsquantity")
                .executes(ctx -> showWhitecapsQuantity(ctx.getSource()))
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 3.0))
                        .executes(ctx -> setWhitecapsQuantity(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));
        clientFoam.then(Commands.literal("whitecapsconcentration")
                .executes(ctx -> showWhitecapsConcentration(ctx.getSource()))
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.1, 3.0))
                        .executes(ctx -> setWhitecapsConcentration(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));
        clientFoam.then(Commands.literal("whitecapsseparation")
                .executes(ctx -> showWhitecapsSeparation(ctx.getSource()))
                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.2, 3.0))
                        .executes(ctx -> setWhitecapsSeparation(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "value")))));
        root.then(clientFoam);

        root.then(buildWhitecapsCommand());

        event.getDispatcher().register(root);
    }

    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    private static int showClientCoastalStatus(CommandSourceStack src) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return 0;
        Vec3 pos = mc.player.position();
        long tick = mc.level.getGameTime();
        float partial = GerstnerOcean.getCurrentPartialTick();
        double[] sample = new double[CoastalWaveMath.SAMPLE_SIZE];
        GerstnerOcean.sampleCoastalSurface(mc.level, pos.x, pos.z, tick, partial, sample);
        float foam = (int) sample[13] == CoastalWaveMath.LOW_SHORE
                ? ShoreFoamMath.sample(pos.x, pos.z, sample[10], sample[11], sample[12], sample[5], sample[6],
                        tick + partial, RegionalSea.config(pos.x,pos.z).speedScale(),
                        RegionalSea.config(pos.x,pos.z).heightScale() * GerstnerOcean.getWeatherIntensity()) : 0.0f;
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "[SableSeas] Client coast: type=%d, distance=%.2f, activity=%.3f, height=%.3f, foam=%.3f; %s",
                (int) sample[13], sample[10], sample[4], sample[0], foam,
                CoastalWaveField.describe(mc.level, pos.x, pos.z))), false);
        return 1;
    }

    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    private static int setQuality(CommandSourceStack src, String name) {
        // The names of the older presets still work.
        var choice = switch (name.toUpperCase(Locale.ROOT)) {
            case "LOW" -> "FRACO";
            case "MEDIUM" -> "MEDIO";
            case "HIGH" -> "BONITO";
            case "CUSTOM" -> "PERSONALIZADO";
            default -> name.toUpperCase(Locale.ROOT);
        };
        com.toin.piratesableseas.client.Quality.Choice picked;
        try {
            picked = com.toin.piratesableseas.client.Quality.Choice.valueOf(choice);
        } catch (IllegalArgumentException e) {
            src.sendFailure(Component.literal("§c[Sable Seas] Não conheço o perfil " + name + ". Use auto, fraco, medio, bonito, ultra ou personalizado."));
            return 0;
        }
        SableSeasConfig.preset.set(GraphicsPreset.HIGH);
        try {
            SableSeasConfig.CLIENT_SPEC.save();
        } catch (Throwable ignored) {}
        com.toin.piratesableseas.client.Quality.choose(picked);
        return showQuality(src);
    }

    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    private static int showQuality(CommandSourceStack src) {
        var now = com.toin.piratesableseas.client.Quality.picked();
        String why = com.toin.piratesableseas.client.Quality.reason();
        src.sendSuccess(() -> Component.literal("§a[Sable Seas] Perfil em uso: §e" + now
                + (why.isEmpty() ? "" : "§7 (" + why + ")") + "§7. As texturas mudam depois do F3+T."), false);
        return 1;
    }
}
