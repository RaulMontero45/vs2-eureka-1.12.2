package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import org.valkyrienskies.core.api.ships.ServerShip;

/**
 * First how fast it is with many ships and with a big one, then ships are made, flown, broken, landed and deleted for as many minutes as
 * {@code -Dvs2port.autotest.long} says, while it watches the memory and the time per tick.
 */
public final class LongTest extends ServerSteps {

    private static final int MINUTES = Integer.getInteger("vs2port.autotest.long", 2);
    private static final BlockPos AT = new BlockPos(2000, 120, 2000);
    private static final int KEEP = 12;

    private final Random random = new Random(7);
    private final List<ServerShip> ships = new ArrayList<>();
    private final List<double[]> minutes = new ArrayList<>();
    private ServerShip big;
    private List<BlockPos> bigBlocks;
    private long began;
    private long lastMinute;
    private int made;
    private int landed;
    private int refused;

    public LongTest() {
        super("long test");
        steps.add(() -> { hover(AT.getX(), AT.getY() + 20, AT.getZ() - 30, 0, 30); return true; });
        steps.add(() -> waited > 200);
        steps.add(() -> { measure("no ships"); return true; });
        for (int many : new int[] {50, 200}) {
            steps.add(() -> {
                while (ships.size() < many) {
                    int i = ships.size();
                    BlockPos corner = AT.add(i % 10 * 6 - 30, i / 100 * 6, i / 10 % 10 * 6);
                    List<BlockPos> blocks = new ArrayList<>();
                    for (BlockPos pos : BlockPos.getAllInBox(corner, corner.add(2, 2, 2))) { world.setBlockState(pos, Blocks.PLANKS.getDefaultState()); blocks.add(pos.toImmutable()); }
                    ships.add((ServerShip) ShipApi.makeShip(world, blocks));
                    if (ships.size() % 10 == 0 && ships.size() < many) return false;
                }
                return true;
            });
            steps.add(() -> waited > 150);
            steps.add(() -> { profile(many); return true; });
            steps.add(() -> waited > 150);
            steps.add(() -> { measure(many + " moving ships of 27 blocks"); say(tickTime() < 50, "the game keeps up with " + many); return true; });
        }
        steps.add(() -> { deleteAll(); return true; });
        steps.add(() -> waited > 60);
        steps.add(() -> {
            bigBlocks = new ArrayList<>();
            for (BlockPos pos : BlockPos.getAllInBox(AT.add(-16, 0, 0), AT.add(15, 31, 31))) { world.setBlockState(pos, Blocks.PLANKS.getDefaultState(), 2); bigBlocks.add(pos.toImmutable()); }
            return true;
        });
        steps.add(() -> waited > 100);
        steps.add(() -> {
            long start = System.nanoTime();
            big = (ServerShip) ShipApi.makeShip(world, bigBlocks);
            big.setStatic(true);
            VS2Port.LOGGER.info("[long test] SPEED making a ship of {} blocks takes {} ms", bigBlocks.size(), (System.nanoTime() - start) / 1000000);
            return true;
        });
        steps.add(() -> waited > 200);
        steps.add(() -> { measure("one ship of 32768 blocks"); return true; });
        steps.add(() -> {
            long start = System.nanoTime();
            ShipBuilder.land(CoreManager.ships(), world, big);
            VS2Port.LOGGER.info("[long test] SPEED landing it takes {} ms", (System.nanoTime() - start) / 1000000);
            return true;
        });
        steps.add(() -> waited > 60);
        steps.add(() -> { for (BlockPos pos : BlockPos.getAllInBox(AT.add(-17, -1, -1), AT.add(16, 33, 33))) world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2); return true; });
        steps.add(() -> waited > 100);
        steps.add(() -> { began = lastMinute = System.nanoTime(); return true; });
        steps.add(this::live);
        steps.add(() -> {
            // Broken ships leave less and less room for new ones
            say(made > MINUTES * 8, "made " + made + " ships in " + MINUTES + " minutes, landed " + landed + ", refused " + refused);
            int part = minutes.size() / 3;
            if (part > 0) {
                double[] early = mean(minutes.subList(part, 2 * part));
                double[] late = mean(minutes.subList(minutes.size() - part, minutes.size()));
                say(late[0] < early[0] + 25, "the heap doesn't grow: " + Arrays.toString(early) + " MB, later " + Arrays.toString(late));
                say(late[1] < early[1] * 1.1 + 100, "nor does the rest of the memory");
                say(late[2] < early[2] * 1.5 + 2, "nor the time per tick");
            }
            deleteAll();
            return true;
        });
        steps.add(() -> waited > 45);
    }

    /** One thing every half second. */
    private boolean live() {
        if (System.nanoTime() - lastMinute > 60_000_000_000L) {
            lastMinute = System.nanoTime();
            minute();
        }
        if (System.nanoTime() - began > MINUTES * 60_000_000_000L) return true;
        for (ServerShip ship : ships) {
            BlockPos block = middle(ship);
            EurekaApi.submitControl(world, block, EnumFacing.NORTH, 1, ship.getId() % 3 - 1, (float) Math.sin(waited / 60.0));
        }
        if (waited % 10 != 0) return false;
        ships.removeIf(ship -> CoreManager.ships().getShips().getAllShips().getById(ship.getId()) == null);
        int what = random.nextInt(10);
        if (ships.size() < KEEP || what < 4) make();
        else {
            ServerShip ship = ships.remove(random.nextInt(ships.size()));
            if (what < 7) {
                try {
                    BlockPos where = new BlockPos(ship.getTransform().getPositionInWorld().x(), ship.getTransform().getPositionInWorld().y(), ship.getTransform().getPositionInWorld().z());
                    ShipBuilder.land(CoreManager.ships(), world, ship);
                    landed++;
                    for (BlockPos pos : BlockPos.getAllInBox(where.add(-5, -4, -5), where.add(5, 4, 5))) if (!world.isAirBlock(pos)) { world.removeTileEntity(pos); world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2); }
                } catch (IllegalArgumentException e) {
                    refused++;
                    ShipBuilder.delete(CoreManager.ships(), world, ship, true, false);
                }
            } else if (what < 9) {
                // Breaks it in two
                BlockPos middle = middle(ship);
                for (int i = -4; i <= 4; i++) for (int y = -1; y <= 2; y++) world.setBlockState(middle.add(i, y, 0), Blocks.AIR.getDefaultState());
            } else ShipBuilder.delete(CoreManager.ships(), world, ship, true, false);
        }
        if (waited % 200 == 0) {
            for (EntityItem item : world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(AT).grow(200))) item.setDead();
            // What broke off, and what flew away
            for (ServerShip ship : new ArrayList<>(all())) {
                double far = ship.getTransform().getPositionInWorld().distance(AT.getX(), AT.getY(), AT.getZ());
                if (!ships.contains(ship) && all().size() > KEEP * 3 || far > 150) ShipBuilder.delete(CoreManager.ships(), world, ship, true, false);
            }
        }
        return false;
    }

    private static List<ServerShip> all() {
        List<ServerShip> all = new ArrayList<>();
        for (ServerShip ship : CoreManager.ships().getShips().getAllShips()) all.add(ship);
        return all;
    }

    private static BlockPos middle(ServerShip ship) {
        return new BlockPos(ship.getTransform().getPositionInShip().x(), ship.getTransform().getPositionInShip().y(), ship.getTransform().getPositionInShip().z());
    }

    private void make() {
        BlockPos corner = AT.add(random.nextInt(60) - 30, random.nextInt(30), random.nextInt(60));
        List<BlockPos> blocks = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(corner, corner.add(4, 0, 6))) if (!world.isAirBlock(pos)) return;
        for (BlockPos pos : BlockPos.getAllInBox(corner, corner.add(4, 0, 6))) { world.setBlockState(pos, Blocks.PLANKS.getDefaultState()); blocks.add(pos.toImmutable()); }
        Object[][] more = {{1, HelmBlock.OAK}, {3, Blocks.CHEST}, {5, Blocks.TORCH}, {2, EngineBlock.INSTANCE}};
        for (Object[] one : more) { BlockPos pos = corner.add(2, 1, (Integer) one[0]); world.setBlockState(pos, ((net.minecraft.block.Block) one[1]).getDefaultState()); blocks.add(pos); }
        for (int z = 0; z < 7; z++) { BlockPos pos = corner.add(0, 1, z); world.setBlockState(pos, BalloonBlock.ALL.get(z).getDefaultState()); blocks.add(pos); }
        ships.add((ServerShip) ShipApi.makeShip(world, blocks));
        made++;
    }

    private void deleteAll() {
        for (ServerShip ship : all()) ShipBuilder.delete(CoreManager.ships(), world, ship, true, false);
        ships.clear();
    }

    private double tickTime() { return Arrays.stream(world.getMinecraftServer().tickTimeArray).average().orElse(0) / 1e6; }

    private void measure(String what) {
        long[] times = world.getMinecraftServer().tickTimeArray.clone();
        Arrays.sort(times);
        VS2Port.LOGGER.info(String.format(java.util.Locale.ROOT, "[long test] SPEED with %s: %.1f ms per tick, the slowest %.1f ms, %d fps", what, tickTime(), times[times.length - 1] / 1e6, Minecraft.getDebugFPS()));
    }

    /** Where the server's thread and the picture's thread are, a hundred times a second for five seconds. */
    private static void profile(int ships) {
        Thread server = Thread.currentThread();
        Thread client = Thread.getAllStackTraces().keySet().stream().filter(one -> one.getName().equals("Client thread")).findFirst().orElse(server);
        Thread sampler = new Thread(() -> {
            for (Thread thread : new Thread[] {server, client}) {
                java.util.Map<String, Integer> within = new java.util.HashMap<>();
                java.util.Map<String, Integer> top = new java.util.HashMap<>();
                for (int i = 0; i < 300; i++) {
                    StackTraceElement[] stack = thread.getStackTrace();
                    java.util.Set<String> seen = new java.util.HashSet<>();
                    for (StackTraceElement one : stack) seen.add(one.getClassName().replaceAll(".*\\.", "") + "." + one.getMethodName() + ":" + one.getLineNumber());
                    for (String one : seen) within.merge(one, 1, Integer::sum);
                    if (stack.length > 0) top.merge(stack[0].getClassName().replaceAll(".*\\.", "") + "." + stack[0].getMethodName(), 1, Integer::sum);
                    try { Thread.sleep(10); } catch (InterruptedException e) { return; }
                }
                for (java.util.Map<String, Integer> some : List.of(within, top)) {
                    StringBuilder text = new StringBuilder();
                    some.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(some == within ? 70 : 15).forEach(one -> text.append("\n  PROFILE ").append(one.getValue() / 3).append("% ").append(one.getKey()));
                    VS2Port.LOGGER.info("[long test] {} ships, {}, {}:{}", ships, thread.getName(), some == within ? "within" : "on top", text);
                }
            }
        }, "profiler");
        sampler.setDaemon(true);
        sampler.start();
    }

    private void minute() {
        System.gc();
        Runtime runtime = Runtime.getRuntime();
        double heap = (runtime.totalMemory() - runtime.freeMemory()) / 1048576.0;
        double process = ((com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean()).getCommittedVirtualMemorySize() / 1048576.0;
        minutes.add(new double[] {heap, process, tickTime()});
        VS2Port.LOGGER.info(String.format(java.util.Locale.ROOT, "[long test] MINUTE %d: heap %.0f MB, process %.0f MB, %.1f ms per tick, %d fps, %d ships, %d entities, made %d, landed %d", minutes.size(), heap, process, tickTime(), Minecraft.getDebugFPS(), all().size(), world.loadedEntityList.size(), made, landed));
        if (minutes.size() % 10 == 5) histogram();
    }

    /** What fills the memory. */
    private static void histogram() {
        try {
            Object text = ManagementFactory.getPlatformMBeanServer().invoke(new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram",
                new Object[] {new String[0]}, new String[] {String[].class.getName()});
            VS2Port.LOGGER.info("[long test] MEMORY\n{}", text.toString().lines().limit(60).collect(java.util.stream.Collectors.joining("\n")));
        } catch (javax.management.JMException e) {
            VS2Port.LOGGER.warn("No list of the memory", e);
        }
    }

    private static double[] mean(List<double[]> some) {
        double[] sum = new double[3];
        for (double[] one : some) for (int i = 0; i < 3; i++) sum[i] += one[i] / some.size();
        return sum;
    }
}
