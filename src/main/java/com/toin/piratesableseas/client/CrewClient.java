package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.toin.piratesableseas.crew.*;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;

/** What the crew looks like at work. Any mob with two arms gets the full gestures, villagers do what theirs allow. */
public final class CrewClient {
    private CrewClient() {}

    static void init(IEventBus mod) {
        mod.addListener((EntityRenderersEvent.RegisterRenderers event)->
                event.registerBlockEntityRenderer(Fixture.TYPE.get(),FixtureRenderer::new));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event)->{ CrewPose.forget(); BeaconCue.forget(); });
        NeoForge.EVENT_BUS.addListener(BeaconLight::render);
    }

    /** Runs right after the vanilla animation of every living model. */
    public static void gesture(LivingEntity entity,EntityModel<?> model,float age) {
        var pose=CrewPose.of(entity.getId());
        if(pose==null) return;
        if(model instanceof HumanoidModel<?> m) arms(pose.doing(),age,entity,m.rightArm,m.leftArm);
        else if(model instanceof IllagerModel<?> m) {
            var root=m.root();
            root.getChild("arms").visible=false;
            var right=root.getChild("right_arm");
            var left=root.getChild("left_arm");
            right.visible=left.visible=true;
            arms(pose.doing(),age,entity,right,left);
        } else if(model instanceof VillagerModel<?> m) {
            var arms=m.root().getChild("arms");
            arms.xRot=switch(pose.doing()) {
                case HELM -> -1.05f+.08f*Mth.sin(age*.12f);
                case HAUL, SWAB -> -.95f+.35f*Mth.sin(age*.33f);
                case HAMMER -> -.9f+.4f*Mth.sin(age*.7f);
                case CARRY, LAY -> -.98f;
                case POINT, SPY -> -1.3f;
                case YIELD, CHEER -> -2.4f+.25f*Mth.sin(age*.6f);
                case FISH -> -1.15f+.06f*Mth.sin(age*.1f);
                case WAVE -> -2f+.45f*Mth.sin(age*.5f);
                case THROW -> -2.2f+1.2f*Math.abs(Mth.sin(age*.2f));
                case PLAY -> -1.05f+.16f*Mth.sin(age*.63f);
                case LOOT -> -.55f+.2f*Mth.sin(age*.8f);
                case ROW -> -.95f+.5f*stroke(entity,age);
                case PUMP -> -.95f+.55f*Mth.sin(age*.37f);
                case SWIM -> -2.7f+.3f*Mth.sin(age*.25f);
                case NONE -> arms.xRot;
            };
        }
    }
    private static void arms(CrewPose.Act act,float age,LivingEntity entity,ModelPart right,ModelPart left) {
        switch(act) {
            case HELM -> {
                float sway=.22f*Mth.sin(age*.09f);
                set(right,-1.32f+sway,-.30f,.06f);
                set(left,-1.32f-sway,.30f,-.06f);
            }
            case HAUL -> {
                set(right,-1.75f+.55f*Mth.sin(age*.3f),-.18f,0);
                set(left,-1.75f-.55f*Mth.sin(age*.3f),.18f,0);
            }
            case SWAB -> {
                float push=.4f*Mth.sin(age*.24f);
                set(right,-1.15f+push,-.45f,0);
                set(left,-1.3f+push,.35f,0);
            }
            case CARRY -> { set(right,-.98f,-.35f,0); set(left,-.98f,.35f,0); }
            case LAY -> { set(right,-1.15f+.04f*Mth.sin(age*.08f),-.12f,0); set(left,-.55f,.2f,0); }
            case POINT -> { set(right,-1.52f+.05f*Mth.sin(age*.15f),.05f,0); set(left,-.3f,0,-.5f); }
            case SPY -> { set(right,-1.95f,-.42f,0); set(left,-1.8f,.45f,0); }
            case HAMMER -> { set(right,-1.9f+.95f*Math.abs(Mth.sin(age*.34f)),-.1f,0); set(left,-1.05f,.25f,0); }
            case YIELD -> {
                float shake=.05f*Mth.sin(age*.9f+entity.getId());
                set(right,-2.9f+shake,0,.28f);
                set(left,-2.9f-shake,0,-.28f);
            }
            case FISH -> { set(right,-1.05f+.05f*Mth.sin(age*.1f),-.25f,0); set(left,-1.15f+.05f*Mth.sin(age*.1f),.45f,0); }
            case WAVE -> { set(right,-2.75f,0,.35f+.35f*Mth.sin(age*.45f)); set(left,-.1f,0,-.1f); }
            case CHEER -> {
                float beat=Mth.sin(age*.63f+entity.getId());
                set(right,-2.6f+.35f*beat,0,.45f+.2f*beat);
                set(left,-2.6f-.35f*beat,0,-.45f+.2f*beat);
            }
            case THROW -> { set(right,-2.7f+1.9f*Math.abs(Mth.sin(age*.2f)),0,0); set(left,-.5f,.2f,0); }
            case PLAY -> { set(right,-1.15f+.12f*Mth.sin(age*.63f),-.75f,0); set(left,-1.25f,.35f,.1f*Mth.sin(age*.31f)); }
            case LOOT -> { set(right,-.75f+.3f*Mth.sin(age*.8f),-.15f,0); set(left,-.75f-.3f*Mth.sin(age*.8f),.15f,0); }
            case ROW -> {
                float pull=.62f*stroke(entity,age);
                set(right,-1.2f+pull,.12f,0);
                set(left,-1.2f+pull,-.12f,0);
            }
            case PUMP -> { float push=.6f*Mth.sin(age*.37f); set(right,-1.15f+push,-.2f,0); set(left,-1.15f+push,.2f,0); }
            case SWIM -> { float kick=.35f*Mth.sin(age*.25f); set(right,-2.9f,0,-.15f+kick*.3f); set(left,-2.9f,0,.15f-kick*.3f); }
            case NONE -> {}
        }
    }
    /** The handles go the other way from the blades, which all keep the time of the world. */
    private static float stroke(LivingEntity entity,float age) { return Mth.cos((entity.level().getGameTime()%34+age-Mth.floor(age))*Mth.TWO_PI/34); }
    private static void set(ModelPart part,float x,float y,float z) { part.xRot=x; part.yRot=y; part.zRot=z; }
}
