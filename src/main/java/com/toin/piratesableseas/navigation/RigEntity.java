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
    boolean hasSail;
    int cut, angle, damage, material;
    int width = 5, height = 4, color = 0xfff1d5;
    int opening, target;
    BlockPos offset;
    byte[] art = new byte[0];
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

    Direction facing() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }
    double area() {
        return !hasSail ? 0 : width * height * SailingMath.area(cut,profile) * opening / 60.0 * (4 - damage) / 4;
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
        if (art.length > 0) t.putByteArray("Art",art.clone());
    }
    private void readPlan(CompoundTag t) {
        cut = Math.clamp(t.getInt("Cut"),0,4);
        profile = t.getByteArray("Profile");
        if (!SailingMath.validProfile(profile)) profile = SailingMath.fullProfile();
        width = t.contains("Width") ? Math.clamp(t.getInt("Width"),2,12) : 5;
        height = t.contains("Height") ? Math.clamp(t.getInt("Height"),2,12) : 4;
        color = t.contains("Color") ? t.getInt("Color") & 0xffffff : 0xfff1d5;
        material = Math.clamp(t.getInt("Fabric"),0,2);
        damage = Math.clamp(t.getInt("Damage"),0,4);
        byte[] data = t.getByteArray("Art");
        art = data.length == 3072 ? data.clone() : new byte[0];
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
        t.putInt("Angle",angle);
        t.putInt("Opening",opening);
        t.putInt("Target",target);
        t.putFloat("Pressure",pressure);
        if (offset != null) t.putLong("Line",offset.asLong());
    }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider lookup) {
        super.loadAdditional(t,lookup);
        readPlan(t);
        hasSail = t.getBoolean("Hung");
        angle = Math.clamp(t.getInt("Angle"),-75,75);
        opening = Math.clamp(t.getInt("Opening"),0,60);
        target = Math.clamp(t.getInt("Target"),0,60);
        pressure = t.getFloat("Pressure");
        offset = t.contains("Line") ? BlockPos.of(t.getLong("Line")) : null;
        if (offset != null && (offset.equals(BlockPos.ZERO) || !offset.closerThan(BlockPos.ZERO,49))) offset = null;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    boolean accepts(ItemStack s) {
        return s.is(Rig.TOOL.get()) || s.is(Rig.SAIL.get()) || s.is(Rig.PATCH.get()) || s.is(Items.SHEARS)
                || s.is(Rig.KIT.get()) || s.is(Rig.EXTENDER.get()) || s.getItem() instanceof DyeItem
                || s.is(Items.STICK) || (kind == Rig.SAIL_LOFT && (s.is(ItemTags.WOOL) || s.is(Items.STRING)
                || s.is(Items.LEATHER) || s.is(Items.PAPER)));
    }

    static void tell(Player p, String msg) { p.displayClientMessage(Component.literal(msg),true); }

    void interact(Player p, ItemStack s, BlockHitResult hit) {
        if (!p.mayBuild()) return;
        if (s.is(Rig.KIT.get()) || s.is(Rig.EXTENDER.get())) {
            NavalCombat.repair(this,p,s);
            return;
        }
        if (s.is(Rig.TOOL.get())) {
            SheetTool.select(this,p,s);
            return;
        }
        if (s.is(Rig.PATCH.get()) && damage > 0) {
            damage--;
            s.consume(1,p);
        } else if (kind == Rig.SAIL_LOFT) {
            if (s.is(ItemTags.WOOL)) {
                int cost = SailingMath.cost(width,height,cut,profile,material);
                if (!p.isCreative() && s.getCount() < cost) {
                    tell(p,"Lã necessária × " + cost);
                    return;
                }
                s.consume(cost,p);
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
            } else if (s.is(Items.PAPER)) art = new byte[0];
            else cut = (cut + 1) % 4;
            tell(p,new String[]{"Retangular","Triangular","Buja","Trapezoidal","Livre"}[cut] + " • " + width + " × " + height
                    + " • " + new String[]{"Algodão","Lona","Lona reforçada"}[material]);
        } else if (kind == Rig.HELM) {
            var d = facing().getClockWise();
            double side = hit.getLocation().subtract(worldPosition.getCenter()).dot(net.minecraft.world.phys.Vec3.atLowerCornerOf(d.getNormal()));
            angle = Math.abs(side) < .1 ? 0 : Math.clamp(angle + (side > 0 ? 15 : -15),-45,45);
            tell(p,"Leme " + angle + "° • " + Math.round(speed * 10) / 10.0 + " m/s");
        } else if (kind == Rig.SAIL_WINCH || kind == Rig.CLEAT) {
            if (s.is(Items.SHEARS)) { offset = null; }
            else { SheetTool.operate(this,p,s.is(Items.STICK)); return; }
        } else if (kind.carrier()) {
            if (s.is(Rig.SAIL.get()) && !hasSail) {
                readPlan(s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag());
                hasSail = true;
                target = 60;
                s.consume(1,p);
            } else if (hasSail && s.is(Items.SHEARS)) {
                p.getInventory().placeItemBackInInventory(pack());
                hasSail = false;
                opening = target = damage = 0;
                art = new byte[0];
            } else if (hasSail && s.getItem() instanceof DyeItem dye) {
                color = dye.getDyeColor().getTextureDiffuseColor() & 0xffffff;
                s.consume(1,p);
            } else if (hasSail && (s.isEmpty() || s.is(Items.STICK))) {
                adjust(p,s.is(Items.STICK));
                return;
            } else return;
        } else {
            var wind = Navigation.wind(level,worldPosition);
            tell(p,"Vento " + Math.round(Math.hypot(wind.x(),wind.z()) * 10) / 10.0 + " m/s");
        }
        sync();
    }

    void adjust(Player p, boolean trim) {
        if (lastOperatorTick == level.getGameTime() || damage >= 4) return;
        lastOperatorTick = level.getGameTime();
        if (trim) angle = angle >= 75 ? -75 : angle + 15;
        else target = target <= 0 ? 60 : Math.max(0,target - 20);
        tell(p,"Vela " + Math.round(target * 100f / 60) + "% • " + angle + "°");
        level.playSound(null,worldPosition,SoundEvents.CROSSBOW_LOADING_MIDDLE.value(),SoundSource.BLOCKS,.6f,.7f);
        sync();
    }
}
