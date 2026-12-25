package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;

/** One file in data/&lt;mod&gt;/sableseas_ships/. Everything has a default except the structure and the crew. */
public record ShipDefinition(List<String> requiredMods,Component name,Model model,Handling handling,Behavior behavior,
        Gunnery gunnery,List<Hand> crew,List<Post> posts,List<Spawn> spawns,Allegiance allegiance,List<Habits.Entry<?>> habits,List<Escort> escorts) {

    /** What the ship looks like. The palette swaps let several ships share one structure. */
    public record Model(List<Variant> structures,Direction bow,Optional<Double> waterline,List<List<BlockPos>> glue,
            Map<ResourceLocation,ResourceLocation> replace,Optional<Sailcloth> sails) {
        static final Codec<Model> CODEC=RecordCodecBuilder.create(i->i.group(
                Fields.list(Variant.CODEC).fieldOf("structure").forGetter(Model::structures),
                Direction.CODEC.optionalFieldOf("bow",Direction.NORTH).forGetter(Model::bow),
                Codec.DOUBLE.optionalFieldOf("waterline").forGetter(Model::waterline),
                BlockPos.CODEC.listOf().listOf().optionalFieldOf("glue",List.of()).forGetter(Model::glue),
                Codec.unboundedMap(ResourceLocation.CODEC,ResourceLocation.CODEC).optionalFieldOf("replace",Map.of()).forGetter(Model::replace),
                Sailcloth.CODEC.optionalFieldOf("sails").forGetter(Model::sails)).apply(i,Model::new));
    }
    public record Variant(ResourceLocation id,int weight) {
        static final Codec<Variant> CODEC=Codec.withAlternative(RecordCodecBuilder.create(i->i.group(
                ResourceLocation.CODEC.fieldOf("id").forGetter(Variant::id),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight",1).forGetter(Variant::weight)).apply(i,Variant::new)),
                ResourceLocation.CODEC,id->new Variant(id,1));
    }
    public record Sailcloth(int color,int fabric) {
        private static final Codec<Integer> COLOR=Codec.withAlternative(Codec.INT,Codec.STRING.comapFlatMap(s->{
            try { return DataResult.success(Integer.parseInt(s.startsWith("#")?s.substring(1):s,16)); }
            catch(NumberFormatException bad) { return DataResult.error(()->"Not a color: "+s); }
        },c->String.format(Locale.ROOT,"#%06x",c)));
        static final Codec<Sailcloth> CODEC=RecordCodecBuilder.create(i->i.group(
                COLOR.optionalFieldOf("color",0xfff1d5).forGetter(Sailcloth::color),
                Codec.intRange(0,2).optionalFieldOf("fabric",1).forGetter(Sailcloth::fabric)).apply(i,Sailcloth::new));
    }

    /** Speeds in metres per second, turning in degrees per second. */
    public record Handling(double speed,double acceleration,double turnRate,double draft,double windInfluence) {
        static final Handling DEFAULT=new Handling(6.5,.9,12,4,.5);
        static final Codec<Handling> CODEC=RecordCodecBuilder.create(i->i.group(
                Fields.within(.5,30).optionalFieldOf("speed",DEFAULT.speed).forGetter(Handling::speed),
                Fields.within(.05,10).optionalFieldOf("acceleration",DEFAULT.acceleration).forGetter(Handling::acceleration),
                Fields.within(1,90).optionalFieldOf("turn_rate",DEFAULT.turnRate).forGetter(Handling::turnRate),
                Fields.within(0,32).optionalFieldOf("draft",DEFAULT.draft).forGetter(Handling::draft),
                Fields.within(0,1).optionalFieldOf("wind_influence",DEFAULT.windInfluence).forGetter(Handling::windInfluence)).apply(i,Handling::new));
    }

    public enum Stance {
        /** Attacks on sight. */ AGGRESSIVE,
        /** Answers fire. */ DEFENSIVE,
        /** Runs, and only fires on whoever catches up. */ EVASIVE
    }
    public record Behavior(ResourceLocation brain,Stance stance,double sight,double range,double courage,double giveUp,
            double leash,boolean shouts) {
        static final ResourceLocation CAPTAIN=ResourceLocation.fromNamespaceAndPath("sableseas","captain");
        static final Behavior DEFAULT=new Behavior(CAPTAIN,Stance.AGGRESSIVE,144,46,.65,400,600,true);
        static final Codec<Behavior> CODEC=RecordCodecBuilder.create(i->i.group(
                ResourceLocation.CODEC.optionalFieldOf("brain",CAPTAIN).forGetter(Behavior::brain),
                Fields.named(Stance.values()).optionalFieldOf("stance",Stance.AGGRESSIVE).forGetter(Behavior::stance),
                Fields.within(16,512).optionalFieldOf("sight",DEFAULT.sight).forGetter(Behavior::sight),
                Fields.within(8,256).optionalFieldOf("preferred_range",DEFAULT.range).forGetter(Behavior::range),
                Fields.within(0,1).optionalFieldOf("courage",DEFAULT.courage).forGetter(Behavior::courage),
                Fields.within(0,12000).optionalFieldOf("give_up_ticks",DEFAULT.giveUp).forGetter(Behavior::giveUp),
                Fields.within(64,8192).optionalFieldOf("patrol_radius",DEFAULT.leash).forGetter(Behavior::leash),
                Codec.BOOL.optionalFieldOf("shouts",true).forGetter(Behavior::shouts)).apply(i,Behavior::new));
    }

    /** Rounds are entity ids. charge is the muzzle speed in blocks per tick, two per powder charge in Create Big Cannons. */
    public record Gunnery(ResourceLocation round,ResourceLocation closeRound,double closeRange,double charge,double spread,
            double accuracy,int reload,double traverse,double depress,double elevate) {
        static final Gunnery DEFAULT=new Gunnery(ResourceLocation.parse("createbigcannons:shot"),
                ResourceLocation.parse("createbigcannons:bag_of_grapeshot"),22,4,.6,.6,190,18,12,22);
        static final Codec<Gunnery> CODEC=RecordCodecBuilder.create(i->i.group(
                ResourceLocation.CODEC.optionalFieldOf("round",DEFAULT.round).forGetter(Gunnery::round),
                ResourceLocation.CODEC.optionalFieldOf("close_round",DEFAULT.closeRound).forGetter(Gunnery::closeRound),
                Fields.within(0,128).optionalFieldOf("close_range",DEFAULT.closeRange).forGetter(Gunnery::closeRange),
                Fields.within(.5,20).optionalFieldOf("charge",DEFAULT.charge).forGetter(Gunnery::charge),
                Fields.within(0,20).optionalFieldOf("spread",DEFAULT.spread).forGetter(Gunnery::spread),
                Fields.within(0,1).optionalFieldOf("accuracy",DEFAULT.accuracy).forGetter(Gunnery::accuracy),
                Codec.intRange(20,6000).optionalFieldOf("reload_ticks",DEFAULT.reload).forGetter(Gunnery::reload),
                Fields.within(0,60).optionalFieldOf("traverse",DEFAULT.traverse).forGetter(Gunnery::traverse),
                Fields.within(0,60).optionalFieldOf("depression",DEFAULT.depress).forGetter(Gunnery::depress),
                Fields.within(0,75).optionalFieldOf("elevation",DEFAULT.elevate).forGetter(Gunnery::elevate)).apply(i,Gunnery::new));
    }

    /** Any mob works. Equipment keys are the vanilla slot names. */
    public record Hand(Role role,ResourceLocation entity,int count,Map<String,ResourceLocation> equipment,List<String> names,
            double health,CompoundTag nbt) {
        static final Codec<Hand> CODEC=RecordCodecBuilder.create(i->i.group(
                Fields.named(Role.values()).fieldOf("role").forGetter(Hand::role),
                ResourceLocation.CODEC.fieldOf("entity").forGetter(Hand::entity),
                Codec.intRange(1,64).optionalFieldOf("count",1).forGetter(Hand::count),
                Codec.unboundedMap(Codec.STRING,ResourceLocation.CODEC).optionalFieldOf("equipment",Map.of()).forGetter(Hand::equipment),
                Codec.STRING.listOf().optionalFieldOf("names",List.of()).forGetter(Hand::names),
                Fields.within(0,1024).optionalFieldOf("health",0.).forGetter(Hand::health),
                CompoundTag.CODEC.optionalFieldOf("nbt",new CompoundTag()).forGetter(Hand::nbt)).apply(i,Hand::new));
    }
    /** Extra places for the crew, in structure coordinates. Helm, cannons and winches are found by themselves. */
    public record Post(Role role,BlockPos pos) {
        static final Codec<Post> CODEC=RecordCodecBuilder.create(i->i.group(
                Fields.named(Role.values()).fieldOf("role").forGetter(Post::role),
                BlockPos.CODEC.fieldOf("pos").forGetter(Post::pos)).apply(i,Post::new));
    }

    public enum Place {
        /** Open water in the listed biomes. */ SEA,
        /** Water close to one of the listed structures. */ STRUCTURE,
        /** A fixed spot of the map, given as x and z. */ POSITION
    }
    public record Spawn(Place place,int weight,List<String> biomes,List<String> structures,double radius,
            ResourceLocation dimension,int x,int z,int respawn,boolean nightOnly,List<Integer> months) {
        static final Codec<Spawn> CODEC=RecordCodecBuilder.create(i->i.group(
                Fields.named(Place.values()).optionalFieldOf("type",Place.SEA).forGetter(Spawn::place),
                Codec.intRange(0,10000).optionalFieldOf("weight",10).forGetter(Spawn::weight),
                Fields.list(Codec.STRING).optionalFieldOf("biomes",List.of("#minecraft:is_ocean")).forGetter(Spawn::biomes),
                Fields.list(Codec.STRING).optionalFieldOf("structures",List.of()).forGetter(Spawn::structures),
                Fields.within(0,512).optionalFieldOf("radius",96.).forGetter(Spawn::radius),
                ResourceLocation.CODEC.optionalFieldOf("dimension",ResourceLocation.withDefaultNamespace("overworld")).forGetter(Spawn::dimension),
                Codec.INT.optionalFieldOf("x",0).forGetter(Spawn::x),
                Codec.INT.optionalFieldOf("z",0).forGetter(Spawn::z),
                Codec.intRange(0,Integer.MAX_VALUE).optionalFieldOf("respawn_ticks",24000).forGetter(Spawn::respawn),
                Codec.BOOL.optionalFieldOf("night_only",false).forGetter(Spawn::nightOnly),
                Codec.intRange(1,12).listOf().optionalFieldOf("months",List.of()).forGetter(Spawn::months)).apply(i,Spawn::new));
    }
    /** A ship that appears together with this one and stays with it. */
    public record Escort(ResourceLocation ship,int count,double chance) {
        static final Codec<Escort> CODEC=RecordCodecBuilder.create(i->i.group(
                ResourceLocation.CODEC.fieldOf("ship").forGetter(Escort::ship),
                Codec.intRange(1,8).optionalFieldOf("count",1).forGetter(Escort::count),
                Fields.within(0,1).optionalFieldOf("chance",1.).forGetter(Escort::chance)).apply(i,Escort::new));
    }
    /** Factions are free names. "players" stands for every player ship and "outlaws" for players wanted by the guard. */
    public record Allegiance(String faction,Set<String> hostile) {
        static final Allegiance DEFAULT=new Allegiance("pirates",Set.of("players"));
        static final Codec<Allegiance> CODEC=RecordCodecBuilder.create(i->i.group(
                Codec.STRING.optionalFieldOf("faction","pirates").forGetter(Allegiance::faction),
                Codec.STRING.listOf().<Set<String>>xmap(LinkedHashSet::new,List::copyOf)
                        .optionalFieldOf("hostile_to",DEFAULT.hostile).forGetter(Allegiance::hostile)).apply(i,Allegiance::new));
    }

    public static final Codec<ShipDefinition> CODEC=RecordCodecBuilder.create(i->i.group(
            Codec.STRING.listOf().optionalFieldOf("required_mods",List.of()).forGetter(ShipDefinition::requiredMods),
            ComponentSerialization.CODEC.optionalFieldOf("name",Component.translatable("ship.sableseas.unnamed")).forGetter(ShipDefinition::name),
            Model.CODEC.fieldOf("model").forGetter(ShipDefinition::model),
            Handling.CODEC.optionalFieldOf("handling",Handling.DEFAULT).forGetter(ShipDefinition::handling),
            Behavior.CODEC.optionalFieldOf("behavior",Behavior.DEFAULT).forGetter(ShipDefinition::behavior),
            Gunnery.CODEC.optionalFieldOf("gunnery",Gunnery.DEFAULT).forGetter(ShipDefinition::gunnery),
            Hand.CODEC.listOf(1,64).fieldOf("crew").forGetter(ShipDefinition::crew),
            Post.CODEC.listOf().optionalFieldOf("posts",List.of()).forGetter(ShipDefinition::posts),
            Spawn.CODEC.listOf().optionalFieldOf("spawns",List.of()).forGetter(ShipDefinition::spawns),
            Allegiance.CODEC.optionalFieldOf("allegiance",Allegiance.DEFAULT).forGetter(ShipDefinition::allegiance),
            // Read late: some habits need the game's own items, which are not there yet when a client first asks for a part of this.
            Codec.lazyInitialized(()->Habits.CODEC).listOf().optionalFieldOf("habits",List.of()).forGetter(ShipDefinition::habits),
            Escort.CODEC.listOf().optionalFieldOf("escorts",List.of()).forGetter(ShipDefinition::escorts)).apply(i,ShipDefinition::new));

    /**
     * Apart from the outer class on purpose. A client that joins a server loads Behavior first, and a helper of the outer
     * class would start its codec before the inner ones exist.
     */
    private static final class Fields {
        static Codec<Double> within(double min,double max) { return Codec.doubleRange(min,max); }
        static <E extends Enum<E>> Codec<E> named(E[] values) {
            return Codec.stringResolver(e->e.name().toLowerCase(Locale.ROOT),
                    name->Arrays.stream(values).filter(e->e.name().equalsIgnoreCase(name)).findFirst().orElse(null));
        }
        /** One value or a list of them. */
        static <T> Codec<List<T>> list(Codec<T> one) {
            return Codec.withAlternative(one.listOf(),one,List::of);
        }
    }
    public int hands() { return crew.stream().mapToInt(Hand::count).sum(); }
}
