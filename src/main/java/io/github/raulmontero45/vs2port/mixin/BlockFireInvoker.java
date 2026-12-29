package io.github.raulmontero45.vs2port.mixin;

import java.util.Random;
import net.minecraft.block.BlockFire;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(BlockFire.class)
public interface BlockFireInvoker {

    // Forge has added this one
    @Invoker(value = "tryCatchFire", remap = false)
    void vs2port$tryCatchFire(World world, BlockPos pos, int chance, Random random, int age, EnumFacing face);

    @Invoker("getNeighborEncouragement")
    int vs2port$getNeighborEncouragement(World world, BlockPos pos);

    @Invoker("canDie")
    boolean vs2port$canDie(World world, BlockPos pos);
}
