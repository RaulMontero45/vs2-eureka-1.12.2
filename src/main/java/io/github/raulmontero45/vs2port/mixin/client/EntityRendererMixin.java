package io.github.raulmontero45.vs2port.mixin.client;

import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.joml.primitives.AABBic;
import net.minecraft.world.World;
import net.minecraft.world.IBlockAccess;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.block.state.IBlockState;
import io.github.raulmontero45.vs2port.ship.ShipRayTracer;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import io.github.raulmontero45.vs2port.client.ShipDraw;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.client.ShipAim;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.util.math.RayTraceResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.valkyrienskies.core.api.ships.Ship;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {

    /** Using a block needs the point on the block itself, for example to know which half of it was clicked. */
    @Inject(method = "getMouseOver", at = @At("RETURN"))
    private void vs2port$aimAtShipBlock(float partialTicks, CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        ShipAim.findOnShips(mc, partialTicks);
        RayTraceResult aim = mc.objectMouseOver;
        if (mc.world == null || aim == null || aim.typeOfHit != RayTraceResult.Type.BLOCK) return;
        Ship ship = Ships.owning(mc.world, aim.getBlockPos());
        if (ship != null) aim.hitVec = Ships.transform(Ships.worldToShip(ship), aim.hitVec);
    }

    // From behind, who sits on a ship sees all of it. From VS2's MixinCamera

    @ModifyVariable(method = "orientCamera", at = @At(value = "STORE", ordinal = 0), index = 10)
    private double vs2port$zoomOut(double distance) {
        Ship ship = ShipDraw.mounted(Minecraft.getMinecraft().getRenderViewEntity());
        AABBic size = ship == null ? null : ship.getShipAABB();
        if (size == null || !size.isValid()) return distance;
        double sides = (size.maxX() - size.minX() + size.maxY() - size.minY() + size.maxZ() - size.minZ()) / 3.0;
        return distance * Math.max(1, sides * 1.5 * ship.getTransform().getShipToWorldScaling().x() / 4);
    }

    @WrapOperation(method = "orientCamera", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/WorldClient;rayTraceBlocks(Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/RayTraceResult;"))
    private RayTraceResult vs2port$lookThroughOwnShip(WorldClient world, Vec3d from, Vec3d to, Operation<RayTraceResult> original) {
        Ship ship = ShipDraw.mounted(Minecraft.getMinecraft().getRenderViewEntity());
        if (ship == null) return original.call(world, from, to);
        ShipRayTracer.IGNORED.set(ship.getId());
        try {
            return original.call(world, from, to);
        } finally {
            ShipRayTracer.IGNORED.remove();
        }
    }

    /** Far ships are not cut off. From VS2's MixinGameRenderer. */
    @ModifyArg(method = {"setupCameraTransform", "renderWorldPass"}, at = @At(value = "INVOKE", remap = false, target = "Lorg/lwjgl/util/glu/Project;gluPerspective(FFFF)V"), index = 3)
    private float vs2port$seeFarShips(float far) { return ShipDraw.farthest(far); }

    // Rain splashes and sounds on decks. From VS2's world_weather

    @WrapOperation(method = "addRainParticles", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"))
    private IBlockState vs2port$rainOnDeck(World world, BlockPos pos, Operation<IBlockState> original, @Share("deck") LocalRef<ShipBlocksNearby.RainHit> deck) {
        // From one lower, because the deck can end in the lower half of this block
        ShipBlocksNearby.RainHit hit = ShipBlocksNearby.rainHit(world, pos.down());
        deck.set(hit == null || hit.height() < pos.getY() ? null : hit);
        return original.call(world, deck.get() == null ? pos : deck.get().block());
    }

    @WrapOperation(method = "addRainParticles", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/state/IBlockState;getBoundingBox(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/AxisAlignedBB;"))
    private AxisAlignedBB vs2port$deckHeight(IBlockState state, IBlockAccess world, BlockPos pos, Operation<AxisAlignedBB> original, @Share("deck") LocalRef<ShipBlocksNearby.RainHit> deck) {
        return deck.get() == null ? original.call(state, world, pos) : new AxisAlignedBB(0, 0, 0, 1, deck.get().height() - pos.getY(), 1);
    }

    @Inject(method = "drawNameplate", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/renderer/GlStateManager;rotate(FFFF)V"))
    private static void vs2port$nameFacesPlayer(CallbackInfo ci) { ShipDraw.turnBack(); }
}
