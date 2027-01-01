package com.mcumod.phases.phase1.ability;

import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase3.ability.NanoSuit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * The sprint key held in the air: the longer, the faster, and the faster, the more it costs. For whoever flies by a power of ours, with a suit or
 * otherwise. The push builds up the same way in the game of whoever flies, which moves them, and on the server, which makes them pay and knows how
 * fast they may go.
 */
public final class FlightBoost {

	/** Ticks to the full push, and back. */
	static final int BUILDS = 60, FADES = 15;
	/** How many times as fast as a sprint at the most: thrusters, those of a synthetic body and a star too, and everything else. */
	static final float SUIT = 2.5f, OTHERS = 1.8f, NANITES = 3f;
	/** Blocks a tick no suit goes beyond, and what the quickest ones keep of their lead: the land has to follow. */
	private static final double LIMIT = 3.2, LEAD = 0.4;
	/** The same once nanites made bigger thrusters: nothing goes as fast. */
	private static final double NANITES_LIMIT = 4.1;
	private static final float HUNGER = 2.5f;
	/** From this push on, they do. */
	private static final float SHOWS = 0.1f;
	/** What endurance and mana feel of it: there is much less of them. */
	private static final float SPARED = 0.25f;
	/** Share of the gauge it never touches, and what there has to be to push again: nobody falls out of the sky for having hurried. */
	private static final float KEPT = 0.15f, AGAIN = 0.25f;
	/** The game of whoever flies is a little ahead of the server. */
	private static final float AHEAD = 0.35f;

	private static final Set<UUID> HELD = new HashSet<>();
	private static final Map<UUID, Float> PUSH = new HashMap<>();
	/** In one's own game. */
	private static float own;

	private FlightBoost() {
	}

	static void register() {
		ServerTickEvents.START_SERVER_TICK.register(server -> {
			if (HELD.isEmpty() && PUSH.isEmpty()) return;
			HELD.removeIf(id -> server.getPlayerList().getPlayer(id) == null);
			PUSH.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				float push = next(push(player), HELD.contains(player.getUUID()) && canPush(player));
				if (push > 0) PUSH.put(player.getUUID(), push);
				else PUSH.remove(player.getUUID());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			HELD.clear();
			PUSH.clear();
		});
	}

	/** They have just pressed the key, or let go of it. */
	public static void hold(ServerPlayer player, boolean held) {
		if (held) HELD.add(player.getUUID());
		else HELD.remove(player.getUUID());
	}

	/** Theirs is down: whatever carries them. */
	public static boolean isHeld(ServerPlayer player) {
		return HELD.contains(player.getUUID());
	}

	/** Every tick of one's own game. */
	public static void own(Player player, boolean held) {
		own = player == null ? 0 : next(own, held && canPush(player));
	}

	/** From 0 to 1, of whoever plays here or of anybody on the server. */
	public static float push(Player player) {
		return player instanceof ServerPlayer ? PUSH.getOrDefault(player.getUUID(), 0f) : player.isLocalPlayer() ? own : 0;
	}

	private static boolean canPush(Player player) {
		return player.isSprinting() && player.getAbilities().flying && !player.onGround() && !player.isPassenger() && !player.isSpectator() && HoverFlight.isReady(player) && !HoverFlight.isSpent(player);
	}

	/** Anybody's flight is being pushed, as everybody sees it. */
	public static boolean isPushing(Player player) {
		return player instanceof ServerPlayer || player.isLocalPlayer() ? push(player) > SHOWS : HoverFlight.isPushed(player);
	}

	/** Nanites turn the boots and the back of whoever pushes into bigger thrusters, if they are there to do it. */
	public static boolean isReshaped(Player player) {
		return isPushing(player) && HoverFlight.isSuit(player) && NanoSuit.reshapes(player);
	}

	private static float factor(Player player, float push) {
		boolean suit = HoverFlight.isSuit(player);
		return factor(push, player.getAbilities().getFlyingSpeed(), suit || SyntheticBody.is(player) || com.mcumod.phases.cosmic.CosmicPath.isReady(player), suit && NanoSuit.reshapes(player));
	}

	static float next(float push, boolean held) {
		return Mth.clamp(held ? push + 1f / BUILDS : push - 1f / FADES, 0, 1);
	}

	/** By how much their flight is faster now. */
	public static float factor(Player player) {
		return factor(player, push(player));
	}

	static float factor(float push, float flyingSpeed, boolean suit) {
		return factor(push, flyingSpeed, suit, false);
	}

	static float factor(float push, float flyingSpeed, boolean suit, boolean nanites) {
		double full = HoverFlight.full(flyingSpeed), most = suit ? Math.max(1, Math.min(nanites ? NANITES : SUIT, ((nanites ? NANITES_LIMIT : LIMIT) + LEAD * full) / full)) : OTHERS;
		// Softly at first.
		return (float) (1 + (most - 1) * push * push * (3 - 2 * push));
	}

	/** For the server: what they may be at in their own game. */
	static float reach(ServerPlayer player) {
		float push = push(player);
		return push == 0 && !HELD.contains(player.getUUID()) ? 1 : factor(player, Math.min(1, push + AHEAD));
	}

	/** How many times more a tick in the air costs. */
	static float cost(ServerPlayer player, boolean suit) {
		boolean nanites = suit && NanoSuit.reshapes(player);
		float push = push(player), cost = cost(factor(player, push), suit);
		return nanites ? cost * hunger(push) : cost;
	}

	/** How many times more the big thrusters of nanites burn: their reactor would hardly feel it otherwise. */
	public static float hunger(float push) {
		return 1 + HUNGER * push;
	}

	/** Twice as fast, four times as dear. */
	static float cost(float factor, boolean suit) {
		return suit ? factor * factor : 1 + SPARED * (factor * factor - 1);
	}

	/** Whether there is too little left for it. @param already there was too little a moment ago */
	static boolean isSpent(ResourcePool pool, ResourceType resource, boolean already) {
		return resource != null && pool.ratio(resource) < (already ? AGAIN : KEPT);
	}
}
