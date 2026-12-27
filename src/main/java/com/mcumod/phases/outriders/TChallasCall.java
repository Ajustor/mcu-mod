package com.mcumod.phases.outriders;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.hela.Ragnaroks;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.wakanda.WakandaCities;
import com.mcumod.phases.wakanda.entity.Wakandan;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/** The king asks for help, to those whose story has come to that; and once beside him, whoever crouches may have him sound the alarm. */
public final class TChallasCall {

	private static final int PERIOD = 60, CONFIRMS = 200, LINES = 3;
	/** Those who stand beside the one he talks to hear him too. */
	private static final double EARSHOT = 10;
	private static final Set<UUID> CALLED = new HashSet<>();
	private static final Map<UUID, Integer> ASKED = new HashMap<>();

	private TChallasCall() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % PERIOD == 0) server.getPlayerList().getPlayers().forEach(TChallasCall::call);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			CALLED.remove(handler.player.getUUID());
			ASKED.remove(handler.player.getUUID());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			CALLED.clear();
			ASKED.clear();
		});
	}

	/** Once, as long as they have not been to see him. */
	private static void call(ServerPlayer player) {
		if (CALLED.contains(player.getUUID()) || !Stories.takesPart(player) || !Ragnaroks.needs(player, Goal.Kind.USE, Assaults.HEARD)) return;
		CALLED.add(player.getUUID());
		Alerts.send(player, new Alert(Component.translatable("alert.mcu.tchalla_calls"), Component.translatable("alert.mcu.tchalla_calls.text"), Alert.NEWS, SoundEvents.RAID_HORN.value(), 150));
	}

	/** @return whether he answered himself, instead of saying what he says on any other day */
	public static boolean speaks(ServerPlayer player, Wakandan king) {
		ServerLevel level = player.level();
		if (Ragnaroks.needs(player, Goal.Kind.USE, Assaults.HEARD)) {
			for (ServerPlayer one : level.players()) {
				if (one != player && one.distanceTo(player) > EARSHOT || !Ragnaroks.needs(one, Goal.Kind.USE, Assaults.HEARD)) continue;
				for (int i = 0; i < LINES; i++) Stories.hear(one, king.getDisplayName(), "speech.mcu.tchalla_calls." + i);
				one.sendSystemMessage(Component.translatable("message.mcu.tchalla_alarm"));
				Stories.used(one, Assaults.HEARD);
			}
			return true;
		}
		if (!player.isShiftKeyDown()) {
			if (Assaults.isAwaited(player) && !Assaults.isActive(level)) player.sendSystemMessage(Component.translatable("message.mcu.tchalla_alarm"));
			return false;
		}
		int now = level.getServer().getTickCount();
		WakandaCities.City city = WakandaCities.around(level, king.blockPosition());
		String no = Assaults.refusal(level, city);
		if (no != null) player.sendOverlayMessage(Component.translatable(no));
		else if (ASKED.getOrDefault(player.getUUID(), 0) < now) {
			ASKED.put(player.getUUID(), now + CONFIRMS);
			player.sendSystemMessage(Component.translatable("message.mcu.tchalla_sure"));
		} else {
			ASKED.remove(player.getUUID());
			Assaults.start(level, city, OutriderRules.Stage.NOTICE, 1);
		}
		return true;
	}
}
