package com.mcumod.phases.chaos;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.combat.FastMoves;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/** Carried by what comes out of her hands: one sinks slowly, goes wherever one likes, and never climbs. Their own game moves them, as it always does. */
public final class ChaosGlide {

	private ChaosGlide() {
	}

	static void register() {
		PayloadTypeRegistry.serverboundPlay().register(ChaosGlidePayload.TYPE, ChaosGlidePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChaosGlidePayload.TYPE, (payload, context) -> toggle(context.player()));
		FastMoves.register(player -> glides(player) ? ChaosRules.PACE + 0.15 : 0);
	}

	public static boolean glides(Player player) {
		return player.getAttachedOrElse(ChaosAttachments.GLIDES, false);
	}

	/** Known by both sides. Whoever flies already has no use for it. */
	public static boolean may(Player player) {
		return ChaosPath.isReady(player) && !player.onGround() && !player.isInWater() && !player.isPassenger() && !player.getAbilities().mayfly && !player.isFallFlying()
				&& !player.onClimbable() && !player.hasAttached(McuAttachments.WEB_LINE);
	}

	private static void toggle(ServerPlayer player) {
		if (glides(player)) {
			end(player);
			return;
		}
		if (!may(player)) return;
		if (!player.getAttachedOrCreate(McuAttachments.RESOURCES).canAfford(ResourceType.MYSTIC_MANA, ChaosRules.GLIDE_START)) {
			player.sendOverlayMessage(Component.translatable("message.mcu.cast.not_enough_resource"));
			return;
		}
		player.setAttached(ChaosAttachments.GLIDES, true);
		player.level().playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.PLAYERS, 0.5f, 1.5f);
	}

	static void end(ServerPlayer player) {
		if (player.hasAttached(ChaosAttachments.GLIDES)) player.removeAttached(ChaosAttachments.GLIDES);
	}

	static void tick(ServerPlayer player) {
		if (!glides(player)) return;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (!may(player) || !pool.canAfford(ResourceType.MYSTIC_MANA, ChaosRules.GLIDE_COST)) {
			end(player);
			return;
		}
		player.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.MYSTIC_MANA, -ChaosRules.GLIDE_COST));
		player.resetFallDistance();
	}
}
