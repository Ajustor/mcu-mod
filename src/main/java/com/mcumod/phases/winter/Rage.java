package com.mcumod.phases.winter;

import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** What builds up in them with every blow, given or taken: they strike harder and are easier to hurt. It never decides for them. */
public final class Rage {

	public static final ResourceType GAUGE = ResourceType.register(new ResourceType("winter_rage", WinterRules.FULL, 0f, false, false));
	private static final int PERIOD = 5;
	/** When each of them last gave or took a blow. */
	private static final Map<UUID, Long> LAST = new HashMap<>();

	private Rage() {
	}

	/** From 0 to 1. On their own game too. */
	public static float share(Player player) {
		if (!HeroPowers.has(player, Serum.WINTER)) return 0;
		ResourcePool pool = player.getAttached(McuAttachments.RESOURCES);
		return pool == null || !pool.isEnabled(GAUGE) ? 0 : pool.ratio(GAUGE);
	}

	static void rises(ServerPlayer player, float by) {
		if (!HeroPowers.has(player, Serum.WINTER)) return;
		stir(player);
		set(player, WinterRules.rises(share(player) * WinterRules.FULL, by));
	}

	static void clear() {
		LAST.clear();
	}

	/** Something happens to them: it does not fall for a while. */
	public static void stir(ServerPlayer player) {
		LAST.put(player.getUUID(), player.level().getGameTime());
	}

	private static void set(ServerPlayer player, float value) {
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (pool.isEnabled(GAUGE) && pool.get(GAUGE) == value) return;
		player.setAttached(McuAttachments.RESOURCES, pool.setEnabled(GAUGE, true).with(GAUGE, value));
	}

	static void tick(ServerPlayer player) {
		if (player.tickCount % PERIOD != 0) return;
		if (!HeroPowers.has(player, Serum.WINTER)) {
			forget(player);
			return;
		}
		float gauge = share(player) * WinterRules.FULL;
		long calm = player.level().getGameTime() - LAST.getOrDefault(player.getUUID(), 0L);
		boolean slowly = HeroPowers.rank(player, WinterPath.FURY) > 0;
		for (int i = 0; i < PERIOD; i++) gauge = WinterRules.falls(gauge, calm, slowly);
		set(player, gauge);
	}

	static void forget(ServerPlayer player) {
		LAST.remove(player.getUUID());
		ResourcePool pool = player.getAttached(McuAttachments.RESOURCES);
		if (pool != null && pool.isEnabled(GAUGE)) player.setAttached(McuAttachments.RESOURCES, pool.with(GAUGE, 0).setEnabled(GAUGE, false));
	}
}
