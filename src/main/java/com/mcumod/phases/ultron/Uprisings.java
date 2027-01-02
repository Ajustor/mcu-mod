package com.mcumod.phases.ultron;

import com.mcumod.phases.invasion.Invasions;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.Story;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.ultron.block.CoreBlock;
import com.mcumod.phases.ultron.block.UltronBlocks;
import com.mcumod.phases.ultron.entity.Ultron;
import com.mcumod.phases.ultron.entity.UltronDrone;
import com.mcumod.phases.ultron.entity.UltronEntities;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Starts uprisings, one at a time in a world, and finds the one that goes on. */
public final class Uprisings {

	/** What the missions call a town that was held until its last wave. */
	public static final String HELD = "mcu:sokovia_core";
	public static final String ACT = "mcu:ultron";
	private static final int MINUTE = 1200;
	private static final Map<ServerLevel, Uprising> NOW = new WeakHashMap<>();

	private Uprisings() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> NOW.clear());
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (MirrorDimension.isMirror(level)) {
				if (isActive(level)) level.removeAttached(UltronModule.UPRISING); // from the time its reflected core still answered
				return;
			}
			// The entities are ready, or theirs would be taken for deserters.
			if (NOW.get(level) == null && level.hasAttached(UltronModule.UPRISING)) NOW.put(level, new Uprising(level, level.getAttached(UltronModule.UPRISING)));
			if (NOW.get(level) != null) {
				if (!SokoviaUprising.INSTANCE.tick(level)) NOW.remove(level);
			} else if (Universes.is(level, Level.OVERWORLD) && level.getGameTime() % MINUTE == MINUTE / 2) unbidden(level);
		});
	}

	static Uprising now(ServerLevel level) {
		return NOW.get(level);
	}

	// ------------------------------------------------------------------------------------------------ for everybody

	public static boolean isActive(ServerLevel level) {
		return level.hasAttached(UltronModule.UPRISING);
	}

	/** Why there cannot be one now, as a text; null when there can. */
	public static String refusal(ServerLevel level) {
		if (MirrorDimension.isMirror(level)) return "message.mcu.only_a_reflection";
		if (isActive(level)) return "message.mcu.core_already";
		if (level.getDifficulty() == Difficulty.PEACEFUL) return "message.mcu.core_peaceful";
		if (com.mcumod.phases.outriders.Assaults.isActive(level)) return "message.mcu.outriders_other";
		return Invasions.isActive(level) ? "message.mcu.core_invasion" : null;
	}

	/**
	 * Wakes the core up.
	 *
	 * @param by who did; whoever held the town before only meets the last wave
	 * @return false when this is not the time
	 */
	public static boolean start(ServerLevel level, BlockPos at, ServerPlayer by) {
		if (refusal(level) != null) return false;
		boolean story = level.getBlockState(at).is(UltronBlocks.CORE);
		if (story) CoreBlock.light(level, at, true);
		Uprising one = new Uprising(level, at.immutable(), story, by != null && !needs(by, Goal.Kind.USE, HELD) && needsMore(by));
		NOW.put(level, one);
		one.announce();
		return true;
	}

	private static boolean needs(ServerPlayer player, Goal.Kind kind, String target) {
		return Stories.needs(player, Goal.deed(kind, target));
	}

	/** Whether the town has something for them to do now. */
	public static boolean needsMore(ServerPlayer player) {
		if (Stories.of(player.registryAccess()).open(Stories.progress(player)).stream().noneMatch(entry -> entry.id().equals(ACT + "/sokovia"))) return false;
		return needs(player, Goal.Kind.USE, HELD) || needs(player, Goal.Kind.DEFEAT, "mcu:ultron") || needs(player, Goal.Kind.DEFEAT, "#mcu:ultron_drones");
	}

	public static boolean hasBeaten(ServerPlayer player) {
		return Stories.progress(player).deed(Goal.deed(Goal.Kind.DEFEAT, "mcu:ultron")) > 0;
	}

	/** Through with the act that ends with it. */
	public static boolean hasFinished(ServerPlayer player) {
		List<Story.Entry> act = Stories.of(player.registryAccess()).entries().stream().filter(entry -> entry.act().equals(ACT)).toList();
		return !act.isEmpty() && act.stream().allMatch(entry -> Stories.progress(player).isDone(entry.id()));
	}

	/** Everything of it goes away, nobody wins (operators, tests). */
	public static void stop(ServerLevel level) {
		SokoviaUprising.INSTANCE.stop(level);
	}

	// ------------------------------------------------------------------------------------------------ the one that goes on

	public static boolean isAt(ServerLevel level, BlockPos at) {
		UprisingState state = level.getAttached(UltronModule.UPRISING);
		return state != null && state.at().equals(at) && state.stage() != UprisingRules.Stage.SETTLING;
	}

	/** Whether that one belongs to an uprising that is still there. All the others who say they do are gone with theirs. */
	public static boolean isEnlisted(ServerLevel level, UUID one) {
		UprisingState saved = level.getAttached(UltronModule.UPRISING);
		Uprising now = NOW.get(level);
		return now != null ? now.has(one) : saved != null && (saved.alive().contains(one) || saved.master().filter(one::equals).isPresent());
	}

	public static void enlist(ServerLevel level, UltronDrone one, boolean seeks) {
		Uprising now = NOW.get(level);
		if (now != null) now.enlist(one, seeks);
	}

	public static void fell(ServerLevel level, UUID one) {
		Uprising now = NOW.get(level);
		if (now != null) now.fell(one);
	}

	public static void beaten(ServerLevel level, UUID one) {
		Uprising now = NOW.get(level);
		if (now != null) now.beaten(one);
	}

	public static void strike(ServerLevel level, UltronDrone by) {
		Uprising now = NOW.get(level);
		if (now != null) now.strike(by);
	}

	// ------------------------------------------------------------------------------------------------ more of them

	public static boolean hasRoom(ServerLevel level, UltronDrone from) {
		Uprising now = NOW.get(level);
		return from.isEnlisted() ? now != null && now.hasRoom() : crowd(level, from) < 6;
	}

	private static int crowd(ServerLevel level, Entity around) {
		return level.getEntitiesOfClass(UltronDrone.class, around.getBoundingBox().inflate(32), LivingEntity::isAlive).size();
	}

	/** A carrier lets a few go. */
	public static void drop(ServerLevel level, UltronDrone from, int count) {
		if (from.isEnlisted() && NOW.get(level) != null) NOW.get(level).drop(from, count);
		else for (int i = 0; i < count; i++) {
			UltronDrone one = release(level, from, i);
			if (one != null) level.addFreshEntity(one);
		}
	}

	/** Under it, on their way down. */
	static UltronDrone release(ServerLevel level, Entity from, int number) {
		for (int i = 0; i < 12; i++) {
			double angle = level.getRandom().nextDouble() * Math.PI * 2, far = 1 + level.getRandom().nextDouble() * 3;
			Vec3 landing = Invasions.landing(level, from.getX() + Math.cos(angle) * far, from.getZ() + Math.sin(angle) * far);
			if (landing == null) continue;
			UltronDrone one = UltronEntities.ULTRON_STRIKER.create(level, EntitySpawnReason.EVENT);
			if (one == null) return null;
			one.snapTo(from.getX() + (number % 2 == 0 ? 0.8 : -0.8), from.getY() - 1.4, from.getZ(), from.getYRot(), 0);
			one.flyTo(landing);
			return one;
		}
		return null;
	}

	/** Ultron calls: out of the sky, a few steps from him. */
	public static void call(ServerLevel level, Ultron by, LivingEntity target, int count) {
		Uprising now = NOW.get(level);
		for (int i = 0; i < count; i++) {
			Vec3 landing = Garrison.spot(level, by.position(), 4, 10, 30);
			UltronDrone one = (i % 2 == 0 ? UltronEntities.ULTRON_STRIKER : UltronEntities.ULTRON_SENTINEL).create(level, EntitySpawnReason.EVENT);
			if (one == null || landing == null || now != null && !now.hasRoom()) return;
			one.snapTo(landing.x + (level.getRandom().nextDouble() - 0.5) * 14, landing.y + 18, landing.z + (level.getRandom().nextDouble() - 0.5) * 14, 0, 0);
			if (now != null) now.enlist(one, false);
			one.flyTo(landing);
			one.setTarget(target);
			level.addFreshEntity(one);
		}
	}

	// ------------------------------------------------------------------------------------------------ those nobody called

	private static void unbidden(ServerLevel level) {
		if (!level.getGameRules().get(Invasions.SPONTANEOUS) || refusal(level) != null) return;
		Long last = level.getAttached(UltronModule.LAST_UPRISING);
		if (last != null && level.getGameTime() - last < UprisingRules.REST) return;
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (level.getRandom().nextInt(UprisingRules.RARE) == 0 && Stories.takesPart(player) && !player.isCreative() && hasFinished(player) && unbidden(level, player)) return;
		}
	}

	/** Somewhere around that player, on open ground, far from everybody and from where the world begins. Nothing is put down there. */
	public static boolean unbidden(ServerLevel level, ServerPlayer player) {
		BlockPos spawn = level.getRespawnData().pos();
		for (int i = 0; i < 24; i++) {
			double angle = level.getRandom().nextDouble() * Math.PI * 2, away = UprisingRules.APART + 4 + level.getRandom().nextDouble() * 24;
			Vec3 at = Invasions.landing(level, player.getX() + Math.cos(angle) * away, player.getZ() + Math.sin(angle) * away);
			if (at == null || Math.hypot(spawn.getX() - at.x, spawn.getZ() - at.z) < UprisingRules.SPAWN) continue;
			if (level.players().stream().anyMatch(p -> Math.hypot(p.getX() - at.x, p.getZ() - at.z) < UprisingRules.APART)) continue;
			if (start(level, BlockPos.containing(at).above(), null)) return true;
		}
		return false;
	}
}
