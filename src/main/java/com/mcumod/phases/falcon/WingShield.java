package com.mcumod.phases.falcon;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase1.ability.HeroStats;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Both wings folded in front for as long as the key is held: no shot from ahead gets through. A blow does, and so does whatever comes from behind. */
public final class WingShield {

	private static final float UPKEEP = 0.75f;
	private static final double FRONT = 0.2, SLOWER = -0.4;
	private static final Identifier SLOW = McuMod.id("wing_shield");

	private WingShield() {
	}

	static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !(victim instanceof ServerPlayer player) || !stops(player, source));
	}

	/** Known to everybody. */
	public static boolean isUp(Player player) {
		return player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(Falcon.SHIELD.toString());
	}

	private static boolean stops(ServerPlayer player, DamageSource source) {
		Vec3 from = source.getSourcePosition();
		if (from == null || !isUp(player) || !source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypeTags.IS_EXPLOSION)) return false;
		if (source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		Vec3 ahead = Vec3.directionFromRotation(0f, player.getYRot());
		if (from.subtract(player.position()).multiply(1, 0, 1).normalize().dot(ahead) < FRONT) return false;
		Vec3 at = player.position().add(ahead.scale(0.8)).add(0, 1.1, 0);
		player.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.25, 0.35, 0.25, 0.12);
		FalconFlight.sound(player, SoundEvents.SHIELD_BLOCK.value(), 0.9f, 1.4f);
		return true;
	}

	static final class Shield extends PlayerAbility.Channeled {
		Shield() {
			super(Falcon.SHIELD, Falcon.PATH, new AbilityCost(ResourceType.STAMINA, 4f, 0f, 8), new AbilityCost(ResourceType.STAMINA, UPKEEP, 0f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return Falcon.isReady(player) && !player.isFallFlying();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			HeroStats.set(player, Attributes.MOVEMENT_SPEED, SLOW, true, SLOWER, Operation.ADD_MULTIPLIED_TOTAL);
			FalconFlight.sound(player, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.9f, 1.2f);
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			return canUse(player);
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			ctx.caster().handle(ServerPlayer.class).ifPresent(player -> HeroStats.set(player, Attributes.MOVEMENT_SPEED, SLOW, false, SLOWER, Operation.ADD_MULTIPLIED_TOTAL));
		}
	}
}
