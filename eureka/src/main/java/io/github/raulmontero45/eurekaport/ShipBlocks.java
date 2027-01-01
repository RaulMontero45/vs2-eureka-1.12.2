package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.BlockNames;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockStone;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Finds what belongs to a ship: everything that touches the helm, except for the ground. From Eureka's ShipAssembler (Apache-2.0). */
final class ShipBlocks {


    /** Eureka's assemble_blacklist, as far as this game version has the blocks. */
    private static final Set<Block> GROUND = Set.of(Blocks.NETHERRACK, Blocks.YELLOW_FLOWER, Blocks.RED_FLOWER, Blocks.DOUBLE_PLANT, Blocks.TALLGRASS,
        Blocks.DEADBUSH, Blocks.VINE, Blocks.LEAVES, Blocks.LEAVES2, Blocks.SAPLING, Blocks.SNOW, Blocks.SNOW_LAYER, Blocks.PORTAL, Blocks.END_PORTAL,
        Blocks.END_GATEWAY, Blocks.END_PORTAL_FRAME, Blocks.DIRT, Blocks.GRASS, Blocks.MYCELIUM, Blocks.GRASS_PATH, Blocks.CLAY, Blocks.GRAVEL, Blocks.SAND,
        Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.SOUL_SAND, Blocks.END_STONE, Blocks.BEDROCK, Blocks.ICE, Blocks.PACKED_ICE, Blocks.FROSTED_ICE,
        Blocks.BROWN_MUSHROOM, Blocks.RED_MUSHROOM, Blocks.CACTUS, Blocks.CHORUS_FLOWER, Blocks.CHORUS_PLANT, Blocks.WATERLILY);
    private static final Set<BlockStone.EnumType> POLISHED = Set.of(
        BlockStone.EnumType.GRANITE_SMOOTH, BlockStone.EnumType.DIORITE_SMOOTH, BlockStone.EnumType.ANDESITE_SMOOTH);

    private ShipBlocks() { }

    /** Null if there are too many. Corners count as touching, unless the settings say otherwise. */
    static Set<BlockPos> connectedTo(World world, BlockPos helm) {
        Set<BlockPos> seen = new HashSet<>(List.of(helm));
        Set<BlockPos> found = new HashSet<>(List.of(helm));
        Deque<BlockPos> next = new ArrayDeque<>(List.of(helm));
        while (!next.isEmpty()) {
            BlockPos from = next.poll();
            for (BlockPos to : BlockPos.getAllInBox(from.add(-1, -1, -1), from.add(1, 1, 1))) {
                if (!EurekaConfig.diagonals && from.distanceSq(to) > 1) continue;
                if (!seen.add(to) || !belongs(world.getBlockState(to))) continue;
                found.add(to);
                if (EurekaConfig.maxShipBlocks > 0 && found.size() > EurekaConfig.maxShipBlocks) return null;
                next.add(to);
            }
        }
        return found;
    }

    private static boolean belongs(IBlockState state) {
        if (state.getMaterial() == Material.AIR || state.getMaterial().isLiquid() || GROUND.contains(state.getBlock())
            || BlockNames.has(EurekaConfig.assembleBlacklist, state.getBlock())) return false;
        // Polished stone was put there by someone
        return state.getBlock() != Blocks.STONE || POLISHED.contains(state.getValue(BlockStone.VARIANT));
    }
}
