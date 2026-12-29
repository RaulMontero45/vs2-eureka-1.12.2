package io.github.raulmontero45.vs2port.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.BiomeColorHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.valkyrienskies.core.api.ships.Ship;

/** Grass and leaves on ships get the color of the place where the ship is. */
@Mixin(BiomeColorHelper.class)
public abstract class BiomeColorHelperMixin {

    @WrapMethod(method = "getGrassColorAtPos")
    private static int vs2port$grass(IBlockAccess world, BlockPos pos, Operation<Integer> original) { return vs2port$color(world, pos, original); }

    @WrapMethod(method = "getFoliageColorAtPos")
    private static int vs2port$foliage(IBlockAccess world, BlockPos pos, Operation<Integer> original) { return vs2port$color(world, pos, original); }

    @WrapMethod(method = "getWaterColorAtPos")
    private static int vs2port$water(IBlockAccess world, BlockPos pos, Operation<Integer> original) { return vs2port$color(world, pos, original); }

    private static int vs2port$color(IBlockAccess world, BlockPos pos, Operation<Integer> original) {
        Minecraft mc = Minecraft.getMinecraft();
        Ship ship = VS2Config.fixBlockTinting && mc.world != null ? Ships.owning(mc.world, pos) : null;
        if (ship == null) return original.call(world, pos);
        return original.call(mc.world, new BlockPos(Ships.transform(ship.getShipToWorld(), new Vec3d(pos))));
    }
}
