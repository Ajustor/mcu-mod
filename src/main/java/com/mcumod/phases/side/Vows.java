package com.mcumod.phases.side;

import com.mcumod.McuMod;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Joining a side or leaving it with one's own hands: said twice, and in clear words what it costs. */
public final class Vows {

	/** Ticks to say it again. */
	public static final int AGAIN = 200;

	/** On whoever is of HYDRA, and still there once they no longer are, until Fury has said what he thinks of it. */
	private static final AttachmentType<Boolean> SERVED = AttachmentRegistry.create(McuMod.id("served_hydra"), b -> b.persistent(Codec.BOOL).copyOnDeath());

	private record Said(String what, long when) {
	}

	private static final Map<UUID, Said> SAID = new HashMap<>();

	private Vows() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) return;
			// However they come and go: by a word, an order, or cast out.
			for (ServerPlayer player : server.getPlayerList().getPlayers()) if (Sides.side(player) == Side.HYDRA && !player.hasAttached(SERVED)) player.setAttached(SERVED, true);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SAID.clear());
	}

	/** @return whether they said that a moment ago already. If not, they have now. */
	public static boolean twice(ServerPlayer player, String what) {
		long now = player.level().getServer().overworld().getGameTime();
		Said before = SAID.remove(player.getUUID());
		if (before != null && before.what().equals(what) && now - before.when() <= AGAIN) return true;
		SAID.put(player.getUUID(), new Said(what, now));
		return false;
	}

	/** Whether they may change sides today. If not they are told, before they are asked to say it again. */
	public static boolean mayChange(ServerPlayer player) {
		if (SideRules.mayChange(Sides.of(player), player.level().getServer().overworld().getGameTime())) return true;
		player.sendOverlayMessage(Component.translatable("message.mcu.side.too_soon"));
		return false;
	}

	/** They want no more of their side: asked once, done the second time. */
	public static void leave(ServerPlayer player) {
		Side side = Sides.side(player);
		if (side == Side.FREE || !mayChange(player)) return;
		if (!twice(player, "leave")) {
			player.sendSystemMessage(Component.translatable("message.mcu.side.leave." + side.id()));
			return;
		}
		String no = Sides.join(player, Side.FREE);
		if (no != null) player.sendOverlayMessage(Component.translatable(no));
		else player.sendSystemMessage(Component.translatable("message.mcu.side.left." + side.id()));
	}

	/** Whether they come back from HYDRA and nobody told them anything about it yet. */
	public static boolean isBack(ServerPlayer player) {
		return Sides.side(player) != Side.HYDRA && player.removeAttached(SERVED) != null;
	}
}
