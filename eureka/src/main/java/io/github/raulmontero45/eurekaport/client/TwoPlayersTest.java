package io.github.raulmontero45.eurekaport.client;

import io.github.raulmontero45.vs2port.AutoTest;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.ship.ShipSeat;
import java.io.IOException;
import java.net.InetAddress;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.valkyrienskies.core.api.ships.Ship;

/**
 * Two games, one ship. One game opens its world for others with -Dvs2port.autotest.host=PORT, the other joins it with
 * -Dvs2port.autotest.join=PORT. On a dedicated server both join, and one leads with -Dvs2port.autotest.lead=true. The host
 * or leader tells the guest over chat what to do, and both watch where they see each other.
 */
public final class TwoPlayersTest implements AutoTest.Step {

    private static final int MAX_TICKS = 300;
    private static final boolean GUEST = AutoTest.JOIN > 0 && !Boolean.getBoolean("vs2port.autotest.lead");

    private final Minecraft mc = Minecraft.getMinecraft();
    private final Queue<String> heard = new ConcurrentLinkedQueue<>();
    private volatile BlockPos helm;
    private int step;
    private int ticks;
    private boolean watching;
    private Vec3d ownPlace;
    private Vec3d otherPlace;
    private double ownDrift;
    private long lastWatch;
    private int watched;
    private boolean steered;
    private double otherDrift;
    private int steering;
    private Vec3d from;
    private String failures = "";

    public TwoPlayersTest() { MinecraftForge.EVENT_BUS.register(this); }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        String text = event.getMessage().getUnformattedText();
        if (!GUEST && text.startsWith("!returned ")) returned = Double.parseDouble(text.substring(10));
        else if (GUEST ? text.startsWith("!") : text.startsWith("!made")) heard.add(text);
        else if (!GUEST && text.startsWith("<Guest> ?")) heard.add(text.substring(8));
    }

    /** How far from its place the guest came back, as the server saw it. */
    private Double returned;

    @Override
    public Boolean tick() {
        ticks++;
        if (LAG > 0 && watching) stutter();
        watch();
        return GUEST ? guest() : host();
    }

    /** With -Dvs2port.autotest.lag=150, this game is that many milliseconds slower in each tick in which it watches. */
    private static final int LAG = Integer.getInteger("vs2port.autotest.lag", 0);

    private static void stutter() {
        try {
            Thread.sleep(LAG);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // Both

    private EntityPlayer other() {
        for (EntityPlayer player : mc.world.playerEntities) if (player != mc.player) return player;
        return null;
    }

    private Ship ship() { return helm == null ? null : ShipApi.shipAt(mc.world, helm); }

    private Vec3d onShip(EntityPlayer player) { return ShipApi.toShip(ship(), player.getPositionVector()).subtract(new Vec3d(helm)); }

    private void startWatching() {
        ownPlace = onShip(mc.player);
        otherPlace = onShip(other());
        ownDrift = otherDrift = 0;
        watched = 0;
        watching = true;
    }

    private void watch() {
        if (!watching || ship() == null || other() == null) return;
        // On a slow computer the guest can be done first, and then gets up and pushes the host away
        if (!GUEST && step == 9 && ticks > 30 && !other().isRiding()) {
            watching = false;
            return;
        }
        watched++;
        double drift = onShip(mc.player).distanceTo(ownPlace);
        long now = System.currentTimeMillis();
        if (drift > ownDrift + 0.03) VS2Port.LOGGER.info("[two players test] slipped to {} in tick {}, {} ms after the last: at {} on the ship, speed {} {} {}, on ground {}, other at {}, ship at {}, in the world at {}, near {}", drift, watched, now - lastWatch,
            onShip(mc.player), mc.player.motionX, mc.player.motionY, mc.player.motionZ, mc.player.onGround, onShip(other()), ship().getTransform().getPositionInWorld(), mc.player.getPositionVector(), mc.world.getEntitiesWithinAABBExcludingEntity(mc.player, mc.player.getEntityBoundingBox().grow(1)));
        lastWatch = now;
        ownDrift = Math.max(ownDrift, drift);
        otherDrift = Math.max(otherDrift, onShip(other()).distanceTo(otherPlace));
    }

    private String seen(String who) {
        watching = false;
        String result = String.format("%s moved %.2f on the ship in %d ticks, saw the other move %.2f, own place %.1f %.1f %.1f, other's %.1f %.1f %.1f", who, ownDrift, watched, otherDrift,
            ownPlace.x, ownPlace.y, ownPlace.z, otherPlace.x, otherPlace.y, otherPlace.z);
        if (watched < 5 || ownDrift > 0.15 || otherDrift > 0.6 || Math.abs(ownPlace.y) > 0.2 || Math.abs(otherPlace.y) > 0.3) result = "WRONG " + result;
        return result;
    }

    private void takeHelm() {
        mc.playerController.processRightClickBlock(mc.player, mc.world, helm, EnumFacing.SOUTH, new Vec3d(helm).add(0.5, 0.5, 0.8), EnumHand.MAIN_HAND);
    }

    private static void hold(KeyBinding key, boolean down) { KeyBinding.setKeyBindState(key.getKeyCode(), down); }

    // The guest

    private Boolean guest() {
        if (steering > 0) steer();
        String order = heard.poll();
        if (order == null) return ticks > 6000 ? Boolean.FALSE : null;
        // Only counts the time without orders, because the other game may start much later
        ticks = 0;
        String[] words = order.split(" ");
        switch (words[0]) {
            case "!helm":
                helm = new BlockPos(Integer.parseInt(words[1]), Integer.parseInt(words[2]), Integer.parseInt(words[3]));
                if (ship() == null || other() == null) say("?no ship " + (ship() == null) + " other " + other());
                else say("?ready");
                return null;
            case "!watch":
                startWatching();
                return null;
            case "!report":
                say("?" + seen("the guest"));
                return null;
            case "!steer":
                steering = 1;
                return null;
            case "!build":
                // Away from where the host can stand, or there is no room for the block
                mc.playerController.clickBlock(helm.add(2, -1, 2), EnumFacing.UP);
                mc.playerController.processRightClickBlock(mc.player, mc.world, helm.add(2, -1, 1), EnumFacing.UP, new Vec3d(helm).add(2.5, 0, 1.5), EnumHand.MAIN_HAND);
                say("?built");
                return null;
            case "!leave":
                AutoTest.leaveAndReturn(mc);
                return null;
            case "!bye":
                return words[1].equals("true");
            default:
                return null;
        }
    }

    private void steer() {
        steering++;
        if (steering == 5) takeHelm();
        if (steering == 30) {
            if (!(mc.player.getRidingEntity() instanceof ShipSeat)) {
                steering = 0;
                say("?WRONG the guest did not get the helm");
                return;
            }
            hold(mc.gameSettings.keyBindForward, true);
        }
        if (steering == 130) {
            hold(mc.gameSettings.keyBindForward, false);
            hold(mc.gameSettings.keyBindSneak, true);
        }
        if (steering == 145) {
            hold(mc.gameSettings.keyBindSneak, false);
            steering = 0;
            say(mc.player.isRiding() ? "?WRONG the guest could not get up" : "?steered");
        }
    }

    private void say(String text) {
        VS2Port.LOGGER.info("[two players test] guest: {}", text);
        mc.player.sendChatMessage(text);
    }

    // The host

    private Boolean host() {
        int players = mc.getConnection().getPlayerInfoMap().size();
        String answer = heard.poll();
        if (answer != null) VS2Port.LOGGER.info("[two players test] {}", answer);
        if (answer != null && answer.contains("WRONG")) failures += "\n" + answer;
        Ship ship = ship();
        Vec3d at = ship == null ? null : new Vec3d(ship.getTransform().getPositionInWorld().x(), ship.getTransform().getPositionInWorld().y(), ship.getTransform().getPositionInWorld().z());
        switch (step) {
            case 0:
                if (AutoTest.HOST > 0) mc.getIntegratedServer().addScheduledTask(this::open);
                return next();
            case 1:
                // The other game may still be starting
                if (players < 2) return ticks > 6000 ? end("nobody joined") : null;
                if (ticks % 20 != 0 || other() == null) return null;
                mc.player.sendChatMessage("#build");
                return next();
            case 2:
                if (answer != null && answer.startsWith("!made")) {
                    String[] words = answer.split(" ");
                    helm = new BlockPos(Integer.parseInt(words[1]), Integer.parseInt(words[2]), Integer.parseInt(words[3]));
                }
                if (ticks < 60 || ship == null) return late("the host has no ship");
                order("!helm " + helm.getX() + " " + helm.getY() + " " + helm.getZ());
                return next();
            case 3:
                if (answer == null) return late("the guest said nothing");
                if (!answer.equals("?ready")) {
                    step = 2;
                    ticks = 30;
                    return ++steering > 5 ? end("the guest sees no ship") : null;
                }
                mc.player.sendChatMessage("#place");
                return next();
            case 4:
                if (ticks < 60) return null;
                takeHelm();
                return next();
            case 5:
                if (ticks < 20) return null;
                if (!(mc.player.getRidingEntity() instanceof ShipSeat)) return end("the host did not get the helm");
                startWatching();
                order("!watch");
                from = at;
                hold(mc.gameSettings.keyBindForward, true);
                return next();
            case 6:
                hold(mc.gameSettings.keyBindLeft, ticks > 60 && ticks < 110);
                hold(mc.gameSettings.keyBindJump, ticks > 110 && ticks < 140);
                if (ticks < 160) return null;
                hold(mc.gameSettings.keyBindForward, false);
                note(seen("the host, steering,") + String.format(", the ship went %.1f blocks", at.distanceTo(from)));
                if (at.distanceTo(from) < 5) failures += "\nthe host's ship only went " + at.distanceTo(from);
                order("!report");
                return next();
            case 7:
                if (answer == null) return late("no report");
                hold(mc.gameSettings.keyBindSneak, true);
                return next();
            case 8:
                hold(mc.gameSettings.keyBindSneak, ticks < 15);
                // The guest sits down right here, and players who are in each other push each other away, which would look like a slip
                if (ticks == 40 && !mc.player.isRiding()) {
                    Vec3d aside = ShipApi.toWorld(ship, new Vec3d(helm).add(0.5, 0.01, 2.6));
                    mc.player.setPosition(aside.x, aside.y, aside.z);
                }
                if (ticks < 80) return null;
                if (mc.player.isRiding()) return end("the host could not get up");
                from = at;
                startWatching();
                order("!steer");
                return next();
            case 9:
                // The guest walks to the seat, which is no drift
                if (ticks == 30) startWatching();
                if (ticks == 120) {
                    note(seen("the host, as a passenger,") + String.format(", the ship went %.1f blocks", at.distanceTo(from)));
                    if (at.distanceTo(from) < 5) failures += "\nthe guest's ship only went " + at.distanceTo(from);
                }
                // Can come before this slower game is at tick 120
                steered |= answer != null;
                if (ticks < 120 || !steered) return late("the guest did not steer");
                return next();
            case 10:
                if (ticks < 60) return null;
                order("!build");
                return next();
            case 11:
                if (ticks < 40) return null;
                if (!mc.world.isAirBlock(helm.add(2, -1, 2))) failures += "\nthe host does not see that the guest broke a block";
                if (mc.world.getBlockState(helm.add(2, 0, 1)).getBlock() != Blocks.STONE) failures += "\nthe host does not see the guest's new block";
                note("blocks after the guest's work: " + mc.world.getBlockState(helm.add(2, -1, 2)) + ", " + mc.world.getBlockState(helm.add(2, 0, 1)));
                ownPlace = onShip(other());
                from = at;
                order("!leave");
                return next();
            case 12:
                if (players > 1) return late("the guest did not leave");
                if (ticks < 20) return null;
                takeHelm();
                return next();
            case 13:
                if (ticks == 20) hold(mc.gameSettings.keyBindForward, true);
                if (ticks < 120) return null;
                hold(mc.gameSettings.keyBindForward, false);
                note(String.format("the ship went %.1f blocks without the guest", at.distanceTo(from)));
                return next();
            case 14:
                if (players < 2 || other() == null) return ticks > 1200 ? end("the guest did not come back") : null;
                return next();
            case 15: {
                // The host may sit where the guest was, and players push each other away, so what the host sees may differ
                if (ticks == 1) note(String.format("the host first sees the guest %.2f blocks from its place", onShip(other()).distanceTo(ownPlace)));
                if (ticks < 60) return null;
                note(returned == null ? "WRONG the server did not say where the guest came back"
                    : String.format("%sthe guest came back %.2f blocks from its place on the ship", returned > 0.3 ? "WRONG " : "", returned));
                if (Math.abs(onShip(other()).y) > 0.2) failures += "\nafter coming back, the guest is not on deck but at " + onShip(other());
                order("!helm " + helm.getX() + " " + helm.getY() + " " + helm.getZ());
                return next();
            }
            case 16:
                if (answer == null) return late("the guest said nothing after coming back");
                return end(answer.equals("?ready") ? "" : answer);
            default:
                // Let the guest leave first
                return ticks < 60 ? null : failures.isEmpty();
        }
    }

    private void open() {
        IntegratedServer server = mc.getIntegratedServer();
        // Only for this computer, and without asking Mojang who joins
        server.setOnlineMode(false);
        try {
            server.getNetworkSystem().addEndpoint(InetAddress.getLoopbackAddress(), AutoTest.HOST);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        VS2Port.LOGGER.info("[two players test] waiting for the guest");
    }

    private void order(String text) { mc.player.sendChatMessage("#say " + text); }

    private void note(String text) {
        VS2Port.LOGGER.info("[two players test] {}", text);
        if (text.contains("WRONG")) failures += "\n" + text;
    }

    private Boolean late(String why) { return ticks > MAX_TICKS ? end(why) : null; }

    private Boolean next() {
        step++;
        ticks = 0;
        return null;
    }

    private Boolean end(String why) {
        if (!why.isEmpty()) failures += "\n" + why + " in step " + step;
        for (KeyBinding key : new KeyBinding[] {mc.gameSettings.keyBindForward, mc.gameSettings.keyBindLeft, mc.gameSettings.keyBindJump, mc.gameSettings.keyBindSneak}) hold(key, false);
        VS2Port.LOGGER.info("[two players test] {}{}", failures.isEmpty() ? "PASSED" : "FAILED", failures);
        order("!bye " + failures.isEmpty());
        step = 99;
        ticks = 0;
        return null;
    }
}
