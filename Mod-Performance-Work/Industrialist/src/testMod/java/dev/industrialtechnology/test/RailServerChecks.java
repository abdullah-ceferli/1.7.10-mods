package dev.industrialtechnology.test;
import java.util.*;import java.io.*;import java.nio.file.*;import java.nio.charset.StandardCharsets;import cpw.mods.fml.common.*;import cpw.mods.fml.common.event.*;import cpw.mods.fml.common.eventhandler.SubscribeEvent;import cpw.mods.fml.common.gameevent.TickEvent;import net.minecraft.server.MinecraftServer;import net.minecraft.world.*;import net.minecraft.nbt.*;import net.minecraft.item.*;import net.minecraft.init.*;import net.minecraft.entity.*;import net.minecraftforge.common.util.*;import dev.industrialtechnology.core.*;import dev.industrialtechnology.railway.*;import dev.industrialtechnology.solar.*;import dev.industrialtechnology.capacitor.*;import dev.industrialtechnology.expansion.*;
@Mod(modid="industrialtech_rail_checks",name="Disposable solar railway checks",version="1",dependencies="required-after:industrialtech")
public final class RailServerChecks {
 private static final int DOWNHILL_Z = 12;
 private static final int HIGH_RAIL_Y = 78, LOW_RAIL_Y = 70;
 private static final int STEEPEST = RailPath.trackKinds() - 1;
 private static final int SAVED_FREIGHT_SLOT = 12;
 private EntityRollingStock downhillEngine;
 private EntityRollingStock fedEngine;
 private dev.industrialtechnology.blueprint.BlueprintNativeChecks blueprints;
 private dev.industrialtechnology.blueprint.BlueprintLargeChecks largeBlueprints;
 private boolean downhillBraking, downhillBrakePassed;
 private int downhillHoldTicks;
 private double downhillParkX, downhillParkY;
 private final List<String> report=new ArrayList<>();private int ticks,stage,failed;private WorldServer w;private EntityRollingStock engine,wagon,steam;private EntityRollingStock second,third,unloadWagon;private net.minecraft.inventory.IInventory unloadChest;private TileRailStation unloadStation;private TileSolar solar;private TileCapacitorBank bank;private TileRailStation charge,loader,unloader;private double begin;private int initialEnergy;private dev.industrialtechnology.quarry.TileQuarry quarry;private long minedAt;
 @Mod.EventHandler public void init(FMLInitializationEvent e){if(Boolean.getBoolean("industrialtech.railTest"))FMLCommonHandler.instance().bus().register(this);}
 private void test(String name,Runnable code){try{code.run();report.add("PASS: "+name);}catch(Throwable e){failed++;report.add("FAIL: "+name+" :: "+e);IndustrialTechnology.log.error(name,e);}}private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 private TileTrack track(int x,int z,int f,int shape){w.getChunkFromChunkCoords(x>>4,z>>4);w.setBlock(x,70,z,RailwayRegistry.anchor,0,3);TileTrack t=(TileTrack)w.getTileEntity(x,70,z);t.facing=f;t.shape=shape;t.markDirty();TrackWorld.remove(t);TrackWorld.add(t);return t;}
 private TileSolar solar(int x,int z,int tier){w.getChunkFromChunkCoords(x>>4,z>>4);w.setBlock(x,80,z,RailwayRegistry.solar[tier],0,3);return(TileSolar)w.getTileEntity(x,80,z);}
 private TileRailStation station(int x,int y,int z,int type){w.setBlock(x,y,z,RailwayRegistry.stations[type],0,3);return(TileRailStation)w.getTileEntity(x,y,z);}
 @SubscribeEvent public void tick(TickEvent.ServerTickEvent event){if(event.phase!=TickEvent.Phase.END||!MinecraftServer.getServer().isDedicatedServer())return;if(++ticks<80&&stage==0)return;try{w=MinecraftServer.getServer().worldServerForDimension(0);if(stage==0){if(Boolean.getBoolean("industrialtech.blueprintSecondWorld")){finishSecondWorld();stage=99;return;}if(new File("rail-phase1.done").exists()){restart();finish(true);stage=99;return;}setup();stage=1;ticks=0;return;}if(stage==1){w.setWorldTime(6000);if(largeBlueprints!=null)largeBlueprints.tick();testDownhillBrakes();if(ticks==25){test("Four Ultimate photovoltaic cells generate 20480 RF/t and feed the actual bank",()->check(solar.network().members.size()==4&&solar.network().generation==20480&&bank.network().ledger.stored()>300000,"generation/bank "+bank.network().ledger.stored()+" members="+solar.network().members.size()+" gen="+solar.network().generation+" t="+w.getWorldTime()+" rain="+w.isRaining()));test("Rail cargo loader and unloader transfer ordinary stacks without overflow",()->{check(wagon.cargo.total()>0,"not loaded");check(loader.transferred>0,"loader inactive");check(unloadStation.transferred==47&&unloadWagon.cargo.total()==0,"unloader inactive");int count=0;for(int i=0;i<unloadChest.getSizeInventory();i++){ItemStack s=unloadChest.getStackInSlot(i);if(s!=null){check(s.stackSize<=s.getMaxStackSize(),"invalid ordinary output stack");count+=s.stackSize;}}check(count==47,"unloader-to-chest transaction "+count);check(loader.getStackInSlot(0)==null||loader.getStackInSlot(0).stackSize<=64,"oversized stack");});test("Station charges an actual electric locomotive with shared RF budget",()->check(engine.energy>0&&charge.transferred>0&&charge.snapshot().getInteger("TrainCapacity")==engine.capacity()&&charge.snapshot().getInteger("TrainRF")==engine.energy,"no charge/progress"));unloader=station(55,70,-3,2);engine.throttle=1;engine.brake=0;engine.energy=4000000;begin=engine.posX;initialEnergy=engine.energy;}
  if(ticks==150){test("Active entity tickets cover the whole consist and each loaded rail anchor",()->{com.google.common.collect.ImmutableSetMultimap<net.minecraft.world.ChunkCoordIntPair,net.minecraftforge.common.ForgeChunkManager.Ticket> chunks=net.minecraftforge.common.ForgeChunkManager.getPersistentChunksFor(w);for(EntityRollingStock e:engine.consist()){check(chunks.containsKey(new net.minecraft.world.ChunkCoordIntPair(((int)Math.floor(e.posX))>>4,((int)Math.floor(e.posZ))>>4)),"vehicle not forced");TileTrack t=TrackWorld.get(w,e.rail.track);check(t!=null&&chunks.containsKey(new net.minecraft.world.ChunkCoordIntPair(t.xCoord>>4,t.zCoord>>4)),"rail anchor not forced");}});test("Actual electric engine accelerates along track and consumes real RF",()->check(engine.posX>begin+5&&engine.speed>0&&engine.energy<initialEnergy,"motion "+engine.posX+" "+begin+" "+engine.status));test("Steam burns stored coal and builds real boiler heat",()->check(steam.fuel.count(0)<300&&steam.temperature>50&&steam.burn>0,"boiler"));engine.throttle=0;engine.brake=1;}
  if(ticks==450){test("Real optional mod cable routes charge electric trains from solar",()->RailPipeChecks.verify(s->report.add("PASS: "+s)));test("A connected wagon follows the engine by its own rail cursor",()->check(engine.rear.equals(wagon.getUniqueID())&&wagon.front.equals(engine.getUniqueID())&&Math.abs((engine.posX-wagon.posX)-16.8)<.05,"spacing"));test("Brakes stop the train without deleting cargo",()->check(engine.speed<.001,"braking"));steam.brake=0;setupQuarry();stage=2;ticks=0;}}if(stage==2){w.setWorldTime(6000);if(largeBlueprints!=null)largeBlueprints.tick();if(ticks==30)minedAt=quarry.mined;if(ticks==130){test("Warmed steam locomotive moves using pressure and consumes water",()->check(steam.posX>60&&steam.water<30000,"steam motion "+steam.posX+" "+steam.status));test("Real solar array -> capacitor -> Quarry sustains 100 blocks/second at 20 TPS",()->check(quarry.mined-minedAt==500,"mined="+(quarry.mined-minedAt)));quarry.toggleEnabled();}if(ticks>=130&&(largeBlueprints.finished()||ticks==1900)){persist();finish(false);stage=99;}}}catch(Throwable e){test("Harness setup",()->{throw new RuntimeException(e);});finish(false);stage=99;}}
 private void verifyCoach(String id, int capacity) {
  TileTrack section = (TileTrack) w.getTileEntity(64, 70, 32);
  EntityRollingStock coach = new EntityRollingStock(w, StockType.PASSENGER,
       new TrackWorld.Cursor(section.id, 0, 8, 1), null);
  NBTTagCompound data = new NBTTagCompound();
  coach.writeToNBT(data);
  data.setString("RailModel", id);
  data.setBoolean("LegacyRailSpacing", false);
  coach.readFromNBT(data);
  coach.pose();
  check(coach.model().seatCount() == capacity && w.spawnEntityInWorld(coach), "cannot place " + id);
  List<FakePlayer> riders = new ArrayList<>();
  Set<Entity> seats = new HashSet<>();
  try {
   for (int i = 0; i <= capacity; i++) {
    FakePlayer rider = new FakePlayer(w, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Rider" + i));
    rider.playerNetServerHandler = new net.minecraft.network.NetHandlerPlayServer(
          MinecraftServer.getServer(), new net.minecraft.network.NetworkManager(false), rider) {
     @Override public void sendPacket(net.minecraft.network.Packet packet) {}
    };
    rider.setPosition(coach.posX, coach.posY + 1, coach.posZ + 2);
    riders.add(rider);
    check(coach.interactFirst(rider), "coach refused interaction");
    if (i < capacity) {
     check(rider.ridingEntity instanceof RailPassengerSeat && seats.add(rider.ridingEntity), "missing chair " + i);
    } else check(rider.ridingEntity == null, "boarded a full coach");
   }
   FakePlayer first = riders.get(0);
   double x = first.posX, z = first.posZ;
   check(coach.rail.move(w, 3), "coach could not follow rail");
   coach.pose();
   check(Math.abs(Math.hypot(first.posX - x, first.posZ - z) - 3) < .01, "chair did not follow moving coach");
   first.mountEntity(null);
   FakePlayer extra = riders.get(capacity);
   extra.setPosition(coach.posX, coach.posY + 1, coach.posZ + 2);
   coach.interactFirst(extra);
   check(extra.ridingEntity instanceof RailPassengerSeat, "released chair could not be reused");
   NBTTagCompound savedMount = new NBTTagCompound();
   check(!extra.ridingEntity.writeMountToNBT(savedMount), "temporary seat leaked into player save");
   first.inventory.setInventorySlotContents(0, new ItemStack(RailwayRegistry.pickupTool));
   check(!coach.attackEntityFrom(net.minecraft.util.DamageSource.causePlayerDamage(first), 1) && !coach.isDead,
        "pickup tool collected a coach that still had passengers");
  } finally {
   coach.setDead();
  }
  for (FakePlayer rider : riders) check(rider.ridingEntity == null, "coach removal left a rider mounted");
 }
 private void downhill() {
  // The dedicated instance has no connected player to load the engine's vanilla tick radius.
  for (int x = -2; x < 0; x++) for (int z = -2; z <= 3; z++) w.getChunkFromChunkCoords(x, z);
  FakePlayer player = new FakePlayer(w, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "RailGradeQA")) {
   @Override public void addChatMessage(net.minecraft.util.IChatComponent message) {}
  };
  player.rotationYaw = -90;
  Item rising = RailwayRegistry.trackItems[RailPath.RISING];
  Item descending = RailwayRegistry.trackItems[RailPath.DESCENDING];
  test("All descending grades craft and convert back one-to-one in the native crafting grid", () -> {
   net.minecraft.inventory.InventoryCrafting grid = new net.minecraft.inventory.InventoryCrafting(
    new net.minecraft.inventory.Container() {
     @Override public boolean canInteractWith(net.minecraft.entity.player.EntityPlayer p) { return true; }
    }, 3, 3);
   grid.setInventorySlotContents(0, new ItemStack(rising));
   ItemStack made = net.minecraft.item.crafting.CraftingManager.getInstance().findMatchingRecipe(grid, w);
   check(made != null && made.getItem() == descending && made.stackSize == 1, "downhill conversion");
   grid.setInventorySlotContents(0, made);
   ItemStack converted = net.minecraft.item.crafting.CraftingManager.getInstance().findMatchingRecipe(grid, w);
   check(converted != null && converted.getItem() == rising && converted.stackSize == 1, "uphill conversion");
   for (int shape = RailPath.DESCENDING + 1; shape < RailPath.trackKinds(); shape++) {
    grid.setInventorySlotContents(0, new ItemStack(descending));
    for (int i = 1; i < -RailPath.elevationChange(shape); i++) grid.setInventorySlotContents(i, new ItemStack(Items.stick));
    ItemStack steep = net.minecraft.item.crafting.CraftingManager.getInstance().findMatchingRecipe(grid, w);
    check(steep != null && steep.getItem() == RailwayRegistry.trackItems[shape] && steep.stackSize == 1, "steep recipe " + shape);
    for (int i = 1; i < 9; i++) grid.setInventorySlotContents(i, null);
    grid.setInventorySlotContents(0, steep);
    ItemStack basic = net.minecraft.item.crafting.CraftingManager.getInstance().findMatchingRecipe(grid, w);
    check(basic != null && basic.getItem() == descending && basic.stackSize == 1, "basic recipe " + shape);
   }
  });
  test("An eight-block descent places on the upper ground, rejects a blocked low end and connects both levels", () -> {
   Item flat = RailwayRegistry.trackItems[0];
   Item steep = RailwayRegistry.trackItems[STEEPEST];
   for (int x = 0; x <= 64; x++) w.setBlock(x, (x <= 16 ? HIGH_RAIL_Y : LOW_RAIL_Y)-1, DOWNHILL_Z, Blocks.stone);
   check(new ItemStack(flat).tryPlaceItemIntoWorld(player, w, 0, HIGH_RAIL_Y-1, DOWNHILL_Z, 1, .5F, 1, .5F),
    "upper track placement");
   ItemStack ramp = new ItemStack(steep);
   w.setBlock(32, LOW_RAIL_Y, DOWNHILL_Z, Blocks.stone);
   check(!ramp.tryPlaceItemIntoWorld(player, w, 16, HIGH_RAIL_Y-1, DOWNHILL_Z, 1, .5F, 1, .5F)
    && ramp.stackSize == 1, "blocked low end spent a track");
   w.setBlockToAir(32, LOW_RAIL_Y, DOWNHILL_Z);
   check(ramp.tryPlaceItemIntoWorld(player, w, 16, HIGH_RAIL_Y-1, DOWNHILL_Z, 1, .5F, 1, .5F)
    && ramp.stackSize == 0, "downhill placement or Survival cost");
   check(new ItemStack(flat).tryPlaceItemIntoWorld(player, w, 32, LOW_RAIL_Y-1, DOWNHILL_Z, 1, .5F, 1, .5F),
    "lower track placement");
   check(new ItemStack(flat).tryPlaceItemIntoWorld(player, w, 48, LOW_RAIL_Y-1, DOWNHILL_Z, 1, .5F, 1, .5F),
    "lower runway placement");
   TileTrack rampTile = (TileTrack) w.getTileEntity(16, HIGH_RAIL_Y, DOWNHILL_Z);
   check(rampTile.shape == STEEPEST && !rampTile.station && rampTile.facing == 0, "wrong ramp type");
   check(RailwayRegistry.anchor.getItemDropped(w.getBlockMetadata(16, HIGH_RAIL_Y, DOWNHILL_Z), w.rand, 0) == steep,
    "ramp drops the wrong item");
   TileTrack upper = (TileTrack) w.getTileEntity(0, HIGH_RAIL_Y, DOWNHILL_Z);
   verifyDownhillJoins(upper, rampTile);
   downhillEngine = new EntityRollingStock(w, StockType.INDUSTRIAL,
    new TrackWorld.Cursor(upper.id, 0, 14, 1), null);
   NBTTagCompound engineData = new NBTTagCompound();
   downhillEngine.writeToNBT(engineData);
   engineData.setString("RailModel", "ge_c44_9cw");
   engineData.setBoolean("LegacyRailSpacing", false);
   downhillEngine.readFromNBT(engineData);
   check("ge_c44_9cw".equals(downhillEngine.model().id), "American Dash 9 model fixture");
   downhillEngine.energy = 1000000;
   downhillEngine.brake = 0;
   downhillEngine.throttle = 1;
   check(w.spawnEntityInWorld(downhillEngine), "locomotive spawn");
   check(downhillEngine.tickets.update(downhillEngine.consist()), "downhill train chunk tickets");
  });
 }

 private void verifyDownhillJoins(TileTrack upper, TileTrack ramp) {
  TileTrack lower = (TileTrack) w.getTileEntity(32, LOW_RAIL_Y, DOWNHILL_Z);
  check(upper != null && ramp != null && lower != null && ramp.path(0).grade() == -.5, "invalid slope tiles");
  TrackWorld.Cursor cursor = new TrackWorld.Cursor(upper.id, 0, 15, 1);
  check(cursor.move(w, 2) && cursor.track.equals(ramp.id), "upper join");
  double rampLength = ramp.path(0).length;
  check(cursor.move(w, rampLength) && cursor.track.equals(lower.id), "lower join");
  check(Math.abs(cursor.point(w)[1] - (LOW_RAIL_Y+.125)) < 1e-8, "lower height");
  check(cursor.move(w, -rampLength-2) && cursor.track.equals(upper.id), "reverse joins");
 }

 private void testDownhillBrakes() {
  if (downhillEngine == null || downhillBrakePassed) return;
  RailPath path = downhillEngine.rail.path(w);
  boolean onGrade = path != null && path.shape == STEEPEST && path.grade(downhillEngine.rail.s) < 0;
  if (!downhillBraking) {
   if (onGrade && downhillEngine.speed > .05) {
    downhillEngine.brake = 1;
    downhillEngine.throttle = 0;
    downhillBraking = true;
   }
   return;
  }
  if (downhillEngine.speed > 1e-6) return;
  if (downhillHoldTicks == 0) {
   downhillParkX = downhillEngine.posX;
   downhillParkY = downhillEngine.posY;
  }
  if (++downhillHoldTicks == 12) {
   test("Full brakes stop and hold the Dash 9 on the eight-block descent", () -> check(onGrade
    && Math.abs(downhillEngine.posX-downhillParkX) < 1e-6 && Math.abs(downhillEngine.posY-downhillParkY) < 1e-6,
    "locomotive did not hold its position on the grade"));
   downhillBrakePassed = true;
   downhillEngine.brake = 0;
   downhillEngine.throttle = 1;
  }
 }

 private void trackPower() {
  test("RF follows five loaded connected segments and stops at both a sixth segment and a broken join", () -> {
   TileTrack[] line=new TileTrack[8];
   for(int i=0;i<line.length;i++)line[i]=track(32+i*16,112,0,0);
   w.setBlock(32,69,112,RailwayRegistry.feeder,0,3);
   TileRailFeeder feeder=(TileRailFeeder)w.getTileEntity(32,69,112);
   check(feeder.receiveEnergy(ForgeDirection.NORTH,90000,true)==ExpansionConfig.chargeRate
    && feeder.getEnergyStored(null)==0,"simulation spent power");
   check(feeder.receiveEnergy(ForgeDirection.NORTH,90000,false)==ExpansionConfig.chargeRate,"input rate");
   EntityRollingStock near=new EntityRollingStock(w,StockType.INDUSTRIAL,new TrackWorld.Cursor(line[5].id,0,8,1),null);
   EntityRollingStock far=new EntityRollingStock(w,StockType.INDUSTRIAL,new TrackWorld.Cursor(line[6].id,0,8,1),null);
   RailPower.charge(far);
   check(far.energy==0,"sixth segment received RF");
   w.setBlockToAir(64,70,112);
   RailPower.charge(near);
   check(near.energy==0,"RF crossed a broken join");
   track(64,112,0,0);
   RailPower.charge(near);
   check(near.energy==ExpansionConfig.chargeRate && feeder.getEnergyStored(null)==0,"connected segment transfers RF");
   NBTTagCompound saved=new NBTTagCompound();
   feeder.writeToNBT(saved);
   saved.setInteger("RF",1500000);
   feeder.readFromNBT(saved);
   fedEngine=new EntityRollingStock(w,StockType.INDUSTRIAL,new TrackWorld.Cursor(line[1].id,0,8,1),null);
   fedEngine.throttle=1;
   fedEngine.brake=0;
   check(w.spawnEntityInWorld(fedEngine) && fedEngine.tickets.update(fedEngine.consist()),"moving train fixture");
  });
 }

 private void weather(float value){cpw.mods.fml.common.ObfuscationReflectionHelper.setPrivateValue(World.class,w,value,"rainingStrength","field_73004_o");cpw.mods.fml.common.ObfuscationReflectionHelper.setPrivateValue(World.class,w,value,"prevRainingStrength","field_73003_n");}
 private void setup(){try{RailPipeChecks.setup(w);}catch(Exception e){throw new RuntimeException(e);}w.setSpawnLocation(0,1,0);w.getGameRules().setOrCreateGameRule("doDaylightCycle","false");w.setWorldTime(6000);for(int x=0;x<=40;x++)for(int z=-2;z<=12;z++)w.getChunkFromChunkCoords(x,z);for(int x=0;x<=512;x+=16)track(x,0,0,0);for(int x=0;x<=128;x+=16)track(x,32,0,0);TileTrack curve=track(512,0,0,2);track(528,16,1,0);track(528,32,1,0);
  downhill();
  test("All track variants share preview and placement clearance, including the diverging switch route", () -> {
   FakePlayer player=FakePlayerFactory.getMinecraft(w);
   player.rotationYaw=-90;
   int y=96,z=179;
   for(int kind=0;kind<RailPath.trackKinds();kind++){
    int x=64+kind*48;
    ItemStack stack=new ItemStack(RailwayRegistry.trackItems[kind]);
    TrackPlacement plan=new TrackPlacement(x,y,z,TrackPlacement.facing(player),kind);
    w.setBlock(x,y,z,Blocks.stone,0,3);
    check(plan.check(player,w,stack,2)==TrackPlacement.Result.FACE,"side preview "+kind);
    check(plan.check(player,w,stack,1)==TrackPlacement.Result.READY,"clear preview "+kind);
    RailPath branch=plan.path(plan.branches()-1);
    double[] end=branch.point(branch.length);
    int bx=(int)Math.floor(end[0]),by=(int)Math.floor(end[1]),bz=(int)Math.floor(end[2]);
    w.setBlock(bx,by,bz,Blocks.stone,0,3);
    check(plan.check(player,w,stack,1)==TrackPlacement.Result.BLOCKED
      &&!stack.tryPlaceItemIntoWorld(player,w,x,y,z,1,.5F,1,.5F),"blocked preview or placement "+kind);
    w.setBlockToAir(bx,by,bz);
    check(plan.check(player,w,stack,1)==TrackPlacement.Result.READY
      &&stack.tryPlaceItemIntoWorld(player,w,x,y,z,1,.5F,1,.5F),"clear placement "+kind);
    TileTrack placed=(TileTrack)w.getTileEntity(x,y+1,z);
    check(placed!=null&&placed.shape==plan.shape&&placed.station==plan.station
     &&placed.facing==plan.facing,"placement differs from preview "+kind);
   }
  });
  trackPower();
  blueprints = new dev.industrialtechnology.blueprint.BlueprintNativeChecks(w);
  test("Blueprints save, preview unavailable mods, preflight Survival materials and copy empty tiles", () -> blueprints.basic());
  test("Shared blueprints are private until accepted, have independent IDs and support declining", () ->
   dev.industrialtechnology.blueprint.BlueprintNativeChecks.sharing());
  test("Blueprints turn left and right with their log axis and stair facing in the native world", () -> blueprints.rotation());
  if (Loader.isModLoaded("hbm")) test("An empty HBM Assembly Factory preserves its full footprint and orientation", () ->
   dev.industrialtechnology.blueprint.BlueprintHbmChecks.run(w,blueprints));
  if (Loader.isModLoaded("hbm")) test("The actual HBM Ancient Tomb copies from its base and peak and the gallery preserves its silhouette", () ->
   dev.industrialtechnology.blueprint.BlueprintHbmChecks.pyramid(w,blueprints));
  if (Loader.isModLoaded("hbm")) {
   test("HBM spotlights copy without beam items, rotate and roll back behind protection", () ->
    dev.industrialtechnology.blueprint.BlueprintSpotlightChecks.captureAndRotate(w,blueprints));
   test("A copied spotlight respects redstone and removes its beam when broken", () ->
    dev.industrialtechnology.blueprint.BlueprintSpotlightChecks.powered(w,blueprints));
   test("A legacy 1,155-block Metro layout pastes all 12 HBM lights without carrying old beam blocks", () ->
    dev.industrialtechnology.blueprint.BlueprintSpotlightChecks.legacyMetro(w,blueprints));
  }
  if (Loader.isModLoaded("Mekanism")) test("An empty Mekanism Basic Factory keeps its native orientation", () ->
   dev.industrialtechnology.blueprint.BlueprintMekChecks.run(w,blueprints));
  if (Loader.isModLoaded("appliedenergistics2")) test("Native AE2 fixture joins a real Interface, controller and storage drive", () ->
   dev.industrialtechnology.blueprint.BlueprintMEChecks.setup(w));
  largeBlueprints = new dev.industrialtechnology.blueprint.BlueprintLargeChecks(w, report::add);
  test("All five solar tiers ignore right-click and have no server GUI",()->{net.minecraft.entity.player.EntityPlayer p=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(w);net.minecraft.inventory.Container before=p.openContainer;for(int i=0;i<5;i++){int x=16+i*3;check(!RailwayRegistry.solar[i].onBlockActivated(w,x,80,60,p,1,.5f,.5f,.5f),"activation intercepted");check(p.openContainer==before,"panel opened a screen");check(IndustrialTechnology.proxy.getServerGuiElement(3,p,w,x,80,60)==null,"solar GUI route survived");}});
  test("All five solar tiers and all railway recipes register",()->{java.util.Set<net.minecraft.item.Item> outputs=new java.util.HashSet<>();for(Object recipe:net.minecraft.item.crafting.CraftingManager.getInstance().getRecipeList()){ItemStack out=((net.minecraft.item.crafting.IRecipe)recipe).getRecipeOutput();if(out!=null)outputs.add(out.getItem());}for(net.minecraft.block.Block block:RailwayRegistry.solar)check(outputs.contains(net.minecraft.item.Item.getItemFromBlock(block)),"solar recipe");for(Item item:RailwayRegistry.stockItems)check(!outputs.contains(item),"legacy train remains hidden");int models=0;for(RailVehicleCatalog.Spec spec:RailVehicleCatalog.all()){check(outputs.contains(RailwayRegistry.fleetItem(spec.id)),"missing fleet recipe: "+spec.id);models++;}check(models==52,"incomplete 1.11.0 fleet");for(Item item:RailwayRegistry.trackItems)check(outputs.contains(item),"track recipe");for(net.minecraft.block.Block block:RailwayRegistry.stations)check(outputs.contains(net.minecraft.item.Item.getItemFromBlock(block)),"station recipe");check(RailwayRegistry.solar.length==5&&RailwayRegistry.stockItems.length==6,"registry");for(int i=0;i<5;i++)check(solar(16+i*3,60,i).rate()==ExpansionConfig.solar[i],"tier");});
  test("Logical cargo uses three slots, 100 items / 300 coal and safe extraction",()->{LogicalCargo c=new LogicalCargo(3,false);for(int i=0;i<5;i++)c.insert(0,new ItemStack(Items.coal,64),64,false);check(c.count(0)==300&&Items.coal.getItemStackLimit()==64,"coal/global max");c.insert(1,new ItemStack(Blocks.stone,64),64,false);c.insert(1,new ItemStack(Blocks.stone,64),64,false);check(c.count(1)==100,"normal capacity");check(c.insert(1,new ItemStack(Items.diamond,1),1,false)==0,"type mixed");int total=0;ItemStack s;while((s=c.extract(0,300,false))!=null){check(s.stackSize<=64,"invalid extraction");total+=s.stackSize;}check(total==300,"coal loss");NBTTagList saved=c.save();LogicalCargo restored=new LogicalCargo(3,false);restored.load(saved);check(restored.count(1)==100,"save count");});
  test("Oversized and deeply nested item templates are rejected without consuming cargo",()->{LogicalCargo c=new LogicalCargo(3,false);ItemStack s=new ItemStack(Items.coal,64);NBTTagCompound n=new NBTTagCompound();n.setByteArray("huge",new byte[17000]);s.setTagCompound(n);check(c.insert(0,s,64,false)==0&&c.total()==0&&s.stackSize==64,"oversize");NBTTagCompound root=new NBTTagCompound(),at=root;for(int i=0;i<15;i++){NBTTagCompound child=new NBTTagCompound();at.setTag("nested",child);at=child;}s.setTagCompound(root);check(c.insert(0,s,64,false)==0,"depth");NBTTagList list=new NBTTagList();list.appendTag(new NBTTagString("ordinary"));NBTTagCompound good=new NBTTagCompound();good.setTag("list",list);s.setTagCompound(good);check(c.insert(0,s,1,false)==1,"valid list template rejected");});
  test("Freight status packet stays small for tagged freight and retains its total",()->{EntityRollingStock e=new EntityRollingStock(w,StockType.FREIGHT,null,null);java.util.Random random=new java.util.Random(44);for(int i=0;i<3;i++){ItemStack s=new ItemStack(Items.dye,1,i);byte[] bytes=new byte[7300];random.nextBytes(bytes);NBTTagCompound tag=new NBTTagCompound();tag.setByteArray("Payload",bytes);s.setTagCompound(tag);check(e.cargo.insert(i,s,1,false)==1,"template rejected");}io.netty.buffer.ByteBuf b=io.netty.buffer.Unpooled.buffer();try{cpw.mods.fml.common.network.ByteBufUtils.writeTag(b,e.snapshot());check(b.readableBytes()<32767,"oversized legacy packet");NBTTagCompound tag=cpw.mods.fml.common.network.ByteBufUtils.readTag(b);check(!tag.hasKey("Cargo")&&tag.getInteger("TotalCargo")==3,"freight status mismatch");}finally{b.release();}});
  test("Legacy freight beyond 27 slots survives migration and a save reload", () -> {
   ItemStack sword = new ItemStack(Items.iron_sword);
   sword.setStackDisplayName("Original freight");
   LogicalCargo oldCargo = new LogicalCargo(3, false);
   for (int i = 0; i < 100; i++) oldCargo.insert(0, sword, 1, false);
   NBTTagCompound oldSave = new NBTTagCompound();
   oldSave.setTag("Cargo", oldCargo.save());
   WagonInventory migrated = new WagonInventory();
   migrated.read(oldSave);
   check(migrated.total() == 100 && migrated.count(26) == 1 && migrated.hasReserve(), "migration lost freight");
   NBTTagCompound currentSave = new NBTTagCompound();
   migrated.write(currentSave);
   WagonInventory loaded = new WagonInventory();
   loaded.read(currentSave);
   for (int i = 0; i < 100; i++) {
    ItemStack recovered = loaded.decrStackSize(i % 27, 64);
    check(recovered != null && recovered.stackSize == 1
         && ItemStack.areItemStacksEqual(sword, recovered), "item lost at " + i);
    loaded.fillReserve();
   }
   check(loaded.total() == 0 && !loaded.hasReserve(), "reserved freight duplicated");
  });
  test("Each modeled chair can hold a separate passenger and follows the coach", () -> {
   verifyCoach("br_coach_mk1", 28);
   verifyCoach("p70coach1", 40);
   check(RailVehicleCatalog.get("b70baggage").behavior() == StockType.FREIGHT, "baggage has no freight");
  });
  test("One-click pickup crafts, detaches both ends and preserves cargo and RF", () -> RailPickupChecks.verify(w));
  test("Cargo metadata and NBT identity stay separate; corrupt counts clamp",()->{LogicalCargo c=new LogicalCargo(3,false);ItemStack a=new ItemStack(Items.coal,64,0),b=new ItemStack(Items.coal,64,1);c.insert(0,a,64,false);check(c.insert(0,b,64,false)==0,"metadata");a.setTagCompound(new NBTTagCompound());a.getTagCompound().setString("Owner","x");check(c.insert(0,a,1,false)==0,"NBT merged");NBTTagList save=c.save();save.getCompoundTagAt(0).setInteger("Quantity",Integer.MAX_VALUE);c.load(save);check(c.count(0)==300,"corrupt count");});
  test("Rail distance cursor crosses joins and quarter curves continuously",()->{TileTrack t=(TileTrack)w.getTileEntity(496,70,0);TrackWorld.Cursor c=new TrackWorld.Cursor(t.id,0,15,1);double[] a=c.point(w);check(c.move(w,2),"join failed");check(Math.sqrt(RailPath.distance(c.point(w),a[0],a[1],a[2]))<2.01,"teleport");check(c.path(w).curve(),"not on curve");check(c.move(w,23)&&c.move(w,3),"curve exit");check(Math.abs(c.yaw(w))<1,"curve tangent");TrackWorld.Cursor reverse=c.copy();check(reverse.move(w,-26),"reverse traversal");});
  solar=solar(80,60,4);solar(81,60,4);solar(80,61,4);solar(81,61,4);w.setBlock(80,79,60,ModRegistry.capacitorBank,0,3);bank=(TileCapacitorBank)w.getTileEntity(80,79,60);
  test("Night and opaque roofs stop generation; weather reduces it",()->{TileSolar s=solar(96,60,4);w.setWorldTime(18000);check(s.sun()==0,"night");w.setWorldTime(6000);check(s.sun()>.99,"noon");w.setBlock(96,81,60,Blocks.stone,0,3);s.changed();check(s.sun()==0,"roof");w.setBlockToAir(96,81,60);s.changed();w.getWorldInfo().setRaining(true);weather(1);check(s.sun()<.5,"rain");w.getWorldInfo().setRaining(false);weather(0);});
  test("Solar RF queries and extraction simulations do not generate energy outside world ticks",()->{TileSolar s=solar(118,60,4);long stored=s.network().ledger.stored();for(int i=0;i<30;i++){s.getEnergyStored(ForgeDirection.DOWN);s.extractEnergy(ForgeDirection.DOWN,100,true);s.snapshot();}check(s.network().ledger.stored()==stored,"read generated RF");});
  test("Horizontal arrays preserve cached topology, split RF ownership and same-tick budgets",()->{TileSolar a=solar(110,60,4),b=solar(111,60,4),c=solar(112,60,4);SolarArrays.Array net=a.network();check(net.members.size()==3&&a.network()==net,"cache");long n=net.ledger.stored();w.setBlockToAir(111,80,60);check(a.network().members.size()==1&&c.network().members.size()==1,"split");check(a.network().ledger.stored()+c.network().ledger.stored()<=n,"RF duplicated");});
  engine=new EntityRollingStock(w,StockType.INDUSTRIAL,new TrackWorld.Cursor(((TileTrack)w.getTileEntity(64,70,0)).id,0,8,1),null);w.spawnEntityInWorld(engine);charge=station(72,70,3,0);charge.energy=1500000;
  wagon=new EntityRollingStock(w,StockType.FREIGHT,new TrackWorld.Cursor(((TileTrack)w.getTileEntity(48,70,0)).id,0,7.2,1),null);w.spawnEntityInWorld(wagon);loader=station(55,70,3,1);loader.setInventorySlotContents(0,new ItemStack(Items.coal,64));loader.setInventorySlotContents(1,new ItemStack(Items.iron_ingot,64));
  for(int x=0;x<=128;x+=16)track(x,64,0,0);unloadWagon=new EntityRollingStock(w,StockType.FREIGHT,new TrackWorld.Cursor(((TileTrack)w.getTileEntity(64,70,64)).id,0,8,1),null);w.spawnEntityInWorld(unloadWagon);unloadWagon.cargo.insert(0,new ItemStack(Items.iron_ingot,47),47,false);unloadStation=station(72,70,67,2);w.setBlock(73,70,67,Blocks.chest,0,3);unloadChest=(net.minecraft.inventory.IInventory)w.getTileEntity(73,70,67);
  steam=new EntityRollingStock(w,StockType.STEAM,new TrackWorld.Cursor(((TileTrack)w.getTileEntity(48,70,32)).id,0,8,1),null);w.spawnEntityInWorld(steam);for(int i=0;i<5;i++)steam.fuel.insert(0,new ItemStack(Items.coal,64),64,false);steam.water=30000;steam.throttle=1;steam.brake=1;
  test("Rail stock NBT preserves owner, custom inventories and energy, restores parked",()->{NBTTagCompound n=new NBTTagCompound();engine.energy=123456;engine.writeToNBT(n);EntityRollingStock copy=new EntityRollingStock(w);copy.readFromNBT(n);check(copy.energy==123456&&copy.speed==0&&copy.throttle==0&&copy.brake==1&&copy.rail.track.equals(engine.rail.track),"NBT");engine.energy=0;});
  test("Old saved IDs map to author models and preserve vehicle spacing",()->{
   for(StockType type:StockType.values()){
    EntityRollingStock original=new EntityRollingStock(w,type,engine.rail.copy(),null);
    NBTTagCompound n=new NBTTagCompound();original.writeToNBT(n);n.removeTag("RailModel");n.removeTag("LegacyRailSpacing");
    EntityRollingStock migrated=new EntityRollingStock(w);migrated.readFromNBT(n);
    check(migrated.legacyLayout()&&migrated.length()==type.length&&migrated.model()==RailVehicleCatalog.forSave(type,""),"legacy conversion: "+type);
   }
  });
  test("New fleet model and original livery survive save and spawn data",()->{
   EntityRollingStock original=new EntityRollingStock(w,StockType.INDUSTRIAL,engine.rail.copy(),null);
   NBTTagCompound n=new NBTTagCompound();original.writeToNBT(n);
   n.setString("RailModel","alco_rs1");n.setBoolean("LegacyRailSpacing",false);n.setString("RailLivery","blackyellow");
   EntityRollingStock migrated=new EntityRollingStock(w);migrated.readFromNBT(n);
   check(!migrated.legacyLayout()&&"alco_rs1".equals(migrated.model().id)&&"blackyellow".equals(migrated.livery()),"model or paint save");
   io.netty.buffer.ByteBuf spawn=io.netty.buffer.Unpooled.buffer();
   try{migrated.writeSpawnData(spawn);EntityRollingStock remote=new EntityRollingStock(w);remote.readSpawnData(spawn);check(remote.model()==migrated.model()&&remote.length()==migrated.length(),"spawn variant");}finally{spawn.release();}
  });
  second=new EntityRollingStock(w,StockType.FREIGHT,new TrackWorld.Cursor(((TileTrack)w.getTileEntity(32,70,0)).id,0,8.4,1),null);third=new EntityRollingStock(w,StockType.FREIGHT,new TrackWorld.Cursor(((TileTrack)w.getTileEntity(16,70,0)).id,0,9.6,1),null);w.spawnEntityInWorld(second);w.spawnEntityInWorld(third);
  test("Persistent physical couplings link a stopped engine to three freight wagons",()->{String result=RailCoupling.connect(engine,wagon,net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(w));check(engine.rear!=null&&wagon.front!=null,"couple: "+result);check(RailCoupling.connect(wagon,second,net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(w)).startsWith("Coupled"),"wagon2");check(RailCoupling.connect(second,third,net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(w)).startsWith("Coupled"),"wagon3");check(engine.consist().size()==4,"three wagons missing");});
  test("Server ownership rejects foreign drivers, cargo access and coupling",()->{net.minecraftforge.common.util.FakePlayer a=net.minecraftforge.common.util.FakePlayerFactory.get(w,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"RailOwner")),b=net.minecraftforge.common.util.FakePlayerFactory.get(w,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"OtherDriver"));EntityRollingStock e=new EntityRollingStock(w,StockType.INDUSTRIAL,engine.rail.copy(),a.getUniqueID());e.riddenByEntity=a;e.control(b,0);check(e.throttle==0,"foreign throttle");check(!new ExpansionContainer(b,e,null).canInteractWith(b),"foreign cargo GUI");check(!RailCoupling.connect(e,wagon,b).startsWith("Coupled"),"foreign coupling");e.control(a,0);check(e.throttle>0,"owner throttle rejected");});
  test("RF charging does not bypass same-tick limits through repeated calls",()->{EntityRollingStock e=new EntityRollingStock(w,StockType.ACS64,engine.rail.copy(),null);check(e.charge(40000,false)==40000&&e.charge(40000,false)==10000&&e.charge(1,false)==0,"charge rate");});
 }
 private void setupQuarry(){int x=208,z=64;for(int dx=0;dx<16;dx++)for(int dz=0;dz<16;dz++)for(int y=1;y<=7;y++)w.setBlock(x+dx,y,z+dz,Blocks.stone,0,2);w.setBlock(x+8,8,z+8,ModRegistry.quarries[2],2,3);quarry=(dev.industrialtechnology.quarry.TileQuarry)w.getTileEntity(x+8,8,z+8);quarry.applySelection(dev.industrialtechnology.quarry.ChunkArea.CENTER);w.setBlock(x+7,8,z+8,ModRegistry.capacitorBank,0,3);for(int dx=0;dx<2;dx++)for(int dz=0;dz<2;dz++){w.setBlock(x+6+dx,9,z+8+dz,RailwayRegistry.solar[4],0,3);}quarry.toggleEnabled();}
 private void persist()throws Exception{
  test("Large blueprints place 1,000 and 3,000 blocks over many ticks and refund an interrupted paste", () ->
   largeBlueprints.verifyFinished());
  test("An empty engine receives RF from the track and moves without a charging stop", () -> check(
   fedEngine != null && fedEngine.posX > 57 && fedEngine.travel > 1, "moving engine did not receive RF"));
  if (Loader.isModLoaded("appliedenergistics2")) test("Survival strictly preflights and withdraws from the linked ME and inventory", () ->
   dev.industrialtechnology.blueprint.BlueprintMEChecks.run(w,blueprints));
  test("The Dash 9 resumes after braking and reaches the lower flat track", () -> check(
   downhillBrakePassed && downhillEngine != null && downhillEngine.posX > 33 && Math.abs(downhillEngine.posY - (LOW_RAIL_Y+.125)) < .001,
   "locomotive did not reach the lower level: " + (downhillEngine == null ? "missing" : downhillEngine.posX + " / " + downhillEngine.status)));
  engine.throttle=0;engine.brake=1;engine.speed=0;
  // Stop the transfer fixtures before testing persistence across an unattended restart.
  w.setBlockToAir(loader.xCoord,loader.yCoord,loader.zCoord);
  w.setBlockToAir(unloader.xCoord,unloader.yCoord,unloader.zCoord);
  // Use a live, stationary wagon after the moving-consist fixtures have had time to unload.
  w.getChunkFromChunkCoords(112 >> 4, 32 >> 4);
  TileTrack parkedTrack=(TileTrack)w.getTileEntity(112,70,32);
  EntityRollingStock parkedFreight=new EntityRollingStock(w,StockType.FREIGHT,
    new TrackWorld.Cursor(parkedTrack.id,0,8,1),null);
  check(w.spawnEntityInWorld(parkedFreight),"restart cargo fixture could not spawn");
  check(parkedFreight.cargo.insert(SAVED_FREIGHT_SLOT,new ItemStack(Items.diamond,37),37,false)==37,
    "restart cargo fixture did not load");
  w.saveAllChunks(true,null);
  Files.write(Paths.get("rail-phase1.done"),Arrays.asList(engine.getUniqueID().toString(),parkedFreight.getUniqueID().toString()),StandardCharsets.UTF_8);
 }
 private void restart() {
  test("Real JVM restart restores persisted train entities, RF and regular freight slots", () -> {
   try {
    List<String> ids=Files.readAllLines(Paths.get("rail-phase1.done"),StandardCharsets.UTF_8);
    for(int x=0;x<40;x++) w.getChunkFromChunkCoords(x,0);
    w.getChunkFromChunkCoords(120 >> 4,32 >> 4);
    EntityRollingStock engine=RailwayWorld.get(w,UUID.fromString(ids.get(0)));
    EntityRollingStock freight=RailwayWorld.get(w,UUID.fromString(ids.get(1)));
    check(engine!=null&&freight!=null,"entities missing");
    check(engine.energy>0&&engine.speed==0&&engine.throttle==0,"RF/park");
    ItemStack cargo=freight.cargo.getStackInSlot(SAVED_FREIGHT_SLOT);
    check(cargo!=null&&cargo.stackSize==37&&cargo.getItem()==Items.diamond,"cargo persistence");
   } catch(IOException e) {
    throw new RuntimeException(e);
   }
  });
 }
 private void finishSecondWorld() throws IOException {
  test("The saved account blueprint builds in a different world with the same instance library", () ->
   dev.industrialtechnology.blueprint.BlueprintNativeChecks.checkRestart(w));
  report.add("Failed: " + failed);
  Files.write(Paths.get("rail-cross-world.txt"),report,StandardCharsets.UTF_8);
  MinecraftServer.getServer().initiateShutdown();
 }
 private void finish(boolean restart){
  if (restart) test("The account blueprint library survives restart and builds again in Creative", () ->
   dev.industrialtechnology.blueprint.BlueprintNativeChecks.checkRestart(w));
  if (restart) test("A pending blueprint copy survives a restart and can be accepted", () ->
   dev.industrialtechnology.blueprint.BlueprintNativeChecks.sharingRestart());
  if (restart && Loader.isModLoaded("hbm")) test("All 12 Metro spotlights retain their orientation and native beams after restart", () ->
   dev.industrialtechnology.blueprint.BlueprintSpotlightChecks.checkMetroLights(w));
  if (restart) test("The eight-block descent reconnects to both levels after a fresh Forge process", () -> {
   for (int x = 0; x <= 2; x++) w.getChunkFromChunkCoords(x, DOWNHILL_Z >> 4);
   TileTrack ramp = (TileTrack) w.getTileEntity(16, HIGH_RAIL_Y, DOWNHILL_Z);
   check(ramp != null && ramp.shape == STEEPEST
    && w.getBlockMetadata(16, HIGH_RAIL_Y, DOWNHILL_Z) == STEEPEST, "ramp did not persist");
   verifyDownhillJoins((TileTrack) w.getTileEntity(0, HIGH_RAIL_Y, DOWNHILL_Z), ramp);
  });
  try{report.add("Failed: "+failed);Files.write(Paths.get("rail-"+(restart?"restart":"initial")+".txt"),report,StandardCharsets.UTF_8);}catch(Exception e){throw new RuntimeException(e);}MinecraftServer.getServer().initiateShutdown();
 }
}
