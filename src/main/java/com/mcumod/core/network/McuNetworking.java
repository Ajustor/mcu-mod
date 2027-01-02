package com.mcumod.core.network;

import com.mcumod.assistant.OrderPayload;
import com.mcumod.assistant.Orders;
import com.mcumod.assistant.ReplyPayload;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.octopus.Octopus;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CastResult;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.item.ThrowableWeapon;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.KeyAssignment;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.StartingPower;
import com.mcumod.phases.phase1.ability.FlightBoost;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase2.ability.ModularSuit;
import com.mcumod.phases.phase2.ability.PortalPlaces;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.symbiote.Symbiote;
import com.mcumod.phases.phase2.stone.GauntletAbilities;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.ability.WallCrawl;
import com.mcumod.phases.phase3.space.Benatar;
import com.mcumod.phases.phase3.space.ShipCrossingPayload;
import com.mcumod.phases.phase3.space.SpaceCrossingPayload;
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
		PayloadTypeRegistry.serverboundPlay().register(PortalWorldLeftPayload.TYPE, PortalWorldLeftPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SuitPartPayload.TYPE, SuitPartPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SuitStonePayload.TYPE, SuitStonePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(StonePickPayload.TYPE, StonePickPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(OpenGearPayload.TYPE, OpenGearPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ArmsLiftPayload.TYPE, ArmsLiftPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(FlightBoostPayload.TYPE, FlightBoostPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ToggleHelmetPayload.TYPE, ToggleHelmetPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ThrowWeaponPayload.TYPE, ThrowWeaponPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ChooseStartPayload.TYPE, ChooseStartPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenStartPayload.TYPE, OpenStartPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RenounceRefusedPayload.TYPE, RenounceRefusedPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenDestinationsPayload.TYPE, OpenDestinationsPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BifrostTravelPayload.TYPE, BifrostTravelPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PortalWorldOpenPayload.TYPE, PortalWorldOpenPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PortalWorldPayload.TYPE, PortalWorldPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PortalWorldClosePayload.TYPE, PortalWorldClosePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PortalStepPayload.TYPE, PortalStepPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GripPayload.TYPE, GripPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CastEventPayload.TYPE, CastEventPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(GhostsPayload.TYPE, GhostsPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ShipCrossingPayload.TYPE, ShipCrossingPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SpaceCrossingPayload.TYPE, SpaceCrossingPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ZonesPayload.TYPE, ZonesPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(OrderPayload.TYPE, OrderPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ReplyPayload.TYPE, ReplyPayload.CODEC);

		// Fabric runs play payload handlers on the server thread.
		ServerPlayNetworking.registerGlobalReceiver(ActivateSlotPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!payload.slot().isKey()) return; // the reserve is offered, never pressed
			if (player.isAlive() && Astral.is(player)) {
				Astral.key(player, McuCore.INPUT_ROUTER.resolve(new ServerPlayerCaster(player), payload.slot()).map(AbilityProvider.Grant::ability).orElse(null));
				return;
			}
			if (!player.isAlive() || player.isSpectator()) return;
			if (Benatar.carries(player)) {
				if (payload.slot() == ActionSlot.PRIMARY && com.mcumod.phases.phase3.crew.Crews.open(player)) return;
				player.sendOverlayMessage(Component.translatable("message.mcu.ship_powers"));
				return;
			}
			ServerPlayerCaster caster = new ServerPlayerCaster(player);
			CastResult result = McuCore.PIPELINE.castSlot(caster, payload.slot());
			// A weapon that is already there does not have to be called: nothing to say.
			if (result == CastResult.UNKNOWN_ABILITY && caster.assigned(payload.slot()).filter(ability -> !ability.equals(ThorAbilities.CALL)).isPresent()) {
				player.sendOverlayMessage(Component.translatable("message.mcu.cast.no_gear",
						Component.translatable("skill.mcu." + caster.assigned(payload.slot()).get().path())));
			}
			explain(player, result);
			Octopus.explain(player, payload.slot(), result);
			com.mcumod.phases.falcon.Falcon.explain(player, payload.slot(), result);
			com.mcumod.phases.hawkeye.Hawkeye.explain(player, payload.slot(), result);
		});
		ServerPlayNetworking.registerGlobalReceiver(ReleaseSlotPayload.TYPE, (payload, context) -> {
			if (!payload.slot().isKey()) return;
			Astral.released(context.player());
			McuCore.PIPELINE.channels().release(new ServerPlayerCaster(context.player()), payload.slot());
		});
		ServerPlayNetworking.registerGlobalReceiver(SkillActionPayload.TYPE, (payload, context) ->
				skillAction(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(DestinationPayload.TYPE, (payload, context) ->
				PortalPlaces.handle(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(SuitPartPayload.TYPE, (payload, context) -> {
			if (payload.nano()) NanoSuit.toggle(context.player(), payload.part());
			else ModularSuit.toggle(context.player(), payload.part());
		});
		ServerPlayNetworking.registerGlobalReceiver(SuitStonePayload.TYPE, (payload, context) -> NanoGauntlet.toggle(context.player(), payload.stone()));
		ServerPlayNetworking.registerGlobalReceiver(StonePickPayload.TYPE, (payload, context) -> explain(context.player(), GauntletAbilities.pick(context.player(), payload.stone())));
		ServerPlayNetworking.registerGlobalReceiver(ChooseStartPayload.TYPE, (payload, context) -> StartingPower.choose(context.player(), payload.path()));
		ServerPlayNetworking.registerGlobalReceiver(OpenGearPayload.TYPE, (payload, context) -> Gear.open(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(FlightBoostPayload.TYPE, (payload, context) -> FlightBoost.hold(context.player(), payload.held()));
		ServerPlayNetworking.registerGlobalReceiver(ArmsLiftPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (player.isAlive() && !player.isSpectator() && !Astral.is(player) && !Benatar.carries(player)) Octopus.lift(player);
		});
		ServerPlayNetworking.registerGlobalReceiver(ToggleHelmetPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!player.isAlive() || player.isSpectator()) return;
			boolean calls = Symbiote.lives(player) && !player.isShiftKeyDown(); // whoever shares their body crouches for what they wear on their head
			if (calls && !Symbiote.isArmoured(player)) Symbiote.toggle(player); // in an armour it cannot come out: the key is that of the helmet again
			else if (SuitTraits.toggleHelmet(player)) new ServerPlayerCaster(player).emitCastEvent(SuitWeapons.OPEN_HELMET, ActionSlot.SLOT_8);
			else if (calls) Symbiote.toggle(player); // says why
			else if (!com.mcumod.phases.phase2.synth.VisionStone.toggleShown(player) && !com.mcumod.phases.phase2.synth.Infinite.toggleMask(player) && !com.mcumod.phases.skull.RedFace.toggle(player)) player.sendOverlayMessage(Component.translatable("message.mcu.no_helmet"));
		});
		ServerPlayNetworking.registerGlobalReceiver(ThrowWeaponPayload.TYPE, (payload, context) -> {
			if (!Astral.is(context.player())) ThrowableWeapon.launch(context.player());
		});
		ServerPlayNetworking.registerGlobalReceiver(OrderPayload.TYPE, (payload, context) -> Orders.handle(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(GripPayload.TYPE, (payload, context) -> WallCrawl.ask(context.player(), payload.surface()));
		ServerPlayNetworking.registerGlobalReceiver(PortalStepPayload.TYPE, (payload, context) ->
				SlingPortal.stepThrough(context.player(), payload.portal(), payload.to(), payload.yaw(), payload.pitch()));
	}

	/** Tells the player why nothing happened, above the hotbar. */
	/** Why nothing came of it, if nothing did. */
	public static void explain(ServerPlayer player, CastResult result) {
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
				ActionSlot slot = ActionSlot.byOrdinal(payload.slot());
				if (!slot.isKey()) return;
				if (payload.id().isEmpty()) after = before.assign(slot, "");
				else if (canAssign(player, payload.id())) {
					after = KeyAssignment.put(McuCore.INPUT_ROUTER, new ServerPlayerCaster(player), before, slot, AbilityId.parse(payload.id()));
				}
			}
			case SkillActionPayload.RESPEC -> {
				if (!HeroExperience.isFighting(player)) after = before.respec(payload.id());
			}
			case SkillActionPayload.RENOUNCE -> {
				Renunciation.ask(player, payload.id());
				return;
			}
			default -> {
			}
		}
		if (!after.equals(before)) player.setAttached(McuAttachments.HERO_PROGRESS, after);
	}

	/** A learned skill, or anything the equipment offers right now. */
	private static boolean canAssign(ServerPlayer player, String abilityId) {
		ServerPlayerCaster caster = new ServerPlayerCaster(player);
		if (McuCore.INPUT_ROUTER.offers(caster).stream().anyMatch(offered -> offered.toString().equals(abilityId))) return true;
		for (SkillNode node : SkillTree.all()) {
			AbilityId ability = SkillTree.onKey(node);
			if (ability != null && ability.toString().equals(abilityId)) return HeroPowers.rank(player, node.id()) > 0;
		}
		return false;
	}
}
