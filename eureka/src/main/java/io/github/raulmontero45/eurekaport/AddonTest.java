package io.github.raulmontero45.eurekaport;

import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.api.AssemblyListener;
import io.github.raulmontero45.vs2port.api.CopyableBlock;
import io.github.raulmontero45.vs2port.api.PhysicsEntity;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.client.ShipOutlines;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.primitives.AABBi;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.world.PhysLevel;

/** What other mods can do: their own engines, and their own shapes in the physics. */
public final class AddonTest extends ServerSteps {

    private static final BlockPos AT = new BlockPos(-900, 180, 300);
    /** For this test, only its upper half is solid in the physics. */
    private static final IBlockState HALF = Blocks.LAPIS_BLOCK.getDefaultState();

    /** Another mod's engine, twice as strong. */
    public static final class StrongEngine extends EngineTile {
        @Override protected EngineStats getStats() { return new EngineStats(2, 1, 1); }
    }

    /** Only burns with water. */
    public static final class SteamEngine extends EngineTile {
        final EngineTank water = new EngineTank(() -> 2000, fluid -> fluid == FluidRegistry.WATER, this::markDirty);
        private final EngineTank empty = new EngineTank(() -> 500, fluid -> false, this::markDirty);
        @Override public List<EngineTank> getTanks() { return List.of(water, empty); }
        @Override protected boolean canBurn() { return !water.isEmpty(); }
        @Override protected void onBurnTick() { water.drain(10, true); }
    }

    /** Notes where it has been, and counts its block entities. */
    public static final class NoteBlock extends Block implements CopyableBlock {
        static final NoteBlock INSTANCE = new NoteBlock();
        static final List<String> HEARD = new ArrayList<>();

        NoteBlock() {
            super(Material.ROCK);
            setRegistryName("eurekaport", "test_note");
        }

        @Override
        public NBTTagCompound onCopy(WorldServer world, BlockPos pos, IBlockState state, TileEntity tile, List<ServerShip> ships, Map<Long, Vector3dc> centers) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setLong("center", new BlockPos(centers.values().iterator().next().x(), centers.values().iterator().next().y(), centers.values().iterator().next().z()).toLong());
            HEARD.add("copy from " + centers.keySet() + " with " + ships.size() + " ship");
            return tag;
        }

        @Override
        public void onPaste(WorldServer world, BlockPos pos, IBlockState state, Map<Long, Long> newShips, Map<Long, Centers> centers, NBTTagCompound tag) {
            Centers one = centers.values().iterator().next();
            Vector3d there = new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).sub(one.after());
            HEARD.add("paste " + newShips + ", " + (there.length() < 0.01 ? "in the middle" : "off " + there) + ", tag " + (tag != null && tag.hasKey("center")));
        }
    }

    /** A chair like those of other mods: an entity on the block, which knows nothing of ships. */
    public static final class TestSeatEntity extends Entity {
        public TestSeatEntity(World world) {
            super(world);
            setSize(0.3F, 0.3F);
            noClip = true;
        }
        @Override public double getMountedYOffset() { return 0; }
        @Override protected void entityInit() { }
        @Override protected void readEntityFromNBT(NBTTagCompound tag) { }
        @Override protected void writeEntityToNBT(NBTTagCompound tag) { }
    }

    private TestSeatEntity seat;

    private Vector3d seatInWorld() { return shown.getShipToWorld().transformPosition(new Vector3d(seat.posX, seat.posY, seat.posZ)); }

    private static double off(Entity entity, Vector3d place) { return place.distance(entity.posX, entity.posY, entity.posZ); }

    private void dry() {
        hover(AT.getX() + 20, AT.getY() + 8, AT.getZ() - 12, 0, 30);
        BlockPos pos = AT.add(22, 8, -10);
        world.setBlockState(pos, EngineBlock.INSTANCE.getDefaultState());
        steam = new SteamEngine();
        world.setTileEntity(pos, steam);
        steam.setInventorySlotContents(0, new ItemStack(Items.COAL, 8));
    }

    private void water() {
        say(steam.getFuelLeft() == 0 && steam.getHeat() == 0, "a steam engine doesn't burn without water");
        IFluidHandler pipe = steam.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, EnumFacing.UP);
        say(pipe.fill(new FluidStack(FluidRegistry.WATER, 3000), true) == 2000, "a pipe fills its tank: " + steam.water.getAmount());
        say(pipe.getTankProperties().length == 3, "pipes see both tanks");
        player.openGui(EurekaPort.instance, EurekaGui.ENGINE, world, steam.getPos().getX(), steam.getPos().getY(), steam.getPos().getZ());
    }

    private void gauges() {
        int left = steam.water.getAmount();
        say(steam.getHeat() > 0 && left < 2000 && left > 1000, "then it burns and uses its water, " + left + " left");
        NBTTagCompound saved = new NBTTagCompound();
        steam.water.save(saved, "Water");
        EngineTank loaded = new EngineTank(() -> 2000, fluid -> true, () -> { });
        loaded.load(saved, "Water");
        say(loaded.getFluid() == FluidRegistry.WATER && loaded.getAmount() == left, "a tank is saved: " + loaded.getAmount());
        Minecraft mc = Minecraft.getMinecraft();
        boolean open = mc.player.openContainer instanceof EngineMenu;
        say(open, "its menu is open");
        if (open) {
            EngineMenu menu = (EngineMenu) mc.player.openContainer;
            say(menu.getTankFluid(0) == FluidRegistry.WATER && Math.abs(menu.getTankAmount(0) - left) < 60 && menu.getTankCapacity(0) == 2000, "and shows the water: " + menu.getTankAmount(0));
            say(menu.getTankFluid(1) == null && menu.getTankCapacity(1) == 500, "and the empty tank");
        }
        mc.addScheduledTask(() -> ScreenShotHelper.saveScreenshot(mc.gameDir, "gauge-test.png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer()));
        player.closeScreen();
        world.setBlockToAir(steam.getPos());
    }

    private void sit() {
        BlockPos block = new BlockPos(shown.getTransform().getPositionInShip().x(), shown.getTransform().getPositionInShip().y(), shown.getTransform().getPositionInShip().z());
        seat = new TestSeatEntity(world);
        seat.setPosition(block.getX() + 0.5, block.getY() + 1, block.getZ() + 0.5);
        world.spawnEntity(seat);
        say(seat.getPosition().getX() == block.getX(), "another mod's seat stays on its block");
        player.startRiding(seat, true);
        shown.setStatic(false);
    }

    private void sitting() {
        say(player.getRidingEntity() == seat, "the player still sits on it: " + player.getRidingEntity());
        double off = off(player, seatInWorld());
        say(off < 1, "who sits there is where the ship appears, off by " + off);
        Entity seen = Minecraft.getMinecraft().player;
        // Where that game has the ship by now, because on a busy computer it is behind
        Ship drawn = ShipApi.shipAt(seen.world, seat.getPosition());
        double offThere = drawn == null ? Double.NaN : off(seen, drawn.getShipToWorld().transformPosition(new Vector3d(seat.posX, seat.posY, seat.posZ)));
        say(seen.getRidingEntity() instanceof TestSeatEntity && offThere < 1.5, "and so on the player's screen, off by " + offThere + " on " + seen.getRidingEntity());
        // Falling ever faster, it would be somewhere else by the time the player's game answers
        shown.setStatic(true);
    }

    private void stoodUp() {
        double off = off(player, seatInWorld());
        say(player.getRidingEntity() == null && off < 2, "and gets up there, off by " + off);
        seat.setDead();
    }

    public static final class Counter extends Entity implements PhysicsEntity {
        final AtomicInteger ticks = new AtomicInteger();
        public Counter(World world) { super(world); }
        @Override public void physTick(PhysLevel level) { ticks.incrementAndGet(); }
        @Override protected void entityInit() { }
        @Override protected void readEntityFromNBT(NBTTagCompound tag) { }
        @Override protected void writeEntityToNBT(NBTTagCompound tag) { }
    }

    @SubscribeEvent
    public static void onBlocks(RegistryEvent.Register<Block> event) { event.getRegistry().register(NoteBlock.INSTANCE); }

    private static final class Listener implements AssemblyListener {
        @Override
        public void beforeCopy(WorldServer world, Vector3dc min, Vector3dc max, Vector3dc center, ServerShip from, Set<BlockPos> blocks, Map<String, NBTTagCompound> data) {
            if (blocks.size() != 3) return;
            data.put("addon", new NBTTagCompound());
            NoteBlock.HEARD.add("before copy, from " + (from == null ? "ground" : "ship"));
        }

        @Override
        public void beforePaste(WorldServer world, ServerShip from, ServerShip to, CopyableBlock.Centers centers, Map<String, NBTTagCompound> data) {
            if (data.containsKey("addon")) NoteBlock.HEARD.add("before paste, to " + (to == null ? "ground" : "ship"));
        }

        @Override
        public void afterPaste(WorldServer world, ServerShip from, ServerShip to, CopyableBlock.Centers centers, Map<String, NBTTagCompound> data) {
            if (data.containsKey("addon")) NoteBlock.HEARD.add("after paste, " + world.getBlockState(new BlockPos(centers.after().x(), centers.after().y(), centers.after().z())).getBlock().getRegistryName().getPath());
        }
    }

    private void moves() {
        BlockPos from = AT.add(0, 10, 0);
        List<BlockPos> three = List.of(from, from.east(), from.east(2));
        for (BlockPos pos : three) world.setBlockState(pos, Blocks.STONE.getDefaultState());
        world.setBlockState(from.east(), NoteBlock.INSTANCE.getDefaultState());
        NoteBlock.HEARD.clear();
        ServerShip ship = (ServerShip) ShipApi.makeShip(world, three);
        String wanted = "[before copy, from ground, copy from [-1] with 0 ship, before paste, to ship, paste {-1=" + ship.getId() + "}, in the middle, tag true, after paste, test_note]";
        say(NoteBlock.HEARD.toString().equals(wanted), "what an addon hears of a new ship: " + NoteBlock.HEARD);
        NoteBlock.HEARD.clear();
        ShipApi.unmakeShip(world, ship);
        wanted = "[before copy, from ship, copy from [" + ship.getId() + "] with 1 ship, before paste, to ground, paste {" + ship.getId() + "=-1}, in the middle, tag true, after paste, test_note]";
        say(NoteBlock.HEARD.toString().equals(wanted), "and of one that lands: " + NoteBlock.HEARD);
        for (BlockPos pos : three) world.setBlockToAir(pos);
        // Something to look at: an L of gold and planks, turned a bit
        BlockPos low = AT.add(-20, 0, 0);
        List<BlockPos> shape = List.of(low, low.east(), low.east(2), low.east(3), low.up(), low.up(2));
        for (BlockPos pos : shape) world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
        world.setBlockState(low, Blocks.GOLD_BLOCK.getDefaultState());
        shown = (ServerShip) ShipApi.makeShip(world, shape);
        shown.setStatic(true);
        CoreManager.ships().getShips().teleportShip(shown, CoreManager.core().newShipTeleportData(shown.getTransform().getPositionInWorld(),
            new Quaterniond().rotateY(0.5).rotateZ(0.3), new Vector3d(), new Vector3d(), null, null, null));
        ships.put("shown", shown);
        hover(low.getX() + 1.5, low.getY(), low.getZ() - 6, 0, 5);
        counter = new Counter(world);
        counter.setPosition(AT.getX() + 0.5, AT.getY() + 12, AT.getZ() + 0.5);
        world.spawnEntity(counter);
        Minecraft.getMinecraft().addScheduledTask(() -> Minecraft.getMinecraft().getRenderManager().setDebugBoundingBox(true));
    }

    private ServerShip shown;
    private ServerShip hung;
    private Counter counter;
    private int counted;

    private void picture() {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            ScreenShotHelper.saveScreenshot(mc.gameDir, "outlines-test.png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            mc.getRenderManager().setDebugBoundingBox(false);
        });
        say(ShipOutlines.drawn >= 6, "F3+B outlines ships: " + ShipOutlines.drawn);
        counted = counter.ticks.get();
        say(counted > 30, "an entity gets physics ticks: " + counted);
        counter.setDead();
    }

    private static final BlockPos FAR = AT.add(400, 0, 0);

    private record Source(float heat, double multiplier) { }

    private final Map<String, ServerShip> ships = new HashMap<>();
    private final Map<ServerShip, Source> sources = new HashMap<>();
    private final Map<ServerShip, BlockPos> decks = new HashMap<>();
    private ServerShip half;
    private ServerShip full;

    /** Before a world opens. */
    public static void register() {
        TileEntity.register("eurekaport:test_engine", StrongEngine.class);
        TileEntity.register("eurekaport:test_steam", SteamEngine.class);
        MinecraftForge.EVENT_BUS.register(AddonTest.class);
        EntityRegistry.registerModEntity(new ResourceLocation("eurekaport", "test_seat"), TestSeatEntity.class, "test_seat", 99, "eurekaport", 80, 3, false);
        ShipApi.onAssembly(new Listener());
        ShipApi.onRegisterBlockStates(blocks -> blocks.register(HALF, blocks.buildSolidState(solid ->
            solid.friction(0.5).elasticity(0.3).hardness(1).shape(blocks.shapeOf(List.of(new AABBi(0, 8, 0, 15, 15, 15)))))));
    }

    public AddonTest() {
        super("addon test");
        steps.add(() -> {
            hover(AT.getX() + 20, AT.getY() + 8, AT.getZ() - 12, 0, 30);
            return true;
        });
        steps.add(() -> waited > 40);
        steps.add(() -> { build(); return true; });
        steps.add(() -> waited > 30);
        steps.add(() -> { start(); return true; });
        steps.add(() -> waited > 60);
        steps.add(() -> { moves(); return true; });
        steps.add(() -> waited > 40);
        steps.add(() -> { picture(); return true; });
        steps.add(() -> waited > 5);
        steps.add(() -> { dry(); return true; });
        steps.add(() -> waited > 10);
        steps.add(() -> { water(); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { gauges(); return true; });
        steps.add(() -> waited > 5);
        steps.add(() -> { stopHovering(); sit(); return true; });
        steps.add(() -> waited > 25);
        steps.add(() -> { sitting(); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { player.dismountRidingEntity(); return true; });
        steps.add(() -> waited > 5);
        steps.add(() -> { stoodUp(); return true; });
        // Far from everyone, vs-core doesn't ask for the ship's chunks
        steps.add(() -> {
            world.setBlockState(FAR, Blocks.STONE.getDefaultState());
            shown = (ServerShip) ShipApi.makeShip(world, List.of(FAR));
            // Like around every hinge that someone places. The core holds ships still while the ground around them is unknown
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) world.getChunk((FAR.getX() + 5 >> 4) + x, (FAR.getZ() >> 4) + z);
            alone = at(world, ShipBuilder.buildAt(CoreManager.ships().getShips(), world, Blocks.IRON_BLOCK.getDefaultState(), new Vector3d(FAR.getX() + 200.5, FAR.getY() + 0.5, FAR.getZ() + 0.5), null));
            hung = at(world, ShipBuilder.buildAt(CoreManager.ships().getShips(), world, Blocks.IRON_BLOCK.getDefaultState(), new Vector3d(FAR.getX() + 5.5, FAR.getY() + 0.5, FAR.getZ() + 0.5), null));
            return true;
        });
        steps.add(() -> waited > 40);
        steps.add(() -> {
            say(shown.getVelocity().y() < -1, "a ship far from everyone falls: " + shown.getVelocity().y());
            say(hung.getVelocity().y() < -1, "and so does what a hinge makes there: " + hung.getVelocity().y());
            say(alone.getVelocity().y() == 0, "but not over ground that is not loaded: " + alone.getVelocity().y());
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> waited > 20);
        steps.add(() -> { int now = counter.ticks.get(); say(now - counted < 15, "and none once it is gone: " + (now - counted)); return true; });
        steps.add(() -> flying > 500);
        steps.add(() -> {
            say(groundLoaded == 0, "ships that fly away alone don't load the ground there: " + groundLoaded);
            return true;
        });
        steps.add(() -> {
            Vector3dc at = ships.get("api x2").getTransform().getPositionInWorld();
            double distance = Math.sqrt(player.getDistanceSq(at.x(), at.y(), at.z()));
            say(held.contains("api x2"), "the fastest ship has stopped, " + distance + " blocks from the player. Its speed is given as " + ships.get("api x2").getVelocity().z());
            returned = at.z();
            returnedAt = flying;
            hover(at.x(), at.y() + 8, at.z() - 12, 0, 30);
            return true;
        });
        steps.add(() -> waited > 100);
        steps.add(() -> {
            double now = Math.abs(ships.get("api x2").getTransform().getPositionInWorld().z() - returned) * 20 / (flying - returnedAt);
            say(now > speed("api x2") / 2, "it flies on when the player comes back to it, at " + now + " instead of " + speed("api x2"));
            return true;
        });
        steps.add(() -> { end(); return true; });
    }

    private SteamEngine steam;
    private ServerShip alone;

    private void build() {
        String[] names = {"no engine", "own engine", "api", "api cold", "api x2", "strong engine"};
        for (int i = 0; i < names.length; i++) {
            BlockPos at = AT.add(i * 9, 0, 0);
            List<BlockPos> all = new ArrayList<>();
            for (BlockPos pos : BlockPos.getAllInBox(at, at.add(4, 0, 4))) all.add(pos.toImmutable());
            for (BlockPos pos : all) world.setBlockState(pos, BalloonBlock.PLAIN.getDefaultState());
            world.setBlockState(at.add(2, 1, 2), HelmBlock.ALL.get(1).getDefaultState().withProperty(HelmBlock.FACING, EnumFacing.SOUTH));
            world.setBlockState(at.add(2, 1, 1), EngineBlock.INSTANCE.getDefaultState());
            all.add(at.add(2, 1, 2));
            all.add(at.add(2, 1, 1));
            ServerShip ship = (ServerShip) ShipApi.makeShip(world, all);
            ships.put(names[i], ship);
            decks.put(ship, new BlockPos(ShipApi.toShip(ship, new Vec3d(at).add(0.5, 0.5, 0.5))));
        }
        BlockPos floor = AT.add(0, -20, -10);
        for (BlockPos pos : BlockPos.getAllInBox(floor, floor.add(8, 0, 4))) world.setBlockState(pos, Blocks.STONE.getDefaultState());
        world.setBlockState(floor.add(2, 2, 2), HALF);
        world.setBlockState(floor.add(6, 2, 2), Blocks.IRON_BLOCK.getDefaultState());
        half = (ServerShip) ShipApi.makeShip(world, List.of(floor.add(2, 2, 2)));
        full = (ServerShip) ShipApi.makeShip(world, List.of(floor.add(6, 2, 2)));
    }

    private void start() {
        heat(decks.get(ships.get("own engine")).add(2, 1, 1));
        BlockPos strong = decks.get(ships.get("strong engine")).add(2, 1, 1);
        world.setTileEntity(strong, new StrongEngine());
        heat(strong);
        sources.put(ships.get("api"), new Source(1, 1));
        sources.put(ships.get("api cold"), new Source(0, 1));
        sources.put(ships.get("api x2"), new Source(1, 2));
        MinecraftForge.EVENT_BUS.register(this);
    }

    /** As hot as it gets, with fuel for the whole test. */
    private void heat(BlockPos pos) {
        EngineTile tile = (EngineTile) world.getTileEntity(pos);
        NBTTagCompound tag = tile.writeToNBT(new NBTTagCompound());
        tag.setFloat("Heat", 100);
        tag.setInteger("FuelLeft", 10000);
        tile.readFromNBT(tag);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        for (ServerShip ship : decks.keySet()) EurekaApi.submitControl(world, decks.get(ship).add(2, 1, 2), EnumFacing.SOUTH, 1, 0, 0);
        sources.forEach((ship, source) -> EurekaApi.addEnginePower(world, decks.get(ship), source.heat, source.multiplier));
        flying++;
        for (String name : ships.keySet()) {
            ServerShip ship = ships.get(name);
            if (!decks.containsKey(ship)) continue;
            double speed = Math.abs(ship.getVelocity().z());
            // Later the fast ones get farther from the player than shipUnloadDistance, and then the core stops them
            if (flying == 200) speeds.put(name, speed);
            Vector3dc at = ship.getTransform().getPositionInWorld();
            // Not by its speed, because the default engine keeps that while the ship is unloaded
            Double before = places.put(name, at.z());
            if (flying <= 200 || before == null || Math.abs(at.z() - before) > 0.001) {
                still.remove(name);
                continue;
            }
            if (still.merge(name, 1, Integer::sum) < 20 || !held.add(name)) continue;
            double distance = Math.sqrt(player.getDistanceSq(at.x(), at.y(), at.z()));
            int[] missing = new int[1];
            ship.getActiveChunksSet().forEach((x, z) -> { if (!world.getChunkProvider().chunkExists(x, z)) missing[0]++; });
            // The ship's own chunks go one by one, those in front up to a chunk before its middle is that far
            say(distance > VS2Config.shipUnloadDistance - 24, name + " stops " + distance + " blocks from the player after " + flying + " ticks, with " + missing[0] + " of its chunks unloaded");
        }
    }

    /** Far ahead of the player, where only the ships get. */
    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load event) {
        int x = event.getChunk().x - (AT.getX() >> 4);
        int z = event.getChunk().z - (AT.getZ() >> 4);
        if (flying > 200 && event.getWorld() == world && x > -5 && x < 10 && z > 11 && z < 25) groundLoaded++;
    }

    private final Map<String, Double> places = new HashMap<>();
    /** For how many ticks each ship has not moved. */
    private final Map<String, Integer> still = new HashMap<>();
    /** Where the fastest ship was when the player came back. */
    private double returned;
    private int returnedAt;
    private int groundLoaded;
    private int flying;
    private final Map<String, Double> speeds = new HashMap<>();
    private final java.util.Set<String> held = new java.util.HashSet<>();

    private double power(String name) { return Helms.controlAt(world, decks.get(ships.get(name))).enginePower(); }
    /** What Eureka's engine gives at its heat, which settles at 80 of 100. */
    private double hot(String name) {
        float heat = ((EngineTile) world.getTileEntity(decks.get(ships.get(name)).add(2, 1, 1))).getHeat();
        return EurekaConfig.enginePowerLinearMin + (EurekaConfig.enginePowerLinear - EurekaConfig.enginePowerLinearMin) * heat / 100;
    }

    private double speed(String name) { return speeds.get(name); }

    private void end() {
        MinecraftForge.EVENT_BUS.unregister(this);
        double all = EurekaConfig.enginePowerLinear;
        near(power("no engine"), 0, "the power without an engine");
        near(power("own engine"), hot("own engine"), "the power of Eureka's hot engine");
        near(power("api"), all, "the power another mod adds with full heat");
        near(power("api cold"), EurekaConfig.enginePowerLinearMin, "the power without heat");
        near(power("api x2"), 2 * all, "the power of twice an engine");
        near(power("strong engine"), 2 * hot("strong engine"), "the power of another mod's engine that is twice as strong");
        for (String name : ships.keySet()) if (decks.containsKey(ships.get(name))) io.github.raulmontero45.vs2port.VS2Port.LOGGER.info("[addon test] {} flies at {}", name, speed(name));
        say(speed("no engine") > 1 && speed("own engine") > speed("no engine") + 1, "an engine makes the ship faster");
        say(Math.abs(speed("api") - speed("own engine")) < 0.1 * speed("own engine"), "another mod's power makes it as fast as Eureka's engine");
        say(speed("api x2") > speed("api") && Math.abs(speed("api x2") - speed("strong engine")) < 0.05 * speed("api x2"), "twice the power makes it faster still, both ways");

        double top = AT.getY() - 19;
        double solid = full.getTransform().getPositionInWorld().y() - top;
        double halfway = half.getTransform().getPositionInWorld().y() - top;
        say(Math.abs(solid - 0.5) < 0.1, "a normal block rests on the floor, its middle " + solid + " above it");
        say(Math.abs(halfway) < 0.1, "a block that is only solid in its upper half sinks in by half, its middle " + halfway + " above the floor");
        ships.put("half", half);
        ships.put("full", full);
        for (ServerShip ship : ships.values()) ShipBuilder.delete(CoreManager.ships(), world, ship, true, false);
    }
}
