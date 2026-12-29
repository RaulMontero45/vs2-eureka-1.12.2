package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.AutoTest;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ShipItems;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.client.ShipInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.block.BlockStone;
import net.minecraft.client.Minecraft;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.CommandResultStats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.ServerShip;

/** VS2's tools, its /vs command, splitting, block weights and Eureka's API. The splitting only if the settings have it on. */
public final class ToolsTest implements AutoTest.Step {

    private static final BlockPos AT = new BlockPos(-600, 180, 300);

    private final Minecraft mc = Minecraft.getMinecraft();
    private final List<BooleanSupplier> steps = new ArrayList<>();
    private final List<String> heard = new ArrayList<>();
    private volatile Boolean result;
    private volatile boolean busy;
    private boolean good = true;
    private int step;
    private int waited;
    private WorldServer world;
    private EntityPlayerMP player;
    private ServerShip ship;
    private ServerShip part;
    private BlockPos block;
    private long before;

    public ToolsTest() {
        steps.add(() -> {
            player.capabilities.isFlying = true;
            player.sendPlayerAbilities();
            player.connection.setPlayerLocation(AT.getX() + 10.5, AT.getY() + 12, AT.getZ() + 0.5, 0, 60);
            return true;
        });
        steps.add(() -> waited > 40);
        steps.add(() -> { weights(); creators(); return true; });
        steps.add(() -> waited > 10);
        steps.add(() -> { commands(); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { afterScaling(); return true; });
        steps.add(() -> waited > 10);
        steps.add(() -> { afterTeleport(); removing(); return true; });
        steps.add(() -> { areas(); return true; });
        steps.add(() -> waited > 10);
        steps.add(() -> { splittingStart(); return true; });
        steps.add(() -> !splittingOn() || shipCount() > before || waited > 100);
        steps.add(() -> { splittingEnd(); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { apiStart(); return true; });
        steps.add(this::apiSteer);
        steps.add(() -> { say(heard.stream().noneMatch(line -> line.contains("command.valkyrienskies") && !line.contains(" ")), "all answers: " + heard); return true; });
    }

    private static boolean splittingOn() { return VS2Config.enableConnectivity && VS2Config.enableSplitting; }

    @Override
    public Boolean tick() {
        if (result != null || busy) return result;
        busy = true;
        MinecraftServer server = mc.getIntegratedServer();
        server.addScheduledTask(() -> {
            try {
                world = server.getWorld(0);
                player = server.getPlayerList().getPlayers().get(0);
                waited++;
                if (steps.get(step).getAsBoolean()) {
                    step++;
                    waited = 0;
                }
                if (step == steps.size()) finish();
            } catch (Exception e) {
                VS2Port.LOGGER.error("[tools test] FAILED in step {}", step, e);
                result = false;
            } finally {
                busy = false;
            }
        });
        return null;
    }

    private void finish() {
        VS2Port.LOGGER.info("[tools test] {}", good ? "PASSED" : "FAILED");
        result = good;
    }

    private void say(boolean right, String text) {
        good &= right;
        VS2Port.LOGGER.info("[tools test] {} {}", right ? "right:" : "WRONG:", text);
    }

    private void near(double value, double wanted, String what) { say(Math.abs(value - wanted) < 0.01 * Math.max(1, Math.abs(wanted)), what + " is " + value + ", expected " + wanted); }

    private static double mass(ServerShip ship) { return ship.getInertiaData().getMass(); }
    private static long shipCount() { return CoreManager.ships().getShips().getAllShips().size(); }
    private static ServerShip at(World world, BlockPos pos) { return (ServerShip) ShipApi.shipAt(world, pos); }

    private void use(Item item, BlockPos pos) { use(new ItemStack(item), pos); }

    private void use(ItemStack stack, BlockPos pos) {
        player.setHeldItem(EnumHand.MAIN_HAND, stack);
        stack.getItem().onItemUse(player, world, pos, EnumHand.MAIN_HAND, EnumFacing.UP, 0.5F, 1, 0.5F);
        player.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private ServerShip newest() {
        ServerShip newest = null;
        for (ServerShip ship : CoreManager.ships().getShips().getAllShips()) if (newest == null || ship.getId() > newest.getId()) newest = ship;
        return newest;
    }

    /** A block of the ship: the one at its middle, for ships of an odd size. */
    private static BlockPos blockOf(ServerShip ship) { return new BlockPos(ShipApi.toShip(ship, new Vec3d(ship.getTransform().getPositionInWorld().x(), ship.getTransform().getPositionInWorld().y(), ship.getTransform().getPositionInWorld().z()))); }

    /** Runs it like a player with all rights, and remembers the answer. */
    private int command(String text) {
        ICommandSender sender = new ICommandSender() {
            @Override public String getName() { return "tools test"; }
            @Override public boolean canUseCommand(int level, String name) { return true; }
            @Override public World getEntityWorld() { return world; }
            @Override public MinecraftServer getServer() { return world.getMinecraftServer(); }
            @Override public BlockPos getPosition() { return AT; }
            @Override public Vec3d getPositionVector() { return new Vec3d(AT); }
            @Override public Entity getCommandSenderEntity() { return player; }
            @Override public boolean sendCommandFeedback() { return true; }
            @Override public void setCommandStat(CommandResultStats.Type type, int amount) { }
            @Override public void sendMessage(ITextComponent message) { heard.add(message.getUnformattedText()); }
        };
        return world.getMinecraftServer().getCommandManager().executeCommand(sender, text);
    }

    private String answer(String text) {
        command(text);
        return heard.isEmpty() ? "" : heard.get(heard.size() - 1);
    }

    private void weights() {
        var blocks = CoreManager.blocks();
        near(blocks.get(Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.GRANITE)).mass, 2500, "granite");
        near(blocks.get(Blocks.GOLD_BLOCK.getDefaultState()).mass, 19300, "a gold block");
        near(blocks.get(Blocks.STONE_SLAB.getDefaultState()).mass, 1250, "a stone slab");
        near(blocks.get(Blocks.LEAVES.getDefaultState()).mass, 200, "leaves");
        near(blocks.get(Blocks.WOOL.getDefaultState()).mass, 500, "wool");
        near(blocks.get(Blocks.MOB_SPAWNER.getDefaultState()).mass, VS2Config.defaultBlockMass, "a spawner");
        near(blocks.get(EngineBlock.INSTANCE.getDefaultState()).mass, 3200, "an engine");
        String text = ShipInfo.massText(Item.getItemFromBlock(Blocks.STONE), 1);
        say(text.equals("Mass: 2500.0kg"), "the text for granite: " + text);
    }

    private void creators() {
        world.setBlockState(AT, Blocks.GOLD_BLOCK.getDefaultState());
        use(ShipItems.SHIP_CREATOR, AT);
        ship = newest();
        ship.setStatic(true);
        block = blockOf(ship);
        say(world.isAirBlock(AT) && world.getBlockState(block).getBlock() == Blocks.GOLD_BLOCK, "the ship creator made a ship");
        near(mass(ship), 19300, "its weight");

        BlockPos small = AT.add(4, 0, 0);
        world.setBlockState(small, Blocks.GOLD_BLOCK.getDefaultState());
        use(ShipItems.SHIP_CREATOR_SMALLER, small);
        ServerShip mini = newest();
        mini.setStatic(true);
        near(mini.getTransform().getShipToWorldScaling().x(), 0.5, "the mini ship's scale");
        double off = new Vector3d(mini.getTransform().getPositionInWorld()).distance(small.getX() + 0.5, small.getY() + 0.5, small.getZ() + 0.5);
        say(off < 0.01, "the mini ship is in the block's place, off by " + off);
        part = mini;
    }

    private void commands() {
        String old = ship.getSlug();
        String found = answer("vs set-static " + old + " true");
        say(found.contains("1") && ship.isStatic(), "set-static: " + found);
        command("vs rename " + old + " golden");
        say("golden".equals(ship.getSlug()), "rename: " + ship.getSlug());
        String air = answer("vs get-air");
        say(air.contains("density"), "get-air: " + air);
        String gravity = answer("vs get-gravity");
        say(gravity.contains("10"), "get-gravity: " + gravity);
        String none = answer("vs delete nosuchship");
        say(shipCount() > 0, "an unknown ship: " + none);
        double mass = mass(ship);
        String again = answer("vs remass golden");
        near(mass(ship), mass, "the weight after remass (" + again + ")");
        String backend = answer("vs backend engine");
        say(backend.contains("KRUNCH_CLASSIC"), "backend: " + backend);
        command("vs scale @v[slug=golden,limit=1] 2");
    }

    private void afterScaling() {
        near(ship.getTransform().getShipToWorldScaling().x(), 2, "the scale after the command");
        command("vs teleport golden ~10 ~5 ~ 0 90 0");
    }

    private void afterTeleport() {
        Vector3dc place = ship.getTransform().getPositionInWorld();
        double off = place.distance(AT.getX() + 10, AT.getY() + 5, AT.getZ());
        say(off < 0.1, "teleported to " + place + ", off by " + off);
        Vector3d ahead = ship.getTransform().getShipToWorldRotation().transform(new Vector3d(0, 0, 1));
        near(ahead.x, 1, "its z axis after a turn by 90 degrees");
    }

    private void removing() {
        String name = part.getSlug();
        command("vs delete " + name + " true");
        say(CoreManager.ships().getShips().getAllShips().getById(part.getId()) == null, "delete took the mini ship away");
        BlockPos middle = blockOf(ship);
        Vec3d here = ShipApi.toWorld(world, new Vec3d(middle).add(0.5, 0.5, 0.5));
        player.setSneaking(true);
        use(ShipItems.SHIP_REMOVER, middle);
        player.setSneaking(false);
        say(CoreManager.ships().getShips().getAllShips().getById(ship.getId()) == null, "the remover took the ship away");
        int items = world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(here, here).grow(4)).size();
        say(items == 1, "and left " + items + " item");
    }

    private void areas() {
        BlockPos from = AT.add(0, 0, 20);
        for (BlockPos pos : BlockPos.getAllInBox(from, from.add(8, 0, 2))) world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
        world.setBlockState(from.add(4, 0, 1), Blocks.BEDROCK.getDefaultState());
        ItemStack stack = new ItemStack(ShipItems.AREA_ASSEMBLER);
        use(stack, from);
        use(stack, from.add(8, 0, 2));
        ship = newest();
        ship.setStatic(true);
        near(mass(ship), 26 * 500, "the weight of the area without its bedrock");
        say(world.getBlockState(from.add(4, 0, 1)).getBlock() == Blocks.BEDROCK, "the bedrock stayed");
        world.setBlockToAir(from.add(4, 0, 1));
        // From here on in the ship's own blocks
        block = new BlockPos(ShipApi.toShip(ship, new Vec3d(from).add(0.5, 0.5, 0.5)));
        say(world.getBlockState(block).getBlock() == Blocks.PLANKS, "the corner is where it was");

        world.setBlockState(block.add(4, 0, 1), Blocks.WATER.getDefaultState(), 2);
        String dry = answer("vs dry " + ship.getSlug());
        say(world.isAirBlock(block.add(4, 0, 1)) && dry.contains("1"), "dry: " + dry);

        BlockPos ground = AT.add(0, 0, 30);
        world.setBlockState(ground, Blocks.PLANKS.getDefaultState());
        long count = shipCount();
        ItemStack mixed = new ItemStack(ShipItems.AREA_ASSEMBLER);
        use(mixed, ground);
        use(mixed, block);
        say(shipCount() == count, "nothing between the world and a ship");
        world.setBlockToAir(ground);
    }

    /** Cuts the board in two parts of 3 and 5 rows. */
    private void splittingStart() {
        before = shipCount();
        Vec3d was = ShipApi.toWorld(world, new Vec3d(block).add(0.5, 0.5, 0.5));
        for (int z = 0; z < 3; z++) world.setBlockToAir(block.add(3, 0, z));
        VS2Port.LOGGER.info("[tools test] cut at {}, splitting is {}", was, splittingOn() ? "on" : "off");
    }

    private void splittingEnd() {
        if (!splittingOn()) {
            say(shipCount() == before, "ships stay whole when splitting is off, like in VS2");
            return;
        }
        say(shipCount() == before + 1, "one more ship after the cut: " + (shipCount() - before));
        part = newest();
        near(mass(part), 9 * 500, "the weight of the part that broke off");
        near(mass(ship), 14 * 500, "the weight of the rest");
        near(part.getTransform().getPositionInWorld().y(), ship.getTransform().getPositionInWorld().y(), "its height");
        near(part.getTransform().getPositionInWorld().x(), AT.getX() + 1.5, "its place");
    }

    private void apiStart() {
        BlockPos from = AT.add(30, 0, 0);
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(from, from.add(4, 0, 4))) all.add(pos.toImmutable());
        for (BlockPos pos : BlockPos.getAllInBox(from.add(0, 1, 0), from.add(4, 1, 4))) all.add(pos.toImmutable());
        for (BlockPos pos : all) world.setBlockState(pos, pos.getY() == from.getY() ? Blocks.PLANKS.getDefaultState() : BalloonBlock.ALL.get(0).getDefaultState());
        world.setBlockState(from.add(2, 1, 2), HelmBlock.OAK.getDefaultState());
        world.setBlockState(from.add(0, 0, 0), FloaterBlock.INSTANCE.getDefaultState());
        ship = (ServerShip) ShipApi.makeShip(world, all);
        block = new BlockPos(ShipApi.toShip(ship, new Vec3d(from).add(0.5, 0.5, 0.5)));
        say(EurekaApi.isEurekaShip(world, block), "Eureka knows the ship");
        EurekaApi.SignalOverride signal = (where, pos) -> pos.equals(block) ? 7 : null;
        EurekaApi.registerSignalOverride(signal);
        EurekaApi.refreshSignal(world, block);
        say(FloaterBlock.strength(world.getBlockState(block)) == 8, "a mod's signal reached the floater: " + FloaterBlock.strength(world.getBlockState(block)));
        EurekaApi.unregisterSignalOverride(signal);
        EurekaApi.refreshSignal(world, block);
        say(FloaterBlock.strength(world.getBlockState(block)) == 15, "and is gone again");
    }

    /** A controller that faces south, and two that ask for a height. */
    private boolean apiSteer() {
        EurekaApi.addEnginePower(world, block, 1, 1);
        EurekaApi.submitControl(world, block, EnumFacing.SOUTH, 1, 0, 0);
        EurekaApi.submitVerticalVelocity(world, block, 1.5);
        EurekaApi.submitVerticalVelocity(world, block, 0.5);
        Vector3dc speed = ship.getVelocity();
        // Eureka's own drag takes part of it: snappiness * (wanted - speed) = speed. With the sum, the first or the last request
        // instead of their average, it would be off by at least a quarter
        double wanted = EurekaConfig.elevationSnappiness / (EurekaConfig.elevationSnappiness + 1.0);
        if (waited < 100 || (Math.abs(speed.y() - wanted) >= 0.1 || speed.z() <= 1) && waited < 400) return false;
        say(speed.z() > 1, "steered by blocks: " + speed + " after " + waited + " ticks");
        say(Math.abs(speed.y() - wanted) < 0.1, "rises with the average of both requests: " + speed.y() + ", expected " + wanted);
        command("vs delete @v[id=" + ship.getId() + "] true");
        return true;
    }
}
