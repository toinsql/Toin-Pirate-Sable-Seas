package com.toin.piratesableseas.navigation;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.simulated_team.simulated.content.blocks.steering_wheel.*;
import java.util.List;
import java.lang.ref.WeakReference;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

/** A 540 degree wheel drives a 45 degree physical shaft. All downstream ratios belong to Create. */
public final class DeckWheel extends SteeringWheelBlock {
    DeckWheel(Properties properties) { super(properties); }
    static int shaftSign(Direction facing) {
        return facing==Direction.NORTH || facing==Direction.WEST ? -1 : 1;
    }
    @Override public BlockEntityType<Drive> getBlockEntityType() { return Rig.DRIVE.get(); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return super.getStateForPlacement(ctx).setValue(ON_FLOOR,true);
    }
    @Override public InteractionResult quietUse(Player p,InteractionHand hand,BlockPos pos,BlockState state) {
        return null;
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,
            Player player,InteractionHand hand,BlockHitResult hit) {
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof Drive drive) drive.board(p);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static final class Drive extends SteeringWheelBlockEntity {
        private static final java.util.Map<ServerPlayer,Drive> STATIONS=new java.util.WeakHashMap<>();
        private WeakReference<ServerPlayer> pilot;
        int operator=-1;
        private float output,previous,step;
        final CourseKeeper.Feel feel=new CourseKeeper.Feel();
        /** Degrees that the shaft under the wheel turns in this tick. */
        float step() { return getSpeed()==0?0:step; }

        @Override public float getAngle() { return output; }
        @Override public float getInteractionAngle(float partial) {
            return net.minecraft.util.Mth.lerp(partial,previous,output)*SailingMath.RATIO;
        }
        @Override public float getGeneratedSpeed() {
            if(step==0) return 0;
            return shaftSign(getBlockState().getValue(FACING))*step/convertToAngular(1);
        }
        @Override public void updateTargetAngle(float requested) {
            // One bounded RPM source, including the last fractional tick. A plain winch
            // must stop at exactly the same angle as a sequence-aware bearing.
            targetAngle=targetAngleToUpdate=Math.clamp(requested,-45f,45f);
            float next=Math.clamp(targetAngle-output,-SailingMath.OUTPUT_STEP,SailingMath.OUTPUT_STEP);
            if(next==step) return;
            step=next;
            updateGeneratedRotation();
            notifyUpdate();
        }
        @Override protected void write(net.minecraft.nbt.CompoundTag tag,HolderLookup.Provider lookup,boolean clientPacket) {
            super.write(tag,lookup,clientPacket);
            tag.putFloat("Angle",output);
            tag.putFloat("DeckStep",step);
            if(clientPacket) tag.putInt("DeckOperator",operator);
        }
        @Override protected void read(net.minecraft.nbt.CompoundTag tag,HolderLookup.Provider lookup,boolean clientPacket) {
            super.read(tag,lookup,clientPacket);
            float synced=Math.clamp(tag.getFloat("Angle"),-45f,45f);
            if(!clientPacket || Math.abs(synced-output)>3) previous=synced;
            output=synced;
            step=Math.clamp(tag.getFloat("DeckStep"),-SailingMath.OUTPUT_STEP,SailingMath.OUTPUT_STEP);
            if(clientPacket) operator=tag.contains("DeckOperator")?tag.getInt("DeckOperator"):-1;
        }
        private int turn,age,stuck;
        private long nextOrder;
        private boolean docked;
        private final int[] detour=new int[1];
        private long last;
        Drive(BlockPos pos,BlockState state) { super(Rig.DRIVE.get(),pos,state); }

        @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
            // Keep the kinetic angle limiter, omit the scroll board and mouse-drag interaction.
            super.addBehaviours(new java.util.ArrayList<>());
            angleInput.value=45;
        }

        boolean manned() { return pilot!=null || operator>=0; }
        /** Turns the unmanned wheel toward a rudder angle, positive to starboard, no faster than two hands would. */
        void steer(double right) {
            if(pilot!=null) return;
            float goal=(float)Math.clamp(right,-45,45)*shaftSign(getBlockState().getValue(FACING));
            float step=Math.clamp(goal-targetAngleToUpdate,-SailingMath.OUTPUT_STEP,SailingMath.OUTPUT_STEP);
            // Small corrections wait, so that the wheel does not hunt.
            if(goal!=0 && Math.abs(goal-targetAngleToUpdate)<2) return;
            targetAngleToUpdate+=step;
        }
        private void board(ServerPlayer p) {
            if(!valid(p)) return;
            var existing=STATIONS.get(p);
            if(existing!=null && existing!=this) existing.release(p);
            if(pilot!=null) {
                if(pilot.get()==p) release(p);
                else RigEntity.tell(p,"Timão ocupado");
                return;
            }
            STATIONS.put(p,this);
            pilot=new WeakReference<>(p);
            last=level.getGameTime();
            turn=age=stuck=0;
            docked=false;
        }
        private boolean valid(ServerPlayer p) {
            return p!=null && p.level()==level && p.isAlive() && !p.isSpectator() && !p.isPassenger()
                    && p.mayBuild() && level.mayInteract(p,worldPosition);
        }
        void input(ServerPlayer p,int value) {
            if (pilot==null || pilot.get()!=p) return;
            int order=value+1>>3;
            value-=order*8;
            if(value < -1 || value > 1 || order<0 || order>2) { release(p); return; }
            last=level.getGameTime();
            turn=value;
            if(order==0 || !docked || last<nextOrder) return;
            // The captain calls for it from the wheel and every sail of the ship answers.
            nextOrder=last+10;
            int sails=Navigation.order(level,worldPosition,order==WheelControl.ASTERN);
            if(sails==0) RigEntity.tell(p,"Nenhuma vela para dar a ordem");
            else {
                RigSounds.play(this,net.minecraft.sounds.SoundEvents.BELL_BLOCK,.5f,order==WheelControl.ASTERN?.8f:1.2f);
                RigEntity.tell(p,order==WheelControl.ASTERN?"Pano por davante • o navio freia e dá ré":"Pano cheio • avante");
            }
        }
        private void release(ServerPlayer p) {
            if(held && !isRemoved()) RigSounds.play(this,net.minecraft.sounds.SoundEvents.WOODEN_BUTTON_CLICK_OFF,.4f,.78f);
            pilot=null;
            operator=-1;
            if(held && !isRemoved()) stopHolding();
            turn=0;
            if(p!=null) {
                STATIONS.remove(p,this);
                if(!p.isFakePlayer()) PacketDistributor.sendToPlayer(p,new WheelControl(worldPosition,2));
            }
        }
        @Override public void invalidate() {
            if(pilot!=null && level instanceof net.minecraft.server.level.ServerLevel server)
                release(pilot.get());
            super.invalidate();
        }
        @Override public void tick() {
            previous=output;
            if(step!=0 && getSpeed()!=0) output=Math.clamp(output+step,-45f,45f);
            if(!level.isClientSide && previous!=output) {
                int cue=SailingMath.wheelCue(previous,output);
                if(cue!=0 && manned()) RigSounds.play(this,
                        cue==2?net.minecraft.sounds.SoundEvents.BELL_BLOCK:net.minecraft.sounds.SoundEvents.TRIPWIRE_CLICK_ON,
                        cue==2?.35f:.72f,cue==2?1.65f:.72f);
            }
            if(!level.isClientSide && pilot!=null) {
                var p=pilot.get();
                if(valid(p) && docked && !p.isShiftKeyDown()) {
                    int input=level.getGameTime()-last>6?0:turn;
                    float next=SailingMath.wheel(targetAngleToUpdate,input*shaftSign(getBlockState().getValue(FACING)));
                    targetAngleToUpdate=next;
                }
            }
            super.tick();
            if(level.isClientSide && operator>=0 && level.getEntity(operator) instanceof Player player)
                WheelControl.track(player,this);
            if(pilot==null || !(level instanceof net.minecraft.server.level.ServerLevel server)) return;
            var p=pilot.get();
            long elapsed=level.getGameTime()-last;
            if(!valid(p) || STATIONS.get(p)!=this || elapsed>60 || p.isShiftKeyDown()) {release(p);return;}
            var face=getBlockState().getValue(FACING);
            var station=Vec3.atBottomCenterOf(worldPosition).relative(face,1.12);
            var projected=localToWorld(level,station);
            var target=projected==null?station:new Vec3(projected.x,projected.y,projected.z);
            var delta=target.subtract(p.position());
            if(delta.lengthSqr()>(docked?2.25:36) || !docked && ++age>40) {release(p);return;}
            boolean approach=!docked;
            if(approach && delta.length()>.2) delta=WinchControl.around(p,worldPosition,detour,delta.normalize().scale(.19));
            else docked=true;
            if(!WinchControl.free(p,worldPosition,delta) && !(docked && delta.lengthSqr()<.25)) {
                if(++stuck>12) {release(p);return;}
                delta=Vec3.ZERO;
            } else stuck=0;
            p.setPos(p.position().add(delta));
            var local=approach ? worldToLocal(level,p.position(),worldPosition) : null;
            var position=!approach ? station : local==null?p.position():new Vec3(local.x,local.y,local.z);
            float yaw=WheelControl.heading(p,worldPosition,face);
            if(approach) p.setYRot(yaw);
            if(!p.isFakePlayer() && (approach || !held || level.getGameTime()%10==0))
                PacketDistributor.sendToPlayer(p,new WheelControl(worldPosition,approach?3:0,position));
            if(approach) return;
            if(!held) {
                operator=p.getId();
                startHolding();
                RigSounds.play(this,net.minecraft.sounds.SoundEvents.WOODEN_BUTTON_CLICK_ON,.43f,.74f);
            }
        }
    }
}
