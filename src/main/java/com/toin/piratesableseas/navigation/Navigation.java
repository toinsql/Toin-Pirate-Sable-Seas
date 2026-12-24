package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

public final class Navigation {
    private static final Set<RigEntity> loaded = Collections.newSetFromMap(new WeakHashMap<>());
    static RigEntity drum(Level level,UUID id) {
        for(var r:loaded)
            if(!r.isRemoved() && r.getLevel()==level && id.equals(r.drumId)
                    && (r.kind==Rig.SAIL_WINCH || r.kind==Rig.CLEAT)
                    && level.hasChunkAt(r.getBlockPos()) && level.getBlockEntity(r.getBlockPos())==r) return r;
        return null;
    }
    static void track(RigEntity rig) { loaded.add(rig); }

    static RigEntity pickCloth(net.minecraft.world.entity.player.Player player,double range) {
        var eye=player.getEyePosition();
        var ray=player.getViewVector(1);
        RigEntity nearest=null;
        for (var r:loaded) {
            if (!r.hasSail || r.isRemoved() || r.getLevel()!=player.level() || r.opening<=0) continue;
            var pos=r.getBlockPos();
            var origin=localToWorld(player.level(),pos.getCenter());
            var q=getOrientationFor(player.level(),pos);
            var a=new Vector3d(eye.x,eye.y,eye.z);
            var d=new Vector3d(ray.x,ray.y,ray.z);
            if (origin==null) a.sub(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5);
            else a.sub(origin);
            if (a.lengthSquared()>400) continue;
            if (q!=null) { q.transformInverse(a); q.transformInverse(d); }
            if (r.foreAft()) {
                double yaw=Math.toRadians(r.facing().toYRot());
                var found=r.kindOfSail().hit(r.width,r.height,r.rake,r.angle,r.opening/60.,a.rotateY(yaw),d.rotateY(yaw).mul(range));
                if (found!=null) {
                    range*=found[0];
                    nearest=r;
                }
                continue;
            }
            double theta=Math.toRadians(r.facing().toYRot()+r.angle);
            a.rotateY(theta);
            d.rotateY(theta);
            if (SailingMath.hit(r.cut,r.profile,r.width,r.height*r.opening/60.,a.x,-a.y-.07,a.z-.41,
                    d.x*range,-d.y*range,d.z*range)) {
                range=(.41-a.z)/d.z;
                nearest=r;
            }
        }
        return nearest;
    }

    public static void projectileFlight(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (loaded.isEmpty() || !(event.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile shot)
                || !(shot.level() instanceof ServerLevel level) || shot.isRemoved()
                || shot instanceof com.toin.piratesableseas.entity.ThrownWaterEntity) return;
        var travel = shot.position().subtract(shot.xo,shot.yo,shot.zo);
        if (travel.lengthSqr()<.25) return;
        for (var r:loaded) {
            if (r.isRemoved() || !r.hasSail || r.opening==0 || r.getLevel()!=level || r.damage>=4) continue;
            var pos = r.getBlockPos();
            var origin = localToWorld(level,pos.getCenter());
            if (origin==null || shot.distanceToSqr(origin.x,origin.y,origin.z)>Math.pow(16+travel.length(),2)) continue;
            var q=getOrientationFor(level,pos);
            if (q==null) continue;
            var a=q.transformInverse(new Vector3d(shot.xo,shot.yo,shot.zo).sub(origin));
            var delta=q.transformInverse(new Vector3d(travel.x,travel.y,travel.z));
            if (r.foreAft()) {
                double yaw=Math.toRadians(r.facing().toYRot());
                var found=r.kindOfSail().hit(r.width,r.height,r.rake,r.angle,r.opening/60.,a.rotateY(yaw),delta.rotateY(yaw));
                if (found!=null) {
                    r.tear=(int)Math.round(255*found[1]) | (int)Math.round(255*found[2])<<8;
                    NavalCombat.strike(level,pos,false);
                }
                continue;
            }
            double theta=Math.toRadians(r.facing().toYRot()+r.angle);
            a.rotateY(theta);
            delta.rotateY(theta);
            double height=r.height*r.opening/60.;
            if (SailingMath.hit(r.cut,r.profile,r.width,height,a.x,-a.y-.07,a.z-.41,
                    delta.x,-delta.y,delta.z)) {
                double t=(.41-a.z)/delta.z;
                double v=(-a.y-.07-delta.y*t)/height;
                double span=Math.max(.001,SailingMath.span(r.cut,v,r.profile));
                double u=((a.x+delta.x*t)/r.width-SailingMath.offset(r.cut,v,r.profile))/span+.5;
                r.tear=Math.clamp(Math.round(255*u),0,255) | Math.clamp(Math.round(255*v),0,255)<<8;
                NavalCombat.strike(level,pos,false);
            }
        }
    }

    // Read only the shaft pointing into the back of the drum, never a neighbouring gearbox.
    private static float shaftSpeed(ServerLevel level,RigEntity rig) {
        var rear = rig.facing().getOpposite();
        var pos = rig.getBlockPos().relative(rear);
        if (!level.hasChunkAt(pos)) return 0;
        var state = level.getBlockState(pos);
        var axis = net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;
        if (!state.hasProperty(axis) || state.getValue(axis) != rear.getAxis()
                || !com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock.isShaft(state)
                || !(level.getBlockEntity(pos) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity shaft)) return 0;
        return shaft.getSpeed()*rear.getAxisDirection().getStep();
    }

    static SailingMath.Wind wind(Level level, BlockPos pos) {
        Vector3d world = localToWorld(level,Vec3.atCenterOf(pos));
        var config = com.toin.piratesableseas.ocean.RegionalSea.config(
                world==null?pos.getX():world.x,world==null?pos.getZ():world.z);
        // Gerstner uses k·x + omega*t, so the crest travels opposite its wave vector.
        double heading=config.windAngle()+(config.speedScale()<0?0:180);
        var point=world==null?pos:BlockPos.containing(world.x,world.y,world.z);
        return SailingMath.wind(heading,config.windSpeed()*WindZones.factor(level,point,pos),level.getGameTime() / 20.,
                world == null ? pos.getX() : world.x, world == null ? pos.getZ() : world.z,
                level.isThundering() ? 1 : level.isRaining() ? .5 : 0);
    }

    static RigEntity bowSail(RigEntity mount) {
        var level=mount.getLevel();
        var ship=Sable.HELPER.getContaining(level,mount.getBlockPos());
        if (ship==null) return null;
        if (level.isClientSide) return null;
        RigEntity first=null;
        for (var r:loaded) {
            if (!r.hasSail || r.isRemoved() || r.getLevel()!=level || !level.hasChunkAt(r.getBlockPos())
                    || Sable.HELPER.getContaining(level,r.getBlockPos())!=ship) continue;
            if (first==null || r.hungAt<first.hungAt
                    || r.hungAt==first.hungAt && r.getBlockPos().compareTo(first.getBlockPos())<0) first=r;
        }
        return first;
    }

    public static void inspectWheel(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!event.getItemStack().is(Rig.TOOL.get())) return;
        var level=event.getLevel();
        var pos=event.getPos();
        if (!level.getBlockState(pos).is(Rig.WHEEL.get())
                && !net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock())
                .toString().equals("simulated:steering_wheel")) return;
        if (level instanceof ServerLevel server)
            event.getEntity().sendSystemMessage(net.minecraft.network.chat.Component.literal(report(server,pos)));
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    static String report(ServerLevel level,RigEntity helm) { return report(level,helm.getBlockPos()); }

    private static String report(ServerLevel level,BlockPos pos) {
        var ship=Sable.HELPER.getContaining(level,pos);
        if (ship==null) return "Monte o navio para consultar o timão";
        int count=0,damaged=0;
        double load=0;
        for (var r:loaded) {
            if (r.isRemoved() || r.getLevel()!=level || !level.hasChunkAt(r.getBlockPos())
                    || Sable.HELPER.getContaining(level,r.getBlockPos())!=ship) continue;
            if (r.damage>0) damaged++;
            if (r.offset==null) continue;
            count++;
            load=Math.max(load,r.rigging.line.tension/(1.55-r.damage*.18));
        }
        var flood=com.toin.piratesableseas.flood.ShipFloodManager.status(level,ship.getUniqueId().toString());
        String water="Sem leitura do porão";
        if (flood!=null && flood.interiorCells()>0) {
            int percent=Math.round(100*flood.volume()/flood.interiorCells());
            water=(percent>=65?"Alagamento crítico ":"Água ")+percent+"% • aberturas "+flood.openings();
        }
        String naval=ship instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel body?
                com.toin.piratesableseas.hull.NavalPhysics.report(level,body,level.dimension()==Level.NETHER)+"\n":"";
        return naval+NavalCombat.watch(level,ship.getUniqueId())+" • "+water+" • avarias "+damaged
                +" • cabos "+count+" • "+(load>=1?"Sobrecarga ":"pico atual ")+Math.round(100*load)+"%";
    }

    /** Every sail of the ship fills or goes aback at once. Returns how many heard the order. */
    static int order(Level level,BlockPos anywhere,boolean aback) {
        var ship=Sable.HELPER.getContaining(level,anywhere);
        if (ship==null) return 0;
        int heard=0;
        for (var r:loaded) {
            if (!r.hasSail || r.damage>=4 || r.isRemoved() || r.getLevel()!=level || !level.hasChunkAt(r.getBlockPos())
                    || Sable.HELPER.getContaining(level,r.getBlockPos())!=ship) continue;
            heard++;
            if (r.backing!=aback) { r.backing=aback; r.sync(); }
        }
        return heard;
    }
    /** Every working part of one kind on the ship that carries this one, itself included. */
    static List<RigEntity> shipmates(RigEntity one,Rig kind) {
        var level=one.getLevel();
        var ship=Sable.HELPER.getContaining(level,one.getBlockPos());
        var found=new ArrayList<RigEntity>();
        if (one.kind==kind) found.add(one);
        if (ship==null) return found;
        for (var r:loaded) if (r!=one && r.kind==kind && !r.isRemoved() && r.getLevel()==level && level.hasChunkAt(r.getBlockPos())
                && Sable.HELPER.getContaining(level,r.getBlockPos())==ship) found.add(r);
        return found;
    }
    /** Every loaded part of one kind in a level. */
    static List<RigEntity> parts(Level level,Rig kind) {
        List<RigEntity> found=List.of();
        for (var r:loaded) if (r.kind==kind && !r.isRemoved() && r.getLevel()==level && level.hasChunkAt(r.getBlockPos())) {
            if (found.isEmpty()) found=new ArrayList<>();
            found.add(r);
        }
        return found;
    }
    /** Yards on the same mast swing together, as if their braces led to one winch. */
    static List<RigEntity> sameMast(RigEntity yard) {
        var found=new ArrayList<RigEntity>();
        found.add(yard);
        if (yard.kind!=Rig.YARD || yard.foreAft()) return found;
        var level=yard.getLevel();
        var ship=Sable.HELPER.getContaining(level,yard.getBlockPos());
        for (var r:loaded) {
            if (r==yard || r.kind!=Rig.YARD || !r.hasSail || r.isRemoved() || r.getLevel()!=level || r.facing()!=yard.facing()
                    || Math.abs(r.getBlockPos().getX()-yard.getBlockPos().getX())>1 || Math.abs(r.getBlockPos().getZ()-yard.getBlockPos().getZ())>1
                    || !level.hasChunkAt(r.getBlockPos()) || Sable.HELPER.getContaining(level,r.getBlockPos())!=ship) continue;
            found.add(r);
        }
        return found;
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime()%1200==0) NavalCombat.expire(level);
        WinchControl.tick(level);
        if(WindZones.dynamic() && level.getGameTime()%5==0){
            for(var p:level.players()){
                var eye=BlockPos.containing(p.getEyePosition());
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new WindSample(level.dimension().location(),
                        eye,(float)WindZones.external(level,eye),level.getGameTime()+15));
            }
            for(var r:loaded)if(r.getLevel()==level && !r.isRemoved() && (r.hasSail || r.kind==Rig.WIND_CHICKEN)){
                var key=r.getBlockPos();
                var world=localToWorld(level,key.getCenter());
                WindSample.send(level,key,world==null?key:BlockPos.containing(world.x,world.y,world.z));
            }
        }
        if (loaded.isEmpty()) return;
        Map<SubLevel,List<RigEntity>> ships = new IdentityHashMap<>();
        for (var r:loaded) if (r.getLevel()==level && r.kind==Rig.MAST_BAND) r.supportMask=0;
        for (var r : loaded) {
            if (r.isRemoved() || r.getLevel() != level || !level.hasChunkAt(r.getBlockPos())) continue;

            if (r.kind == Rig.SWEEP) { Oars.tick(level,r); continue; }
            if (r.kind.fitting() && !r.kind.carrier()) { Fittings.tick(level,r); continue; }
            if (r.kind == Rig.HELM || r.kind == Rig.SAIL_WINCH) {
                float rpm = WinchControl.occupied(r)?0:shaftSpeed(level,r);
                if (rpm != 0 && r.damage < 4) {
                    r.travel += rpm/64.;
                    int step = (int)r.travel;
                    r.travel -= step;
                    if (step != 0 && r.kind == Rig.HELM) {
                        int angle = Math.clamp(r.angle+step,-45,45);
                        if (angle != r.angle) { r.angle = angle; r.sync(); }
                    } else if (step != 0) {
                        var end = SheetTool.endpoint(r);
                        if (end != null && end.hasSail && end.damage < 4) {
                            end.target = Math.clamp(end.opening+step,0,60);
                            end.setChanged();
                        }
                    }
                }
            }
            if (r.kind == Rig.SAIL_WINCH && !WinchControl.occupied(r)) {
                int power = level.getBestNeighborSignal(r.getBlockPos());
                if (power != r.signal) {
                    r.signal = power;
                    var end = SheetTool.endpoint(r);
                    if (end != null && end.hasSail && r.damage < 4 && end.damage < 4) {
                        end.target = power * 4;
                        end.sync();
                    }
                }
            }
            int oldAngle=r.angle, oldOpening=r.opening;
            if (r.hasSail && (r.backing ? r.aback<RigEntity.ABACK : r.aback>0)) {
                r.aback+=r.backing?1:-1;
                if (r.aback%4==0) r.sync();
                else r.setChanged();
                if (r.aback==RigEntity.ABACK/2 && r.opening>0) RigSounds.play(r,net.minecraft.sounds.SoundEvents.WOOL_BREAK,.9f,.55f);
            }
            if (r.stud>0) {
                // Run out only before the wind, with the whole sail set.
                if (level.getGameTime()%10==0) {
                    var w=RigFit.wind(level,r);
                    double b=ForeAft.bearing(w.z,w.x);
                    r.running=r.opening==60 && r.target==60 && r.aback==0 && Math.hypot(w.x,w.z)>.5 && b>(r.running?112:122);
                }
                if (r.running ? r.studOpen<RigEntity.STUD_TIME : r.studOpen>0) {
                    r.studOpen+=r.running?1:-1;
                    if (r.studOpen%5==0) r.sync();
                    else r.setChanged();
                }
            }
            if (r.foreAft()) { if (r.damage<4 && level.getGameTime()%2==0) RigFit.tend(r); }
            else if (r.hasSail && r.damage<4 && r.angle!=r.trimTarget) {
                r.angle+=Math.clamp(r.trimTarget-r.angle,-2,2);
                if (r.angle==r.trimTarget || level.getGameTime()%2==0) r.sync();
                else r.setChanged();
            }
            if (r.measured && r.blocked) r.target=0;
            if (r.hasSail && r.opening != r.target) {
                r.opening += Math.clamp(r.target-r.opening,-2,2);
                if (r.opening % 4 == 0 || r.opening == r.target) r.sync();
                else r.setChanged();
            }
            if(r.kind.carrier()) r.sounds.tick(r,level.getGameTime(),oldOpening,oldAngle);
            if (!r.hasSail && r.kind != Rig.HELM && r.kind != Rig.KEEL) continue;
            var ship = Sable.HELPER.getContaining(level,r.getBlockPos());
            if (ship != null) ships.computeIfAbsent(ship,k -> new ArrayList<>()).add(r);
        }
        // Evaluate all cables against the same tick's spar and sail positions.
        for (var r:loaded) if (r.offset!=null && !r.isRemoved() && r.getLevel()==level
                && level.hasChunkAt(r.getBlockPos())) r.rigging.tick(r);
        if (level.getGameTime()%10==0)
            for (var r:loaded) if (r.kind==Rig.MAST_BAND && r.getLevel()==level) r.shroudLoad=0;
        for (var r:loaded) {
            if (r.isRemoved() || r.getLevel()!=level || !r.hasSail) continue;
            if (r.measured && level.getGameTime()%10==0) RigLayout.check(r);
            if ((r.portLead!=r.nextPortLead || r.starboardLead!=r.nextStarboardLead
                    || Math.abs(r.portForce-r.portSheet)>.05 || Math.abs(r.starboardForce-r.starboardSheet)>.05)
                    && level.getGameTime()%5==0) {
                r.portLead=r.nextPortLead;
                r.starboardLead=r.nextStarboardLead;
                r.portSheet=(float)r.portForce;
                r.starboardSheet=(float)r.starboardForce;
                r.sync();
            }
            r.nextPortLead=r.nextStarboardLead=0;
            r.portForce=r.starboardForce=0;
        }
        ships.forEach((ship,parts) -> {
            if (CrewRig.piloted(ship)) { CrewRig.fill(level,parts); return; }
            var bounds = ship.boundingBox();
            double x = (bounds.minX()+bounds.maxX())*.5;
            double z = (bounds.minZ()+bounds.maxZ())*.5;
            double surface = floodWaterSurface(level,x,bounds.minY(),z,level.getGameTime());
            if (bounds.minY() <= surface+1 && bounds.maxY() >= surface) drive(level,parts,surface);
            else if(bounds.maxY()<surface) for(var r:parts) {
                if(r.hasSail && r.pressure!=0) {
                    r.pressure=0;
                    r.sync();
                }
            }
        });
    }

    public static final Map<Object,double[]> TRACE=new HashMap<>();
    public static void trace(ServerLevel level,BlockPos block,int k,Vector3d point,double fx,double fz) {
        var c=shipCenter(level,block);
        if(c==null) return;
        TRACE.computeIfAbsent(Sable.HELPER.getContaining(level,block),x->new double[8])[k]+=(point.z-c.z)*fx-(point.x-c.x)*fz;
    }
    private static void drive(ServerLevel level, List<RigEntity> parts,double waterline) {
        parts.sort(Comparator.comparing(RigEntity::getBlockPos));
        RigEntity helm = null, first = null;
        double total = 0, astern = 0;
        int keels=0;
        for (var r : parts) {
            if (r.kind == Rig.HELM && helm == null) helm = r;
            if (r.hasSail && (first==null || r.hungAt<first.hungAt)) first=r;
            if (r.kind==Rig.KEEL) keels++;
        }
        var ref = first!=null ? first : helm!=null ? helm : parts.getFirst();
        var pos = ref.getBlockPos();
        double mass = getSubLevelMass(level,pos);
        var q = getOrientationFor(level,pos);
        if (mass <= 0 || q == null || q.transform(new Vector3d(0,1,0)).y < .26) return;
        var dir = ref.facing();
        var bow = q.transform(new Vector3d(dir.getStepX(),0,dir.getStepZ()));
        bow.y = 0;
        bow.normalize();
        var side = new Vector3d(-bow.z,0,bow.x);
        var w = wind(level,pos);
        var wind = new Vector3d(w.x(),0,w.z());
        double strongest=0;
        var localWind = q.transformInverse(new Vector3d(wind));
        if (localWind.lengthSquared()>.001) localWind.normalize();
        for (var r:parts) {
            if (!r.hasSail) continue;
            // A reversed installation cannot fill toward the stern or drive the ship backwards.
            if (r.facing()!=dir) {
                if (r.target!=0) { r.target=0; r.sync(); }
                continue;
            }
            if (level.getGameTime()%10==0 || parts.size()==1) {
                r.exposure = 1;
                int budget = 32;
                for (var other:parts) {
                    if (budget--==0) break;
                    if (other==r || other.facing()!=dir || other.area()==0) continue;
                    // Sails set along the ship feed each other through the slot between them.
                    if (r.foreAft() || other.foreAft()) continue;
                    var diff = r.getBlockPos().subtract(other.getBlockPos());
                    double along = diff.getX()*localWind.x + diff.getZ()*localWind.z;
                    double across = diff.getZ()*localWind.x - diff.getX()*localWind.z;
                    double shadow = SailingMath.exposure(along,across,diff.getY(),other.width,other.height);
                    r.exposure = Math.min(r.exposure,1-(1-shadow)*other.opening/60.);
                }
                var head=localToWorld(level,r.getBlockPos().getCenter());
                if(head!=null) r.exposure*=SailingMath.dryFraction(head.y+(r.foreAft() && r.kindOfSail().stay?r.height:0)-waterline,r.height*r.opening/60.);
            }
            double active=r.area()*r.exposure,set=r.set();
            total += active*Math.max(0,set);
            strongest=Math.max(strongest,active*Math.max(0,set));
            astern += active*Math.max(0,-set);
        }
        for (var r : parts) {
            var block = r.getBlockPos();
            var point = localToWorld(level,Vec3.atCenterOf(block));
            if (point == null) continue;
            var v = getVelocityAtWorldPoint(level,block,point);
            if (v == null) continue;
            double fwd = v.dot(bow), slip = v.dot(side);
            r.speed = fwd;
            if (r.kind == Rig.HELM) continue;
            double ahead = 0, lateral = 0;
            if (r.hasSail) {
                if(r.facing()!=dir) continue;
                var flow=wind(level,block);
                wind.set(flow.x(),0,flow.z());
                if(wind.lengthSquared()<1e-9) {
                    if(r.pressure!=0) {r.pressure=0;r.sync();}
                    continue;
                }
                double trim = Math.toRadians(r.angle + r.facing().toYRot() - dir.toYRot()), set=r.set();
                double pressure = ((wind.dot(bow)-fwd)*Math.cos(trim) + (wind.dot(side)-slip)*Math.sin(trim))*r.exposure;
                if (r.foreAft()) {
                    // side points to starboard, the boom angle to port.
                    var face=ForeAft.normal(r.angle,new Vector3d());
                    pressure=((wind.dot(bow)-fwd)*face.z-(wind.dot(side)-slip)*face.x)*r.exposure;
                }
                pressure=set>=0 ? pressure*set : Math.abs(pressure)*set;
                int bracing=Integer.bitCount(r.supportMask);
                if (Math.abs(pressure)*r.opening/60 > 15+3*r.material+bracing+(r.foreAft() && r.kindOfSail()==ForeAft.JUNK?6:0) && r.damage<4) {
                    if (++r.overload >= 400) {
                        r.damage++;
                        RigSounds.damage(r);
                        r.overload=0;
                        if (r.damage==4) r.target=0;
                        r.sync();
                    }
                } else r.overload=Math.max(0,r.overload-2);
                if ((Math.abs(pressure-r.pressure) > .5 || pressure==0 && r.pressure!=0) && level.getGameTime()%5 == 0) {
                    r.pressure = (float)pressure;
                    r.sync();
                }
                double active=r.area()*r.exposure;
                if (total+astern <= 0 || active <= 0) continue;
                if (set>0) {
                    double target = r.foreAft() ? r.kindOfSail().targetSpeed(mass,wind.dot(bow),wind.dot(side),r.angle,r.auto)
                            : SailingMath.targetSpeed(mass,wind.dot(bow),wind.dot(side),trim);
                    double drive=SailingMath.combinedAcceleration(mass,total,strongest,fwd,target);
                    if (r.foreAft()) drive*=r.kindOfSail().power(wind.dot(bow),wind.dot(side),r.angle,r.auto);
                    ahead = Math.min(5.6,drive*SailingMath.windLoad(pressure)) * active*set/total;
                } else if (set<0) {
                    double target=SailingMath.sternway(mass,wind.dot(bow),wind.dot(side));
                    ahead = -SailingMath.backing(mass,astern,fwd,target) * active*-set/astern;
                }
                lateral = Math.clamp((wind.dot(side)-slip)*.025,-.35,.35) * active/(total+astern);
                if (r.foreAft()) {
                    // A heeling mast carries the drive out over the water and turns the ship into the wind. A fifth of that is left:
                    // enough to feel in the wheel, little enough for the rudder of a small boat.
                    var middle=shipCenter(level,block);
                    if (middle!=null) {
                        var up=q.transform(new Vector3d(0,1,0));
                        point.fma(-.8*((point.x-middle.x)*up.x+(point.y-middle.y)*up.y+(point.z-middle.z)*up.z),up);
                    }
                }
                trace(level,block,0,point,ahead*bow.x,ahead*bow.z); trace(level,block,1,point,lateral*side.x,lateral*side.z);
                applySailForce(level,block,mass*(ahead*bow.x+lateral*side.x),
                        mass*(ahead*bow.z+lateral*side.z),point.x,point.z,.05);
                continue;
            } else {
                double surface = floodWaterSurface(level,point.x,point.y,point.z,level.getGameTime());
                if (!Double.isFinite(surface)) continue;
                lateral = SailingMath.lateral(fwd,slip,0,surface-point.y+.5)
                        * (4-r.damage)/4. / Math.sqrt(keels);
            }
            // Limit the heel lever of the keel assist. Native fluid drag already acts below the waterline.
            var center=shipCenter(level,block);
            double height=center==null?point.y:Math.max(point.y,center.y-.65);
            trace(level,block,2,point,ahead*bow.x+lateral*side.x,ahead*bow.z+lateral*side.z);
            applyForceAtWorldPoint(level,block,mass*(ahead*bow.x+lateral*side.x),0,
                    mass*(ahead*bow.z+lateral*side.z),point.x,height,point.z,.05);
        }
    }
}
