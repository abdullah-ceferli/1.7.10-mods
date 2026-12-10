package dev.industrialtechnology.railway;
import net.minecraft.block.Block;import net.minecraft.item.*;import net.minecraft.init.*;import cpw.mods.fml.common.registry.*;import dev.industrialtechnology.core.*;import net.minecraftforge.oredict.*;
public final class RailwayRegistry {
 public static final Block[] solar=new Block[5],stations=new Block[3];public static Block anchor;public static final Item[] trackItems=new Item[RailPath.trackKinds()],stockItems=new Item[6];public static Item coupler,bogie,chassis,motor,boiler;
 public static Item pickupTool;
 public static Block feeder;
 private static final java.util.Map<String,Item> fleet=new java.util.LinkedHashMap<>();
 public static Item fleetItem(String model){return fleet.get(model);}

 public static void register(){for(int i=0;i<5;i++){solar[i]=new dev.industrialtechnology.solar.BlockSolar(i);GameRegistry.registerBlock(solar[i],"solar_"+i);}GameRegistry.registerTileEntity(dev.industrialtechnology.solar.TileSolar.class,"industrialtech:solar_panel");anchor=new BlockRailAnchor();GameRegistry.registerBlock(anchor,"rail_anchor");GameRegistry.registerTileEntity(TileTrack.class,"industrialtech:rail_segment");for(int i=0;i<6;i++){trackItems[i]=new ItemTrack(i);GameRegistry.registerItem(trackItems[i],"track_"+i);stockItems[i]=new ItemRollingStock(StockType.safe(i));GameRegistry.registerItem(stockItems[i],"stock_"+i);}
 for(RailVehicleCatalog.Spec spec:RailVehicleCatalog.all()){
  Item item=new ItemRollingStock(spec);
  fleet.put(spec.id,item);
  GameRegistry.registerItem(item,"rail_"+spec.id);
 }
for(int i=0;i<3;i++){stations[i]=new BlockRailStation(i);GameRegistry.registerBlock(stations[i],"rail_station_"+i);}GameRegistry.registerTileEntity(TileRailStation.class,"industrialtech:rail_station");coupler=part("rail_coupler");bogie=part("rail_bogie");chassis=part("rail_chassis");motor=part("traction_motor");boiler=part("steam_boiler");EntityRegistry.registerModEntity(EntityRollingStock.class,"industrial_rolling_stock",1,IndustrialTechnology.instance,192,2,true);
 EntityRegistry.registerModEntity(RailPassengerSeat.class,"rail_passenger_seat",5,IndustrialTechnology.instance,192,2,false);
 pickupTool = new ItemRailwayPickupTool();
 GameRegistry.registerItem(pickupTool, "rail_pickup_tool");
 for (int shape = RailPath.DESCENDING; shape < trackItems.length; shape++) {
  trackItems[shape] = new ItemTrack(shape);
  GameRegistry.registerItem(trackItems[shape], "track_" + shape);
 }
 feeder = new BlockRailFeeder();
 GameRegistry.registerBlock(feeder, "rail_feeder");
 GameRegistry.registerTileEntity(TileRailFeeder.class, "industrialtech:rail_feeder");
 }
 private static Item part(String name){Item i=new Item().setUnlocalizedName("industrialtech."+name).setTextureName("industrialtech:"+name).setCreativeTab(ModRegistry.TAB);GameRegistry.registerItem(i,name);return i;}
 private static void recipe(ItemStack result,Object... data){GameRegistry.addRecipe(new ShapedOreRecipe(result,data));}
 public static void recipes(){Object steel=OreDictionary.getOres("ingotSteel").isEmpty()?Items.iron_ingot:"ingotSteel";recipe(new ItemStack(solar[0]),"GGG","CRC","III",'G',Blocks.glass,'C',ModRegistry.circuit,'R',Blocks.redstone_block,'I',steel);for(int i=1;i<5;i++)recipe(new ItemStack(solar[i]),"DPD","PCP","DPD",'D',i<2?Items.gold_ingot:i<3?Items.diamond:i<4?Blocks.diamond_block:Items.nether_star,'P',solar[i-1],'C',i<3?ModRegistry.circuit:ModRegistry.capacitorBank);
 recipe(new ItemStack(coupler,2)," I ","IGI"," I ",'I',steel,'G',ModRegistry.gear);recipe(new ItemStack(bogie),"GIG","III","GIG",'I',Blocks.iron_block,'G',ModRegistry.gear);recipe(new ItemStack(chassis),"III","BCB","III",'I',Blocks.iron_block,'B',bogie,'C',coupler);recipe(new ItemStack(motor),"RGR","ICI","RGR",'R',Blocks.redstone_block,'G',Items.gold_ingot,'I',steel,'C',ModRegistry.circuit);recipe(new ItemStack(boiler),"III","IFI","III",'I',Blocks.iron_block,'F',Blocks.furnace);
 recipe(new ItemStack(pickupTool), " C", "S ", 'C', coupler, 'S', Items.stick);
 GameRegistry.addShapelessRecipe(new ItemStack(feeder), stations[0], trackItems[0], Items.gold_ingot);
 GameRegistry.addShapelessRecipe(new ItemStack(trackItems[RailPath.DESCENDING]), trackItems[RailPath.RISING]);
 GameRegistry.addShapelessRecipe(new ItemStack(trackItems[RailPath.RISING]), trackItems[RailPath.DESCENDING]);
 for (int shape = RailPath.DESCENDING + 1; shape < trackItems.length; shape++) {
  Object[] ingredients = new Object[-RailPath.elevationChange(shape)];
  java.util.Arrays.fill(ingredients, Items.stick);
  ingredients[0] = trackItems[RailPath.DESCENDING];
  GameRegistry.addShapelessRecipe(new ItemStack(trackItems[shape]), ingredients);
  GameRegistry.addShapelessRecipe(new ItemStack(trackItems[RailPath.DESCENDING]), trackItems[shape]);
 }
 int variant=0;
 for(RailVehicleCatalog.Spec spec:RailVehicleCatalog.all()){
  Item drive=spec.steam?boiler:spec.handCar()?ModRegistry.gear:spec.behavior().engine()?motor:bogie;
  GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(fleetItem(spec.id)),"DIF","BCB"," G ",'D',new ItemStack(Items.dye,1,variant%16),
      'F',new ItemStack(Items.dye,1,variant/16),'I',steel,'B',bogie,'C',chassis,'G',drive).setMirrored(false));
  variant++;
 }
 for(int i=0;i<6;i++)recipe(new ItemStack(trackItems[i],4),"ISI","ISI","ISI",'I',steel,'S',i==3?Blocks.stone_stairs:i==4?Items.redstone:i==5?Blocks.redstone_block:Blocks.planks);recipe(new ItemStack(stations[0]),"IMI","CKC","III",'I',steel,'M',motor,'C',ModRegistry.circuit,'K',ModRegistry.capacitorBank);for(int i=1;i<3;i++)recipe(new ItemStack(stations[i]),"IHI","CMC","IRI",'I',steel,'H',Blocks.hopper,'C',Blocks.chest,'M',motor,'R',i==1?Items.redstone:Items.gold_ingot);}
}
