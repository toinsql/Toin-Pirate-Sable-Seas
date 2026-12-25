package com.toin.calmaria.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3d;

/** Which sixteen-block pieces of a ship can be seen right now. */
public final class View {
    /** From the middle of a piece to its corner, whichever way the ship leans. */
    private static final double CORNER=8*Math.sqrt(3);
    private static final Vector3d at=new Vector3d();

    /** How many pieces were asked for and how many drawn, in this frame and in the last whole one. Every layer of a piece counts. */
    private static int asked,drawn;
    public static int lastAsked,lastDrawn;
    static void turn() { lastAsked=asked; lastDrawn=drawn; asked=drawn=0; }

    /** Whether to draw the blocks of this piece. */
    public static boolean blocks(ClientSubLevel ship,BlockPos origin) { boolean yes=seen(ship,origin,0,Looks.fog() && !shaders()); asked++; if(yes) drawn++; return yes; }
    /** Whether to draw what stands in this piece. Sails and ropes reach far beyond the block that holds them. */
    public static boolean machines(ClientSubLevel ship,BlockPos origin) { return seen(ship,origin,48,false); }

    /** Whether changes on board may wait to be shown. */
    public static boolean patient() { return Looks.patient(); }
    /** Whether a piece that changed can keep its old look for now. */
    public static boolean waits(ClientSubLevel ship,BlockPos origin,Camera camera,long sinceBuilt) {
        if(!seen(ship,origin,0,Looks.fog() && !shaders())) return true;
        var eye=camera.getPosition();
        ship.renderPose().transformPosition(at.set(origin.getX()+8,origin.getY()+8,origin.getZ()+8));
        double d=at.distance(eye.x,eye.y,eye.z);
        return d>40 && sinceBuilt<Math.min(1500,(d-40)*12);
    }
    /** How many pieces were built again since the game began, and how often one was left for later. */
    public static long built,left;
    public static void built(int now,int later) { built+=now; left+=later; }

    private static boolean seen(ClientSubLevel ship,BlockPos origin,double margin,boolean fog) {
        // The sun sees other pieces than the player does.
        if(!Looks.cut() || sun()) return true;
        var mc=Minecraft.getInstance();
        ship.renderPose().transformPosition(at.set(origin.getX()+8,origin.getY()+8,origin.getZ()+8));
        double r=CORNER+margin;
        if(fog) {
            var eye=mc.gameRenderer.getMainCamera().getPosition();
            double end=RenderSystem.getShaderFogEnd()+r;
            if(at.distanceSquared(eye.x,eye.y,eye.z)>end*end) return false;
        }
        var view=mc.levelRenderer.getFrustum();
        return view==null || view.isVisible(new AABB(at.x-r,at.y-r,at.z-r,at.x+r,at.y+r,at.z+r));
    }

    // Iris is optional and only asked through its public interface.
    private static MethodHandle sun,pack;
    private static boolean looked;
    private static void look() {
        looked=true;
        try {
            var api=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var it=api.getMethod("getInstance").invoke(null);
            sun=MethodHandles.publicLookup().unreflect(api.getMethod("isRenderingShadowPass")).bindTo(it);
            pack=MethodHandles.publicLookup().unreflect(api.getMethod("isShaderPackInUse")).bindTo(it);
        } catch(ReflectiveOperationException | LinkageError absent) { sun=pack=null; }
    }
    private static boolean ask(MethodHandle h) { try { return h!=null && (boolean)h.invoke(); } catch(Throwable e) { return false; } }
    private static boolean sun() { if(!looked) look(); return ask(sun); }
    private static boolean shaders() { if(!looked) look(); return ask(pack); }
    private View() {}
}
