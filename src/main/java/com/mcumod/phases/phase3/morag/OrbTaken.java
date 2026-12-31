package com.mcumod.phases.phase3.morag;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Somebody has just taken the Orb out of its place on Morag, on the server: it is already on them. Not called for whoever only finds the
 * empty orb, because the stone is somewhere else in the world.
 */
@FunctionalInterface
public interface OrbTaken {

	Event<OrbTaken> EVENT = EventFactory.createArrayBacked(OrbTaken.class, all -> (level, player, stand) -> {
		for (OrbTaken one : all) one.taken(level, player, stand);
	});

	void taken(ServerLevel level, ServerPlayer player, BlockPos stand);
}
