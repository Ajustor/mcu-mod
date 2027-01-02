package com.mcumod.phases.outriders;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.WorldEvent;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.phases.dormammu.Breaches;
import com.mcumod.phases.hela.Ragnaroks;
import com.mcumod.phases.invasion.InvasionRules;
import com.mcumod.phases.invasion.Invasions;
import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.outriders.OutriderRules.Stage;
import com.mcumod.phases.outriders.entity.Lieutenant;
import com.mcumod.phases.outriders.entity.NeedleShip;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.Story;
import com.mcumod.phases.ultron.Uprisings;
import com.mcumod.phases.wakanda.WakandaCities;
import com.mcumod.phases.wakanda.WakandaCities.City;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Starts the assault on a hidden city, when its king is asked to sound the alarm ({@link TChallasCall}): an {@link Assault}. And, for those
 * who are through with the act, a ship now and then that nobody asked for: a {@link Raid}. There is only one of the two on a level.
 */
public final class Assaults {

	/** What the missions call a city that held, and the words of its king. */
	public static final String HELD = "mcu:dome_held", HEARD = "mcu:tchalla_calls";
	/** The act this belongs to. */
	private static final String ACT = "mcu:infinity";
	private static final int MINUTE = 1200;
	private static final Map<ServerLevel, Assault> NOW = new WeakHashMap<>();
	private static final Map<ServerLevel, Raid> RAIDS = new WeakHashMap<>();

	/** What the game says of it. */
	static final WorldEvent EVENT = new WorldEvent() {
		@Override
		public Identifier id() {
			return McuMod.id("outriders");
		}

		@Override
		public Alert alert(ServerLevel level, BlockPos at) {
			return new Alert(Component.translatable("alert.mcu.outriders"), Component.translatable("alert.mcu.outriders.text"), Alert.HOSTILE, SoundEvents.RAID_HORN.value(), 140);
		}

		@Override
		public int notice() {
			return Stage.NOTICE.lasts();
		}

		@Override
		public boolean canStart(ServerLevel level, BlockPos at) {
			return refusal(level, WakandaCities.around(level, at)) == null;
		}

		@Override
		public void start(ServerLevel level, BlockPos at) {
			Assaults.start(level, WakandaCities.around(level, at), Stage.NOTICE, 1);
		}

		@Override
		public boolean tick(ServerLevel level) {
			Assault now = NOW.get(level);
			return now != null && now.tick();
		}

		@Override
		public void stop(ServerLevel level) {
			Assault now = NOW.get(level);
			if (now != null) now.vanish();
		}
	};

	private Assaults() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			NOW.clear();
			RAIDS.clear();
		});
		// Whoever lay dead did not hear that it grew dark, or light: the same value again would not be sent.
		ServerPlayerEvents.AFTER_RESPAWN.register((before, now, alive) -> {
			ServerLevel level = now.level();
			Dusk dusk = level.getAttached(OutriderModule.DUSK);
			level.setAttached(OutriderModule.DUSK, dusk == null ? new Dusk(BlockPos.ZERO, true, 0) : new Dusk(dusk.at(), dusk.lifts(), dusk.since() - 1));
			if (dusk == null) level.removeAttached(OutriderModule.DUSK);
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			// The entities are ready, or theirs would be taken for deserters.
			if (NOW.get(level) == null && level.hasAttached(OutriderModule.ASSAULT)) NOW.put(level, new Assault(level, level.getAttached(OutriderModule.ASSAULT)));
			if (NOW.get(level) != null && !EVENT.tick(level)) NOW.remove(level);
			if (RAIDS.get(level) == null && level.hasAttached(OutriderModule.RAID)) RAIDS.put(level, new Raid(level, level.getAttached(OutriderModule.RAID)));
			if (RAIDS.get(level) != null && !RAIDS.get(level).tick()) RAIDS.remove(level);
			if (Universes.is(level, Level.OVERWORLD) && level.getGameTime() % MINUTE == MINUTE * 3 / 4) unbidden(level);
		});
	}

	// ------------------------------------------------------------------------------------------------ for everybody

	public static boolean isActive(ServerLevel level) {
		return level.hasAttached(OutriderModule.ASSAULT) || level.hasAttached(OutriderModule.RAID);
	}

	/** Why the city cannot be attacked now, as a text; null when it can. */
	public static String refusal(ServerLevel level, City city) {
		if (city == null) return "message.mcu.outriders_nowhere";
		if (level.hasAttached(OutriderModule.ASSAULT)) return "message.mcu.outriders_already";
		String other = busy(level);
		if (other != null) return other;
		EnergyDome dome = EnergyDomes.of(level, city.generator());
		return dome == null || !dome.up(level.getGameTime()) ? "message.mcu.outriders_dome_down" : null;
	}

	private static String busy(ServerLevel level) {
		if (level.getDifficulty() == Difficulty.PEACEFUL) return "message.mcu.outriders_peaceful";
		return Invasions.isActive(level) || Uprisings.isActive(level) || Breaches.isActive(level) || level.hasAttached(OutriderModule.RAID) ? "message.mcu.outriders_other" : null;
	}

	/** @return false when this is not the time */
	public static boolean start(ServerLevel level, City city, Stage first, int wave) {
		if (refusal(level, city) != null) return false;
		Assault one = new Assault(level, city, first, wave);
		NOW.put(level, one);
		if (first == Stage.NOTICE) one.tell("alert.mcu.outriders", Alert.HOSTILE, SoundEvents.RAID_HORN.value(), 140);
		return true;
	}

	/** Everything of it goes away, nobody wins (operators, tests). */
	public static void stop(ServerLevel level) {
		EVENT.stop(level);
		Raid raid = RAIDS.get(level);
		if (raid != null) raid.leave();
	}

	/** The nearest city, as far as its ships would fall. */
	public static City near(ServerLevel level, Vec3 at) {
		return WakandaCities.all(level).stream().filter(c -> Vec3.atCenterOf(c.middle()).subtract(at).horizontalDistance() < OutriderRules.SEES)
				.min(Comparator.comparingDouble(c -> Vec3.atCenterOf(c.middle()).distanceToSqr(at))).orElse(null);
	}

	/** Whether a mission sends them here now. */
	public static boolean isAwaited(ServerPlayer player) {
		return Ragnaroks.needs(player, Goal.Kind.USE, HEARD) || Ragnaroks.needs(player, Goal.Kind.USE, HELD);
	}

	// ------------------------------------------------------------------------------------------------ the one that goes on

	/** The assault on this level, or null. */
	public static Assault now(ServerLevel level) {
		return NOW.get(level);
	}

	/** Whether that one belongs to what still goes on. All the others who say they do are gone with theirs. */
	public static boolean isEnlisted(ServerLevel level, UUID one) {
		Assault now = NOW.get(level);
		Raid raid = RAIDS.get(level);
		AssaultState saved = level.getAttached(OutriderModule.ASSAULT);
		RaidState landed = level.getAttached(OutriderModule.RAID);
		return (now != null ? now.has(one) : saved != null && saved.has(one)) || (raid != null ? raid.has(one) : landed != null && landed.alive().contains(one));
	}

	public static boolean owns(ServerLevel level, NeedleShip ship) {
		Assault now = NOW.get(level);
		Raid raid = RAIDS.get(level);
		return now != null && now.owns(ship) || raid != null && raid.owns(ship);
	}

	public static void fell(ServerLevel level, UUID one) {
		Assault now = NOW.get(level);
		if (now != null) now.fell(one);
		Raid raid = RAIDS.get(level);
		if (raid != null) raid.fell(one);
	}

	public static void beaten(ServerLevel level, Lieutenant one) {
		Assault now = NOW.get(level);
		if (now != null) now.beaten(one);
	}

	/** Where the guard who holds that post of that city has to be while it is attacked; null at any other time. */
	public static Vec3 rally(ServerLevel level, BlockPos city, int post) {
		Assault now = NOW.get(level);
		return now != null && now.middle().equals(city) ? now.rally(post) : null;
	}

	// ------------------------------------------------------------------------------------------------ those nobody called

	/** Through with the act that ends all this. */
	static boolean hasFinished(ServerPlayer player) {
		List<Story.Entry> act = Stories.of(player.registryAccess()).entries().stream().filter(entry -> entry.act().equals(ACT)).toList();
		return !act.isEmpty() && act.stream().allMatch(entry -> Stories.progress(player).isDone(entry.id()));
	}

	private static void unbidden(ServerLevel level) {
		if (!level.getGameRules().get(Invasions.SPONTANEOUS) || isActive(level) || busy(level) != null) return;
		Long last = level.getAttached(OutriderModule.LAST_RAID);
		if (last != null && level.getGameTime() - last < OutriderRules.RAID_REST) return;
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (level.getRandom().nextInt(OutriderRules.RAID_RARE) == 0 && Stories.takesPart(player) && !player.isCreative() && hasFinished(player) && unbidden(level, player)) return;
		}
	}

	/** Not far from that player, on open ground, but far from their bed, from any dome and from where the world begins. Nothing is put down there. */
	public static boolean unbidden(ServerLevel level, ServerPlayer player) {
		if (isActive(level) || busy(level) != null) return false;
		BlockPos spawn = level.getRespawnData().pos();
		var respawn = player.getRespawnConfig();
		BlockPos bed = respawn == null || respawn.respawnData().dimension() != level.dimension() ? null : respawn.respawnData().pos();
		for (int i = 0; i < 24; i++) {
			double angle = level.getRandom().nextDouble() * Math.PI * 2, away = OutriderRules.RAID_NEAR + level.getRandom().nextDouble() * OutriderRules.RAID_WIDE;
			Vec3 at = Invasions.landing(level, player.getX() + Math.cos(angle) * away, player.getZ() + Math.sin(angle) * away);
			if (at == null || Math.abs(at.y - player.getY()) > 24 || flat(spawn, at) < InvasionRules.SPAWN || bed != null && flat(bed, at) < OutriderRules.RAID_APART) continue;
			if (EnergyDomes.all(level).stream().anyMatch(dome -> dome.centre().subtract(at).horizontalDistance() < dome.radius() + OutriderRules.RAID_APART / 2)) continue;
			land(level, BlockPos.containing(at));
			return true;
		}
		return false;
	}

	private static double flat(BlockPos one, Vec3 other) {
		return Math.hypot(one.getX() - other.x, one.getZ() - other.z);
	}

	static void land(ServerLevel level, BlockPos at) {
		RAIDS.put(level, new Raid(level, at));
		level.setAttached(OutriderModule.LAST_RAID, level.getGameTime());
	}
}
