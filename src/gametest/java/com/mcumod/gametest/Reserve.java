package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.InputRouter;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.network.SkillActionPayload;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/**
 * What a suit or a power offers besides the six keys, as a player gets to it: on the key where it went by itself, or else put on one with the
 * request the skill screen sends. The server answers it like any other. {@code skills} does it with the mouse.
 */
final class Reserve {

	private static final List<ActionSlot> FREE = List.of(ActionSlot.SLOT_5, ActionSlot.SLOT_6, ActionSlot.UTILITY, ActionSlot.ULTIMATE, ActionSlot.SECONDARY, ActionSlot.PRIMARY);
	/** Where each place was last found, to let go of the same key. */
	private static final Map<ActionSlot, ActionSlot> LAST = new EnumMap<>(ActionSlot.class);

	private Reserve() {
	}

	/** The key that does what is offered there now. One that did nothing, or something in reserve too, is taken first; then the fifth. */
	static KeyMapping key(ClientGameTestContext ctx, ActionSlot place) {
		AbilityId[] wanted = new AbilityId[1];
		for (int i = 0; i < 40 && wanted[0] == null; i++) {
			wanted[0] = ctx.computeOnClient(mc -> McuCore.INPUT_ROUTER.equipment(new PlayerCaster(mc.player), place).map(AbilityProvider.Grant::ability).orElse(null));
			if (wanted[0] == null) ctx.waitTick(); // put on by the server a moment ago
		}
		if (wanted[0] == null) throw new IllegalStateException("Nothing is offered on " + place);
		return remember(place, slot(ctx, wanted[0]));
	}

	static KeyMapping key(ClientGameTestContext ctx, AbilityId wanted) {
		return McuKeyMappings.key(slot(ctx, wanted));
	}

	/** On a key, what a press of it does; on the other places, what is offered there. Empty for nothing. */
	static String now(Player player, ActionSlot slot) {
		PlayerCaster caster = new PlayerCaster(player);
		InputRouter router = McuCore.INPUT_ROUTER;
		return (slot.isKey() ? router.resolve(caster, slot) : router.equipment(caster, slot)).map(grant -> grant.ability().path()).orElse("");
	}

	private static ActionSlot slot(ClientGameTestContext ctx, AbilityId wanted) {
		InputRouter router = McuCore.INPUT_ROUTER;
		ActionSlot there = ctx.computeOnClient(mc -> doing(mc, wanted));
		if (there != null) return there;
		ActionSlot key = ctx.computeOnClient(mc -> {
			PlayerCaster caster = new PlayerCaster(mc.player);
			return FREE.stream().filter(one -> {
				Optional<AbilityId> does = router.standing(caster, one).map(AbilityProvider.Grant::ability);
				return does.isEmpty() || !does.equals(router.equipment(caster, one).map(AbilityProvider.Grant::ability));
			}).findFirst().orElse(ActionSlot.SLOT_5);
		});
		ctx.runOnClient(mc -> ClientPlayNetworking.send(new SkillActionPayload(SkillActionPayload.ASSIGN, wanted.toString(), key.ordinal())));
		for (int i = 0; i < 200 && ctx.computeOnClient(mc -> doing(mc, wanted)) != key; i++) ctx.waitTick();
		McuMod.LOGGER.info("[reserve] {} put on {}: {}", wanted, key, ctx.computeOnClient(mc -> doing(mc, wanted)));
		return key;
	}

	/** The one {@link #key} gave last for it. */
	static KeyMapping last(ActionSlot place) {
		return McuKeyMappings.key(LAST.get(place));
	}

	private static KeyMapping remember(ActionSlot place, ActionSlot key) {
		LAST.put(place, key);
		return McuKeyMappings.key(key);
	}

	private static ActionSlot doing(Minecraft mc, AbilityId ability) {
		return ActionSlot.keys().stream().filter(key -> McuCore.INPUT_ROUTER.standing(new PlayerCaster(mc.player), key).filter(grant -> grant.ability().equals(ability)).isPresent()).findFirst().orElse(null);
	}
}
