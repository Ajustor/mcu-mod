package com.mcumod.phases.rival;

import com.mcumod.McuMod;
import com.mcumod.core.McuConfig;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.contract.Sites;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Mission;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.entity.StoryBoss;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** When a rival comes back, for whom, and what is remembered of it. */
public final class Rivals {

	/** By the id of each. */
	public static final AttachmentType<Map<String, Rivalry>> PAST = AttachmentRegistry.create(McuMod.id("rivals"), b -> b.persistent(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING, Rivalry.CODEC)).copyOnDeath());
	private static final int PERIOD = 40;
	/** Nobody else may be fighting them that near; those who sleep in their halls are left to it. */
	private static final double CROWD = 96;
	private static final int EXPERIENCE = 160;

	/** Those who have just been warned, by whom, and when he comes; and nobody before then. By the clock of the overworld. */
	private record Coming(RivalKind kind, long at) {
	}

	private static final Map<UUID, Coming> WARNED = new HashMap<>();
	private static final Map<UUID, Long> NEXT = new HashMap<>();

	private Rivals() {
	}

	static void clear() {
		WARNED.clear();
		NEXT.clear();
	}

	public static Rivalry past(ServerPlayer player, RivalKind kind) {
		return player.getAttachedOrElse(PAST, Map.of()).getOrDefault(kind.id(), Rivalry.NEW);
	}

	/** The same, at the meeting their story is at, whatever an operator has called up since. */
	private static Rivalry coming(ServerPlayer player, RivalKind kind) {
		Rivalry past = past(player, kind);
		return seeks(player, kind.met()) ? past.at(RivalRules.FIRST) : seeks(player, kind.again()) ? past.at(RivalRules.SECOND) : seeks(player, kind.beaten()) ? past.at(RivalRules.DUEL) : past;
	}

	static void remember(ServerPlayer player, RivalKind kind, Rivalry after) {
		Map<String, Rivalry> all = new HashMap<>(player.getAttachedOrElse(PAST, Map.of()));
		all.put(kind.id(), after);
		player.setAttached(PAST, Map.copyOf(all));
	}

	private static long now(ServerPlayer player) {
		return player.level().getServer().overworld().getGameTime();
	}

	/** He has nothing better to do than come to that one. For the tests. */
	public static void soon(ServerPlayer player) {
		NEXT.remove(player.getUUID());
	}

	static void tick(MinecraftServer server) {
		if (!McuConfig.rivals()) {
			WARNED.clear();
			return;
		}
		for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
			Coming coming = WARNED.get(player.getUUID());
			long now = now(player);
			if (coming != null) {
				if (now < coming.at) continue;
				WARNED.remove(player.getUUID());
				boolean came = mayCome(player) && come(player, coming.kind) != null;
				NEXT.put(player.getUUID(), now + (came ? RivalRules.AGAIN : RivalRules.NO_ROOM));
				continue;
			}
			if ((server.getTickCount() + player.getId()) % PERIOD != 0 || now < NEXT.getOrDefault(player.getUUID(), 0L) || !Stories.takesPart(player) || player.isCreative()) continue;
			RivalKind kind = due(player, now);
			if (kind != null && mayCome(player)) warn(player, kind, now);
		}
	}

	/** Who has something to settle with them here and now, or null. */
	static RivalKind due(ServerPlayer player, long now) {
		RivalKind revenge = null;
		for (RivalKind kind : RivalKind.values()) {
			if (!HeroPowers.has(player, kind.path())) continue;
			if (seeks(player, kind.met()) || seeks(player, kind.again()) || seeks(player, kind.beaten()) && isAtLair(player, kind)) return kind;
			if (revenge == null && past(player, kind).isDueForRevenge(now)) revenge = kind;
		}
		return revenge;
	}

	private static boolean seeks(ServerPlayer player, String deed) {
		return Stories.seeks(player, Goal.deed(Goal.Kind.USE, deed));
	}

	private static boolean isAtLair(ServerPlayer player, RivalKind kind) {
		StoryProgress.Place place = Stories.progress(player).places().get(kind.lair());
		return place != null && Math.hypot(place.x() - player.getX(), place.z() - player.getZ()) < RivalRules.LAIR;
	}

	/** Never at somebody's home, nor in the middle of something else; and only under the sky. */
	private static boolean mayCome(ServerPlayer player) {
		ServerLevel level = player.level();
		return Universes.is(level, Level.OVERWORLD) && level.getDifficulty() != Difficulty.PEACEFUL && Stories.takesPart(player) && level.canSeeSky(player.blockPosition().above())
				&& level.getEntitiesOfClass(StoryBoss.class, player.getBoundingBox().inflate(CROWD), boss -> boss instanceof Rival || boss.hasFightBar() && boss.getTarget() != null).isEmpty()
				&& Sites.isClear(level, player.getX(), player.getZ());
	}

	private static void warn(ServerPlayer player, RivalKind kind, long now) {
		WARNED.put(player.getUUID(), new Coming(kind, now + RivalRules.WARNS));
		String key = "alert.mcu." + kind.id();
		Alerts.around(player.level(), player.position(), 30, new Alert(Component.translatable(key), Component.translatable(key + ".text"), Alert.HOSTILE, SoundEvents.BELL_RESONATE, RivalRules.WARNS));
	}

	/** Out of their sight, and right on them. Null when there is no room. */
	public static Rival come(ServerPlayer player, RivalKind kind) {
		ServerLevel level = player.level();
		Vec3 at = Ambush.place(player, 9, 16, false);
		Rival one = at == null ? null : kind.type().create(level, EntitySpawnReason.EVENT);
		if (one == null) return null;
		Ambush.facing(one, at, player.position());
		one.comesFor(player, coming(player, kind), HeroPowers.progress(player).level(kind.path()));
		one.setHomeTo(player.blockPosition(), 30);
		if (!level.addFreshEntity(one)) return null;
		one.awaken();
		say(player, one, "comes." + Math.min(one.meeting(), RivalRules.REVENGE));
		return one;
	}

	private static void say(ServerPlayer player, Rival one, String what) {
		Stories.hear(player, one.getDisplayName(), "story.mcu." + one.kind().id() + "." + what);
	}

	// ------------------------------------------------------------------------------------------------ what becomes of it

	static void fled(ServerPlayer player, Rival one, Map<String, Float> taken) {
		Rivalry past = past(player, one.kind()).at(one.meeting());
		say(player, one, "flees." + past.meeting());
		remember(player, one.kind(), past.fled(taken));
		NEXT.put(player.getUUID(), now(player) + RivalRules.NO_ROOM);
		Stories.used(player, past.meeting() == RivalRules.FIRST ? one.kind().met() : one.kind().again());
	}

	static void beaten(ServerPlayer player, Rival one, Map<String, Float> taken) {
		Rivalry past = past(player, one.kind()).at(one.meeting());
		say(player, one, "beaten");
		remember(player, one.kind(), past.beaten(taken, now(player)));
		if (past.meeting() < RivalRules.REVENGE) {
			Stories.used(player, one.kind().beaten());
			return;
		}
		// A revenge: no story any more, but worth the trouble.
		Stories.reward(player, List.of(new Mission.Reward(BuiltInRegistries.ITEM.getKey(Phase1Items.VIBRANIUM_INGOT).toString(), 2 + past.revenges() / 2), new Mission.Reward("minecraft:golden_apple", 2)), EXPERIENCE);
	}

	/** For operators: as if they had never met. */
	static void forget(ServerPlayer player) {
		player.removeAttached(PAST);
		NEXT.remove(player.getUUID());
		WARNED.remove(player.getUUID());
	}
}
