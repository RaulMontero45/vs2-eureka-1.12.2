package io.github.raulmontero45.vs2port.ship;

import java.util.Random;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.init.Blocks;
import net.minecraft.block.material.Material;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import org.valkyrienskies.core.api.ships.Ship;

/** Snow, ice and lightning on ships. From VS2's world_weather and CompatUtil. */
public final class ShipWeather {

    /** Nothing ever falls here. */
    private static final BlockPos NOWHERE = new BlockPos(0, -1, 0);

    private ShipWeather() { }

    /** The block in the world where this block is, which is the same one if it is not on a ship. */
    public static BlockPos toWorld(World world, BlockPos pos) {
        Ship ship = Ships.owning(world, pos);
        return ship == null ? pos : toWorld(ship, pos);
    }

    private static BlockPos toWorld(Ship ship, BlockPos pos) { return new BlockPos(Ships.transform(ship.getShipToWorld(), center(pos))); }
    private static BlockPos toShip(Ship ship, BlockPos pos) { return new BlockPos(Ships.transform(ship.getWorldToShip(), center(pos))); }
    private static Vec3d center(BlockPos pos) { return new Vec3d(pos).add(0.5, 0.5, 0.5); }

    /** Where snow falls in this column. Ships do not keep it from each other or from the world, but the world does keep it from ships. */
    public static BlockPos snowHeight(World world, BlockPos column) {
        BlockPos top = world.getChunk(column).getPrecipitationHeight(column);
        Ship ship = Ships.owning(world, column);
        if (ship == null) return top;
        BlockPos there = toWorld(ship, top);
        // Newer versions see nothing where the ground is not loaded. Here, asking would load it, along the whole way of a ship that flies alone
        if (!world.isBlockLoaded(there)) return top;
        return world.getChunk(there).getPrecipitationHeight(there).getY() > there.getY() ? NOWHERE : top;
    }

    /** Lamps in the world add to those on the ship. */
    public static int light(World world, EnumSkyBlock kind, BlockPos pos, int onShip) {
        Ship ship = Ships.owning(world, pos);
        if (ship == null) return onShip;
        int inWorld = world.getLightFor(kind, toWorld(ship, pos));
        return kind == EnumSkyBlock.BLOCK ? Math.min(15, onShip + inWorld) : Math.min(onShip, inWorld);
    }

    /** Where lightning meant for this column of a ship strikes in the world. Null if it is not one of a ship. */
    public static BlockPos lightningTarget(World world, BlockPos column) {
        Ship ship = Ships.owning(world, column);
        if (ship == null) return null;
        BlockPos there = toWorld(ship, world.getChunk(column).getPrecipitationHeight(column));
        return ShipBlocksNearby.rainHeight(world, there);
    }

    /** Lets lightning move along with the ship, and sets fire to it. The bolt itself only does that to the world. */
    public static void attach(EntityLightningBolt bolt, Chunk chunk, boolean effectOnly) {
        World world = bolt.world;
        Ship ship = Ships.owning(world, chunk.getPos().getBlock(8, 0, 8));
        if (ship == null) return;
        ((ShipRider) bolt).vs2port$setShip(ship.getId());
        // The same as in the bolt's constructor
        EnumDifficulty difficulty = world.getDifficulty();
        if (effectOnly || !world.getGameRules().getBoolean("doFireTick") || difficulty != EnumDifficulty.NORMAL && difficulty != EnumDifficulty.HARD) return;
        BlockPos pos = strikes(bolt, new BlockPos(bolt));
        Random random = world.rand;
        burn(world, pos);
        for (int i = 0; i < 4; i++) burn(world, pos.add(random.nextInt(3) - 1, random.nextInt(3) - 1, random.nextInt(3) - 1));
    }

    private static void burn(World world, BlockPos pos) {
        if (world.getBlockState(pos).getMaterial() == Material.AIR && Blocks.FIRE.canPlaceBlockAt(world, pos)) world.setBlockState(pos, Blocks.FIRE.getDefaultState());
    }

    /** The block on the bolt's ship, or the same one if it struck no ship. */
    public static BlockPos strikes(EntityLightningBolt bolt, BlockPos pos) {
        Long id = ((ShipRider) bolt).vs2port$getShip();
        Ship ship = id == null || Ships.of(bolt.world) == null ? null : Ships.of(bolt.world).getById(id);
        return ship == null ? pos : toShip(ship, pos);
    }
}
