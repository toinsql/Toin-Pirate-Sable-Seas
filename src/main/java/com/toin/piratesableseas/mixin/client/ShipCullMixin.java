package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.client.ShipDetail;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Sable's default renderer draws every hull and block entity it knows, including those behind the camera. */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.sublevel.render.dispatcher.VanillaSubLevelRenderDispatcher", remap = false)
public abstract class ShipCullMixin {
    @ModifyVariable(method = "renderSectionLayer", at = @At("HEAD"), argsOnly = true, remap = false, require = 0)
    private Iterable<ClientSubLevel> sableseas$sections(Iterable<ClientSubLevel> ships) { return ShipDetail.visible(ships, 2); }

    @ModifyVariable(method = "renderBlockEntities", at = @At("HEAD"), argsOnly = true, remap = false, require = 0)
    private Iterable<ClientSubLevel> sableseas$machines(Iterable<ClientSubLevel> ships) { return ShipDetail.visible(ships, ShipDetail.ROPE); }
}
