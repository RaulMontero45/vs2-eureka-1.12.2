package io.github.raulmontero45.vs2port;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;

/** /vs2test drops an invisible one-block ship in an imaginary dimension and reports what the physics did. */
public class DropTestCommand extends CommandBase {

    @Override public String getName() { return "vs2test"; }
    @Override public String getUsage(ICommandSender sender) { return "/vs2test"; }
    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        boolean started = CoreManager.startDropTest(
            line -> sender.sendMessage(new TextComponentString("[VS2] " + line)), passed -> { });
        if (!started) throw new CommandException("The physics test is already running");
    }
}
