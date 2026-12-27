package com.mcumod.phases.story;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** What somebody says, in the chat, one text after the other with the time to read them. */
final class Speech {

	private static final int PAUSE = 70;

	private record Line(Component text, int when) {
	}

	private static final Map<UUID, List<Line>> WAITING = new HashMap<>();

	private Speech() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (WAITING.isEmpty()) return;
			WAITING.entrySet().removeIf(one -> {
				ServerPlayer player = server.getPlayerList().getPlayer(one.getKey());
				if (player == null) return true;
				one.getValue().removeIf(line -> {
					if (line.when() > server.getTickCount()) return false;
					player.sendSystemMessage(line.text());
					return true;
				});
				return one.getValue().isEmpty();
			});
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> WAITING.clear());
	}

	static void say(ServerPlayer player, Component name, String key) {
		int now = player.level().getServer().getTickCount();
		List<Line> lines = WAITING.computeIfAbsent(player.getUUID(), id -> new ArrayList<>());
		int when = lines.isEmpty() ? now : lines.getLast().when() + PAUSE;
		Component text = Component.empty().append(name.copy().withStyle(ChatFormatting.GOLD)).append(Component.translatable("story.mcu.says")).append(Component.translatable(key));
		if (lines.stream().noneMatch(line -> line.text().equals(text))) lines.add(new Line(text, when));
	}

	/** Still talking to them. */
	static boolean busy(ServerPlayer player) {
		return WAITING.containsKey(player.getUUID());
	}
}
