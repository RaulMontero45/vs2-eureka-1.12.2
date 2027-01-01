package io.github.raulmontero45.vs2port.client;

import net.minecraft.util.math.Vec3d;
import io.github.raulmontero45.vs2port.api.ShipDrawListener;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.github.raulmontero45.vs2port.ship.Ships;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockSkull;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.ClassInheritanceMultiMap;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.MinecraftForgeClient;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.primitives.AABBdc;
import org.lwjgl.opengl.GL11;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.core.api.ships.Ship;

/**
 * Draws ships. Each 16x16x16 part of a ship is turned into vertex buffers once, and then only moved and rotated,
 * so a flying ship costs little more than the same blocks standing on the ground.
 */
public final class ShipRenderer {

    public static final ShipRenderer INSTANCE = new ShipRenderer();
    private static final BlockRenderLayer[] LAYERS = BlockRenderLayer.values();
    /** Time spent per frame on parts that changed. At least one is always done. */
    private static final long BUILD_NANOS = 4_000_000;

    private static final class Section {
        final BlockPos origin;
        final VertexBuffer[] layers = new VertexBuffer[LAYERS.length];
        boolean dirty = true;

        Section(BlockPos origin) { this.origin = origin; }

        void delete() {
            for (int i = 0; i < layers.length; i++) {
                if (layers[i] != null) layers[i].deleteGlBuffers();
                layers[i] = null;
            }
        }
    }

    private final Long2ObjectOpenHashMap<Section[]> chunks = new Long2ObjectOpenHashMap<>();
    private final FloatBuffer matrixBuffer = GLAllocation.createDirectFloatBuffer(16);
    private final BufferBuilder builder = new BufferBuilder(1 << 16);
    private final List<ClientShip> visible = new ArrayList<>();
    /** By who breaks the block. */
    private final Map<Integer, Crack> cracks = new HashMap<>();
    private int drawn;

    private static final class Crack {
        final BlockPos pos;
        final int stage;
        final long since = System.nanoTime();

        Crack(BlockPos pos, int stage) {
            this.pos = pos.toImmutable();
            this.stage = stage;
        }
    }

    private ShipRenderer() { }

    /** Ship parts drawn in the last frame, for the test. */
    public int getDrawn() { return drawn; }

    public void chunkLoaded(int x, int z) {
        chunkUnloaded(x, z);
        Section[] sections = new Section[16];
        for (int y = 0; y < 16; y++) sections[y] = new Section(new BlockPos(x << 4, y << 4, z << 4));
        chunks.put(ChunkPos.asLong(x, z), sections);
    }

    public void chunkUnloaded(int x, int z) {
        Section[] sections = chunks.remove(ChunkPos.asLong(x, z));
        if (sections != null) for (Section section : sections) section.delete();
    }

    public void clear() {
        for (Section[] sections : chunks.values()) for (Section section : sections) section.delete();
        chunks.clear();
        cracks.clear();
    }

    /** Someone hits a block. From 0 to 9, anything else means that they stopped. */
    void crack(int breaker, BlockPos pos, int stage) {
        if (stage >= 0 && stage < 10 && CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4)) cracks.put(breaker, new Crack(pos, stage));
        else cracks.remove(breaker);
    }

    /** Cracks drawn right now, for the test. */
    public int getCracks() { return cracks.size(); }

    /** The game draws its own just before, and forgets those that are too far away, which all on ships are. */
    public void drawCracks(Entity camera, float partialTicks) {
        // Like the game, in case someone stopped without telling. That takes 20 seconds
        cracks.values().removeIf(crack -> System.nanoTime() - crack.since > 20_000_000_000L);
        if (cracks.isEmpty()) return;
        double camX = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partialTicks;
        double camY = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partialTicks;
        double camZ = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partialTicks;
        Minecraft mc = Minecraft.getMinecraft();
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.DST_COLOR, GlStateManager.DestFactor.SRC_COLOR,
            GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.enableBlend();
        GlStateManager.color(1, 1, 1, 0.5F);
        GlStateManager.doPolygonOffset(-3, -3);
        GlStateManager.enablePolygonOffset();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.enableAlpha();
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        for (Crack crack : cracks.values()) {
            Ship ship = Ships.owning(camera.world, crack.pos);
            IBlockState state = camera.world.getBlockState(crack.pos);
            if (!(ship instanceof ClientShip) || state.getMaterial() == Material.AIR || drawsOwnCracks(camera.world, crack.pos, state)) continue;
            GlStateManager.pushMatrix();
            moveToShip((ClientShip) ship, crack.pos, camX, camY, camZ);
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
            buffer.setTranslation(-crack.pos.getX(), -crack.pos.getY(), -crack.pos.getZ());
            buffer.noColor();
            mc.getBlockRendererDispatcher().renderBlockDamage(state, crack.pos,
                mc.getTextureMapBlocks().getAtlasSprite("minecraft:blocks/destroy_stage_" + crack.stage), camera.world);
            Tessellator.getInstance().draw();
            buffer.setTranslation(0, 0, 0);
            GlStateManager.popMatrix();
        }
        GlStateManager.disableAlpha();
        GlStateManager.doPolygonOffset(0, 0);
        GlStateManager.disablePolygonOffset();
        GlStateManager.enableAlpha();
        GlStateManager.depthMask(true);
    }

    private static boolean drawsOwnCracks(World world, BlockPos pos, IBlockState state) {
        Block block = state.getBlock();
        TileEntity tile = world.getTileEntity(pos);
        return block instanceof BlockChest || block instanceof BlockEnderChest || block instanceof BlockSign || block instanceof BlockSkull
            || tile != null && tile.canRenderBreaking();
    }

    /** Blocks also change the look of their neighbors, so this includes one block around the given ones. */
    void blocksChanged(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        if (!CoreManager.isShipyard(minX >> 4, minZ >> 4)) return;
        for (int x = minX - 1 >> 4; x <= maxX + 1 >> 4; x++) {
            for (int z = minZ - 1 >> 4; z <= maxZ + 1 >> 4; z++) {
                Section[] sections = chunks.get(ChunkPos.asLong(x, z));
                if (sections == null) continue;
                for (int y = Math.max(0, minY - 1 >> 4); y <= Math.min(15, maxY + 1 >> 4); y++) sections[y].dirty = true;
            }
        }
    }

    public void drawLayer(BlockRenderLayer layer, Entity camera, double partialTicks) {
        double camX = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partialTicks;
        double camY = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partialTicks;
        double camZ = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partialTicks;
        if (layer == BlockRenderLayer.SOLID) prepareFrame(camera.world, camX, camY, camZ);
        if (visible.isEmpty()) return;

        Minecraft mc = Minecraft.getMinecraft();
        mc.entityRenderer.enableLightmap();
        GlStateManager.color(1, 1, 1, 1);
        boolean started = false;
        for (ClientShip ship : visible) {
            List<Section> sections = new ArrayList<>();
            forEachChunk(ship, parts -> {
                for (Section section : parts) if (section.layers[layer.ordinal()] != null) sections.add(section);
            });
            // The farthest first, because glass and water hide what is drawn after them
            if (layer == BlockRenderLayer.TRANSLUCENT) {
                sections.sort(java.util.Comparator.comparingDouble(section -> -Ships.transform(Ships.shipToWorld(ship), new Vec3d(section.origin).add(8, 8, 8)).squareDistanceTo(camX, camY, camZ)));
            }
            // An addon's drawing expects the usual state
            boolean heard = !ShipApi.drawListeners().isEmpty();
            if (heard && started) disableArrays();
            if (heard) started = false;
            for (ShipDrawListener listener : ShipApi.drawListeners()) listener.before(ship, layer);
            for (Section section : sections) {
                if (!started) enableArrays();
                started = true;
                GlStateManager.pushMatrix();
                moveToShip(ship, section.origin, camX, camY, camZ);
                VertexBuffer buffer = section.layers[layer.ordinal()];
                buffer.bindBuffer();
                GlStateManager.glVertexPointer(3, GL11.GL_FLOAT, 28, 0);
                GlStateManager.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, 28, 12);
                GlStateManager.glTexCoordPointer(2, GL11.GL_FLOAT, 28, 16);
                OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
                GlStateManager.glTexCoordPointer(2, GL11.GL_SHORT, 28, 24);
                OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
                buffer.drawArrays(GL11.GL_QUADS);
                GlStateManager.popMatrix();
                drawn++;
            }
            if (heard && started) disableArrays();
            if (heard) started = false;
            for (ShipDrawListener listener : ShipApi.drawListeners()) listener.after(ship, layer);
        }
        if (started) disableArrays();
        mc.entityRenderer.disableLightmap();
    }

    /** Chests, signs and other blocks that draw themselves, and item frames and paintings. */
    public void drawTileEntities(Entity camera, float partialTicks) {
        if (visible.isEmpty()) return;
        double camX = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partialTicks;
        double camY = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partialTicks;
        double camZ = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partialTicks;
        int pass = MinecraftForgeClient.getRenderPass();
        TileEntityRendererDispatcher dispatcher = TileEntityRendererDispatcher.instance;
        World world = camera.world;
        Minecraft mc = Minecraft.getMinecraft();
        // The game has just drawn its own, and leaves these set in a way that makes chests see-through
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        mc.entityRenderer.enableLightmap();
        for (ClientShip ship : visible) {
            forEachChunk(ship, parts -> {
                Chunk chunk = world.getChunk(parts[0].origin);
                if (!chunk.getTileEntityMap().isEmpty()) for (TileEntity tile : new ArrayList<>(chunk.getTileEntityMap().values())) {
                    if (tile.isInvalid() || !tile.shouldRenderInPass(pass) || dispatcher.getRenderer(tile) == null) continue;
                    BlockPos pos = tile.getPos();
                    Vec3d at = Ships.transform(Ships.shipToWorld(ship), new Vec3d(pos).add(0.5, 0.5, 0.5));
                    if (at.squareDistanceTo(camX, camY, camZ) > tile.getMaxRenderDistanceSquared()) continue;
                    if (pass == 0) GlStateManager.disableBlend(); else GlStateManager.enableBlend();
                    GlStateManager.enableCull();
                    RenderHelper.enableStandardItemLighting();
                    GlStateManager.pushMatrix();
                    moveToShip(ship, pos, camX, camY, camZ);
                    int light = world.getCombinedLight(pos, 0);
                    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 0xFFFF, light >>> 16);
                    GlStateManager.color(1, 1, 1, 1);
                    boolean batched = tile.hasFastRenderer();
                    if (batched) dispatcher.preDrawBatch();
                    dispatcher.render(tile, 0, 0, 0, partialTicks);
                    if (batched) dispatcher.drawBatch(pass);
                    if (pass == 0) for (Crack crack : cracks.values()) {
                        if (crack.pos.equals(pos) && drawsOwnCracks(world, pos, world.getBlockState(pos))) drawCrackedTile(dispatcher, tile, partialTicks, crack.stage);
                    }
                    GlStateManager.popMatrix();
                }
                for (ClassInheritanceMultiMap<Entity> list : chunk.getEntityLists()) if (!list.isEmpty()) for (Entity entity : new ArrayList<>(list)) {
                    if (entity.isDead || !entity.shouldRenderInPass(pass)) continue;
                    BlockPos pos = new BlockPos(entity);
                    Vec3d at = Ships.transform(Ships.shipToWorld(ship), entity.getPositionVector());
                    if (!entity.isInRangeToRenderDist(at.squareDistanceTo(camX, camY, camZ))) continue;
                    if (pass == 0) GlStateManager.disableBlend(); else GlStateManager.enableBlend();
                    RenderHelper.enableStandardItemLighting();
                    GlStateManager.pushMatrix();
                    moveToShip(ship, pos, camX, camY, camZ);
                    int light = entity.getBrightnessForRender();
                    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 0xFFFF, light >>> 16);
                    GlStateManager.color(1, 1, 1, 1);
                    ShipDraw.setTurned(ship.getRenderTransform().getShipToWorldRotation());
                    // Unlike item frames, minecarts move
                    mc.getRenderManager().renderEntity(entity, between(entity.lastTickPosX, entity.posX, partialTicks) - pos.getX(),
                        between(entity.lastTickPosY, entity.posY, partialTicks) - pos.getY(), between(entity.lastTickPosZ, entity.posZ, partialTicks) - pos.getZ(),
                        (float) between(entity.prevRotationYaw, entity.rotationYaw, partialTicks), partialTicks, false);
                    ShipDraw.setTurned(null);
                    GlStateManager.popMatrix();
                }
            });
        }
        if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
        if (cull) GlStateManager.enableCull(); else GlStateManager.disableCull();
        mc.entityRenderer.disableLightmap();
    }

    private static double between(double before, double now, float partialTicks) { return before + (now - before) * partialTicks; }

    private static void drawCrackedTile(TileEntityRendererDispatcher dispatcher, TileEntity tile, float partialTicks, int stage) {
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.DST_COLOR, GlStateManager.DestFactor.SRC_COLOR,
            GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.enableBlend();
        GlStateManager.color(1, 1, 1, 0.5F);
        GlStateManager.doPolygonOffset(-3, -3);
        GlStateManager.enablePolygonOffset();
        dispatcher.render(tile, 0, 0, 0, partialTicks, stage, 1);
        GlStateManager.doPolygonOffset(0, 0);
        GlStateManager.disablePolygonOffset();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
            GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
    }

    /** The outline around the block the player looks at. Returns false if that block is not on a ship. */
    public boolean drawOutline(Entity camera, BlockPos pos, float partialTicks) {
        World world = camera.world;
        Ship ship = Ships.owning(world, pos);
        if (!(ship instanceof ClientShip)) return false;
        IBlockState state = world.getBlockState(pos);
        if (state.getMaterial() == Material.AIR) return true;
        double camX = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partialTicks;
        double camY = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partialTicks;
        double camZ = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partialTicks;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
            GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.glLineWidth(2);
        GlStateManager.disableTexture2D();
        GlStateManager.depthMask(false);
        GlStateManager.pushMatrix();
        moveToShip((ClientShip) ship, pos, camX, camY, camZ);
        RenderGlobal.drawSelectionBoundingBox(state.getSelectedBoundingBox(world, pos)
            .offset(-pos.getX(), -pos.getY(), -pos.getZ()).grow(0.002), 0, 0, 0, 0.4F);
        GlStateManager.popMatrix();
        GlStateManager.depthMask(true);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        return true;
    }

    private void prepareFrame(World world, double camX, double camY, double camZ) {
        drawn = 0;
        visible.clear();
        String dimension = ShipServer.dimensionId(world);
        Frustum frustum = new Frustum();
        frustum.setPosition(camX, camY, camZ);
        for (ClientShip ship : ShipClient.loadedShips()) {
            if (!ship.getChunkClaimDimension().equals(dimension)) continue;
            AABBdc box = ship.getRenderAABB();
            // One block of room for things that stick out, such as an open chest
            if (frustum.isBoundingBoxInFrustum(new AxisAlignedBB(
                box.minX() - 1, box.minY() - 1, box.minZ() - 1, box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1))) visible.add(ship);
        }
        long start = System.nanoTime();
        for (ClientShip ship : visible) {
            forEachChunk(ship, parts -> {
                for (Section section : parts) {
                    if (section.dirty && (System.nanoTime() - start < BUILD_NANOS)) build(world, section);
                }
            });
        }
    }

    private interface ChunkUser { void accept(Section[] parts); }

    private void forEachChunk(ClientShip ship, ChunkUser user) {
        ship.getActiveChunksSet().forEach((x, z) -> {
            Section[] parts = chunks.get(ChunkPos.asLong(x, z));
            if (parts != null) user.accept(parts);
        });
    }

    private void build(World world, Section section) {
        section.dirty = false;
        section.delete();
        BlockPos from = section.origin;
        if (world.getChunk(from).getBlockStorageArray()[from.getY() >> 4] == Chunk.NULL_BLOCK_STORAGE) return;
        BlockPos to = from.add(15, 15, 15);
        ChunkCache blocks = new ChunkCache(world, from.add(-1, -1, -1), to.add(1, 1, 1), 1);
        BlockRendererDispatcher dispatcher = Minecraft.getMinecraft().getBlockRendererDispatcher();
        for (BlockRenderLayer layer : LAYERS) {
            ForgeHooksClient.setRenderLayer(layer);
            builder.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
            builder.setTranslation(-from.getX(), -from.getY(), -from.getZ());
            for (BlockPos pos : BlockPos.getAllInBoxMutable(from, to)) {
                IBlockState state = blocks.getBlockState(pos);
                if (state.getRenderType() != EnumBlockRenderType.INVISIBLE && state.getBlock().canRenderInLayer(state, layer)) {
                    dispatcher.renderBlock(state, pos, blocks, builder);
                }
            }
            builder.setTranslation(0, 0, 0);
            builder.finishDrawing();
            if (builder.getVertexCount() > 0) {
                VertexBuffer buffer = new VertexBuffer(DefaultVertexFormats.BLOCK);
                buffer.bufferData(builder.getByteBuffer());
                section.layers[layer.ordinal()] = buffer;
            }
            builder.reset();
        }
        ForgeHooksClient.setRenderLayer(null);
    }

    /** From here on, 0 0 0 is the given ship block. Uses doubles, because ship blocks are too far away for floats. */
    private void moveToShip(ClientShip ship, BlockPos origin, double camX, double camY, double camZ) {
        Matrix4d matrix = new Matrix4d().translate(-camX, -camY, -camZ)
            .mul(ship.getRenderTransform().getShipToWorld())
            .translate(origin.getX(), origin.getY(), origin.getZ());
        matrixBuffer.clear();
        new Matrix4f(matrix).get(matrixBuffer);
        matrixBuffer.rewind();
        GlStateManager.multMatrix(matrixBuffer);
    }

    private static void enableArrays() {
        GlStateManager.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GlStateManager.glEnableClientState(GL11.GL_COLOR_ARRAY);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    private static void disableArrays() {
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        GlStateManager.glDisableClientState(GL11.GL_COLOR_ARRAY);
        GlStateManager.glDisableClientState(GL11.GL_VERTEX_ARRAY);
        GlStateManager.resetColor();
    }
}
