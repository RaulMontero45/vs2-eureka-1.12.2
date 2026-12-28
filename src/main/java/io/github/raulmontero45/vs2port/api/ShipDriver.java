package io.github.raulmontero45.vs2port.api;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumFacing;

/**
 * What the player who steers a ship wants right now. Like VS2, this mod only passes it on; an addon decides what it does.
 *
 * @param ahead   the direction the player looks in, as seen from the ship's own blocks
 * @param forward 1 forward, -1 back, 0 neither
 * @param left    1 left, -1 right
 * @param up      1 up, -1 down
 * @param cruises how often the player pressed the cruise key since sitting down. When the server hangs, a whole tap can arrive
 *                at once, and then this is the only thing that tells
 */
public record ShipDriver(EntityPlayerMP player, EnumFacing ahead, int forward, int left, int up, boolean sprint, boolean cruise, int cruises) { }
