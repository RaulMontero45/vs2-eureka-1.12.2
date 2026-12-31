package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.eurekaport.client.HelmScreen;
import io.github.raulmontero45.vs2port.AutoTest;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.function.BiFunction;
import net.minecraft.block.BlockPlanks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import org.valkyrienskies.core.api.ships.Ship;

/** Turns builds into ships and back while the player and a pig stand on them. Nobody may fall through. */
public final class AssembleTest implements AutoTest.Step {

    private static final int MAX_TICKS = 700;
    /** How long to watch after each change. */
    private static final int WATCH = 100;
    /** The boat with which this was found, from its lower corner: x, y, z and the data value of oak stairs, or -1 for planks. */
    private static final int[][] BOAT = {
        {1, 0, 0, 6}, {1, 0, 1, -1}, {2, 0, 1, 6}, {1, 0, 2, -1}, {2, 0, 2, 5}, {1, 1, 0, 2}, {2, 1, 0, 1}, {2, 1, 1, 1}, {2, 1, 2, 1},
        {1, 0, 3, -1}, {2, 0, 3, 5}, {1, 0, 4, -1}, {2, 0, 4, 5}, {1, 0, 5, 7}, {2, 0, 5, 5}, {2, 1, 3, 1}, {2, 1, 4, 1}, {1, 1, 5, 3}, {2, 1, 5, 3},
        {0, 0, 0, 6}, {0, 0, 1, 4}, {0, 0, 2, 4}, {0, 1, 0, 2}, {0, 1, 1, 0}, {0, 1, 2, 0}, {0, 0, 3, 4}, {0, 0, 4, 4}, {0, 0, 5, 7},
        {0, 1, 3, 0}, {0, 1, 4, 0}, {0, 1, 5, 3}};

    private enum Build { BOAT_IN_WATER, BOAT_ON_WATER, RAFT_ON_LAND, FLYING_RAFT, BIG_RAFT, WHILE_JUMPING, WHILE_WALKING }

    private final Minecraft mc = Minecraft.getMinecraft();
    /** With -Dvs2port.assembletest=0-3, only the first four. For running them side by side. */
    private static final String[] RANGE = System.getProperty("vs2port.assembletest", "0-" + (Build.values().length - 1)).split("-");

    private int build = Integer.parseInt(RANGE[0]);
    private int step;
    private int ticks;
    private volatile int wrongBefore;
    private long serverTicks;
    private int gone;
    /** How the player moved while the ship became blocks. */
    private final StringBuilder trace = new StringBuilder();
    private double lowestFeet;
    private double feetBefore;
    private String problem = "";
    private String failures = "";
    private volatile String answer;
    private volatile BlockPos floor;
    private volatile BlockPos helm;
    private volatile int pigId;
    private BlockPos deck;
    private double lowest;
    private int frozen;
    private Vec3d last;

    /** How many blocks of a ship are still to go before the server hangs for a moment, like on a busy computer. */
    private volatile int untilStall;
    private String size;
    /** With -Dvs2port.assemblerepeat=20, the first one that often, with the server hanging at a random moment. */
    private int repeats = Integer.getInteger("vs2port.assemblerepeat", 1);

    public AssembleTest() {
        ShipApi.onBlockChange((world, ship, pos, before, after) -> {
            if (untilStall == 0 || world.isRemote || after.getBlock() != Blocks.AIR || --untilStall > 0) return;
            VS2Port.LOGGER.info("[assemble test] the server hangs while the ship becomes blocks");
            try { Thread.sleep(1500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });
    }

    @Override
    public Boolean tick() {
        ticks++;
        Boolean done = run();
        if (done == null && ticks < MAX_TICKS) return null;
        hold(mc.gameSettings.keyBindJump, false);
        hold(mc.gameSettings.keyBindForward, false);
        if (done != null) return done;
        VS2Port.LOGGER.error("[assemble test] FAILED at {} in step {}: {}", Build.values()[Math.min(build, Build.values().length - 1)], step, problem);
        return false;
    }

    private Boolean run() {
        EntityPlayerSP player = mc.player;
        Build what = Build.values()[build];
        if (answer != null && !answer.isEmpty()) return fail(answer);
        switch (step) {
            case 0:
                deck = null;
                ask((world, server) -> build(world, server, what));
                return next();
            case 1:
                if (answer == null || ticks < 50 || !player.onGround || Math.abs(height(player)) > 0.1 || mc.world.getBlockState(helm).getBlock() != HelmBlock.OAK) return wait("the player is not on deck but at " + player.getPositionVector());
                if (ticks < 60) return null;
                // Placing all this can take the server seconds. Wait until it caught up, or that would count as a slow start
                long now = mc.getIntegratedServer().getTickCounter();
                if (ticks % 20 == 0) {
                    boolean steady = now - serverTicks >= 18 && now - serverTicks <= 22;
                    serverTicks = now;
                    if (!steady) return null;
                } else return null;
                mc.playerController.processRightClickBlock(player, mc.world, helm, EnumFacing.UP, new Vec3d(helm).add(0.5, 0.5, 0.5), EnumHand.MAIN_HAND);
                return next();
            case 2:
                if (ticks < 10 || !(mc.currentScreen instanceof HelmScreen)) return wait("the helm's menu is not open but " + mc.currentScreen);
                mc.playerController.sendEnchantPacket(player.openContainer.windowId, HelmMenu.ASSEMBLE);
                if (what == Build.WHILE_JUMPING || what == Build.WHILE_WALKING) {
                    // Keys do nothing while a menu is open
                    player.closeScreen();
                    hold(what == Build.WHILE_JUMPING ? mc.gameSettings.keyBindJump : mc.gameSettings.keyBindForward, true);
                }
                lowest = 0;
                frozen = 0;
                last = null;
                return next();
            case 3: {
                hold(mc.gameSettings.keyBindForward, what == Build.WHILE_WALKING && ticks < 8);
                hold(mc.gameSettings.keyBindJump, what == Build.WHILE_JUMPING && ticks < 30);
                if (deck == null) {
                    Vec3d middle = new Vec3d(floor).add(0.5, 0.5, 0.5);
                    for (Ship found : ShipApi.shipsTouching(mc.world, new AxisAlignedBB(floor).grow(0.5))) deck = new BlockPos(ShipApi.toShip(found, middle));
                    if (deck != null) VS2Port.LOGGER.info("[assemble test] the ship is there after {} ticks", ticks);
                }
                double height = height(player);
                if (height < lowest - 0.05) VS2Port.LOGGER.info("[assemble test] {} after {} ticks: {} above the floor", what, ticks, height);
                lowest = Math.min(lowest, height);
                if (what == Build.WHILE_JUMPING) {
                    if (last != null && last.equals(player.getPositionVector()) && !player.onGround) frozen++;
                    last = player.getPositionVector();
                }
                if (ticks < WATCH) return null;
                if (deck == null) {
                    StringBuilder all = new StringBuilder("there is no ship at " + floor + ", the player is at " + player.getPositionVector() + ", all ships:");
                    for (Ship one : ShipApi.allShips()) all.append(' ').append(one.getTransform().getPositionInWorld()).append(' ').append(one.getWorldAABB());
                    return fail(all.toString());
                }
                Vec3d on = ShipApi.toShip(ShipApi.shipAt(mc.world, deck), player.getPositionVector()).subtract(new Vec3d(deck));
                check(what, "made", player, on);
                ask((world, server) -> {
                    light(world, floor, what + " made, in the world");
                    light(world, deck, what + " made, on the ship");
                    return pig(world, what + " made");
                });
                return next();
            }
            case 4:
                if (answer == null) return null;
                lowest = 0;
                gone = 0;
                lowestFeet = Double.MAX_VALUE;
                feetBefore = player.posY;
                player.closeScreen();
                size = String.valueOf(ShipApi.shipAt(mc.world, deck).getShipAABB());
                untilStall = what != Build.BIG_RAFT ? 0 : repeats > 1 ? 1 + (int) (Math.random() * 1600) : 1200;
                player.sendChatMessage("/vs2 unmake " + ShipApi.shipAt(mc.world, deck).getId());
                return next();
            case 5: {
                Ship ship = ShipApi.shipAt(mc.world, deck);
                if (ticks == 1) trace.setLength(0);
                if (ship != null || ticks < gone + 15) {
                    BlockPos feet = new BlockPos(player.posX, player.posY - 0.01, player.posZ);
                    EntityPlayerMP server = mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                    trace.append(String.format("%n%d y %.4f speed %.4f ground %b in %s ship %s server %.4f", ticks, player.posY, player.motionY, player.onGround,
                        mc.world.getBlockState(feet).getBlock().getRegistryName(), ship == null ? "gone" : String.format("%.4f", ShipApi.toWorld(ship, new Vec3d(deck).add(0.5, 1, 0.5)).y), server.posY));
                    if (ship != null) trace.append(" size ").append(ship.getShipAABB()).append(" in world ").append(ship.getWorldAABB()).append(" deck ").append(mc.world.getBlockState(deck).getBlock().getRegistryName())
                        .append(" chunks ").append(ship.getActiveChunksSet().getSize()).append(" exact ").append(player.posY).append(" on ").append(ShipApi.toShip(ship, player.getPositionVector()).y)
                        .append(" loaded ").append(mc.world.getChunkProvider().getLoadedChunk(deck.getX() >> 4, deck.getZ() >> 4) != null)
                        .append(" boxes ").append(mc.world.getCollisionBoxes(null, new AxisAlignedBB(deck)).size()).append(" touching ").append(ShipApi.shipsTouching(mc.world, player.getEntityBoundingBox().grow(0.5)).iterator().hasNext());
                }
                if (ship != null) {
                    String left = String.valueOf(ship.getShipAABB());
                    if (!left.equals(size)) {
                        failures += "\n" + what + ": the ship shrank under the player from " + size + " to " + left;
                        size = left;
                    }
                    lowest = Math.min(lowest, height(player));
                    if (ticks > 200) return wait("the ship does not become blocks");
                    gone = ticks;
                    lowestFeet = Double.MAX_VALUE;
                    feetBefore = player.posY;
                    return null;
                }
                // A boat lies lower than where it was built, and the blocks may be half a block higher or lower than the ship was
                lowestFeet = Math.min(lowestFeet, player.posY);
                if (ticks == gone + 20) ask((world, server) -> {
                    light(world, floor, what + " back to blocks");
                    return "";
                });
                if (ticks < gone + 40) return null;
                BlockPos below = new BlockPos(player.posX, player.posY - 0.2, player.posZ);
                lowest = Math.min(lowest, lowestFeet - Math.min(feetBefore, player.posY));
                String at = " stands on " + mc.world.getBlockState(below).getBlock().getRegistryName() + ", lowest " + lowest;
                VS2Port.LOGGER.info("[assemble test] {} back to blocks: the player{}", what, at);
                if (Boolean.getBoolean("vs2port.assembletrace")) VS2Port.LOGGER.info("[assemble test] trace {}", trace);
                if (lowest < -0.02 || !player.onGround || player.isInWater() || !(mc.world.getBlockState(below).getBlock() == Blocks.PLANKS || mc.world.getBlockState(below).getBlock() == Blocks.OAK_STAIRS)) {
                    failures += "\n" + what + " back to blocks: the player" + at + trace;
                }
                if (failures.isEmpty() && --repeats > 0) build--;
                if (++build <= Integer.parseInt(RANGE[1])) {
                    step = 0;
                    ticks = 0;
                    return null;
                }
                if (!failures.isEmpty()) return fail(failures);
                VS2Port.LOGGER.info("[assemble test] PASSED");
                return true;
            }
            default:
                throw new IllegalStateException();
        }
    }

    private void check(Build what, String when, EntityPlayer player, Vec3d on) {
        String result = String.format("%s %s: the player is at %.2f %.2f %.2f on the ship, lowest %.3f, frozen for %d ticks", what, when, on.x, on.y, on.z, lowest, frozen);
        VS2Port.LOGGER.info("[assemble test] {}", result);
        if (on.y < 0.9 || lowest < -0.02 || on.distanceTo(new Vec3d(0.5, 1, 0.5)) > 5 || frozen > 2) failures += "\n" + result;
    }

    /** Of the player's feet above the floor. */
    private double height(EntityPlayer player) {
        Ship ship = deck == null ? null : ShipApi.shipAt(mc.world, deck);
        return ship == null ? player.posY - floor.getY() - 1 : ShipApi.toShip(ship, player.getPositionVector()).y - deck.getY() - 1;
    }

    private String pig(WorldServer world, String when) {
        if (!(world.getEntityByID(pigId) instanceof EntityPig pig)) return "the pig is gone";
        for (Ship ship : ShipApi.shipsTouching(world, pig.getEntityBoundingBox().grow(3))) {
            Vec3d on = ShipApi.toShip(ship, pig.getPositionVector());
            double height = on.y - world.getTopSolidOrLiquidBlock(new BlockPos(on)).getY();
            VS2Port.LOGGER.info("[assemble test] {}: the pig is {} above the ship's highest block there, in water: {}", when, height, pig.isInWater());
            if (height < -1.6 || pig.isInWater()) failures += "\n" + when + ": the pig fell through";
            pig.setDead();
            return "";
        }
        failures += "\n" + when + ": the pig is not at the ship but at " + pig.getPositionVector();
        pig.setDead();
        return "";
    }

    private String build(WorldServer world, EntityPlayerMP player, Build what) {
        // High up, so that this works in any world. With -Dvs2port.assembleground=true on the ground instead, like most players do
        BlockPos corner = new BlockPos(500 + build * 64, 120, 100);
        boolean ground = Boolean.getBoolean("vs2port.assembleground");
        if (ground) corner = new BlockPos(corner.getX(), world.getChunk(corner).getHeight(corner) - 1, corner.getZ());
        boolean water = what != Build.RAFT_ON_LAND && what != Build.FLYING_RAFT && what != Build.BIG_RAFT;
        int size = what == Build.BIG_RAFT ? 24 : 10;
        if (water || !ground) for (BlockPos pos : BlockPos.getAllInBox(corner.add(-size, -5, -size), corner.add(size, 0, size))) {
            boolean edge = pos.getY() == corner.getY() - 5 || Math.abs(pos.getX() - corner.getX()) == size || Math.abs(pos.getZ() - corner.getZ()) == size;
            world.setBlockState(pos, edge || !water ? Blocks.STONE.getDefaultState() : Blocks.WATER.getDefaultState(), 2);
        }
        BlockPos stand;
        if (water) {
            BlockPos low = corner.add(-1, what == Build.BOAT_IN_WATER ? 0 : 1, -3);
            for (int[] part : BOAT) {
                world.setBlockState(low.add(part[0], part[1], part[2]), part[3] < 0 ? Blocks.PLANKS.getDefaultState().withProperty(BlockPlanks.VARIANT, BlockPlanks.EnumType.OAK)
                    : Blocks.OAK_STAIRS.getStateFromMeta(part[3]));
            }
            helm = low.add(1, 1, 4);
            stand = low.add(1, 0, 2);
        } else {
            int half = what == Build.BIG_RAFT ? 20 : 3;
            for (BlockPos pos : BlockPos.getAllInBox(corner.add(-half, 1, -half), corner.add(half, 1, half))) world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
            helm = corner.add(0, 2, 2);
            stand = corner.up();
            if (what == Build.FLYING_RAFT) {
                for (BlockPos pos : BlockPos.getAllInBox(corner.add(-3, 2, -3), corner.add(3, 3, -3))) world.setBlockState(pos, BalloonBlock.PLAIN.getDefaultState());
            }
        }
        world.setBlockState(helm, HelmBlock.OAK.getDefaultState().withProperty(HelmBlock.FACING, EnumFacing.NORTH));
        EntityPig pig = new EntityPig(world);
        pig.tasks.taskEntries.clear();
        pig.setPosition(stand.getX() + 0.5, stand.getY() + 1.1, stand.getZ() - 0.4);
        world.spawnEntity(pig);
        pigId = pig.getEntityId();
        player.capabilities.isFlying = false;
        player.sendPlayerAbilities();
        player.connection.setPlayerLocation(stand.getX() + 0.5, stand.getY() + 1.1, stand.getZ() + 0.5, 0, 20);
        floor = stand;
        wrongBefore = wrongLight(world, floor);
        return "";
    }

    private void light(WorldServer world, BlockPos middle, String when) {
        int wrong = wrongLight(world, middle);
        VS2Port.LOGGER.info("[assemble test] {}: {} places have wrong light, {} before", when, wrong, wrongBefore);
        if (wrong > wrongBefore + 10) failures += "\n" + when + ": wrong light in " + wrong + " places, " + wrongBefore + " before";
    }

    /** How many places don't have the sky light that the game's own rule gives them. */
    private static int wrongLight(WorldServer world, BlockPos middle) {
        int wrong = 0;
        for (BlockPos pos : BlockPos.getAllInBox(middle.add(-23, -5, -23), middle.add(23, 4, 23))) {
            if (pos.getY() < 1 || world.getChunk(pos).getBlockStorageArray()[pos.getY() >> 4] == null) continue;
            int best = 0;
            for (EnumFacing side : EnumFacing.VALUES) best = Math.max(best, world.getLightFor(EnumSkyBlock.SKY, pos.offset(side)));
            int opacity = Math.max(1, world.getBlockState(pos).getLightOpacity(world, pos));
            int right = world.canSeeSky(pos) ? 15 : Math.max(0, best - opacity);
            if (world.getLightFor(EnumSkyBlock.SKY, pos) != right) wrong++;
        }
        return wrong;
    }

    private void ask(BiFunction<WorldServer, EntityPlayerMP, String> question) {
        answer = null;
        mc.getIntegratedServer().addScheduledTask(() -> {
            try {
                answer = question.apply(mc.getIntegratedServer().getWorld(0), mc.getIntegratedServer().getPlayerList().getPlayers().get(0));
            } catch (RuntimeException e) {
                VS2Port.LOGGER.error("[assemble test] the server could not answer", e);
                answer = e.toString();
            }
        });
    }

    private static void hold(KeyBinding key, boolean down) { KeyBinding.setKeyBindState(key.getKeyCode(), down); }

    private Boolean wait(String why) {
        problem = why;
        return null;
    }

    private Boolean fail(String why) {
        problem = why;
        ticks = MAX_TICKS;
        return null;
    }

    private Boolean next() {
        step++;
        ticks = 0;
        return null;
    }
}
