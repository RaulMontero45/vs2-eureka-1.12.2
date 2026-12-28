package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.Packet;
import net.minecraft.server.management.PlayerList;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(PlayerList.class)
public abstract class PlayerListMixin {

    /** Sounds and effects of ship blocks go to the players near the ship, not to those near the place where its blocks are kept. */
    @WrapMethod(method = "sendToAllNearExcept")
    private void vs2port$nearShip(EntityPlayer except, double x, double y, double z, double radius, int dimension, Packet<?> packet, Operation<Void> original) {
        World world = CoreManager.isShipyard((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4) ? DimensionManager.getWorld(dimension) : null;
        Vec3d at = world == null ? new Vec3d(x, y, z) : ShipEntities.toWorld(world, x, y, z);
        original.call(except, at.x, at.y, at.z, radius, dimension, packet);
    }
}
