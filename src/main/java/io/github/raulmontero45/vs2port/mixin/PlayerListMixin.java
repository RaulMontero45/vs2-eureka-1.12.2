package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.ship.ShipCollision;
import net.minecraft.entity.player.EntityPlayerMP;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.Packet;
import net.minecraft.server.management.PlayerList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerList.class)
public abstract class PlayerListMixin {

    /** Sounds and effects of ship blocks go to the players near the ship, not to those near the place where its blocks are kept. */
    @WrapMethod(method = "sendToAllNearExcept")
    private void vs2port$nearShip(EntityPlayer except, double x, double y, double z, double radius, int dimension, Packet<?> packet, Operation<Void> original) {
        World world = CoreManager.isShipyard((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4) ? DimensionManager.getWorld(dimension) : null;
        Vec3d at = world == null ? new Vec3d(x, y, z) : ShipEntities.toWorld(world, x, y, z);
        original.call(except, at.x, at.y, at.z, radius, dimension, packet);
    }

    /** Who has a bed on a ship wakes up there. */
    @WrapOperation(method = "recreatePlayerEntity(Lnet/minecraft/entity/player/EntityPlayerMP;IZ)Lnet/minecraft/entity/player/EntityPlayerMP;", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/player/EntityPlayer;getBedSpawnLocation(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Z)Lnet/minecraft/util/math/BlockPos;"))
    private BlockPos vs2port$bedOnShip(World world, BlockPos bed, boolean forced, Operation<BlockPos> original) {
        BlockPos place = original.call(world, bed, forced);
        if (place == null || !CoreManager.isShipyard(place.getX() >> 4, place.getZ() >> 4)) return place;
        // Not if the ship is gone
        return Ships.owning(world, place) == null ? null : new BlockPos(ShipEntities.toWorld(world, place.getX() + 0.5, place.getY() + 0.5, place.getZ() + 0.5));
    }

    /** The place above is a whole block, but the deck is at any height, and who wakes up inside it falls through. */
    @WrapOperation(method = "recreatePlayerEntity(Lnet/minecraft/entity/player/EntityPlayerMP;IZ)Lnet/minecraft/entity/player/EntityPlayerMP;", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/player/EntityPlayerMP;setLocationAndAngles(DDDFF)V"))
    private void vs2port$wakeUpOnDeck(EntityPlayerMP player, double x, double y, double z, float yaw, float pitch, Operation<Void> original) {
        original.call(player, x, y, z, yaw, pitch);
        double deck = ShipCollision.onDeck(player, x, y, z);
        if (deck != y) original.call(player, x, deck + 0.05, z, yaw, pitch);
    }
}
