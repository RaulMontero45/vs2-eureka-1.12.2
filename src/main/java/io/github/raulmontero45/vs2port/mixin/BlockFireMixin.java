package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import java.util.List;
import java.util.Random;
import net.minecraft.block.BlockFire;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fire spreads between ships and what is around them, and goes out in the water there. From VS2's FireMixin. */
@Mixin(BlockFire.class)
public abstract class BlockFireMixin {

    @Inject(method = "updateTick", at = @At("TAIL"))
    private void vs2port$burnAcross(World world, BlockPos pos, IBlockState state, Random random, CallbackInfo ci) {
        // VS2 forgets this setting
        if (!world.getGameRules().getBoolean("doFireTick")) return;
        List<BlockPos> places = ShipBlocksNearby.across(world, pos, 3);
        if (places.isEmpty()) return;
        BlockFireInvoker self = (BlockFireInvoker) this;
        int age = state.getValue(BlockFire.AGE);
        for (BlockPos there : places) {
            vs2port$goOut(world, pos, there);
            boolean rain = world.isRainingAt(there);
            int wet = rain ? -50 : 0;
            self.vs2port$tryCatchFire(world, pos.east(), 300 + wet, random, age, EnumFacing.WEST);
            self.vs2port$tryCatchFire(world, pos.west(), 300 + wet, random, age, EnumFacing.EAST);
            self.vs2port$tryCatchFire(world, pos.down(), 250 + wet, random, age, EnumFacing.UP);
            self.vs2port$tryCatchFire(world, pos.up(), 250 + wet, random, age, EnumFacing.DOWN);
            self.vs2port$tryCatchFire(world, pos.north(), 300 + wet, random, age, EnumFacing.SOUTH);
            self.vs2port$tryCatchFire(world, pos.south(), 300 + wet, random, age, EnumFacing.NORTH);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = -1; y <= 4; y++) {
                if (x == 0 && y == 0 && z == 0) continue;
                BlockPos next = there.add(x, y, z);
                int encouragement = self.vs2port$getNeighborEncouragement(world, next);
                if (encouragement <= 0) continue;
                int chance = (encouragement + 40 + world.getDifficulty().getId() * 7) / (age + 30);
                if (rain) chance /= 2;
                if (chance > 0 && random.nextInt(y > 1 ? 100 + (y - 1) * 100 : 100) <= chance && (!world.isRaining() || !self.vs2port$canDie(world, next))) {
                    world.setBlockState(next, Blocks.FIRE.getDefaultState().withProperty(BlockFire.AGE, Math.min(15, age + random.nextInt(5) / 4)), 3);
                }
            }
        }
    }

    @Inject(method = "onBlockAdded", at = @At("HEAD"))
    private void vs2port$goOutInWater(World world, BlockPos pos, IBlockState state, CallbackInfo ci) {
        for (BlockPos there : ShipBlocksNearby.across(world, pos, 1)) vs2port$goOut(world, pos, there);
    }

    @Unique
    private static void vs2port$goOut(World world, BlockPos fire, BlockPos there) {
        if (world.getBlockState(there).getMaterial() == Material.WATER) world.setBlockToAir(fire);
    }
}
