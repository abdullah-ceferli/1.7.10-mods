package dev.industrialtechnology.builder.client;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import dev.industrialtechnology.builder.*;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.*;
import net.minecraft.world.*;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

public final class BuilderClientChecks {
    private final ArrayList<String> report=new ArrayList<String>();private final ConcurrentLinkedQueue<Runnable> work=new ConcurrentLinkedQueue<Runnable>();
    private int phase,wait=25,failed,tries;private boolean done;private volatile boolean ready;private volatile Throwable problem;
    public static final class TestWheel extends GuiBuildWheel {boolean down=true;public TestWheel(){super(true);}@Override protected boolean keyDown(){return down;}public void clickHollow(){mouseClicked(12,height-22,0);}public void release(BuildMode mode){double a=WheelLayout.angle(mode.ordinal(),BuildMode.values().length);drawScreen(centerX()+(int)(Math.cos(a)*(radius()+38)/2),centerY()+(int)(Math.sin(a)*(radius()+38)/2),0);down=false;updateScreen();}public void escape(){keyTyped(' ',Keyboard.KEY_ESCAPE);}}
    public static void install(){FMLCommonHandler.instance().bus().register(new BuilderClientChecks());}
    private void check(boolean value,String text){if(!value)throw new AssertionError(text);}
    private void test(String text,Runnable action){try{action.run();report.add("PASS: "+text);}catch(Throwable t){failed++;report.add("FAIL: "+text+" :: "+t);t.printStackTrace();}}
    private void server(Runnable action){ready=false;work.add(()->{try{action.run();}catch(Throwable t){problem=t;}finally{ready=true;}});}
    @SubscribeEvent public void serverTick(TickEvent.ServerTickEvent e){if(e.phase==TickEvent.Phase.END){Runnable task;while((task=work.poll())!=null)task.run();}}
    private EntityPlayerMP player(){return (EntityPlayerMP)MinecraftServer.getServer().getConfigurationManager().playerEntityList.get(0);}
    private void click(Minecraft mc,int x,int y,int z){check(mc.playerController.onPlayerRightClick(mc.thePlayer,mc.theWorld,mc.thePlayer.getHeldItem(),x,y,z,1,Vec3.createVectorHelper(x+.5,y+1,z+.5)),"Native client block click failed");}
    private void whileSneaking(Minecraft mc, Runnable action) {
        mc.thePlayer.movementInput.sneak = true;
        mc.getNetHandler().addToSendQueue(new C0BPacketEntityAction(mc.thePlayer, 1));
        try {
            action.run();
        } finally {
            mc.thePlayer.movementInput.sneak = false;
            mc.getNetHandler().addToSendQueue(new C0BPacketEntityAction(mc.thePlayer, 2));
        }
    }
    private void shot(Minecraft mc,String name){check(GL11.glGetError()==0,"OpenGL error");ScreenShotHelper.saveScreenshot(mc.mcDataDir,name,mc.displayWidth,mc.displayHeight,mc.getFramebuffer());}
    private void look(Minecraft mc,double x,double y,double z){double dx=x-mc.thePlayer.posX,dz=z-mc.thePlayer.posZ,dy=y-mc.thePlayer.posY-mc.thePlayer.getEyeHeight();mc.thePlayer.rotationYaw=(float)Math.toDegrees(Math.atan2(-dx,dz));mc.thePlayer.rotationPitch=(float)-Math.toDegrees(Math.atan2(dy,Math.sqrt(dx*dx+dz*dz)));}
    private boolean hatchTilesReady(Minecraft game) {
        for (int variant = 0; variant < 3; variant++) {
            dev.industrialtechnology.hatch.TileSlidingHatch tile =
                dev.industrialtechnology.hatch.BlockSlidingHatch.tile(game.theWorld,28+variant*4,65,40);
            if (tile == null || tile.variant != variant || tile.open) return false;
        }
        return true;
    }
    private void finish(Minecraft mc){done=true;report.add("Failed: "+failed);try{Files.write(mc.mcDataDir.toPath().resolve("builder-client.txt"),report,StandardCharsets.UTF_8);}catch(Exception e){throw new RuntimeException(e);}mc.shutdown();}
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event){if(done||event.phase!=TickEvent.Phase.END||--wait>0)return;Minecraft mc=Minecraft.getMinecraft();try{
        if(problem!=null)throw new AssertionError("Server fixture",problem);
        if(phase==0){if(!(mc.currentScreen instanceof GuiMainMenu)){wait=10;return;}mc.gameSettings.guiScale=2;mc.gameSettings.pauseOnLostFocus=false;mc.gameSettings.renderDistanceChunks=4;mc.gameSettings.mipmapLevels=0;mc.gameSettings.limitFramerate=60;mc.gameSettings.showInventoryAchievementHint=false;WorldSettings settings=new WorldSettings(212,WorldSettings.GameType.CREATIVE,false,false,WorldType.FLAT);settings.func_82750_a("2;7;1;");mc.launchIntegratedServer("builder-checks","Disposable building-stick checks",settings);phase=1;wait=45;return;}
        if(mc.theWorld==null||mc.thePlayer==null){check(++tries<100,"Join timeout");wait=10;return;}
        if(phase==1){mc.displayGuiScreen(null);server(()->{WorldServer w=MinecraftServer.getServer().worldServerForDimension(0);for(int x=24;x<=44;x++)for(int z=24;z<=44;z++)w.setBlock(x,64,z,Blocks.stone,0,2);EntityPlayerMP p=player();ItemStack tool=new ItemStack(BuilderRegistry.stick);BuilderData.material(tool,new ItemStack(Blocks.stone));p.inventory.mainInventory[0]=tool;p.inventory.mainInventory[1]=new ItemStack(Blocks.stone,64);p.inventory.currentItem=0;p.setPositionAndUpdate(34.5,65,29.5);p.sendContainerToPlayer(p.inventoryContainer);});phase=2;wait=40;return;}
        if(phase==2){if(!ready){wait=10;return;}test("The Building Stick has a native icon, English name and rebindable Left Alt control",()->{check(BuilderData.held(mc.thePlayer),"Held stick did not sync");check(mc.thePlayer.getHeldItem().getDisplayName().equals("Building Stick"),"Item name missing");check(mc.thePlayer.getHeldItem().getIconIndex()!=null,"Stick texture missing");check(BuilderClient.menuKey.getKeyCode()==Keyboard.KEY_LMENU,"Alt is not the default");});test("Real item-use opens the radial menu without requiring a desktop-only mouse shortcut",()->{mc.playerController.sendUseItem(mc.thePlayer,mc.theWorld,mc.thePlayer.getHeldItem());check(mc.currentScreen instanceof GuiBuildWheel&&!mc.currentScreen.doesGuiPauseGame(),"Touch/air wheel did not open");});mc.displayGuiScreen(new TestWheel());phase=3;wait=10;return;}
        if(phase==3){shot(mc,"builder-radial.png");test("Hollow toggling and release-to-select use the real multiplayer packet channel",()->{TestWheel wheel=(TestWheel)mc.currentScreen;wheel.clickHollow();wheel.release(BuildMode.BOX);check(mc.currentScreen==null,"Alt release did not close menu");});phase=4;wait=12;return;}
        if(phase==4){test("The server synchronizes the chosen mode and hollow flag back to the held stick",()->{check(BuilderData.mode(mc.thePlayer.getHeldItem())==BuildMode.BOX&&BuilderData.hollow(mc.thePlayer.getHeldItem()),"Mode packet/NBT synchronization failed");});mc.displayGuiScreen(new TestWheel());phase=5;wait=6;return;}
        if(phase==5){test("Escape closes the wheel without changing the selected mode",()->{((TestWheel)mc.currentScreen).escape();check(mc.currentScreen==null&&BuilderData.mode(mc.thePlayer.getHeldItem())==BuildMode.BOX,"Escape changed mode");});click(mc,32,64,32);look(mc,34.5,64.5,34.5);phase=6;wait=12;return;}
        if(phase==6){test("Escape stays closed until a new menu-key press",()->check(mc.currentScreen==null,"Held Alt reopened the wheel after Escape"));test("A real native block click stores and synchronizes the first shape point",()->check(BuilderData.anchor(mc.thePlayer,mc.thePlayer.getHeldItem())!=null,"Anchor not synchronized"));shot(mc,"builder-preview.png");click(mc,34,64,34);phase=7;wait=18;return;}
        if(phase==7){test("The second client click builds the actual selected box on the server and client",()->{for(int x=32;x<=34;x++)for(int z=32;z<=34;z++)check(mc.theWorld.getBlock(x,65,z)==Blocks.stone,"Missing synchronized box cell "+x+","+z);check(BuilderData.anchor(mc.thePlayer,mc.thePlayer.getHeldItem())==null,"Completed anchor retained");});shot(mc,"builder-built.png");BuilderClient.send(BuildCommand.CONFIGURE,BuildMode.LINE,false,null);phase=8;wait=8;return;}
        if(phase==8){click(mc,38,64,28);mc.thePlayer.rotationYaw=0;mc.thePlayer.rotationPitch=-45;phase=9;wait=10;return;}
        if(phase==9){test("Air use with an anchor sends a reach-checked virtual endpoint rather than reopening the wheel",()->{check(BuilderData.anchor(mc.thePlayer,mc.thePlayer.getHeldItem())!=null,"Air fixture anchor missing");mc.playerController.sendUseItem(mc.thePlayer,mc.theWorld,mc.thePlayer.getHeldItem());check(mc.currentScreen==null,"Anchor air use opened menu");});phase=10;wait=18;return;}
        if(phase==10){test("The virtual endpoint produces real vertical-line blocks without a background support wall",()->{for(int y=65;y<=70;y++)check(mc.theWorld.getBlock(38,y,28)==Blocks.stone,"Missing virtual line cell y="+y);});click(mc,30,64,30);mc.thePlayer.movementInput.sneak=true;mc.getNetHandler().addToSendQueue(new C0BPacketEntityAction(mc.thePlayer,1));mc.playerController.sendUseItem(mc.thePlayer,mc.theWorld,mc.thePlayer.getHeldItem());mc.thePlayer.movementInput.sneak=false;mc.getNetHandler().addToSendQueue(new C0BPacketEntityAction(mc.thePlayer,2));phase=11;wait=12;return;}
        if(phase==11){test("Sneak-air cancellation clears selection and leaving the wheel/preview preserves GL rendering",()->{check(BuilderData.anchor(mc.thePlayer,mc.thePlayer.getHeldItem())==null,"Cancel did not synchronize");check(GL11.glGetError()==0,"Post-menu GL error");});shot(mc,"builder-after-menu.png");server(()->{WorldServer w=MinecraftServer.getServer().worldServerForDimension(0);EntityPlayerMP p=player();p.rotationYaw=0;p.setPositionAndUpdate(32.5,68,35.5);for(int v=0;v<3;v++){int x=28+v*4;for(int dx=0;dx<2;dx++)for(int dz=0;dz<2;dz++)w.setBlockToAir(x+dx,65,40+dz);ItemStack hatch=new ItemStack(dev.industrialtechnology.hatch.HatchRegistry.block,1,v);p.inventory.mainInventory[0]=hatch;check(hatch.tryPlaceItemIntoWorld(p,w,x,65,40,1,.5F,1,.5F),"Client hatch fixture placement");for(int dx=0;dx<=(v>0?1:0);dx++)for(int dz=0;dz<=(v>1?1:0);dz++)w.setBlockToAir(x+dx,64,40+dz);}p.inventory.mainInventory[0]=new ItemStack(net.minecraft.init.Items.stick);p.capabilities.isFlying=true;p.sendPlayerAbilities();p.sendContainerToPlayer(p.inventoryContainer);w.setWorldTime(6000);});phase=12;wait=40;}
        if (phase == 12) {
            if (!ready || !hatchTilesReady(mc)) {
                check(++tries < 60,"Hatch description packet missing");
                wait=5;return;
            }
            mc.thePlayer.capabilities.isFlying=true;
            look(mc,32.5,65.1,40.5);
            test("All three hatch placement variants synchronize their native tile geometry to the client", () ->
                check(hatchTilesReady(mc),"Hatch description packet missing"));
            phase=13;wait=20;return;
        }
        if(phase==13){shot(mc,"builder-hatches-closed.png");test("Native client right-click sends the hatch opening action",()->{check(mc.playerController.onPlayerRightClick(mc.thePlayer,mc.theWorld,mc.thePlayer.getHeldItem(),32,65,40,1,Vec3.createVectorHelper(32.8,65.1875,40.5)),"Hatch click failed");});phase=14;wait=20;return;}
        if(phase==14){
            test("Opening updates both edge-centered parts without an OpenGL error",()->{check(dev.industrialtechnology.hatch.BlockSlidingHatch.tile(mc.theWorld,32,65,40).open&&dev.industrialtechnology.hatch.BlockSlidingHatch.tile(mc.theWorld,33,65,40).open,"Hatch open state did not synchronize");check(GL11.glGetError()==0,"Hatch rendering GL error");});
            shot(mc,"builder-hatches-open.png");
            server(() -> {
                EntityPlayerMP player = player();
                WorldServer world = (WorldServer) player.worldObj;
                for (int x = 31; x <= 33; x++) world.setBlock(x, 64, 46, Blocks.cobblestone);
                for (int x = 29; x <= 31; x++) {
                    for (int z = 44; z <= 45; z++) world.setBlock(x, 64, z, Blocks.cobblestone);
                }
                world.setBlock(31, 65, 42, Blocks.stone, 0, 3);
                world.setBlock(32, 65, 42, Blocks.wool, 4, 3);
                world.setBlock(33, 65, 42, Blocks.gravel, 0, 3);
                player.theItemInWorldManager.setGameType(WorldSettings.GameType.SURVIVAL);
                player.inventory.mainInventory[0] = new ItemStack(BuilderRegistry.patternStick);
                player.inventory.mainInventory[1] = new ItemStack(Blocks.stone, 3);
                player.inventory.mainInventory[2] = new ItemStack(Blocks.wool, 3, 4);
                player.inventory.mainInventory[3] = new ItemStack(Blocks.gravel, 3);
                player.setPositionAndUpdate(32.5, 65, 43.5);
                player.sendContainerToPlayer(player.inventoryContainer);
            });
            phase=15;wait=25;return;
        }
        if (phase == 15) {
            if (!ready) { wait = 5; return; }
            test("The Yellow Builder's Stick has its own registered texture and localized name", () -> {
                ItemStack tool = mc.thePlayer.getHeldItem();
                check(tool != null && tool.getItem() == BuilderRegistry.patternStick, "Tool did not synchronize");
                check(tool.getDisplayName().equals("Yellow Builder's Stick"), "Missing name");
                check(tool.getIconIndex().getIconName().equals("industrialtech:pattern_stick"), "Missing texture");
            });
            click(mc, 31, 65, 42);
            click(mc, 33, 65, 42);
            phase=16;wait=10;return;
        }
        if (phase == 16) {
            test("Two ordinary client right-clicks synchronize the mixed pattern onto the held stick", () -> {
                check(mc.thePlayer.getHeldItem().hasTagCompound()
                    && mc.thePlayer.getHeldItem().getTagCompound().getCompoundTag("Pattern").getInteger("Blocks") == 3,
                    "Pattern NBT did not reach the client");
            });
            whileSneaking(mc, () -> click(mc, 31, 64, 46));
            phase=17;wait=12;return;
        }
        if (phase == 17) {
            test("A real Survival sneak-right-click pastes adjacent blocks in order and synchronizes their inventory cost", () -> {
                check(mc.theWorld.getBlock(31, 65, 46) == Blocks.stone, "Stone did not paste");
                check(mc.theWorld.getBlock(32, 65, 46) == Blocks.wool
                    && mc.theWorld.getBlockMetadata(32, 65, 46) == 4, "Wool variant did not paste");
                check(mc.theWorld.getBlock(33, 65, 46) == Blocks.gravel, "Gravel did not paste");
                for (int slot = 1; slot <= 3; slot++) {
                    ItemStack remaining = mc.thePlayer.inventory.mainInventory[slot];
                    check(remaining != null && remaining.stackSize == 2, "Cost did not synchronize");
                }
            });
            look(mc, 32.5, 65.5, 46.5);
            phase=18;wait=3;return;
        }
        if (phase == 18) {
            shot(mc,"builder-mixed-pattern.png");
            whileSneaking(mc, () -> mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld, mc.thePlayer.getHeldItem()));
            phase=19;wait=10;return;
        }
        if (phase == 19) {
            test("Sneak-right-click in the air enables Random Fill on the synchronized stick", () -> {
                check(BuilderData.randomFill(mc.thePlayer.getHeldItem()), "Random Fill mode did not reach the client");
            });
            whileSneaking(mc, () -> {
                click(mc, 29, 64, 44);
                click(mc, 31, 64, 45);
            });
            phase=20;wait=12;return;
        }
        if (phase == 20) {
            test("Two real destination clicks expand the sample into a larger mixed roof in Survival", () -> {
                int stone = 0, wool = 0, gravel = 0;
                for (int x = 29; x <= 31; x++) {
                    for (int z = 44; z <= 45; z++) {
                        net.minecraft.block.Block block = mc.theWorld.getBlock(x, 65, z);
                        if (block == Blocks.stone) stone++;
                        if (block == Blocks.wool && mc.theWorld.getBlockMetadata(x, 65, z) == 4) wool++;
                        if (block == Blocks.gravel) gravel++;
                    }
                }
                check(stone == 2 && wool == 2 && gravel == 2, "Wrong roof mix");
                for (int slot = 1; slot <= 3; slot++) {
                    check(mc.thePlayer.inventory.mainInventory[slot] == null, "Survival cost did not synchronize");
                }
            });
            look(mc, 30.5, 65.5, 44.5);
            phase=21;wait=3;return;
        }
        if (phase == 21) {
            shot(mc,"builder-random-roof.png");
            server(() -> {
                EntityPlayerMP player = player();
                WorldServer world = (WorldServer) player.worldObj;
                player.theItemInWorldManager.setGameType(WorldSettings.GameType.CREATIVE);
                player.inventory.mainInventory[0] = new ItemStack(dev.industrialtechnology.blueprint.ItemBlueprintStick.item);
                player.inventory.currentItem = 0;
                player.setPositionAndUpdate(37.5,65,43.5);
                player.sendContainerToPlayer(player.inventoryContainer);
                world.setBlock(36,65,42,Blocks.stonebrick,0,3);
                world.setBlock(37,65,42,Blocks.planks,1,3);
                world.setBlock(37,66,42,Blocks.glass,0,3);
                world.setBlock(39,65,42,Blocks.brick_block,0,3);
                world.setBlock(39,66,42,Blocks.wool,10,3);
                dev.industrialtechnology.blueprint.BlueprintNativeChecks.seedGallery(world,player.getUniqueID());
            });
            phase=22;wait=25;return;
        }
        if (phase == 22) {
            mc.playerController.sendUseItem(mc.thePlayer,mc.theWorld,mc.thePlayer.getHeldItem());
            phase=23;wait=15;return;
        }
        if (phase == 23) {
            check(mc.currentScreen instanceof dev.industrialtechnology.blueprint.client.GuiBlueprint,"native right-click did not open blueprint library");
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.add(mc,"Workshop");
            phase=24;wait=12;return;
        }
        if (phase == 24) {
            check(mc.currentScreen == null,"Add did not start world selection");
            click(mc,36,65,42);
            click(mc,37,66,42);
            phase=25;wait=12;return;
        }
        if (phase == 25) {
            check(mc.currentScreen instanceof dev.industrialtechnology.blueprint.client.GuiBlueprint,"selection did not save the building");
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.add(mc,"Tower");
            phase=26;wait=12;return;
        }
        if (phase == 26) {
            click(mc,39,65,42);
            click(mc,39,66,42);
            phase=27;wait=12;return;
        }
        if (phase == 27) {
            shot(mc,"builder-blueprint-library.png");
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.scrollToEnd(mc);
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.select(mc,2);
            phase=28;wait=12;return;
        }
        if (phase == 28) {
            check(mc.currentScreen instanceof dev.industrialtechnology.blueprint.client.GuiBlueprint,"blueprint detail did not open");
            shot(mc,"builder-blueprint-materials.png");
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.build(mc);
            phase=29;wait=12;return;
        }
        if (phase == 29) {
            check(mc.currentScreen == null,"Build did not enter placement preview");
            look(mc,38.5,65,44.5);
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.rotate(true);
            phase=30;wait=12;return;
        }
        if (phase == 30) {
            shot(mc,"builder-blueprint-rotate-right.png");
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.rotate(false);
            phase=301;wait=12;return;
        }
        if (phase == 301) {
            shot(mc,"builder-blueprint-rotate-left.png");
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.rotate(true);
            phase=302;wait=12;return;
        }
        if (phase == 302) {
            shot(mc,"builder-blueprint-preview.png");
            click(mc,38,64,44);
            phase=31;wait=12;return;
        }
        if (phase == 31) {
            test("Native Add, scrolling past four blueprints, material page and both rotation controls place the turned build", () -> {
                check(mc.theWorld.getBlock(38,65,44) == Blocks.stonebrick
                    && mc.theWorld.getBlock(38,65,45) == Blocks.planks
                    && mc.theWorld.getBlock(38,66,45) == Blocks.glass
                    && mc.theWorld.isAirBlock(39,65,44),"rotated blueprint placement did not sync");
                check(GL11.glGetError() == 0,"blueprint rendering produced an OpenGL error");
            });
            dev.industrialtechnology.blueprint.client.BlueprintClient.send(dev.industrialtechnology.blueprint.BlueprintPackets.LIBRARY, "");
            phase=310;wait=12;return;
        }
        if (phase == 310) {
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.scrollToEnd(mc);
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.select(mc,2);
            phase=311;wait=12;return;
        }
        if (phase == 311) {
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.buildFree(mc);
            phase=312;wait=12;return;
        }
        if (phase == 312) {
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.positionFree(mc);
            phase=313;wait=12;return;
        }
        if (phase == 313) {
            dev.industrialtechnology.blueprint.client.BlueprintClient.send(dev.industrialtechnology.blueprint.BlueprintPackets.FREE_BUILD, "70,74,47,90");
            shot(mc,"builder-blueprint-free-camera.png");
            phase=314;wait=12;return;
        }
        if (phase == 314) {
            check(mc.theWorld.isAirBlock(70,74,47) && mc.renderViewEntity != mc.thePlayer,"Server accepted an out-of-range origin");
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.confirmFree(mc);
            phase=315;wait=15;return;
        }
        if (phase == 315) {
            test("Free camera moves independently within 16 blocks, nudges and rotates the preview, and the native server places it at the confirmed origin", () -> {
                check(mc.theWorld.getBlock(42,68,47) == Blocks.stonebrick
                    && mc.theWorld.getBlock(42,68,48) == Blocks.planks
                    && mc.theWorld.getBlock(42,69,48) == Blocks.glass,"Free-camera placement did not sync");
                check(mc.currentScreen == null && mc.renderViewEntity == mc.thePlayer,"Camera did not restore the player view");
                check(GL11.glGetError() == 0,"Free camera caused an OpenGL error");
            });
            server(() -> {
                EntityPlayerMP player = player();
                WorldServer world = (WorldServer) player.worldObj;
                world.setBlockToAir(38,66,45);
                for (int x = 36; x <= 40; x++) {
                    for (int z = 45; z <= 49; z++) {
                        world.setBlock(x,64,z,Blocks.stone,0,2);
                        if ((x != 36 || z != 45) && (x != 40 || z != 49)) world.setBlock(x,65,z,Blocks.sandstone,0,2);
                    }
                }
                for (int x = 37; x <= 39; x++) for (int z = 46; z <= 48; z++) {
                    world.setBlock(x,66,z,Blocks.stone_brick_stairs, x - 37,2);
                }
                world.setBlock(38,67,47,Blocks.stone_slab,0,2);
                player.setPositionAndUpdate(37.5,65,44.8);
            });
            mc.playerController.sendUseItem(mc.thePlayer,mc.theWorld,mc.thePlayer.getHeldItem());
            phase=32;wait=15;return;
        }
        if (phase == 32) {
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.add(mc,"Step Pyramid",true);
            phase=33;wait=12;return;
        }
        if (phase == 33) {
            check(mc.currentScreen == null,"Base + top did not enter world selection");
            whileSneaking(mc, () -> click(mc,36,64,45));
            whileSneaking(mc, () -> click(mc,40,64,49));
            click(mc,38,67,47);
            look(mc,38.5,65.5,47.5);
            phase=34;wait=15;return;
        }
        if (phase == 34) {
            check(mc.currentScreen == null,"choosing the height saved before review");
            shot(mc,"builder-blueprint-selection.png");
            mc.playerController.sendUseItem(mc.thePlayer,mc.theWorld,mc.thePlayer.getHeldItem());
            phase=35;wait=15;return;
        }
        if (phase == 35) {
            server(() -> dev.industrialtechnology.blueprint.BlueprintNativeChecks.checkGalleryPyramid(player().getUniqueID(), true));
            shot(mc,"builder-blueprint-pyramid-gallery.png");
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.select(mc,3);
            phase=36;wait=12;return;
        }
        if (phase == 36) {
            dev.industrialtechnology.blueprint.client.GuiBlueprint details =
                dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.openDelete(mc);
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.confirmDelete(details, false);
            check(mc.currentScreen == details,"cancelling Delete did not return to the details");
            details = dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.openDelete(mc);
            shot(mc,"builder-blueprint-delete.png");
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.confirmDelete(details, true);
            phase=37;wait=15;return;
        }
        if (phase == 37) {
            server(() -> dev.industrialtechnology.blueprint.BlueprintNativeChecks.checkGalleryPyramid(player().getUniqueID(), false));
            phase=38;wait=12;return;
        }
        if (phase == 38) {
            test("Base + top records the adjacent base corners and center peak, then Delete removes only its saved entry", () -> {
                check(ready && mc.currentScreen instanceof dev.industrialtechnology.blueprint.client.GuiBlueprint,
                    "Delete did not return to the library");
                check(mc.theWorld.getBlock(38,67,47) == Blocks.stone_slab && GL11.glGetError() == 0,
                    "deletion changed the world or preview rendering failed");
            });
            server(() -> dev.industrialtechnology.blueprint.BlueprintNativeChecks.seedGalleryOffer(player().getUniqueID()));
            phase=39;wait=12;return;
        }
        if (phase == 39) {
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.openInbox(mc);
            phase=40;wait=12;return;
        }
        if (phase == 40) {
            check(mc.currentScreen instanceof dev.industrialtechnology.blueprint.client.GuiBlueprintSharing,
                "purple stick Inbox did not open");
            shot(mc,"builder-blueprint-inbox.png");
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.acceptFirst(mc);
            phase=41;wait=15;return;
        }
        if (phase == 41) {
            server(() -> dev.industrialtechnology.blueprint.BlueprintNativeChecks.checkGalleryOfferAccepted(player().getUniqueID()));
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.select(mc,2);
            phase=42;wait=12;return;
        }
        if (phase == 42) {
            dev.industrialtechnology.blueprint.client.BlueprintGuiChecks.openSendCopy(mc);
            phase=43;wait=12;return;
        }
        if (phase == 43) {
            test("The Inbox accepts a friend's snapshot over the network and Send copy opens the recipient picker", () ->
                check(ready && mc.currentScreen instanceof dev.industrialtechnology.blueprint.client.GuiBlueprintSharing,
                    "share menu, inbox, or independent library entry missing"));
            shot(mc,"builder-blueprint-send-picker.png");
            finish(mc);
        }
    }catch(Throwable t){failed++;report.add("FAIL: client fixture :: "+t);t.printStackTrace();finish(mc);}}
}
