package io.github.raulmontero45.vs2port.core;

import io.netty.buffer.ByteBuf;
import java.nio.file.Path;
import java.util.function.Supplier;
import org.valkyrienskies.core.api.world.ShipWorld;
import org.valkyrienskies.core.internal.hooks.VsiCoreHooksOut;
import org.valkyrienskies.core.internal.hooks.VsiPlayState;
import org.valkyrienskies.core.internal.world.VsiPlayer;

/**
 * What vs-core asks of the game it runs in. Contains no Minecraft code, so it also works in core-check.
 * The connectivity, drag and lift values are plain defaults until the port has a config file.
 */
public class CoreHooks implements VsiCoreHooksOut {

    private final boolean physicalClient;
    private final Path configDir;
    private final Supplier<ShipWorld> serverWorld;

    private boolean connectivity;
    private boolean worldConnectivity;
    private boolean edgeConnectivity;
    private boolean cornerConnectivity;
    private boolean splitting;
    private boolean drag = true;
    private boolean lift = true;
    private double dragCoefficient = 0.5;
    private double dragMultiplier = 1.0;
    private double liftMultiplier = 1.0;

    public CoreHooks(boolean physicalClient, Path configDir, Supplier<ShipWorld> serverWorld) {
        this.physicalClient = physicalClient;
        this.configDir = configDir;
        this.serverWorld = serverWorld;
    }

    @Override public boolean isPhysicalClient() { return physicalClient; }
    @Override public Path getConfigDir() { return configDir; }
    @Override public VsiPlayState getPlayState() { return VsiPlayState.SERVERSIDE; }
    @Override public ShipWorld getCurrentShipServerWorld() { return serverWorld.get(); }

    @Override
    public ShipWorld getCurrentShipClientWorld() {
        throw new UnsupportedOperationException("Client ships are not ported yet (milestone 3)");
    }

    @Override public boolean getEnableConnectivity() { return connectivity; }
    @Override public void setEnableConnectivity(boolean v) { connectivity = v; }
    @Override public boolean getEnableWorldConnectivity() { return worldConnectivity; }
    @Override public void setEnableWorldConnectivity(boolean v) { worldConnectivity = v; }
    @Override public boolean getEnableBlockEdgeConnectivity() { return edgeConnectivity; }
    @Override public void setEnableBlockEdgeConnectivity(boolean v) { edgeConnectivity = v; }
    @Override public boolean getEnableBlockCornerConnectivity() { return cornerConnectivity; }
    @Override public void setEnableBlockCornerConnectivity(boolean v) { cornerConnectivity = v; }
    @Override public boolean getEnableSplitting() { return splitting; }
    @Override public void setEnableSplitting(boolean v) { splitting = v; }
    @Override public boolean getEnableDrag() { return drag; }
    @Override public void setEnableDrag(boolean v) { drag = v; }
    @Override public boolean getEnableLift() { return lift; }
    @Override public void setEnableLift(boolean v) { lift = v; }
    @Override public double getDragCoefficient() { return dragCoefficient; }
    @Override public void setDragCoefficient(double v) { dragCoefficient = v; }
    @Override public double getDragMultiplier() { return dragMultiplier; }
    @Override public void setDragMultiplier(double v) { dragMultiplier = v; }
    @Override public double getLiftMultiplier() { return liftMultiplier; }
    @Override public void setLiftMultiplier(double v) { liftMultiplier = v; }

    /** Networking arrives with milestone 3; until then packets have nowhere to go. */
    @Override public void sendToServer(ByteBuf buf) { }
    @Override public void sendToClient(ByteBuf buf, VsiPlayer player) { }
}
