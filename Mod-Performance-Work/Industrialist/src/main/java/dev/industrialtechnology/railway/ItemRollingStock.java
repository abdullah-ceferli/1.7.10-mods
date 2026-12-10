package dev.industrialtechnology.railway;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import dev.industrialtechnology.core.ModRegistry;
import java.util.List;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;

public final class ItemRollingStock extends Item {
    public final StockType type;
    private final RailVehicleCatalog.Spec variant;

    ItemRollingStock(StockType type) {
        this(type, null);
    }

    ItemRollingStock(RailVehicleCatalog.Spec variant) {
        this(variant.behavior(), variant);
    }

    private ItemRollingStock(StockType type, RailVehicleCatalog.Spec variant) {
        this.type = type;
        this.variant = variant;
        setMaxStackSize(1);
        setUnlocalizedName("industrialtech." + (variant == null ? "stock_" + type.ordinal() : "rail_" + variant.id));
        setTextureName("industrialtech:rail_stock/" + model().id);
        if (variant != null) setCreativeTab(ModRegistry.TAB);
    }

    private RailVehicleCatalog.Spec model() {
        return variant == null ? RailVehicleCatalog.forSave(type, "") : variant;
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        return model().title;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubItems(Item item, CreativeTabs tab, List result) {
        if (variant != null) super.getSubItems(item, tab, result);
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z,
                             int side, float hitX, float hitY, float hitZ) {
        if (world.isRemote) return true;
        if (!player.canPlayerEdit(x, y, z, side, stack)) return false;
        TrackWorld.Cursor cursor = TrackWorld.nearest(world, x + hitX, y + hitY, z + hitZ, 4);
        if (cursor == null) {
            player.addChatMessage(new ChatComponentText("Place near the centerline of an Industrial railway segment."));
            return false;
        }
        EntityRollingStock train = new EntityRollingStock(world, type, cursor, player.getUniqueID());
        train.restoreItem(stack);
        if (variant != null && (!stack.hasTagCompound() || train.model() != variant)) {
            train.useModel(variant);
        }
        train.owner = player.getUniqueID();
        train.front = train.rear = null;
        train.rail = cursor;
        train.pose();
        if (!train.safeAt(cursor)) {
            player.addChatMessage(new ChatComponentText("The whole vehicle needs connected, loaded track and room to pass."));
            return false;
        }
        if (!world.getEntitiesWithinAABB(EntityRollingStock.class, train.boundingBox.expand(.1, 0, .1)).isEmpty()) {
            player.addChatMessage(new ChatComponentText("Another vehicle occupies that position."));
            return false;
        }
        if (!world.spawnEntityInWorld(train)) return false;
        if (!player.capabilities.isCreativeMode) stack.stackSize--;
        return true;
    }

    @Override
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        lines.add(String.format(java.util.Locale.ROOT, "Standard gauge • %.1f m long", variant == null ? type.length : variant.length));
        if (model().seatCount() > 0) lines.add(model().seatCount() + " seats • Right-click to board");
        else if (type == StockType.FREIGHT) lines.add(WagonInventory.SLOTS + " freight slots • Right-click to open");
        else lines.add("Right-click to drive • Sneak-right-click for controls");
        lines.add("Sneak-hit while stopped and uncoupled to pack up");
    }
}
