package io.github.raulmontero45.eurekaport;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.registries.IForgeRegistry;

/** What another mod could add. Only there while testing. */
final class TestBlocks {

    static final class AddonBalloon extends BalloonBlock {
        AddonBalloon() { super("eurekaport", "test_balloon"); }
    }

    static Block balloon;
    static Block mercury;

    private TestBlocks() { }

    static void register(IForgeRegistry<Block> blocks) {
        ResourceLocation water = new ResourceLocation("blocks/water_still");
        Fluid fluid = new Fluid("eurekaport_test_mercury", water, water).setDensity(13600);
        FluidRegistry.registerFluid(fluid);
        mercury = new BlockFluidClassic(fluid, Material.WATER).setRegistryName("eurekaport", "test_mercury");
        balloon = new AddonBalloon();
        blocks.registerAll(mercury, balloon);
    }
}
