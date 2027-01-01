package io.github.raulmontero45.eurekaport;

import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraft.world.World;
import net.minecraft.util.math.RayTraceResult;
import io.github.raulmontero45.eurekaport.client.EurekaClient;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.oredict.OreDictionary;

/** Mod entry point. Everything about ships goes through {@link ShipApi}. */
@Mod(modid = "@{MOD_ID}", name = "@{MOD_NAME}", version = "@{MOD_VERSION}", dependencies = "required-after:vs2port")
public class EurekaPort {

    @Mod.Instance
    public static EurekaPort instance;

    static final CreativeTabs TAB = new CreativeTabs("eurekaport") {
        @Override public ItemStack createIcon() { return new ItemStack(HelmBlock.OAK); }
    };

    private static final List<Block> BLOCKS = new ArrayList<>();
    public static final List<Item> ITEMS = new ArrayList<>();

    static {
        BLOCKS.addAll(HelmBlock.ALL);
        BLOCKS.addAll(List.of(AnchorBlock.INSTANCE, EngineBlock.INSTANCE, FloaterBlock.INSTANCE, BallastBlock.INSTANCE));
        BLOCKS.addAll(BalloonBlock.ALL);
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        // The weights are Eureka's. Its balloons count as wool, and floaters have VS2's default
        for (Block helm : HelmBlock.ALL) ShipApi.setBlockWeight(helm, 350, 0.5, 0.3);
        for (Block balloon : BalloonBlock.ALL) ShipApi.setBlockWeight(balloon, 500, 0.6, 0.5);
        ShipApi.setBlockWeight(FloaterBlock.INSTANCE, 1000, 0.5, 0.3);
        ShipApi.setBlockWeight(EngineBlock.INSTANCE, 3200, 0.5, 0.3);
        ShipApi.setBlockWeight(AnchorBlock.INSTANCE, 8840, 0.5, 0.3);
        ShipApi.setBlockWeight(BallastBlock.INSTANCE, BallastBlock::weight, 0.5, 0.3);
        GameRegistry.registerTileEntity(HelmTile.class, new ResourceLocation("eurekaport", "ship_helm"));
        GameRegistry.registerTileEntity(EngineTile.class, new ResourceLocation("eurekaport", "engine"));
        NetworkRegistry.INSTANCE.registerGuiHandler(this, new EurekaGui());
        Helms.register();
        MinecraftForge.EVENT_BUS.register(this);
        if (event.getSide().isClient()) EurekaClient.register();
        else if (Boolean.getBoolean("vs2port.autotest.server")) TwoPlayersServer.register();
    }

    @SubscribeEvent
    public void onBlocks(RegistryEvent.Register<Block> event) {
        BLOCKS.forEach(event.getRegistry()::register);
        if (Boolean.getBoolean("vs2port.autotest")) TestBlocks.register(event.getRegistry());
        for (Block helm : HelmBlock.ALL) Blocks.FIRE.setFireInfo(helm, 5, 20);
        for (Block balloon : BalloonBlock.ALL) Blocks.FIRE.setFireInfo(balloon, 30, 60);
        Blocks.FIRE.setFireInfo(FloaterBlock.INSTANCE, 5, 20);
    }

    @SubscribeEvent
    public void onItems(RegistryEvent.Register<Item> event) {
        for (Block block : BLOCKS) {
            Item item = new ItemBlock(block).setRegistryName(block.getRegistryName());
            ITEMS.add(item);
            event.getRegistry().register(item);
            // For the recipes that dye any balloon
            if (block instanceof BalloonBlock) OreDictionary.registerOre("eurekaBalloon", item);
        }
    }

    /** Eureka's onProjectileHit. The game itself only tells blocks about arrows. */
    @SubscribeEvent
    public void onHit(ProjectileImpactEvent event) {
        RayTraceResult hit = event.getRayTraceResult();
        World world = event.getEntity().world;
        if (world.isRemote || hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) return;
        if (world.getBlockState(hit.getBlockPos()).getBlock() instanceof BalloonBlock balloon) balloon.pop(world, hit.getBlockPos());
    }
}
