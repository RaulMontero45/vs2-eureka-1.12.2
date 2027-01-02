package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.ArrayList;
import java.util.List;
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
    /** Of a mod that calculates nonsense. */
    static final List<Block> HEAVY = new ArrayList<>();

    private TestBlocks() { }

    static void register(IForgeRegistry<Block> blocks) {
        ResourceLocation water = new ResourceLocation("blocks/water_still");
        Fluid fluid = new Fluid("eurekaport_test_mercury", water, water).setDensity(13600);
        FluidRegistry.registerFluid(fluid);
        mercury = new BlockFluidClassic(fluid, Material.WATER).setRegistryName("eurekaport", "test_mercury");
        balloon = new AddonBalloon();
        blocks.registerAll(mercury, balloon);
        for (String name : new String[] {"none", "endless", "negative", "failing", "slippery"}) {
            Block block = new Block(Material.ROCK).setRegistryName("eurekaport", "test_" + name);
            blocks.register(block);
            HEAVY.add(block);
        }
        ShipApi.setBlockWeight(HEAVY.get(0), Double.NaN, 0.5, 0.3);
        ShipApi.setBlockWeight(HEAVY.get(1), Double.POSITIVE_INFINITY, 0.5, 0.3);
        ShipApi.setBlockWeight(HEAVY.get(2), state -> -500, 0.5, 0.3);
        ShipApi.setBlockWeight(HEAVY.get(3), state -> { throw new IllegalStateException("This test's weight fails"); }, 0.5, 0.3);
        ShipApi.setBlockWeight(HEAVY.get(4), 700, Double.NaN, -1);
    }
}
