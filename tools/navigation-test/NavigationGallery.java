package com.toin.piratesableseas.navigation;

import net.minecraft.client.*;
import static org.lwjgl.opengl.GL11.GL_DEPTH_COMPONENT;
import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_RGBA;
import static org.lwjgl.opengl.GL30.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid="sableseas",value=Dist.CLIENT)
public final class NavigationGallery {
    static final boolean shader=Boolean.getBoolean("sableseas.marineShader");
    static final boolean moving=Boolean.getBoolean("sableseas.trial");
    static final boolean trailView=Boolean.getBoolean("sableseas.trailView");
    static final boolean deckView=Boolean.getBoolean("sableseas.deckView");
    static final int duration=trailView?760:520;
    static volatile SeaTrial trial;
    static volatile int elapsed;
    static int next=65;

    @SubscribeEvent public static void sail(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if(moving && trial!=null && elapsed<duration) {
            if (elapsed==0 || elapsed==330)
                com.toin.piratesableseas.ocean.GerstnerOcean.setWind(0,-1);
            if (elapsed==125)
                com.toin.piratesableseas.ocean.GerstnerOcean.setWind(0,1);
            trial.step(++elapsed);
            if(Boolean.getBoolean("sableseas.audioTrial") && (elapsed==539 || elapsed==612)) {
                var sail=SheetTool.endpoint(trial.at(2,0,-4));
                if(sail==null) throw new AssertionError("Missing linked sail");
                sail.target=elapsed==539?0:60;
                sail.sync();
            }
            if(Boolean.getBoolean("sableseas.audioTrial") && elapsed==688) {
                var sail=SheetTool.endpoint(trial.at(2,0,-4));
                if(sail!=null) NavalCombat.strike(trial.level,sail.getBlockPos(),false);
            }
            if (trailView && elapsed==5) {
                var drum=origin.offset(18,-4,-3);
                var registry=net.minecraft.core.registries.BuiltInRegistries.BLOCK;
                var winch=(dev.simulated_team.simulated.content.blocks.rope.rope_winch.RopeWinchBlock)
                        registry.get(net.minecraft.resources.ResourceLocation.parse("simulated:rope_winch"));
                var connector=registry.get(net.minecraft.resources.ResourceLocation.parse("simulated:rope_connector"));
                var facing=net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
                var south=net.minecraft.core.Direction.SOUTH;
                var state=winch.getStateDefinition().getPossibleStates().stream().filter(s->
                        winch.getRotationAxis(s)==net.minecraft.core.Direction.Axis.Y && s.getValue(facing)==south).findFirst().orElseThrow();
                trial.level.setBlockAndUpdate(drum,state);
                trial.level.setBlockAndUpdate(drum.south(6),connector.defaultBlockState().setValue(facing,south.getOpposite()));
                for(int z=0;z<=6;z++) trial.level.setBlockAndUpdate(drum.south(z).below(2),Blocks.SANDSTONE.defaultBlockState());
            }
            if(trailView && elapsed==18) {
                var drum=origin.offset(18,-4,-3);
                if(trial.level.getBlockEntity(drum) instanceof dev.simulated_team.simulated.content.blocks.rope.rope_winch.RopeWinchBlockEntity w
                        && trial.level.getBlockEntity(drum.south(6)) instanceof dev.simulated_team.simulated.content.blocks.rope.rope_connector.RopeConnectorBlockEntity end)
                    System.out.println("SUBMERGED ROPE "+w.getRopeHolder().createRope(end.getRopeHolder(),true));
            }
            if(elapsed%2==0 && !event.getServer().getPlayerList().getPlayers().isEmpty()) {
                var pos=trial.vessel.logicalPose().position();
                var p=event.getServer().getPlayerList().getPlayers().getFirst();
                double d=12+4*Math.clamp((Math.abs(elapsed-255)-100)/55.,0,1);
                if(trailView && elapsed<94) {
                    p.teleportTo(trial.level,origin.getX()+22,65,origin.getZ()+.5,90,58);
                } else if(trailView && elapsed>=230 && elapsed<270) {
                    p.teleportTo(trial.level,origin.getX()+14,Boolean.getBoolean("sableseas.panelView")?67:63.25,origin.getZ()-16,90,7);
                } else if(trailView && elapsed>=270 && elapsed<340) {
                    p.teleportTo(trial.level,pos.x()+12,63.15,pos.z()+10,60,2);
                } else if(trailView && elapsed>=710) {
                    p.teleportTo(trial.level,pos.x()+8,60,pos.z()+8,135,-19);
                } else if (deckView && elapsed>=530) {
                    if(elapsed==594 && Boolean.getBoolean("sableseas.panelView")) {
                        float puddle=com.toin.piratesableseas.flood.SurfaceFloodData.add(trial.level,trial.deck.offset(0,0,6),.55f);
                        System.out.println("PUDDLE "+puddle);
                        com.toin.piratesableseas.flood.SurfaceFloodData.sync(p);
                    }
                    if(elapsed==620) System.out.println("FILL "+com.toin.piratesableseas.flood.ShipFloodManager.fill(
                            trial.level,trial.vessel.getUniqueId().toString(),.12f));
                    var eye=trial.vessel.logicalPose().transformPosition(trial.deck.offset(0,5,10).getCenter());
                    var bow=trial.vessel.logicalPose().orientation().transform(new org.joml.Vector3d(0,0,-1));
                    p.teleportTo(trial.level,eye.x,eye.y,eye.z,(float)Math.toDegrees(Math.atan2(-bow.x,bow.z)),42);
                } else if (deckView && elapsed>=445 && elapsed<490)
                    p.teleportTo(trial.level,pos.x()-3,pos.y()+6,pos.z()-12,-15,-8);
                else if (deckView && elapsed>=360)
                    p.teleportTo(trial.level,pos.x()-6,pos.y()+8,pos.z()-22,-15,8);
                else if (trailView && elapsed>=530)
                    p.teleportTo(trial.level,pos.x()-19,pos.y()+31,pos.z()-12,-34,41);
                else if (trailView)
                    p.teleportTo(trial.level,pos.x()+17,pos.y()+31,pos.z()+22,146,55);
                else p.teleportTo(trial.level,pos.x()+d*.71,pos.y()+6,pos.z()-d*1.19,31,5);
            }
        }
    }

    static int frames,lastShot;
    static boolean entered,ropeShot;
    static int lastGlint;
    static long start;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("sableseas.gallery") || Boolean.getBoolean("sableseas.hullView") || Boolean.getBoolean("sableseas.seaView")) return;
        Minecraft mc=Minecraft.getInstance();
        if (start==0) start=System.nanoTime();
        if (System.nanoTime()-start>180_000_000_000L) { mc.stop(); return; }
        mc.options.pauseOnLostFocus=false;
        if (!entered && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            entered=true;
            var settings=new LevelSettings("Gallery",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,
                    new GameRules(),WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Rig-"+System.currentTimeMillis(),settings,
                    new WorldOptions(771L,false,false),WorldPresets::createNormalWorldDimensions,mc.screen);
            return;
        }
        if (mc.player==null || mc.level==null || mc.getSingleplayerServer()==null) return;
        var server=mc.getSingleplayerServer();
        if (++frames==20) {
            mc.options.hideGui=true;
            server.execute(() -> {
                var l=server.overworld();
                l.setDayTime(trailView ? 11000 : 3000);
                var p=server.getPlayerList().getPlayers().getFirst();
                origin=anchorage(l,p.blockPosition());
                if (!moving) trial=new SeaTrial(l,origin,false);
                else {
                    for(int x=-1;x<=1;x++) for(int z=-3;z<=1;z++)
                        l.setChunkForced((origin.getX()>>4)+x,(origin.getZ()>>4)+z,true);
                }
                p.setGameMode(GameType.SPECTATOR);
                p.getAbilities().flying=true;
                p.onUpdateAbilities();
                p.teleportTo(l,origin.getX()+15,origin.getY()+7,origin.getZ()-18,40,5);
            });
        }
        if(moving) {
            if(Boolean.getBoolean("sableseas.audioTrial")) {
                if(frames==60) server.execute(()->{
                    var l=server.overworld();
                    for(int x=16;x<32;x++) for(int z=-28;z<-8;z++)
                        for(int y=-3;y<=-2;y++)
                            l.setBlock(origin.offset(x,y,z),Blocks.SANDSTONE.defaultBlockState(),2);
                    server.getPlayerList().getPlayers().getFirst().teleportTo(l,origin.getX()+19,64,origin.getZ()-18,90,5);
                });
                if(frames%10==0) listen(mc);
            }
            if(frames==105) server.execute(()->trial=new SeaTrial(server.overworld(),origin,true));
            if(Boolean.getBoolean("sableseas.movie") && elapsed>=50 && elapsed>=lastShot+2 && elapsed<duration-5) {
                lastShot=elapsed;
                inspect(mc);
                capture(mc,"windDone"+lastShot);
            }
            if (trailView && elapsed>=248 && elapsed<=258 && elapsed!=lastGlint) {
                lastGlint=elapsed;
                capture(mc,"glint"+elapsed);
            }
            if (trailView && elapsed>=85 && elapsed<93 && !ropeShot) {
                ropeShot=true;
                capture(mc,"cable");
            }
            if(trailView && elapsed>=405 && elapsed<415 && lastShot!=405) {
                lastShot=405;
                capture(mc,"sea405");
            }
            if(deckView && elapsed>=602 && elapsed<609 && lastShot!=602) {
                lastShot=602;
                capture(mc,"puddle");
            }
            if(elapsed>=next && next<=duration-15) {
                if(shader) {
                    long tick=mc.level.getGameTime();
                    System.out.println("PACK t="+elapsed+" active="+com.toin.piratesableseas.client.IrisCompat.isShaderPackActive(tick)
                            +" water="+com.toin.piratesableseas.client.IrisCompat.getWaterBlockId(tick)
                            +" fps="+mc.getFps());
                }
                if (trailView) inspectTrail();
                if (deckView) {
                    var hulls=com.toin.piratesableseas.hull.HullInteriorQuery.renderHulls(mc.level,1);
                    var pos=mc.player.position();
                    var views=hulls.windowViews(pos.x,pos.y,pos.z,96);
                    var deck=trial.deck.offset(1,0,6);
                    boolean clipped=views.stream().anyMatch(v->v.map().excludesWater(deck.getX(),deck.getY(),deck.getZ()));
                    System.out.println("DECK "+elapsed+" masks="+views.size()+" protected="+clipped);
                    if(elapsed>140 && !clipped) throw new AssertionError("Missing dry-deck mask");
                }
                if(!Boolean.getBoolean("sableseas.movie")) inspect(mc);
                capture(mc,"sea"+next);
                next+=40;
            }
            if(elapsed>=duration) {
                if(Boolean.getBoolean("sableseas.audioTrial")) {
                    for(String key:new String[]{"open_sea","surf","bow_wash","submerged_sea","bow_hit","timber","unfurl","furl","haul","belay","canvas_snap","canvas_tear"})
                        if(!sources.contains(key)) throw new AssertionError("Missing OpenAL source "+key);
                    System.out.println("AUDIO VERIFIED "+sources);
                }
                mc.stop();
            }
            return;
        }
        if (frames==100) server.execute(()->server.getPlayerList().getPlayers().getFirst()
                .teleportTo(server.overworld(),origin.getX()+15,origin.getY()+7,origin.getZ()-18,40,5));
        if (frames==150) capture(mc,"fleet");
        if (frames==160) server.execute(()-> {
            var p=server.getPlayerList().getPlayers().getFirst();
            p.teleportTo(server.overworld(),origin.getX()+7,origin.getY()+4,origin.getZ()-12,43,-4);
        });
        if (frames==200) capture(mc,"reach");
        if (frames==210) server.execute(()->{
            var yard=(RigEntity)server.overworld().getBlockEntity(origin.offset(0,5,-6));
            yard.target=0;
            yard.sync();
        });
        if (frames==242) capture(mc,"reef");
        if (frames==285) capture(mc,"furled");
        if (frames==286) server.execute(()->{
            var player=server.getPlayerList().getPlayers().getFirst();
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying=true;
            player.onUpdateAbilities();
            server.overworld().setBlockAndUpdate(origin.offset(7,4,-10),Rig.SAIL_LOFT.block.get().defaultBlockState());
        });
        if (frames==300) {
            var loft=(RigEntity)mc.level.getBlockEntity(origin.offset(7,4,-10));
            loft.cut=3;
            LoftScreen.open(loft);
        }
        if (frames==322 && mc.screen instanceof LoftScreen editor) {
            var scale=Math.min(1.4f,Math.min((editor.width-6)/420f,(editor.height-6)/230f));
            double x=(int)(editor.width-420*scale)/2,y=(int)(editor.height-230*scale)/2;
            editor.mouseClicked(x+296*scale,y+187*scale,1);
            editor.mouseDragged(x+305*scale,y+196*scale,1,9*scale,9*scale);
            editor.mouseReleased(x+305*scale,y+196*scale,1);
        }
        if (frames==335) capture(mc,"loft");
        if (frames==336 && mc.screen instanceof LoftScreen editor) {
            editor.page(1);
            click(editor,365,42);
            click(editor,365,121);
            click(editor,50,160);
            for(char digit:"095681".toCharArray()) editor.charTyped(digit,0);
            click(editor,71,43);
            click(editor,205,113);
            click(editor,86,62);
            click(editor,19,144);
            click(editor,75,87);
            for(int i=0;i<=60;i++) {
                click(editor,177+i,100+i/2);
                click(editor,237-i,100+i/2);
            }
        }
        if(frames==342) capture(mc,"tools");
        if (frames==345 && mc.screen instanceof LoftScreen editor) {
            click(editor,365,42);
            editor.onFilesDrop(java.util.List.of(java.nio.file.Path.of(System.getProperty("sableseas.photo"))));
        }
        if (frames==360) capture(mc,"paint");
        if (frames==365 && mc.screen instanceof LoftScreen editor) editor.page(2);
        if (frames==395) capture(mc,"preview");
        if(frames==396 && mc.screen instanceof LoftScreen editor) click(editor,360,211);
        if(frames==415) server.execute(()->{
            var loft=(RigEntity)server.overworld().getBlockEntity(origin.offset(7,4,-10));
            if(loft.art.length!=49152 || loft.reverse.length!=49152 || SailArt.rgb(loft.reverse,0)!=0x095681
                    || SailArt.rgb(loft.reverse,64*128+64)==0x095681) throw new AssertionError("Lost 128px upload");
            System.out.println("LOFT VERIFIED 128x128 front photo + painted reverse");
            server.overworld().removeBlock(loft.getBlockPos(),false);
        });
        if(frames==398) {
            mc.setScreen(null);
            mc.options.hideGui=false;
            server.execute(()->server.getPlayerList().getPlayers().getFirst().setItemInHand(
                    net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(Rig.WHEEL.get())));
        }
        if(frames==417) {
            capture(mc,"wheelItem");
            server.execute(()->server.getPlayerList().getPlayers().getFirst().setItemInHand(
                    net.minecraft.world.InteractionHand.MAIN_HAND,net.minecraft.world.item.ItemStack.EMPTY));
        }
        if(frames==400) {
            mc.setScreen(null);
            mc.options.hideGui=false;
            server.execute(()->{
                var l=server.overworld();
                var p=server.getPlayerList().getPlayers().getFirst();
                var pos=origin.offset(0,1,7);
                for(int i=-2;i<=2;i++) for(int j=-1;j<=3;j++)
                    l.setBlockAndUpdate(pos.offset(i,-1,j),Blocks.SPRUCE_PLANKS.defaultBlockState());
                l.setBlockAndUpdate(pos,Rig.WHEEL.get().defaultBlockState().setValue(DeckWheel.FACING,net.minecraft.core.Direction.SOUTH));
                p.setGameMode(GameType.CREATIVE);
                p.getInventory().setItem(2,Rig.WHEEL.get().asItem().getDefaultInstance());
                p.getInventory().setItem(3,Rig.WIND_CHICKEN.block.get().asItem().getDefaultInstance());
                p.containerMenu.broadcastChanges();
                p.teleportTo(l,pos.getX()+.5,pos.getY(),pos.getZ()+2.75,180,21);
            });
        }
        if(frames==425) {
            BlockPos pos=origin.offset(0,1,7);
            mc.gameMode.useItemOn(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.SOUTH,pos,false));
        }
        if(frames==451 || frames==468 || frames==485) {
            System.out.println("PILOT "+frames+" control="+WheelControl.client);
            capture(mc,"wheel"+frames);
            mc.options.keyRight.setDown(frames<468);
            if(frames==468) mc.player.setYRot(207);
        }
        if(frames==460 || frames==464 || frames==477) capture(mc,"grip"+frames);
        if(frames==486) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if(frames==487) {
            mc.player.setYRot(250);
            mc.options.keyLeft.setDown(true);
        }
        if(frames==489) {
            mc.player.turn(400,800);
            float angle=Math.abs(net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot()-180));
            if(angle>85.01 || mc.player.getXRot()>65.01) throw new AssertionError("Helm camera escaped limit");
            System.out.println("HELM LIMIT yaw="+angle+" pitch="+mc.player.getXRot());
            mc.player.setYRot(250);
            mc.player.setXRot(21);
        }
        if(frames==490) capture(mc,"side");
        if(frames==495) {
            capture(mc,"pilot");
            mc.options.keyLeft.setDown(false);
        }
        if(frames==496) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.keyShift.setDown(true);
        }
        if(frames==499) mc.options.keyShift.setDown(false);
        if(frames==505 || frames==550) {
            var kind=frames==505?Rig.YARD:Rig.RUDDER;
            server.execute(()->{
                var l=server.overworld();
                var p=server.getPlayerList().getPlayers().getFirst();
                var pos=origin.offset(0,2,7);
                l.setBlockAndUpdate(pos.below(),Blocks.AIR.defaultBlockState());
                l.setBlockAndUpdate(pos,kind.block.get().defaultBlockState());
                p.getInventory().selected=0;
                p.getInventory().setItem(0,kind.block.get().asItem().getDefaultInstance());
                p.containerMenu.broadcastChanges();
                p.teleportTo(l,pos.getX()+(kind==Rig.YARD?.72:.51),pos.getY()-1,pos.getZ()+3.8,180,kind==Rig.YARD?2:0);
            });
        }
        if(frames==545 || frames==590) {
            System.out.println("PLACEMENT "+mc.hitResult+" held="+mc.player.getMainHandItem());
            capture(mc,"arrow"+frames);
        }
        if(frames==595) {
            mc.options.hideGui=true;
            server.execute(()->{
                var p=server.getPlayerList().getPlayers().getFirst();
                p.setGameMode(GameType.SPECTATOR);
                p.teleportTo(server.overworld(),origin.getX()+6.5,origin.getY()+2.4,origin.getZ()+.5,137,2);
                var yard=(RigEntity)server.overworld().getBlockEntity(origin.offset(0,5,-6));
                yard.target=60;
                yard.sync();
            });
        }
        if(frames>=665 && frames<=705 && frames%10==5) capture(mc,"wind"+frames);
        if(frames>=715 && frames<835) {
            String[] items={"cut_sail","mast_base","sail_winch","wind_chicken","repair_plank","anchor"};
            var item=items[(frames-715)/20];
            if((frames-715)%20==0) {
                mc.options.hideGui=false;
                var ui=net.createmod.ponder.foundation.ui.PonderUI.of(
                        net.minecraft.resources.ResourceLocation.parse("sableseas:"+item));
                if(ui==null) throw new AssertionError("Missing Ponder "+item);
                mc.setScreen(ui);
                System.out.println("PONDER "+item);
            }
        }
        if(frames==856) capture(mc,"ponderAnchor");
        if(frames==862) mc.stop();
    }

    // Draw a controlled gust directly across the canvas. Compare actual framebuffer
    // samples to catch transparent pixels that punch holes in later passes.
    // Compare the same sunlit pixels on either side of the HIGH priority ocean pass.
    private static float[] reflection;
    private static int glintX,glintY,glintFrame;
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void beforeFoam(net.neoforged.neoforge.client.event.RenderLevelStageEvent e) {
        if (!trailView || !shader || elapsed<248 || elapsed>258 || elapsed==glintFrame ||
                e.getStage()!=net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var window=Minecraft.getInstance().getWindow();
        glintX=window.getWidth()/2-192;
        glintY=window.getHeight()/2-192;
        glintFrame=elapsed;
        reflection=new float[384*192*4];
        sampleWind(glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING),glGetInteger(GL_DRAW_BUFFER0),
                glintX,glintY,null,reflection);
    }

    @SubscribeEvent public static void afterFoam(net.neoforged.neoforge.client.event.RenderLevelStageEvent e) {
        if (reflection==null || e.getStage()!=net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        float[] result=new float[reflection.length];
        sampleWind(glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING),glGetInteger(GL_DRAW_BUFFER0),
                glintX,glintY,null,result);
        int lit=0,darker=0,changed=0,overlap=0;
        for(int i=0;i<reflection.length;i+=4) {
            float before=reflection[i]+reflection[i+1]+reflection[i+2];
            float after=result[i]+result[i+1]+result[i+2];
            if (Math.abs(after-before)>.01f) changed++;
            if (before>2.4f) {
                lit++;
                if (Math.abs(after-before)>.01f) overlap++;
                if(after<before-.015f) darker++;
            }
        }
        System.out.println("GLINT t="+glintFrame+" bright="+lit+" darker="+darker+" changed="+changed+" overlap="+overlap);
        reflection=null;
    }

    private static boolean checkedDepth;
    @SubscribeEvent public static void crosswind(net.neoforged.neoforge.client.event.RenderLevelStageEvent e) {
        if((shader ? elapsed<395 || elapsed>415 : moving || frames<680 || frames>690) ||
                e.getStage()!=net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var mc=Minecraft.getInstance();
        int x=mc.getWindow().getWidth()/2-64,y=mc.getWindow().getHeight()/2-32;
        float[] before=checkedDepth?null:new float[128*64],after=checkedDepth?null:new float[before.length];
        float[] colors=checkedDepth?null:new float[before.length*4],result=checkedDepth?null:new float[colors.length];
        int target=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING),attachment=glGetInteger(GL_DRAW_BUFFER0);
        if(!checkedDepth) sampleWind(target,attachment,x,y,before,colors);
        int query=0;
        if(!checkedDepth && shader) {
            query=org.lwjgl.opengl.GL15.glGenQueries();
            org.lwjgl.opengl.GL15.glBeginQuery(org.lwjgl.opengl.GL15.GL_SAMPLES_PASSED,query);
        }
        // Iris can defer endBatch(type) until after the probe. Isolate just this gust.
        try (var storage=new com.mojang.blaze3d.vertex.ByteBufferBuilder(8192)) {
            var gust=net.minecraft.client.renderer.MultiBufferSource.immediate(storage);
            WindTrails.ribbon(gust.getBuffer(WindTrails.INK),e.getPoseStack().last(),
                shader?.512:-1.364,shader?-.28:-.07,shader?1.913:-1.463,shader?.966:-.731,shader?-.259:.682,.42,6,.08,0);
            if(shader) WindTrails.ribbon(gust.getBuffer(WindTrails.INK),e.getPoseStack().last(),
                    .512,.62,1.913,.966,-.259,.42,6,.08,0);
            WindTrails.draw(e,gust);
        }
        if(query!=0) {
            org.lwjgl.opengl.GL15.glEndQuery(org.lwjgl.opengl.GL15.GL_SAMPLES_PASSED);
            System.out.println("WIND samples="+org.lwjgl.opengl.GL15.glGetQueryObjecti(query,org.lwjgl.opengl.GL15.GL_QUERY_RESULT));
            org.lwjgl.opengl.GL15.glDeleteQueries(query);
        }
        if(!checkedDepth) {
            sampleWind(target,attachment,x,y,after,result);
            if(!java.util.Arrays.equals(before,after) || java.util.Arrays.equals(colors,result))
                System.out.println("WIND FAILED depth="+java.util.Arrays.equals(before,after)+" unchangedColor="+java.util.Arrays.equals(colors,result));
            else System.out.println("WIND VERIFIED color changed, depth unchanged");
            checkedDepth=true;
        }
    }

    private static void sampleWind(int target,int attachment,int x,int y,float[] depth,float[] color) {
        int previous=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,target);
        int buffer=glGetInteger(GL_READ_BUFFER);
        try {
            glReadBuffer(attachment);
            if (depth!=null) glReadPixels(x,y,128,64,GL_DEPTH_COMPONENT,GL_FLOAT,depth);
            glReadPixels(x,y,depth==null?384:128,depth==null?192:64,GL_RGBA,GL_FLOAT,color);
        } finally {
            glReadBuffer(buffer);
            glBindFramebuffer(GL_READ_FRAMEBUFFER,previous);
        }
    }

    private static void click(LoftScreen editor,int u,int v) {
        var scale=Math.min(1.4f,Math.min((editor.width-6)/420f,(editor.height-6)/230f));
        double x=(int)(editor.width-420*scale)/2+u*scale,y=(int)(editor.height-230*scale)/2+v*scale;
        editor.mouseClicked(x,y,0);
        editor.mouseReleased(x,y,0);
    }

    private static void inspectTrail() {
        try {
            var type=Class.forName("com.toin.piratesableseas.client.OceanTrails");
            var data=type.getDeclaredField("FIELD");
            data.setAccessible(true);
            var field=data.get(null);
            var values=field.getClass().getDeclaredField("white");
            values.setAccessible(true);
            var bubbles=field.getClass().getDeclaredField("air");
            bubbles.setAccessible(true);
            float[] wash=(float[])bubbles.get(field);
            int cells=0,clear=0;
            float peak=0;
            float[] white=(float[])values.get(field);
            for(int i=0;i<white.length;i++) {
                float value=white[i];
                if (!(value>=0 && value<=1 && wash[i]>=0 && wash[i]<=1))
                    throw new AssertionError("Invalid wake density");
                if(value>.05f) cells++;
                if(wash[i]>.15f && value<.2f) clear++;
                peak=Math.max(peak,value);
            }
            var sdv=com.toin.piratesableseas.client.SdvFoam.class;
            var info=new StringBuilder();
            for(String key:new String[]{"patched","uniforms","sampler"}) {
                var flag=sdv.getDeclaredField(key);
                flag.setAccessible(true);
                info.append(' ').append(key).append('=').append(flag.get(null));
            }
            System.out.println("TRAIL t="+elapsed+" cells="+cells+" peak="+peak+" wash="+clear
                    +" sdv="+com.toin.piratesableseas.client.SdvFoam.active()+info);
        } catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    static void inspect(Minecraft mc) { inspect(mc,trial.deck,elapsed); }

    @SuppressWarnings("unchecked")
    static void inspect(Minecraft mc,BlockPos deck,int elapsed) {
        if (!(mc.level.getBlockEntity(deck.offset(0,5,-6)) instanceof RigEntity fore)) {
            System.out.println("FRAME "+elapsed+" not tracked");
            return;
        }
        var renderer=mc.getBlockEntityRenderDispatcher().getRenderer(fore);
        try {
            var a=RigRenderer.class.getDeclaredField("meshes");
            var b=RigRenderer.class.getDeclaredField("lines");
            var c=RigRenderer.class.getDeclaredField("motions");
            c.setAccessible(true);
            var motions=(java.util.Map<RigEntity,RigMotion>)c.get(renderer);
            a.setAccessible(true);
            b.setAccessible(true);
            var meshes=(java.util.Map<RigEntity,CanvasMesh>)a.get(renderer);
            var lines=(java.util.Map<RigEntity,LinePhysics.Span[]>)b.get(renderer);
            double sag=0,bulge=0,gap=0,min=Double.POSITIVE_INFINITY;
            var autoField=RigRenderer.class.getDeclaredField("clewlines");
            autoField.setAccessible(true);
            var tackles=(java.util.Map<RigEntity,LinePhysics.Span[]>)autoField.get(renderer);
            int live=0,returns=0;
            // Weak references may outlive disassembly until the next collection.
            for(var entry:meshes.entrySet()) {
                var yard=entry.getKey();
                if(yard.isRemoved() || !yard.hasSail || yard.getLevel()!=mc.level
                        || mc.level.getBlockEntity(yard.getBlockPos())!=yard
                        || !RunningRigging.sameShip(mc.level,deck, yard.getBlockPos())) continue;
                live++;
                var canvas=entry.getValue();
                var pair=tackles.get(yard);
                if(pair!=null) for(int j=0;j<2;j++) {
                    var cable=pair[j];
                    int k=canvas.corner(j==0?-1:1),n=cable.count;
                    if(n==0) continue;
                    double dx=canvas.p.x[k]-cable.p.x[n],dy=-canvas.p.y[k]-.07-cable.p.y[n],
                            dz=.41+canvas.p.z[k]-cable.p.z[n];
                    gap=Math.max(gap,Math.sqrt(dx*dx+dy*dy+dz*dz));
                    returns++;
                }
                int side=canvas.resolution()+1;
                for(int i=0;i<side*side;i++) min=Math.min(min,canvas.p.z[i]);
            }
            int sheets=0,active=0;
            for(var entry:lines.entrySet()) {
                var w=entry.getKey();
                if(w.isRemoved() || w.getLevel()!=mc.level || mc.level.getBlockEntity(w.getBlockPos())!=w
                        || !RunningRigging.sameShip(mc.level,deck,w.getBlockPos())) continue;
                var end=SheetTool.endpoint(w);
                if(end==null) continue;
                active++;
                if(!w.rigging.sheet || !meshes.containsKey(end)) continue;
                var line=entry.getValue()[w.rigging.guides.length];
                if(line==null) continue;
                var m=meshes.get(end);
                int k=m.corner(w.rigging.arm),n=line.count;
                var tip=RunningRigging.tip(w,m.p.x[k],-m.p.y[k]-.07,.41+m.p.z[k],
                        Math.toRadians(end.facing().toYRot()+motions.get(end).angle));
                gap=Math.max(gap,tip.distanceTo(new net.minecraft.world.phys.Vec3(line.p.x[n],line.p.y[n],line.p.z[n])));
                for(int i=1;i<n;i++) sag=Math.max(sag,line.p.y[0]+(line.p.y[n]-line.p.y[0])*i/n-line.p.y[i]);
                sheets++;
            }
            var mesh=meshes.get(fore);
            if(mesh!=null) bulge=mesh.z(mesh.resolution()/2,mesh.resolution()/2);
            System.out.printf(java.util.Locale.ROOT,"FRAME t=%d meshes=%d ropes=%d sheets=%d gap=%.6f sag=%.3f belly=%.3f min=%.6f angle=%d open=%d returns=%d cached=%d%n",
                    elapsed,live,active,sheets,gap,sag,bulge,min,fore.angle,fore.opening,returns,meshes.size());
        } catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
    }

    static BlockPos anchorage(net.minecraft.server.level.ServerLevel l,BlockPos spawn) {
        var source=l.getChunkSource();
        var generator=source.getGenerator();
        if (moving) spawn=new BlockPos(1818,65,3);
        search: for(int i=1;i<120;i++) {
            int x=spawn.getX()+i*48,z=spawn.getZ();
            int depth=generator.getBaseHeight(x,z,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,
                    l,source.randomState());
            if (depth<46 && depth>0) {
                if(moving) for(int dx=-12;dx<=12;dx+=6) for(int dz=-48;dz<=12;dz+=6) {
                    if(generator.getBaseHeight(x+dx,z+dz,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,
                            l,source.randomState())>50) continue search;
                }
                System.out.println("Trial anchorage "+x+" "+z);
                return new BlockPos(x,65,z);
            }
        }
        if(moving) throw new IllegalStateException("No deep route");
        return new BlockPos(spawn.getX(),205,spawn.getZ());
    }

    private static final java.util.Set<String> sources=java.util.concurrent.ConcurrentHashMap.newKeySet();

    @SubscribeEvent public static void clip(net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent e) {
        sound(e);
    }

    @SubscribeEvent public static void stream(net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent e) {
        sound(e);
    }

    private static void sound(net.neoforged.neoforge.client.event.sound.SoundEvent.SoundSourceEvent e) {
        if(!Boolean.getBoolean("sableseas.audioTrial")) return;
        var key=e.getSound().getLocation();
        if(key.getNamespace().equals("sableseas")) {
            sources.add(key.getPath());
            System.out.println("AUDIO SOURCE "+key+" at "+elapsed);
        }
    }

    private static void listen(Minecraft mc) {
        try {
            var audio=Class.forName("com.toin.piratesableseas.client.MarineAudio");
            var line=new StringBuilder("AUDIO frame="+frames+" t="+elapsed);
            for(var name:new String[]{"SEA","SURF","BOW","BELOW"}) {
                var field=audio.getDeclaredField(name);
                field.setAccessible(true);
                var channel=field.get(null);
                var source=channel.getClass().getDeclaredField("loop");
                source.setAccessible(true);
                var loop=(net.minecraft.client.resources.sounds.SoundInstance)source.get(channel);
                if(loop!=null && mc.getSoundManager().isActive(loop))
                    line.append(" ").append(name).append("=").append(loop.getVolume());
            }
            System.out.println(line);
        } catch(ReflectiveOperationException ex) {throw new AssertionError(ex);}
    }

    static BlockPos origin;

    static void capture(Minecraft mc,String name) {
        Screenshot.grab(mc.gameDirectory,name+".png",mc.getMainRenderTarget(),c -> {});
    }

}
