package com.toin.piratesableseas.navigation;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.resources.ResourceLocation;
import static com.toin.piratesableseas.navigation.RigRenderer.box;

public final class DeckWheelRenderer implements BlockEntityRenderer<DeckWheel.Drive> {
    /** Wheel degrees for each degree of rudder. */
    public static final float RATIO=SailingMath.RATIO;
    private static RenderType texture(String name) {
        return RenderType.entitySolid(ResourceLocation.withDefaultNamespace("textures/block/"+name+".png"));
    }
    private static final RenderType WOOD=texture("stripped_spruce_log"), BRASS=texture("gold_block"),
            MARK=texture("white_glazed_terracotta");
    private final SailingMath.WheelPreview preview=new SailingMath.WheelPreview();
    private java.lang.ref.WeakReference<DeckWheel.Drive> piloted=new java.lang.ref.WeakReference<>(null);
    public DeckWheelRenderer(BlockEntityRendererProvider.Context ctx) {}
    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(DeckWheel.Drive wheel) {
        return new net.minecraft.world.phys.AABB(wheel.getBlockPos()).inflate(1);
    }
    @Override public void render(DeckWheel.Drive wheel,float pt,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        float angle=wheel.getInteractionAngle(pt)*DeckWheel.shaftSign(wheel.getBlockState().getValue(DeckWheel.FACING));
        var local=Minecraft.getInstance();
        var control=WheelControl.client;
        if (control!=null && control.command()==0 && control.pos().equals(wheel.getBlockPos()) && local.screen==null) {
            int key=(local.options.keyRight.isDown()?1:0)-(local.options.keyLeft.isDown()?1:0);
            if (piloted.get()!=wheel) {
                piloted=new java.lang.ref.WeakReference<>(wheel);
                preview.reset();
            }
            angle=preview.sample(wheel.getLevel().getGameTime()+(double)pt,angle,key);
        }
        pose.pushPose();
        draw(wheel.getBlockState().getValue(DeckWheel.FACING),angle,pose,buffers,light);
        var mc=Minecraft.getInstance();
        if(wheel.getLevel().getEntity(wheel.operator) instanceof net.minecraft.client.player.AbstractClientPlayer player
                && !player.isInvisible() && !(player==mc.player && mc.options.hideGui && mc.options.getCameraType().isFirstPerson())) {
            var grip=grips.computeIfAbsent(wheel,k->new WheelGrip());
            grip.solve(wheel.getLevel().getGameTime()+pt,angle);
            WheelArms.render(grip,player,pose,buffers,light);
        }
        pose.popPose();
    }
    /** The wheel alone, for the renderer above and for the wheels in the hands of NPC crews. Leaves the pose at its hub. */
    public static void draw(net.minecraft.core.Direction facing,float angle,PoseStack pose,MultiBufferSource buffers,int light) {
        pose.translate(.5,1.12,.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(0,0,.42);
        var wood=buffers.getBuffer(WOOD);
        box(wood,pose.last(),light,0,-.59,-.41,.30,1.05,.31,0x826150);
        box(wood,pose.last(),light,0,-1.03,-.41,.65,.18,.63,0x523b37);
        box(wood,pose.last(),light,0,0,-.26,.28,.28,.66,0x795144);
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(-angle));
        for(int i=0;i<16;i++) {
            box(wood,pose.last(),light,0,.44,0,.19,.085,.09,0xb07554);
            if(i%2==0) {
                box(wood,pose.last(),light,0,.30,0,.048,.61,.048,0xe4ac74);
                box(wood,pose.last(),light,0,.55,0,.075,.145,.075,0x94634a);
            }
            pose.mulPose(Axis.ZP.rotationDegrees(22.5f));
        }
        var brass=buffers.getBuffer(BRASS);
        for(int i=0;i<8;i++) {
            box(brass,pose.last(),light,0,.44,0,.086,.11,.11,0xffd17c);
            box(brass,pose.last(),light,0,.617,0,.078,.036,.078,0xffeaa7);
            pose.mulPose(Axis.ZP.rotationDegrees(45));
        }
        box(brass,pose.last(),light,0,0,0,.19,.19,.19,0xffda93);
        box(buffers.getBuffer(MARK),pose.last(),light,0,.56,0,.086,.12,.086,0xf1ffff);
        pose.popPose();
    }
    private final java.util.WeakHashMap<DeckWheel.Drive,WheelGrip> grips=new java.util.WeakHashMap<>();
}
