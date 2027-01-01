package io.github.raulmontero45.vs2port.client;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.init.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.client.audio.ITickableSound;
import java.util.WeakHashMap;
import java.util.Map;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.mixin.client.ParticleAccessor;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.Ships;
import java.util.Random;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3d;
import org.joml.primitives.AABBd;
import org.joml.primitives.AABBic;
import org.valkyrienskies.core.api.ships.Ship;

/** Sounds and particles of ship blocks, which the game makes where the blocks are kept instead of where the ship appears. */
public final class ShipEffects {

    private static final Random RANDOM = new Random();

    private static final Map<ISound, Vec3d> SOUND_PLACES = new WeakHashMap<>();

    private ShipEffects() { }

    /** Where a sound comes from right now, or null if it isn't from a ship. */
    public static Vec3d placeOf(ISound sound) {
        Minecraft mc = Minecraft.getMinecraft();
        // The sound system starts before the mods do
        if (mc.world == null || !CoreManager.isShipyard(MathHelper.floor(sound.getXPosF()) >> 4, MathHelper.floor(sound.getZPosF()) >> 4)) return null;
        Vec3d kept = new Vec3d(sound.getXPosF(), sound.getYPosF(), sound.getZPosF());
        Ship ship = Ships.owning(mc.world, new BlockPos(kept));
        return ship == null ? null : Ships.transform(Ships.shipToWorld(ship), kept);
    }

    /** For the doppler effect, like in VS2: how far this moved since the last tick. Null if the sound stays where it is made. */
    public static Vector3d speedOf(ISound sound, Vec3d onShip) {
        if (!VS2Config.enableDopplerEffect || sound.getAttenuationType() == ISound.AttenuationType.NONE) return null;
        if (onShip == null && !(sound instanceof ITickableSound)) return null;
        Vec3d now = onShip == null ? new Vec3d(sound.getXPosF(), sound.getYPosF(), sound.getZPosF()) : onShip;
        Vec3d before = SOUND_PLACES.put(sound, now);
        return before == null ? new Vector3d() : scaled(now.subtract(before));
    }

    /** The same for the player, called every tick. */
    public static Vector3d speedOfListener() {
        Entity player = Minecraft.getMinecraft().player;
        return player == null ? new Vector3d() : scaled(new Vec3d(player.posX - player.prevPosX, player.posY - player.prevPosY, player.posZ - player.prevPosZ));
    }

    /** The sound library wants blocks per second. */
    private static Vector3d scaled(Vec3d perTick) { return new Vector3d(perTick.x, perTick.y, perTick.z).mul(20 * VS2Config.dopplerEffectScale); }

    public static void bringToWorld(Particle particle) {
        ParticleAccessor access = (ParticleAccessor) particle;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) return;
        Vec3d kept = new Vec3d(access.vs2port$getX(), access.vs2port$getY(), access.vs2port$getZ());
        Ship ship = Ships.owning(mc.world, new BlockPos(kept));
        if (ship == null) return;
        Vec3d at = Ships.transform(Ships.shipToWorld(ship), kept);
        particle.setPosition(at.x, at.y, at.z);
        access.vs2port$setPrevX(at.x);
        access.vs2port$setPrevY(at.y);
        access.vs2port$setPrevZ(at.z);
        Vector3d speed = ShipEntities.speedToWorld(ship, kept, access.vs2port$getMotionX(), access.vs2port$getMotionY(), access.vs2port$getMotionZ());
        access.vs2port$setMotionX(speed.x);
        access.vs2port$setMotionY(speed.y);
        access.vs2port$setMotionZ(speed.z);
    }

    /** These particles get their color in place of a speed, so it must not be turned. */
    public static boolean usesSpeedAsColor(int particle) {
        return particle == EnumParticleTypes.REDSTONE.getParticleID() || particle == EnumParticleTypes.NOTE.getParticleID()
            || particle == EnumParticleTypes.SPELL_MOB.getParticleID() || particle == EnumParticleTypes.SPELL_MOB_AMBIENT.getParticleID();
    }

    /** The game picks random blocks around the player every tick and lets them smoke, drip or crackle. The numbers are VS2's. */
    public static void animate(WorldClient world) {
        Vec3d player = Minecraft.getMinecraft().player.getPositionVector();
        for (Ship ship : Ships.touching(world, around(player, 32))) {
            animate(world, ship, player, 32);
            animate(world, ship, player, 16);
        }
    }

    private static AxisAlignedBB around(Vec3d middle, double reach) {
        return new AxisAlignedBB(middle.x, middle.y, middle.z, middle.x, middle.y, middle.z).grow(reach);
    }

    private static void animate(WorldClient world, Ship ship, Vec3d player, int reach) {
        AABBic size = ship.getShipAABB();
        if (size == null) return;
        AABBd near = new AABBd(player.x - reach, player.y - reach, player.z - reach, player.x + reach, player.y + reach, player.z + reach)
            .transform(ship.getWorldToShip());
        int minX = Math.max(size.minX(), MathHelper.floor(near.minX));
        int minY = Math.max(size.minY(), MathHelper.floor(near.minY));
        int minZ = Math.max(size.minZ(), MathHelper.floor(near.minZ));
        int sizeX = Math.min(size.maxX(), MathHelper.floor(near.maxX) + 1) - minX;
        int sizeY = Math.min(size.maxY(), MathHelper.floor(near.maxY) + 1) - minY;
        int sizeZ = Math.min(size.maxZ(), MathHelper.floor(near.maxZ) + 1) - minZ;
        if (sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) return;
        double wanted = (double) sizeX * sizeY * sizeZ * 668 / (reach * reach * reach);
        int count = (int) wanted + (RANDOM.nextDouble() < wanted - (int) wanted ? 1 : 0);
        for (int i = 0; i < count; i++) {
            BlockPos pos = new BlockPos(minX + RANDOM.nextInt(sizeX), minY + RANDOM.nextInt(sizeY), minZ + RANDOM.nextInt(sizeZ));
            IBlockState state = world.getBlockState(pos);
            state.getBlock().randomDisplayTick(state, world, pos, RANDOM);
            if (state.getBlock() == Blocks.BARRIER && seesBarriers()) world.spawnParticle(EnumParticleTypes.BARRIER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0, 0, 0);
        }
    }

    private static boolean seesBarriers() {
        EntityPlayer player = Minecraft.getMinecraft().player;
        return player != null && player.isCreative() && (player.getHeldItemMainhand().getItem() == Item.getItemFromBlock(Blocks.BARRIER) || player.getHeldItemOffhand().getItem() == Item.getItemFromBlock(Blocks.BARRIER));
    }
}
