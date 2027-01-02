package io.github.raulmontero45.eurekaport.client;

import io.github.raulmontero45.eurekaport.AssembleTest;
import io.github.raulmontero45.eurekaport.ClimateTest;
import io.github.raulmontero45.eurekaport.DeckTest;
import io.github.raulmontero45.eurekaport.FuelTest;
import io.github.raulmontero45.eurekaport.MobTest;
import io.github.raulmontero45.eurekaport.AddonTest;
import io.github.raulmontero45.eurekaport.AnimalsTest;
import io.github.raulmontero45.eurekaport.ChecklistTest;
import io.github.raulmontero45.eurekaport.SafetyTest;
import io.github.raulmontero45.eurekaport.LongTest;
import io.github.raulmontero45.eurekaport.NumbersTest;
import io.github.raulmontero45.eurekaport.MachinesTest;
import io.github.raulmontero45.eurekaport.ShipLifeTest;
import io.github.raulmontero45.eurekaport.VillageTest;
import io.github.raulmontero45.eurekaport.BlocksTest;
import io.github.raulmontero45.eurekaport.ExtrasTest;
import io.github.raulmontero45.eurekaport.ToolsTest;
import io.github.raulmontero45.eurekaport.SubmarineTest;
import io.github.raulmontero45.eurekaport.TwoPlayersServer;
import io.github.raulmontero45.eurekaport.EurekaPartsTest;
import io.github.raulmontero45.eurekaport.EurekaPort;
import io.github.raulmontero45.eurekaport.HelmBlock;
import io.github.raulmontero45.eurekaport.HelmTile;
import io.github.raulmontero45.vs2port.AutoTest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class EurekaClient {

    public static void register() {
        MinecraftForge.EVENT_BUS.register(new EurekaClient());
        ClientRegistry.bindTileEntitySpecialRenderer(HelmTile.class, new WheelRenderer());
        if (AutoTest.HOST > 0 || AutoTest.JOIN > 0) {
            // These need a second game
            AutoTest.MORE.add(TwoPlayersTest::new);
            if (AutoTest.HOST > 0) TwoPlayersServer.register();
            return;
        }
        AutoTest.MORE.add(() -> new ShipDriveTest(false));
        AutoTest.MORE.add(() -> new ShipDriveTest(true));
        AutoTest.MORE.add(EurekaPartsTest::new);
        AutoTest.MORE.add(AssembleTest::new);
        AutoTest.MORE.add(DeckTest::new);
        AutoTest.MORE.add(ClimateTest::new);
        AutoTest.MORE.add(SubmarineTest::new);
        AutoTest.MORE.add(FuelTest::new);
        AutoTest.MORE.add(MobTest::new);
        AutoTest.MORE.add(ToolsTest::new);
        AutoTest.MORE.add(BlocksTest::new);
        AutoTest.MORE.add(ExtrasTest::new);
        AutoTest.MORE.add(AddonTest::new);
        AutoTest.MORE.add(ShipLifeTest::new);
        AutoTest.MORE.add(VillageTest::new);
        AutoTest.MORE.add(MachinesTest::new);
        AutoTest.MORE.add(AnimalsTest::new);
        AutoTest.MORE.add(SafetyTest::new);
        AutoTest.MORE.add(ChecklistTest::new);
        AutoTest.MORE.add(NumbersTest::new);
        if (Integer.getInteger("vs2port.autotest.long") != null) AutoTest.MORE.add(LongTest::new);
        if (AutoTest.ON) AddonTest.register();
    }

    @SubscribeEvent
    public void onModels(ModelRegistryEvent event) {
        for (Item item : EurekaPort.ITEMS) ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation(item.getRegistryName(), "inventory"));
    }

    /** The wheels are no blocks of their own, so the game doesn't load them. Their textures are all the game's. */
    @SubscribeEvent
    public void onBake(ModelBakeEvent event) {
        for (HelmBlock helm : HelmBlock.ALL) {
            ResourceLocation place = new ResourceLocation("eurekaport", "block/" + helm.getRegistryName().getPath() + "_wheel");
            IModel model = ModelLoaderRegistry.getModelOrLogError(place, "The wheel of a ship helm is missing: " + place);
            WheelRenderer.WHEELS.put(helm, model.bake(model.getDefaultState(), DefaultVertexFormats.BLOCK,
                texture -> Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(texture.toString())));
        }
    }
}
