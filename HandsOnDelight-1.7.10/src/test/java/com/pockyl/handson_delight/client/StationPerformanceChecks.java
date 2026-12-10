package com.pockyl.handson_delight.client;

import com.pockyl.handson_delight.*;
import com.google.gson.*;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.*;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.*;
import org.lwjgl.opengl.GL11;
import vectorwing.farmersdelight.legacy.*;

/** Runs the same uncapped GUI workload before and after the optimization; never opens a user save. */
public final class StationPerformanceChecks {
    private int phase,wait=25,caseIndex,failed;private boolean done;private volatile boolean ready;private volatile Throwable problem;
    private final String[] cases={"board-empty","board-stocked","pot-empty","skillet-empty","stove-empty"};
    private final ConcurrentLinkedQueue<Runnable> work=new ConcurrentLinkedQueue<Runnable>();private final List<String> report=new ArrayList<String>();private final JsonArray measures=new JsonArray();
    public static void install(){FMLCommonHandler.instance().bus().register(new StationPerformanceChecks());}
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private void server(Runnable r){ready=false;work.add(()->{try{r.run();}catch(Throwable t){problem=t;}finally{ready=true;}});}
    @SubscribeEvent public void serverTick(TickEvent.ServerTickEvent e){if(e.phase==TickEvent.Phase.END){Runnable r;while((r=work.poll())!=null)r.run();}}
    private static EntityPlayerMP player(){return (EntityPlayerMP)MinecraftServer.getServer().getConfigurationManager().playerEntityList.get(0);}
    private static WorldServer world(){return MinecraftServer.getServer().worldServerForDimension(0);}
    private void open(){final int c=caseIndex;server(()->{EntityPlayerMP p=player();for(int i=0;i<36;i++)p.inventory.setInventorySlotContents(i,null);if(c==1){List<RecipeBook.Entry> all=RecipeBook.list((InventoryTile)world().getTileEntity(0,80,0));int i=0;for(RecipeBook.Entry e:all){if(i>=35)break;for(List<ItemStack> input:e.inputs)if(!input.isEmpty()&&i<35)p.inventory.setInventorySlotContents(i++,Stacks.copy(input.get(0),16));}p.inventory.setInventorySlotContents(35,new ItemStack(Content.ITEMS.get("iron_knife")));}p.inventoryContainer.detectAndSendChanges();int x=c<2?0:(c-1)*2;Sessions.open(p,(InventoryTile)world().getTileEntity(x,80,0),1);});}
    private void benchmark(Minecraft mc,StationScreen s){
        com.sun.management.ThreadMXBean bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();boolean allocations=bean.isThreadAllocatedMemorySupported();if(allocations&&!bean.isThreadAllocatedMemoryEnabled())bean.setThreadAllocatedMemoryEnabled(true);long thread=Thread.currentThread().getId();
        for(int i=0;i<12;i++){mc.entityRenderer.setupOverlayRendering();s.drawScreen(-200,-200,0);}GL11.glFinish();
        int frames=60;long[] times=new long[frames];long memory=allocations?bean.getThreadAllocatedBytes(thread):0,cpu=bean.getCurrentThreadCpuTime();
        for(int i=0;i<frames;i++){mc.entityRenderer.setupOverlayRendering();long begin=System.nanoTime();s.drawScreen(-200,-200,0);times[i]=System.nanoTime()-begin;}
        long cpuUsed=bean.getCurrentThreadCpuTime()-cpu,allocated=allocations?bean.getThreadAllocatedBytes(thread)-memory:-1;GL11.glFinish();Arrays.sort(times);
        JsonObject row=new JsonObject();row.addProperty("case",cases[caseIndex]);row.addProperty("recipes",s.book.recipes());row.addProperty("visible",s.book.visibleRecipes());row.addProperty("frames",frames);row.addProperty("medianGuiMillis",times[frames/2]/1e6);row.addProperty("p90GuiMillis",times[frames*9/10]/1e6);row.addProperty("cpuMillisPerFrame",cpuUsed/1e6/frames);row.addProperty("allocatedBytesPerFrame",allocated<0?-1:allocated/frames);measures.add(row);
        check(GL11.glGetError()==0,"Rendering produced an OpenGL error");ScreenShotHelper.saveScreenshot(mc.mcDataDir,"performance-"+cases[caseIndex]+".png",mc.displayWidth,mc.displayHeight,mc.getFramebuffer());report.add("PASS: "+cases[caseIndex]+" renders original 3D UI with "+s.book.visibleRecipes()+" visible recipes; median "+row.get("medianGuiMillis")+"ms, allocations "+row.get("allocatedBytesPerFrame")+" bytes/frame");
    }
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e){if(done||e.phase!=TickEvent.Phase.END||--wait>0)return;Minecraft mc=Minecraft.getMinecraft();try{
        if(problem!=null)throw new AssertionError("Server fixture",problem);
        if(phase==0){if(!(mc.currentScreen instanceof GuiMainMenu)){wait=10;return;}mc.gameSettings.guiScale=2;mc.gameSettings.renderDistanceChunks=3;mc.gameSettings.pauseOnLostFocus=false;mc.gameSettings.limitFramerate=120;mc.gameSettings.showInventoryAchievementHint=false;for(String type:new String[]{"CuttingBoardTile","CookingPotTile","SkilletTile","StoveTile"}){BookTabs.put(type,null);BookTabs.put(type+".ready",null);}WorldSettings settings=new WorldSettings(171124,WorldSettings.GameType.CREATIVE,false,false,WorldType.FLAT);settings.func_82750_a("2;7;1;");mc.launchIntegratedServer("performance","Disposable kitchen performance checks",settings);phase=1;wait=70;return;}
        if(mc.thePlayer==null||mc.theWorld==null){wait=10;return;}
        if(phase==1){mc.displayGuiScreen(null);server(()->{for(int x=-4;x<10;x++)for(int z=-3;z<5;z++)world().setBlock(x,79,z,Blocks.stonebrick);world().setBlock(0,80,0,Content.cuttingBoard);world().setBlock(2,80,0,Content.cookingPot);world().setBlock(4,80,0,Content.skillet);world().setBlock(6,80,0,Content.stove);player().setPositionAndUpdate(3,81,2);});phase=2;wait=30;return;}
        if(phase==2){if(!ready){wait=5;return;}open();phase=3;wait=35;return;}
        if(phase==3){if(!ready||!(mc.currentScreen instanceof StationScreen)){wait=5;return;}StationScreen s=(StationScreen)mc.currentScreen;check(s.book.recipes()>0&&s.book.visibleRecipes()>0,"Empty inventory hid all recipes despite the default All filter");benchmark(mc,s);caseIndex++;if(caseIndex<cases.length){phase=2;wait=5;return;}phase=4;wait=5;return;}
        if(phase==4){StationScreen s=(StationScreen)mc.currentScreen;int all=s.book.visibleRecipes();int[] filter=s.book.project(false,13,-5);check(filter!=null&&s.book.click(filter[0],filter[1],0),"Filter cannot be clicked");check(s.book.visibleRecipes()==0,"Craftable-only filter with no food should be empty, as upstream");check(s.book.click(filter[0],filter[1],0)&&s.book.visibleRecipes()==all,"Switching to All did not restore recipes");report.add("PASS: Original craftable-only switch hides unavailable recipes, and All restores them with an empty inventory");if(Boolean.getBoolean("handson.qa.optimized")){int cache=BookCacheChecks.run(mc),mesh=BookMeshChecks.run(mc);report.add("PASS: "+cache+" empty-inventory/cursor/station/cache invariants and "+mesh+" exact original-renderer pixel comparisons passed");}int state=RenderStateChecks.run(mc);report.add("PASS: "+state+" explicit texture/font/hotbar invariants remain intact");mc.displayGuiScreen(null);phase=5;wait=15;return;}
        if(phase==5){check(!KitchenCamera.active()&&mc.renderViewEntity==mc.thePlayer,"Closing station leaked its camera");report.add("PASS: Exiting restores the normal player view");finish(mc);}
    }catch(Throwable t){failed++;report.add("FAIL: "+t);t.printStackTrace();finish(mc);}}
    private void finish(Minecraft mc){done=true;report.add("Failed: "+failed);try{Files.write(mc.mcDataDir.toPath().resolve("performance-checks.txt"),report,StandardCharsets.UTF_8);JsonObject data=new JsonObject();data.add("cases",measures);data.addProperty("failed",failed);data.addProperty("androidTested",false);Files.write(mc.mcDataDir.toPath().resolve("performance.json"),new GsonBuilder().setPrettyPrinting().create().toJson(data).getBytes(StandardCharsets.UTF_8));}catch(Exception e){throw new RuntimeException(e);}mc.shutdown();}
}
