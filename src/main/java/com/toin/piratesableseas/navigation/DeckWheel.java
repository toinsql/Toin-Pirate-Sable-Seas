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

/** Deck mounted steering wheel with a four-to-one steering quadrant at the rudder. */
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
        private int turn,age;
        private boolean docked;
        private long last;
        Drive(BlockPos pos,BlockState state) { super(Rig.DRIVE.get(),pos,state); }

        @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
            // Keep the kinetic angle limiter, omit the scroll board and mouse-drag interaction.
            super.addBehaviours(new java.util.ArrayList<>());
            angleInput.value=180;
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
            turn=age=0;
            docked=false;
            RigEntity.tell(p,"A / D • girar    Shift • soltar    Leme ±45°");
        }
        private boolean valid(ServerPlayer p) {
            return p!=null && p.level()==level && p.isAlive() && !p.isSpectator() && !p.isPassenger()
                    && p.mayBuild() && level.mayInteract(p,worldPosition);
        }
        void input(ServerPlayer p,int value) {
            if (pilot==null || pilot.get()!=p) return;
            if(value < -1 || value > 1) { release(p); return; }
            last=level.getGameTime();
            turn=value;
        }
        private void release(ServerPlayer p) {
            pilot=null;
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
            super.tick();
            if(pilot==null || !(level instanceof net.minecraft.server.level.ServerLevel server)) return;
            var p=pilot.get();
            long elapsed=level.getGameTime()-last;
            if(!valid(p) || STATIONS.get(p)!=this || elapsed>30 || p.isShiftKeyDown()) {release(p);return;}
            var face=getBlockState().getValue(FACING);
            var station=Vec3.atBottomCenterOf(worldPosition).relative(face,1.12);
            var projected=localToWorld(level,station);
            var target=projected==null?station:new Vec3(projected.x,projected.y,projected.z);
            var delta=target.subtract(p.position());
            if(delta.lengthSqr()>(docked?2.25:36) || !docked && ++age>40) {release(p);return;}
            boolean approach=!docked;
            if(approach && delta.length()>.2) delta=delta.normalize().scale(.19);
            else docked=true;
            if(!server.noCollision(p,p.getBoundingBox().move(delta))) {release(p);return;}
            p.setPos(p.position().add(delta));
            var local=worldToLocal(level,p.position(),worldPosition);
            var position=local==null?p.position():new Vec3(local.x,local.y,local.z);
            float yaw=WheelControl.heading(p,worldPosition,face);
            if(approach) p.setYRot(yaw);
            if(!p.isFakePlayer()) PacketDistributor.sendToPlayer(p,new WheelControl(worldPosition,approach?3:0,position));
            if(approach) return;
            float next=SailingMath.wheel(targetAngleToUpdate,elapsed>6?0:turn*shaftSign(face));
            if(next!=targetAngleToUpdate) {
                targetAngleToUpdate=next;
                sendData();
                if(next==0) level.playSound(null,worldPosition,net.minecraft.sounds.SoundEvents.WOODEN_BUTTON_CLICK_ON,
                        net.minecraft.sounds.SoundSource.BLOCKS,.5f,.8f);
            }
        }
    }
}
