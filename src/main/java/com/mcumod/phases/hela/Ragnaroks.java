package com.mcumod.phases.hela;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.phases.hela.RagnarokRules.Stage;
import com.mcumod.phases.hela.entity.DeadOne;
import com.mcumod.phases.hela.entity.HelaEntities;
import com.mcumod.core.alert.WorldEvent;
import com.mcumod.phases.phase3.asgard.Asgard;
import com.mcumod.phases.phase3.asgard.AsgardPlan;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.world.Garrison;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Starts Ragnarok, in Asgard only and when Heimdall is asked to: it never comes by itself. The one that goes on is a {@link Ragnarok}. */
public final class Ragnaroks {

	/** What the missions call a bridge that held, and Heimdall's words. */
	public static final String HELD = "mcu:ragnarok", HEARD = "mcu:heimdall";
	/** The door of the observatory: what the dead march on. */
	public static final BlockPos GATE = new BlockPos(0, AsgardPlan.GROUND, AsgardPlan.OBSERVATORY_Z - 13);
	private static final Map<ServerLevel, Ragnarok> NOW = new WeakHashMap<>();

	/** What the game says of it. */
	static final WorldEvent EVENT = new WorldEvent() {
		@Override
		public Identifier id() {
			return McuMod.id("ragnarok");
		}

		@Override
		public Alert alert(ServerLevel level, BlockPos at) {
			return new Alert(Component.translatable("alert.mcu.ragnarok"), Component.translatable("alert.mcu.ragnarok.text"), Alert.HOSTILE, SoundEvents.RAID_HORN.value(), 130);
		}

		@Override
		public int notice() {
			return Stage.NOTICE.lasts();
		}

		@Override
		public boolean canStart(ServerLevel level, BlockPos at) {
			return refusal(level) == null;
		}

		@Override
		public void start(ServerLevel level, BlockPos at) {
			Ragnaroks.start(level, null);
		}

		@Override
		public boolean tick(ServerLevel level) {
			Ragnarok now = NOW.get(level);
			return now != null && now.tick();
		}

		@Override
		public void stop(ServerLevel level) {
			Ragnarok now = NOW.get(level);
			if (now != null) now.vanish();
		}
	};

	private Ragnaroks() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> NOW.clear());
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			// The entities are ready, or theirs would be taken for deserters.
			if (NOW.get(level) == null && level.hasAttached(HelaModule.RAGNAROK)) NOW.put(level, new Ragnarok(level, level.getAttached(HelaModule.RAGNAROK)));
			if (NOW.get(level) != null && !EVENT.tick(level)) NOW.remove(level);
		});
	}

	// ------------------------------------------------------------------------------------------------ for everybody

	public static boolean isActive(ServerLevel level) {
		return level.hasAttached(HelaModule.RAGNAROK);
	}

	/** Why there cannot be one now, as a text; null when there can. */
	public static String refusal(ServerLevel level) {
		if (!Asgard.isAsgard(level)) return "message.mcu.ragnarok_elsewhere";
		if (isActive(level)) return "message.mcu.ragnarok_already";
		return level.getDifficulty() == Difficulty.PEACEFUL ? "message.mcu.ragnarok_peaceful" : null;
	}

	/**
	 * Heimdall sounds his horn.
	 *
	 * @param by who asked him; when all who are there held the bridge before, they go straight to the palace
	 * @return false when this is not the time
	 */
	public static boolean start(ServerLevel level, ServerPlayer by) {
		List<ServerPlayer> all = level.players().stream().filter(Stories::takesPart).toList();
		boolean held = by != null && !all.isEmpty() && all.stream().allMatch(p -> p.getAttachedOrElse(HelaModule.BRIDGE_HELD, false) && !needs(p, Goal.Kind.USE, HELD));
		boolean wolf = all.stream().anyMatch(p -> wants(p, Goal.Kind.DEFEAT, "fenris"));
		return start(level, RagnarokRules.first(held, wolf), held ? RagnarokRules.LAST : 1);
	}

	static boolean start(ServerLevel level, Stage first, int wave) {
		if (refusal(level) != null) return false;
		Ragnarok one = new Ragnarok(level, first, wave);
		NOW.put(level, one);
		String key = first == Stage.THRONE ? "alert.mcu.ragnarok_again" : "alert.mcu.ragnarok";
		one.tell(key, Alert.HOSTILE, SoundEvents.RAID_HORN.value(), EVENT.notice() - 60);
		return true;
	}

	/** Everything of it goes away, nobody wins (operators, tests). */
	public static void stop(ServerLevel level) {
		EVENT.stop(level);
	}

	// ------------------------------------------------------------------------------------------------ what stories ask for

	/** Whether one of the missions they can work at now waits for that: those still to come do not call anybody. */
	public static boolean needs(ServerPlayer player, Goal.Kind kind, String target) {
		String deed = Goal.deed(kind, target);
		StoryProgress progress = Stories.progress(player);
		return Stories.of(player.registryAccess()).open(progress).stream().anyMatch(entry -> entry.mission().goals().stream()
				.anyMatch(goal -> goal.deed().equals(deed) && progress.deed(deed) < goal.count()));
	}

	/** By its name, or as the tag of the same name. */
	private static boolean wants(ServerPlayer player, Goal.Kind kind, String name) {
		return needs(player, kind, McuMod.id(name).toString()) || needs(player, kind, "#" + McuMod.id(name));
	}

	/** Whether a mission sends them here now. */
	public static boolean isAwaited(ServerPlayer player) {
		return needs(player, Goal.Kind.USE, HEARD) || needs(player, Goal.Kind.USE, HELD) || wants(player, Goal.Kind.DEFEAT, "hela") || wants(player, Goal.Kind.DEFEAT, "fenris") || wants(player, Goal.Kind.DEFEAT, "hela_dead");
	}

	// ------------------------------------------------------------------------------------------------ the one that goes on

	/** Between the walls of the hall of the palace, where Hela fights. */
	public static boolean isInHall(Entity one) {
		return Math.abs(one.getX()) < AsgardPlan.HALL && one.getZ() < AsgardPlan.HALL_FRONT + 2 && one.getZ() > AsgardPlan.HALL_BACK - 1
				&& one.getY() > AsgardPlan.GROUND - 3 && one.getY() < AsgardPlan.HALL_TOP;
	}

	/** Whether that one belongs to a Ragnarok that is still there. All the others who say they do are gone with theirs. */
	public static boolean isEnlisted(ServerLevel level, UUID one) {
		RagnarokState saved = level.getAttached(HelaModule.RAGNAROK);
		Ragnarok now = NOW.get(level);
		return now != null ? now.has(one) : saved != null && (saved.alive().contains(one) || saved.master().filter(one::equals).isPresent());
	}

	public static void fell(ServerLevel level, UUID one) {
		Ragnarok now = NOW.get(level);
		if (now != null) now.fell(one);
	}

	public static void beaten(ServerLevel level, UUID one) {
		Ragnarok now = NOW.get(level);
		if (now != null) now.beaten(one);
	}

	public static void strike(ServerLevel level) {
		Ragnarok now = NOW.get(level);
		if (now != null) now.strike();
	}

	/** Raised by a howl, a few steps from there: of the Ragnarok that goes on, or of nobody's. */
	public static void call(ServerLevel level, LivingEntity by, LivingEntity target, int count) {
		Ragnarok now = NOW.get(level);
		for (int i = 0; i < count; i++) {
			if (now != null && !now.hasRoom()) return;
			Vec3 at = Garrison.spot(level, by.position(), 2, 7, 40);
			DeadOne one = at == null ? null : (i % 3 == 2 ? HelaEntities.DEAD_ARCHER : HelaEntities.DEAD_WARRIOR).create(level, EntitySpawnReason.EVENT);
			if (one == null) return;
			if (now != null) now.raise(one, at, false);
			else {
				one.snapTo(at.x, at.y, at.z, 0, 0);
				one.rise();
				level.addFreshEntity(one);
			}
			if (target instanceof Player) one.setTarget(target);
		}
	}
}
