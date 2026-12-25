package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.giants.Giants;
import dev.ryanhcode.sable.Sable;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

/** Working parts of the bow and of the deck: what each does by itself, and what a click on it does. */
public final class Fittings {
    static final IntegerProperty STYLE=IntegerProperty.create("style",0,3);
    static final BooleanProperty ON=BooleanProperty.create("on");
    /** Figureheads, in the order of the block state. */
    static final int CARRANCA=0,MERMAID=1,LION=2,SERPENT=3;
    private static final String[] FIGURES={"Carranca • os monstros do mar aparecem menos","Sereia • sorte na pesca, e as sereias não enfeitiçam a tripulação",
            "Leão • coragem: a tripulação aguenta mais pancada em combate","Serpente • quem cai no mar perto do navio respira debaixo d'água"};
    private static final String[] GLASS={"âmbar","vermelho, de bombordo","verde, de boreste","branco, de popa"};
    /** Cells of water that two arms lift in a tick. */
    static final float HAND=.12f;
    private Fittings() {}

    // Shapes, drawn for a part that faces north.

    private static final Map<Rig,VoxelShape[]> SHAPES=new EnumMap<>(Rig.class);
    private static double[][] boxes(Rig kind) {
        return switch(kind) {
            case BOWSPRIT -> new double[][]{{5,5,0,11,11,16}};
            case BEAKHEAD -> new double[][]{{0,13,0,16,16,16},{1,6,8,3,13,16},{13,6,8,15,13,16}};
            case CUTWATER -> new double[][]{{6,0,2,10,16,16},{3,0,9,13,16,16}};
            case FIGUREHEAD -> new double[][]{{4,0,4,12,16,16}};
            case RAM -> new double[][]{{5,5,0,11,11,8},{3,3,8,13,13,16}};
            case BILGE_PUMP -> new double[][]{{4,0,4,12,14,12}};
            case FENDER -> new double[][]{{3,1,10,13,15,16}};
            case SHIP_BELL -> new double[][]{{2,0,6,14,16,10}};
            case CROWS_NEST -> new double[][]{{0,0,0,16,2,16},{0,2,0,16,9,2},{0,2,14,16,9,16},{0,2,2,2,9,14},{14,2,2,16,9,14}};
            case BINNACLE -> new double[][]{{4,0,4,12,13,12}};
            case BOLLARD -> new double[][]{{5,0,5,11,11,11}};
            case DAVIT -> new double[][]{{2,0,7,5,16,16},{11,0,7,14,16,16}};
            case SHIP_LANTERN -> new double[][]{{4,0,4,12,14,12}};
            default -> new double[][]{{0,0,0,16,16,16}};
        };
    }
    static VoxelShape shape(Rig kind,Direction facing) {
        return SHAPES.computeIfAbsent(kind,k->{
            var all=new VoxelShape[4];
            for(var d:Direction.Plane.HORIZONTAL) {
                var s=Shapes.empty();
                for(var b:boxes(k)) s=Shapes.or(s,switch(d) {
                    case SOUTH -> Block.box(16-b[3],b[1],16-b[5],16-b[0],b[4],16-b[2]);
                    case EAST -> Block.box(16-b[5],b[1],b[0],16-b[2],b[4],b[3]);
                    case WEST -> Block.box(b[2],b[1],16-b[3],b[5],b[4],16-b[0]);
                    default -> Block.box(b[0],b[1],b[2],b[3],b[4],b[5]);
                });
                all[d.get2DDataValue()]=s;
            }
            return all;
        })[facing.get2DDataValue()];
    }

    /** What belongs outside the planking turns its back to the plank that was clicked. The rest looks where the builder looks. */
    static BlockState placed(RigBlock block,BlockPlaceContext c) {
        var face=c.getClickedFace();
        boolean out=switch(block.kind) { case BOWSPRIT,BEAKHEAD,CUTWATER,FIGUREHEAD,RAM,FENDER -> true; default -> false; };
        var facing=out && face.getAxis().isHorizontal()?face:c.getHorizontalDirection();
        var state=block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,facing);
        return block.kind==Rig.BOWSPRIT?state.setValue(ON,!c.getLevel().getBlockState(c.getClickedPos().relative(facing)).is(block)):state;
    }

    // Hands

    static boolean accepts(Rig kind,ItemStack s) {
        return kind==Rig.BOLLARD && s.is(Items.LEAD) || kind==Rig.DAVIT && (s.is(ItemTags.BOATS) || s.is(ItemTags.CHEST_BOATS));
    }
    /** False when the click means the same here as on any other piece of rigging. */
    static boolean interact(RigEntity r,Player p,ItemStack s,BlockHitResult hit) {
        if(r.kind==Rig.BOWSPRIT) return false;
        if(s.is(Rig.PATCH.get())) return r.damage<=0;
        if(s.is(Rig.KIT.get()) || s.is(Rig.EXTENDER.get())) return false;
        if(!(p instanceof ServerPlayer player) || !(r.getLevel() instanceof ServerLevel level)) return true;
        boolean tool=s.is(Rig.TOOL.get());
        switch(r.kind) {
            case FIGUREHEAD -> {
                if(tool) restyle(r,1);
                int figure=r.getBlockState().getValue(STYLE);
                if(tool) RigSounds.play(r,SoundEvents.AXE_STRIP,.7f,.9f);
                RigEntity.tell(p,FIGURES[figure]+(tool?"":" • a ferramenta troca a figura"));
            }
            case SHIP_LANTERN -> {
                if(tool) {
                    restyle(r,1);
                    RigEntity.tell(p,"Vidro "+GLASS[r.getBlockState().getValue(STYLE)]);
                } else {
                    r.auto=!r.auto;
                    r.setChanged();
                    light(level,r);
                    RigEntity.tell(p,r.auto?"Lanterna • acende sozinha ao anoitecer":"Lanterna apagada");
                }
                RigSounds.play(r,SoundEvents.LANTERN_PLACE,.6f,1.1f);
            }
            case BEAKHEAD -> {
                var sails=headsails(r);
                if(sails.isEmpty()) RigEntity.tell(p,"Beque • daqui se comandam as velas de proa, e ainda não há nenhuma");
                else WinchControl.board(player,r,sails.getFirst(),WinchControl.HEADS);
            }
            case BILGE_PUMP -> {
                if(Sable.HELPER.getContaining(level,r.getBlockPos())==null) RigEntity.tell(p,"Monte o navio para usar a bomba");
                else if(!WinchControl.occupied(r) && drive(level,r)!=0) RigEntity.tell(p,"Bomba no eixo • porão "+hold(level,r)+"%");
                else WinchControl.board(player,r,null,WinchControl.PUMP);
            }
            case SCUPPER -> RigEntity.tell(p,"Embornal • a água do convés escorre por aqui, e o mar não entra");
            case SHIP_BELL -> ring(level,r,true);
            case CROWS_NEST -> WinchControl.board(player,r,null,WinchControl.LOOKOUT);
            case BINNACLE -> CourseKeeper.toggle(level,r,p);
            case BOLLARD -> Moorings.interact(level,r,player,s);
            case DAVIT -> Davits.interact(level,r,player,s);
            default -> {}
        }
        return true;
    }
    private static void restyle(RigEntity r,int step) {
        var state=r.getBlockState();
        r.getLevel().setBlock(r.getBlockPos(),state.setValue(STYLE,(state.getValue(STYLE)+step)%4),3);
    }
    /** Every sail that is set on a stay or on the bowsprit, ahead of the masts. */
    static List<RigEntity> headsails(RigEntity any) {
        var found=new ArrayList<RigEntity>();
        for(var kind:new Rig[]{Rig.BOWSPRIT,Rig.STAY}) for(var r:Navigation.shipmates(any,kind)) if(r.foreAft() && r.damage<4) found.add(r);
        found.sort(Comparator.comparing(RigEntity::getBlockPos));
        return found;
    }

    // By themselves

    static void tick(ServerLevel level,RigEntity r) {
        long now=level.getGameTime();
        int beat=(int)Math.floorMod(now+r.getBlockPos().hashCode(),400L);
        switch(r.kind) {
            case BILGE_PUMP -> {
                float rpm=WinchControl.occupied(r) || r.damage>=4?0:Math.abs(drive(level,r));
                if(rpm>0) pump(level,r,HAND*Math.min(4,rpm/32f),false);
                if(r.stroke!=0 && now-r.lastOperatorTick>5) { r.stroke=0; r.sync(); }
            }
            case SCUPPER -> { if(beat%4==0) spill(level,r,beat%40==0); }
            case SHIP_BELL -> { if(beat%20==0) watch(level,r); }
            case SHIP_LANTERN -> { if(beat%40==0) light(level,r); }
            case FIGUREHEAD -> { if(beat%80==0) bless(level,r); }
            case BINNACLE -> CourseKeeper.tick(level,r);
            case BOLLARD -> Moorings.tick(level,r);
            default -> {}
        }
    }

    private static String ship(ServerLevel level,RigEntity r) {
        var body=Sable.HELPER.getContaining(level,r.getBlockPos());
        return body==null?null:body.getUniqueId().toString();
    }
    static int hold(ServerLevel level,RigEntity r) {
        var id=ship(level,r);
        return id==null?0:(int)Math.round(100*ShipFloodManager.share(level,id));
    }
    /** Speed of the Create shaft that comes up from below or from behind. */
    static float drive(ServerLevel level,RigEntity r) {
        for(var d:new Direction[]{Direction.DOWN,r.supportFacing().getOpposite()}) {
            var q=r.getBlockPos().relative(d);
            if(!level.hasChunkAt(q)) continue;
            var state=level.getBlockState(q);
            if(state.hasProperty(BlockStateProperties.AXIS) && state.getValue(BlockStateProperties.AXIS)==d.getAxis()
                    && com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock.isShaft(state)
                    && level.getBlockEntity(q) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity shaft && shaft.getSpeed()!=0) return shaft.getSpeed();
        }
        return 0;
    }
    /** Drops the sounding rod: whoever stands at the pump reads how much water there is. */
    static void sound(ServerLevel level,RigEntity r) {
        var id=ship(level,r);
        float share=id==null?0:(float)ShipFloodManager.share(level,id);
        if(Math.abs(share-r.gauge)>.002 || share==0 && r.gauge!=0) { r.gauge=share; r.sync(); }
    }
    /** One tick at the pump: lifts water from the lowest part of the hold and throws it over the side. */
    static float pump(ServerLevel level,RigEntity r,float amount,boolean byHand) { return pump(level,r,ship(level,r),amount,byHand); }
    static float pump(ServerLevel level,RigEntity r,String id,float amount,boolean byHand) {
        if(id==null || r.damage>=4) return 0;
        float got=ShipFloodManager.bail(level,id,amount*(4-r.damage)/4);
        if(got<=0 && !byHand) return 0;
        long now=level.getGameTime();
        r.lastOperatorTick=now;
        float share=(float)ShipFloodManager.share(level,id);
        if(r.stroke==0 || now%10==0 && Math.abs(share-r.gauge)>.002 || share==0 && r.gauge!=0) {
            r.stroke=1;
            r.gauge=share;
            r.sync();
        }
        if(got>0 && now%3==0) {
            var out=r.supportFacing();
            var spout=localToWorld(level,r.getBlockPos().getCenter().add(out.getStepX()*.62,.12,out.getStepZ()*.62));
            var q=getOrientationFor(level,r.getBlockPos());
            if(spout!=null && q!=null) {
                var v=q.transform(new org.joml.Vector3d(out.getStepX(),.12,out.getStepZ()));
                for(int i=0;i<4;i++) level.sendParticles(i==0?ParticleTypes.SPLASH:ParticleTypes.FALLING_WATER,spout.x+v.x*.12*i,spout.y-.03*i*i,spout.z+v.z*.12*i,0,v.x*.4,v.y,v.z*.4,1);
            }
        }
        if(now%17==0) RigSounds.play(r,got>0?SoundEvents.BUCKET_EMPTY:SoundEvents.PISTON_CONTRACT,got>0?.35f:.18f,got>0?.75f:1.5f);
        return got;
    }
    private static void spill(ServerLevel level,RigEntity r,boolean look) {
        var id=ship(level,r);
        if(id==null || r.damage>=4) return;
        var pos=r.getBlockPos();
        var out=r.supportFacing();
        if(look && !drains(level,id,pos,out)) for(var d:Direction.Plane.HORIZONTAL) if(drains(level,id,pos,d)) {
            level.setBlock(pos,r.getBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,d),2);
            out=d;
            break;
        }
        var mouth=localToWorld(level,pos.getCenter().add(out.getStepX()*.6,-.38,out.getStepZ()*.6));
        // The flap falls shut as soon as the sea stands higher than the deck.
        if(mouth==null || floodWaterSurface(level,mouth.x,mouth.y,mouth.z,level.getGameTime())>mouth.y) return;
        // The deck slopes a little toward the hole: the water of seven blocks of deck comes to it, the nearest first.
        float got=0;
        var side=out.getClockWise();
        for(int d=1;d<=4 && got<.6f;d++) for(int w=-Math.min(3,d);w<=Math.min(3,d) && got<.6f;w++) {
            int x=pos.getX()-out.getStepX()*d+side.getStepX()*w,z=pos.getZ()-out.getStepZ()*d+side.getStepZ()*w;
            got+=ShipFloodManager.drainAt(level,id,x,pos.getY(),z,.6f-got);
        }
        if(got>.004f) level.sendParticles(ParticleTypes.FALLING_WATER,mouth.x,mouth.y+.08,mouth.z,3,.08,.02,.08,0);
        if(got>.05f && level.getGameTime()%24<4) RigSounds.play(r,SoundEvents.POINTED_DRIPSTONE_DRIP_WATER,.5f,.7f);
    }
    private static boolean drains(ServerLevel level,String id,BlockPos pos,Direction out) {
        var in=pos.relative(out.getOpposite());
        var sea=pos.relative(out);
        return ShipFloodManager.inside(level,id,in.getX(),in.getY(),in.getZ()) && !ShipFloodManager.inside(level,id,sea.getX(),sea.getY(),sea.getZ());
    }

    /** Whether a rope fender hangs close enough to take the blow. */
    public static boolean fended(Level level,BlockPos pos) {
        var fender=Rig.FENDER.block.get();
        for(var q:BlockPos.betweenClosed(pos.offset(-2,-2,-2),pos.offset(2,2,2)))
            if(level.hasChunk(q.getX()>>4,q.getZ()>>4) && level.getBlockState(q).is(fender)) return true;
        return false;
    }
    public static boolean ram(BlockState state) { return state.is(Rig.RAM.block.get()); }
    public static boolean cutwater(BlockState state) { return state.is(Rig.CUTWATER.block.get()); }

    /** The bell strikes by itself while the hold takes water or a sea monster is near. */
    private static void watch(ServerLevel level,RigEntity r) {
        var id=ship(level,r);
        if(id==null || r.damage>=4) return;
        float share=(float)ShipFloodManager.share(level,id);
        boolean on=r.getBlockState().getValue(ON);
        boolean wet=share>(on?.02:.05) && share>=r.gauge-.0005f;
        boolean danger=!wet && monster(level,r,on?96:80);
        r.gauge=share;
        if(on!=(wet || danger)) {
            on=!on;
            level.setBlock(r.getBlockPos(),r.getBlockState().setValue(ON,on),3);
            r.overload=0;
            if(on) for(var p:aboard(level,r,2)) RigEntity.tell(p,wet?"Sino de bordo • água no porão, "+Math.round(100*share)+"%":"Sino de bordo • monstro por perto");
        }
        if(!on) return;
        // Loud at first, then a stroke now and then. A hand on the bell keeps it quiet for a minute.
        int n=r.overload++;
        if(level.getGameTime()<r.hungAt && r.hungAt!=Long.MAX_VALUE) return;
        if(n<16?n%2==0:n%10==0) ring(level,r,false);
    }
    private static boolean monster(ServerLevel level,RigEntity r,double range) {
        var all=Giants.in(level);
        if(all.isEmpty()) return false;
        var at=localToWorld(level,r.getBlockPos().getCenter());
        if(at==null) return false;
        for(var g:all) if(g.kind.monster() && !g.carcass() && g.distanceToSqr(at.x,at.y,at.z)<range*range) return true;
        return false;
    }
    /** Two strokes. A player at the clapper also silences the alarm for a minute. */
    static void ring(ServerLevel level,RigEntity r,boolean byHand) {
        RigSounds.play(r,SoundEvents.BELL_BLOCK,byHand?2.2f:1.8f,1.28f);
        r.stroke=r.stroke>0?-1:1;
        r.sync();
        if(!byHand) return;
        r.hungAt=level.getGameTime()+1200;
        int share=hold(level,r);
        for(var p:aboard(level,r,2)) RigEntity.tell(p,"Sino de bordo • "+(share>0?"porão com "+share+"% de água":"todos a postos"));
    }
    private static void light(ServerLevel level,RigEntity r) {
        var world=localToWorld(level,r.getBlockPos().getCenter());
        boolean dark=level.dimensionType().hasSkyLight() && (level.isNight() || level.isThundering()) || !level.dimensionType().hasSkyLight();
        boolean on=r.auto && dark && (world==null || Double.isFinite(world.y));
        if(r.getBlockState().getValue(ON)!=on) level.setBlock(r.getBlockPos(),r.getBlockState().setValue(ON,on),3);
    }

    // Figureheads

    static List<ServerPlayer> aboard(ServerLevel level,RigEntity r,double margin) {
        var ship=Sable.HELPER.getContaining(level,r.getBlockPos());
        if(ship==null) return List.of();
        var b=ship.boundingBox();
        var box=new AABB(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()).inflate(margin);
        var found=new ArrayList<ServerPlayer>();
        for(var p:level.players()) if(!p.isSpectator() && box.contains(p.position())) found.add(p);
        return found;
    }
    /** The ship listens to one figure only, the one that was hung lowest and first in line. */
    private static boolean heads(RigEntity r) {
        for(var o:Navigation.shipmates(r,Rig.FIGUREHEAD)) if(o.getBlockPos().compareTo(r.getBlockPos())<0) return false;
        return true;
    }
    private static void bless(ServerLevel level,RigEntity r) {
        int figure=r.getBlockState().getValue(STYLE);
        if(figure==CARRANCA || !heads(r)) return;
        var ship=Sable.HELPER.getContaining(level,r.getBlockPos());
        if(ship==null) return;
        for(var p:aboard(level,r,figure==SERPENT?20:3)) switch(figure) {
            case MERMAID -> p.addEffect(new MobEffectInstance(MobEffects.LUCK,300,0,true,false,true));
            case LION -> {
                if(NavalCombat.engaged(level,ship.getUniqueId())) p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,200,0,true,false,true));
            }
            default -> { if(p.isInWater()) p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,200,0,true,false,true)); }
        }
    }
    /** Whether the ship that carries this player shows that figure at her bow. */
    static boolean led(ServerLevel level,Player p,int figure) {
        for(var r:Navigation.parts(level,Rig.FIGUREHEAD)) {
            if(r.getBlockState().getValue(STYLE)!=figure || !heads(r)) continue;
            var ship=Sable.HELPER.getContaining(level,r.getBlockPos());
            if(ship==null) continue;
            var b=ship.boundingBox();
            if(p.getX()>b.minX()-3 && p.getX()<b.maxX()+3 && p.getY()>b.minY()-3 && p.getY()<b.maxY()+4 && p.getZ()>b.minZ()-3 && p.getZ()<b.maxZ()+3) return true;
        }
        return false;
    }
    /** The carved scowl turns sea monsters away from a ship. */
    public static boolean scares(ServerLevel level,Player p) { return led(level,p,CARRANCA); }
    /** The singing means nothing to a crew that follows a mermaid of its own. */
    public static boolean deaf(ServerLevel level,Player p) { return led(level,p,MERMAID); }
}
