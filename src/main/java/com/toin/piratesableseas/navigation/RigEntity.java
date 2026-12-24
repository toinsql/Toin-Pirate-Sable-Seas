package com.toin.piratesableseas.navigation;

import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

public final class RigEntity extends BlockEntity {
    final Rig kind;
    java.util.UUID drumId;
    boolean hasSail;
    int cut, angle, trimTarget, damage, material;
    int tear=0x8080;
    /** Canvas laid aback on purpose, to stop the ship and drive it astern. progress runs from 0 to ABACK. */
    static final int ABACK=60;
    int aback;
    boolean backing;
    /** Fore-and-aft sails mind their own sheet until somebody hauls on it. */
    boolean auto=true;
    /** Lean of the stay that carries the sail: blocks aft for each block up. */
    float rake;
    boolean swinging;
    /** What a sweep is doing: -1 backs water, 1 pulls ahead. */
    int stroke;
    /** Width of the studding sails at each end of the yard, and how far they are run out. */
    static final int STUD_TIME=30;
    int stud,studOpen;
    boolean running;
    /** Bollard at the other end of the mooring rope, in the coordinates of its own level or plot, and how much rope is out. */
    BlockPos moor;
    float slack;
    /** The boat that hangs from the davits. */
    ItemStack stowed=ItemStack.EMPTY;
    /** What the part shows: share of the hold under water, or the heading to keep. */
    float gauge;
    DeckWheel.Drive wheel;
    boolean foreAft() { return hasSail && ForeAft.is(cut); }
    ForeAft kindOfSail() { return ForeAft.of(cut); }
    /** 1 when the canvas drives ahead, -1 when it lies flat aback. */
    double set() { return 1-2.*aback/ABACK; }
    boolean measured, blocked, reverseMount;
    long hungAt=Long.MAX_VALUE;
    int mastHeight;
    int supportMask;
    double shroudLoad;
    private long lastInspection=Long.MIN_VALUE;
    private RigLayout visibleLayout;
    RigLayout visualLayout() {
        long tick=level.getGameTime();
        if (visibleLayout==null || tick<lastInspection || tick-lastInspection>=5) {
            lastInspection=tick;
            visibleLayout=RigLayout.inspect(this);
        }
        return visibleLayout;
    }
    private long guideTick=Long.MIN_VALUE;
    private BlockPos pivot;

    RigEntity guidePivot() {
        if (kind!=Rig.PULLEY) return null;
        long tick=level.getGameTime();
        if (tick!=guideTick) {
            guideTick=tick;
            pivot=null;
            search: for (var d:Direction.Plane.HORIZONTAL) {
                for (int i=1;i<=17;i++) {
                    BlockPos q=worldPosition.relative(d,i);
                    if (!level.hasChunkAt(q) || !(level.getBlockEntity(q) instanceof RigEntity yard)
                            || yard.kind!=Rig.YARD || yard.facing().getAxis()==d.getAxis()) break;
                    if (yard.hasSail) {
                        pivot=q;
                        break search;
                    }
                }
            }
        }
        return pivot!=null && level.hasChunkAt(pivot) && level.getBlockEntity(pivot) instanceof RigEntity r ? r:null;
    }

    int width = 5, height = 4, color = 0xfff1d5;
    int opening, target;
    final RigSounds sounds=new RigSounds();
    BlockPos offset;
    final RunningRigging rigging=new RunningRigging();
    double sentTension,sentLength,portForce,starboardForce;
    float portSheet,starboardSheet;
    int portLead,starboardLead,nextPortLead,nextStarboardLead;
    byte[] art = new byte[0], reverse = new byte[0];
    byte[] profile = SailingMath.fullProfile();
    int signal;
    double travel;
    double exposure = 1;
    int overload;
    long lastOperatorTick = -1;
    float pressure;
    double speed;

    public RigEntity(BlockPos pos, BlockState state) {
        super(Rig.TYPE.get(),pos,state);
        kind = ((RigBlock)state.getBlock()).kind;
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) Navigation.track(this);
    }

    Direction supportFacing() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }
    Direction facing() { return reverseMount ? supportFacing().getOpposite() : supportFacing(); }

    static Direction installationSide(Direction normal,Direction clicked,double eyeSide) {
        if (clicked.getAxis()==normal.getAxis()) return clicked;
        return eyeSide<0 ? normal.getOpposite() : normal;
    }

    private Direction installationSide(Player player,BlockHitResult hit) {
        var eye=player.getEyePosition();
        var local=com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.worldToLocal(level,eye,worldPosition);
        var d=supportFacing();
        double dx=(local==null?eye.x:local.x)-worldPosition.getX()-.5;
        double dz=(local==null?eye.z:local.z)-worldPosition.getZ()-.5;
        return installationSide(d,hit.getDirection(),dx*d.getStepX()+dz*d.getStepZ());
    }
    double area() {
        return !hasSail ? 0 : (width * height * SailingMath.area(cut,profile) + 1.8 * stud * height * studOpen / STUD_TIME)
                * opening / 60.0 * (4 - damage) / 4;
    }

    void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }

    private void savePlan(CompoundTag t) {
        t.putInt("Cut",cut);
        t.putByteArray("Profile",profile);
        t.putInt("Width",width);
        t.putInt("Height",height);
        t.putInt("Color",color);
        t.putInt("Fabric",material);
        t.putInt("Damage",damage);
        t.putInt("Tear",tear);
        if (reverse.length>0) t.putByteArray("Reverse",reverse.clone());
        if (art.length > 0) t.putByteArray("Art",art.clone());
    }
    private void readPlan(CompoundTag t) {
        cut = Math.clamp(t.getInt("Cut"),0,SailingMath.STUD);
        profile = t.getByteArray("Profile");
        if (!SailingMath.validProfile(profile)) profile = SailingMath.fullProfile();
        width = t.contains("Width") ? Math.clamp(t.getInt("Width"),2,12) : 5;
        height = t.contains("Height") ? Math.clamp(t.getInt("Height"),2,12) : 4;
        color = t.contains("Color") ? t.getInt("Color") & 0xffffff : 0xfff1d5;
        material = Math.clamp(t.getInt("Fabric"),0,2);
        damage = Math.clamp(t.getInt("Damage"),0,4);
        tear=t.contains("Tear") ? t.getInt("Tear") & 65535 : 0x8080;
        if (t.getBoolean("KeepArt")) return;
        byte[] back=t.getByteArray("Reverse");
        reverse=SailArt.valid(back) ? back.clone() : new byte[0];
        byte[] data = t.getByteArray("Art");
        art = SailArt.valid(data) ? data.clone() : new byte[0];
    }
    ItemStack pack() {
        ItemStack stack = Rig.SAIL.get().getDefaultInstance();
        CompoundTag t = new CompoundTag();
        savePlan(t);
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(t));
        return stack;
    }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider lookup) {
        super.saveAdditional(t,lookup);
        savePlan(t);
        t.putBoolean("Hung",hasSail);
        if (hasSail) {
            t.putBoolean("ReverseMount",reverseMount);
            t.putLong("HungAt",hungAt);
        }
        t.putBoolean("Measured",measured);
        t.putInt("Angle",angle);
        if (hasSail) t.putInt("TrimTarget",trimTarget);
        if (aback>0 || backing) { t.putInt("Aback",aback); t.putBoolean("Backing",backing); }
        if (foreAft()) { t.putBoolean("Sheeted",!auto); t.putFloat("Rake",rake); }
        if (stud>0) { t.putInt("Stud",stud); t.putInt("StudOpen",studOpen); }
        if (moor!=null) { t.putLong("Moor",moor.asLong()); t.putFloat("Slack",slack); }
        if (!stowed.isEmpty()) t.put("Stowed",stowed.save(lookup));
        if (gauge!=0) t.putFloat("Gauge",gauge);
        if (kind==Rig.SHIP_LANTERN && !auto) t.putBoolean("Out",true);
        if (blocked) t.putBoolean("Blocked",true);
        t.putInt("Opening",opening);
        if (stroke!=0) t.putInt("Stroke",stroke);
        t.putInt("Target",target);
        t.putFloat("Pressure",pressure);
        t.putInt("PortLead",portLead);
        t.putInt("StarboardLead",starboardLead);
        t.putFloat("Port",portSheet);
        t.putFloat("Starboard",starboardSheet);
        if (drumId!=null) t.putUUID("DrumId",drumId);
        if (offset != null) {
            t.putInt("RouteFacing",supportFacing().get2DDataValue());
            t.putLong("Line",offset.asLong());
            rigging.save(t);
        }
    }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider lookup) {
        super.loadAdditional(t,lookup);
        readPlan(t);
        hasSail = t.getBoolean("Hung");
        reverseMount=hasSail && t.getBoolean("ReverseMount");
        hungAt=hasSail && t.contains("HungAt") ? t.getLong("HungAt") : Long.MAX_VALUE;
        measured=t.getBoolean("Measured");
        int most=foreAft() ? ForeAft.LOOSE : 75;
        angle = Math.clamp(t.getInt("Angle"),-most,most);
        trimTarget=t.contains("TrimTarget") ? Math.clamp(t.getInt("TrimTarget"),-most,most) : angle;
        aback=Math.clamp(t.getInt("Aback"),0,ABACK);
        backing=t.getBoolean("Backing");
        auto=!t.getBoolean("Sheeted") && !t.getBoolean("Out");
        moor=t.contains("Moor") ? BlockPos.of(t.getLong("Moor")) : null;
        slack=Math.clamp(t.getFloat("Slack"),0f,Moorings.LONGEST);
        stowed=t.contains("Stowed") ? ItemStack.parseOptional(lookup,t.getCompound("Stowed")) : ItemStack.EMPTY;
        gauge=t.getFloat("Gauge");
        rake=Math.clamp(t.getFloat("Rake"),0f,4f);
        blocked=t.getBoolean("Blocked");
        stud=hasSail ? Math.clamp(t.getInt("Stud"),0,4) : 0;
        studOpen=Math.clamp(t.getInt("StudOpen"),0,STUD_TIME);
        opening = Math.clamp(t.getInt("Opening"),0,60);
        stroke=Math.clamp(t.getInt("Stroke"),-1,1);
        target = Math.clamp(t.getInt("Target"),0,60);
        pressure = t.getFloat("Pressure");
        offset = t.contains("Line") ? BlockPos.of(t.getLong("Line")) : null;
        drumId=t.hasUUID("DrumId")?t.getUUID("DrumId"):null;
        rigging.load(t);
        if (offset!=null && t.contains("RouteFacing")) {
            int turns=Math.floorMod(supportFacing().get2DDataValue()-t.getInt("RouteFacing"),4);
            var rotation=net.minecraft.world.level.block.Rotation.values()[turns];
            offset=offset.rotate(rotation);
            for(int i=0;i<rigging.guides.length;i++) rigging.guides[i]=rigging.guides[i].rotate(rotation);
        }
        portLead=t.getInt("PortLead");
        starboardLead=t.getInt("StarboardLead");
        portSheet=t.getFloat("Port");
        starboardSheet=t.getFloat("Starboard");
        if (offset != null && (offset.equals(BlockPos.ZERO) || !offset.closerThan(BlockPos.ZERO,49))) offset = null;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }
    private byte[] sentFront, sentBack;

    // Chunk snapshots always contain both faces. Motion packets reuse the last broadcast artwork.
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this,(entity,lookup)->{
            CompoundTag tag=getUpdateTag(lookup);
            if (sentFront==art && sentBack==reverse) {
                tag.remove("Art");
                tag.remove("Reverse");
                tag.putBoolean("KeepArt",true);
            }
            sentFront=art;
            sentBack=reverse;
            return tag;
        });
    }

    boolean accepts(ItemStack s) {
        return s.is(Rig.TOOL.get()) || s.is(Rig.SAIL.get()) || s.is(Rig.PATCH.get()) || s.is(Items.SHEARS)
                || s.is(Rig.KIT.get()) || s.is(Rig.EXTENDER.get()) || s.getItem() instanceof DyeItem
                || s.is(Items.STICK) || kind==Rig.CLEAT && s.is(Items.STRING) || kind.fitting() && Fittings.accepts(kind,s)
                || (kind == Rig.SAIL_LOFT && (s.is(ItemTags.WOOL) || s.is(Items.STRING)
                || s.is(Items.LEATHER) || s.is(Items.PAPER)));
    }

    ItemStack packStud() {
        var spare=Rig.SAIL.get().getDefaultInstance();
        var t=new CompoundTag();
        t.putInt("Cut",SailingMath.STUD); t.putInt("Width",stud); t.putInt("Height",height); t.putInt("Color",color);
        spare.set(DataComponents.CUSTOM_DATA,CustomData.of(t));
        return spare;
    }
    static String title(int cut) {
        return cut==SailingMath.STUD ? "Cutelo" : ForeAft.is(cut) ? ForeAft.of(cut).title : new String[]{"Retangular","Triangular","Buja","Trapezoidal","Livre"}[Math.clamp(cut,0,4)];
    }
    static void tell(Player p, String msg) { p.displayClientMessage(Component.literal(msg),true); }

    void interact(Player p, ItemStack s, BlockHitResult hit) {
        if (!p.mayBuild()) return;
        if (kind.fitting() && Fittings.interact(this,p,s,hit)) return;
        if (s.is(Rig.KIT.get()) || s.is(Rig.EXTENDER.get())) {
            NavalCombat.repair(this,p,s);
            return;
        }
        if (kind==Rig.YARD && !hasSail && (s.is(Rig.TOOL.get()) || s.is(Rig.SAIL.get()))) {
            var pivot=RigLayout.pivot(this);
            if (pivot!=this) {
                if (level.mayInteract(p,pivot.getBlockPos())) pivot.interact(p,s,hit);
                return;
            }
        }
        if (s.is(Rig.TOOL.get())) {
            if (kind==Rig.HELM && level instanceof net.minecraft.server.level.ServerLevel server) {
                p.sendSystemMessage(Component.literal(Navigation.report(server,this)));
                return;
            }
            if (kind==Rig.YARD && !hasSail) {
                RigLayout.inspect(this).describe(p);
                return;
            }
            SheetTool.select(this,p,s);
            return;
        }
        if (s.is(Rig.PATCH.get()) && damage > 0) {
            damage--;
            RigSounds.play(this,SoundEvents.WOOL_PLACE,.86f,1.3f);
            s.consume(1,p);
        } else if (kind == Rig.SAIL_LOFT) {
            if (s.is(ItemTags.WOOL)) {
                int cost = SailingMath.cost(width,height,cut,profile,material);
                if (!p.isCreative() && s.getCount() < cost) {
                    tell(p,"Lã necessária × " + cost);
                    return;
                }
                s.consume(cost,p);
                RigSounds.play(this,SoundEvents.SHEEP_SHEAR,.72f,.93f);
                p.getInventory().placeItemBackInInventory(pack());
            } else if (s.getItem() instanceof DyeItem dye) {
                color = dye.getDyeColor().getTextureDiffuseColor() & 0xffffff;
                s.consume(1,p);
            }
            else if (s.is(Items.STICK)) width = width == 12 ? 2 : width + 1;
            else if (s.is(Items.STRING)) height = height == 12 ? 2 : height + 1;
            else if (s.is(Items.LEATHER)) material = (material + 1) % 3;
            else if (s.is(Rig.SAIL.get())) {
                readPlan(s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag());
                damage = 0;
            } else if (s.is(Items.PAPER)) art = reverse = new byte[0];
            else cut = cut>=ForeAft.FIRST ? 0 : (cut + 1) % 4;
            if (!s.is(ItemTags.WOOL)) RigSounds.play(this,SoundEvents.BOOK_PAGE_TURN,.53f,1.13f);
            tell(p,title(cut) + " • " + width + " × " + height
                    + " • " + new String[]{"Algodão","Lona","Lona reforçada"}[material]);
        } else if (kind == Rig.HELM) {
            var d = facing().getClockWise();
            double side = hit.getLocation().subtract(worldPosition.getCenter()).dot(net.minecraft.world.phys.Vec3.atLowerCornerOf(d.getNormal()));
            if (p instanceof net.minecraft.server.level.ServerPlayer server && !server.isFakePlayer()) {
                WinchControl.board(server,this,null,WinchControl.HELM);
                return;
            }
            angle = Math.abs(side) < .1 ? 0 : Math.clamp(angle + (side > 0 ? 15 : -15),-45,45);
            RigSounds.play(this,SoundEvents.WOODEN_BUTTON_CLICK_ON,.37f,.76f);
            tell(p,"Timão antigo • " + Math.round(speed * 10) / 10.0 + " m/s • Ligue o timão do Aeronautics ao rolamento mecânico.");
        } else if (kind == Rig.SAIL_WINCH || kind == Rig.CLEAT) {
            var end=SheetTool.endpoint(this);
            if (kind==Rig.CLEAT && s.is(Items.STRING) && end!=null && end.hasSail && !end.foreAft()) {
                rigging.sheet=!rigging.sheet;
                RigSounds.tie(this);
                rigging.line.reset();
                tell(p,rigging.sheet?"Escota • presa ao canto inferior":"Braço • preso à ponta da verga");
                sync();
                return;
            }
            if (s.is(Items.SHEARS) && offset!=null) { rigging.release(this,false); return; }
            else if(kind==Rig.SAIL_WINCH && p instanceof net.minecraft.server.level.ServerPlayer server
                    && end!=null && end.hasSail && !rigging.sheet) WinchControl.board(server,this,end);
            else if(kind==Rig.CLEAT && end!=null && p instanceof net.minecraft.server.level.ServerPlayer server
                    && !server.isFakePlayer() && (end.hasSail || end.kind==Rig.MAST_BAND))
                WinchControl.board(server,this,end,!end.hasSail?WinchControl.SHROUD:rigging.sheet && !end.foreAft()?WinchControl.CLEW:WinchControl.BRACE);
            else SheetTool.operate(this,p);
            return;
        } else if (kind.carrier()) {
            var cloth=s.is(Rig.SAIL.get()) ? s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag() : null;
            if (cloth!=null && cloth.getInt("Cut")==SailingMath.STUD) {
                if (kind!=Rig.YARD || !hasSail || foreAft()) { tell(p,"Cutelo • vai numa verga que já tem vela redonda"); return; }
                if (stud>0) { tell(p,"Esta verga já tem cutelos"); return; }
                stud=Math.clamp(cloth.getInt("Width"),2,4);
                studOpen=0;
                RigSounds.tie(this);
                s.consume(1,p);
                tell(p,"Cutelos • abrem sozinhos com o vento por trás e a vela toda aberta");
            } else if (s.is(Items.SHEARS) && stud>0) {
                p.getInventory().placeItemBackInInventory(packStud());
                stud=studOpen=0;
                RigSounds.play(this,SoundEvents.SHEEP_SHEAR,.68f,1.1f);
            } else if (s.is(Rig.SAIL.get()) && !hasSail) {
                var plan=s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
                var bow=Navigation.bowSail(this);
                if (ForeAft.is(plan.getInt("Cut"))) {
                    if (!RigFit.raise(this,p,plan,hit,bow)) return;
                    readPlan(plan);
                    s.consume(1,p);
                    sync();
                    return;
                }
                if (kind==Rig.BOWSPRIT) { tell(p,"Gurupés • leva bujarrona ou vela de estai"); return; }
                Direction front=installationSide(p,hit);
                if (bow!=null && bow.facing()!=front) {
                    tell(p,"Instale pelo mesmo lado da primeira vela do navio");
                    return;
                }
                if (kind==Rig.YARD && !RigLayout.install(this,p,plan,front)) return;
                reverseMount=front!=supportFacing();
                hungAt=level.getGameTime();
                angle=trimTarget=0;
                pressure=0;
                tell(p,"Frente da vela • "+switch(front) {
                    case NORTH -> "norte";
                    case SOUTH -> "sul";
                    case EAST -> "leste";
                    default -> "oeste";
                }+" no eixo local");
                readPlan(plan);
                blocked=false;
                measured=kind==Rig.YARD;
                hasSail = true;
                RigSounds.tie(this);
                target = 60;
                s.consume(1,p);
            } else if (hasSail && s.is(Items.SHEARS)) {
                p.getInventory().placeItemBackInInventory(pack());
                hasSail = false;
                RigSounds.play(this,SoundEvents.SHEEP_SHEAR,.68f,.85f);
                reverseMount=false;
                hungAt=Long.MAX_VALUE;
                measured=backing=false;
                aback=0;
                auto=true;
                opening = target = damage = 0;
                art = reverse = new byte[0];
            } else if (hasSail && s.getItem() instanceof DyeItem dye) {
                RigSounds.play(this,SoundEvents.WOOL_PLACE,.61f,1.25f);
                color = dye.getDyeColor().getTextureDiffuseColor() & 0xffffff;
                s.consume(1,p);
            } else if (hasSail && s.isEmpty()) {
                if (p instanceof net.minecraft.server.level.ServerPlayer server && !server.isFakePlayer()
                        && WinchControl.board(server,this,this,WinchControl.HAND)) return;
                adjust(p,false);
                return;
            } else return;
        } else if (kind==Rig.SWEEP) {
            if (p instanceof net.minecraft.server.level.ServerPlayer server) WinchControl.board(server,this,null,WinchControl.OAR);
            return;
        } else {
            if(kind==Rig.WIND_CHICKEN) RigSounds.play(this,SoundEvents.CHICKEN_AMBIENT,.38f,1.2f);
            if(kind==Rig.WIND_CHICKEN && p instanceof net.minecraft.server.level.ServerPlayer server && !server.isFakePlayer()
                    && WinchControl.board(server,this,null,WinchControl.WEATHER)) return;
            var wind = Navigation.wind(level,worldPosition);
            tell(p,"Vento " + Math.round(Math.hypot(wind.x(),wind.z()) * 10) / 10.0 + " m/s");
        }
        sync();
    }

    void adjust(Player p, boolean trim) {
        if (lastOperatorTick == level.getGameTime() || damage >= 4) return;
        lastOperatorTick = level.getGameTime();
        if (trim && foreAft()) { auto=false; trimTarget = Math.clamp(Math.abs(trimTarget) + (p.isShiftKeyDown()?-15:15),ForeAft.CLOSE,ForeAft.LOOSE); }
        else if (trim) trimTarget = Math.clamp(trimTarget + (p.isShiftKeyDown()?-15:15),-75,75);
        else target = Math.clamp(target + (p.isShiftKeyDown()?20:-20),0,60);
        tell(p,"Vela " + Math.round(target * 100f / 60) + "% • " + trimTarget + "°");
        sync();
    }
}
