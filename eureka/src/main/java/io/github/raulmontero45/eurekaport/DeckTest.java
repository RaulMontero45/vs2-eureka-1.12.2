package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.AutoTest;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockFarmland;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockPressurePlate;
import net.minecraft.block.BlockBed;
import net.minecraft.entity.EntityLeashKnot;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;

/** Uses what is on deck of a turned ship: ladder, pressure plate, hopper, water, crops, and in the end dynamite. */
public final class DeckTest implements AutoTest.Step {

    private static final int MAX_TICKS = 300;
    private static final Vec3d FAR = new Vec3d(400.5, 200, -380.5);
    private static final BlockPos LADDER = new BlockPos(0, 1, -3);
    private static final BlockPos PLATE = new BlockPos(-3, 1, 0);
    private static final BlockPos HOPPER = new BlockPos(3, 1, 0);
    private static final BlockPos WATER = new BlockPos(3, 1, 3);
    private static final BlockPos FARM = new BlockPos(-3, 1, -3);

    private final Minecraft mc = Minecraft.getMinecraft();
    private final StringBuilder failures = new StringBuilder();
    private int step;
    private int ticks;
    private String problem = "";
    private volatile String answer;
    private volatile BlockPos deck;
    private volatile int itemId;
    private volatile int before;
    private double highest;
    private boolean stepped;
    private NBTTagCompound saved;
    private volatile Vector3d speedBefore;

    /** While it isn't static, the ship hovers, and drives as fast as this if it isn't null. */
    /** With -Dvs2port.decktest.arrives=0, the player falls, as they would if the server was far behind. */
    private static final int SHIP_ARRIVES = Integer.getInteger("vs2port.decktest.arrives", 10);

    private static volatile Vector3d drive;
    private static volatile long hovering = -1;

    static { ShipApi.onPhysicsTick(level -> {
        PhysShip ship = hovering < 0 ? null : level.getShipById(hovering);
        if (ship == null) return;
        Vector3d speed = new Vector3d(ship.getVelocity());
        Vector3d wanted = drive;
        Vector3d push = wanted == null ? new Vector3d(0, -speed.y, 0) : new Vector3d(wanted).sub(speed);
        ship.applyInvariantForce(push.mul(2).add(0, 10, 0).mul(ship.getMass()));
    }); }

    public DeckTest() { MinecraftForge.EVENT_BUS.register(this); }

    @SubscribeEvent
    public void onSound(PlaySoundEvent event) { stepped |= event.getName().equals("block.wood.step"); }

    @Override
    public Boolean tick() {
        ticks++;
        Boolean done = run();
        if (done == null && ticks < MAX_TICKS) return null;
        hold(mc.gameSettings.keyBindForward, false);
        MinecraftForge.EVENT_BUS.unregister(this);
        hovering = -1;
        if (done != null) return done;
        VS2Port.LOGGER.error("[deck test] FAILED in step {}: {}{}", step, problem, failures);
        return false;
    }

    private Boolean run() {
        EntityPlayerSP player = mc.player;
        if (answer != null && !answer.isEmpty()) {
            // Go on, to hear about everything that is wrong at once
            failures.append('\n').append(answer);
            VS2Port.LOGGER.error("[deck test] {}", answer);
            answer = "";
        }
        if (step > 0 && (deck == null || ShipApi.shipAt(mc.world, deck) == null)) return wait("no ship");
        Ship ship = step == 0 ? null : ShipApi.shipAt(mc.world, deck);
        switch (step) {
            case 0:
                ask(this::build);
                return next();
            case 1:
                if (answer == null || ticks < 40 || mc.world.getBlockState(deck.add(LADDER)).getBlock() != Blocks.LADDER) return wait("the ship does not show");
                go(0.5, 1.1, -0.5);
                return next();
            case 2:
                if (ticks < 30 || !player.onGround) return wait("the player does not stand at " + on(ship));
                stepped = false;
                highest = 0;
                return next();
            case 3: {
                lookAt(ship, new Vec3d(deck).add(0.5, 2.6, -3.5));
                hold(mc.gameSettings.keyBindForward, true);
                highest = Math.max(highest, on(ship).y);
                if (ticks < 70 && highest < 4) return null;
                hold(mc.gameSettings.keyBindForward, false);
                say(highest > 3, "climbed the ladder to " + highest + ", now at " + on(ship));
                say(stepped, "heard steps on the deck");
                go(PLATE.getX() + 0.5, 1.2, PLATE.getZ() + 0.5);
                return next();
            }
            case 4:
                if (ticks < 30) return null;
                ask((world, server) -> {
                    say(world.getBlockState(deck.add(PLATE)).getValue(BlockPressurePlate.POWERED), "the pressure plate notices the player");
                    EntityItem item = drop(world, new Vec3d(HOPPER).add(0.5, 1.3, 0.5));
                    itemId = item.getEntityId();
                    return "";
                });
                go(WATER.getX() + 0.5, 1.5, WATER.getZ() + 0.5);
                return next();
            case 5:
                if (answer == null || ticks < 40) return null;
                say(player.isInWater(), "the player swims in the pool on deck");
                ask((world, server) -> {
                    say(!((TileEntityHopper) world.getTileEntity(deck.add(HOPPER))).getStackInSlot(0).isEmpty(), "the hopper picks up an item");
                    world.getGameRules().setOrCreateGameRule("randomTickSpeed", "3000");
                    EntityItemFrame frame = new EntityItemFrame(world, deck.add(1, 1, 3), EnumFacing.WEST);
                    say(frame.onValidSurface(), "an item frame fits on the ship");
                    frame.setDisplayedItem(new ItemStack(Items.DIAMOND));
                    world.spawnEntity(frame);
                    return "";
                });
                go(-0.5, 1.1, 3.5);
                return next();
            case 6: {
                if (answer == null || ticks < 20) return null;
                if (ticks == 20) {
                    if (frame() == null) {
                        say(false, "the player sees the item frame");
                        step = 8;
                        ticks = 0;
                        return null;
                    }
                    say(true, "the player sees the item frame");
                }
                lookAtPoint(ShipApi.toWorld(ship, frame().getPositionVector()));
                if (ticks < 25) return null;
                say(mc.objectMouseOver != null && mc.objectMouseOver.entityHit == frame(), "the player aims at the item frame: " + mc.objectMouseOver);
                ScreenShotHelper.saveScreenshot(mc.gameDir, "vs2-frame.png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
                mc.playerController.attackEntity(player, frame());
                mc.playerController.attackEntity(player, frame());
                return next();
            }
            case 7:
                if (ticks < 10 || ticks < 60 && frame() != null) return null;
                say(frame() == null, "the item frame falls off when it is hit");
                go(-0.5, 1.1, 2.5);
                return next();
            case 8:
                if (answer == null || ticks < 100) return null;
                ask((world, server) -> {
                    var crop = world.getBlockState(deck.add(FARM).up());
                    say(crop.getBlock() == Blocks.WHEAT && crop.getValue(BlockCrops.AGE) > 0, "wheat grows: " + crop);
                    world.getGameRules().setOrCreateGameRule("randomTickSpeed", "3");
                    // For the bed
                    world.setWorldTime(14000);
                    return "";
                });
                return next();
            case 9:
                if (answer == null || ticks < 5) return null;
                ask((world, server) -> {
                    Vec3d open = ShipApi.toWorld(world, new Vec3d(deck).add(0.5, 1, 2.5));
                    int rain = world.getPrecipitationHeight(new BlockPos(open)).getY();
                    say(Math.abs(rain - open.y) < 1.01, "rain stops at height " + rain + " of the deck at " + open.y);

                    BlockPos foot = deck.add(-3, 1, 3);
                    world.setBlockState(foot, Blocks.BED.getDefaultState().withProperty(BlockBed.FACING, EnumFacing.EAST), 2);
                    world.setBlockState(foot.east(), Blocks.BED.getDefaultState().withProperty(BlockBed.FACING, EnumFacing.EAST).withProperty(BlockBed.PART, BlockBed.EnumPartType.HEAD), 2);
                    Object result = server.trySleep(foot.east());
                    Vec3d lying = server.getPositionVector();
                    server.wakeUpPlayer(true, true, true);
                    say(result == EntityPlayer.SleepResult.OK, "sleeping on the ship: " + result);
                    Vec3d bed = ShipApi.toWorld(world, new Vec3d(foot.east()).add(0.5, 0.7, 0.5));
                    say(lying.distanceTo(bed) < 1, "the sleeper lies in the bed, " + lying + " and " + bed);
                    say(server.getPositionVector().distanceTo(bed) < 4, "the player gets up next to it, at " + server.getPositionVector());
                    BlockPos spawn = EntityPlayer.getBedSpawnLocation(world, foot.east(), false);
                    say(spawn != null, "the bed is a place to respawn");
                    world.setWorldTime(1000);

                    BlockPos fence = deck.add(0, 1, 3);
                    world.setBlockState(fence, Blocks.OAK_FENCE.getDefaultState());
                    EntityPig pig = new EntityPig(world);
                    Vec3d at = ShipApi.toWorld(world, new Vec3d(deck).add(0.5, 1.1, 1.5));
                    pig.setPosition(at.x, at.y, at.z);
                    world.spawnEntity(pig);
                    pig.setLeashHolder(EntityLeashKnot.createKnot(world, fence), true);
                    itemId = pig.getEntityId();
                    Vec3d back = ShipApi.toWorld(world, new Vec3d(deck).add(0.5, 1.1, 0.5));
                    server.connection.setPlayerLocation(back.x, back.y, back.z, 0, 20);
                    return "";
                });
                return next();
            case 10:
                if (answer == null || ticks < 40) return null;
                ask((world, server) -> {
                    EntityPig pig = (EntityPig) world.getEntityByID(itemId);
                    if (pig == null) return "the pig is gone";
                    say(pig.getLeashed(), "the pig is still tied to the fence");
                    NBTTagCompound tag = pig.writeToNBT(new NBTTagCompound());
                    Vec3d was = pig.getPositionVector();
                    pig.clearLeashed(true, false);
                    pig.setDead();
                    // As if the mob was saved elsewhere, and the ship moved meanwhile
                    EntityPig again = new EntityPig(world);
                    again.readFromNBT(tag);
                    again.setUniqueId(java.util.UUID.randomUUID());
                    again.setPosition(was.x + 6, was.y, was.z);
                    world.spawnEntity(again);
                    say(again.getPositionVector().distanceTo(was) < 0.1, "a loaded mob is back at its place, off by " + again.getPositionVector().distanceTo(was));
                    again.setDead();
                    return "";
                });
                return next();
            case 11:
                if (answer == null || ticks < 10) return null;
                ask((world, server) -> {
                    // As if the player left, the ship went on, and the player came back. The core moves it on its next tick
                    saved = server.writeToNBT(new NBTTagCompound());
                    move(world, new Vector3d(12, 1, 5));
                    return "";
                });
                return next();
            case 12:
                // From when the server did it, or the player comes back before the ship is there on their screen
                if (answer == null) ticks = 0;
                if (answer == null || ticks < SHIP_ARRIVES) return null;
                ask((world, server) -> {
                    EntityPlayerMP back = new EntityPlayerMP(server.server, world, server.getGameProfile(), new net.minecraft.server.management.PlayerInteractionManager(world));
                    // The new player took over the real one's advancements, but has no connection to tell anyone about them
                    server.getAdvancements().setPlayer(server);
                    back.readFromNBT(saved);
                    Vec3d at = ShipApi.toShip(ShipApi.shipAt(world, deck), back.getPositionVector()).subtract(new Vec3d(deck));
                    say(at.distanceTo(new Vec3d(0.5, 1, 0.5)) < 0.5, "who comes back is on the ship again, at " + at);
                    Vec3d to = ShipApi.toWorld(world, new Vec3d(deck).add(0.5, 1.1, 0.5));
                    server.connection.setPlayerLocation(to.x, to.y, to.z, 0, 20);
                    ServerShip real = (ServerShip) ShipApi.shipAt(world, deck);
                    hovering = real.getId();
                    drive = new Vector3d(5, 0, 0);
                    real.setStatic(false);
                    return "";
                });
                return next();
            case 13:
                if (answer == null) return answerBefore(1, 90);
                if (ticks < 30) return null;
                // The ship drives while the player drops something
                if (ticks == 45) ask((world, server) -> {
                    EntityItem item = server.dropItem(new ItemStack(Items.DIAMOND), false, true);
                    itemId = item.getEntityId();
                    return "";
                });
                if (ticks < 90) return null;
                ask((world, server) -> {
                    double fast = ShipApi.shipAt(world, deck).getVelocity().x();
                    say(fast > 4, "the ship drives, at " + fast);
                    drive = null;
                    if (world.getEntityByID(itemId) == null) return "the dropped item is gone";
                    Vec3d at = ShipApi.toShip(ShipApi.shipAt(world, deck), world.getEntityByID(itemId).getPositionVector()).subtract(new Vec3d(deck));
                    say(at.y > 0.9 && at.distanceTo(new Vec3d(0.5, 1, 0.5)) < 4, "an item dropped on the moving ship stays on it, at " + at);
                    return "";
                });
                Vec3d now = on(ship);
                say(now.y > 0.9 && now.distanceTo(new Vec3d(0.5, 1, 0.5)) < 0.7, "the player stays on the moving ship, at " + now);
                return next();
            case 14:
                if (answer == null) return null;
                ask((world, server) -> {
                    before = count(world);
                    speedBefore = new Vector3d(ShipApi.shipAt(world, deck).getVelocity());
                    Vec3d at = ShipApi.toWorld(world, new Vec3d(deck).add(-4.5, 0.5, 0.5));
                    world.createExplosion(null, at.x, at.y, at.z, 4, true);
                    return "";
                });
                return next();
            case 15:
                if (answer == null) return answerBefore(6);
                if (ticks < 6) return null;
                if (ticks == 6) ask((world, server) -> {
                    int left = count(world);
                    say(left < before - 5 && left > 5, "the explosion broke " + (before - left) + " of " + before + " blocks");
                    Vector3d speed = new Vector3d(ShipApi.shipAt(world, deck).getVelocity());
                    say(speed.x - speedBefore.x > 0.5, "the explosion pushed the ship, from " + speedBefore + " to " + speed);
                    itemId = left;
                    return "";
                });
                if (ticks < 20) return null;
                int seen = count(mc.world);
                say(seen == itemId, "the player sees " + seen + " blocks left of " + itemId);
                ask((world, server) -> {
                    Vec3d to = ShipApi.toWorld(world, new Vec3d(deck).add(0.5, 1.1, 0.5));
                    server.connection.setPlayerLocation(to.x, to.y, to.z, 0, 20);
                    return "";
                });
                return next();
            case 16:
                if (answer == null) return answerBefore(20, 26);
                if (ticks < 20) return null;
                if (ticks == 20) ask((world, server) -> {
                    ServerShip turning = (ServerShip) ShipApi.shipAt(world, deck);
                    CoreManager.ships().getShips().teleportShip(turning, CoreManager.core().newShipTeleportData(new Vector3d(turning.getTransform().getPositionInWorld()),
                        turning.getTransform().getShipToWorldRotation(), new Vector3d(), new Vector3d(0, 1.5, 0), null, null, null));
                    return "";
                });
                if (ticks < 26) return null;
                if (ticks == 26) {
                    say(ShipRider.shipOf(player) != null, "the player rides the turning ship, which turns at " + ship.getAngularVelocity());
                    ask((world, server) -> {
                        server.capabilities.isFlying = true;
                        server.sendPlayerAbilities();
                        server.connection.setPlayerLocation(FAR.x, FAR.y, FAR.z, 0, 20);
                        return "";
                    });
                }
                if (ticks < 66) return null;
                say(player.getPositionVector().distanceTo(FAR) < 1, "who teleports away from a turning ship stays there, at " + player.getPositionVector());
                if (failures.length() > 0) return fail();
                VS2Port.LOGGER.info("[deck test] PASSED");
                MinecraftForge.EVENT_BUS.unregister(this);
                return true;
            default:
                throw new IllegalStateException();
        }
    }

    /** A busy server can take long to answer. Holds the clock, so that what happens at these ticks isn't skipped. */
    private Boolean answerBefore(int... moments) {
        for (int moment : moments) if (ticks == moment) ticks--;
        return null;
    }

    private void say(boolean good, String what) {
        VS2Port.LOGGER.info("[deck test] {}: {}", good ? "ok" : "WRONG", what);
        if (!good) synchronized (failures) { failures.append("\nWRONG: ").append(what); }
    }

    private int count(net.minecraft.world.World world) {
        int found = 0;
        for (BlockPos pos : BlockPos.getAllInBox(deck.add(-5, -1, -5), deck.add(5, 6, 5))) if (world.getBlockState(pos).getBlock() == Blocks.PLANKS) found++;
        return found;
    }

    private EntityItem drop(WorldServer world, Vec3d on) {
        Vec3d at = ShipApi.toWorld(world, new Vec3d(deck).add(on));
        EntityItem item = new EntityItem(world, at.x, at.y, at.z, new ItemStack(Items.GOLD_INGOT));
        item.motionX = item.motionY = item.motionZ = 0;
        item.setInfinitePickupDelay();
        world.spawnEntity(item);
        return item;
    }

    private void move(WorldServer world, Vector3d by) {
        ServerShip ship = (ServerShip) ShipApi.shipAt(world, deck);
        CoreManager.ships().getShips().teleportShip(ship, CoreManager.core().newShipTeleportData(new Vector3d(ship.getTransform().getPositionInWorld()).add(by),
            ship.getTransform().getShipToWorldRotation(), new Vector3d(), new Vector3d(), null, null, null));
    }

    private String build(WorldServer world, EntityPlayerMP player) {
        BlockPos at = new BlockPos(300, 150, -300);
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(at.add(-4, 0, -4), at.add(4, 0, 4))) all.add(pos.toImmutable());
        // The wall behind the ladder
        for (int y = 1; y <= 4; y++) all.add(at.add(0, y, -4));
        for (EnumFacing side : EnumFacing.HORIZONTALS) all.add(at.add(WATER).offset(side));
        for (BlockPos pos : all) world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
        for (int y = 0; y < 4; y++) {
            world.setBlockState(at.add(LADDER).up(y), Blocks.LADDER.getDefaultState().withProperty(BlockLadder.FACING, EnumFacing.SOUTH));
            all.add(at.add(LADDER).up(y));
        }
        world.setBlockState(at.add(PLATE), Blocks.WOODEN_PRESSURE_PLATE.getDefaultState());
        world.setBlockState(at.add(HOPPER), Blocks.HOPPER.getDefaultState());
        world.setBlockState(at.add(FARM), Blocks.FARMLAND.getDefaultState().withProperty(BlockFarmland.MOISTURE, 7));
        world.setBlockState(at.add(FARM).up(), Blocks.WHEAT.getDefaultState());
        all.addAll(List.of(at.add(PLATE), at.add(HOPPER), at.add(FARM), at.add(FARM).up()));
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.connection.setPlayerLocation(at.getX() + 0.5, at.getY() + 8, at.getZ() + 0.5, 0, 20);
        ServerShip ship = (ServerShip) ShipApi.makeShip(world, all);
        ship.setStatic(true);
        deck = new BlockPos(ShipApi.toShip(ship, new Vec3d(at).add(0.5, 0.5, 0.5)));
        world.setBlockState(deck.add(WATER), Blocks.WATER.getDefaultState());
        CoreManager.ships().getShips().teleportShip(ship, CoreManager.core().newShipTeleportData(new Vector3d(ship.getTransform().getPositionInWorld()),
            new Quaterniond().rotateY(Math.toRadians(30)), new Vector3d(), new Vector3d(), null, null, null));
        return "";
    }

    private Vec3d on(Ship ship) { return ShipApi.toShip(ship, mc.player.getPositionVector()).subtract(new Vec3d(deck)); }

    /** Lets the player stand at this place on deck. */
    private void go(double x, double y, double z) {
        mc.getIntegratedServer().addScheduledTask(() -> {
            WorldServer world = mc.getIntegratedServer().getWorld(0);
            EntityPlayerMP player = mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
            player.capabilities.isFlying = false;
            player.sendPlayerAbilities();
            Vec3d at = ShipApi.toWorld(world, new Vec3d(deck).add(x, y, z));
            player.connection.setPlayerLocation(at.x, at.y, at.z, 0, 20);
        });
    }

    private EntityItemFrame frame() {
        for (Entity entity : mc.world.loadedEntityList) if (entity instanceof EntityItemFrame && !entity.isDead) return (EntityItemFrame) entity;
        return null;
    }

    private void lookAtPoint(Vec3d target) {
        Vec3d way = target.subtract(mc.player.getPositionEyes(1));
        mc.player.rotationYaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        mc.player.rotationPitch = (float) -Math.toDegrees(Math.atan2(way.y, Math.sqrt(way.x * way.x + way.z * way.z)));
    }

    private void lookAt(Ship ship, Vec3d target) {
        Vec3d way = ShipApi.toWorld(ship, target).subtract(mc.player.getPositionEyes(1));
        mc.player.rotationYaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        mc.player.rotationPitch = 0;
    }

    private void ask(BiFunction<WorldServer, EntityPlayerMP, String> question) {
        answer = null;
        mc.getIntegratedServer().addScheduledTask(() -> {
            try {
                answer = question.apply(mc.getIntegratedServer().getWorld(0), mc.getIntegratedServer().getPlayerList().getPlayers().get(0));
            } catch (RuntimeException e) {
                VS2Port.LOGGER.error("[deck test] the server could not answer", e);
                answer = e.toString();
            }
        });
    }

    private static void hold(KeyBinding key, boolean down) { KeyBinding.setKeyBindState(key.getKeyCode(), down); }

    private Boolean wait(String why) {
        problem = why;
        return null;
    }

    private Boolean fail() {
        problem = "";
        ticks = MAX_TICKS;
        return null;
    }

    private Boolean next() {
        step++;
        ticks = 0;
        return null;
    }
}
