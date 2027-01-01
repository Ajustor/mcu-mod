package com.mcumod.phases.phase1.ability;

import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase1.item.Phase1Items;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

/**
 * The weapon flies and Thor holds on: Mjolnir or Stormbreaker in either hand, started like the flight of a suit
 * ({@link HoverFlight}). It costs a little more than what comes back, so about twenty-five seconds on a full gauge.
 */
public final class ThorFlight {

	/** Stamina a tick in the air; half a point comes back meanwhile. */
	public static final float PER_TICK = 0.7f;
	/** Stamina it takes to leave the ground. */
	public static final float TO_START = 10f;

	/** Vision flies on his own, whatever he holds, and never gets tired of it. */
	static final HoverFlight.Source SOURCE = new HoverFlight.Source(
			player -> ThorAbilities.wields(player) && !SyntheticBody.is(player) && new PlayerCaster(player).isUnlocked(ThorAbilities.FLIGHT),
			ResourceType.STAMINA, PER_TICK, TO_START, true);

	/** Ticks Mjolnir gathers speed for as it leaves the ground: three turns with those it slows down in. */
	private static final int SPINS = 24;
	/** Ticks since the last take-off before it turns again: whoever only taps would see nothing else. */
	private static final int SPINS_AGAIN = 60;

	private static final Map<ServerPlayer, Long> LEFT = new WeakHashMap<>();

	private ThorFlight() {
	}

	static void register() {
		HoverFlight.addSource(SOURCE);
		// Out of strength he falls with it in hand, and it still lands him. Without it he is on his own.
		FallGuard.always(player -> FallGuard.isFalling(player) && SOURCE.allowed().test(player));
		FlightBoost.register();
		FlightLead.register();
		ServerTickEvents.END_SERVER_TICK.register(ThorFlight::tick);
	}

	/** The very tick the flight starts. Mjolnir takes a run-up, unless it is already being spun, or still has the strength of it. */
	static void takeOff(ServerPlayer player) {
		long now = player.level().getGameTime();
		Long last = LEFT.put(player, now);
		InteractionHand hand = ThorAbilities.hand(player);
		if (hand == null || !player.getItemInHand(hand).is(Phase1Items.MJOLNIR) || last != null && now - last < SPINS_AGAIN && now >= last) return;
		if (!HammerSpin.isCharged(player, hand)) HammerSpin.show(player, SPINS);
	}

	/** A hand is emptied, and feet are back on the ground, in one tick: neither waits for the next turn of the flight. */
	private static void tick(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!HoverFlight.isPulled(player)) continue;
			boolean wields = ThorAbilities.wields(player);
			if (!wields || player.getAbilities().flying != HoverFlight.isUp(player)) HoverFlight.update(player, 0);
		}
	}
}
