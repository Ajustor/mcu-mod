package com.mcumod.core.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;

/** Cancels fall damage after a leap or dash, and permanently for whoever matches a rule (Hulk, Mjolnir in hand). */
public final class FallGuard {

	private static final Map<UUID, Long> UNTIL = new ConcurrentHashMap<>();
	private static final Set<UUID> FALLING = ConcurrentHashMap.newKeySet();
	private static final Set<UUID> SPARED = ConcurrentHashMap.newKeySet();
	private static final List<Predicate<ServerPlayer>> RULES = new ArrayList<>();

	private FallGuard() {
	}

	public static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(source.is(DamageTypeTags.IS_FALL) && entity instanceof ServerPlayer player && isProtected(player)));
		// The ground may be known a tick before the fall is counted: it is over once there is nothing left to count.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			FALLING.removeIf(id -> {
				ServerPlayer player = server.getPlayerList().getPlayer(id);
				return player == null || !player.isAlive() || player.onGround() && player.fallDistance <= 0 || player.isInWater() || player.onClimbable() || player.isPassenger() || player.getAbilities().flying;
			});
			SPARED.retainAll(FALLING);
		});
		// The next world may be younger: its clock would take what is left of this one for hours.
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			UNTIL.clear();
			FALLING.clear();
			SPARED.clear();
		});
	}

	public static void always(Predicate<ServerPlayer> rule) {
		RULES.add(rule);
	}

	public static void protect(ServerPlayer player, int ticks) {
		UNTIL.put(player.getUUID(), player.level().getGameTime() + ticks);
	}

	/** For this fall, however long, and no other: for whoever was let go of by what or who carried them. */
	public static void untilLanding(ServerPlayer player) {
		FALLING.add(player.getUUID());
		SPARED.add(player.getUUID());
	}

	/** They no longer fly, and nothing more: what they still have on them protects them, or the ground hurts. */
	public static void falls(ServerPlayer player) {
		FALLING.add(player.getUUID());
	}

	/** Still in the air since {@link #untilLanding} or {@link #falls}. */
	public static boolean isFalling(ServerPlayer player) {
		return FALLING.contains(player.getUUID());
	}

	/** The fall that ends now costs them nothing. */
	public static boolean isProtected(ServerPlayer player) {
		if (SPARED.contains(player.getUUID())) return true;
		Long until = UNTIL.get(player.getUUID());
		if (until != null) {
			if (player.level().getGameTime() <= until) return true;
			UNTIL.remove(player.getUUID());
		}
		return RULES.stream().anyMatch(r -> r.test(player));
	}
}
