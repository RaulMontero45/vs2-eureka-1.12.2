package io.github.raulmontero45.vs2port.ship;

import net.minecraftforge.fluids.BlockFluidFinite;
import net.minecraftforge.fluids.BlockFluidBase;
import net.minecraftforge.fluids.IFluidBlock;
import net.minecraftforge.fluids.Fluid;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.BlockStateRegistry;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import org.joml.Vector3d;
import org.joml.primitives.AABBi;
import org.joml.primitives.AABBic;
import org.valkyrienskies.core.api.physics.blockstates.BoxesBlockShape;
import org.valkyrienskies.core.api.physics.blockstates.LiquidState;
import org.valkyrienskies.core.api.physics.blockstates.SolidBlockShape;
import org.valkyrienskies.core.api.physics.blockstates.SolidState;
import org.valkyrienskies.core.internal.VsiCore;
import org.valkyrienskies.core.internal.physics.blockstates.VsiBlockState;
import org.valkyrienskies.core.internal.world.chunks.VsiBlockType;

/**
 * Tells vs-core the shape, weight and friction of every block in the game, mods included.
 * See {@link BlockWeights} for where the numbers come from.
 */
public final class BlockPhysics {

    /** What the core needs to know about one block state. */
    public static final class Info {
        public final VsiBlockType type;
        public final double mass;

        private Info(VsiBlockType type, double mass) {
            this.type = type;
            this.mass = mass;
        }
    }

    private static final int MAX_BOXES = 20;
    private static final EmptyWorld EMPTY_WORLD = new EmptyWorld();
    private static final AABBi FULL = new AABBi(0, 0, 0, 15, 15, 15);
    /** What addons set. */
    private static final Map<Block, BlockWeights.Weight> BY_BLOCK = new IdentityHashMap<>();
    /** For blocks that get heavier and lighter. */
    private static final Map<Block, ToDoubleFunction<IBlockState>> BY_STATE = new HashMap<>();

    private static final List<Consumer<BlockStateRegistry>> LISTENERS = new CopyOnWriteArrayList<>();

    private final VsiCore core;
    private final Map<IBlockState, Info> infos = new IdentityHashMap<>();
    private final Map<List<AABBic>, BoxesBlockShape> shapes = new HashMap<>();
    private final Info air;

    /** Registers every block state with the core. The game must have finished registering its blocks. */
    public BlockPhysics(VsiCore core, Path customWeights) {
        this.core = core;
        BlockWeights builtIn = BlockWeights.builtIn();
        BlockWeights custom = BlockWeights.custom(customWeights);
        BlockWeights.Weight unknown = new BlockWeights.Weight(VS2Config.defaultBlockMass, VS2Config.defaultBlockFriction, VS2Config.defaultBlockElasticity, false);
        // Many block states behave the same, so the core only gets each distinct behavior once
        Map<List<Object>, VsiBlockState> distinct = new HashMap<>();
        Map<IBlockState, VsiBlockState> states = new IdentityHashMap<>();
        Map<IBlockState, Double> masses = new IdentityHashMap<>();
        for (Block block : Block.REGISTRY) {
            for (IBlockState state : block.getBlockState().getValidStates()) {
                if (state.getMaterial() == Material.AIR) continue;
                BlockWeights.Weight chosen = custom.find(state);
                boolean byState = chosen == null && BY_STATE.containsKey(block);
                if (chosen == null) chosen = BY_BLOCK.get(block);
                if (chosen == null) chosen = builtIn.find(state);
                BlockWeights.Weight weight = sensible(state, chosen != null ? chosen : unknown, byState ? BY_STATE.get(block) : null, unknown);
                if (state.getMaterial().isLiquid()) {
                    boolean lava = state.getMaterial() == Material.LAVA;
                    int top = liquidTop(state);
                    Fluid fluid = lava || !(block instanceof IFluidBlock own) ? null : own.getFluid();
                    int density = lava ? 10000 : fluid == null ? 1000 : fluid.getDensity();
                    // Nothing floats in a gas
                    if (density <= 0) continue;
                    states.put(state, distinct.computeIfAbsent(List.of(lava, top, density), key -> liquid(lava, top, density)));
                    masses.put(state, weight.mass());
                } else {
                    List<AABBic> boxes = weight.noCollision() ? List.of() : boxes(state);
                    states.put(state, distinct.computeIfAbsent(List.of(boxes, weight.friction(), weight.elasticity()),
                        key -> solid(boxes, weight)));
                    masses.put(state, weight.mass());
                }
            }
        }
        Collection<VsiBlockState> unique = new LinkedHashSet<>(distinct.values());
        // Addons come last and replace what was found, like in VS2
        BlockStateRegistry registry = new Registry(core, (state, own) -> {
            unique.add(own);
            states.put(state, own);
            masses.putIfAbsent(state, 0.0);
        });
        for (Consumer<BlockStateRegistry> listener : LISTENERS) listener.accept(registry);
        core.registerBlockStates(unique);
        states.forEach((state, vsState) ->
            infos.put(state, new Info(core.getBlockTypes().getType(vsState), masses.get(state))));
        air = new Info(core.getBlockTypes().getAir(), 0);
    }

    /** One wrong number here would reach every ship with this block, and the core doesn't check them. */
    private static BlockWeights.Weight sensible(IBlockState state, BlockWeights.Weight weight, ToDoubleFunction<IBlockState> byState, BlockWeights.Weight usual) {
        double mass = weight.mass();
        if (byState != null) try {
            mass = byState.applyAsDouble(state);
        } catch (RuntimeException | LinkageError e) {
            VS2Port.LOGGER.error("The mod that decides the weight of {} failed", state, e);
            mass = usual.mass();
        }
        BlockWeights.Weight right = new BlockWeights.Weight(isSensible(mass) ? mass : usual.mass(), isSensible(weight.friction()) ? weight.friction() : usual.friction(),
            isSensible(weight.elasticity()) ? weight.elasticity() : usual.elasticity(), weight.noCollision());
        if (!isSensible(mass) || !isSensible(weight.friction()) || !isSensible(weight.elasticity())) {
            VS2Port.LOGGER.error("{} can't weigh {} kg with a friction of {} and an elasticity of {}, so it gets {}", state, mass, weight.friction(), weight.elasticity(), right);
        }
        return right;
    }

    private static boolean isSensible(double value) { return Double.isFinite(value) && value >= 0; }

    public static void onRegister(Consumer<BlockStateRegistry> listener) { LISTENERS.add(listener); }

    private record Registry(VsiCore core, BiConsumer<IBlockState, VsiBlockState> to) implements BlockStateRegistry {
        @Override public LiquidState.Builder newLiquidStateBuilder() { return core.newLiquidStateBuilder(); }
        @Override public SolidState.Builder newSolidStateBuilder() { return core.newSolidStateBuilder(); }
        @Override public SolidBlockShape shapeOf(List<AABBic> boxes) { return core.getSolidShapeUtils().generateShapeFromBoxes(new ArrayList<>(boxes)); }
        @Override public void register(IBlockState state, SolidState solid) { to.accept(state, new VsiBlockState(solid, null)); }
        @Override public void register(IBlockState state, LiquidState liquid) { to.accept(state, new VsiBlockState(null, liquid)); }
        @Override public void register(IBlockState state, LiquidState liquid, SolidState solid) { to.accept(state, new VsiBlockState(solid, liquid)); }
    }

    public static void setWeight(Block block, double mass, double friction, double elasticity) {
        BY_BLOCK.put(block, new BlockWeights.Weight(mass, friction, elasticity, false));
    }

    public static void setWeight(Block block, ToDoubleFunction<IBlockState> mass, double friction, double elasticity) {
        BY_BLOCK.put(block, new BlockWeights.Weight(0, friction, elasticity, false));
        BY_STATE.put(block, mass);
    }

    public int size() { return infos.size(); }

    /** Anything unknown counts as air, which includes air itself. */
    public Info get(IBlockState state) {
        Info info = infos.get(state);
        return info != null ? info : air;
    }

    private VsiBlockState solid(List<AABBic> boxes, BlockWeights.Weight weight) {
        BoxesBlockShape shape = shapes.computeIfAbsent(boxes, key -> {
            BoxesBlockShape made = core.getSolidShapeUtils().generateShapeFromBoxes(new ArrayList<>(key));
            return made != null ? made : core.getSolidShapeUtils().generateShapeFromBoxes(new ArrayList<>(List.of(FULL)));
        });
        return new VsiBlockState(core.newSolidStateBuilder().shape(shape)
            .friction(weight.friction()).elasticity(weight.elasticity()).hardness(1.0).build(), null);
    }

    private VsiBlockState liquid(boolean lava, int top, int density) {
        return new VsiBlockState(null, core.newLiquidStateBuilder().boxShape(new AABBi(0, 0, 0, 15, top, 15))
            .density(density).dragCoefficient(lava ? 1.0 : 0.3).velocity(new Vector3d()).build());
    }

    /** Height of the liquid's top layer, from 0 to 15. */
    private static int liquidTop(IBlockState state) {
        if (state.getBlock() instanceof BlockFluidBase) {
            int level = state.getValue(BlockFluidBase.LEVEL);
            // One kind counts down from full, the other counts up
            int eighths = state.getBlock() instanceof BlockFluidFinite ? level + 1 : 8 - level;
            return level == 0 && !(state.getBlock() instanceof BlockFluidFinite) ? 15 : Math.max(0, Math.min(15, Math.round(eighths * 16 / 9f) - 1));
        }
        if (!(state.getBlock() instanceof BlockLiquid)) return 15;
        int level = state.getValue(BlockLiquid.LEVEL);
        return level == 0 || level >= 8 ? 15 : Math.max(0, Math.round((8 - level) * 16 / 9f) - 1);
    }

    /** The block's collision boxes in sixteenths of a block. Both ends are included, so a full block is 0 to 15. */
    @SuppressWarnings("deprecation")
    private static List<AABBic> boxes(IBlockState state) {
        List<AxisAlignedBB> found = new ArrayList<>();
        try {
            // Handles stairs and other blocks with several boxes. There is no world here, which some blocks can't take
            state.getBlock().addCollisionBoxToList(
                state, null, BlockPos.ORIGIN, new AxisAlignedBB(-1, -1, -1, 2, 2, 2), found, null, true);
        } catch (RuntimeException | LinkageError noWorld) {
            found.clear();
            try {
                AxisAlignedBB box = state.getCollisionBoundingBox(EMPTY_WORLD, BlockPos.ORIGIN);
                if (box != null) found.add(box);
            } catch (RuntimeException | LinkageError noTile) {
                return state.getMaterial().blocksMovement() ? List.of(FULL) : List.of();
            }
        }
        LinkedHashSet<AABBic> boxes = new LinkedHashSet<>();
        for (AxisAlignedBB box : found) {
            // Fences are 1.5 blocks tall, but the core only knows the inside of a block
            AABBi rounded = new AABBi(from(box.minX), from(box.minY), from(box.minZ), to(box.maxX), to(box.maxY), to(box.maxZ));
            if (rounded.minX <= rounded.maxX && rounded.minY <= rounded.maxY && rounded.minZ <= rounded.maxZ) boxes.add(rounded);
        }
        return boxes.size() > MAX_BOXES ? List.of(FULL) : new ArrayList<>(boxes);
    }

    private static int from(double edge) { return Math.max(0, (int) Math.round(edge * 16)); }
    private static int to(double edge) { return Math.min(15, (int) Math.round(edge * 16) - 1); }
}
