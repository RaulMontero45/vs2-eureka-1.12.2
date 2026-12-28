package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.eurekaport.client.EurekaClient;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Mod entry point. Everything about ships goes through {@link ShipApi}. */
@Mod(modid = "@{MOD_ID}", name = "@{MOD_NAME}", version = "@{MOD_VERSION}", dependencies = "required-after:vs2port")
public class EurekaPort {

    private static final List<Block> BLOCKS = List.of(HelmBlock.INSTANCE, BalloonBlock.INSTANCE, FloaterBlock.INSTANCE);
    public static final List<Item> ITEMS = new ArrayList<>();

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        // The helm's weight is Eureka's. It gives the other two none, so they have VS2's default
        ShipApi.setBlockWeight(HelmBlock.INSTANCE, 350, 0.5, 0.3);
        ShipApi.setBlockWeight(BalloonBlock.INSTANCE, 1000, 0.5, 0.3);
        ShipApi.setBlockWeight(FloaterBlock.INSTANCE, 1000, 0.5, 0.3);
        Helms.register();
        MinecraftForge.EVENT_BUS.register(this);
        if (event.getSide().isClient()) EurekaClient.register();
    }

    @SubscribeEvent public void onBlocks(RegistryEvent.Register<Block> event) { BLOCKS.forEach(event.getRegistry()::register); }

    @SubscribeEvent
    public void onItems(RegistryEvent.Register<Item> event) {
        for (Block block : BLOCKS) {
            Item item = new ItemBlock(block).setRegistryName(block.getRegistryName());
            ITEMS.add(item);
            event.getRegistry().register(item);
        }
    }
}
