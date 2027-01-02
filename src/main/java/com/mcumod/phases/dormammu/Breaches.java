package com.mcumod.phases.dormammu;

import com.mcumod.McuMod;
import com.mcumod.core.world.LaidStructure;
import com.mcumod.phases.dormammu.BreachRules.Cause;
import com.mcumod.phases.dormammu.entity.DarkAnchor;
import com.mcumod.phases.dormammu.entity.DarkRift;
import com.mcumod.phases.invasion.Invasions;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.Story;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.ultron.Uprisings;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;

/**
 * Opens breaches, one at a time in a world, and finds the one that goes on. The Sanctum is where the story of them starts: whoever comes
 * there with that mission finds it attacked, and later the way Kaecilius took, however long ago that was.
 */
public final class Breaches {

	/** What the missions call a breach whose three anchors were closed. */
	public static final String CLOSED = "mcu:dark_breach";
	public static final String ACT = "mcu:darkness", SANCTUM = "mcu:sanctum";
	private static final int MINUTE = 1200;
	private static final double COMES = 20;
	private static final Map<ServerLevel, Breach> NOW = new WeakHashMap<>();

	private Breaches() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> NOW.clear());
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (NOW.get(level) == null && level.hasAttached(DormammuModule.BREACH)) NOW.put(level, new Breach(level, level.getAttached(DormammuModule.BREACH)));
			if (NOW.get(level) != null && !DarkBreach.INSTANCE.tick(level)) NOW.remove(level);
			if (!Universes.is(level, Level.OVERWORLD)) return;
			if (level.getGameTime() % 40 == 7) for (ServerPlayer player : List.copyOf(level.players())) if (Stories.takesPart(player)) sanctum(level, player);
			if (!isActive(level) && level.getGameTime() % MINUTE == MINUTE / 4) unbidden(level);
		});
	}

	static Breach now(ServerLevel level) {
		return NOW.get(level);
	}

	// ------------------------------------------------------------------------------------------------ for everybody

	public static boolean isActive(ServerLevel level) {
		return level.hasAttached(DormammuModule.BREACH);
	}

	/** Why there cannot be one now, as a text; null when there can. */
	public static String refusal(ServerLevel level) {
		if (isActive(level)) return "message.mcu.breach_already";
		if (!Universes.is(level, Level.OVERWORLD)) return "message.mcu.breach_elsewhere";
		if (level.getDifficulty() == Difficulty.PEACEFUL) return "message.mcu.breach_peaceful";
		if (com.mcumod.phases.outriders.Assaults.isActive(level)) return "message.mcu.outriders_other";
		return Invasions.isActive(level) || Uprisings.isActive(level) ? "message.mcu.breach_other" : null;
	}

	/** @return false when this is not the time */
	public static boolean start(ServerLevel level, BlockPos at, Cause cause) {
		if (refusal(level) != null) return false;
		Breach one = new Breach(level, at.immutable(), cause);
		NOW.put(level, one);
		one.announce();
		return true;
	}

	/** Everything of it goes away, nobody wins (operators, tests). */
	public static void stop(ServerLevel level) {
		DarkBreach.INSTANCE.stop(level);
	}

	/** Through with the act that ends with him. */
	public static boolean hasFinished(ServerPlayer player) {
		List<Story.Entry> act = Stories.of(player.registryAccess()).entries().stream().filter(entry -> entry.act().equals(ACT)).toList();
		return !act.isEmpty() && act.stream().allMatch(entry -> Stories.progress(player).isDone(entry.id()));
	}

	// ------------------------------------------------------------------------------------------------ the one that goes on

	/** Whether that one belongs to a breach that is still open. All the others who say they do are gone with theirs. */
	public static boolean isEnlisted(ServerLevel level, UUID one) {
		Breach now = NOW.get(level);
		BreachState saved = level.getAttached(DormammuModule.BREACH);
		return now != null ? now.has(one) : saved != null && saved.has(one);
	}

	public static boolean owns(ServerLevel level, DarkAnchor one) {
		Breach now = NOW.get(level);
		return now != null && now.owns(one);
	}

	public static void fell(ServerLevel level, UUID one) {
		Breach now = NOW.get(level);
		if (now != null) now.fell(one);
	}

	public static void strike(ServerLevel level, DarkAnchor by, int amount) {
		Breach now = NOW.get(level);
		if (now != null) now.strike(by, amount);
	}

	// ------------------------------------------------------------------------------------------------ at the Sanctum

	/** A tear one can walk through, near there. */
	public static void rift(ServerLevel level, BlockPos at, DarkRift.Kind kind, int lasts) {
		Vec3 spot = Garrison.spot(level, Vec3.atBottomCenterOf(at), 2, 7, 60);
		DarkRift.open(level, spot == null ? Vec3.atBottomCenterOf(at) : spot, kind, lasts);
	}

	/** What waits there for them, whatever became of the rifts that were open before. */
	private static void sanctum(ServerLevel level, ServerPlayer player) {
		StoryProgress progress = Stories.progress(player);
		for (Story.Entry entry : Stories.of(player.registryAccess()).open(progress)) {
			if (!entry.act().equals(ACT)) continue;
			boolean breach = entry.id().endsWith("/sanctum") && Stories.needs(player, Goal.deed(Goal.Kind.USE, CLOSED));
			boolean mirror = entry.id().endsWith("/kaecilius") && Stories.needs(player, Goal.deed(Goal.Kind.DEFEAT, "mcu:kaecilius"));
			boolean dark = entry.id().endsWith("/dormammu") && Stories.needs(player, Goal.deed(Goal.Kind.USE, TimeLoop.BARGAIN));
			if (!breach && !mirror && !dark) continue;
			BlockPos at = near(level, player, progress);
			if (at == null) return;
			if (!breach) {
				if (level.getDifficulty() != Difficulty.PEACEFUL) rift(level, at, mirror ? DarkRift.Kind.MIRROR : DarkRift.Kind.DARK, DarkRift.SHORT);
				return;
			}
			String why = refusal(level);
			if (why == null) start(level, at, Cause.SANCTUM);
			else if (!isActive(level)) player.sendOverlayMessage(Component.translatable(why));
			return;
		}
	}

	/** The Sanctum they stand at, or null. */
	private static BlockPos near(ServerLevel level, ServerPlayer player, StoryProgress progress) {
		var structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		int cx = player.chunkPosition().x(), cz = player.chunkPosition().z();
		BlockPos[] found = {null};
		for (int x = cx - 2; x <= cx + 2; x++) for (int z = cz - 2; z <= cz + 2; z++) {
			var chunk = level.getChunkSource().getChunkNow(x, z);
			if (chunk != null) chunk.getAllStarts().forEach((structure, start) -> {
				if (start.isValid() && McuMod.id("sanctum").equals(structures.getKey(structure))) found[0] = start.getBoundingBox().getCenter();
			});
		}
		Structure sanctum = structures.getValue(McuMod.id("sanctum"));
		if (found[0] == null && sanctum != null) found[0] = LaidStructure.around(level, player.chunkPosition(), sanctum).stream().findFirst().orElse(null);
		StoryProgress.Place place = progress.places().get(SANCTUM);
		if (found[0] == null && place != null && place.world().equals(level.dimension().identifier().toString())) found[0] = new BlockPos(place.x(), player.getBlockY(), place.z());
		if (found[0] == null || Math.hypot(found[0].getX() - player.getX(), found[0].getZ() - player.getZ()) > COMES || Math.abs(found[0].getY() - player.getY()) > 16) return null;
		// Its floor, not the middle of its walls.
		return new BlockPos(found[0].getX(), player.getBlockY(), found[0].getZ());
	}

	// ------------------------------------------------------------------------------------------------ those nobody called

	private static void unbidden(ServerLevel level) {
		if (!level.getGameRules().get(Invasions.SPONTANEOUS) || refusal(level) != null) return;
		Long last = level.getAttached(DormammuModule.LAST_BREACH);
		if (last != null && level.getGameTime() - last < BreachRules.REST) return;
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (level.getRandom().nextInt(BreachRules.RARE) == 0 && Stories.takesPart(player) && !player.isCreative() && hasFinished(player) && unbidden(level, player)) return;
		}
	}

	/** Somewhere around that player, on open ground, far from everybody and from where the world begins. */
	public static boolean unbidden(ServerLevel level, ServerPlayer player) {
		BlockPos spawn = level.getRespawnData().pos();
		for (int i = 0; i < 24; i++) {
			double angle = level.getRandom().nextDouble() * Math.PI * 2, away = BreachRules.APART + 4 + level.getRandom().nextDouble() * 24;
			Vec3 at = Invasions.landing(level, player.getX() + Math.cos(angle) * away, player.getZ() + Math.sin(angle) * away);
			if (at == null || Math.hypot(spawn.getX() - at.x, spawn.getZ() - at.z) < BreachRules.SPAWN) continue;
			if (level.players().stream().anyMatch(p -> Math.hypot(p.getX() - at.x, p.getZ() - at.z) < BreachRules.APART)) continue;
			if (start(level, BlockPos.containing(at), Cause.WILD)) return true;
		}
		return false;
	}
}
