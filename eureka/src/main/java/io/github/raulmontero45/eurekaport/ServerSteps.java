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

/** A test in steps that run in the server, one per tick; a step that returns false runs again. */
abstract class ServerSteps implements AutoTest.Step {

    private final String name;
    private final Minecraft mc = Minecraft.getMinecraft();
    final List<BooleanSupplier> steps = new ArrayList<>();
    final List<String> heard = new ArrayList<>();
    private volatile Boolean result;
    private volatile boolean busy;
    private boolean good = true;
    int step;
    int waited;
    WorldServer world;
    EntityPlayerMP player;
    private double[] place;

    ServerSteps(String name) { this.name = name; }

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
                stayUp();
                if (steps.get(step).getAsBoolean()) {
                    step++;
                    waited = 0;
                }
                if (step == steps.size()) finish();
            } catch (Exception e) {
                VS2Port.LOGGER.error("[{}] FAILED in step {}", name, step, e);
                result = false;
            } finally {
                busy = false;
            }
        });
        return null;
    }

    /**
     * Puts the player there, flying. On a slow computer, the player's own game may still stand on the ground at that moment, and
     * then it turns flying off again. Ships far above the player don't move, because vs-core only loads those near one.
     */
    void hover(double x, double y, double z, float yaw, float pitch) {
        place = new double[] {x, y, z, yaw, pitch};
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.connection.setPlayerLocation(x, y, z, yaw, pitch);
    }

    void stopHovering() { place = null; }

    private void stayUp() {
        if (place == null || player.capabilities.isFlying || player.isRiding()) return;
        VS2Port.LOGGER.info("[{}] the player fell, so puts them back up", name);
        hover(place[0], place[1], place[2], (float) place[3], (float) place[4]);
    }

    private void finish() {
        VS2Port.LOGGER.info("[{}] {}", name, good ? "PASSED" : "FAILED");
        result = good;
    }

    void say(boolean right, String text) {
        good &= right;
        VS2Port.LOGGER.info("[{}] {} {}", name, right ? "right:" : "WRONG:", text);
    }

    void near(double value, double wanted, String what) { say(Math.abs(value - wanted) < 0.01 * Math.max(1, Math.abs(wanted)), what + " is " + value + ", expected " + wanted); }

    static double mass(ServerShip ship) { return ship.getInertiaData().getMass(); }
    static long shipCount() { return CoreManager.ships().getShips().getAllShips().size(); }
    static ServerShip at(World world, BlockPos pos) { return (ServerShip) ShipApi.shipAt(world, pos); }

    void use(Item item, BlockPos pos) { use(new ItemStack(item), pos); }

    void use(ItemStack stack, BlockPos pos) {
        player.setHeldItem(EnumHand.MAIN_HAND, stack);
        stack.getItem().onItemUse(player, world, pos, EnumHand.MAIN_HAND, EnumFacing.UP, 0.5F, 1, 0.5F);
        player.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
    }

    ServerShip newest() {
        ServerShip newest = null;
        for (ServerShip ship : CoreManager.ships().getShips().getAllShips()) if (newest == null || ship.getId() > newest.getId()) newest = ship;
        return newest;
    }

    /** A block of the ship: the one at its middle, for ships of an odd size. */
    static BlockPos blockOf(ServerShip ship) { return new BlockPos(ShipApi.toShip(ship, new Vec3d(ship.getTransform().getPositionInWorld().x(), ship.getTransform().getPositionInWorld().y(), ship.getTransform().getPositionInWorld().z()))); }

    /** Runs it like a player with all rights, and remembers the answer. */
    int command(String text) {
        ICommandSender sender = new ICommandSender() {
            @Override public String getName() { return name; }
            @Override public boolean canUseCommand(int level, String name) { return true; }
            @Override public World getEntityWorld() { return world; }
            @Override public MinecraftServer getServer() { return world.getMinecraftServer(); }
            @Override public BlockPos getPosition() { return player.getPosition(); }
            @Override public Vec3d getPositionVector() { return player.getPositionVector(); }
            @Override public Entity getCommandSenderEntity() { return player; }
            @Override public boolean sendCommandFeedback() { return true; }
            @Override public void setCommandStat(CommandResultStats.Type type, int amount) { }
            @Override public void sendMessage(ITextComponent message) { heard.add(message.getUnformattedText()); }
        };
        return world.getMinecraftServer().getCommandManager().executeCommand(sender, text);
    }

    String answer(String text) {
        command(text);
        return heard.isEmpty() ? "" : heard.get(heard.size() - 1);
    }
}
