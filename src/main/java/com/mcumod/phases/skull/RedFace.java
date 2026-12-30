package com.mcumod.phases.skull;

import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import java.util.Objects;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/** What the flawed serum does to a face, and the mask of the face one had, with the key of the helmets. Seen by all, on doubles too. */
public final class RedFace {

	private RedFace() {
	}

	/** Known of anybody, on both sides. Whether something else covers it is for whoever draws it to see. */
	public static boolean shows(Entity one) {
		return one.getAttachedOrElse(SkullAttachments.FACE, false);
	}

	static void tick(ServerPlayer player) {
		Boolean face = HeroPowers.has(player, Serum.FLAWED) ? !player.getAttachedOrElse(SkullAttachments.MASKED, false) : null;
		if (Objects.equals(face, player.getAttached(SkullAttachments.FACE))) return;
		if (face == null) player.removeAttached(SkullAttachments.FACE);
		else player.setAttached(SkullAttachments.FACE, face);
	}

	/** Puts the mask on, or takes it off. False for whoever has no use for one. */
	public static boolean toggle(ServerPlayer player) {
		if (!HeroPowers.has(player, Serum.FLAWED)) return false;
		boolean masked = !player.getAttachedOrElse(SkullAttachments.MASKED, false);
		player.setAttached(SkullAttachments.MASKED, masked);
		tick(player);
		player.sendOverlayMessage(Component.translatable("message.mcu.red_face." + (masked ? "masked" : "bare")));
		player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8f, masked ? 1f : 1.3f);
		return true;
	}
}
