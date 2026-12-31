package com.mcumod.phases.hela;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.phase3.asgard.Asgard;
import com.mcumod.phases.phase3.bifrost.Bifrost;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * What Heimdall has to do with all this. He calls those whose story brings them to Asgard and fetches them himself, since not
 * everybody has the bridge; and once there, whoever crouches to speak to him may ask him to sound his horn.
 */
public final class HeimdallsWatch {

	private static final int PERIOD = 10, LOOKS = 5, CONFIRMS = 200;
	/** Those who crouch beside the one he talks to hear him too. */
	private static final double EARSHOT = 10;
	private static final Set<UUID> CALLED = new HashSet<>();
	private static final Map<UUID, Integer> LOOKING = new HashMap<>(), ASKED = new HashMap<>();

	private HeimdallsWatch() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % PERIOD == 0) server.getPlayerList().getPlayers().forEach(HeimdallsWatch::watch);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID gone = handler.player.getUUID();
			CALLED.remove(gone);
			LOOKING.remove(gone);
			ASKED.remove(gone);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			CALLED.clear();
			LOOKING.clear();
			ASKED.clear();
		});
	}

	// ------------------------------------------------------------------------------------------------ from Earth

	/** Under the open sky, crouched and looking up: he sees them. */
	private static void watch(ServerPlayer player) {
		ServerLevel level = player.level();
		if (!player.isAlive() || Asgard.isAsgard(level) || MirrorDimension.isMirror(level) || !Stories.takesPart(player) || !Ragnaroks.isAwaited(player)) {
			LOOKING.remove(player.getUUID());
			return;
		}
		if (CALLED.add(player.getUUID())) {
			Alerts.send(player, new Alert(Component.translatable("alert.mcu.heimdall_calls"), Component.translatable("alert.mcu.heimdall_calls.text"), Alert.NEWS, SoundEvents.RAID_HORN.value(), 160));
			player.sendSystemMessage(Component.translatable("message.mcu.heimdall_calls"));
		}
		boolean looks = player.isShiftKeyDown() && player.getXRot() < -60 && level.canSeeSky(BlockPos.containing(player.getEyePosition()));
		int since = looks ? LOOKING.merge(player.getUUID(), 1, Integer::sum) : 0;
		if (!looks) {
			LOOKING.remove(player.getUUID());
			return;
		}
		for (int i = 0; i < 12; i++) {
			double angle = Math.PI * i / 6 + since * 0.4;
			level.sendParticles(new DustParticleOptions(0xFFD98A, 1.3f), player.getX() + Math.cos(angle) * 1.4, player.getY() + since * 0.35, player.getZ() + Math.sin(angle) * 1.4, 1, 0, 0, 0, 0);
		}
		player.sendOverlayMessage(Component.translatable("message.mcu.heimdall_sees"));
		if (since == 1) level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 1.4f);
		if (since < LOOKS) return;
		LOOKING.put(player.getUUID(), -20); // time for the sky to open
		if (!Bifrost.fetch(player)) player.sendOverlayMessage(Component.translatable("message.mcu.portal_unreachable"));
	}

	// ------------------------------------------------------------------------------------------------ beside him

	/** @return whether he answered himself, instead of asking where to send them */
	public static boolean speaks(ServerPlayer player, Asgardian heimdall) {
		ServerLevel level = player.level();
		if (!Asgard.isAsgard(level)) return false;
		if (Ragnaroks.needs(player, Goal.Kind.USE, Ragnaroks.HEARD)) {
			heimdall.getLookControl().setLookAt(player);
			for (ServerPlayer one : level.players()) {
				if (one != player && one.distanceTo(player) > EARSHOT || !Ragnaroks.needs(one, Goal.Kind.USE, Ragnaroks.HEARD)) continue;
				Stories.hear(one, heimdall.getDisplayName(), "speech.mcu.heimdall_ragnarok");
				Stories.used(one, Ragnaroks.HEARD);
			}
			return true;
		}
		if (!player.isShiftKeyDown()) {
			if (Ragnaroks.isAwaited(player) && !Ragnaroks.isActive(level)) player.sendSystemMessage(Component.translatable("message.mcu.heimdall_horn"));
			else if (!player.getAttachedOrElse(HelaModule.TOLD, false)) {
				player.setAttached(HelaModule.TOLD, true);
				player.sendSystemMessage(Component.translatable("message.mcu.heimdall_horn"));
			}
			return false;
		}
		int now = level.getServer().getTickCount();
		String no = Ragnaroks.refusal(level);
		if (no != null) player.sendOverlayMessage(Component.translatable(no));
		else if (ASKED.getOrDefault(player.getUUID(), 0) < now) {
			ASKED.put(player.getUUID(), now + CONFIRMS);
			player.sendSystemMessage(Component.translatable("message.mcu.heimdall_sure"));
		} else {
			ASKED.remove(player.getUUID());
			Ragnaroks.start(level, player);
		}
		return true;
	}
}
