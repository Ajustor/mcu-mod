package com.mcumod.phases.phase3.knowhere;

import com.mcumod.core.McuSounds;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** An old tape that goes round and round, for whoever carries it and all who are near. Nothing of it is saved. */
public final class Mixtape {

	/** How long the song lasts, in ticks. */
	static final int LASTS = 576;
	/** How far it is heard, and how near one must be to dance to it. */
	private static final double HEARD = 24, DANCES = 9;

	private static final class Playing {
		private final Entity by;
		private final float volume;
		private int next;

		private Playing(Entity by, float volume) {
			this.by = by;
			this.volume = volume;
		}
	}

	private static final Map<UUID, Playing> PLAYING = new HashMap<>();

	private Mixtape() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Mixtape::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> PLAYING.clear());
	}

	public static boolean plays(Entity by) {
		Playing playing = PLAYING.get(by.getUUID());
		return playing != null && playing.by == by;
	}

	static void start(Entity by, float volume) {
		if (!plays(by)) PLAYING.put(by.getUUID(), new Playing(by, volume));
	}

	static void stop(Entity by) {
		if (PLAYING.remove(by.getUUID()) == null || !(by.level() instanceof ServerLevel level)) return;
		ClientboundStopSoundPacket hush = new ClientboundStopSoundPacket(McuSounds.MIXTAPE.location(), SoundSource.RECORDS);
		for (ServerPlayer one : level.players()) if (one.distanceToSqr(by) < HEARD * HEARD * 4) one.connection.send(hush);
		for (Playing other : PLAYING.values()) if (other.by.level() == level) other.next = 0; // it has gone quiet as well: from the start
	}

	/** Whether there is something to dance to. */
	static boolean isHeard(ServerLevel level, BlockPos pos) {
		Vec3 at = Vec3.atCenterOf(pos);
		for (Playing playing : PLAYING.values()) if (playing.by.level() == level && playing.by.distanceToSqr(at) < DANCES * DANCES) return true;
		return false;
	}

	private static void tick(MinecraftServer server) {
		if (PLAYING.isEmpty()) return;
		int now = server.getTickCount();
		for (Playing playing : java.util.List.copyOf(PLAYING.values())) {
			Entity by = playing.by;
			// Dead, gone, or in another world: a player is somebody new there.
			if (by.isRemoved() || !by.isAlive() || by instanceof Player player && !player.getInventory().hasAnyMatching(stack -> stack.is(KnowhereItems.CASSETTE_PLAYER))) {
				stop(by);
				continue;
			}
			ServerLevel level = (ServerLevel) by.level();
			if (now >= playing.next) {
				playing.next = now + LASTS;
				level.playSound(null, by, McuSounds.MIXTAPE, SoundSource.RECORDS, playing.volume, 1f);
			}
			if (now % 20 == 0) wake(level, by.blockPosition());
		}
	}

	/** Those who dance only listen once there is something to hear. */
	private static void wake(ServerLevel level, BlockPos around) {
		int far = (int) DANCES - 1;
		for (BlockPos pos : BlockPos.betweenClosed(around.offset(-far, -3, -far), around.offset(far, 4, far))) {
			if (level.getBlockState(pos).is(KnowhereBlocks.SAPLING) && !level.getBlockTicks().hasScheduledTick(pos, KnowhereBlocks.SAPLING)) level.scheduleTick(pos.immutable(), KnowhereBlocks.SAPLING, 1);
		}
	}
}
