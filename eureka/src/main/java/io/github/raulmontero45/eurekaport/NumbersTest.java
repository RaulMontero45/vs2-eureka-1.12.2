package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.api.ShipPhysics;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IWorldEventListener;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderItemInFrameEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.ships.ServerShip;

/** Addons that calculate nonsense, what is drawn far away, and rain on decks. */
public final class NumbersTest extends ServerSteps {

    private static final BlockPos AT = new BlockPos(-1700, 190, 1900);

    public static final class Seen extends TileEntityChest { }

    private static final Set<BlockPos> CHESTS = ConcurrentHashMap.newKeySet();
    private static final Set<BlockPos> FRAMES = ConcurrentHashMap.newKeySet();

    private final List<Double> splashes = new ArrayList<>();
    private final AtomicInteger rainSounds = new AtomicInteger();
    private final Map<String, ServerShip> victims = new LinkedHashMap<>();
    private ServerShip witness;
    private double witnessAt;
    private ServerShip longShip;
    private ServerShip deck;
    private double deckTop;
    private volatile int[] middle;
    private volatile int distanceBefore;

    public NumbersTest() {
        super("numbers test");
        steps.add(() -> { hover(AT.getX() + 8, AT.getY() + 6, AT.getZ() - 14, 0, 20); return true; });
        steps.add(() -> waited > 40);
        steps.add(() -> { client(() -> MinecraftForge.EVENT_BUS.register(this)); return true; });
        for (int round = 0; round < 4; round++) frames(round);
        numbers();
        far();
        rain();
    }

    // Numbers

    private void numbers() {
        Vector3dc nan = new Vector3d(Double.NaN, 0, 0);
        Vector3dc endless = new Vector3d(0, Double.POSITIVE_INFINITY, 0);
        Vector3dc zero = new Vector3d();
        Vector3dc up = new Vector3d(0, 1000, 0);
        Map<String, Consumer<PhysShip>> pushes = new LinkedHashMap<>();
        pushes.put("no number as a force", ship -> ship.applyInvariantForce(nan));
        pushes.put("an endless force", ship -> ship.applyWorldForce(endless, zero));
        pushes.put("no number as a turn", ship -> ship.applyInvariantTorque(nan));
        pushes.put("an endless turn", ship -> ship.applyBodyTorque(endless));
        pushes.put("a push at no place", ship -> ship.applyModelForce(up, nan));
        pushes.put("a push endlessly far away", ship -> ship.applyInvariantForceToPos(up, endless));
        pushes.put("no number with the ship's turn", ship -> ship.applyRotDependentForce(nan));
        pushes.put("no number in the world", ship -> ship.applyWorldForceToBodyPos(nan, zero));
        pushes.put("no number for water", ship -> ship.setBuoyantFactor(Double.NaN));
        pushes.put("a huge force", ship -> ship.applyInvariantForce(new Vector3d(0, 1e300, 0)));
        steps.add(() -> {
            int i = 0;
            for (String what : pushes.keySet()) victims.put(what, raft(AT.add(i++ * 3, 0, 0), Blocks.PLANKS));
            witness = raft(AT.add(-4, 0, 0), Blocks.PLANKS);
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> {
            victims.forEach((what, ship) -> ShipPhysics.of(ship.getChunkClaimDimension()).push(ship.getId(), pushes.get(what)));
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> { witnessAt = y(witness); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> {
            for (Map.Entry<String, ServerShip> one : victims.entrySet()) {
                ServerShip ship = CoreManager.ships().getShips().getAllShips().getById(one.getValue().getId());
                say(ship == null || fine(ship), one.getKey() + " doesn't ruin the ship: " + (ship == null ? "gone" : ship.getTransform().getPositionInWorld() + " moving " + ship.getVelocity() + " turning " + ship.getAngularVelocity()));
            }
            say(Math.abs(y(witness) - witnessAt) > 0.5 && fine(witness), "another ship still falls, " + witnessAt + " to " + y(witness));
            victims.values().forEach(this::delete);
            delete(witness);
            return true;
        });

        for (Block block : TestBlocks.HEAVY) {
            steps.add(() -> { witness = raft(AT, block); return true; });
            steps.add(() -> waited > 30);
            steps.add(() -> {
                say(fine(witness) && y(witness) < AT.getY() - 0.5, block.getRegistryName() + " doesn't ruin the ship, it falls to " + y(witness));
                near(mass(witness), block == TestBlocks.HEAVY.get(4) ? 2800 : 4000, "its weight");
                delete(witness);
                return true;
            });
        }
        steps.add(() -> { witness = raft(AT, Blocks.PLANKS); witnessAt = y(witness); return true; });
        steps.add(() -> waited > 40);
        steps.add(() -> { say(y(witness) < witnessAt - 0.5, "and the physics still runs, " + witnessAt + " to " + y(witness)); delete(witness); return true; });
    }

    private static boolean fine(ServerShip ship) {
        return ship.getTransform().getPositionInWorld().isFinite() && ship.getVelocity().isFinite() && ship.getAngularVelocity().isFinite()
            && Double.isFinite(ship.getTransform().getShipToWorldRotation().lengthSquared());
    }

    // Item frames that are hung up in the very moment a ship is made

    private final List<EntityItemFrame> hung = new ArrayList<>();
    private final List<ServerShip> small = new ArrayList<>();
    private final List<String> lost = java.util.Collections.synchronizedList(new ArrayList<>());

    /** @param round every second one changes how far the player sees at the same time, and the last two hang them up later */
    private void frames(int round) {
        steps.add(() -> {
            hover(AT.getX() + 8, AT.getY() + 6, AT.getZ() - 14, 0, 20);
            if (round % 2 == 1) client(() -> Minecraft.getMinecraft().gameSettings.renderDistanceChunks = 4);
            hung.clear();
            small.clear();
            for (int i = 0; i < 12; i++) {
                ServerShip ship = raft(AT.add(i % 6 * 4, i / 6 * 4, 6), Blocks.PLANKS);
                ship.setStatic(true);
                small.add(ship);
            }
            if (round < 2) small.forEach(this::hang);
            return true;
        });
        steps.add(() -> waited > 40);
        steps.add(() -> { if (round >= 2) small.forEach(this::hang); return true; });
        steps.add(() -> waited > 140);
        steps.add(() -> { client(() -> { FRAMES.clear(); lost.clear(); }); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> {
            List<EntityItemFrame> all = List.copyOf(hung);
            client(() -> {
                World there = Minecraft.getMinecraft().world;
                for (EntityItemFrame frame : all) {
                    if (FRAMES.contains(new BlockPos(frame))) continue;
                    Entity seen = there.getEntityByID(frame.getEntityId());
                    Chunk chunk = there.getChunk(new BlockPos(frame));
                    boolean inChunk = false;
                    if (seen != null) for (var list : chunk.getEntityLists()) inChunk |= list.contains(seen);
                    lost.add("in the world " + !frame.isDead + " on server, known " + (seen != null) + ", loaded " + there.loadedEntityList.contains(seen) + ", added " + (seen != null && seen.addedToChunk)
                        + ", in its chunk " + inChunk + ", chunk empty " + chunk.isEmpty() + ", item " + (seen instanceof EntityItemFrame one ? one.getDisplayedItem() : null));
                }
                lost.add("");
            });
            return true;
        });
        steps.add(() -> !lost.isEmpty() && lost.get(lost.size() - 1).isEmpty());
        steps.add(() -> {
            say(lost.size() == 1, "round " + round + ": " + (hung.size() - lost.size() + 1) + " of " + hung.size() + " frames on new ships are drawn " + lost);
            client(() -> Minecraft.getMinecraft().gameSettings.renderDistanceChunks = 12);
            small.forEach(this::delete);
            return true;
        });
        steps.add(() -> waited > 40);
    }

    private void hang(ServerShip ship) {
        BlockPos block = blockOf(ship);
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            if (!world.isAirBlock(block.offset(side))) continue;
            EntityItemFrame frame = new EntityItemFrame(world, block.offset(side), side);
            frame.setDisplayedItem(new ItemStack(Items.DIAMOND));
            world.spawnEntity(frame);
            hung.add(frame);
            return;
        }
    }

    // Far away

    private void far() {
        steps.add(() -> {
            client(() -> {
                ClientRegistry.bindTileEntitySpecialRenderer(Seen.class, new TileEntitySpecialRenderer<Seen>() {
                    @Override public void render(Seen chest, double x, double y, double z, float partialTicks, int stage, float alpha) { CHESTS.add(chest.getPos()); }
                });
                distanceBefore = Minecraft.getMinecraft().gameSettings.renderDistanceChunks;
                Minecraft.getMinecraft().gameSettings.renderDistanceChunks = 4;
            });
            GameRegistry.registerTileEntity(Seen.class, new ResourceLocation("eurekaport", "test_seen"));
            List<BlockPos> all = new ArrayList<>();
            for (BlockPos pos : BlockPos.getAllInBox(AT, AT.add(2, 0, 110))) { put(pos, Blocks.PLANKS); all.add(pos.toImmutable()); }
            for (BlockPos pos : BlockPos.getAllInBox(AT.add(-3, 1, 110), AT.add(5, 16, 110))) { put(pos, Blocks.GOLD_BLOCK); all.add(pos.toImmutable()); }
            for (int z : new int[] {8, 100}) { put(AT.add(1, 1, z), Blocks.CHEST); all.add(AT.add(1, 1, z)); }
            longShip = (ServerShip) ShipApi.makeShip(world, all);
            longShip.setStatic(true);
            BlockPos home = new BlockPos(ShipApi.toShip(longShip, new Vec3d(AT).add(0.5, 0.5, 0.5)));
            for (int z : new int[] {8, 100}) world.setTileEntity(home.add(1, 1, z), new Seen());
            for (int z : new int[] {6, 98}) {
                world.setBlockState(home.add(0, 1, z), Blocks.STONE.getDefaultState());
                EntityItemFrame frame = new EntityItemFrame(world, home.add(0, 1, z - 1), EnumFacing.NORTH);
                frame.setDisplayedItem(new ItemStack(Items.DIAMOND));
                say(world.spawnEntity(frame), "a frame hangs on the ship at " + z);
            }
            hover(AT.getX() + 1.5, AT.getY() + 7, AT.getZ() - 12, 0, 0);
            return true;
        });
        steps.add(() -> waited > 120);
        steps.add(() -> {
            client(() -> {
                // The type of a chest on the player's side comes from the block, so it has to be told
                CHESTS.clear();
                FRAMES.clear();
                World there = Minecraft.getMinecraft().world;
                BlockPos home = new BlockPos(ShipApi.toShip(longShip, new Vec3d(AT).add(0.5, 0.5, 0.5)));
                for (int z : new int[] {8, 100}) there.setTileEntity(home.add(1, 1, z), new Seen());
            });
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> {
            say(drawn(CHESTS, 8) && !drawn(CHESTS, 100), "only the near chest is drawn: " + CHESTS);
            say(drawn(FRAMES, 5), "the near frame is drawn: " + FRAMES);
            say(drawn(FRAMES, 97) == (110 < 1024 * Entity.getRenderDistanceWeight()), "the far one as far as the game draws frames");
            client(() -> {
                Minecraft mc = Minecraft.getMinecraft();
                BufferedImage image = ScreenShotHelper.createScreenshot(mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
                int color = image.getRGB(image.getWidth() / 2, image.getHeight() / 2 - image.getHeight() / 40);
                middle = new int[] {color >> 16 & 255, color >> 8 & 255, color & 255};
                ScreenShotHelper.saveScreenshot(mc.gameDir, "numbers-far.png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
                Entity.setRenderDistanceWeight(0.05);
                FRAMES.clear();
            });
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> {
            say(middle[0] > middle[2] * 1.3, "the gold at the far end is seen with a view of 4 chunks: " + Arrays.toString(middle));
            say(drawn(FRAMES, 5) && !drawn(FRAMES, 97), "a frame too far away isn't drawn: " + FRAMES);
            client(() -> {
                Entity.setRenderDistanceWeight(1);
                Minecraft.getMinecraft().gameSettings.renderDistanceChunks = distanceBefore;
            });
            delete(longShip);
            return true;
        });
        steps.add(() -> waited > 40);
    }

    private boolean drawn(Set<BlockPos> all, int z) {
        BlockPos home = new BlockPos(ShipApi.toShip(longShip, new Vec3d(AT).add(0.5, 0.5, 0.5)));
        return all.stream().anyMatch(pos -> Math.abs(pos.getZ() - home.getZ() - z) <= 1);
    }

    @SubscribeEvent
    public void onFrame(RenderItemInFrameEvent event) { FRAMES.add(new BlockPos(event.getEntityItemFrame())); }

    /** With a view of four chunks, the game's own fog hides what is that far away, and this is about what is behind it. */
    @SubscribeEvent
    public void onFog(EntityViewRenderEvent.RenderFogEvent event) {
        GlStateManager.setFogStart(5000);
        GlStateManager.setFogEnd(10000);
    }

    @SubscribeEvent
    public void onSound(PlaySoundEvent event) { if (event.getName().startsWith("weather.rain")) rainSounds.incrementAndGet(); }

    // Rain

    private void rain() {
        steps.add(() -> {
            List<BlockPos> all = new ArrayList<>();
            IBlockState slab = Blocks.STONE_SLAB.getDefaultState().withProperty(BlockSlab.HALF, BlockSlab.EnumBlockHalf.BOTTOM);
            for (BlockPos pos : BlockPos.getAllInBox(AT.add(-11, 0, -11), AT.add(11, 0, 11))) { world.setBlockState(pos, slab, 2); all.add(pos.toImmutable()); }
            deck = (ServerShip) ShipApi.makeShip(world, all);
            deck.setStatic(true);
            deckTop = AT.getY() + 0.5;
            hover(AT.getX() + 0.5, AT.getY() + 3, AT.getZ() + 0.5, 0, 50);
            world.getWorldInfo().setCleanWeatherTime(0);
            world.getWorldInfo().setRainTime(100000);
            world.getWorldInfo().setRaining(true);
            // The server only tells players about the rain while it gets stronger by itself
            return true;
        });
        steps.add(() -> waited > 140);
        steps.add(() -> {
            client(() -> {
                Minecraft mc = Minecraft.getMinecraft();
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                    Chunk chunk = mc.world.getChunk(new BlockPos(AT.getX() + x * 16, 0, AT.getZ() + z * 16));
                    Arrays.fill(chunk.getBiomeArray(), (byte) Biome.getIdForBiome(Biomes.PLAINS));
                }
                mc.gameSettings.particleSetting = 0;
                synchronized (splashes) { splashes.clear(); }
                rainSounds.set(0);
                mc.world.addEventListener(new Listener());
            });
            return true;
        });
        steps.add(() -> waited > 100);
        steps.add(() -> {
            synchronized (splashes) {
                long right = splashes.stream().filter(y -> Math.abs(y - deckTop - 0.1) < 0.02).count();
                say(right > 50 && right > splashes.size() * 0.95, right + " of " + splashes.size() + " rain drops splash on the deck's real height " + deckTop
                    + (splashes.isEmpty() ? "" : ", for example at " + splashes.get(0)));
            }
            say(rainSounds.get() > 3, "the rain on the deck is heard " + rainSounds + " times");
            client(() -> ScreenShotHelper.saveScreenshot(Minecraft.getMinecraft().gameDir, "numbers-rain.png", Minecraft.getMinecraft().displayWidth, Minecraft.getMinecraft().displayHeight, Minecraft.getMinecraft().getFramebuffer()));
            MinecraftForge.EVENT_BUS.unregister(this);
            return true;
        });
        steps.add(() -> waited > 10);
        steps.add(() -> {
            world.getWorldInfo().setRaining(false);
            delete(deck);
            return true;
        });
        steps.add(() -> waited > 120);
    }

    private final class Listener implements IWorldEventListener {
        @Override public void spawnParticle(int type, boolean far, double x, double y, double z, double a, double b, double c, int... more) {
            if (type == EnumParticleTypes.WATER_DROP.getParticleID()) synchronized (splashes) { splashes.add(y); }
        }
        @Override public void spawnParticle(int type, boolean far, boolean few, double x, double y, double z, double a, double b, double c, int... more) { spawnParticle(type, far, x, y, z, a, b, c, more); }
        @Override public void notifyBlockUpdate(World world, BlockPos pos, IBlockState before, IBlockState now, int flags) { }
        @Override public void notifyLightSet(BlockPos pos) { }
        @Override public void markBlockRangeForRenderUpdate(int a, int b, int c, int d, int e, int f) { }
        @Override public void playSoundToAllNearExcept(EntityPlayer player, SoundEvent sound, SoundCategory category, double x, double y, double z, float volume, float pitch) { }
        @Override public void playRecord(SoundEvent sound, BlockPos pos) { }
        @Override public void onEntityAdded(Entity entity) { }
        @Override public void onEntityRemoved(Entity entity) { }
        @Override public void broadcastSound(int sound, BlockPos pos, int data) { }
        @Override public void playEvent(EntityPlayer player, int type, BlockPos pos, int data) { }
        @Override public void sendBlockBreakProgress(int breaker, BlockPos pos, int progress) { }
    }

    private static void client(Runnable what) { Minecraft.getMinecraft().addScheduledTask(what); }
    private static double y(ServerShip ship) { return ship.getTransform().getPositionInWorld().y(); }
    private void put(BlockPos pos, Block block) { world.setBlockState(pos, block.getDefaultState(), 2); }
    private void delete(ServerShip ship) {
        if (CoreManager.ships().getShips().getAllShips().getById(ship.getId()) != null) ShipBuilder.delete(CoreManager.ships(), world, ship, true, false);
    }

    private ServerShip raft(BlockPos corner, Block block) {
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(corner, corner.add(1, 0, 1))) { put(pos, block); all.add(pos.toImmutable()); }
        return (ServerShip) ShipApi.makeShip(world, all);
    }
}
