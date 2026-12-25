package com.toin.piratesableseas.navigation;

import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

public final class SheetTool extends Item {
    SheetTool() { super(new Properties().stacksTo(1)); }

    static void scroll(Player p, SheetInput input) {
        if (!p.mayBuild() || p.isSpectator() || !p.getMainHandItem().is(Rig.TOOL.get())) return;
        var w = selected(p.level(),p.getMainHandItem());
        var ship = Sable.HELPER.getTrackingOrVehicleSubLevel(p);
        if (w == null || w.kind!=Rig.SAIL_WINCH || ship == null || ship != Sable.HELPER.getContaining(p.level(),w.getBlockPos())
                || w.damage >= 4 || !p.level().mayInteract(p,w.getBlockPos())) return;
        var end = endpoint(w);
        if (end == null || !end.hasSail || end.damage >= 4 || !p.level().mayInteract(p,end.getBlockPos())
                || end.lastOperatorTick == p.level().getGameTime()) return;
        end.lastOperatorTick = p.level().getGameTime();
        int step = input.increase() ? 1 : -1;
        end.target = Math.clamp(end.target + 5*step,0,60);
        end.sync();
        RigEntity.tell(p,"Vela " + Math.round(end.target*100f/60) + "% • " + end.trimTarget + "°");
    }

    private static RigEntity selected(Level level, ItemStack tool) {
        var t = tool.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if (!level.dimension().location().toString().equals(t.getString("World"))) return null;
        BlockPos pos = BlockPos.of(t.getLong("Winch"));
        if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof RigEntity winch
                && (winch.kind == Rig.SAIL_WINCH || winch.kind == Rig.CLEAT)
                && (!t.hasUUID("DrumId") || t.getUUID("DrumId").equals(winch.drumId))) return winch;
        return t.hasUUID("DrumId") ? Navigation.drum(level,t.getUUID("DrumId")) : null;
    }

    static void select(RigEntity rig, Player p, ItemStack stack) {
        Level level = p.level();
        if (rig.kind == Rig.SAIL_WINCH || rig.kind == Rig.CLEAT) {
            CompoundTag t = new CompoundTag();
            if(rig.drumId==null) {rig.drumId=java.util.UUID.randomUUID();rig.sync();}
            t.putUUID("DrumId",rig.drumId);
            t.putLong("Winch",rig.getBlockPos().asLong());
            t.putString("World",level.dimension().location().toString());
            stack.set(DataComponents.CUSTOM_DATA,CustomData.of(t));
            RigSounds.play(rig,net.minecraft.sounds.SoundEvents.WOODEN_BUTTON_CLICK_ON,.42f,1.12f);
            RigEntity.tell(p,"Guincho selecionado • clique na verga com linha no inventário");
        } else if (rig.kind==Rig.PULLEY) {
            var w=selected(level,stack);
            if (w==null || !RunningRigging.sameShip(level,w.getBlockPos(),rig.getBlockPos())) return;
            var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
            long[] path=data.getLongArray("Guides");
            long point=rig.getBlockPos().asLong();
            if (path.length>=RunningRigging.MAX_GUIDES || !rig.getBlockPos().closerThan(w.getBlockPos(),49)
                    || java.util.Arrays.stream(path).anyMatch(v -> v==point)) {
                RigEntity.tell(p,"Rota inválida • selecione o guincho para reiniciar");
                return;
            }
            long[] route=java.util.Arrays.copyOf(path,path.length+1);
            route[path.length]=point;
            data.putLongArray("Guides",route);
            stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
            RigSounds.tie(rig);
            RigEntity.tell(p,"Moitão "+route.length+" • continue ou selecione a verga");
        } else if (rig.kind.carrier() || rig.kind==Rig.MAST_BAND) {
            var w = selected(level,stack);
            if (w == null || !w.getBlockPos().closerThan(rig.getBlockPos(),49) || !level.mayInteract(p,w.getBlockPos())
                    || Sable.HELPER.getContaining(level,w.getBlockPos()) != Sable.HELPER.getContaining(level,rig.getBlockPos())) return;
            if (rig.kind==Rig.MAST_BAND && w.kind!=Rig.CLEAT) {
                RigEntity.tell(p,"Prenda os brandais e estais a um cunho");
                return;
            }
            long[] route=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getLongArray("Guides");
            if (route.length>RunningRigging.MAX_GUIDES || w.offset!=null) {
                RigEntity.tell(p,"Corte o cabo anterior com uma tesoura");
                return;
            }
            BlockPos[] guides=new BlockPos[route.length];
            for(int i=0;i<route.length;i++) {
                var pos=BlockPos.of(route[i]);
                guides[i]=pos.subtract(w.getBlockPos());
                if (!RunningRigging.validOffset(guides[i]) || !level.hasChunkAt(pos)
                        || !level.getBlockState(pos).is(Rig.PULLEY.block.get()) || !level.mayInteract(p,pos)
                        || !RunningRigging.sameShip(level,w.getBlockPos(),pos)) return;
            }
            if (!p.isCreative()) {
                int slot = p.getInventory().findSlotMatchingItem(new ItemStack(Items.STRING));
                if (slot < 0) { RigEntity.tell(p,"Falta linha"); return; }
                p.getInventory().removeItem(slot,1);
            }
            w.offset = rig.getBlockPos().subtract(w.getBlockPos());
            w.rigging.guides=guides;
            w.rigging.line.reset();
            var anchor=guides.length==0 ? BlockPos.ZERO : guides[guides.length-1];
            var side=rig.facing().getCounterClockWise();
            var delta=anchor.subtract(w.offset);
            w.rigging.arm=delta.getX()*side.getStepX()+delta.getZ()*side.getStepZ()<0 ? -1 : 1;
            w.sync();
            RigSounds.tie(rig);
            RigEntity.tell(p,rig.hasSail && w.kind==Rig.CLEAT?"Cabo conectado • clique no cunho para girar a vela":"Cabo conectado");
        }
    }

    static RigEntity endpoint(RigEntity w) {
        return w.rigging.intact(w) ? anchor(w) : null;
    }

    static RigEntity anchor(RigEntity w) {
        if (w.offset == null) return null;
        Level l = w.getLevel();
        BlockPos pos = w.getBlockPos().offset(w.offset);
        if (!l.hasChunkAt(pos) || !(l.getBlockEntity(pos) instanceof RigEntity end)
                || !(end.kind.carrier() || end.kind==Rig.MAST_BAND && w.kind==Rig.CLEAT)) return null;
        return Sable.HELPER.getContaining(l,pos) == Sable.HELPER.getContaining(l,w.getBlockPos()) ? end : null;
    }

    static void operate(RigEntity w, Player p) {
        var end = endpoint(w);
        if (end!=null && end.kind==Rig.MAST_BAND) {
            RigEntity.tell(p,"Carga "+Math.round(100*w.rigging.line.tension/1.55)+"% • apoios "+Integer.bitCount(end.supportMask)+"/4");
            return;
        }
        if (end == null || !end.hasSail || w.damage >= 4 || !p.level().mayInteract(p,end.getBlockPos())) {
            RigEntity.tell(p,"Confira a vela, o cabo e o guincho");
            return;
        }
        if (w.rigging.sheet) haul(w,p,Math.clamp(w.rigging.trim+(p.isShiftKeyDown()?-1:1),0,4));
        else end.adjust(p,w.kind == Rig.CLEAT);
    }

    static void haul(RigEntity w,Player p,int amount) {
        if(amount!=w.rigging.trim)
            RigSounds.play(w,com.toin.piratesableseas.registry.ModSounds.HAUL.get(),.48f,1.05f);
        w.rigging.trim=amount;
        w.sync();
        RigEntity.tell(p,"Escota "+amount*25+"% • carga "+Math.round(100*w.rigging.line.tension/1.55)+"%");
    }

    static boolean cloth(Player player,ItemStack stack,double range) {
        var rig=Navigation.pickCloth(player,range);
        if (rig==null) return false;
        if (player.mayBuild() && player.level().mayInteract(player,rig.getBlockPos())) select(rig,player,stack);
        return true;
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack,net.minecraft.world.item.context.UseOnContext ctx) {
        var player=ctx.getPlayer();
        if (player==null || ctx.getLevel().isClientSide) return InteractionResult.PASS;
        var pos=ctx.getClickedPos();
        if (ctx.getLevel().getBlockEntity(pos) instanceof RigEntity rig && (rig.kind==Rig.YARD
                || rig.kind==Rig.PULLEY || rig.kind==Rig.SAIL_WINCH || rig.kind==Rig.CLEAT
                || rig.kind==Rig.MAST_BAND)) return InteractionResult.PASS;
        var location=ctx.getClickLocation();
        var projected=com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.localToWorld(ctx.getLevel(),location);
        if(projected!=null) location=new net.minecraft.world.phys.Vec3(projected.x,projected.y,projected.z);
        return cloth(player,stack,Math.min(player.blockInteractionRange(),
                location.distanceTo(player.getEyePosition()))) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player.mayBuild()) {
            if (cloth(player,stack,player.blockInteractionRange()))
                return InteractionResultHolder.success(stack);
            var w = selected(level,stack);
            var ship = Sable.HELPER.getTrackingOrVehicleSubLevel(player);
            if (w != null && ship != null && ship == Sable.HELPER.getContaining(level,w.getBlockPos())
                    && level.mayInteract(player,w.getBlockPos())) {
                if (w.kind==Rig.SAIL_WINCH) operate(w,player);
                else RigEntity.tell(player,"Gire a verga diretamente no cunho");
            }
            else RigEntity.tell(player,"Selecione um guincho deste navio");
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
}
