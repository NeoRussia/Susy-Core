package supersymmetry.common.blocks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import supersymmetry.Supersymmetry;

@Mod.EventBusSubscriber(modid = Supersymmetry.MODID)
public final class SusyLamps {

    public static final EnumMap<EnumDyeColor, BlockLampTrofferSquare> TROFFER_SQUARE = new EnumMap<>(
            EnumDyeColor.class);
    public static final List<Block> BLOCKS = new ArrayList<>();

    private static boolean initialized;

    private SusyLamps() {}

    public static synchronized void ensureInitialized() {
        if (initialized) {
            return;
        }
        initialized = true;
        for (EnumDyeColor color : EnumDyeColor.values()) {
            BlockLampTrofferSquare block = new BlockLampTrofferSquare(color);
            block.setRegistryName("lamp_troffer_square_" + color.getName());
            TROFFER_SQUARE.put(color, block);
            BLOCKS.add(block);
        }
    }

    public static List<Block> getBlocks() {
        ensureInitialized();
        return Collections.unmodifiableList(BLOCKS);
    }

    public static ItemStack getTrofferSquare(EnumDyeColor color, int count) {
        ensureInitialized();
        return new ItemStack(TROFFER_SQUARE.get(color), count);
    }

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        ensureInitialized();
        for (Block block : BLOCKS) {
            event.getRegistry().register(block);
        }
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        ensureInitialized();
        for (Block block : BLOCKS) {
            ItemBlock itemBlock = new ItemBlock(block);
            ResourceLocation name = block.getRegistryName();
            if (name != null) {
                itemBlock.setRegistryName(name);
            }
            event.getRegistry().register(itemBlock);
        }
    }

    @SideOnly(Side.CLIENT)
    public static void registerItemModels() {
        ensureInitialized();
        for (Block block : BLOCKS) {
            Item item = Item.getItemFromBlock(block);
            ModelLoader.setCustomModelResourceLocation(item, 0,
                    new ModelResourceLocation(block.getRegistryName(), "inventory"));
        }
    }

}
