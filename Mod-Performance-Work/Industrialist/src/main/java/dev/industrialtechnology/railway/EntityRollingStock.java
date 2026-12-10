package dev.industrialtechnology.railway;
import java.util.*;import net.minecraft.entity.*;import net.minecraft.entity.player.EntityPlayer;import net.minecraft.world.World;import net.minecraft.item.*;import net.minecraft.nbt.*;import net.minecraft.init.Items;import net.minecraft.util.*;import cpw.mods.fml.common.registry.IEntityAdditionalSpawnData;import io.netty.buffer.ByteBuf;import dev.industrialtechnology.core.*;import dev.industrialtechnology.expansion.ExpansionConfig;
/** One authoritative body per vehicle. Consist members independently integrate the same rail distance. */
public final class EntityRollingStock extends Entity implements IEntityAdditionalSpawnData {
 public StockType stock=StockType.STEAM;public UUID owner,front,rear;public TrackWorld.Cursor rail;public final WagonInventory cargo=new WagonInventory();public final LogicalCargo fuel=new LogicalCargo(1,true);public double speed,travel,throttle,brake=1,temperature=20;public int energy,water,burn;public boolean lights;public String status="PARKED";public final RailwayTickets tickets=new RailwayTickets(this);private long movedAt=Long.MIN_VALUE,chargeTick=Long.MIN_VALUE,inputTick=Long.MIN_VALUE,hornAt=Long.MIN_VALUE;private int chargeUsed;private double targetX,targetY,targetZ,targetYaw,targetPitch;private int interpolation;public double previousTravel;private int soundClock;private boolean ticketReady=true;private double routeLimit=1;
 public EntityRollingStock(World w){super(w);setSize(3,4);preventEntitySpawning=true;ignoreFrustumCheck=true;renderDistanceWeight=8;}
 public EntityRollingStock(World w,StockType type,TrackWorld.Cursor cursor,UUID owner){this(w);stock=type;this.owner=owner;rail=cursor;pose();sync();}
 private RailVehicleCatalog.Spec model;
 private RailPassengerSeat[] chairs;
 private boolean legacyLayout = true;

 public RailVehicleCatalog.Spec model() {
  return model == null ? RailVehicleCatalog.forSave(stock, "") : model;
 }
 void useModel(RailVehicleCatalog.Spec spec) {
  model = spec;
  stock = spec.behavior();
  legacyLayout = false;
  sync();
 }
 public boolean legacyLayout() { return legacyLayout; }
 public double length() { return legacyLayout ? stock.length : model().length; }
 private double halfWidth() { return legacyLayout ? 1.5 : model().width/2; }
 public double bogieSpacing() { return legacyLayout ? stock.bogie : model().bogie; }
 public double ratedSpeed() { return legacyLayout ? stock.speed : model().speed; }
 public boolean handCar() { return !legacyLayout && model().handCar(); }
 private double chassisMass() { return legacyLayout ? stock.mass : model().mass; }
 private double traction() { return legacyLayout ? stock.traction : model().traction; }

 private void boardCoach(EntityPlayer player) {
  if (player.isDead || player.ridingEntity != null || player.worldObj != worldObj
      || speed > .005 || player.getDistanceSqToEntity(this) > Math.pow(length() / 2 + 4, 2)) return;
  double[][] seats = model().seats();
  if (chairs == null) chairs = new RailPassengerSeat[seats.length];
  for (int i = 0; i < seats.length; i++) {
   if (chairs[i] != null && chairs[i].occupied()) continue;
   if (chairs[i] != null) chairs[i].setDead();
   RailPassengerSeat chair = new RailPassengerSeat(this);
   chairs[i] = chair;
   positionChairs();
   if (worldObj.spawnEntityInWorld(chair)) {
    player.mountEntity(chair);
    player.fallDistance = 0;
    chair.updateRiderPosition();
   } else {
    chair.setDead();
    chairs[i] = null;
   }
   return;
  }
  player.addChatMessage(new ChatComponentText("All passenger seats are occupied."));
 }

 private boolean hasPassengers() {
  if (chairs == null) return false;
  for (RailPassengerSeat chair : chairs) if (chair != null && chair.occupied()) return true;
  return false;
 }

 private void positionChairs() {
  if (chairs == null) return;
  boolean hasChair = false;
  for (RailPassengerSeat chair : chairs) {
   if (chair != null && !chair.isDead) {
    hasChair = true;
    break;
   }
  }
  if (!hasChair) {
   chairs = null;
   return;
  }
  double x = posX, y = posY, z = posZ, yaw = Math.toRadians(rotationYaw), pitch = Math.toRadians(rotationPitch);
  if (rail != null) {
   TrackWorld.Cursor back = rail.copy(), front = rail.copy();
   if (back.move(worldObj, -bogieSpacing()) && front.move(worldObj, bogieSpacing())) {
    double[] a = back.point(worldObj), b = front.point(worldObj);
    x = (a[0] + b[0]) / 2;
    y = (a[1] + b[1]) / 2;
    z = (a[2] + b[2]) / 2;
    yaw = Math.atan2(a[0] - b[0], b[2] - a[2]);
    pitch = -Math.atan2(b[1] - a[1], Math.hypot(b[0] - a[0], b[2] - a[2]));
   }
  }
  double sinYaw = Math.sin(yaw), cosYaw = Math.cos(yaw);
  double sinPitch = Math.sin(pitch), cosPitch = Math.cos(pitch);
  double lengthScale = length() / model().length;
  double[][] seats = model().seats();
  for (int i = 0; i < chairs.length; i++) {
   RailPassengerSeat chair = chairs[i];
   if (chair == null || chair.isDead) continue;
   double[] seat = seats[i];
   double localZ = seat[2] * lengthScale;
   double forward = seat[1] * sinPitch + localZ * cosPitch;
   chair.moveWithCoach(x + seat[0] * cosYaw - forward * sinYaw,
     y + seat[1] * cosPitch - localZ * sinPitch, z + seat[0] * sinYaw + forward * cosYaw,
     (float) (Math.toDegrees(yaw) + seat[3]));
  }
 }
 private static final int CAB_THROTTLE = 26, CAB_BRAKE = 27, CAB_WATER = 28, OPEN_CARGO = 29, LIVERY = 30;
 public double previousThrottle, previousBrake = 1, previousDoor, door;
 private int cargoViewers;
 @Override protected void entityInit(){dataWatcher.addObject(20,0);dataWatcher.addObject(21,0f);dataWatcher.addObject(22,0f);dataWatcher.addObject(23,0);dataWatcher.addObject(24,0f);dataWatcher.addObject(25,0);dataWatcher.addObject(CAB_THROTTLE,0f);dataWatcher.addObject(CAB_BRAKE,1f);dataWatcher.addObject(CAB_WATER,0);dataWatcher.addObject(OPEN_CARGO,0);dataWatcher.addObject(LIVERY,"");}

 public String livery() {
  String choice = dataWatcher.getWatchableObjectString(LIVERY);
  return model().liveries.containsKey(choice) ? choice : "";
 }
 public void nextLivery() {
  String current=livery();
  boolean next=current.isEmpty();
  for(String variant:model().liveries.keySet()) {
   if(next){dataWatcher.updateObject(LIVERY,variant);return;}
   next=variant.equals(current);
  }
  dataWatcher.updateObject(LIVERY,"");
 }

 public void setCargoViewed(boolean viewing) {
  cargoViewers = Math.max(0, cargoViewers + (viewing ? 1 : -1));
  dataWatcher.updateObject(OPEN_CARGO, cargoViewers > 0 ? 1 : 0);
 }
 public int capacity(){return handCar()?0:ExpansionConfig.trainCapacity*(stock==StockType.AZ8A?2:1);}public int charge(int request,boolean simulate){if(!stock.electric()||handCar()||request<=0)return 0;long tick=worldObj.getTotalWorldTime();if(chargeTick!=tick){chargeTick=tick;chargeUsed=0;}int n=Math.max(0,Math.min(request,Math.min(capacity()-energy,ExpansionConfig.chargeRate-chargeUsed)));if(!simulate){energy+=n;chargeUsed+=n;}return n;}
 public boolean permitted(EntityPlayer p){return p!=null&&(owner==null||owner.equals(p.getUniqueID())||p.capabilities.isCreativeMode);}
 public List<EntityRollingStock> consist(){List<EntityRollingStock> list=new ArrayList<>();Set<UUID> seen=new HashSet<>();EntityRollingStock e=this;while(e!=null&&seen.add(e.getUniqueID())&&list.size()<=ExpansionConfig.maxWagons){list.add(e);e=RailwayWorld.get(worldObj,e.rear);}return list;}
 public double cargoMass(){return cargo.mass()+fuel.mass();}public double totalMass(){double m=0;for(EntityRollingStock e:consist())m+=e.chassisMass()+e.cargoMass();return m;}
 public boolean coupledComplete(){for(EntityRollingStock e:consist())if(e.rear!=null&&RailwayWorld.get(worldObj,e.rear)==null)return false;return true;}
 @Override public void onUpdate(){super.onUpdate();previousTravel=travel;if(worldObj.isRemote){readClientMotion();return;}
  if(cargo.hasReserve())cargo.fillReserve();
  if(movedAt==worldObj.getTotalWorldTime())return;if(front!=null){speed=0;status=RailwayWorld.get(worldObj,front)==null?"WAITING FOR COUPLED VEHICLE":"COUPLED";sync();return;}if(!stock.engine()){speed=0;sync();return;}if(rail==null||rail.path(worldObj)==null){speed=0;status="TRACK UNLOADED / MISSING";sync();return;}List<EntityRollingStock> train=consist();if(!coupledComplete()){speed=0;status="COUPLED WAGON UNLOADED";sync();return;}if(ticksExisted%10==0)ticketReady=tickets.update(train);if(!ticketReady){speed=0;status="CHUNK TICKET LIMIT";sync();return;}
  RailPower.charge(this);
  boolean powered=handCar()?riddenByEntity!=null:stock.electric()?energy>0:steam();RailPath path=rail.path(worldObj);if(ticksExisted%5==0)routeLimit=lookAhead();double mass=totalMass(),limit=Math.min(ratedSpeed(),Math.min(routeLimit,Math.min(ExpansionConfig.speed,path.speedLimit())));double effectiveBrake=speed>limit*.99&&speed>.02?Math.max(brake,1):brake;TileTrack t=TrackWorld.get(worldObj,rail.track);if(t!=null&&t.station&&worldObj.isBlockIndirectlyGettingPowered(t.xCoord,t.yCoord,t.zCoord)&&rail.s>6&&rail.s<10){brake=1;throttle=0;}
  double grade=path.grade(rail.s)*rail.direction;
  TrainPhysics.Step step=TrainPhysics.tick(speed,mass,traction()*(stock==StockType.STEAM?pressure():1),throttle,effectiveBrake,grade,limit,powered);int cost=(int)Math.min(Integer.MAX_VALUE,Math.ceil(step.work/20));if(stock.electric()&&!handCar()&&cost>energy){step=TrainPhysics.tick(speed,mass,traction(),0,effectiveBrake,grade,limit,false);cost=0;}
  double distance=step.speed;List<TrackWorld.Cursor> next=new ArrayList<>();boolean safe=true;for(EntityRollingStock e:train){TrackWorld.Cursor c=e.rail==null?null:e.rail.copy();if(c==null||!c.move(worldObj,distance)||!e.safeAt(c)){safe=false;break;}next.add(c);}if(safe&&collisionAhead(train,distance))safe=false;
  if(!safe){for(EntityRollingStock e:train){e.speed=0;e.sync();}speed=0;status="STOP: TRACK END / OBSTRUCTION / UNLOADED";sync();return;}
  if(stock.electric()&&!handCar())energy-=cost;else if(stock==StockType.STEAM&&distance>0&&throttle>0){water=Math.max(0,water-(int)Math.ceil(2+step.work/50000));temperature=Math.max(20,temperature-step.work/1000000);}status=!powered?handCar()?"READY TO PUMP":stock.electric()?"NO RF":"WARMING / NEED FUEL OR WATER":brake>.5?"BRAKING":throttle>0?"TRACTION":"COASTING";
  for(int i=0;i<train.size();i++){EntityRollingStock e=train.get(i);e.rail=next.get(i);e.speed=step.speed;e.travel+=distance;e.movedAt=worldObj.getTotalWorldTime();e.pose();e.sync();}
 }
 private double lookAhead(){double allowed=ExpansionConfig.speed;for(int d=4;d<=64;d+=4){TrackWorld.Cursor c=rail.copy();boolean exists=c.move(worldObj,d);double target=exists?c.path(worldObj).speedLimit():0;double distance=Math.max(0,d-length()/2-2);allowed=Math.min(allowed,Math.sqrt(target*target*400+2*1.4*distance)/20);if(!exists)break;}return allowed;}
 private boolean steam(){if(burn<=0&&throttle>0&&temperature<295&&water>0&&fuel.count(0)>0){fuel.extract(0,1,false);burn=1600;}if(burn>0){burn--;temperature=Math.min(300,temperature+.35);}else temperature=Math.max(20,temperature-.12);if(throttle>0&&speed>0)temperature=Math.max(20,temperature-throttle*.08);return pressure()>.05&&water>0;}
 public double pressure(){return Math.max(0,Math.min(1,(temperature-100)/200));}
 public boolean safeAt(TrackWorld.Cursor c){double[] center=c.point(worldObj);if(center==null)return false;int clearance=legacyLayout?3:(int)Math.ceil(model().height);int radius=legacyLayout?1:Math.max(1,(int)Math.ceil(halfWidth()-.5));for(double offset:new double[]{-length()/2,0,length()/2}){TrackWorld.Cursor q=c.copy();if(!q.move(worldObj,offset))return false;double[] p=q.point(worldObj);int cx=MathHelper.floor_double(p[0]),cy=MathHelper.floor_double(p[1]),cz=MathHelper.floor_double(p[2]);for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){if(!worldObj.getChunkProvider().chunkExists((cx+dx)>>4,(cz+dz)>>4))return false;for(int dy=1;dy<=clearance;dy++){net.minecraft.block.Block b=worldObj.getBlock(cx+dx,cy+dy,cz+dz);if(b.getMaterial().blocksMovement()&&b!=RailwayRegistry.anchor)return false;}}}return true;}
 private boolean collisionAhead(List<EntityRollingStock> own,double d){TrackWorld.Cursor p=rail.copy();if(!p.move(worldObj,length()/2+1+d))return false;double[] a=p.point(worldObj);for(Object o:worldObj.getEntitiesWithinAABB(EntityRollingStock.class,AxisAlignedBB.getBoundingBox(a[0]-2,a[1]-1,a[2]-2,a[0]+2,a[1]+4,a[2]+2))){EntityRollingStock e=(EntityRollingStock)o;if(!own.contains(e))return true;}return false;}
 private void updateBounds(){if(stock==null)return;double a=Math.toRadians(rotationYaw),hx=Math.abs(Math.sin(a))*length()/2+Math.abs(Math.cos(a))*halfWidth(),hz=Math.abs(Math.cos(a))*length()/2+Math.abs(Math.sin(a))*halfWidth();boundingBox.setBounds(posX-hx,posY,posZ-hz,posX+hx,posY+(legacyLayout?4.8:(model().height+.15)),posZ+hz);}
 @Override public void setPosition(double x,double y,double z){super.setPosition(x,y,z);updateBounds();}
 public void pose(){if(rail==null||rail.path(worldObj)==null)return;double[] p=rail.point(worldObj);setPosition(p[0],p[1],p[2]);rotationYaw=(float)rail.yaw(worldObj);rotationPitch=(float)-Math.toDegrees(Math.atan(rail.path(worldObj).grade(rail.s)*rail.direction));updateBounds();positionChairs();}
 private void readClientMotion() {
  stock=StockType.safe(dataWatcher.getWatchableObjectInt(20));
  speed=dataWatcher.getWatchableObjectFloat(21);
  double observedTravel=dataWatcher.getWatchableObjectFloat(22);
  if (Math.abs(observedTravel-travel)>3) previousTravel=travel=observedTravel;
  else travel=speed<.0001 ? observedTravel : travel+speed+(observedTravel-travel)*.15;
  energy=dataWatcher.getWatchableObjectInt(23);
  temperature=dataWatcher.getWatchableObjectFloat(24);
  lights=dataWatcher.getWatchableObjectInt(25)!=0;
  previousThrottle=throttle;
  previousBrake=brake;
  throttle=dataWatcher.getWatchableObjectFloat(CAB_THROTTLE);
  brake=dataWatcher.getWatchableObjectFloat(CAB_BRAKE);
  water=dataWatcher.getWatchableObjectInt(CAB_WATER);
  previousDoor=door;
  boolean opening=speed<.005&&(stock==StockType.PASSENGER||dataWatcher.getWatchableObjectInt(OPEN_CARGO)!=0);
  door=MathHelper.clamp_double(door+(opening?.125:-.125),0,1);
  if (interpolation>0) {
   double remaining=interpolation--;
   setPosition(posX+(targetX-posX)/remaining,posY+(targetY-posY)/remaining,posZ+(targetZ-posZ)/remaining);
   rotationYaw+=(float)(MathHelper.wrapAngleTo180_double(targetYaw-rotationYaw)/remaining);
   rotationPitch+=(targetPitch-rotationPitch)/remaining;
  }
  updateBounds();
  clientEffects();
 }
 private void sync(){dataWatcher.updateObject(20,stock.ordinal());dataWatcher.updateObject(21,(float)speed);dataWatcher.updateObject(22,(float)travel);dataWatcher.updateObject(23,energy);dataWatcher.updateObject(24,(float)temperature);dataWatcher.updateObject(25,lights?1:0);dataWatcher.updateObject(CAB_THROTTLE,(float)throttle);dataWatcher.updateObject(CAB_BRAKE,(float)brake);dataWatcher.updateObject(CAB_WATER,water);}
 private void clientEffects() {
  if(stock==StockType.STEAM&&temperature>110&&ticksExisted%4==0) {
   double yaw=Math.toRadians(rotationYaw), sin=Math.sin(yaw), cos=Math.cos(yaw);
   double chimney=legacyLayout?5.8+model().smokeZ*1.2:model().smokeZ;
   worldObj.spawnParticle("smoke",posX-sin*chimney,posY+model().smokeY+.05,posZ+cos*chimney,-sin*speed*.1,.06,cos*speed*.1);
   if(speed>.01&&ticksExisted%12==0) {
    for(int side=-1;side<=1;side+=2) {
     worldObj.spawnParticle("cloud",posX-sin*(chimney-.7)+cos*side*halfWidth(),posY+.97,posZ+cos*(chimney-.7)+sin*side*halfWidth(),cos*side*.07,.02,sin*side*.07);
    }
   }
  }
  if(++soundClock>=20){soundClock=0;if(speed>.005)RailAudio.play(this,"rail_roll",(float)Math.min(.6,.1+speed*.35),(float)(.7+speed*.3));if(stock==StockType.STEAM&&temperature>100)RailAudio.play(this,"steam_exhaust",(float)(.08+speed*.2),1);else if(stock.electric()&&speed>.005)RailAudio.play(this,"electric_motor",.18f,(float)(.7+speed*.5));}
 }
 public void cabLever(EntityPlayer player, boolean brakeLever, int percent) {
  if(!stock.engine()||!permitted(player)||riddenByEntity!=player) return;
  double amount=MathHelper.clamp_double(percent/100D,0,1);
  if(brakeLever) brake=amount;
  else { throttle=amount; if(amount>0) brake=0; }
 }
 public void horn(){long now=worldObj.getTotalWorldTime();if(hornAt!=Long.MIN_VALUE&&now-hornAt<30)return;hornAt=now;worldObj.playSoundAtEntity(this,stock==StockType.STEAM?"industrialtech:steam_whistle":"industrialtech:train_horn",1,1);}
 public void control(EntityPlayer p,int a){if(!permitted(p)||riddenByEntity!=p)return;if(a==0){throttle=Math.min(1,throttle+.1);brake=0;}else if(a==1){throttle=Math.max(0,throttle-.1);if(throttle==0)brake=Math.min(1,brake+.2);}else if(a==2){brake=1;throttle=0;worldObj.playSoundAtEntity(this,"industrialtech:brake_air",.7f,1);}else if(a==3)horn();else if(a==4)lights=!lights;}
 @Override public boolean interactFirst(EntityPlayer p){if(p.getHeldItem()!=null&&p.getHeldItem().getItem()==RailwayRegistry.coupler){if(!worldObj.isRemote)RailCoupling.use(p,this);return true;}if(!permitted(p)&&stock!=StockType.PASSENGER)return false;if(!worldObj.isRemote){if(p.isSneaking()&&p.getHeldItem()!=null&&p.getHeldItem().getItem()==Items.dye&&!model().liveries.isEmpty()&&speed<.005){nextLivery();return true;}if(p.isSneaking()||!stock.engine()&&stock!=StockType.PASSENGER)p.openGui(IndustrialTechnology.instance,4,worldObj,getEntityId(),0,0);else if(stock==StockType.PASSENGER)boardCoach(p);else if(riddenByEntity==null)p.mountEntity(this);}return true;}
 @Override public double getMountedYOffset(){return stock.engine()?model().seatY:Math.max(1.65,model().seatY);}@Override public void updateRiderPosition(){if(riddenByEntity!=null){double a=Math.toRadians(rotationYaw),offset=legacyLayout&&stock==StockType.STEAM?5.8+model().cab*1.2:model().cab*(length()/model().length);riddenByEntity.setPosition(posX-Math.sin(a)*offset,posY+getMountedYOffset()+riddenByEntity.getYOffset(),posZ+Math.cos(a)*offset);}}
 @Override public boolean canBeCollidedWith(){return !isDead;}
 @Override public boolean canBePushed(){return false;}

 @Override public boolean attackEntityFrom(DamageSource source, float amount) {
  if (worldObj.isRemote || isDead || !(source.getEntity() instanceof EntityPlayer)) return false;
  EntityPlayer player = (EntityPlayer) source.getEntity();
  ItemStack held = player.getHeldItem();
  if (held != null && held.getItem() == RailwayRegistry.pickupTool) {
   return source.getSourceOfDamage() == player && pickUp(player);
  }
  if (!player.isSneaking() || packBlocker(player) != null || front != null || rear != null) return false;
  entityDropItem(packedItem(), 0);
  setDead();
  return true;
 }

 private boolean pickUp(EntityPlayer player) {
  String blocker = packBlocker(player);
  if (blocker != null) return pickupBlocked(player, blocker);

  EntityRollingStock ahead = RailwayWorld.get(worldObj, front);
  EntityRollingStock behind = RailwayWorld.get(worldObj, rear);
  if (front != null && ahead == null || rear != null && behind == null) {
   return pickupBlocked(player, "Load the connected vehicles before picking this one up.");
  }
  UUID id = getUniqueID();
  boolean releaseAhead = ahead != null && id.equals(ahead.rear);
  boolean releaseBehind = behind != null && id.equals(behind.front);
  if (releaseAhead && !ahead.permitted(player) || releaseBehind && !behind.permitted(player)) {
   return pickupBlocked(player, "You need permission to uncouple the connected vehicles.");
  }
  if (releaseAhead && Math.abs(ahead.speed) > .001 || releaseBehind && Math.abs(behind.speed) > .001) {
   return pickupBlocked(player, "Stop the connected vehicles first.");
  }
  int slot = player.inventory.getFirstEmptyStack();
  if (slot < 0) return pickupBlocked(player, "Free an inventory slot for the vehicle.");

  player.inventory.setInventorySlotContents(slot, packedItem());
  if (releaseAhead) {
   ahead.rear = null;
   ahead.throttle = 0;
   ahead.brake = 1;
  }
  if (releaseBehind) {
   behind.front = null;
   behind.throttle = 0;
   behind.brake = 1;
  }
  front = rear = null;
  setDead();
  return true;
 }

 private String packBlocker(EntityPlayer player) {
  if (!permitted(player)) return "You must own this vehicle.";
  if (Math.abs(speed) > .001) return "Stop this vehicle first.";
  if (riddenByEntity != null || hasPassengers()) return "Everyone must get out before picking up this vehicle.";
  return null;
 }

 private boolean pickupBlocked(EntityPlayer player, String reason) {
  player.addChatMessage(new ChatComponentText(reason));
  return false;
 }

 private ItemStack packedItem() {
  ItemStack item = new ItemStack(RailwayRegistry.fleetItem(model().id));
  NBTTagCompound saved = new NBTTagCompound();
  writeEntityToNBT(saved);
  saved.removeTag("Rail");
  saved.removeTag("Front");
  saved.removeTag("Rear");
  item.setTagCompound(saved);
  return item;
 }
 @Override public void setDead(){if(chairs!=null)for(RailPassengerSeat chair:chairs)if(chair!=null)chair.setDead();tickets.release();RailwayWorld.remove(this);super.setDead();}
 @Override protected void writeEntityToNBT(NBTTagCompound n){n.setInteger("Stock",stock.ordinal());n.setString("RailModel",model().id);n.setString("RailLivery",livery());n.setBoolean("LegacyRailSpacing",legacyLayout);if(owner!=null)n.setString("Owner",owner.toString());if(front!=null)n.setString("Front",front.toString());if(rear!=null)n.setString("Rear",rear.toString());if(stock==StockType.FREIGHT)cargo.write(n);n.setTag("Fuel",fuel.save());n.setInteger("RF",energy);n.setInteger("Water",water);n.setInteger("Burn",burn);n.setDouble("Temperature",temperature);n.setDouble("Travel",travel);n.setBoolean("Lights",lights);if(rail!=null){NBTTagCompound r=new NBTTagCompound();r.setString("Id",rail.track.toString());r.setInteger("Branch",rail.branch);r.setInteger("Dir",rail.direction);r.setDouble("S",rail.s);n.setTag("Rail",r);}}
 @Override protected void readEntityFromNBT(NBTTagCompound n){stock=StockType.safe(n.getInteger("Stock"));model=RailVehicleCatalog.forSave(stock,n.getString("RailModel"));legacyLayout=RailVehicleCatalog.get(n.getString("RailModel"))==null||n.getBoolean("LegacyRailSpacing");if(!legacyLayout)stock=model.behavior();String paint=n.getString("RailLivery");dataWatcher.updateObject(LIVERY,model.liveries.containsKey(paint)?paint:"");owner=uuid(n,"Owner");front=uuid(n,"Front");rear=uuid(n,"Rear");cargo.read(stock==StockType.FREIGHT?n:new NBTTagCompound());fuel.load(stock==StockType.STEAM?n.getTagList("Fuel",10):new NBTTagList());energy=Math.max(0,Math.min(capacity(),n.getInteger("RF")));water=Math.max(0,Math.min(30000,n.getInteger("Water")));burn=Math.max(0,Math.min(1600,n.getInteger("Burn")));temperature=finite(n.getDouble("Temperature"),20,300);travel=finite(n.getDouble("Travel"),0,1e12);lights=n.getBoolean("Lights");speed=0;brake=1;throttle=0;if(n.hasKey("Rail")){NBTTagCompound r=n.getCompoundTag("Rail");UUID id=uuid(r,"Id");if(id!=null)rail=new TrackWorld.Cursor(id,Math.max(0,Math.min(1,r.getInteger("Branch"))),finite(r.getDouble("S"),0,26),r.getInteger("Dir"));}sync();}
 public void restoreItem(ItemStack s){if(s.hasTagCompound())readEntityFromNBT(s.getTagCompound());}private static double finite(double n,double low,double high){return Double.isFinite(n)?Math.max(low,Math.min(high,n)):low;}private static UUID uuid(NBTTagCompound n,String k){try{return UUID.fromString(n.getString(k));}catch(Exception e){return null;}}
 public NBTTagCompound snapshot(){NBTTagCompound n=new NBTTagCompound();n.setString("Title",model().title);n.setInteger("Entity",getEntityId());n.setInteger("Stock",stock.ordinal());n.setDouble("Speed",speed*72);n.setInteger("Throttle",(int)(100*throttle));n.setInteger("Brake",(int)(100*brake));n.setInteger("RF",energy);n.setInteger("Capacity",capacity());n.setInteger("Water",water);n.setInteger("Temperature",(int)temperature);n.setInteger("Wagons",consist().size()-1);n.setDouble("Mass",totalMass()/1000);n.setString("Status",status);n.setTag("Fuel",fuel.save());n.setInteger("TotalCargo",cargo.total());n.setDouble("CargoMass",cargo.mass()/1000);return n;}
 @Override public void writeSpawnData(ByteBuf b){b.writeInt(stock.ordinal());cpw.mods.fml.common.network.ByteBufUtils.writeUTF8String(b,model().id);b.writeBoolean(legacyLayout);if(rail==null)b.writeBoolean(false);else{b.writeBoolean(true);b.writeLong(rail.track.getMostSignificantBits());b.writeLong(rail.track.getLeastSignificantBits());b.writeInt(rail.branch);b.writeDouble(rail.s);b.writeInt(rail.direction);}}@Override public void readSpawnData(ByteBuf b){stock=StockType.safe(b.readInt());model=RailVehicleCatalog.forSave(stock,cpw.mods.fml.common.network.ByteBufUtils.readUTF8String(b));legacyLayout=b.readBoolean();if(b.readBoolean())rail=new TrackWorld.Cursor(new UUID(b.readLong(),b.readLong()),b.readInt(),b.readDouble(),b.readInt());}
 @Override public void setPositionAndRotation2(double x,double y,double z,float yaw,float pitch,int ticks){targetX=x;targetY=y;targetZ=z;targetYaw=yaw;targetPitch=pitch;interpolation=Math.max(1,ticks);}
}
