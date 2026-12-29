package com.mcumod.client.fx;

import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

/** Leaving the ground behind a weapon of Thor: a gust, and none of the fire of a suit. */
public final class ThorFlightFx {

	private ThorFlightFx() {
	}

	/** Nothing for whoever takes off otherwise. */
	public static void takeOff(ClientLevel level, Player player) {
		InteractionHand hand = HoverFlight.isPulled(player) ? ThorAbilities.hand(player) : null;
		if (hand == null || ForeignWorlds.isActing()) return;
		if (player.getItemInHand(hand).is(Phase1Items.MJOLNIR)) spinAtTakeOff(level, player, hand);
		if (level.noCollision(player, player.getBoundingBox().move(0, -2.5, 0))) return; // already high up: no ground to sweep
		CastFxHandler.ring(level, player, ParticleTypes.CLOUD, 28, 0.32);
		CastFxHandler.ring(level, player, ParticleTypes.POOF, 14, 0.18);
		CastFxHandler.sound(level, player, SoundEvents.WIND_CHARGE_BURST.value(), 0.5f, 0.75f);
	}

	/** The place for the short spin of Mjolnir as it leaves the ground: called once, for everybody who sees it. */
	private static void spinAtTakeOff(ClientLevel level, Player player, InteractionHand hand) {
	}
}
