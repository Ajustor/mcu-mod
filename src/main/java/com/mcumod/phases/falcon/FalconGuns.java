package com.mcumod.phases.falcon;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.phases.story.entity.EnergyBolt;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Two short machine pistols, one in each hand, that fire in turn for as long as the key is held: on foot, in the air, and in a dive. */
final class FalconGuns {

	private static final int EVERY = 2;
	private static final float BLOW = 1.8f, PLAYERS = 0.5f, UPKEEP = 0.9f;
	private static final double SPEED = 3.4, SPREAD = 0.018;

	private FalconGuns() {
	}

	static final class Guns extends PlayerAbility.Channeled {
		Guns() {
			super(Falcon.GUNS, Falcon.PATH, new AbilityCost(ResourceType.STAMINA, 2f, 0f, 6), new AbilityCost(ResourceType.STAMINA, UPKEEP, 0f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return Falcon.isReady(player) && !WingShield.isUp(player);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (!canUse(player)) return false;
			if (tick % EVERY != 0) return true;
			int hand = tick / EVERY % 2 == 0 ? 1 : -1;
			Vec3 look = player.getLookAngle(), right = Vec3.directionFromRotation(0, player.getYRot() + 90), eye = player.getEyePosition();
			Vec3 from = eye.add(look.scale(0.7)).add(right.scale(0.28 * hand)).add(0, -0.2, 0);
			// As fast for whoever flies behind it as for whoever stands.
			double speed = SPEED + (player.isFallFlying() ? player.getKnownMovement().length() : 0);
			Vec3 at = eye.add(look.scale(32)).add(player.getRandom().nextGaussian() * SPREAD * 32, player.getRandom().nextGaussian() * SPREAD * 32, player.getRandom().nextGaussian() * SPREAD * 32);
			EnergyBolt.fire(level, player, from, at, speed, com.mcumod.core.progression.HeroPowers.damage(player, Falcon.PATH, BLOW), 0, EnergyBolt.SHIELD).volley(PLAYERS);
			FalconFlight.sound(player, SoundEvents.FIREWORK_ROCKET_BLAST, 0.45f, 1.7f + 0.1f * hand);
			return true;
		}
	}
}
