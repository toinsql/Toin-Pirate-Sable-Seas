package com.toin.piratesableseas.giants;

import com.toin.piratesableseas.giants.body.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;

/**
 * Something too big for a box. The body is a {@link Shape}: what is drawn is what is solid, what is hit and what hits.
 * Subclasses write {@link #think} and say what each act does; moving, being stood on, dying and being carved live here.
 */
public abstract class Giant extends Mob {
    public static final int DEATH=9;
    private static final EntityDataAccessor<Integer> ACT=SynchedEntityData.defineId(Giant.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLAGS=SynchedEntityData.defineId(Giant.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE=SynchedEntityData.defineId(Giant.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> HEADING=SynchedEntityData.defineId(Giant.class,EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> AIM=SynchedEntityData.defineId(Giant.class,EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> MARK=SynchedEntityData.defineId(Giant.class,EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Long> FLENSED=SynchedEntityData.defineId(Giant.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> GONE=SynchedEntityData.defineId(Giant.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> STROKE=SynchedEntityData.defineId(Giant.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> CARCASS=SynchedEntityData.defineId(Giant.class,EntityDataSerializers.BOOLEAN);

    public final Kind kind;
    public final Body body;
    public final Anim anim;
    public final Motion m=new Motion();
    private final Rig rig;
    /** The body at the end of the last tick. Everything collides with this one until the next is settled. */
    public Shape solid;
    private Shape next;
    /** Client: skin matrices at both ends of the current tick. */
    public float[] drawn0,drawn1;

    /** Way through the water, in blocks per tick. */
    protected Vec3 way=Vec3.ZERO;
    protected double speed,wantSpeed,wantY=Double.NaN,climb=.16,thrust=.03;
    protected float wantYaw,turnMost=1.1f,wantRoll;
    /** Out of its own control: only gravity and the sea move it. */
    protected boolean thrown;
    protected Vec3 shove=Vec3.ZERO;
    /** Water it needs under and around it. */
    protected int draft=12;
    protected double width=8;
    /** How deep below the sea it swims when nothing is going on. */
    protected double cruise=6;

    protected final RandomSource dice=getRandom();
    protected int wait,calm,since;
    private int seen,adrift;
    private short[] meat,bones;
    private long died;
    private boolean prized;
    private ServerBossEvent bar;
    private final Set<Integer> struck=new HashSet<>();
    private List<ServerPlayer> riders=List.of();
    private final Map<String,boolean[]> parts=new HashMap<>();
    /** Damage that came through since the act began, for the ones that flinch. */
    protected float pain;
    /** Tests and films: it only does what it is told. */
    public boolean puppet;
    /** Things standing on it, last pose for whoever measures speed, last time it hit a ship. */
    int crowd;
    Shape earlier;
    long lastBump;

    protected Giant(EntityType<? extends Giant> type,Level level,Kind kind,Anim anim) {
        super(type,level);
        this.kind=kind;
        this.anim=anim;
        body=anim.body;
        rig=new Rig(body);
        noPhysics=true;
        blocksBuilding=false;
        setNoGravity(true);
        setPersistenceRequired();
        wantYaw=m.yaw=getYRot();
        meat=new short[body.cuts];
        bones=new short[body.cuts];
        Arrays.fill(meat,(short)kind.meat());
        Arrays.fill(bones,(short)kind.bone());
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ACT,0).define(FLAGS,0).define(PHASE,0).define(HEADING,new Vector3f()).define(AIM,new Vector3f(0,0,20)).define(MARK,new Vector3f())
                .define(FLENSED,0L).define(GONE,0L).define(STROKE,0f).define(CARCASS,false);
    }

    // ------------------------------------------------------------ things a creature says
    /** Server, once per tick, while alive. */
    protected abstract void think();
    /** Client and server, when an act begins. */
    protected void began(int act) {}
    /** Client, once per tick: bubbles, glints, breath. */
    public void shimmer() {}
    /** How much of a blow gets through. Zero bounces. */
    protected float soft(Body.Hunk hunk,DamageSource by,float amount) { return hunk.weak()?2:hunk.armor()?.25f:1; }
    /** A blow landed on this piece, with what it took. */
    protected void hurtAt(Body.Hunk hunk,Vec3 at,DamageSource by,float took) {}
    /** Something loud happened near it. */
    public void heard(SoundEvent sound,Vec3 at,float volume) {}
    /** Something happened that the world announces: music, a horn, a bell. */
    protected void sensed(net.minecraft.core.Holder<net.minecraft.world.level.gameevent.GameEvent> what,Vec3 at) {}
    /** Someone used a hand or an item on a piece of it. */
    protected InteractionResult touched(Player player,InteractionHand hand,Body.Hunk hunk,Vec3 at) { return InteractionResult.PASS; }
    /** How fast the stroke runs. */
    protected float pace() { return .035f+m.speed*.30f; }
    protected float deadRoll() { return 24; }
    protected double deadDepth() { return 3; }
    /** Which cut holds the prize. */
    protected int prizeCut() { for(var h:body.hunks) if(h.cut>=0 && h.part.startsWith("head")) return h.cut; return 0; }
    protected BossEvent.BossBarColor colour() { return BossEvent.BossBarColor.BLUE; }
    /** Client: skin and glow, so that a creature can change its face. */
    public String skin() { return body.name; }
    public float glow() { return carcass()?0:1; }
    /** Client: how wet it looks. */
    public float shine() { return carcass()?.35f:.6f; }
    /** Client: 0 flesh, 1 a ghost. */
    public float ghost() { return 0; }
    /** Client: block light it always has. */
    public int ember() { return 0; }
    /** Whether hulls and it push each other. A ghost goes through. */
    protected boolean meets() { return true; }
    /** Whether somebody can touch it at all right now. */
    protected boolean firm(Entity e) { return true; }
    /** Client: whose turn it is to have its light looked up. */
    public int lit;
    /** Blood of this one. */
    public int blood() { return 0x7a1414; }

    /** Kilos it counts for against a ship. */
    protected double weight() { return 60*width*width; }
    /** How much the speed of the body is worth against a hull now. */
    protected double ram() { return 1; }
    protected void rammed(ServerSubLevel ship,Vec3 at,double speed) {}
    void shoved(Vec3 by) { if(by.lengthSqr()<4) shove=shove.add(by); }
    /** A cannon ball or a blast on the body, after its damage. */
    protected void battered(Strike.Found hit,Vec3 shot,double mass) {}
    protected void blasted(Vec3 at,double power) {}

    // ------------------------------------------------------------ acts
    public int act() { return entityData.get(ACT)&255; }
    /** Ticks into the act. */
    protected int t() { return since; }
    public void act(int act) {
        int old=entityData.get(ACT);
        entityData.set(ACT,act|((old>>8)+1&0xffffff)<<8);
        turnTo(act);
    }
    private void turnTo(int act) {
        m.last=m.act;
        m.lastT=m.t;
        m.act=act;
        m.t=0;
        since=0;
        pain=0;
        struck.clear();
        began(act);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if(level()!=null && level().isClientSide && m!=null && key.equals(ACT)) turnTo(act());
    }
    public int phase() { return entityData.get(PHASE); }
    protected void phase(int p) { entityData.set(PHASE,p); }
    public boolean flag(int bit) { return (entityData.get(FLAGS)&1<<bit)!=0; }
    public void flag(int bit,boolean on) { int f=entityData.get(FLAGS); entityData.set(FLAGS,on?f|1<<bit:f&~(1<<bit)); }
    public boolean carcass() { return entityData.get(CARCASS); }
    public long flensed() { return entityData.get(FLENSED); }
    public long gone() { return entityData.get(GONE); }
    /** Aims at a place in the world. */
    protected void aim(Vec3 p) { entityData.set(AIM,new Vector3f((float)(p.x-getX()),(float)(p.y-getY()),(float)(p.z-getZ()))); }
    protected Vec3 aim() { var a=entityData.get(AIM); return position().add(a.x,a.y,a.z); }
    protected void mark(Vec3 p) { entityData.set(MARK,new Vector3f((float)(p.x-getX()),(float)(p.y-getY()),(float)(p.z-getZ()))); }

    // ------------------------------------------------------------ life
    @Override public void tick() {
        super.tick();
        Giants.enter(this);
        since++;
        if(level() instanceof ServerLevel level) serve(level);
        else follow();
        pose();
        if(level().isClientSide) shimmer();
    }
    private void serve(ServerLevel level) {
        if(carcass()) rot(level);
        else {
            if(tickCount%5==0) riders=level.players().stream().filter(p->!p.isSpectator() && solid!=null && Footing.aboard(solid,p.getBoundingBox())).toList();
            // Nothing to decide before there is a body to do it with.
            if(!puppet && solid!=null) think();
            if(isRemoved()) return;
        }
        for(var p:riders) Footing.steady(p);
        if(!lobs.isEmpty()) land(level);
        move(level);
        entityData.set(HEADING,new Vector3f(m.yaw,m.pitch,m.roll));
        if(tickCount%40==0) entityData.set(STROKE,m.stroke);
        bar(level);
    }
    protected void move(ServerLevel level) {
        double x=getX(),y=getY(),z=getZ(),sea=Waters.surface(level,x,z);
        float yaw=m.yaw,pitch=m.pitch;
        if(thrown) {
            way=way.add(0,y>sea-body0()*.25?-.042:.03,0).scale(y>sea?1:.96);
            float flat=(float)Math.hypot(way.x,way.z);
            float want=(float)-Math.toDegrees(Math.atan2(way.y,flat+.12));
            m.pitch+=Rig.clamp(want-m.pitch,-3.4f,3.4f);
        } else {
            double turned=wantYaw;
            if(wantSpeed>.03 && !carcass()) turned=clear(level,wantYaw);
            float turn=Rig.clamp(Rig.wrap((float)turned-m.yaw)*.07f,-turnMost,turnMost);
            m.bend+=(turn-m.bend)*.12f;
            m.yaw=Rig.wrap(m.yaw+m.bend);
            speed+=Math.clamp(wantSpeed-speed,-thrust*1.5,thrust);
            double goal=Double.isNaN(wantY)?sea-cruise:wantY;
            double rise=Math.clamp((goal-y)*.06,-climb,climb);
            double vy=way.y+(rise-way.y)*.14;
            double a=Math.toRadians(m.yaw);
            way=new Vec3(-Math.sin(a)*speed,vy,Math.cos(a)*speed);
            float want=Rig.clamp((float)-Math.toDegrees(Math.atan2(vy,speed+.18)),-steep,steep);
            m.pitch+=(want-m.pitch)*.09f;
        }
        m.roll+=(wantRoll-m.roll)*.05f;
        shove=shove.scale(.86);
        double nx=x+way.x+shove.x,ny=y+way.y+shove.y,nz=z+way.z+shove.z;
        // The bottom of the sea is solid for them too.
        int depth=Waters.depth(level,nx,nz);
        if(!carcass() && depth<40) ny=Math.max(ny,level.getSeaLevel()-depth+1.5);
        if(!carcass() && depth==0 && !thrown) { nx=x; nz=z; speed*=.6; }
        setPos(nx,ny,nz);
        setYRot(m.yaw);
        setXRot(m.pitch);
        m.dive+=(m.pitch-pitch-m.dive)*.15f;
        m.speed+=((float)Math.sqrt((nx-x)*(nx-x)+(nz-z)*(nz-z))-m.speed)*.2f;
    }
    /** How far it may tip up or down while it swims, in degrees. */
    protected float steep=34;
    /** Rough half thickness. */
    protected double body0() { return width*.5; }
    /** The course closest to the one it wants that stays over deep water. */
    private double clear(ServerLevel level,double yaw) {
        if((tickCount+getId())%5!=0 && Math.abs(detour)>0) return yaw+detour;
        detour=0;
        double ahead=width+22+speed*45;
        for(int i=0;i<13;i++) {
            double turn=(i%2==0?1:-1)*((i+1)/2)*26,a=Math.toRadians(yaw+turn);
            boolean ok=true;
            for(int k=1;k<=3 && ok;k++) ok=Waters.depth(level,getX()-Math.sin(a)*ahead*k/3,getZ()+Math.cos(a)*ahead*k/3)>=draft;
            if(ok) { detour=turn; break; }
        }
        return yaw+detour;
    }
    private double detour;

    /** Client: heads where the server says, over a few ticks. */
    private void follow() {
        var h=entityData.get(HEADING);
        float yaw=m.yaw,pitch=m.pitch,k=tickCount<3?1:.34f;
        m.yaw=Rig.wrap(m.yaw+Rig.wrap(h.x-m.yaw)*k);
        m.pitch+=(h.y-m.pitch)*k;
        m.roll+=Rig.wrap(h.z-m.roll)*k;
        setYRot(m.yaw);
        setXRot(m.pitch);
        m.bend+=(Rig.wrap(m.yaw-yaw)-m.bend)*.25f;
        m.dive+=(m.pitch-pitch-m.dive)*.15f;
        m.speed+=((float)Math.hypot(getX()-xo,getZ()-zo)-m.speed)*.2f;
        float lag=entityData.get(STROKE)-m.stroke;
        if(tickCount<3 || Math.abs(lag)>8) m.stroke+=lag;
        else m.stroke+=lag*.004f;
    }
    private void pose() {
        m.age=(level().getGameTime()%240000)+(getId()%97)*41;
        m.t++;
        m.stroke+=pace()*(1-m.dead);
        m.flags=entityData.get(FLAGS);
        // The aim is eased, or a head would snap from one prey to the next.
        m.aim.lerp(entityData.get(AIM),.25f);
        m.mark.lerp(entityData.get(MARK),.35f);
        m.x=getX(); m.y=getY(); m.z=getZ();
        m.sea=(float)(Waters.surface(level(),m.x,m.z)-m.y);
        if(carcass()) m.dead=Math.min(1,m.dead+.012f);
        anim.step(m);
        rig.reset();
        anim.pose(rig,m);
        next=new Shape(body,rig.bake(null),m.x,m.y,m.z,flensed(),gone());
    }
    /** The new pose becomes the solid one, and whoever stands on it comes along. */
    void settle() {
        if(next==null || isRemoved()) return;
        var from=solid;
        drawn0=from==null?next.frame:from.frame;
        solid=next;
        next=null;
        drawn1=solid.frame;
        setBoundingBox(makeBoundingBox());
        if(from!=null) Footing.carry(this,from,solid);
    }
    @Override protected AABB makeBoundingBox() {
        if(solid==null) return super.makeBoundingBox();
        double x=getX()-solid.x,y=getY()-solid.y,z=getZ()-solid.z;
        return new AABB(solid.minX+x,solid.minY+y,solid.minZ+z,solid.maxX+x,solid.maxY+y,solid.maxZ+z);
    }

    // ------------------------------------------------------------ moving, for the creatures
    /** Swims on a heading. y is absolute; NaN keeps the usual depth. */
    protected void swim(double yaw,double speed,double y) { wantYaw=(float)yaw; wantSpeed=speed; wantY=y; }
    protected static double heading(double dx,double dz) { return Math.toDegrees(Math.atan2(-dx,dz)); }
    protected double headingTo(Vec3 p) { return heading(p.x-getX(),p.z-getZ()); }
    /** Rounds a point at a distance. side 1 keeps it on the left. */
    protected void circle(Vec3 about,double radius,double speed,int side,double y) {
        double d=Math.hypot(about.x-getX(),about.z-getZ()),to=headingTo(about);
        swim(to+side*Math.clamp(90-(d-radius)*2.2,20,150),speed,y);
    }
    protected double flat(Vec3 p) { return Math.hypot(p.x-getX(),p.z-getZ()); }
    protected double sea() { return Waters.surface(level(),getX(),getZ()); }
    protected Vec3 ahead() { double a=Math.toRadians(m.yaw); return new Vec3(-Math.sin(a),0,Math.cos(a)); }
    /** Wanders without hurry. */
    protected void roam(double speed) {
        if(tickCount%160==1) wantYaw+=(dice.nextFloat()-.5f)*70;
        wantSpeed=speed;
        wantY=Double.NaN;
    }
    /** Middle of the first piece of a part. */
    public Vec3 at(String part) {
        var own=part(part);
        if(solid!=null) for(int i=0;i<own.length;i++) if(own[i] && solid.reach(i)>0) { var p=solid.middle(i); return new Vec3(p[0],p[1],p[2]); }
        return position();
    }
    /** Middle of one of its pieces, whichever. */
    protected Vec3 any(String part) {
        var own=part(part);
        int n=0;
        Vec3 out=position();
        if(solid!=null) for(int i=0;i<own.length;i++) if(own[i] && solid.reach(i)>0 && dice.nextInt(++n)==0) { var p=solid.middle(i); out=new Vec3(p[0],p[1],p[2]); }
        return out;
    }
    /** Which pieces belong to parts that start like this. */
    protected boolean[] part(String prefix) {
        return parts.computeIfAbsent(prefix,p->{
            var out=new boolean[body.hunks.length];
            var any=p.split("\\|");
            for(int i=0;i<out.length;i++) for(var s:any) out[i]|=body.hunks[i].part.startsWith(s);
            return out;
        });
    }
    public List<ServerPlayer> riders() { return riders; }

    // ------------------------------------------------------------ hitting
    protected DamageSource wrath() { return damageSources().mobAttack(this); }
    protected float force(double damage) {
        double hard=switch(level().getDifficulty()) { case PEACEFUL,EASY -> .65; case NORMAL -> 1; case HARD -> 1.35; };
        return (float)(damage*GiantsConfig.get(GiantsConfig.damage)*hard);
    }
    /** First time this act touches that entity. */
    protected boolean once(Entity e) { return struck.add(e.getId()); }
    protected boolean fair(Entity e) { return !(e instanceof Giant) && e.isAlive() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())); }
    /** Hurts everybody those pieces touch, once per act. */
    protected int blow(String part,double reach,double damage,double push) {
        int n=0;
        var own=part(part);
        for(var e:level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(reach),this::fair)) {
            var c=e.getBoundingBox().getCenter();
            for(int i=0;i<own.length;i++) {
                if(!own[i] || solid.reach(i)==0 || solid.distance(i,c.x,c.y,c.z)>reach+e.getBbWidth()*.5) continue;
                if(!once(e)) break;
                var q=solid.middle(i);
                fling(e,c.subtract(q[0],q[1]-1,q[2]).normalize(),push);
                e.hurt(wrath(),force(damage));
                n++;
                break;
            }
        }
        return n;
    }
    /** Pieces of it against another giant. */
    protected int clash(String part,double reach,double damage) {
        int n=0;
        var own=part(part);
        for(var g:Giants.in(level())) {
            if(g==this || g.carcass() || g.solid==null || !g.getBoundingBox().inflate(reach).intersects(getBoundingBox()) || struck.contains(g.getId())) continue;
            for(int i=0;i<own.length;i++) {
                if(!own[i] || solid.reach(i)==0) continue;
                var c=solid.middle(i);
                int h=g.solid.nearest(c[0],c[1],c[2],null);
                if(h<0 || g.solid.distance(h,c[0],c[1],c[2])>reach+solid.reach(i)) continue;
                struck.add(g.getId());
                g.struck(h,new Vec3(c[0],c[1],c[2]),damageSources().mobAttack(this),(float)damage);
                n++;
                break;
            }
        }
        return n;
    }
    /** The one that steers, if somebody is standing on it. */
    protected ServerPlayer rider() { for(var p:riders) if(p.isAlive() && p.level()==level()) return p; return null; }
    /** Hurts everybody in a ball. */
    protected int burst(Vec3 at,double radius,double damage,double push) { return burst(at,radius,damage,push,wrath()); }
    protected int burst(Vec3 at,double radius,double damage,double push,DamageSource how) {
        int n=0;
        for(var e:level().getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(radius),this::fair)) {
            var d=e.getBoundingBox().getCenter().subtract(at);
            double k=1-d.length()/radius;
            if(k<=0 || !once(e)) continue;
            fling(e,d.lengthSqr()<.01?new Vec3(0,1,0):d.normalize(),push*(.4+.6*k));
            e.hurt(how,force(damage*(.4+.6*k)));
            n++;
        }
        return n;
    }
    public static void fling(Entity e,Vec3 dir,double push) {
        if(push==0) return;
        e.setDeltaMovement(e.getDeltaMovement().scale(.3).add(dir.x*push,Math.max(.25*Math.min(1,push),dir.y*push),dir.z*push));
        e.hurtMarked=true;
    }

    // ------------------------------------------------------------ things thrown
    private record Lob(Vec3 at,long when,double radius,double damage,double hull,int color) {}
    private final List<Lob> lobs=new ArrayList<>();
    /** Throws something heavy that lands where it was aimed, after a while. The sea shows where. */
    protected void lob(Vec3 from,Vec3 to,double arc,int ticks,double radius,double damage,double hull,int color) {
        var level=(ServerLevel)level();
        lobs.add(new Lob(to,level.getGameTime()+ticks,radius,damage,hull,color));
        Fx.send(level,Fx.Kind.SHOT,from,to.subtract(from),arc,color,ticks);
        if(to.y<Waters.surface(level,to.x,to.z)+7) Fx.send(level,Fx.Kind.RING,new Vec3(to.x,Waters.surface(level,to.x,to.z),to.z),Vec3.ZERO,radius,0xff6a4a,ticks);
    }
    private void land(ServerLevel level) {
        for(int i=lobs.size()-1;i>=0;i--) {
            var l=lobs.get(i);
            if(level.getGameTime()<l.when) continue;
            lobs.remove(i);
            double sea=Waters.surface(level,l.at.x,l.at.z);
            GiantSounds.play(level,l.at,GiantSounds.BOOM,4,.9f+dice.nextFloat()*.3f);
            Fx.send(level,Fx.Kind.BLAST,l.at,Vec3.ZERO,l.radius*.7,l.color,18);
            if(l.at.y<sea+3) Fx.send(level,Fx.Kind.SPLASH,new Vec3(l.at.x,sea,l.at.z),Vec3.ZERO,l.radius,0xffffff,30);
            Fx.send(level,Fx.Kind.SHAKE,l.at,.5);
            for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(l.at,l.at).inflate(l.radius),this::fair)) {
                var d=e.getBoundingBox().getCenter().subtract(l.at);
                double k=1-d.length()/l.radius;
                if(k<=0) continue;
                fling(e,d.lengthSqr()<.01?new Vec3(0,1,0):d.normalize(),.5+k);
                e.hurt(wrath(),force(l.damage*(.4+.6*k)));
            }
            if(l.hull>0) for(var s:Ships.near(level,new AABB(l.at,l.at).inflate(l.radius))) if(Ships.smash(level,s,l.at,Math.min(3,l.radius*.6),l.hull,this)>0) {
                Fx.send(level,Fx.Kind.DEBRIS,l.at,new Vec3(0,1,0),2,0x9a7650,28);
                Ships.push(s,l.at,Ships.centre(s).subtract(l.at).multiply(1,0,1).normalize().scale(1.2));
            }
        }
    }
    /** A blow on the sea: the wave it raises runs on the way the blow came, and takes along whatever floats there. */
    protected void wash(Vec3 at,double size) {
        if(!(level() instanceof ServerLevel level) || at.y>Waters.surface(level,at.x,at.z)+5) return;
        var way=at.subtract(position()).multiply(1,0,1);
        com.toin.piratesableseas.api.water.SeaWater.wave(level,at,way.lengthSqr()<16?ahead():way,size,Math.min(4.2,size*.36));
    }
    /** A cut that comes off a living body: a mask, a lamp, a whole galleon. */
    protected void lose(int cut) { entityData.set(GONE,gone()|1L<<cut); }
    /** Pulls everything that floats towards a point: people, boats, items and ships. */
    protected void drag(Vec3 to,double range,double pull,double spin,double sink) {
        var level=(ServerLevel)level();
        for(var e:level.getEntitiesOfClass(Entity.class,new AABB(to,to).inflate(range,range*.8,range),e->!(e instanceof Giant) && !e.isPassenger() && (e instanceof LivingEntity l?fair(l):!e.noPhysics))) {
            if(Ships.under(e)!=null) continue;
            var d=to.subtract(e.position());
            double r=Math.max(1.5,Math.hypot(d.x,d.z));
            if(r>range) continue;
            double k=(1-r/range)*(e.isInWater() || e.getY()<sea()+2?1:.25);
            e.setDeltaMovement(e.getDeltaMovement().scale(.93).add((d.x*pull-d.z*spin)/r*k,r<range*.3?-sink*k:0,(d.z*pull+d.x*spin)/r*k));
            e.hurtMarked=true;
        }
        if(tickCount%4==0) for(var s:Ships.near(level,new AABB(to,to).inflate(range,range*.5,range))) {
            var d=to.subtract(Ships.centre(s));
            double r=Math.max(4,Math.hypot(d.x,d.z));
            if(r<range && Ships.afloat(level,s)) Ships.push(s,Ships.centre(s),new Vec3((d.x*pull-d.z*spin)/r,0,(d.z*pull+d.x*spin)/r).scale((1-r/range)*14));
        }
    }

    // ------------------------------------------------------------ being hit
    @Override public boolean hurt(DamageSource by,float amount) {
        if(level().isClientSide || isRemoved()) return false;
        if(by.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if(carcass()) { discard(); return true; }
            return super.hurt(by,amount);
        }
        if(solid==null || by.is(DamageTypeTags.IS_DROWNING) || by.is(DamageTypeTags.IS_FALL) || by.is(DamageTypes.IN_WALL) || by.getEntity() instanceof Giant) return false;
        var hit=Strike.find(this,by);
        return hit!=null && struck(hit.hunk(),hit.at(),by,amount);
    }
    protected boolean struck(int hunk,Vec3 at,DamageSource by,float amount) {
        var piece=body.hunks[hunk];
        if(carcass()) {
            carve(piece,at,by.getEntity(),amount,by.getDirectEntity());
            return true;
        }
        float share=soft(piece,by,amount);
        var level=(ServerLevel)level();
        if(share<=0) {
            GiantSounds.play(level,at,GiantSounds.CLANG,1,.8f+dice.nextFloat()*.3f);
            Fx.send(level,Fx.Kind.SPARKS,at,at.subtract(solid.x,solid.y,solid.z).normalize(),.6,0xffe2a8,12);
            hurtAt(piece,at,by,0);
            return false;
        }
        float before=getHealth();
        invulnerableTime=0;
        boolean ok=super.hurt(by,amount*share);
        invulnerableTime=0;
        float took=before-getHealth();
        if(ok) {
            pain+=took;
            calm=0;
            Fx.send(level,Fx.Kind.BLOOD,at,at.subtract(getBoundingBox().getCenter()).normalize(),Math.clamp(.35+took*.05,.35,2.2),blood(),20);
            GiantSounds.play(level,at,piece.armor()?GiantSounds.CHIP:GiantSounds.SQUISH,1,.75f+dice.nextFloat()*.4f);
            if(share>1.2f && by.getEntity() instanceof ServerPlayer p) Fx.send(level,Fx.Kind.SPARKS,at,Vec3.ZERO,1,0xffd23c,14,p.getId());
        }
        if(!carcass()) hurtAt(piece,at,by,took);
        return ok;
    }
    @Override public InteractionResult interactAt(Player player,Vec3 at,InteractionHand hand) {
        if(solid==null || carcass()) return InteractionResult.PASS;
        var hit=Strike.look(this,player,7);
        return hit==null?InteractionResult.PASS:touched(player,hand,body.hunks[hit.hunk()],hit.at());
    }

    // ------------------------------------------------------------ dying and what is left
    @Override protected void dropAllDeathLoot(ServerLevel level,DamageSource by) {}
    @Override public void die(DamageSource by) {
        if(carcass() || isRemoved()) return;
        super.die(by);
        if(!dead) return;
        // It stays. Dead for the game, but still a body.
        dead=false;
        setHealth(1);
        setPose(Pose.STANDING);
        entityData.set(CARCASS,true);
        died=level().getGameTime();
        thrown=false;
        wantSpeed=0;
        wantRoll=deadRoll()*(dice.nextBoolean()?1:-1);
        act(DEATH);
        if(level() instanceof ServerLevel level) {
            Fx.send(level,Fx.Kind.BLOOD,getBoundingBox().getCenter(),Vec3.ZERO,6,blood(),60);
            Fx.send(level,Fx.Kind.SHAKE,position(),1.2);
            fell(level,by);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.toin.piratesableseas.api.giants.GiantEvent.Felled(this,level));
        }
        if(bar!=null) { bar.removeAllPlayers(); bar=null; }
    }
    /** Server: the moment of death. */
    protected void fell(ServerLevel level,DamageSource by) {}
    @Override protected void tickDeath() {}
    @Override public void handleEntityEvent(byte id) { if(id!=3) super.handleEntityEvent(id); }

    private void rot(ServerLevel level) {
        wantSpeed=0;
        speed*=.97;
        long age=level.getGameTime()-died,stay=GiantsConfig.get(GiantsConfig.carcassMinutes)*1200L;
        boolean sinking=age>stay || flensed()!=0 && (gone()|~mask())==-1L;
        climb=sinking?.05:.08;
        wantY=sinking?-40:sea()-deadDepth();
        if(sinking && (getY()<level.getSeaLevel()-34 || ++adrift>1400)) discard();
        if(age%23==0 && age<2400) {
            var p=new Vec3(getRandomX(.5),sea()-.5,getRandomZ(.5));
            Fx.send(level,Fx.Kind.BLOOD,p,Vec3.ZERO,1.6,blood(),40);
        }
    }
    private long mask() { return body.cuts>=64?-1L:(1L<<body.cuts)-1; }
    /** A blow on the carcass: meat comes off first, then the bones under it. */
    private void carve(Body.Hunk piece,Vec3 at,Entity by,float amount,Entity how) {
        if(piece.cut<0 || !(level() instanceof ServerLevel level)) return;
        int cut=piece.cut;
        long bit=1L<<cut;
        boolean raw=(flensed()&bit)==0;
        var tool=by instanceof LivingEntity l && how==by?l.getMainHandItem():ItemStack.EMPTY;
        int bite=tool.is(GiantItems.KNIVES)?4:tool.is(ItemTags.AXES) || tool.is(ItemTags.SWORDS)?2:1;
        if(amount>25) bite+=2;
        var left=raw?meat:bones;
        for(int i=0;i<bite && left[cut]>0;i++) {
            left[cut]--;
            loot(level,raw?"meat":"bone",at,by);
        }
        GiantSounds.play(level,at,raw?GiantSounds.SQUISH:GiantSounds.CHIP,1,.8f+dice.nextFloat()*.3f);
        Fx.send(level,raw?Fx.Kind.BLOOD:Fx.Kind.DEBRIS,at,at.subtract(getBoundingBox().getCenter()).normalize(),.7,raw?blood():0xe8dcc0,18);
        if(left[cut]>0) return;
        if(raw) {
            entityData.set(FLENSED,flensed()|bit);
            if(!prized && cut==prizeCut()) { prized=true; loot(level,"prize",at,by); }
            GiantSounds.play(level,at,GiantSounds.TEAR,1.6f,.9f);
            // Some cuts have no skeleton to leave behind.
            boolean skeleton=false;
            for(var h:body.hunks) skeleton|=h.cut==cut && h.bone();
            if(!skeleton) {
                entityData.set(GONE,gone()|bit);
                // What it had for bones comes with the last of the meat.
                for(;bones[cut]>0;bones[cut]--) loot(level,"bone",at,by);
            }
        } else entityData.set(GONE,gone()|bit);
    }
    protected void loot(ServerLevel level,String what,Vec3 at,Entity by) {
        if(what.equals("secret")) Feats.near(level,at,80,"segredo_"+kind.name());
        var key=ResourceKey.create(Registries.LOOT_TABLE,ResourceLocation.fromNamespaceAndPath("sableseas","giants/"+kind.name()+"_"+what));
        var table=level.getServer().reloadableRegistries().getLootTable(key);
        var params=new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY,this).withParameter(LootContextParams.ORIGIN,at)
                .create(LootContextParamSets.CHEST);
        var to=by==null?at.add(0,2,0):by.getEyePosition();
        for(var stack:table.getRandomItems(params)) {
            var item=new ItemEntity(level,at.x,at.y+.2,at.z,stack);
            var d=to.subtract(at).scale(.11);
            item.setDeltaMovement(d.x,Math.max(.12,d.y+.12),d.z);
            item.setPickUpDelay(6);
            level.addFreshEntity(item);
        }
    }

    // ------------------------------------------------------------ the boss bar
    private long beat=-1;
    /** Called from the level, which goes on ticking when this body's patch of sea has gone to sleep around it: a fight left behind
     *  takes its bar along, and after a minute the monster gives up, so the sea can send something else. */
    void check(ServerLevel level) {
        long still=beat<0?0:level.getGameTime()-beat;
        if(still>40 && bar!=null) { bar.removeAllPlayers(); bar=null; }
        if(still>1200 && !carcass() && !hasCustomName()) discard();
    }
    protected String title() { return "entity.sableseas."+kind.name(); }
    /** Whether the fight is on, which is when the bar shows. */
    protected boolean fighting() { return kind.monster() && getTarget()!=null; }
    protected void bar(ServerLevel level) {
        beat=level.getGameTime();
        if(carcass() || !kind.monster()) return;
        if(!fighting()) { if(bar!=null && ++seen>100) { bar.removeAllPlayers(); bar=null; } return; }
        seen=0;
        if(bar==null) bar=new ServerBossEvent(Component.translatable(title()),colour(),BossEvent.BossBarOverlay.NOTCHED_10);
        bar.setProgress(getHealth()/getMaxHealth());
        if(tickCount%20==0) for(var p:level.players()) if(p.distanceToSqr(this)<150*150) bar.addPlayer(p); else bar.removePlayer(p);
    }
    @Override public void remove(RemovalReason why) {
        if(bar!=null) { bar.removeAllPlayers(); bar=null; }
        super.remove(why);
    }

    // ------------------------------------------------------------ prey
    /** Looks for someone to be interested in. */
    protected ServerPlayer prey(double range) {
        if(getTarget() instanceof ServerPlayer p && fair(p) && p.level()==level() && flat(p.position())<range*1.5 && !hidden(p)) {
            if(kind.monster() && tickCount%100==0) alarm();
            return p;
        }
        if(tickCount%20!=0) return null;
        ServerPlayer best=null;
        double d=range*range;
        for(var p:((ServerLevel)level()).players()) {
            if(!fair(p) || hidden(p)) continue;
            double q=(p.getX()-getX())*(p.getX()-getX())+(p.getZ()-getZ())*(p.getZ()-getZ());
            if(q<d) { d=q; best=p; }
        }
        setTarget(best);
        return best;
    }
    /** Whoever sails nearby sees it too: armed crews open fire on it, the others run. */
    private void alarm() {
        if(!GiantsConfig.get(GiantsConfig.crews) || solid==null || solid.maxY<sea()+1) return;
        for(var ship:com.toin.piratesableseas.api.crew.SeaCrewApi.active((ServerLevel)level()))
            if(ship.active() && flat(ship.position())<95 && !(ship.target().orElse(null) instanceof Giant g && g!=this && g.flat(ship.position())<flat(ship.position()))) ship.target(this);
    }
    private int raised=-1;
    /** Where a gunner would aim: the head, or whatever of the body shows over the water. */
    public Vec3 crest() {
        var h=at("head|mantle|hood|bell|shell");
        double sea=sea();
        if(solid==null) return h;
        // A sunken head behind raised arms: the biggest piece in the air, and the same one for as long as it stays up.
        if(h.y>sea+.5) raised=-1;
        else if(raised<0 || raised>=body.hunks.length || solid.reach(raised)==0 || solid.middle(raised)[1]<sea+.8) {
            raised=-1;
            double most=0;
            for(int i=0;i<body.hunks.length;i++) if(solid.reach(i)>most && solid.middle(i)[1]>sea+1.6) { most=solid.reach(i); raised=i; }
        }
        if(raised>=0) { var c=solid.middle(raised); return new Vec3(c[0],c[1],c[2]); }
        return new Vec3(h.x,Math.max(sea+1.5,Math.min(h.y,solid.maxY-1.5)),h.z);
    }
    /** Too far inland or up in the sky. */
    protected boolean hidden(ServerPlayer p) { return p.getY()>level().getSeaLevel()+60 || p.getY()<level().getSeaLevel()-50 || Waters.depth(level(),p.getX(),p.getZ())<4 && Ships.under(p)==null; }
    /** Water between it and the hull its prey stands on, or the prey itself out in the open. */
    protected double water(ServerPlayer foe,ServerSubLevel ship) { return ship==null?flat(foe.position()):Ships.gap(ship,position()); }
    protected static ServerSubLevel ship(ServerPlayer p) { return p==null?null:Ships.under(p); }

    // ------------------------------------------------------------ what a giant doesn't do
    @Override public void checkDespawn() {
        if(!(level() instanceof ServerLevel level)) return;
        if(level.getDifficulty()==Difficulty.PEACEFUL && kind.monster() && !carcass()) { discard(); return; }
        if(carcass() || hasCustomName() || tickCount%100!=0) return;
        // Somebody who only watches counts too.
        var all=level.players();
        if(!all.isEmpty() && all.stream().allMatch(p->flat(p.position())>280)) discard();
    }
    @Override protected void registerGoals() {}
    @Override public void travel(Vec3 v) {}
    @Override protected void pushEntities() {}
    @Override public void push(Entity e) {}
    @Override public boolean isPushable() { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean canBeCollidedWith() { return false; }
    /** The pick, the arrows and the blasts look for the body themselves, see {@link Strike}. */
    @Override public boolean isPickable() { return false; }
    @Override public void knockback(double a,double b,double c) {}
    @Override public boolean isInWall() { return false; }
    @Override protected boolean updateInWaterStateAndDoFluidPushing() { return false; }
    @Override protected int decreaseAirSupply(int air) { return air; }
    @Override public boolean causeFallDamage(float a,float b,DamageSource c) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) { return !carcass() && super.canBeAffected(effect); }
    @Override public boolean canBeSeenAsEnemy() { return !carcass() && super.canBeSeenAsEnemy(); }
    @Override protected boolean canRide(Entity e) { return false; }
    @Override public boolean isIgnoringBlockTriggers() { return true; }
    @Override public boolean canChangeDimensions(Level a,Level b) { return false; }
    @Override public SoundSource getSoundSource() { return kind.monster()?SoundSource.HOSTILE:SoundSource.NEUTRAL; }
    @Override protected SoundEvent getHurtSound(DamageSource by) { return null; }
    @Override protected SoundEvent getDeathSound() { return null; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return true; }

    /** What the fight has already worn down, for the save: the same numbers go out and come back in the same order. */
    protected float[] wear() { return new float[0]; }
    protected void wear(float[] kept) {}
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase",phase());
        tag.putInt("Marks",entityData.get(FLAGS));
        tag.putFloat("Heading",m.yaw);
        tag.putLong("Gone",gone());
        var kept=new net.minecraft.nbt.ListTag();
        for(float w:wear()) kept.add(net.minecraft.nbt.FloatTag.valueOf(w));
        tag.put("Wear",kept);
        if(!carcass()) return;
        tag.putBoolean("Carcass",true);
        tag.putLong("Died",died);
        tag.putLong("Flensed",flensed());
        tag.putBoolean("Prized",prized);
        tag.putFloat("Lie",wantRoll);
        var a=new int[body.cuts];
        for(int i=0;i<a.length;i++) a[i]=meat[i]|bones[i]<<16;
        tag.putIntArray("Cuts",a);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        phase(tag.getInt("Phase"));
        entityData.set(FLAGS,tag.getInt("Marks"));
        m.yaw=wantYaw=tag.getFloat("Heading");
        entityData.set(GONE,tag.getLong("Gone"));
        var kept=tag.getList("Wear",net.minecraft.nbt.Tag.TAG_FLOAT);
        var wear=new float[kept.size()];
        for(int i=0;i<wear.length;i++) wear[i]=kept.getFloat(i);
        if(wear.length==wear().length) wear(wear);
        if(!tag.getBoolean("Carcass")) return;
        entityData.set(CARCASS,true);
        died=tag.getLong("Died");
        entityData.set(FLENSED,tag.getLong("Flensed"));
        prized=tag.getBoolean("Prized");
        wantRoll=m.roll=tag.getFloat("Lie");
        m.dead=1;
        var a=tag.getIntArray("Cuts");
        for(int i=0;i<Math.min(a.length,body.cuts);i++) { meat[i]=(short)(a[i]&0xffff); bones[i]=(short)(a[i]>>16); }
        act(DEATH);
    }
    @Override public void onAddedToLevel() { super.onAddedToLevel(); Giants.enter(this); }
    @Override public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        // A chunk that goes to sleep never calls remove.
        if(bar!=null) { bar.removeAllPlayers(); bar=null; }
        Giants.leave(this);
    }
    /** Blocks under the sea where it starts. */
    protected double born() { return cruise+4; }
    /** Turns it before it first appears. */
    public void face(float yaw) { m.yaw=wantYaw=yaw; setYRot(yaw); entityData.set(HEADING,new Vector3f(yaw,0,0)); }
}
