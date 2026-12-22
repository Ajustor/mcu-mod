package com.mcumod.core.progression;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ServerPlayerCaster;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Experience comes from fighting: damage dealt and kills feed the path whose power was used last (within
 * {@link #MEMORY_TICKS}). Casting gives a token amount, so utility powers progress too. Also breaks channelled
 * abilities when their caster is hurt.
 */
public final class HeroExperience {

	private static final int MEMORY_TICKS = 200;
	private static final Map<UUID, LastPath> LAST = new ConcurrentHashMap<>();

	private record LastPath(String path, long time) {
	}

	private HeroExperience() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (victim instanceof ServerPlayer hurt && taken > 0f) {
				McuCore.PIPELINE.channels().hurt(new ServerPlayerCaster(hurt));
			}
			if (source.getEntity() instanceof ServerPlayer player) reward(player, victim, taken * 0.4f);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (source.getEntity() instanceof ServerPlayer player) reward(player, victim, victim.getMaxHealth() * 0.4f);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			LAST.remove(handler.player.getUUID());
			McuCore.PIPELINE.channels().forget(handler.player.getUUID());
			McuCore.COMBOS.forget(handler.player.getUUID());
		});
	}

	/** Remembers which path the player is fighting with. */
	public static void used(ServerPlayer player, String path) {
		if (path != null) LAST.put(player.getUUID(), new LastPath(path, player.level().getGameTime()));
	}

	private static void reward(ServerPlayer player, LivingEntity victim, float amount) {
		if (victim == player || !(victim instanceof Mob || victim instanceof ServerPlayer)) return;
		LastPath last = LAST.get(player.getUUID());
		if (last == null || player.level().getGameTime() - last.time() > MEMORY_TICKS) return;
		HeroPowers.addXp(player, last.path(), Math.max(1, Math.round(Math.min(amount, 60f))));
	}
}
