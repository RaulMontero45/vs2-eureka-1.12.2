package io.github.raulmontero45.eurekaport.client;

import io.github.raulmontero45.eurekaport.EurekaPort;
import io.github.raulmontero45.vs2port.AutoTest;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class EurekaClient {

    public static void register() {
        MinecraftForge.EVENT_BUS.register(new EurekaClient());
        AutoTest.MORE.add(() -> new ShipDriveTest(false));
        AutoTest.MORE.add(() -> new ShipDriveTest(true));
    }

    @SubscribeEvent
    public void onModels(ModelRegistryEvent event) {
        for (Item item : EurekaPort.ITEMS) ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation(item.getRegistryName(), "inventory"));
    }
}
