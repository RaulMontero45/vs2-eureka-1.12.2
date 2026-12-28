package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.eurekaport.client.EngineScreen;
import io.github.raulmontero45.eurekaport.client.HelmScreen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;

/** Opens the menus. */
public final class EurekaGui implements IGuiHandler {

    static final int HELM = 0;
    static final int ENGINE = 1;

    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (id == HELM && world.getTileEntity(pos) instanceof HelmTile helm) return new HelmMenu(helm);
        if (id == ENGINE && world.getTileEntity(pos) instanceof EngineTile engine) return new EngineMenu(player.inventory, engine);
        return null;
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (id == HELM && world.getTileEntity(pos) instanceof HelmTile helm) return new HelmScreen(new HelmMenu(helm));
        if (id == ENGINE && world.getTileEntity(pos) instanceof EngineTile engine) return new EngineScreen(new EngineMenu(player.inventory, engine));
        return null;
    }
}
