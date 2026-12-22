package com.mcumod.core.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;

/** Cancels fall damage after a leap or dash, and permanently for whoever matches a rule (Hulk, Mjolnir in hand). */
public final class FallGuard {

	private static final Map<UUID, Long> UNTIL = new ConcurrentHashMap<>();
	private static final List<Predicate<ServerPlayer>> RULES = new ArrayList<>();

	private FallGuard() {
	}

	public static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(source.is(DamageTypeTags.IS_FALL) && entity instanceof ServerPlayer player && isProtected(player)));
	}

	public static void always(Predicate<ServerPlayer> rule) {
		RULES.add(rule);
	}

	public static void protect(ServerPlayer player, int ticks) {
		UNTIL.put(player.getUUID(), player.level().getGameTime() + ticks);
	}

	private static boolean isProtected(ServerPlayer player) {
		Long until = UNTIL.get(player.getUUID());
		if (until != null) {
			if (player.level().getGameTime() <= until) return true;
			UNTIL.remove(player.getUUID());
		}
		return RULES.stream().anyMatch(r -> r.test(player));
	}
}
