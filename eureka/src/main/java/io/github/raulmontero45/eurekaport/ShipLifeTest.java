package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.github.raulmontero45.vs2port.VS2Config;
import net.minecraft.network.play.client.CPacketPlayerDigging;
import net.minecraft.util.EnumFacing;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockRailBase.EnumRailDirection;
import net.minecraft.block.BlockRail;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityMinecart;
import net.minecraft.entity.item.EntityMinecartEmpty;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.internal.ships.VsiServerShip;

/** Minecarts, armor stands and arrows on a ship that is turned by a third of a quarter. */
public final class ShipLifeTest extends ServerSteps {

    private static final BlockPos AT = new BlockPos(-600, 200, 700);
    private static final int LENGTH = 12;

    private ServerShip ship;
    /** The deck's first block, among the ship's blocks. */
    private BlockPos deck;
    private EntityMinecart cart;
    private EntityMinecart taxi;
    private EntityArmorStand stand;
    private EntityTippedArrow arrow;
    private EntityTippedArrow shot;
    private double from;

    public ShipLifeTest() {
        super("ship life test");
        steps.add(() -> { hover(AT.getX() + 6, AT.getY() + 5, AT.getZ() - 7, 0, 35); return true; });
        steps.add(() -> waited > 40);
        steps.add(() -> { build(); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { fill(); return true; });
        steps.add(() -> waited > 12);
        steps.add(() -> { onBoard(); return true; });
        steps.add(() -> waited > 10);
        steps.add(() -> { picture(); return true; });
        steps.add(() -> !ShipyardEntities.isThere(cart) || waited > 160);
        steps.add(() -> waited > 6);
        steps.add(() -> { ranOff(); return true; });
        steps.add(() -> waited > 10);
        steps.add(() -> { riding(); return true; });
        steps.add(() -> waited > 3);
        steps.add(() -> { lookAt(world(new Vec3d(stand.posX, stand.posY + 1.8, stand.posZ))); return true; });
        steps.add(() -> waited > 15);
        steps.add(() -> { aim(); return true; });
        steps.add(() -> waited > 25);
        steps.add(() -> { hits(); return true; });
        steps.add(() -> waited > 15);
        steps.add(() -> { settings(); return true; });
        steps.add(() -> { burns(); return true; });
        steps.add(() -> { falls(); return true; });
        // The ship may wait 20 ticks for the players, and then another 10
        steps.add(() -> waited > 45);
        steps.add(() -> {
            say(!taxi.isDead && !ShipyardEntities.isThere(taxi), "a minecart stays in the world when its ship is gone, at " + taxi.getPositionVector());
            for (Entity one : List.of(cart, taxi, arrow, shot, stand)) one.setDead();
            return true;
        });
    }

    private Vec3d world(Vec3d inShip) { return ShipApi.toWorld(ship, inShip); }
    private static Entity seen(Entity entity) { return Minecraft.getMinecraft().world.getEntityByID(entity.getEntityId()); }

    private void build() {
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(AT, AT.add(LENGTH - 1, 0, 4))) {
            world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
            all.add(pos.toImmutable());
        }
        ship = (ServerShip) ShipApi.makeShip(world, all);
        ship.setStatic(true);
        deck = new BlockPos(ShipApi.toShip(ship, new Vec3d(AT).add(0.5, 0.5, 0.5)));
        ((VsiServerShip) ship).unsafeSetKinematics(CoreManager.core().newBodyKinematics(new Vector3d(), new Vector3d(), CoreManager.core().newBodyTransform(
            new Vector3d(ship.getTransform().getPositionInWorld()), new Quaterniond().rotateY(Math.toRadians(30)), new Vector3d(1), new Vector3d(ship.getTransform().getPositionInShip()))));
        for (int x = 0; x < LENGTH; x++) world.setBlockState(deck.add(x, 1, 1), Blocks.RAIL.getDefaultState().withProperty(BlockRail.SHAPE, EnumRailDirection.EAST_WEST));
        world.setBlockState(deck.add(2, 1, 3), Blocks.RAIL.getDefaultState());
    }

    private void fill() {
        say(BlockRailBase.isRailBlock(world, deck.add(0, 1, 1)), "there are rails on the ship");
        say(!canPlace(0.5), "no block goes where the player stands");
        say(canPlace(0.85), "but right next to them on the turned ship");
        cart = new EntityMinecartEmpty(world, deck.getX() + 1.5, deck.getY() + 1.1, deck.getZ() + 1.5);
        // Enough to run off the end, in spite of the friction
        cart.motionX = 0.8;
        world.spawnEntity(cart);
        from = cart.posX;
        taxi = new EntityMinecartEmpty(world, deck.getX() + 2.5, deck.getY() + 1.1, deck.getZ() + 3.5);
        world.spawnEntity(taxi);
        player.setPositionAndUpdate(world(taxi.getPositionVector()).x, AT.getY() + 3, world(taxi.getPositionVector()).z);
        use(Items.ARMOR_STAND, deck.add(5, 0, 3));
        List<EntityArmorStand> stands = world.getEntitiesWithinAABB(EntityArmorStand.class, new AxisAlignedBB(world(new Vec3d(deck).add(5.5, 1.5, 3.5)), world(new Vec3d(deck).add(5.5, 1.5, 3.5))).grow(1));
        say(stands.size() == 1, "a search in the world finds what lives on the ship, once: " + stands.size());
        stand = stands.get(0);
        arrow = shoot(world(new Vec3d(deck).add(8.5, 1, 3.5)));
        player.startRiding(taxi, true);
    }

    /** With the player this far from the block's middle, along the ship. */
    private boolean canPlace(double distance) {
        BlockPos pos = deck.add(10, 1, 3);
        Vec3d at = world(new Vec3d(pos).add(0.5 + distance, 0, 0.5));
        player.setPosition(at.x, at.y, at.z);
        return world.mayPlace(Blocks.STONE, pos, false, EnumFacing.UP, player);
    }

    private EntityTippedArrow shoot(Vec3d to) {
        EntityTippedArrow made = new EntityTippedArrow(world, to.x, to.y + 3, to.z);
        made.shoot(0, -1, 0, 1.5F, 0);
        world.spawnEntity(made);
        return made;
    }

    private void onBoard() {
        say(ShipyardEntities.isThere(cart) && cart.posX > from + 1 && Math.abs(cart.posZ - deck.getZ() - 1.5) < 0.01, "a minecart rides the ship's rails: " + (cart.posX - from) + " blocks");
        // In this game, the screen is about five ticks behind for all fast minecarts
        say(seen(cart) != null && seen(cart).getDistance(cart) < 2.5, "and on the player's screen, off by " + (seen(cart) == null ? "all" : seen(cart).getDistance(cart)));
        say(ShipyardEntities.isThere(stand), "an armor stand lives on the ship");
        say(ShipyardEntities.isThere(arrow) && Math.abs(arrow.posY - deck.getY() - 1) < 0.2 && Math.abs(arrow.posX - deck.getX() - 8.5) < 0.2, "an arrow sticks in the deck: " + arrow.getPositionVector().subtract(new Vec3d(deck)));
        say(seen(arrow) != null && seen(arrow).getDistance(arrow) < 0.5, "and on the player's screen, at " + (seen(arrow) == null ? "nowhere" : seen(arrow).getPositionVector().subtract(new Vec3d(deck))));
    }

    private void picture() {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> { ScreenShotHelper.saveScreenshot(mc.gameDir, "ship-life-test.png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer()); });
    }

    private void ranOff() {
        say(!ShipyardEntities.isThere(cart), "a minecart that runs off the ship is in the world: " + cart.getPositionVector());
        say(cart.getDistance(AT.getX() + 6, cart.posY, AT.getZ() + 2) < 15, "near the ship");
        say(seen(cart) != null && seen(cart).getDistance(cart) < 3, "and on the player's screen, off by " + (seen(cart) == null ? "all" : seen(cart).getDistance(cart)));
    }

    private void riding() {
        Vec3d at = world(taxi.getPositionVector());
        say(player.getRidingEntity() == taxi && player.getDistance(at.x, at.y, at.z) < 1, "the player sits in the other one, off by " + player.getDistance(at.x, at.y, at.z));
        player.dismountRidingEntity();
        say(player.getDistance(at.x, at.y, at.z) < 2, "and gets out there");
    }

    /** From two blocks in front of it. */
    private void lookAt(Vec3d to) { hover(to.x, to.y - player.getEyeHeight(), to.z - 2, 0, 0); }

    private void aim() {
        Entity aimed = Minecraft.getMinecraft().objectMouseOver == null ? null : Minecraft.getMinecraft().objectMouseOver.entityHit;
        say(aimed instanceof EntityArmorStand && player.getDistanceSq(stand) < 9 && player.canEntityBeSeen(stand), "the player aims at the armor stand: " + aimed);
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> ScreenShotHelper.saveScreenshot(mc.gameDir, "ship-stand-test.png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer()));
        shot = shoot(world(new Vec3d(stand.posX, stand.posY + 1, stand.posZ)));
        shot.setDamage(5);
    }

    private void hits() {
        say(stand.isDead, "an arrow from the world hits it");
        world.setBlockToAir(new BlockPos(arrow.posX, arrow.posY - 0.5, arrow.posZ));
    }

    private void settings() {
        BlockPos far = new BlockPos(player).add(0, 0, -20);
        world.setBlockState(far, Blocks.STONE.getDefaultState());
        CPacketPlayerDigging dig = new CPacketPlayerDigging(CPacketPlayerDigging.Action.START_DESTROY_BLOCK, far, EnumFacing.UP);
        player.connection.processPlayerDigging(dig);
        say(!world.isAirBlock(far), "nobody digs a block 20 blocks away");
        VS2Config.enableInteractDistanceChecks = false;
        player.connection.processPlayerDigging(dig);
        VS2Config.enableInteractDistanceChecks = true;
        say(world.isAirBlock(far), "unless the server allows it");

        String[] before = VS2Config.dimensionParameters;
        VS2Config.dimensionParameters = new String[] {"nonsense", "7, 500, 20, 0, -1.6, 0"};
        double[] moon = ShipServer.dimensionParameters(7);
        double[] other = ShipServer.dimensionParameters(8);
        VS2Config.dimensionParameters = before;
        say(moon[0] == 500 && moon[1] == 20 && moon[3] == -1.6 && other[0] == 962 && other[3] == -10, "the settings change a dimension's air and gravity");
    }

    private void burns() {
        String rule = world.getGameRules().getString("doFireTick");
        world.getGameRules().setOrCreateGameRule("doFireTick", "true");
        BlockPos fire = deck.add(8, 1, 0);
        BlockPos outside = new BlockPos(world(new Vec3d(fire)));
        world.setBlockState(fire.down(), Blocks.NETHERRACK.getDefaultState());
        world.setBlockState(outside.up(2), Blocks.WOOL.getDefaultState());
        boolean spread = false;
        for (int i = 0; i < 300 && !spread; i++) {
            world.setBlockState(fire, Blocks.FIRE.getDefaultState());
            Blocks.FIRE.updateTick(world, fire, world.getBlockState(fire), world.rand);
            for (BlockPos pos : BlockPos.getAllInBox(outside.add(-2, -2, -2), outside.add(2, 5, 2))) spread |= world.getBlockState(pos).getBlock() == Blocks.FIRE;
        }
        say(spread, "fire on the ship spreads to wool in the world");
        for (BlockPos pos : BlockPos.getAllInBox(outside.add(-3, -3, -3), outside.add(3, 6, 3))) world.setBlockToAir(pos);
        world.setBlockState(fire, Blocks.FIRE.getDefaultState());
        world.setBlockState(outside, Blocks.WATER.getDefaultState(), 2);
        Blocks.FIRE.updateTick(world, fire, world.getBlockState(fire), world.rand);
        say(world.isAirBlock(fire), "and water in the world puts it out: " + world.getBlockState(fire));
        world.setBlockState(fire, Blocks.FIRE.getDefaultState());
        say(world.isAirBlock(fire), "and nothing burns there: " + world.getBlockState(fire));
        world.setBlockToAir(outside);
        for (BlockPos pos : BlockPos.getAllInBox(deck.add(-2, 0, -2), deck.add(LENGTH + 2, 6, 7))) if (world.getBlockState(pos).getBlock() == Blocks.FIRE) world.setBlockToAir(pos);
        world.getGameRules().setOrCreateGameRule("doFireTick", rule);
    }

    private void falls() {
        say(!ShipyardEntities.isThere(arrow) && arrow.posY < AT.getY() - 0.5, "without its block, the arrow falls into the world: " + arrow.getPositionVector());
        ShipBuilder.land(CoreManager.ships(), world, ship);
    }
}
