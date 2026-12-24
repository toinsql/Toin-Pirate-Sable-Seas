package com.toin.piratesableseas.crew;

import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One cell of a crewed machine. The core cell knows the others and carries the animation. If the crew
 * vanishes for any reason, a save, a crash or another mod, the core notices and restores the real blocks.
 */
public final class FixtureEntity extends BlockEntity {
    public enum Kind { HELM, CANNON }
    static boolean swapping;
    private static final int QUIET=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;

    BlockState held=Blocks.AIR.defaultBlockState();
    CompoundTag heldData;
    private BlockPos toCore=BlockPos.ZERO;
    // Core only, offsets from the core.
    List<BlockPos> cells=List.of();
    Kind kind=Kind.CANNON;
    Direction facing=Direction.NORTH;
    /** Cannon: yaw and pitch in degrees off the bore. Helm: x is the rudder shaft in degrees. */
    float yaw,pitch,wantedYaw,wantedPitch;
    int phase,phaseTicks,phaseLength;
    /** Client only. */
    float yawO,pitchO,recoil,recoilO;
    private long manned=Long.MIN_VALUE;
    /** Charge already written into the captured barrel. */
    int stowed=-1;

    public FixtureEntity(BlockPos pos,BlockState state) { super(Fixture.TYPE.get(),pos,state); }

    boolean isCore() { return !cells.isEmpty(); }
    FixtureEntity core() {
        return isCore()?this:level.getBlockEntity(worldPosition.subtract(toCore)) instanceof FixtureEntity f && f.isCore()?f:null;
    }
    public Kind kind() { return kind; }
    // Read by the renderer.
    public List<BlockPos> cells() { return cells; }
    public Direction facing() { return facing; }
    public BlockState heldAt(BlockPos offset) { var f=cell(offset); return f==null || f.held.isAir()?null:f.held; }
    public float yaw(float partial) { return yawO+(yaw-yawO)*partial; }
    public float pitch(float partial) { return pitchO+(pitch-pitchO)*partial; }
    public float recoil(float partial) { return recoilO+(recoil-recoilO)*partial; }
    /** Depth of the rammer in the bore, or a negative number while there is none. */
    public float rammer(float partial) { return CannonDrill.rammer(phase,phaseTicks+partial,phaseLength); }

    /** Replaces the machine by its stand-ins. Positions are plot positions of the same ship. */
    static FixtureEntity capture(ServerLevel level,Kind kind,BlockPos core,Collection<BlockPos> parts,Direction facing) {
        var lookup=level.registryAccess();
        record Cell(BlockPos pos,BlockState state,CompoundTag data) {}
        var list=new ArrayList<Cell>();
        for(var pos:parts) {
            var entity=level.getBlockEntity(pos);
            CompoundTag data=null;
            if(entity!=null) {
                data=entity.saveWithFullMetadata(lookup);
                // A restored shaft joins whatever network it finds. Remembering the old one would jam it.
                for(var stale:new String[]{"Network","Source","Speed"}) data.remove(stale);
            }
            list.add(new Cell(pos.immutable(),level.getBlockState(pos),data));
        }
        swapping=true;
        try {
            for(var cell:list) level.removeBlockEntity(cell.pos);
            for(var cell:list) {
                level.setBlock(cell.pos,Fixture.weighing(PhysicsBlockPropertyHelper.getMass(level,cell.pos,cell.state)),QUIET);
                if(level.getBlockEntity(cell.pos) instanceof FixtureEntity f) {
                    f.held=cell.state;
                    f.heldData=cell.data;
                    f.toCore=cell.pos.subtract(core);
                    f.setChanged();
                }
            }
        } finally { swapping=false; }
        if(!(level.getBlockEntity(core) instanceof FixtureEntity heart)) return null;
        heart.cells=list.stream().map(c->c.pos.subtract(core)).toList();
        heart.kind=kind;
        heart.facing=facing;
        heart.man();
        for(var cell:list) level.sendBlockUpdated(cell.pos,cell.state,level.getBlockState(cell.pos),Block.UPDATE_CLIENTS);
        return heart;
    }

    /** Puts the real blocks back, except the one that was just lost. */
    void restore(BlockPos lost) {
        if(!(level instanceof ServerLevel server) || !isCore()) return;
        var list=new ArrayList<FixtureEntity>();
        for(var offset:cells) {
            var pos=worldPosition.offset(offset);
            if(!pos.equals(lost) && server.getBlockEntity(pos) instanceof FixtureEntity f) list.add(f);
        }
        cells=List.of();
        swapping=true;
        try {
            for(var f:list) server.removeBlockEntity(f.worldPosition);
            for(var f:list) server.setBlock(f.worldPosition,f.held,QUIET);
            for(var f:list) {
                var entity=server.getBlockEntity(f.worldPosition);
                if(entity==null || f.heldData==null) continue;
                entity.loadWithComponents(f.heldData,server.registryAccess());
                entity.setChanged();
            }
        } finally { swapping=false; }
        for(var f:list) {
            server.blockUpdated(f.worldPosition,f.held.getBlock());
            server.sendBlockUpdated(f.worldPosition,getBlockState(),f.held,Block.UPDATE_CLIENTS);
        }
    }
    FixtureEntity cell(BlockPos offset) {
        return level.getBlockEntity(worldPosition.offset(offset)) instanceof FixtureEntity f?f:null;
    }

    void man() { if(level!=null) manned=level.getGameTime(); }

    void tick() {
        if(!isCore()) {
            if(!level.isClientSide && level.getGameTime()%40==0 && core()==null) orphan();
            return;
        }
        if(level.isClientSide) {
            animate();
            return;
        }
        long now=level.getGameTime();
        if(manned==Long.MIN_VALUE || manned>now) manned=now;
        if(now-manned>CrewConfig.releaseDelay()) restore(null);
    }
    private void orphan() {
        swapping=true;
        try {
            var state=held;
            var data=heldData;
            level.removeBlockEntity(worldPosition);
            level.setBlock(worldPosition,state,Block.UPDATE_ALL);
            if(data!=null && level.getBlockEntity(worldPosition) instanceof BlockEntity real) real.loadWithComponents(data,level.registryAccess());
        } finally { swapping=false; }
    }
    private void animate() {
        yawO=yaw; pitchO=pitch; recoilO=recoil;
        float step=kind==Kind.HELM?1.6f:1.1f;
        yaw+=Math.clamp(wantedYaw-yaw,-step,step);
        pitch+=Math.clamp(wantedPitch-pitch,-step,step);
        phaseTicks++;
        recoil=CannonDrill.recoil(phase,phaseTicks,phaseLength,recoil);
    }

    /** Sent only when something the client draws has changed. */
    void show(float yaw,float pitch,int phase,int ticks,int length) {
        boolean moved=Math.abs(yaw-wantedYaw)>.24f || Math.abs(pitch-wantedPitch)>.24f;
        boolean stage=phase!=this.phase || length!=phaseLength;
        if(!moved && !stage) return;
        wantedYaw=this.yaw=yaw; wantedPitch=this.pitch=pitch;
        this.phase=phase; phaseTicks=ticks; phaseLength=length;
        if(level instanceof ServerLevel server) FixtureMotion.send(server,this);
    }
    void receive(float yaw,float pitch,int phase,int ticks,int length) {
        wantedYaw=yaw; wantedPitch=pitch;
        if(phase!=this.phase || length!=phaseLength) { this.phase=phase; phaseTicks=ticks; phaseLength=length; }
    }

    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
        super.saveAdditional(tag,lookup);
        tag.put("Held",NbtUtils.writeBlockState(held));
        if(heldData!=null) tag.put("HeldData",heldData);
        tag.putLong("Core",toCore.asLong());
        if(!isCore()) return;
        tag.putLongArray("Cells",cells.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putInt("Kind",kind.ordinal());
        tag.putInt("Facing",facing.get3DDataValue());
        tag.putFloat("Yaw",wantedYaw);
        tag.putFloat("Pitch",wantedPitch);
        tag.putInt("Phase",phase);
        tag.putInt("PhaseTicks",phaseTicks);
        tag.putInt("PhaseLength",phaseLength);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
        super.loadAdditional(tag,lookup);
        held=NbtUtils.readBlockState(lookup.lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK),tag.getCompound("Held"));
        heldData=tag.contains("HeldData")?tag.getCompound("HeldData"):null;
        toCore=BlockPos.of(tag.getLong("Core"));
        cells=Arrays.stream(tag.getLongArray("Cells")).mapToObj(BlockPos::of).toList();
        if(!isCore()) return;
        kind=Kind.values()[Math.floorMod(tag.getInt("Kind"),Kind.values().length)];
        facing=Direction.from3DDataValue(tag.getInt("Facing"));
        wantedYaw=yaw=yawO=tag.getFloat("Yaw");
        wantedPitch=pitch=pitchO=tag.getFloat("Pitch");
        phase=tag.getInt("Phase");
        phaseTicks=tag.getInt("PhaseTicks");
        phaseLength=tag.getInt("PhaseLength");
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        var tag=saveWithoutMetadata(lookup);
        // The client only draws. What the breech holds stays on the server.
        tag.remove("HeldData");
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
