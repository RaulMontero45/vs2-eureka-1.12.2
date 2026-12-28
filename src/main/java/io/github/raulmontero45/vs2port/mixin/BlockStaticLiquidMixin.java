package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import io.github.raulmontero45.vs2port.ship.Ships;
import java.util.Random;
import net.minecraft.block.BlockStaticLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.valkyrienskies.core.api.ships.Ship;

/** Lava sets fire to ships nearby, and lava on ships to what is around them. From VS2's fire_between_ship_and_world. */
@Mixin(BlockStaticLiquid.class)
public abstract class BlockStaticLiquidMixin {

    @Unique private boolean vs2port$spreading;

    @Inject(method = "updateTick", at = @At("TAIL"))
    private void vs2port$burnAcross(World world, BlockPos pos, IBlockState state, Random random, CallbackInfo ci) {
        if (vs2port$spreading || state.getMaterial() != Material.LAVA) return;
        vs2port$spreading = true;
        try {
            Ship own = Ships.owning(world, pos);
            Vec3d at = own == null ? new Vec3d(pos) : Ships.transform(own.getShipToWorld(), new Vec3d(pos));
            BlockStaticLiquid self = (BlockStaticLiquid) (Object) this;
            if (own != null) self.updateTick(world, new BlockPos(at), state, random);
            for (Vec3d other : ShipBlocksNearby.toNearbyShips(world, at.x, at.y, at.z, 3)) {
                BlockPos there = new BlockPos(other);
                if (own == null || Ships.owning(world, there) != own) self.updateTick(world, there, state, random);
            }
        } finally {
            vs2port$spreading = false;
        }
    }
}
