package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.eurekaport.client.EngineScreen;
import io.github.raulmontero45.eurekaport.client.HelmScreen;
import io.github.raulmontero45.vs2port.AutoTest;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.client.ShipRenderer;
import io.github.raulmontero45.vs2port.ship.ShipSeat;
import java.util.function.BiFunction;
import net.minecraft.block.BlockRedstoneWire;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.oredict.OreDictionary;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;

/** Builds a ship with one of everything, and uses each part like a player would, from the menu that makes it a ship to the one that ends it. */
public final class EurekaPartsTest implements AutoTest.Step {

    private static final int MAX_TICKS = 400;
    private int moving;
    // Counted from the middle of the deck
    private static final BlockPos HELM = new BlockPos(0, 1, -2);
    private static final BlockPos ENGINE = new BlockPos(-3, 1, -3);
    private static final BlockPos ANCHOR = new BlockPos(3, 1, -3);
    private static final BlockPos BALLAST = new BlockPos(3, 1, 0);
    private static final BlockPos FLOATER = new BlockPos(3, 1, 3);
    private static final BlockPos RED_BALLOON = new BlockPos(-3, 1, 3);
    /** Next to nothing that listens to redstone. */
    private static final BlockPos NOWHERE = new BlockPos(-3, 1, 0);

    private final Minecraft mc = Minecraft.getMinecraft();
    private volatile BlockPos middle;
    private BlockPos deck;
    private int step;
    private int ticks;
    private String problem = "";
    /** What the server answered. Null while waiting, empty if all is well. */
    private volatile String answer;
    private volatile int pigId = -1;
    private boolean pigArrived;
    private Vector3d pigPlace;
    private double pigFarthest;
    private int frames;
    private double mass;
    private Vector3d from;
    private boolean heard;

    public EurekaPartsTest() { MinecraftForge.EVENT_BUS.register(this); }

    @Override
    public Boolean tick() {
        ticks++;
        Boolean done = run();
        if (done == null && ticks < MAX_TICKS) return null;
        for (KeyBinding key : new KeyBinding[] {mc.gameSettings.keyBindForward, mc.gameSettings.keyBindLeft, mc.gameSettings.keyBindSneak}) hold(key, false);
        MinecraftForge.EVENT_BUS.unregister(this);
        if (done != null) return done;
        VS2Port.LOGGER.error("[parts test] FAILED in step {}: {}", step, problem);
        return false;
    }

    /** Someone who stands on a flying ship must not shake on the screen. */
    @SubscribeEvent
    public void onDraw(RenderWorldLastEvent event) {
        if (step != 8 || deck == null || !(mc.world.getEntityByID(pigId) instanceof EntityPig pig)) return;
        if (!(ShipApi.shipAt(mc.world, deck) instanceof ClientShip ship)) return;
        Vector3d at = new Vector3d(pig.prevPosX, pig.prevPosY, pig.prevPosZ).lerp(new Vector3d(pig.posX, pig.posY, pig.posZ), event.getPartialTicks());
        ship.getRenderTransform().getWorldToShip().transformPosition(at);
        if (pigPlace == null) pigPlace = at;
        pigFarthest = Math.max(pigFarthest, at.distance(pigPlace));
        frames++;
    }

    @SubscribeEvent
    public void onSound(PlaySoundEvent event) { heard |= event.getName().equals("block.note.bell"); }

    private Boolean run() {
        EntityPlayer player = mc.player;
        Ship ship = deck == null ? null : ShipApi.shipAt(mc.world, deck);
        if (deck != null && ship == null && step < 19) return wait("the client lost the ship");
        if (answer != null && !answer.isEmpty()) return fail(answer);
        switch (step) {
            case 0:
                ask(this::build);
                return next("");
            case 1:
                if (answer == null || ticks < 30 || !player.onGround) return wait("the player is not on deck but at " + player.getPositionVector());
                use(middle.add(HELM));
                return next("built a ship");
            case 2:
                if (ticks < 10 || !(mc.currentScreen instanceof HelmScreen)) return wait("the helm's menu is not open but " + mc.currentScreen);
                photo("vs2-helm-menu.png");
                press(HelmMenu.ASSEMBLE);
                return next("opened the helm's menu");
            case 3: {
                if (mc.currentScreen != null) return wait("the helm's menu stays open");
                Vec3d place = new Vec3d(middle).add(0.5, 0.5, 0.5);
                for (Ship found : ShipApi.shipsTouching(mc.world, new AxisAlignedBB(middle))) deck = new BlockPos(ShipApi.toShip(found, place));
                if (deck == null || !(mc.world.getTileEntity(deck.add(ENGINE)) instanceof EngineTile)) {
                    StringBuilder all = new StringBuilder("the menu did not make a ship at " + middle + ", the player is at " + player.getPositionVector() + ", all ships:");
                    for (Ship one : ShipApi.allShips()) all.append(' ').append(one.getTransform().getPositionInWorld()).append(' ').append(one.getWorldAABB());
                    return wait(all + ", deck " + deck + (deck == null ? "" : ", there: " + mc.world.getBlockState(deck.add(ENGINE)) + ", " + mc.world.getBlockState(deck)));
                }
                Vec3d now = ShipApi.toWorld(ShipApi.shipAt(mc.world, deck), new Vec3d(deck).add(0.5, 0.5, 0.5));
                if (now.distanceTo(place) > 0.1) return fail("the ship jumped from " + place + " to " + now);
                ask((world, server) -> {
                    server.inventory.setInventorySlotContents(0, new ItemStack(Items.COAL, 64));
                    mass = mass(world);
                    // 49 planks, 17 balloons, 6 glass panes don't matter, and the four parts
                    double least = 49 * 500 + 17 * 1000 + 350 + 3200 + 8840 + 9437.5;
                    return mass < least || mass > least + 3000 ? "the ship weighs " + mass + " instead of a bit more than " + least : "";
                });
                return next("made it a ship");
            }
            case 4:
                if (answer == null || ticks < 40 || !player.onGround) return wait("the player does not stand on the ship");
                use(deck.add(ENGINE));
                return next("weighs what it should: " + mass);
            case 5:
                if (ticks < 10 || !(mc.currentScreen instanceof EngineScreen)) return wait("the engine's menu is not open but " + mc.currentScreen);
                // The first place in the hotbar, with shift
                mc.playerController.windowClick(player.openContainer.windowId, 28, 0, ClickType.QUICK_MOVE, player);
                return next("opened the engine's menu");
            case 6:
                if (!(mc.currentScreen instanceof EngineScreen) || !(player.openContainer instanceof EngineMenu menu)) return fail("the engine's menu closed");
                if (ticks < 40 || menu.getFuelLeft() < 1000 || menu.getHeatLevel() < 1) return wait("the engine does not burn: " + menu.getFuelLeft() + ", " + menu.getHeatLevel());
                if (((EngineTile) mc.world.getTileEntity(deck.add(ENGINE))).getHeatLevel() < 1) return wait("the engine does not look hot");
                if (EngineBlock.INSTANCE.getLightValue(mc.world.getBlockState(deck.add(ENGINE)), mc.world, deck.add(ENGINE)) < 10) return fail("the engine does not shine");
                photo("vs2-engine-menu.png");
                player.closeScreen();
                ask(this::addPig);
                return next("the engine burns: " + menu.getFuelLeft() + " of " + menu.getFuelTotal());
            case 7:
                if (answer == null || mc.world.getEntityByID(pigId) == null) return wait("the pig does not show");
                if (!pigArrived) {
                    if (ticks == 20) ask((world, server) -> {
                        EntityPig pig = (EntityPig) world.getEntityByID(pigId);
                        Vec3d to = ShipApi.toWorld(world, new Vec3d(deck).add(2.5, 1, 2.5));
                        return pig.getNavigator().tryMoveToXYZ(to.x, to.y, to.z, 1) ? "" : "the pig finds no way";
                    });
                    Vec3d at = ShipApi.toShip(ship, mc.world.getEntityByID(pigId).getPositionVector()).subtract(new Vec3d(deck));
                    if (ticks < 21 || at.distanceTo(new Vec3d(2.5, 1, 2.5)) > 1.2) return wait("the pig does not arrive, it is at " + at);
                    VS2Port.LOGGER.info("[parts test] the pig walked around the wall in {} ticks", ticks - 20);
                    pigArrived = true;
                    ticks = 0;
                }
                if (ticks == 20) use(deck.add(HELM));
                if (ticks < 40 || !(player.getRidingEntity() instanceof ShipSeat seat)) return wait("the player is not at the helm");
                if (seat.shouldRiderSit()) return fail("the player sits without a chair");
                hold(mc.gameSettings.keyBindForward, true);
                return next("stands at the helm");
            case 8:
                if (ticks == 150) hold(mc.gameSettings.keyBindLeft, true);
                if (ticks == 185) photo("vs2-parts.png");
                if (ticks == 190) hold(mc.gameSettings.keyBindLeft, false);
                if (ticks < 220) return null;
                // Without an engine, a ship reaches 3
                if (ship.getVelocity().length() < 4.5) return fail("the engine only brings it to " + ship.getVelocity().length());
                if (frames == 0 || pigFarthest > 0.25) return fail("the pig was drawn up to " + pigFarthest + " away from its spot, in " + frames + " frames");
                hold(mc.gameSettings.keyBindForward, false);
                ask((world, server) -> {
                    world.playSound(null, deck.add(HELM), SoundEvents.BLOCK_NOTE_BELL, SoundCategory.BLOCKS, 1, 1);
                    world.spawnParticle(EnumParticleTypes.HEART, deck.getX() + 0.5, deck.getY() + 2.5, deck.getZ() + 0.5, 5, 0.5, 0.5, 0.5, 0);
                    return signal(world, ANCHOR.south(), ANCHOR);
                });
                return next(String.format("flew %.2f blocks per second, and the pig was at most %.3f off in %d frames", ship.getVelocity().length(), pigFarthest, frames));
            case 9: {
                if (ticks < 10 || answer == null) return null;
                Vector3d at = new Vector3d(ship.getTransform().getPositionInWorld());
                // A busy server can take a while to stop the ship, so this measures from when it stands still. A free ship never does
                if (ticks == 10 || ticks < 16 && at.distance(from) > 0.01) {
                    from = at;
                    ticks = 10;
                    if (++moving > 100) return fail("the anchor does not stop the ship");
                }
                if (ticks < 40) return null;
                if (at.distance(from) > 0.01) return fail("the anchor does not hold: moved " + at.distance(from));
                if (!heard) return fail("the sound did not arrive");
                Splinter splinter = new Splinter(mc.world, new Vec3d(deck).add(HELM.getX() + 0.5, HELM.getY() + 0.5, HELM.getZ() + 0.5));
                mc.effectRenderer.addEffect(splinter);
                if (splinter.distanceTo(player) > 4) return fail("a particle stayed where the blocks are kept");
                // Particles start with a random speed of up to about 0.3
                if (splinter.speed() > 0.32) return fail("a particle flies off the anchored ship with " + splinter.speed());
                VS2Port.LOGGER.info("[parts test] the anchored ship says that its speed is {}", ship.getVelocity().length());
                hold(mc.gameSettings.keyBindSneak, true);
                return next("the anchor holds, and sounds and particles arrive");
            }
            case 10:
                if (ticks == 10) hold(mc.gameSettings.keyBindSneak, false);
                if (ticks < 20 || player.isRiding() || !player.onGround) return wait("the player does not leave the helm");
                return next("");
            case 11:
                ask((world, server) -> {
                    world.setBlockState(deck.add(NOWHERE), Blocks.REDSTONE_BLOCK.getDefaultState());
                    mass = mass(world);
                    return "";
                });
                return next("left the helm");
            case 12:
                if (answer == null || ticks < 5) return null;
                ask((world, server) -> {
                    world.setBlockToAir(deck.add(NOWHERE));
                    String wrong = signal(world, BALLAST.south(), BALLAST);
                    double lost = mass - mass(world);
                    if (Math.abs(lost - 8437.5) > 1) return "the ballast got " + lost + " lighter";
                    return wrong + signal(world, FLOATER.north(), FLOATER);
                });
                return next("");
            case 13:
                if (answer == null) return null;
                ask((world, server) -> {
                    world.destroyBlock(deck.add(0, 2, 2), true);
                    Vec3d at = ShipApi.toWorld(world, new Vec3d(deck).add(0.5, 2.5, 2.5));
                    for (EntityItem item : world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(at, at).grow(2))) {
                        if (item.getItem().getItem() == net.minecraft.item.Item.getItemFromBlock(Blocks.PLANKS)) return "";
                    }
                    return "what the block dropped is not at the ship";
                });
                return next("redstone works on ballast, floater and anchor");
            case 14:
                if (answer == null) return null;
                ask((world, server) -> {
                    // From outside, onto the side of the balloon
                    Vec3d at = ShipApi.toWorld(world, new Vec3d(deck).add(-5.5, 1.5, 3.5));
                    Vec3d to = ShipApi.toWorld(world, new Vec3d(deck).add(-2.5, 1.5, 3.5));
                    EntityTippedArrow arrow = new EntityTippedArrow(world, at.x, at.y, at.z);
                    arrow.shoot(to.x - at.x, to.y - at.y, to.z - at.z, 2, 0);
                    world.spawnEntity(arrow);
                    world.sendBlockBreakProgress(-7, deck.add(HELM), 6);
                    return "";
                });
                return next("the dropped item is at the ship");
            case 15:
                if (mc.world.getBlockState(deck.add(RED_BALLOON)).getBlock() != Blocks.AIR) return wait("the arrow does not pop the balloon");
                if (!(mc.world.getBlockState(deck.add(-1, -1, -1)).getBlock() instanceof BalloonBlock)) return fail("the other balloons popped too");
                if (ShipRenderer.INSTANCE.getCracks() != 1) return wait("the cracks don't show");
                if (ticks < 10) return null;
                photo("vs2-cracks.png");
                ask((world, server) -> {
                    world.sendBlockBreakProgress(-7, deck.add(HELM), -1);
                    world.setBlockToAir(deck.add(ANCHOR.south()));
                    return recipes(world) + saving();
                });
                return next("an arrow popped only the red balloon, and cracks show");
            case 16:
                if (answer == null || ticks < 20) return null;
                if (ShipRenderer.INSTANCE.getCracks() != 0) return wait("the cracks stay");
                // Sneaking only opens menus with empty hands, and the player may have picked up what the block dropped
                ask((world, server) -> {
                    server.inventory.clear();
                    server.inventoryContainer.detectAndSendChanges();
                    return "";
                });
                hold(mc.gameSettings.keyBindSneak, true);
                return next("every recipe works, and cruising survives saving");
            case 17:
                // Not before the hands are empty here too, however long a busy server takes
                if (ticks == 5 && (answer == null || !player.getHeldItemMainhand().isEmpty() || !player.getHeldItemOffhand().isEmpty())) ticks--;
                else if (ticks == 5) use(deck.add(HELM));
                if (ticks < 15 || !(mc.currentScreen instanceof HelmScreen)) return wait("sneaking does not open the helm's menu");
                hold(mc.gameSettings.keyBindSneak, false);
                press(HelmMenu.ALIGN);
                return next("");
            case 18: {
                Vector3d ahead = ship.getShipToWorld().transformDirection(new Vector3d(0, 0, -1));
                double off = Math.toDegrees(Math.min(Math.abs(ahead.x), Math.abs(ahead.z)));
                if (ticks == 1) from = new Vector3d(off, 0, 0);
                if (ticks < 10 || off > 3) return wait("the ship is still " + off + " degrees off");
                if (!(player.openContainer instanceof HelmMenu menu) || !menu.isAligning()) return fail("the menu does not show that it aligns");
                photo("vs2-helm-aligning.png");
                press(HelmMenu.DISASSEMBLE);
                VS2Port.LOGGER.info("[parts test] aligned the ship from {} to {} degrees in {} ticks", from.x, off, ticks);
                return next("");
            }
            case 19:
                if (ship != null) return wait("the ship does not become blocks");
                if (ticks < 10) return null;
                ask((world, server) -> {
                    BlockPos near = new BlockPos(server);
                    for (BlockPos pos : BlockPos.getAllInBox(near.add(-8, -8, -8), near.add(8, 8, 8))) {
                        if (!(world.getTileEntity(pos) instanceof EngineTile engine)) continue;
                        int coal = engine.getStackInSlot(0).getCount();
                        return coal > 50 && engine.getFuelLeft() > 0 ? "" : "the engine has only " + coal + " coal left";
                    }
                    return "the engine is gone";
                });
                return next("");
            case 20:
                if (answer == null) return null;
                VS2Port.LOGGER.info("[parts test] PASSED: the menu turned the ship back into blocks, with the coal still in the engine");
                return true;
            default:
                throw new IllegalStateException();
        }
    }

    private String build(WorldServer world, EntityPlayerMP player) {
        // This also loads the place, which has no height before
        BlockPos at = world.getTopSolidOrLiquidBlock(new BlockPos(300, 0, 100)).up();
        for (BlockPos pos : BlockPos.getAllInBox(at.add(-2, -1, -2), at.add(1, -1, 1))) world.setBlockState(pos, BalloonBlock.PLAIN.getDefaultState());
        for (BlockPos pos : BlockPos.getAllInBox(at.add(-3, 0, -3), at.add(3, 0, 3))) world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
        world.setBlockState(at.add(HELM), HelmBlock.ALL.get(1).getDefaultState().withProperty(HelmBlock.FACING, EnumFacing.SOUTH));
        world.setBlockState(at.add(ENGINE), EngineBlock.INSTANCE.getDefaultState().withProperty(EngineBlock.FACING, EnumFacing.SOUTH));
        world.setBlockState(at.add(ANCHOR), AnchorBlock.INSTANCE.getDefaultState());
        world.setBlockState(at.add(BALLAST), BallastBlock.INSTANCE.getDefaultState());
        world.setBlockState(at.add(FLOATER), FloaterBlock.INSTANCE.getDefaultState());
        for (BalloonBlock balloon : BalloonBlock.ALL) if (balloon.getRegistryName().getPath().equals("red_balloon")) world.setBlockState(at.add(RED_BALLOON), balloon.getDefaultState());
        // A wall for the pig to walk around
        world.setBlockState(at.add(0, 1, 2), Blocks.PLANKS.getDefaultState());
        world.setBlockState(at.add(0, 2, 2), Blocks.PLANKS.getDefaultState());
        world.setBlockState(at.add(0, 1, 3), Blocks.PLANKS.getDefaultState());
        world.setBlockState(at.add(0, 2, 3), Blocks.PLANKS.getDefaultState());
        player.capabilities.isFlying = false;
        player.sendPlayerAbilities();
        player.connection.setPlayerLocation(at.getX() + 0.5, at.getY() + 1.1, at.getZ() + 0.5, 180, 20);
        middle = at;
        return "";
    }

    private String addPig(WorldServer world, EntityPlayerMP player) {
        EntityPig pig = new EntityPig(world);
        pig.tasks.taskEntries.clear();
        Vec3d at = ShipApi.toWorld(world, new Vec3d(deck).add(-1.5, 1.1, 2.5));
        pig.setPosition(at.x, at.y, at.z);
        world.spawnEntity(pig);
        pigId = pig.getEntityId();
        return "";
    }

    /** Gives a redstone signal and says if the part didn't notice. */
    private String signal(WorldServer world, BlockPos from, BlockPos part) {
        world.setBlockState(deck.add(from), Blocks.REDSTONE_BLOCK.getDefaultState());
        var state = world.getBlockState(deck.add(part));
        boolean on = state.getBlock() == AnchorBlock.INSTANCE ? state.getValue(AnchorBlock.POWERED) : state.getValue(BlockRedstoneWire.POWER) == 15;
        return on ? "" : "no reaction to redstone: " + state;
    }

    private double mass(World world) { return ((ServerShip) ShipApi.shipAt(world, deck)).getInertiaData().getMass(); }

    private static String recipes(World world) {
        int count = 0;
        for (IRecipe recipe : CraftingManager.REGISTRY) {
            if (!recipe.getRegistryName().getNamespace().equals("eurekaport")) continue;
            InventoryCrafting grid = new InventoryCrafting(new Container() {
                @Override public boolean canInteractWith(EntityPlayer player) { return true; }
            }, 3, 3);
            for (int i = 0; i < recipe.getIngredients().size(); i++) {
                ItemStack[] fits = recipe.getIngredients().get(i).getMatchingStacks();
                if (fits.length == 0) continue;
                ItemStack one = fits[0].copy();
                if (one.getMetadata() == OreDictionary.WILDCARD_VALUE) one.setItemDamage(0);
                grid.setInventorySlotContents(i, one);
            }
            ItemStack made = CraftingManager.findMatchingResult(grid, world);
            if (made.isEmpty() || made.getItem() != recipe.getRecipeOutput().getItem()) return "the recipe " + recipe.getRegistryName() + " makes " + made;
            count++;
        }
        // 6 helms, 4 other parts, 3 for plain balloons, 16 colors
        return count == 29 ? "" : "there are " + count + " recipes";
    }

    private static String saving() {
        NBTTagCompound tag = Helms.cruisingExample();
        Helms loaded = new Helms("test");
        loaded.readFromNBT(tag);
        NBTTagCompound again = loaded.writeToNBT(new NBTTagCompound());
        return again.equals(tag) ? "" : "saving changed " + tag + " to " + again;
    }

    private static final class Splinter extends Particle {
        Splinter(World world, Vec3d at) { super(world, at.x, at.y, at.z); }
        double speed() { return Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ); }
        double distanceTo(EntityPlayer player) { return player.getDistance(posX, posY, posZ); }
    }

    private void use(BlockPos pos) {
        mc.playerController.processRightClickBlock(mc.player, mc.world, pos, EnumFacing.SOUTH, new Vec3d(pos).add(0.5, 0.5, 0.8), EnumHand.MAIN_HAND);
    }

    private void press(int button) { mc.playerController.sendEnchantPacket(mc.player.openContainer.windowId, button); }

    private void photo(String name) {
        mc.ingameGUI.getChatGUI().clearChatMessages(false);
        ScreenShotHelper.saveScreenshot(mc.gameDir, name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
    }

    private void ask(BiFunction<WorldServer, EntityPlayerMP, String> question) {
        answer = null;
        mc.getIntegratedServer().addScheduledTask(() -> {
            try {
                answer = question.apply(mc.getIntegratedServer().getWorld(0), mc.getIntegratedServer().getPlayerList().getPlayers().get(0));
            } catch (RuntimeException e) {
                VS2Port.LOGGER.error("[parts test] the server could not answer", e);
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

    private Boolean next(String done) {
        if (!done.isEmpty()) VS2Port.LOGGER.info("[parts test] {}", done);
        step++;
        ticks = 0;
        return null;
    }
}
