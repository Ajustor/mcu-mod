package com.mcumod.core.alert;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;

/**
 * Something big that happens to a place: announced, then played out in front of everybody (an army through a hole in the sky...).
 * None exists yet; this is what one will have to say. Whoever runs them sends {@link #alert} with {@link Alerts} before
 * {@link #start}, then calls {@link #tick} until it says it is over. An event leaves what players built alone unless a game
 * rule allows it.
 */
public interface WorldEvent {

	Identifier id();

	/** What everybody around is told. */
	Alert alert(ServerLevel level, BlockPos at);

	/** Ticks between the alert and the start: time to get ready, or away. */
	int notice();

	boolean canStart(ServerLevel level, BlockPos at);

	void start(ServerLevel level, BlockPos at);

	/** @return false once it is over */
	boolean tick(ServerLevel level);

	/** Over, or cut short: nothing of it may be left behind. */
	void stop(ServerLevel level);
}
