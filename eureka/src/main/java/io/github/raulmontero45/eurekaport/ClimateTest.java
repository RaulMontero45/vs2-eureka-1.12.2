package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.AutoTest;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.ship.ShipWeather;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import net.minecraft.block.BlockVine;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntityEnchantmentTable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import org.joml.primitives.AABBdc;
import org.joml.primitives.AABBic;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;

/** Snow, ice, lightning, mobs, liquids, fire and more on ships high above snowy land. Everything happens on the server. */
public final class ClimateTest implements AutoTest.Step {

    private static final BlockPos AT = new BlockPos(408, 190, -392);
    private static final BlockPos TOWER = AT.add(0, 0, 40);
    private static final int MAX_TICKS = 1200;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final Random random = new Random(1);
    private volatile Boolean result;
    private volatile boolean busy;
    private int ticks;
    private int step;
    private boolean bad;
    private BlockPos deck;
    private BlockPos tower;
    private EntityPig onIce;
    private EntityPig onPlanks;
    private Vec3d iceFrom;
    private Vec3d planksFrom;

    @Override
    public Boolean tick() {
        if (result != null || busy) return result;
        busy = true;
        mc.getIntegratedServer().addScheduledTask(() -> {
            try {
                ticks++;
                run(mc.getIntegratedServer().getWorld(0), mc.getIntegratedServer().getPlayerList().getPlayers().get(0));
                if (result == null && ticks > MAX_TICKS) {
                    say(false, "step " + step + " took too long");
                    finish();
                }
            } catch (Exception e) {
                VS2Port.LOGGER.error("[climate test] FAILED in step " + step, e);
                result = false;
            } finally {
                busy = false;
            }
        });
        return null;
    }

    private void run(WorldServer world, EntityPlayerMP player) throws Exception {
        switch (step) {
            case 0: build(world, player); next(); return;
            case 1: if (ticks < 60) return; climate(world); next(); return;
            case 2: {
                // One block per second or so
                int snow = 0;
                int covered = 0;
                for (BlockPos pos : BlockPos.getAllInBox(deck.add(-4, 1, -4), deck.add(4, 1, 4))) {
                    if (world.getBlockState(pos).getBlock() != Blocks.SNOW_LAYER) continue;
                    if (pos.getX() >= deck.getX() + 2) covered++; else snow++;
                }
                if (snow < 4 && ticks < 900) return;
                if (snow < 4) explain(world, player);
                say(snow >= 4, snow + " blocks of snow on the ship after " + ticks + " ticks");
                say(covered == 0, covered + " blocks of snow below the roof");
                melt(world);
                lightning(world);
                liquids(world);
                fire(world);
                next();
                return;
            }
            case 3:
                // Not earlier, because lightning turns pigs into zombies
                if (ticks == 30) slide(world);
                if (ticks == 45) {
                    double ice = onIce.getPositionVector().distanceTo(iceFrom);
                    double planks = onPlanks.getPositionVector().distanceTo(planksFrom);
                    say(!onIce.isDead && !onPlanks.isDead && planks > 0.1 && ice > planks * 1.5, "a pig slid " + ice + " on ice and " + planks + " on planks");
                    onIce.setDead();
                    onPlanks.setDead();
                }
                if (ticks < 70) return;
                flowed(world);
                enchant(world, player);
                border(world);
                night(world, player);
                next();
                return;
            case 4: {
                Ship ship = ShipApi.shipAt(world, tower);
                AABBdc box = ship.getWorldAABB();
                List<EntityLiving> mobs = world.getEntitiesWithinAABB(EntityLiving.class, new AxisAlignedBB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).grow(2));
                if (mobs.isEmpty() && ticks < MAX_TICKS - 10) return;
                say(!mobs.isEmpty(), "mobs on the ship after " + ticks + " ticks: " + mobs);
                finish();
                return;
            }
            default: throw new IllegalStateException();
        }
    }

    private void build(WorldServer world, EntityPlayerMP player) {
        world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
        world.getMinecraftServer().setDifficultyForAllWorlds(EnumDifficulty.NORMAL);
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(AT.add(-4, 0, -4), AT.add(4, 0, 4))) all.add(pos.toImmutable());
        for (BlockPos pos : all) world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
        // For the space below and above
        for (int y : new int[] {-3, 6}) {
            world.setBlockState(AT.add(-4, y, -4), Blocks.PLANKS.getDefaultState());
            all.add(AT.add(-4, y, -4));
        }
        // Snow has to look at the climate here, and not where the ship's blocks are kept
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 5; z++) {
            Arrays.fill(world.getChunk((AT.getX() >> 4) + x, (AT.getZ() >> 4) + z).getBiomeArray(), (byte) Biome.getIdForBiome(Biomes.ICE_PLAINS));
        }
        ServerShip ship = (ServerShip) ShipApi.makeShip(world, all);
        ship.setStatic(true);
        deck = new BlockPos(ShipApi.toShip(ship, new Vec3d(AT).add(0.5, 0.5, 0.5)));
        // A roof that belongs to the world, above a part of the ship
        for (BlockPos pos : BlockPos.getAllInBox(AT.add(2, 12, -6), AT.add(6, 12, 6))) world.setBlockState(pos, Blocks.PLANKS.getDefaultState());

        // Dark floors above each other, for monsters
        List<BlockPos> floors = new ArrayList<>();
        for (int floor = 0; floor < 8; floor++)
            for (BlockPos pos : BlockPos.getAllInBox(TOWER.add(-7, floor * 3, -7), TOWER.add(7, floor * 3, 7))) floors.add(pos.toImmutable());
        for (int y = 0; y < 22; y++) floors.add(TOWER.add(0, y, 0));
        for (BlockPos pos : floors) world.setBlockState(pos, Blocks.STONE.getDefaultState(), 2);
        ServerShip second = (ServerShip) ShipApi.makeShip(world, floors);
        second.setStatic(true);
        tower = new BlockPos(ShipApi.toShip(second, new Vec3d(TOWER).add(0.5, 0.5, 0.5)));

        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.connection.setPlayerLocation(AT.getX() + 0.5, AT.getY() + 20, AT.getZ() + 0.5, 0, 20);
        world.setWorldTime(6000);
    }

    /** Everything that snow depends on, for when none falls. */
    private void explain(WorldServer world, EntityPlayerMP player) {
        List<String> ticking = new ArrayList<>();
        world.getPlayerChunkMap().getChunkIterator().forEachRemaining(chunk -> {
            if (Math.abs(chunk.x - (deck.getX() >> 4)) < 3 && Math.abs(chunk.z - (deck.getZ() >> 4)) < 3) ticking.add(chunk.x + " " + chunk.z);
        });
        VS2Port.LOGGER.info("[climate test] raining {} strength {} for {} clear {}, deck in chunk {} {}, chunks that tick: {}, player at {}, spectator {}", world.getWorldInfo().isRaining(), world.getRainStrength(1),
            world.getWorldInfo().getRainTime(), world.getWorldInfo().getCleanWeatherTime(), deck.getX() >> 4, deck.getZ() >> 4, ticking, player.getPositionVector(), player.isSpectator());
        for (int x = -4; x <= 0; x += 2) {
            BlockPos top = world.getChunk(deck).getPrecipitationHeight(deck.add(x, 0, -2));
            BlockPos there = new BlockPos(ShipApi.toWorld(world, new Vec3d(top).add(0.5, 0.5, 0.5)));
            VS2Port.LOGGER.info("[climate test] deck {} top {} is {} in the world, whose top is {}, light {} on the ship and {} there, snow could fall {} and with light {}, block {}", deck, top, there,
                world.getChunk(there).getPrecipitationHeight(there), world.getLightFor(net.minecraft.world.EnumSkyBlock.BLOCK, top), world.getLightFor(net.minecraft.world.EnumSkyBlock.BLOCK, there),
                world.canSnowAt(top, false), world.canSnowAt(top, true), world.getBlockState(top));
        }
    }

    private void climate(WorldServer world) {
        BlockPos water = deck.add(0, 1, 0);
        for (BlockPos pos : BlockPos.getAllInBox(water.add(-1, 0, -1), water.add(1, 0, 1))) world.setBlockState(pos, Blocks.PLANKS.getDefaultState(), 2);
        world.setBlockState(water, Blocks.WATER.getDefaultState(), 2);
        VS2Port.LOGGER.info("[climate test] the biome at the ship is {}, and where its blocks are kept {}",
            world.getBiome(AT).getRegistryName(), world.getBiome(deck).getRegistryName());
        say(world.canSnowAt(deck.add(-3, 1, -2), false), "it is cold enough for snow");
        say(world.canBlockFreezeNoWater(water), "water on the ship freezes");
        BlockPos lamp = AT.add(0, 3, 0);
        world.setBlockState(lamp, Blocks.GLOWSTONE.getDefaultState());
        say(!world.canBlockFreezeNoWater(water), "but not with a lamp of the world next to it");
        world.setBlockToAir(lamp);
        for (BlockPos pos : BlockPos.getAllInBox(water.add(-1, 0, -1), water.add(1, 0, 1))) world.setBlockToAir(pos);
        world.getWorldInfo().setCleanWeatherTime(0);
        world.getWorldInfo().setRainTime(100000);
        world.getWorldInfo().setRaining(true);
        world.setRainStrength(1);
    }

    private void melt(WorldServer world) {
        BlockPos ice = deck.add(-2, 1, 0);
        world.setBlockState(ice, Blocks.ICE.getDefaultState(), 2);
        Blocks.ICE.updateTick(world, ice, world.getBlockState(ice), random);
        say(world.getBlockState(ice).getBlock() == Blocks.ICE, "ice on the ship stays");
        BlockPos lamp = AT.add(-2, 3, 0);
        world.setBlockState(lamp, Blocks.GLOWSTONE.getDefaultState());
        Blocks.ICE.updateTick(world, ice, world.getBlockState(ice), random);
        say(world.getBlockState(ice).getBlock() != Blocks.ICE, "but melts next to a lamp of the world");
        world.setBlockToAir(lamp);
        world.setBlockToAir(ice);
    }

    private void lightning(WorldServer world) throws Exception {
        BlockPos column = new BlockPos(deck.getX() - 3, 0, deck.getZ() + 1);
        // Lightning doesn't burn snow, and by now some lies on the deck
        BlockPos struck = deck.add(-3, 1, 1);
        VS2Port.LOGGER.info("[climate test] lightning would hit {}", world.getBlockState(struck));
        for (BlockPos pos : BlockPos.getAllInBox(struck.add(-1, 0, -1), struck.add(1, 0, 1))) if (world.getBlockState(pos).getBlock() == Blocks.SNOW_LAYER) world.setBlockToAir(pos);
        // Its name is different in the released game
        BlockPos target = null;
        for (Method method : WorldServer.class.getDeclaredMethods()) {
            if (method.getReturnType() != BlockPos.class || !Arrays.equals(method.getParameterTypes(), new Class<?>[] {BlockPos.class}) || method.isSynthetic() || method.getName().contains("$")) continue;
            method.setAccessible(true);
            target = (BlockPos) method.invoke(world, column);
        }
        Vec3d expected = ShipApi.toWorld(world, new Vec3d(column.getX() + 0.5, deck.getY() + 1.5, column.getZ() + 0.5));
        say(target != null && new Vec3d(target).add(0.5, 0.5, 0.5).distanceTo(expected) < 1.2, "lightning strikes " + target + ", the deck is at " + expected);
        if (target == null) return;
        EntityLightningBolt bolt = new EntityLightningBolt(world, target.getX(), target.getY(), target.getZ(), false);
        ShipWeather.attach(bolt, world.getChunk(column), false);
        world.addWeatherEffect(bolt);
        int fires = 0;
        for (BlockPos pos : BlockPos.getAllInBox(deck.add(-5, 1, -4), deck.add(0, 3, 4))) {
            if (world.getBlockState(pos).getBlock() != Blocks.FIRE) continue;
            fires++;
            world.setBlockToAir(pos);
        }
        say(fires > 0, "lightning lit " + fires + " fires on the ship");
    }

    private void liquids(WorldServer world) {
        // Not at the edge: water there only wants to go over it, so it stays where it is, as in VS2
        world.setBlockState(deck.add(0, 1, 1), Blocks.FLOWING_WATER.getDefaultState());
        // It is so cold here that the source can freeze at any moment, and then the rest dries up
        VS2Port.LOGGER.info("[climate test] without a lamp, the source can freeze: {}", world.canBlockFreezeNoWater(deck.add(0, 1, 1)));
        // The core only keeps the ship's own chunks and those beside them. The corners go some time after the ship was made
        for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) {
            net.minecraft.world.chunk.Chunk corner = world.getChunkProvider().getLoadedChunk((deck.getX() >> 4) + x, (deck.getZ() >> 4) + z);
            if (corner != null) world.getChunkProvider().queueUnload(corner);
        }
        world.getChunkProvider().tick();
        VS2Port.LOGGER.info("[climate test] all chunks around the ship are loaded: {}", world.isAreaLoaded(deck.add(0, 0, 1), 16));
        world.setBlockState(deck.add(0, 0, 1), Blocks.GLOWSTONE.getDefaultState());
        say(!world.canBlockFreezeNoWater(deck.add(0, 1, 1)), "a lamp on the ship keeps its water from freezing");
        // A pillar at the ship's corner, with a vine on its side
        BlockPos pillar = deck.add(-4, 5, -4);
        for (int y = 0; y < 3; y++) world.setBlockState(pillar.down(y), Blocks.PLANKS.getDefaultState(), 2);
        BlockPos vine = pillar.south();
        world.setBlockState(vine, Blocks.VINE.getDefaultState().withProperty(BlockVine.NORTH, true), 2);
        for (int i = 0; i < 2000; i++) {
            for (BlockPos pos : new BlockPos[] {vine, pillar.east()}) {
                if (world.getBlockState(pos).getBlock() == Blocks.VINE) Blocks.VINE.updateTick(world, pos, world.getBlockState(pos), random);
            }
        }
        int inside = 0;
        int outside = 0;
        for (BlockPos pos : BlockPos.getAllInBox(pillar.add(-3, -6, -3), pillar.add(4, 5, 4))) {
            if (world.getBlockState(pos).getBlock() != Blocks.VINE) continue;
            if (pos.getX() < pillar.getX() || pos.getZ() < pillar.getZ() || pos.getY() > pillar.getY() + 1) outside++; else inside++;
        }
        say(inside > 1 && outside == 0, "vines grew to " + inside + " blocks on the ship and " + outside + " next to it");
    }

    private void flowed(WorldServer world) {
        AABBic box = ShipApi.shipAt(world, deck).getShipAABB();
        int inside = 0;
        int outside = 0;
        for (BlockPos pos : BlockPos.getAllInBox(deck.add(-10, -8, -10), deck.add(10, 10, 10))) {
            if (!world.getBlockState(pos).getMaterial().isLiquid()) continue;
            if (pos.getX() < deck.getX() - 4 || pos.getX() > deck.getX() + 4 || pos.getZ() < deck.getZ() - 4 || pos.getZ() > deck.getZ() + 4) outside++; else inside++;
        }
        int seen = Minecraft.getMinecraft().world.getLightFor(EnumSkyBlock.BLOCK, deck.add(0, 1, 1));
        say(seen >= 10, "the player sees the lamp's light: " + seen);
        say(inside > 3 && outside == 0, "water flows to " + inside + " blocks on the ship and " + outside + " next to it, in " + box);
        grow(world);
        fall(world);
    }

    /** At the corner of a chunk, wheat looks into the one diagonal to it. */
    private void grow(WorldServer world) {
        int loaded = 0;
        for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) if (world.getChunkProvider().chunkExists((deck.getX() >> 4) + x, (deck.getZ() >> 4) + z)) loaded++;
        say(loaded == 4, "the chunks at the ship's corners are back: " + loaded);
        BlockPos farm = new BlockPos(deck.getX() >> 4 << 4, deck.getY(), deck.getZ() >> 4 << 4);
        world.setBlockState(farm, Blocks.FARMLAND.getDefaultState());
        world.setBlockState(farm.up(), Blocks.WHEAT.getDefaultState());
        for (int i = 0; i < 1000; i++) Blocks.WHEAT.updateTick(world, farm.up(), world.getBlockState(farm.up()), random);
        say(world.getBlockState(farm.up()).equals(Blocks.WHEAT.getStateFromMeta(7)), "wheat grows at the corner of a chunk: " + world.getBlockState(farm.up()) + ", light " + world.getLightFromNeighbors(farm.up(2)));
        world.setBlockToAir(farm.up());
        world.setBlockToAir(farm);
    }

    /** Sand without a block below falls off the ship into the world. */
    private void fall(WorldServer world) {
        BlockPos sand = deck.add(-6, 2, 0);
        world.setBlockState(sand, Blocks.SAND.getDefaultState());
        Blocks.SAND.updateTick(world, sand, world.getBlockState(sand), random);
        Vec3d at = ShipApi.toWorld(world, new Vec3d(sand).add(0.5, 0.5, 0.5));
        List<EntityFallingBlock> falling = world.getEntitiesWithinAABB(EntityFallingBlock.class, new AxisAlignedBB(at.x, at.y, at.z, at.x, at.y, at.z).grow(1));
        say(falling.size() == 1 && world.isAirBlock(sand), "sand falls off the ship: " + falling + ", in its place " + world.getBlockState(sand));
        falling.forEach(EntityFallingBlock::setDead);
    }

    private void fire(WorldServer world) {
        // Lava on the ship, and planks of the world above it
        BlockPos lava = deck.add(-1, 1, 3);
        world.setBlockState(lava, Blocks.LAVA.getDefaultState(), 2);
        for (BlockPos pos : BlockPos.getAllInBox(AT.add(-3, 4, 1), AT.add(1, 4, 5))) world.setBlockState(pos, Blocks.PLANKS.getDefaultState(), 2);
        burn(world, lava);
        say(fires(world, AT) > 0, "lava on the ship sets fire to the world");
        world.setBlockToAir(lava);
        for (BlockPos pos : BlockPos.getAllInBox(AT.add(-5, 1, -1), AT.add(3, 7, 7))) world.setBlockToAir(pos);
        for (BlockPos pos : BlockPos.getAllInBox(deck.add(-4, 1, -4), deck.add(4, 3, 4))) if (world.getBlockState(pos).getBlock() == Blocks.FIRE) world.setBlockToAir(pos);
        // The other way around
        BlockPos below = AT.add(-1, -2, 3);
        world.setBlockState(below, Blocks.LAVA.getDefaultState(), 2);
        burn(world, below);
        say(fires(world, deck) > 0, "lava of the world sets fire to the ship");
        world.setBlockToAir(below);
        for (BlockPos around : new BlockPos[] {deck, AT}) {
            for (BlockPos pos : BlockPos.getAllInBox(around.add(-8, -6, -8), around.add(8, 9, 8))) if (world.getBlockState(pos).getBlock() == Blocks.FIRE) world.setBlockToAir(pos);
        }
    }

    private void burn(WorldServer world, BlockPos lava) {
        for (int i = 0; i < 300; i++) Blocks.LAVA.updateTick(world, lava, Blocks.LAVA.getDefaultState(), random);
    }

    private static int fires(WorldServer world, BlockPos around) {
        int found = 0;
        for (BlockPos pos : BlockPos.getAllInBox(around.add(-5, -4, -5), around.add(5, 8, 8))) if (world.getBlockState(pos).getBlock() == Blocks.FIRE) found++;
        return found;
    }

    private void slide(WorldServer world) {
        for (BlockPos pos : BlockPos.getAllInBox(deck.add(-4, 1, -4), deck.add(3, 1, -1))) world.setBlockToAir(pos);
        for (int x = -4; x <= 3; x++) world.setBlockState(deck.add(x, 0, -3), Blocks.PACKED_ICE.getDefaultState());
        onIce = pig(world, -3);
        onPlanks = pig(world, -1);
        iceFrom = onIce.getPositionVector();
        planksFrom = onPlanks.getPositionVector();
    }

    private EntityPig pig(WorldServer world, int z) {
        EntityPig pig = new EntityPig(world);
        // So that it doesn't walk by itself
        pig.tasks.taskEntries.clear();
        Vec3d at = ShipApi.toWorld(world, new Vec3d(deck).add(-2.5, 1.01, z + 0.5));
        pig.setPosition(at.x, at.y, at.z);
        pig.onGround = true;
        world.spawnEntity(pig);
        pig.motionX = 0.3;
        return pig;
    }

    private void enchant(WorldServer world, EntityPlayerMP player) {
        BlockPos table = deck.add(0, 1, 0);
        world.setBlockState(table, Blocks.ENCHANTING_TABLE.getDefaultState());
        Vec3d at = ShipApi.toWorld(world, new Vec3d(table).add(0.5, 0, -1.5));
        player.setPosition(at.x, at.y, at.z);
        TileEntityEnchantmentTable book = (TileEntityEnchantmentTable) world.getTileEntity(table);
        for (int i = 0; i < 40; i++) book.update();
        say(book.bookSpread > 0.9, "the book on the ship opens, by " + book.bookSpread);
        double off = Math.IEEEremainder(book.bookRotation + Math.PI / 2, 2 * Math.PI);
        say(Math.abs(off) < 0.2, "and turns to the player, off by " + off);
        world.setBlockToAir(table);
    }

    private void border(WorldServer world) {
        double size = world.getWorldBorder().getDiameter();
        world.getWorldBorder().setTransition(1000);
        say(world.getWorldBorder().contains(deck), "ship blocks count as inside a small world border");
        say(!world.getWorldBorder().contains(new BlockPos(2000, 60, 2000)), "other blocks do not");
        world.getWorldBorder().setTransition(size);
    }

    private void night(WorldServer world, EntityPlayerMP player) {
        world.setRainStrength(0);
        world.getWorldInfo().setRaining(false);
        world.setWorldTime(18000);
        world.getGameRules().setOrCreateGameRule("doMobSpawning", "true");
        // Not closer than 24 blocks, or none would come
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.connection.setPlayerLocation(TOWER.getX() + 0.5, TOWER.getY() + 10, TOWER.getZ() + 40, 180, 20);
    }

    private void say(boolean good, String what) {
        VS2Port.LOGGER.info("[climate test] {}: {}", good ? "ok" : "WRONG", what);
        bad |= !good;
    }

    private void finish() {
        VS2Port.LOGGER.info("[climate test] {}", bad ? "FAILED" : "PASSED");
        result = !bad;
    }

    private void next() {
        step++;
        ticks = 0;
    }
}
