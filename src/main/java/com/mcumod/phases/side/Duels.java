package com.mcumod.phases.side;

import com.mcumod.McuMod;
import com.mcumod.phases.story.Stories;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Beating a player of the other side: worth a little, once a day for each of them. Whoever is beaten loses nothing by it. */
final class Duels {

	/** On a player. Survives death. */
	private static final AttachmentType<Beaten> BEATEN = AttachmentRegistry.create(McuMod.id("beaten"), b -> b.persistent(Beaten.CODEC).copyOnDeath());

	private Duels() {
	}

	static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (victim instanceof ServerPlayer beaten && source.getEntity() instanceof ServerPlayer player && counts(player, beaten)) won(player, beaten);
		});
	}

	/** Two who fight in earnest, where players may. */
	private static boolean counts(ServerPlayer player, ServerPlayer beaten) {
		return Sides.areFoes(player, beaten) && player.canHarmPlayer(beaten) && !player.isAlliedTo(beaten) && plays(player) && plays(beaten);
	}

	private static boolean plays(ServerPlayer player) {
		return !player.isCreative() && !player.isSpectator();
	}

	private static void won(ServerPlayer player, ServerPlayer beaten) {
		Beaten before = player.getAttachedOrElse(BEATEN, Beaten.NOBODY);
		Beaten after = before.beat(beaten.getUUID(), Math.floorDiv(player.level().getServer().overworld().getGameTime(), (long) SideRules.DAY));
		if (after == before) return;
		player.setAttached(BEATEN, after);
		Stories.reward(player, List.of(), SideRules.DUEL);
		Sides.trust(player, SideRules.HONOUR);
		player.sendOverlayMessage(Component.translatable("message.mcu.side.beaten", beaten.getDisplayName()));
	}
}
