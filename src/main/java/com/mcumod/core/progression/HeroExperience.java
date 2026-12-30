package com.mcumod.core.progression;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.McuAttachments;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/**
 * Experience comes from fighting: damage dealt and kills feed the path whose power was used last (within
 * {@link #MEMORY_TICKS}). Casting gives a token amount, so utility powers progress too. Missions, and fights won again,
 * reward every path of the player: see {@link #share}. Also breaks channelled abilities when their caster is hurt, and knows
 * who is fighting.
 */
public final class HeroExperience {

	private static final int MEMORY_TICKS = 200;
	/** One is fighting for that long after a blow; clients hear of it again at most this often. */
	private static final int FIGHT_TICKS = 200, FIGHT_NEWS = 20;
	/** For winning again against a boss, or through a whole event; and how long before the same one is worth it again. */
	public static final int BOSS = 150, EVENT = 250;
	public static final long DAY = 24000;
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
			if (source.getEntity() instanceof LivingEntity by && by != victim) {
				if (victim instanceof ServerPlayer hurt) fights(hurt);
				if (by instanceof ServerPlayer player) fights(player);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (source.getEntity() instanceof ServerPlayer player) reward(player, victim, victim.getMaxHealth() * 0.4f);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			LAST.remove(handler.player.getUUID());
			McuCore.PIPELINE.channels().forget(handler.player.getUUID());
			McuCore.COMBOS.forget(handler.player.getUUID());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LAST.clear());
	}

	/** Remembers which path the player is fighting with. */
	public static void used(ServerPlayer player, String path) {
		if (path != null) LAST.put(player.getUUID(), new LastPath(path, player.level().getGameTime()));
	}

	private static void fights(ServerPlayer player) {
		long until = player.level().getGameTime() + FIGHT_TICKS;
		if (until - player.getAttachedOrElse(McuAttachments.FIGHTING, 0L) >= FIGHT_NEWS) player.setAttached(McuAttachments.FIGHTING, until);
	}

	/** Gave or took a blow in the last ten seconds. Read by both sides. */
	public static boolean isFighting(Player player) {
		return player.getAttachedOrElse(McuAttachments.FIGHTING, 0L) > player.level().getGameTime();
	}

	/** The path one plays: that of the last power used, however long ago, or else the one with the most experience. Null without any. */
	public static String mainPath(ServerPlayer player) {
		LastPath last = LAST.get(player.getUUID());
		if (last != null && HeroPowers.has(player, last.path())) return last.path();
		HeroProgress progress = HeroPowers.progress(player);
		return HeroPowers.paths(player).stream().max(Comparator.comparingInt((String path) -> progress.xp(path)).thenComparing(Comparator.reverseOrder())).orElse(null);
	}

	/** What was not won by one power: all of it for the path one plays, half for the others. */
	public static void share(ServerPlayer player, int amount) {
		String main = mainPath(player);
		for (String path : HeroPowers.paths(player)) HeroPowers.addXp(player, path, path.equals(main) ? amount : amount / 2);
	}

	/** A boss beaten or an event won. The first time is the business of the story; after that it is worth {@code amount} once a day. */
	public static void won(ServerPlayer player, String what, int amount) {
		Map<String, Long> before = player.getAttachedOrElse(McuAttachments.WINS, Map.of());
		long now = player.level().getServer().overworld().getGameTime();
		Long last = before.get(what);
		if (last != null && now - last < DAY) return;
		Map<String, Long> after = new HashMap<>(before);
		after.put(what, now);
		player.setAttached(McuAttachments.WINS, Map.copyOf(after));
		if (last != null) share(player, amount);
	}

	/** Two dealt that blow together and it was struck in the name of the other one: worth as much to this one. */
	public static void helped(ServerPlayer player, LivingEntity victim, float taken) {
		LastPath last = LAST.get(player.getUUID());
		if (last == null || player.level().getGameTime() - last.time() > MEMORY_TICKS) used(player, mainPath(player));
		if (taken > 0f) reward(player, victim, taken * 0.4f);
		if (taken > 0f && !victim.isAlive()) reward(player, victim, victim.getMaxHealth() * 0.4f);
	}

	private static void reward(ServerPlayer player, LivingEntity victim, float amount) {
		if (victim == player || !(victim instanceof Mob || victim instanceof ServerPlayer)) return;
		LastPath last = LAST.get(player.getUUID());
		if (last == null || player.level().getGameTime() - last.time() > MEMORY_TICKS) return;
		HeroPowers.addXp(player, last.path(), Math.max(1, Math.round(Math.min(amount, 60f))));
	}
}
