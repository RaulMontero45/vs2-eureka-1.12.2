package io.github.raulmontero45.vs2port.block;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/** One of them carries the whole weight of its ship. From VS2's TestAntigravBlock. */
final class AntigravBlock extends Block {

    AntigravBlock() {
        super(Material.ROCK);
        DebugBlocks.setUp(this, "test_antigrav", SoundType.STONE, 1, 120);
    }

    @Override public boolean hasTileEntity(IBlockState state) { return true; }
    @Override public TileEntity createTileEntity(World world, IBlockState state) { return new AntigravTile(); }
}
