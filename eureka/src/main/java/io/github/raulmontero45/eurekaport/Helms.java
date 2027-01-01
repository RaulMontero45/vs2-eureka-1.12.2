package io.github.raulmontero45.eurekaport;

import java.util.HashSet;
import java.util.Set;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.api.ShipDriver;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;
import org.joml.Vector3dc;
import org.joml.primitives.AABBdc;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.world.PhysLevel;

/** Knows which ships have helms, balloons and floaters, who steers them, and saves that with the world. */
public final class Helms extends WorldSavedData {

    private static final String NAME = "eurekaport_helms";

    /** Those of the open world. Also read by the physics thread. */
    private static volatile Helms current;

    /** By ship. Also read by the physics thread. */
    private final Map<Long, EurekaControl> controls = new ConcurrentHashMap<>();

    /** For the game, which creates it like this when loading. */
    public Helms(String name) { super(name); }

    static void register() {
        ShipApi.onBlockChange((world, ship, pos, before, after) -> {
            if (current != null) current.blockChanged(ship, before, after);
        });
        ShipApi.onShipLoaded((world, ship, blocks) -> {
            if (current != null) current.countAgain(ship, blocks);
        });
        ShipApi.onPhysicsTick(level -> {
            Helms helms = current;
            if (helms != null) helms.physicsStep(level);
        });
        MinecraftForge.EVENT_BUS.register(Helms.class);
    }

    @SubscribeEvent
    public static void onWorldLoad(WorldEvent.Load event) {
        World world = event.getWorld();
        if (!(world instanceof WorldServer) || world.provider.getDimension() != 0) return;
        Helms helms = (Helms) world.getMapStorage().getOrLoadData(Helms.class, NAME);
        if (helms == null) {
            helms = new Helms(NAME);
            world.getMapStorage().setData(NAME, helms);
        }
        current = helms;
    }

    /** Hears about every block that changes on a ship, also while the ship is being made. */
    private void blockChanged(Ship ship, IBlockState before, IBlockState after) {
        int helms = helms(after) - helms(before);
        int balloons = balloons(after) - balloons(before);
        int floaters = FloaterBlock.strength(after) - FloaterBlock.strength(before);
        int anchors = AnchorBlock.count(after) - AnchorBlock.count(before);
        int anchorsActive = AnchorBlock.countActive(after) - AnchorBlock.countActive(before);
        if (helms == 0 && balloons == 0 && floaters == 0 && anchors == 0 && anchorsActive == 0) return;
        EurekaControl control = controls.computeIfAbsent(ship.getId(), id -> new EurekaControl());
        control.helms += helms;
        control.balloons += balloons;
        control.floaters += floaters;
        control.anchors += anchors;
        control.anchorsActive += anchorsActive;
        markDirty();
    }

    /** In case this file and the chunks don't belong together, after a crash or when one of them was replaced. */
    private void countAgain(Ship ship, Map<IBlockState, Integer> blocks) {
        EurekaControl counted = new EurekaControl();
        blocks.forEach((state, count) -> {
            counted.helms += helms(state) * count;
            counted.balloons += balloons(state) * count;
            counted.floaters += FloaterBlock.strength(state) * count;
            counted.anchors += AnchorBlock.count(state) * count;
            counted.anchorsActive += AnchorBlock.countActive(state) * count;
        });
        EurekaControl known = controls.get(ship.getId());
        if (known == null && counted.isEmpty()) return;
        if (known == null) controls.put(ship.getId(), known = new EurekaControl());
        if (known.helms == counted.helms && known.balloons == counted.balloons && known.floaters == counted.floaters && known.anchors == counted.anchors
            && known.anchorsActive == counted.anchorsActive) return;
        VS2Port.LOGGER.warn("Ship {} was saved with other blocks than it has, so its helms, balloons, floaters and anchors were counted again", ship.getId());
        known.helms = counted.helms;
        known.balloons = counted.balloons;
        known.floaters = counted.floaters;
        known.anchors = counted.anchors;
        known.anchorsActive = counted.anchorsActive;
        markDirty();
    }

    private static int helms(IBlockState state) { return state.getBlock() instanceof HelmBlock ? 1 : 0; }
    private static int balloons(IBlockState state) { return state.getBlock() instanceof BalloonBlock ? 1 : 0; }

    /** Of the ship whose blocks are kept at this place. Null if it has nothing from this mod, or there is no ship. */
    static EurekaControl controlAt(World world, BlockPos pos) {
        Ship ship = ShipApi.shipAt(world, pos);
        return ship == null || current == null ? null : current.controls.get(ship.getId());
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        Helms helms = current;
        if (helms == null || event.phase != TickEvent.Phase.END) return;
        Set<Long> there = new HashSet<>();
        for (Ship ship : ShipApi.allShips()) {
            there.add(ship.getId());
            EurekaControl control = helms.controls.get(ship.getId());
            if (control != null) helms.update(ship, control);
        }
        if (helms.controls.keySet().retainAll(there)) helms.markDirty();
    }

    private void update(Ship ship, EurekaControl control) {
        control.collectPower();
        ShipDriver driver = ShipApi.driverOf(ship);
        boolean cruising = control.cruising;
        if (cruising != control.toldCruising) {
            control.toldCruising = cruising;
            VS2Port.LOGGER.debug("Ship {} {} cruising, with {}", ship.getId(), cruising ? "starts" : "stops", control.control);
            String text = cruising ? "eurekaport.helm.start_cruising" : "eurekaport.helm.stop_cruising";
            if (driver != null) driver.player().sendStatusMessage(new TextComponentTranslation(text), true);
            markDirty();
        }

        // The turning speed depends on how big the ship is
        AABBdc box = ship.getWorldAABB();
        if (box == null) return;
        Vector3dc center = ship.getTransform().getPositionInWorld();
        double x = Math.max(Math.abs(center.x() - box.minX()), Math.abs(box.maxX() - center.x()));
        double z = Math.max(Math.abs(center.z() - box.minZ()), Math.abs(box.maxZ() - center.z()));
        control.largestDistance = Math.max(0.5, Math.min(EurekaConfig.maxSizeForTurnSpeedPenalty, Math.sqrt(x * x + z * z)));
    }

    /** Physics thread, 60 times a second. */
    private void physicsStep(PhysLevel level) {
        for (Map.Entry<Long, EurekaControl> entry : controls.entrySet()) {
            PhysShip ship = level.getShipById(entry.getKey());
            if (ship == null || ship.getMass() <= 0) continue;
            // Read here and not in the server's tick, so that no short tap on a key gets lost
            ShipDriver driver = ShipApi.driverOf(entry.getKey());
            entry.getValue().player = driver == null ? null
                : new EurekaControl.Input(driver.ahead(), driver.forward(), driver.left(), driver.up(), driver.sprint(), driver.cruise(), driver.cruises());
            entry.getValue().physTick(ship);
        }
    }

    /** For the test: how a ship is saved that cruises with everything on board. */
    static NBTTagCompound cruisingExample() {
        Helms helms = new Helms(NAME);
        EurekaControl control = new EurekaControl();
        control.helms = 1;
        control.balloons = 2;
        control.floaters = 15;
        control.anchors = 1;
        control.control = new EurekaControl.Input(EnumFacing.WEST, 1, -1, 0, false, false, 0);
        control.cruising = true;
        helms.controls.put(5L, control);
        return helms.writeToNBT(new NBTTagCompound());
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        NBTTagList list = tag.getTagList("ships", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound one = list.getCompoundTagAt(i);
            EurekaControl control = new EurekaControl();
            control.helms = one.getInteger("helms");
            control.balloons = one.getInteger("balloons");
            control.floaters = one.getInteger("floaters");
            control.anchors = one.getInteger("anchors");
            control.anchorsActive = one.getInteger("anchorsActive");
            if (one.hasKey("cruise")) {
                int[] cruise = java.util.Arrays.copyOf(one.getIntArray("cruise"), 4);
                control.control = new EurekaControl.Input(EnumFacing.byHorizontalIndex(cruise[0]), cruise[1], cruise[2], cruise[3], false, false, 0);
                control.cruising = true;
                control.toldCruising = true;
            }
            controls.put(one.getLong("ship"), control);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        controls.forEach((ship, control) -> {
            if (control.isEmpty()) return;
            NBTTagCompound one = new NBTTagCompound();
            one.setLong("ship", ship);
            one.setInteger("helms", control.helms);
            one.setInteger("balloons", control.balloons);
            one.setInteger("floaters", control.floaters);
            one.setInteger("anchors", control.anchors);
            one.setInteger("anchorsActive", control.anchorsActive);
            EurekaControl.Input input = control.control;
            if (control.cruising && input != null) {
                one.setIntArray("cruise", new int[] {input.ahead().getHorizontalIndex(), (int) input.forward(), (int) input.left(), (int) input.up()});
            }
            list.appendTag(one);
        });
        tag.setTag("ships", list);
        return tag;
    }
}
