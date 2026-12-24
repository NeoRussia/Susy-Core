package supersymmetry.client.event;

import java.util.ArrayList;

import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.util.registry.IRegistry;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import supersymmetry.Supersymmetry;
import supersymmetry.client.audio.LampClientManager;
import supersymmetry.client.renderer.block.LampTrofferBakedModel;
import supersymmetry.common.blocks.SusyLamps;

@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = Supersymmetry.MODID, value = Side.CLIENT)
public final class ClientLampEvents {

    private ClientLampEvents() {}

    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        SusyLamps.registerItemModels();
    }

    @SubscribeEvent
    public static void onModelBake(ModelBakeEvent event) {
        IRegistry<ModelResourceLocation, IBakedModel> registry = event.getModelRegistry();
        for (ModelResourceLocation key : new ArrayList<>(registry.getKeys())) {
            if (!Supersymmetry.MODID.equals(key.getNamespace())) {
                continue;
            }
            String path = key.getPath();
            if (!path.startsWith("lamp_troffer_square_") && !path.startsWith("lamp/troffer_square_")) {
                continue;
            }
            IBakedModel original = registry.getObject(key);
            if (original != null && !(original instanceof LampTrofferBakedModel)) {
                registry.putObject(key, new LampTrofferBakedModel(original));
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            LampClientManager.onClientTick();
        }
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        if (event.getWorld() != null && event.getWorld().isRemote) {
            LampClientManager.clear();
        }
    }
}
