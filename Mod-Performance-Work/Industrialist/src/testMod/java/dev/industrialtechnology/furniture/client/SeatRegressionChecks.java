package dev.industrialtechnology.furniture.client;

import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import dev.industrialtechnology.furniture.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.model.*;
import net.minecraft.entity.player.*;
import net.minecraft.init.*;
import net.minecraft.item.*;
import net.minecraft.network.play.server.S18PacketEntityTeleport;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.*;

/** Exercise surface contact and delayed native position packets, with and without HBM equipment. */
public final class SeatRegressionChecks {
    private final ConcurrentLinkedQueue<Runnable> work=new ConcurrentLinkedQueue<Runnable>();
    private final List<String> report;private int scenario=-1,ticks,waiting;private volatile boolean ready;private volatile Throwable problem;private volatile double serverFeet,serverSeatY;private volatile int packets,expectedId;private EntitySeat mount;private int samples;
    private static final String[] LABELS={"bare-chair","bare-floor-cushion","bare-chair-cushion","armored-chair","armored-floor-cushion","armored-chair-cushion","bare-sofa","armored-sofa","bare-sofa-cushion","armored-sofa-cushion","bare-stair-cushion","armored-stair-cushion"};
    public SeatRegressionChecks(List<String> report){this.report=report;FMLCommonHandler.instance().bus().register(this);}
    private static EntityPlayerMP player(){return (EntityPlayerMP)MinecraftServer.getServer().getConfigurationManager().playerEntityList.get(0);}
    private static void check(boolean v,String why){FurnitureChecks.check(v,why);}
    @SubscribeEvent public void server(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END)return;Runnable r;while((r=work.poll())!=null)try{r.run();}catch(Throwable t){problem=t;ready=true;}
        EntityPlayerMP p=player();if(p.ridingEntity instanceof EntitySeat&&p.ridingEntity.getEntityId()==expectedId){EntitySeat seat=(EntitySeat)p.ridingEntity;serverFeet=p.posY-p.yOffset;serverSeatY=seat.posY;if(seat.ticksExisted%20==0){p.playerNetServerHandler.sendPacket(new S18PacketEntityTeleport(seat));packets++;}}
    }
    private void next(){scenario++;ticks=waiting=samples=0;mount=null;ready=false;packets=0;work.add(()->{
        EntityPlayerMP p=player();WorldServer w=(WorldServer)p.worldObj;if(p.ridingEntity!=null)p.mountEntity(null);p.setSneaking(false);p.capabilities.isFlying=false;p.capabilities.allowFlying=false;p.sendPlayerAbilities();
        for(Object o:new ArrayList<Object>(w.loadedEntityList))if(o instanceof EntitySeat){EntitySeat s=(EntitySeat)o;if(s.anchorX()==52&&s.anchorZ()==32)s.remove(false);}
        for(int x=48;x<58;x++)for(int z=27;z<38;z++)w.setBlock(x,69,z,Blocks.stonebrick,0,2);
        w.setBlockToAir(52,70,32);w.setBlockToAir(52,71,32);w.setBlockToAir(52,72,32);
        Arrays.fill(p.inventory.armorInventory,null);if(scenario>=3&&scenario<6||scenario==7||scenario==9||scenario==11){for(ItemArmor a:FurnitureChecks.hbmArmor()){int slot=3-a.armorType;if(p.inventory.armorInventory[slot]==null)p.inventory.armorInventory[slot]=new ItemStack(a);}if(p.inventory.armorInventory[2]==null)p.inventory.armorInventory[2]=new ItemStack(Items.diamond_chestplate);}
        p.inventory.mainInventory[0]=null;p.inventory.currentItem=0;p.sendContainerToPlayer(p.inventoryContainer);p.setPositionAndUpdate(52.5,70,30);p.rotationYaw=0;
        int kind=scenario%3;
        if(scenario>=10){w.setBlock(52,70,32,Blocks.oak_stairs,3,3);ItemStack item=new ItemStack(FurnitureRegistry.cushion,1,11);check(FurnitureRegistry.cushion.onItemUse(item,p,w,52,70,32,1,.5F,.5F,.75F),"Lower tread cushion placement");EntitySeat placed=null;for(Object o:w.getEntitiesWithinAABB(EntitySeat.class,net.minecraft.util.AxisAlignedBB.getBoundingBox(52,70,32,53,71,33)))if(!((EntitySeat)o).isDead)placed=(EntitySeat)o;check(placed!=null&&placed.sit(p),"Lower tread cushion mount");}
        else if(scenario>=6){w.setBlock(52,70,32,FurnitureRegistry.sofas[0],14,3);if(scenario>=8){EntitySeat c=new EntitySeat(w,52,70,32,.5,true,6);w.spawnEntityInWorld(c);}FurnitureRegistry.sofas[0].onBlockActivated(w,52,70,32,p,1,.5F,.5F,.5F);}
        else if(kind!=1)w.setBlock(52,70,32,FurnitureRegistry.chairs[0],0,3);
        if(scenario>=6){}else if(kind==0)FurnitureRegistry.chairs[0].onBlockActivated(w,52,70,32,p,1,.5F,.5F,.5F);else{EntitySeat cushion=new EntitySeat(w,52,kind==1?69:70,32,kind==1?1:.5625,true,kind==1?14:6);w.spawnEntityInWorld(cushion);check(cushion.sit(p),"Cushion mount rejected");}
        check(p.ridingEntity instanceof EntitySeat,"Server mount absent");expectedId=p.ridingEntity.getEntityId();serverFeet=p.posY-p.yOffset;serverSeatY=p.ridingEntity.posY;ready=true;
    });}
    // Native RenderPlayer scales the biped by .9375 and translates by 24/16+.0078125.
    // Measure the rear thigh contact from the real ModelBiped riding pose, not the seat offset.
    private static double modelContact(EntityPlayer p){ModelBiped b=new ModelBiped();b.isRiding=true;b.setRotationAngles(0,0,0,0,0,1/16F,p);ModelRenderer leg=b.bipedRightLeg;ModelBox box=(ModelBox)leg.cubeList.get(0);double y=box.posY1*Math.cos(leg.rotateAngleX)-box.posZ2*Math.sin(leg.rotateAngleX);return .9375*(24/16D+.0078125-(leg.rotationPointY+y)/16D);}
    public boolean tick(Minecraft mc){
        if(problem!=null)throw new AssertionError("Seat server fixture",problem);
        if(scenario<0){next();return false;}if(!ready)return false;
        if(!(mc.thePlayer.ridingEntity instanceof EntitySeat)||mc.thePlayer.ridingEntity.getEntityId()!=expectedId||((EntitySeat)mc.thePlayer.ridingEntity).anchorX()!=52||((EntitySeat)mc.thePlayer.ridingEntity).anchorZ()!=32){check(++waiting<100,"Timed out receiving native mount "+LABELS[scenario]);return false;}
        mount=(EntitySeat)mc.thePlayer.ridingEntity;
        double base=scenario>=6?70.5:scenario%3==1?70:70.5625,top=base+(scenario>=6?(scenario>=8?.25:0):(scenario%3==0?0:.25));
        check(Math.abs(mount.posY-base)<.002,"Seat moved from support after position packet: "+LABELS[scenario]+" actual="+mount.posY+" expected="+base);
        check(Math.abs(serverSeatY-base)<.002,"Server seat drifted");
        // The mount can arrive between entity ticks. Sample after the client has updated its rider.
        if(++ticks>3){double contact=mc.thePlayer.posY-mc.thePlayer.yOffset+modelContact(mc.thePlayer);check(Math.abs(contact-top)<.02,"Player sinks/floats at "+LABELS[scenario]+" contact="+contact+" surface="+top);check(Math.abs(serverFeet+modelContact(mc.thePlayer)-top)<.02,"Server/client seated body differs");samples++;}
        if(ticks==5){mc.gameSettings.thirdPersonView=2;mc.thePlayer.rotationYaw=0;mc.thePlayer.rotationPitch=15;mc.ingameGUI.getChatGUI().clearChatMessages();}
        if(ticks==12||ticks==130)ScreenShotHelper.saveScreenshot(mc.mcDataDir,"furniture-"+LABELS[scenario]+(ticks==12?"-early.png":"-late.png"),mc.displayWidth,mc.displayHeight,mc.getFramebuffer());
        if(ticks<135)return false;
        check(packets>=5,"Delayed position packets were not exercised");
        EntityOtherPlayerMP observer=new EntityOtherPlayerMP(mc.theWorld,new com.mojang.authlib.GameProfile(new UUID(0,2171),"SeatObserver"));EntitySeat copy=new EntitySeat(mc.theWorld,52,scenario<6&&scenario%3==1?69:70,32,base-(scenario<6&&scenario%3==1?69:70),scenario>=8||scenario<6&&scenario%3!=0,0);copy.riddenByEntity=observer;observer.ridingEntity=copy;copy.updateRiderPosition();check(Math.abs(observer.posY-observer.yOffset+modelContact(observer)-top)<.02,"Remote player body sinks/floats");
        if(scenario>=3&&scenario<6||scenario==7||scenario==9||scenario==11)check(mc.thePlayer.inventory.armorInventory[2]!=null,"Seating removed armor");
        report.add("PASS: "+LABELS[scenario]+" keeps owner/server/observer contact at the surface over "+samples+" samples and "+packets+" real S18 position packets");
        if(scenario==LABELS.length-1){FMLCommonHandler.instance().bus().unregister(this);return true;}next();return false;
    }
}
