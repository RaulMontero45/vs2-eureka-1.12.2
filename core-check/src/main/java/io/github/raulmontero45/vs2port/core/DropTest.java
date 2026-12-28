package io.github.raulmontero45.vs2port.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import org.joml.Vector3d;
import org.joml.Vector3i;
import org.joml.primitives.AABBi;
import org.valkyrienskies.core.api.physics.blockstates.BoxesBlockShape;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.world.LevelYRange;
import org.valkyrienskies.core.internal.VsiCore;
import org.valkyrienskies.core.internal.physics.blockstates.VsiBlockState;
import org.valkyrienskies.core.internal.world.VsiPipeline;
import org.valkyrienskies.core.internal.world.VsiPlayer;
import org.valkyrienskies.core.internal.world.VsiPlayerState;
import org.valkyrienskies.core.internal.world.VsiServerShipWorld;
import org.valkyrienskies.core.internal.world.chunks.VsiBlockType;
import org.valkyrienskies.core.internal.world.chunks.VsiChunkWatchTask;
import org.valkyrienskies.core.internal.world.chunks.VsiChunkWatchTasks;
import org.valkyrienskies.core.internal.world.chunks.VsiTerrainUpdate;

/**
 * Proves that vs-core really simulates physics: a one-block ship is dropped from y=80.5 onto a floor whose top
 * is y=64, so it must fall and come to rest with its centre at y=64.5.
 *
 * <p>Uses its own ship world and an imaginary dimension, so it never touches a real save.
 * Contains no Minecraft code. Call {@link #tick()} 20 times a second.
 */
public final class DropTest {

    public static final int MAX_TICKS = 240;
    private static final String DIM = "vs2port:drop_test";
    private static final LevelYRange Y_RANGE = new LevelYRange(0, 255);
    private static final double START_Y = 80.5;
    private static final double REST_Y = 64.5;

    private final VsiCore core;
    private final Consumer<String> log;
    private final VsiPipeline pipeline;
    private final VsiServerShipWorld world;
    private final VsiBlockType air;
    private final VsiBlockType stone;
    private final ServerShip ship;
    private final Vector3i shipBlock;
    private final Set<VsiPlayer> players = Collections.singleton(new Watcher());

    private int ticks;
    private int restingTicks;
    private double lastY = START_Y;
    private Boolean passed;

    /** {@code stone} must already be registered with the core. */
    public DropTest(VsiCore core, VsiBlockState stoneState, Consumer<String> log) {
        this.core = core;
        this.log = log;
        pipeline = core.newPipeline();
        // On a client the core starts paused, so that ships can freeze when the player pauses the game
        pipeline.setArePhysicsRunning(true);
        world = pipeline.getShipWorld();
        air = core.getBlockTypes().getAir();
        stone = core.getBlockTypes().getType(stoneState);
        log.accept("physics backend " + pipeline.getPhysicsBackendType() + ", dummy physics: " + pipeline.isUsingDummyPhysics());

        world.addDimension(DIM, Y_RANGE, new Vector3d(0, -10, 0), 63.0, 962.0);
        List<VsiTerrainUpdate> floor = new ArrayList<>();
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                addColumn(floor, cx, cz, 3, (x, y, z) -> y == 15);
            }
        }
        world.addTerrainUpdates(DIM, floor);

        ship = world.createNewShipAtBlock(new Vector3i(8, 80, 8), false, 1.0, DIM);
        shipBlock = ship.getChunkClaim().getCenterBlockCoordinates(Y_RANGE, new Vector3i());
        world.onSetBlock(shipBlock.x, shipBlock.y, shipBlock.z, DIM, air, stone, 0.0, 1000.0);
        log.accept("ship " + ship.getId() + " created, mass " + ship.getInertiaData().getMass());
    }

    /** A solid, full-cube block. */
    public static VsiBlockState fullCube(VsiCore core) {
        BoxesBlockShape shape = core.getSolidShapeUtils().generateShapeFromBoxes(
            new ArrayList<>(Collections.singletonList(new AABBi(0, 0, 0, 15, 15, 15))));
        return new VsiBlockState(
            core.newSolidStateBuilder().shape(shape).friction(0.5).elasticity(0.3).hardness(1.0).build(), null);
    }

    /** Runs one game tick. Returns null while still running, then whether the test passed. */
    public Boolean tick() {
        if (passed != null) return passed;
        ticks++;
        world.setPlayers(players);
        pipeline.preTickGame();
        loadShipChunks();
        pipeline.postTickGame();

        double y = ship.getTransform().getPositionInWorld().y();
        if (ticks % 10 == 0) log.accept(String.format("tick %d: ship y = %.3f", ticks, y));
        // Resting means close to the expected height and no longer moving
        restingTicks = Math.abs(y - REST_Y) < 0.1 && Math.abs(y - lastY) < 0.002 ? restingTicks + 1 : 0;
        lastY = y;
        if (restingTicks >= 20) finish(!pipeline.isUsingDummyPhysics());
        else if (ticks >= MAX_TICKS) finish(false);
        return passed;
    }

    private void finish(boolean ok) {
        passed = ok;
        log.accept(String.format("%s after %d ticks, ship y = %.3f (expected %.1f), %.0f physics ticks/s",
            ok ? "PASSED" : "FAILED", ticks, lastY, REST_Y, pipeline.computePhysTps()));
        close();
    }

    public void close() {
        pipeline.setDeleteResources(true);
        pipeline.setArePhysicsRunning(true);
    }

    private void loadShipChunks() {
        VsiChunkWatchTasks tasks = world.getChunkWatchTasks();
        List<VsiTerrainUpdate> updates = new ArrayList<>();
        for (VsiChunkWatchTask task : tasks.getWatchTasks()) {
            boolean holdsBlock = task.getChunkX() == shipBlock.x >> 4 && task.getChunkZ() == shipBlock.z >> 4;
            addColumn(updates, task.getChunkX(), task.getChunkZ(), holdsBlock ? shipBlock.y >> 4 : -1,
                (x, y, z) -> x == (shipBlock.x & 15) && y == (shipBlock.y & 15) && z == (shipBlock.z & 15));
        }
        if (!updates.isEmpty()) world.addTerrainUpdates(DIM, updates);
        world.setExecutedChunkWatchTasks(tasks.getWatchTasks(), tasks.getUnwatchTasks());
    }

    private interface Blocks { boolean solid(int x, int y, int z); }

    private void addColumn(List<VsiTerrainUpdate> out, int cx, int cz, int solidSection, Blocks blocks) {
        for (int section = 0; section < 16; section++) {
            if (section != solidSection) {
                out.add(core.newEmptyVoxelShapeUpdate(cx, section, cz, true));
                continue;
            }
            VsiTerrainUpdate.Builder builder = core.newDenseTerrainUpdateBuilder(cx, section, cz);
            for (int x = 0; x < 16; x++)
                for (int y = 0; y < 16; y++)
                    for (int z = 0; z < 16; z++)
                        builder.addBlock(x, y, z, blocks.solid(x, y, z) ? stone : air);
            out.add(builder.build());
        }
    }

    /** An imaginary player standing nearby: vs-core only simulates ships that someone is close to. */
    private static final class Watcher implements VsiPlayer {
        private final UUID uuid = new UUID(0, 1);
        private final Set<Long> forced = new HashSet<>();

        @Override public Vector3d getPosition(Vector3d dest) { return dest.set(4, 65, 4); }
        @Override public VsiPlayerState getPlayerState() {
            return new VsiPlayerState(new Vector3d(4, 65, 4), new Vector3d(), DIM, null, null);
        }
        @Override public String getDimension() { return DIM; }
        @Override public UUID getUuid() { return uuid; }
        @Override public boolean isAdmin() { return false; }
        @Override public Set<Long> getForceWatchingShips() { return forced; }
    }
}
