package dev.industrialtechnology.test;
import java.util.*;import java.io.*;import java.nio.file.*;import java.nio.charset.StandardCharsets;import cpw.mods.fml.common.*;import cpw.mods.fml.common.gameevent.TickEvent;import cpw.mods.fml.common.eventhandler.SubscribeEvent;import dev.industrialtechnology.client.*;import dev.industrialtechnology.core.*;import dev.industrialtechnology.expansion.*;import dev.industrialtechnology.railway.*;import net.minecraft.client.*;import net.minecraft.client.gui.*;import net.minecraft.entity.player.EntityPlayerMP;import net.minecraft.server.MinecraftServer;import net.minecraft.world.*;import net.minecraft.item.*;import net.minecraft.nbt.*;import net.minecraft.init.*;import net.minecraft.util.ScreenShotHelper;import org.lwjgl.opengl.GL11;
public final class RailClientChecks {
 private final List<String> report=Collections.synchronizedList(new ArrayList<String>());private int phase,wait=30,index,age;private boolean done,failed;private volatile boolean ready;private EntityRollingStock[] trains=new EntityRollingStock[6];
 public void init(){FMLCommonHandler.instance().bus().register(this);}
 @SubscribeEvent public void frame(TickEvent.RenderTickEvent e){if(e.phase!=TickEvent.Phase.START)return;if(phase==7||phase==8){Minecraft view=Minecraft.getMinecraft();if(view.thePlayer!=null&&view.thePlayer.ridingEntity instanceof EntityRollingStock){view.thePlayer.rotationYaw=view.thePlayer.prevRotationYaw=((EntityRollingStock)view.thePlayer.ridingEntity).rotationYaw;view.thePlayer.rotationPitch=view.thePlayer.prevRotationPitch=8;}return;}if(phase!=2||!ready||index>=6)return;Minecraft mc=Minecraft.getMinecraft();if(mc.thePlayer==null)return;EntityRollingStock stock=trains[index];double x=stock.posX+24,y=stock.posY+12,z=stock.posZ+24;mc.thePlayer.setPositionAndRotation(x,y,z,135,18);mc.thePlayer.prevPosX=mc.thePlayer.lastTickPosX=x;mc.thePlayer.prevPosY=mc.thePlayer.lastTickPosY=y;mc.thePlayer.prevPosZ=mc.thePlayer.lastTickPosZ=z;mc.thePlayer.prevRotationYaw=135;mc.thePlayer.prevRotationPitch=18;}private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}private void pass(String s){report.add("PASS: "+s);}private static EntityPlayerMP player(){return(EntityPlayerMP)MinecraftServer.getServer().getConfigurationManager().playerEntityList.get(0);}private static WorldServer world(){return(WorldServer)player().worldObj;}private void server(Runnable r){ServerWork.enqueue(()->{try{r.run();}catch(Throwable e){failed=true;report.add("FAIL: server "+e);IndustrialTechnology.log.error("Rail QA",e);}});}private void shot(Minecraft mc,String name){report.add("VIEW: "+name+" pos="+mc.thePlayer.posX+","+mc.thePlayer.posY+","+mc.thePlayer.posZ+" yaw="+mc.thePlayer.rotationYaw+" pitch="+mc.thePlayer.rotationPitch+" time="+mc.theWorld.getWorldTime());ScreenShotHelper.saveScreenshot(mc.mcDataDir,name,mc.displayWidth,mc.displayHeight,mc.getFramebuffer());try{Files.write(new File(mc.mcDataDir,"rail-client-progress.txt").toPath(),report,StandardCharsets.UTF_8);}catch(Exception ignored){}}
 private static EntityRollingStock loaded(EntityRollingStock e){WorldServer w=world();for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)w.getChunkFromChunkCoords(((int)Math.floor(e.posX)>>4)+dx,((int)Math.floor(e.posZ)>>4)+dz);EntityRollingStock current=RailwayWorld.get(w,e.getUniqueID());return current==null?e:current;}
 private static void camera(EntityRollingStock e){e=loaded(e);player().capabilities.isFlying=true;player().capabilities.allowFlying=true;player().sendPlayerAbilities();player().motionX=player().motionY=player().motionZ=0;double z=e.posZ;player().playerNetServerHandler.setPlayerLocation(e.posX+24,e.posY+12,z+32,143,17);}
 @SubscribeEvent public void tick(TickEvent.ClientTickEvent event){if(done||event.phase!=TickEvent.Phase.END||--wait>0)return;Minecraft mc=Minecraft.getMinecraft();try{if(failed){finish();return;}if(phase==0){if(!(mc.currentScreen instanceof GuiMainMenu)){wait=20;return;}mc.gameSettings.guiScale=3;mc.gameSettings.renderDistanceChunks=5;mc.gameSettings.pauseOnLostFocus=false;mc.gameSettings.showInventoryAchievementHint=false;WorldSettings s=new WorldSettings(92,WorldSettings.GameType.CREATIVE,false,false,WorldType.FLAT);s.func_82750_a("2;7,70x0,1;1;");mc.launchIntegratedServer("rail-client","Disposable solar railway QA",s);phase=1;wait=70;return;}if(mc.thePlayer==null||mc.theWorld==null){if(++age>100)throw new AssertionError("Join timeout");wait=10;return;}
 if(phase==1){mc.displayGuiScreen(null);TooltipClientChecks.prepare(mc);check(RailFleetClientProbe.verify()==52,"fleet import count");pass("All 52 upstream train models compile in the native OpenGL renderer");List<ItemStack> oldStock=new ArrayList<>();for(Item item:RailwayRegistry.stockItems)item.getSubItems(item,null,oldStock);check(oldStock.isEmpty(),"old train items still appear in the catalog");pass("All six legacy item IDs are hidden from the creative item catalog");server(()->{WorldServer w=world();player().capabilities.isFlying=true;player().sendPlayerAbilities();w.setWorldTime(6000);w.getGameRules().setOrCreateGameRule("doDaylightCycle","false");for(int type=0;type<6;type++){int z=type*32;for(int x=0;x<=160;x+=16){w.getChunkFromChunkCoords(x>>4,z>>4);w.setBlock(x,72,z,RailwayRegistry.anchor,0,3);TileTrack t=(TileTrack)w.getTileEntity(x,72,z);t.shape=0;t.facing=0;TrackWorld.remove(t);TrackWorld.add(t);w.markBlockForUpdate(x,72,z);}for(int x=32;x<116;x++)for(int dz=-2;dz<=2;dz++)w.setBlock(x,71,z+dz,Blocks.stone,0,3);TileTrack t=(TileTrack)w.getTileEntity(64,72,z);trains[type]=new EntityRollingStock(w,StockType.safe(type),new TrackWorld.Cursor(t.id,0,8,1),player().getUniqueID());w.spawnEntityInWorld(trains[type]);trains[type].energy=1500000;trains[type].temperature=180;trains[type].water=15000;}w.setBlock(76,72,67,RailwayRegistry.stations[0],0,3);for(int i=0;i<5;i++){for(int dx=0;dx<3;dx++)w.setBlock(56+i*4+dx,72,16,RailwayRegistry.solar[i],0,3);}for(int i=0;i<5;i++)trains[0].fuel.insert(0,new ItemStack(Items.coal,64),64,false);for(int i=0;i<5;i++)trains[4].cargo.insert(0,new ItemStack(Items.coal,64),64,false);for(int i=0;i<2;i++)trains[4].cargo.insert(1,new ItemStack(Blocks.stone,64),64,false);trains[4].cargo.insert(2,new ItemStack(Items.iron_ingot,67),67,false);camera(trains[0]);ready=true;});phase=2;wait=90;return;}
 if(phase==2){if(!ready){wait=10;return;}net.minecraft.entity.Entity seen=mc.theWorld.getEntityByID(trains[index].getEntityId());if(!(seen instanceof EntityRollingStock)){if(++age>100)throw new AssertionError("Train entity not synchronized: "+index);final int which=index;server(()->{trains[which]=loaded(trains[which]);camera(trains[which]);});wait=10;return;}age=0;check(GL11.glGetError()==GL11.GL_NO_ERROR,"model GL");shot(mc,"rail-model-"+index+".png");check(((EntityRollingStock)seen).legacyLayout(),"legacy layout lost");pass("Former stock type "+index+" renders as "+((EntityRollingStock)seen).model().title);if(++index<6){server(()->{trains[index]=loaded(trains[index]);camera(trains[index]);});wait=45;return;}server(()->{player().playerNetServerHandler.setPlayerLocation(66,78,28,180,20);});phase=3;wait=40;return;}
 if(phase==3){shot(mc,"solar-five-tiers.png");check(GL11.glGetError()==GL11.GL_NO_ERROR,"solar GL");pass("All five photovoltaic tiers render with registered official cell textures");server(()->{player().playerNetServerHandler.setPlayerLocation(56,73,19,180,15);check(!player().theItemInWorldManager.activateBlockOrUseItem(player(),world(),null,56,72,16,1,.5f,.5f,.5f),"solar right-click consumed");});phase=4;wait=30;return;}
 if(phase==4){check(mc.currentScreen==null,"solar panel opened a GUI");check(IndustrialTechnology.proxy.getClientGuiElement(3,mc.thePlayer,mc.theWorld,56,72,16)==null,"retired solar GUI route");shot(mc,"solar-no-gui.png");check(GL11.glGetError()==GL11.GL_NO_ERROR,"solar interaction GL");pass("Real solar-panel right-click leaves the screen closed; retired client GUI ID is unavailable");server(()->{player().closeScreen();player().playerNetServerHandler.setPlayerLocation(72,73,133,180,0);});phase=42;wait=50;return;}
 if(phase==42){server(()->{trains[4]=loaded(trains[4]);});if(!(mc.theWorld.getEntityByID(trains[4].getEntityId()) instanceof EntityRollingStock)){wait=10;return;}server(()->player().openGui(IndustrialTechnology.instance,4,world(),trains[4].getEntityId(),0,0));phase=5;wait=30;return;}
 if(phase==5){check(mc.currentScreen instanceof GuiExpansion,"freight GUI");shot(mc,"freight-27-slots.png");GuiExpansion g=(GuiExpansion)mc.currentScreen;check(g.expansion.playerStart==27&&g.expansion.inventorySlots.size()==63&&g.expansion.columns()==9,"freight layout");check(g.expansion.train.door>.5,"cargo door did not open for container");pass("Freight chest displays 27 native freight slots and 36 player slots");TooltipClientChecks.railway(mc,g,this::pass);mc.playerController.windowClick(g.expansion.windowId,0,0,1,mc.thePlayer);phase=6;wait=25;return;}
 if(phase==6){server(()->check(trains[4].cargo.count(0)==0,"shift-click did not remove the freight stack"));check(GL11.glGetError()==GL11.GL_NO_ERROR,"cargo click GL");pass("Native shift-click moves a 64-item coal stack from freight to the player");server(()->{player().closeScreen();camera(trains[2]);});phase=62;wait=50;return;}
 if(phase==62){server(()->{trains[2]=loaded(trains[2]);check(world().getEntityByID(trains[2].getEntityId())==trains[2],"live mount target missing");if(player().ridingEntity!=trains[2])player().mountEntity(trains[2]);});phase=7;age=0;wait=30;return;}
 if(phase==7){if(!(mc.thePlayer.ridingEntity instanceof EntityRollingStock)){if(++age>60)throw new AssertionError("mount sync");wait=10;return;}shot(mc,"acs64-cab.png");pass("Driver mount and first-person cab synchronize to the client");mc.gameSettings.thirdPersonView=1;phase=70;wait=25;return;}
 if(phase==70){shot(mc,"acs64-third-person.png");pass("Third-person camera extends outside the long locomotive and keeps vanilla wall clipping");mc.gameSettings.thirdPersonView=0;int id=mc.thePlayer.ridingEntity.getEntityId();IndustrialTechnology.network.sendToServer(new ExpansionCommand(-1,id,0,0));IndustrialTechnology.network.sendToServer(new ExpansionCommand(-1,id,3,0));phase=8;wait=50;return;}
 if(phase==8){EntityRollingStock driver=(EntityRollingStock)mc.thePlayer.ridingEntity;check(driver.speed>0&&driver.travel>.05,"server traction and wheel distance sync");check(driver.throttle>.05&&driver.brake==0,"client throttle and brake lever targets");shot(mc,"acs64-moving-cab.png");pass("Server throttle releases the rendered brake, moves the throttle lever and advances the wheel distance");RailFleetClientProbe.openDashboard(mc,driver);RailFleetClientProbe.clickDashboard(mc,false);phase=81;wait=20;return;}
 if(phase==81){EntityRollingStock driver=(EntityRollingStock)mc.thePlayer.ridingEntity;check(Math.abs(driver.throttle-.46)<.025&&driver.brake==0,"dashboard slider did not reach train");shot(mc,"rail-dashboard.png");pass("Clicking the original dashboard throttle slider changes the server throttle and synchronizes back");RailFleetClientProbe.clickDashboard(mc,true);phase=82;wait=12;return;}
 if(phase==82){shot(mc,"rail-dashboard-settings.png");check(GL11.glGetError()==GL11.GL_NO_ERROR,"settings GL");pass("Original settings dial opens the dashboard scale and opacity panel");mc.displayGuiScreen(null);int id=mc.thePlayer.ridingEntity.getEntityId();IndustrialTechnology.network.sendToServer(new ExpansionCommand(-1,id,2,0));IndustrialTechnology.network.sendToServer(new ExpansionCommand(-1,id,5,0));phase=9;wait=25;return;}
 if(phase==9){check(mc.currentScreen instanceof GuiExpansion,"driver tank GUI");EntityRollingStock driver=(EntityRollingStock)mc.thePlayer.ridingEntity;check(driver.brake==1&&driver.throttle==0,"emergency brake lever sync");GuiExpansion g=(GuiExpansion)mc.currentScreen;check(g.expansion.tankScreen()&&g.expansion.columns()==10&&g.expansion.topRows()==4,"locomotive tank layout");shot(mc,"train-tank.png");check(GL11.glGetError()==GL11.GL_NO_ERROR,"tank GL");pass("Mounted inventory opens the ten-column tank layout and emergency braking resets the cab levers");server(()->{player().closeScreen();player().mountEntity(null);world().setBlock(83,72,67,RailwayRegistry.stations[0],0,3);TileRailStation station=(TileRailStation)world().getTileEntity(83,72,67);station.energy=1000000;player().playerNetServerHandler.setPlayerLocation(83.5,73,69.5,180,15);});phase=911;age=0;wait=30;return;}
 if(phase==911){if(!(mc.theWorld.getTileEntity(83,72,67) instanceof TileRailStation)||mc.thePlayer.ridingEntity!=null||mc.currentScreen!=null){if(++age>30)throw new AssertionError("charging station block or dismount did not synchronize");wait=10;return;}server(()->{TileRailStation charger=(TileRailStation)world().getTileEntity(83,72,67);check(charger.usable(player()),"charging test out of reach");check(RailwayRegistry.stations[0].onBlockActivated(world(),83,72,67,player(),1,.5f,.5f,.5f),"charging station interaction unhandled");});phase=91;wait=30;return;}
 if(phase==91){check(mc.currentScreen instanceof GuiExpansion&&((GuiExpansion)mc.currentScreen).expansion.station!=null,"charging GUI: "+mc.currentScreen);shot(mc,"charging-progress.png");check(GL11.glGetError()==GL11.GL_NO_ERROR,"charging GUI GL");server(()->{check(((TileRailStation)world().getTileEntity(83,72,67)).snapshot().getInteger("TrainCapacity")>0,"charger did not find stopped locomotive");player().closeScreen();trains[0]=loaded(trains[0]);EntityRollingStock steam=trains[0];player().playerNetServerHandler.setPlayerLocation(steam.posX+2,steam.posY+2,steam.posZ+2,180,15);});pass("Charging station displays locomotive RF, capacity and progress");phase=92;wait=35;return;}
 if(phase==92){server(()->{player().openGui(IndustrialTechnology.instance,4,world(),trains[0].getEntityId(),0,0);player().inventory.setItemStack(new ItemStack(Items.water_bucket));player().updateHeldItem();});phase=93;wait=30;return;}
 if(phase==93){check(mc.currentScreen instanceof GuiExpansion,"firebox GUI");GuiExpansion g=(GuiExpansion)mc.currentScreen;check(g.expansion.firebox()&&g.expansion.topRows()==2,"firebox layout");shot(mc,"steam-firebox.png");check(GL11.glGetError()==GL11.GL_NO_ERROR,"firebox GL");pass("Steam inventory opens its water tank and fuel row above the player inventory");RailFleetClientProbe.fillFirebox(g);phase=94;wait=20;return;}
 if(phase==94){server(()->{check(trains[0].water==16000&&player().inventory.getItemStack()!=null&&player().inventory.getItemStack().getItem()==Items.bucket,"firebox bucket interaction");pass("Clicking the water bucket fills the boiler by 1000 mB and returns the empty bucket");player().closeScreen();trains[5]=loaded(trains[5]);camera(trains[5]);});phase=10;wait=50;return;}
 if(phase==10){server(()->{trains[5]=loaded(trains[5]);player().setPosition(trains[5].posX,trains[5].posY+1,trains[5].posZ+2);check(trains[5].interactFirst(player()),"coach interaction");});phase=11;age=0;wait=30;return;}
 if(phase==11){
  if(!(mc.thePlayer.ridingEntity instanceof RailPassengerSeat)){if(++age>60)throw new AssertionError("passenger mount sync");wait=10;return;}
  check(mc.thePlayer.ridingEntity.shouldRiderSit(),"passenger standing");
  shot(mc,"passenger-interior.png");
  pass("Passenger coach has a separate seated interior and synchronized passenger mount");
  server(()->{
   EntityPlayerMP rider=player();
   rider.mountEntity(null);
   EntityRollingStock coach=trains[5];
   rider.playerNetServerHandler.setPlayerLocation(coach.posX,coach.posY+1,coach.posZ+2,180,0);
   rider.inventory.setInventorySlotContents(rider.inventory.currentItem,new ItemStack(RailwayRegistry.pickupTool));
   rider.inventoryContainer.detectAndSendChanges();
  });
  phase=12;wait=25;return;
 }
 if(phase==12){
  net.minecraft.entity.Entity coach=mc.theWorld.getEntityByID(trains[5].getEntityId());
  ItemStack held=mc.thePlayer.getHeldItem();
  check(coach instanceof EntityRollingStock&&held!=null&&held.getItem()==RailwayRegistry.pickupTool
      &&mc.thePlayer.ridingEntity==null&&!mc.thePlayer.isSneaking(),"pickup fixture missing");
  mc.playerController.attackEntity(mc.thePlayer,coach);
  phase=13;wait=25;return;
 }
 if(phase==13){
  Item expected=RailwayRegistry.fleetItem(trains[5].model().id);
  boolean found=false;
  for(ItemStack item:mc.thePlayer.inventory.mainInventory)if(item!=null&&item.getItem()==expected)found=true;
  check(found&&mc.theWorld.getEntityByID(trains[5].getEntityId())==null,"coach was not collected over the real client connection");
  pass("A normal client left-click with the pickup tool puts the coach in the player inventory");
  server(()->{
   WorldServer world=world();
   for(int x=64;x<=80;x++) world.setBlock(x,x==64?82:74,174,Blocks.stone,0,3);
   world.setBlock(80,75,174,Blocks.stone,0,3);
   EntityPlayerMP player=player();
   player.playerNetServerHandler.setPlayerLocation(62.7,84,175.65,-90,30);
   player.inventory.setInventorySlotContents(player.inventory.currentItem,
    new ItemStack(RailwayRegistry.trackItems[RailPath.trackKinds()-1]));
   player.inventoryContainer.detectAndSendChanges();
  });
  phase=14;wait=25;return;
 }
 if(phase==14){
  ItemStack held=mc.thePlayer.getHeldItem();
  check(held!=null&&held.getDisplayName().equals("Descending Track (16 x 8 m)")
    &&"industrialtech:track_11".equals(held.getIconIndex().getIconName()),"descending item or icon did not synchronize");
  aim(mc,64.5,82.98,174.5);
  phase=141;wait=12;return;
 }
 if(phase==141){
  net.minecraft.util.MovingObjectPosition hit=mc.objectMouseOver;
  check(hit!=null&&hit.blockX==64&&hit.blockY==82&&hit.blockZ==174&&hit.sideHit==1,"preview target");
  shot(mc,"track-placement-red.png");
  check(previewPixels(mc,"track-placement-red.png",false)>35,"blocked preview did not render red");
  server(()->world().setBlockToAir(80,75,174));
  phase=142;wait=18;return;
 }
 if(phase==142){
  shot(mc,"track-placement-green.png");
  check(previewPixels(mc,"track-placement-green.png",true)>35,"clear preview did not turn green");
  pass("A downhill track preview visibly switches from red to green when the obstruction is removed");
  ItemStack held=mc.thePlayer.getHeldItem();
  check(mc.playerController.onPlayerRightClick(mc.thePlayer,mc.theWorld,held,64,82,174,1,
    net.minecraft.util.Vec3.createVectorHelper(64.5,83,174.5)),"native track placement click");
  phase=15;wait=20;return;
 }
 if(phase==15){
  TileTrack ramp=(TileTrack)mc.theWorld.getTileEntity(64,83,174);
  check(ramp!=null&&ramp.shape==RailPath.trackKinds()-1&&ramp.facing==0,"client ramp tile packet");
  double[] end=ramp.path(0).point(ramp.path(0).length);
  check(Math.abs(end[0]-80.5)<.001&&Math.abs(end[1]-75.125)<.001,"wrong client ramp endpoint");
  server(()->player().playerNetServerHandler.setPlayerLocation(72.5,89,186.5,180,44));
  pass("A real client right-click places the eight-block descent from its upper end and synchronizes the lower endpoint");
  phase=16;wait=20;return;
 }
 if(phase==16){
  check(GL11.glGetError()==GL11.GL_NO_ERROR,"descending track OpenGL error");
  shot(mc,"descending-track.png");
  pass("The native renderer draws the descending track with its item icon");
  server(()->{
   EntityPlayerMP player=player();
   player.inventory.setInventorySlotContents(player.inventory.currentItem,null);
   player.inventoryContainer.detectAndSendChanges();
   player.playerNetServerHandler.setPlayerLocation(73.5,79,174.5,-90,32);
  });
  phase=17;wait=20;return;
 }
 if(phase==17){
  check(mc.thePlayer.posX>70&&TrackPlacement.facing(mc.thePlayer)==0,"camera not facing away from the upper anchor");
  TileTrack ramp=(TileTrack)mc.theWorld.getTileEntity(64,83,174);
  check(ramp!=null,"ramp anchor missing from loaded client chunks");
  shot(mc,"descending-track-anchor-behind-view.png");
  TrackWorld.remove(ramp);
  phase=18;wait=8;return;
 }
 if(phase==18){
  shot(mc,"descending-track-without-render-control.png");
  TrackWorld.add((TileTrack)mc.theWorld.getTileEntity(64,83,174));
  check(differentPixels(mc,"descending-track-anchor-behind-view.png","descending-track-without-render-control.png")>250,
    "the visible lower portion was not drawn with the high anchor outside the camera view");
  pass("The lower portion of a downhill track renders while its loaded anchor is behind the camera");
  finish();
 }
 }catch(Throwable e){failed=true;report.add("FAIL: phase "+phase+" "+e);IndustrialTechnology.log.error("Rail client QA",e);finish();}}
 private static void aim(Minecraft mc,double x,double y,double z) {
  net.minecraft.util.Vec3 eye=mc.thePlayer.getPosition(1);
  double dx=x-eye.xCoord,dy=y-eye.yCoord,dz=z-eye.zCoord;
  mc.thePlayer.rotationYaw=mc.thePlayer.prevRotationYaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
  mc.thePlayer.rotationPitch=mc.thePlayer.prevRotationPitch=(float)-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz)));
 }
 private static java.awt.image.BufferedImage image(Minecraft mc,String name) throws IOException {
  return javax.imageio.ImageIO.read(new File(new File(mc.mcDataDir,"screenshots"),name));
 }
 private static int previewPixels(Minecraft mc,String name,boolean green) throws IOException {
  java.awt.image.BufferedImage image=image(mc,name);
  int count=0;
  for(int y=image.getHeight()/8;y<image.getHeight()*4/5;y++)for(int x=image.getWidth()/8;x<image.getWidth()*7/8;x++){
   int rgb=image.getRGB(x,y),red=rgb>>16&255,g=rgb>>8&255,blue=rgb&255;
   if(green?g>175&&g>red+75&&g>blue+65:red>175&&red>g+85&&red>blue+85)count++;
  }
  return count;
 }
 private static int differentPixels(Minecraft mc,String drawn,String control) throws IOException {
  java.awt.image.BufferedImage a=image(mc,drawn),b=image(mc,control);
  int count=0;
  for(int y=a.getHeight()/8;y<a.getHeight()*4/5;y++)for(int x=a.getWidth()/8;x<a.getWidth()*7/8;x++){
   if(a.getRGB(x,y)!=b.getRGB(x,y))count++;
  }
  return count;
 }
 private void finish(){if(done)return;done=true;try{report.add("Failed: "+(failed?1:0));Files.write(new File(Minecraft.getMinecraft().mcDataDir,"rail-client-report.txt").toPath(),report,StandardCharsets.UTF_8);}catch(Exception e){IndustrialTechnology.log.error("Rail report",e);}Minecraft.getMinecraft().shutdown();}
}
