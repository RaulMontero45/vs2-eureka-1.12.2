package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.block.DebugBlocks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeColorHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.joml.Vector3d;
import org.lwjgl.openal.AL10;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.core.api.ships.ServerShip;

/** Teleporting onto ships, colors, doppler, and air pockets if the settings have them on. */
public final class ExtrasTest extends ServerSteps {

    private static final BlockPos AT = new BlockPos(-800, 180, 300);
    private final AtomicReference<String> seen = new AtomicReference<>();
    private static final int LISTENS = 20;
    private final List<Float> heard = new ArrayList<>();
    /** How far the ship moved on the player's screen in each of those ticks. */
    private final List<Double> moved = new ArrayList<>();
    private double place = Double.NaN;
    private int listened;
    private ServerShip ship;
    private BlockPos block;

    public ExtrasTest() {
        super("extras test");
        steps.add(() -> {
            hover(AT.getX() + 5.5, AT.getY() + 8, AT.getZ() - 8.5, 0, 40);
            return true;
        });
        steps.add(() -> waited > 40);
        steps.add(() -> { teleport(); return true; });
        steps.add(() -> waited > 40);
        steps.add(() -> { teleportNow(); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { teleportEnd(); return true; });
        steps.add(() -> seen.get() != null);
        steps.add(() -> {
            say(seen.get().startsWith("same"), "the color of grass on a ship: " + seen.get());
            seen.set(null);
            CoreManager.ships().getShips().teleportShip(ship, CoreManager.core().newShipTeleportData(ship.getTransform().getPositionInWorld(),
                ship.getTransform().getShipToWorldRotation(), new Vector3d(0, 0, 10), new Vector3d(), null, null, null));
            return true;
        });
        steps.add(() -> { if (waited == 5) Minecraft.getMinecraft().addScheduledTask(this::play); return waited > 25; });
        steps.add(() -> { MinecraftForge.EVENT_BUS.register(this); return true; });
        steps.add(() -> seen.get() != null);
        steps.add(() -> { say(seen.get().startsWith("moving") || seen.get().startsWith("no sound"), "doppler: " + seen.get()); command("vs delete @v[id=" + ship.getId() + "]"); return true; });
        steps.add(() -> { pool(); return true; });
        steps.add(() -> waited > 40);
        steps.add(() -> { poolLoad(); return true; });
        steps.add(() -> waited > 80);
        steps.add(() -> { player.connection.setPlayerLocation(AT.getX() + 5.5, AT.getY() + 8, AT.getZ() - 8.5, 0, 40); return true; });
        steps.add(() -> waited > 80);
        steps.add(() -> { poolMiddle(); return true; });
        steps.add(() -> waited > 40);
        steps.add(() -> { poolEnd(); return true; });
    }

    private void teleport() {
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(AT, AT.add(4, 0, 4))) all.add(pos.toImmutable());
        for (BlockPos pos : all) world.setBlockState(pos, Blocks.GRASS.getDefaultState());
        world.setBlockState(AT.add(2, 0, 2), DebugBlocks.ANTIGRAV.getDefaultState());
        ship = (ServerShip) ShipApi.makeShip(world, all);
        block = new BlockPos(ShipApi.toShip(ship, new Vec3d(AT).add(0.5, 0.5, 0.5)));
    }

    private void teleportNow() {
        stopHovering();
        player.capabilities.isFlying = false;
        player.sendPlayerAbilities();
        command("tp " + player.getName() + " " + (block.getX() + 3) + " " + (block.getY() + 1) + " " + (block.getZ() + 3));
    }

    private void teleportEnd() {
        double off = player.getPositionVector().distanceTo(new Vec3d(AT).add(3.5, 1, 3.5));
        say(off < 0.8, "/tp to a block of a ship ends on it where the ship is: " + player.getPositionVector() + ", off by " + off);
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            Arrays.fill(mc.world.getChunk(AT).getBiomeArray(), (byte) Biome.getIdForBiome(Biomes.MESA));
            BlockPos here = new BlockPos((AT.getX() >> 4 << 4) + 8, AT.getY(), (AT.getZ() >> 4 << 4) + 8);
            BlockPos kept = new BlockPos(ShipApi.toShip(ShipApi.ship(mc.world, ship.getId()), new Vec3d(here).add(0.5, 0.5, 0.5)));
            int wanted = BiomeColorHelper.getGrassColorAtPos(mc.world, here);
            int without = BiomeColorHelper.getGrassColorAtPos(mc.world, kept);
            VS2Config.fixBlockTinting = true;
            int with = BiomeColorHelper.getGrassColorAtPos(mc.world, kept);
            VS2Config.fixBlockTinting = false;
            seen.set((with == wanted && without != wanted ? "same" : "WRONG") + " as around it " + Integer.toHexString(wanted) + ", with " + Integer.toHexString(with) + ", without " + Integer.toHexString(without));
        });
    }

    private void play() {
        Minecraft.getMinecraft().getSoundHandler().playSound(PositionedSoundRecord.getRecordSoundRecord(SoundEvents.RECORD_CAT, block.getX() + 0.5F, block.getY() + 0.5F, block.getZ() + 0.5F));
    }

    /**
     * Asks the sound library itself, just before the next tick, because it changes speeds on its own thread. Both can be off by a tick
     * on a slow computer, so this compares the last twenty and tries for a while.
     */
    @SubscribeEvent
    public void listen(TickEvent.ClientTickEvent event) {
        if (!(ShipApi.ship(Minecraft.getMinecraft().world, ship.getId()) instanceof ClientShip drawn)) return;
        if (event.phase == TickEvent.Phase.END) {
            double now = drawn.getRenderTransform().getPositionInWorld().z();
            if (!Double.isNaN(place)) moved.add(now - place);
            place = now;
            return;
        }
        if (moved.isEmpty()) return;
        boolean playing = false;
        float fastest = 0;
        for (int source = 0; source < 256; source++) {
            if (!AL10.alIsSource(source) || AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) continue;
            float[] speed = new float[3];
            AL10.alGetSourcefv(source, AL10.AL_VELOCITY, speed);
            playing = true;
            if (Math.abs(speed[2]) > Math.abs(fastest)) fastest = speed[2];
        }
        heard.add(fastest);
        if (heard.size() > LISTENS) {
            heard.remove(0);
            moved.remove(0);
        }
        if (++listened < LISTENS) return;
        float factor = AL10.alGetFloat(AL10.AL_DOPPLER_FACTOR);
        double sound = heard.stream().mapToDouble(one -> one).average().getAsDouble();
        // The usual strength is a twentieth, so this is how far the ship moves in each tick
        double way = moved.stream().mapToDouble(one -> one).average().getAsDouble();
        boolean right = way > 0.2 && Math.abs(sound - way) < 0.05 && factor == 1;
        if (playing && !right && listened < 100) return;
        MinecraftForge.EVENT_BUS.unregister(this);
        seen.set((!playing ? "no sound is playing here " : right ? "moving " : "WRONG ") + sound + " while the ship moved " + way + " after " + listened + " ticks, from " + heard + " and " + moved + ", factor " + factor);
        Minecraft.getMinecraft().getSoundHandler().stopSounds();
    }

    /** A closed box under water, of a block that is somewhat heavier than water. */
    private void pool() {
        if (!VS2Config.enablePocketBuoyancy) return;
        BlockPos from = AT.add(0, 0, 20);
        for (BlockPos pos : BlockPos.getAllInBox(from, from.add(12, 16, 12))) {
            boolean wall = pos.getX() == from.getX() || pos.getX() == from.getX() + 12 || pos.getZ() == from.getZ() || pos.getZ() == from.getZ() + 12 || pos.getY() == from.getY();
            world.setBlockState(pos, wall ? Blocks.GLASS.getDefaultState() : Blocks.WATER.getDefaultState(), 2);
        }
        Block heavy = null;
        for (Block one : Block.REGISTRY) {
            double mass = CoreManager.blocks().get(one.getDefaultState()).mass;
            // Sand would fall apart
            if (!(one instanceof net.minecraft.block.BlockFalling) && one.getDefaultState().isFullCube() && one.getDefaultState().isOpaqueCube() && !one.hasTileEntity(one.getDefaultState()) && mass > 1400 && mass < 1900) { heavy = one; break; }
        }
        VS2Port.LOGGER.info("[extras test] the box is made of {}", heavy);
        BlockPos box = from.add(4, 5, 4);
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(box, box.add(4, 4, 4))) {
            boolean inside = pos.getX() > box.getX() && pos.getX() < box.getX() + 4 && pos.getY() > box.getY() && pos.getY() < box.getY() + 4 && pos.getZ() > box.getZ() && pos.getZ() < box.getZ() + 4;
            world.setBlockState(pos, inside ? Blocks.AIR.getDefaultState() : heavy.getDefaultState(), 2);
            if (!inside) all.add(pos.toImmutable());
        }
        ship = (ServerShip) ShipApi.makeShip(world, all);
        block = new BlockPos(ShipApi.toShip(ship, new Vec3d(box).add(0.5, 0.5, 0.5)));
    }

    /** Goes so far away that the ship is unloaded. */
    private void poolLoad() {
        if (!VS2Config.enablePocketBuoyancy) return;
        player.connection.setPlayerLocation(AT.getX() + 1000, AT.getY(), AT.getZ(), 0, 0);
    }

    private void poolMiddle() {
        if (!VS2Config.enablePocketBuoyancy) return;
        double up = ship.getTransform().getPositionInWorld().y() - (AT.getY() + 7.5);
        say(up > 1, "a closed box rose and floats, also after loading, by " + up);
        world.setBlockToAir(block.add(2, 4, 2));
    }

    private void poolEnd() {
        if (!VS2Config.enablePocketBuoyancy) return;
        say(ship.getVelocity().y() < -0.1, "and sinks once it has a hole: " + ship.getVelocity());
        command("vs delete @v[id=" + ship.getId() + "]");
    }
}
