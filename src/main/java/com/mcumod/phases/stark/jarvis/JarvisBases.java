package com.mcumod.phases.stark.jarvis;

import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.McuMod;
import com.mcumod.phases.stark.power.CableNetworks;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** The bases there are where the land is loaded: which of them hears somebody, and what they have to tell. */
public final class JarvisBases {

	/** On the server, when something has just gone wrong in a base. */
	@FunctionalInterface
	public interface Told {
		void alert(JarvisServerBlockEntity base, JarvisAlert alert);
	}

	public static final Event<Told> ALERT = EventFactory.createArrayBacked(Told.class, all -> (base, alert) -> {
		for (Told one : all) one.alert(base, alert);
	});

	/** Where a base hears somebody. @param speaker the one, or the server itself */
	public record Heard(JarvisServerBlockEntity base, BlockPos speaker) {
	}

	/** Only known to the player it is about; none while no base listens to them. */
	public static final AttachmentType<Hearing> HEARING = AttachmentRegistry.create(McuMod.id("jarvis_hearing"), b -> b.syncWith(Hearing.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
	private static final int PERIOD = 5;

	/** Of a level. */
	private static final class Land {
		final Set<JarvisServerBlockEntity> servers = new LinkedHashSet<>();
		final Set<BlockPos> devices = new LinkedHashSet<>();
		int changes;
	}

	private static final Map<ServerLevel, Land> ALL = new IdentityHashMap<>();

	private JarvisBases() {
	}

	public static void register() {
		JarvisPayloads.register();
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.getGameTime() % PERIOD == 0) for (ServerPlayer player : level.players()) update(player);
		});
		ServerLevelEvents.UNLOAD.register((server, level) -> ALL.remove(level));
	}

	private static Land of(ServerLevel level) {
		return ALL.computeIfAbsent(level, key -> new Land());
	}

	// ------------------------------------------------------------------------------------------------ what is loaded

	static void came(ServerLevel level, JarvisServerBlockEntity server) {
		of(level).servers.add(server);
		changed(level);
	}

	/** Maybe after the level itself: nothing is to remember it then. */
	static void left(ServerLevel level, JarvisServerBlockEntity server) {
		if (ALL.get(level) instanceof Land land && land.servers.remove(server)) land.changes++;
	}

	static void came(ServerLevel level, JarvisDeviceBlockEntity device) {
		of(level).devices.add(device.getBlockPos().immutable());
		changed(level);
	}

	static void left(ServerLevel level, JarvisDeviceBlockEntity device) {
		if (ALL.get(level) instanceof Land land && land.devices.remove(device.getBlockPos())) land.changes++;
	}

	/** A device, or what it is fixed to, is not what it was: servers look at their networks again. */
	static void changed(ServerLevel level) {
		of(level).changes++;
	}

	/** Not the same as before when there may be something new on a network. */
	static int changes(ServerLevel level) {
		return of(level).changes + CableNetworks.changes(level);
	}

	static Set<BlockPos> devices(ServerLevel level) {
		return of(level).devices;
	}

	/** Those that are at work somewhere in there. */
	public static List<JarvisServerBlockEntity> servers(ServerLevel level) {
		return ALL.get(level) instanceof Land land ? List.copyOf(land.servers) : List.of();
	}

	// ------------------------------------------------------------------------------------------------ who is heard

	/** The base that listens to that player, by the nearest speaker; null if none does: too far, not allowed, or no current. */
	public static Heard hearing(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator()) return null;
		Heard nearest = null;
		double best = Double.MAX_VALUE;
		for (JarvisServerBlockEntity base : List.copyOf(of(player.level()).servers)) {
			if (base.isRemoved() || !base.right(player).mayCommand() || !(base.speaker(player) instanceof BlockPos speaker)) continue;
			double far = speaker.distToCenterSqr(player.getEyePosition());
			if (far >= best) continue;
			best = far;
			nearest = new Heard(base, speaker);
		}
		return nearest != null || !SyntheticBody.is(player) ? nearest : plugged(player);
	}

	/** In a synthetic body, far from any speaker: their own server, wherever it is at work. Those of the world they are in first. */
	private static Heard plugged(ServerPlayer player) {
		Heard other = null;
		for (Map.Entry<ServerLevel, Land> land : List.copyOf(ALL.entrySet())) for (JarvisServerBlockEntity base : List.copyOf(land.getValue().servers)) {
			if (base.isRemoved() || !base.isPlugged(player)) continue;
			Heard heard = new Heard(base, base.getBlockPos());
			if (land.getKey() == player.level()) return heard;
			other = heard;
		}
		return other;
	}

	/** The question of {@code Assistants.available}, on both sides. */
	public static boolean hears(Player player) {
		return player instanceof ServerPlayer here ? hearing(here) != null : player.hasAttached(HEARING);
	}

	/** Whether the suits of that player listen to what a base hears from them: only in their own. Both sides. */
	public static boolean commandsSuits(Player player) {
		if (player instanceof ServerPlayer here) return hearing(here) instanceof Heard heard && heard.base().commandsSuits(player);
		return player.getAttached(HEARING) instanceof Hearing hearing && hearing.suits();
	}

	/** Those a base has something to say to: whoever it would listen to, where they are now. */
	public static List<ServerPlayer> audience(JarvisServerBlockEntity base) {
		if (!(base.getLevel() instanceof ServerLevel level)) return List.of();
		return level.getServer().getPlayerList().getPlayers().stream().filter(player -> hearing(player) instanceof Heard heard && heard.base() == base).toList();
	}

	private static void update(ServerPlayer player) {
		Hearing now = hearing(player) instanceof Heard heard ? heard.base().hearing(player, heard.speaker()) : null;
		if (Objects.equals(now, player.getAttached(HEARING))) return;
		if (now == null) player.removeAttached(HEARING);
		else player.setAttached(HEARING, now);
	}
}
