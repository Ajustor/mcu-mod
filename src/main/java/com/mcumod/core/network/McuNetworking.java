package com.mcumod.core.network;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CastResult;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.ability.ModularSuit;
import com.mcumod.phases.phase2.ability.PortalPlaces;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Network protocol (play phase). Rule: C2S packets carry intent only; S2C packets carry cosmetic events.
 * Gameplay state reaches clients exclusively through synced attachments and block entity updates.
 */
public final class McuNetworking {

	private McuNetworking() {
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(ActivateSlotPayload.TYPE, ActivateSlotPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ReleaseSlotPayload.TYPE, ReleaseSlotPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SkillActionPayload.TYPE, SkillActionPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DestinationPayload.TYPE, DestinationPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SuitPartPayload.TYPE, SuitPartPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenDestinationsPayload.TYPE, OpenDestinationsPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PortalWorldOpenPayload.TYPE, PortalWorldOpenPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PortalWorldPayload.TYPE, PortalWorldPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PortalWorldClosePayload.TYPE, PortalWorldClosePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PortalStepPayload.TYPE, PortalStepPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CastEventPayload.TYPE, CastEventPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ZonesPayload.TYPE, ZonesPayload.CODEC);

		// Fabric runs play payload handlers on the server thread.
		ServerPlayNetworking.registerGlobalReceiver(ActivateSlotPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!player.isAlive() || player.isSpectator()) return;
			explain(player, McuCore.PIPELINE.castSlot(new ServerPlayerCaster(player), payload.slot()));
		});
		ServerPlayNetworking.registerGlobalReceiver(ReleaseSlotPayload.TYPE, (payload, context) ->
				McuCore.PIPELINE.channels().release(new ServerPlayerCaster(context.player()), payload.slot()));
		ServerPlayNetworking.registerGlobalReceiver(SkillActionPayload.TYPE, (payload, context) ->
				skillAction(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(DestinationPayload.TYPE, (payload, context) ->
				PortalPlaces.handle(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(SuitPartPayload.TYPE, (payload, context) -> ModularSuit.toggle(context.player(), payload.part()));
		ServerPlayNetworking.registerGlobalReceiver(PortalStepPayload.TYPE, (payload, context) ->
				SlingPortal.stepThrough(context.player(), payload.portal(), payload.to(), payload.yaw(), payload.pitch()));
	}

	/** Tells the player why nothing happened, above the hotbar. */
	private static void explain(ServerPlayer player, CastResult result) {
		switch (result) {
			case LOCKED, NOT_ENOUGH_RESOURCE, OVERHEATED, RESOURCE_DISABLED -> player.sendOverlayMessage(
					Component.translatable("message.mcu.cast." + result.name().toLowerCase(java.util.Locale.ROOT)));
			default -> {
			}
		}
	}

	private static void skillAction(ServerPlayer player, SkillActionPayload payload) {
		HeroProgress before = HeroPowers.progress(player);
		HeroProgress after = before;
		switch (payload.action()) {
			case SkillActionPayload.BUY -> {
				SkillNode node = SkillTree.get(payload.id());
				if (node != null && HeroPowers.has(player, node.path())) after = before.buy(node);
			}
			case SkillActionPayload.ASSIGN -> {
				if (payload.slot() < 0 || payload.slot() >= ActionSlot.values().length) return;
				if (payload.id().isEmpty() || canAssign(player, payload.id())) {
					after = before.assign(ActionSlot.byOrdinal(payload.slot()), payload.id());
				}
			}
			case SkillActionPayload.RESPEC -> after = before.respec(payload.id());
			default -> {
			}
		}
		if (!after.equals(before)) player.setAttached(McuAttachments.HERO_PROGRESS, after);
	}

	private static boolean canAssign(ServerPlayer player, String abilityId) {
		for (SkillNode node : SkillTree.all()) {
			AbilityId ability = node.ability();
			if (ability != null && ability.toString().equals(abilityId)) return HeroPowers.rank(player, node.id()) > 0;
		}
		return false;
	}
}
