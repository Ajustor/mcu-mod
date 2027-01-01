package com.mcumod.phases.chaos;

import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The shield all around her, as long as the key is held and there is magic for it; and what she gives of it to her friends. */
public final class Ward {

	private Ward() {
	}

	public static boolean holds(Player player) {
		return player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(ChaosPath.SHIELD.toString());
	}

	/** Whether that blow stops there. What comes from nowhere goes through: hunger, a fall, the void. */
	static boolean stops(LivingEntity victim, DamageSource source, float amount) {
		if (!(victim.level() instanceof ServerLevel level) || amount <= 0 || source.getSourcePosition() == null && !source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		for (ServerPlayer one : level.players()) {
			if (!holds(one) || source.getEntity() == one) continue;
			boolean own = one == victim;
			if (!own && (HeroPowers.rank(one, ChaosPath.SHARED) == 0 || one.distanceTo(victim) > ChaosRules.SHARED || !Combat.isFriend(one, victim))) continue;
			ResourcePool pool = one.getAttachedOrCreate(McuAttachments.RESOURCES);
			float cost = ChaosRules.shieldCost(amount);
			if (!pool.canAfford(ResourceType.MYSTIC_MANA, cost)) continue;
			one.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.MYSTIC_MANA, -cost));
			Vec3 middle = victim.getBoundingBox().getCenter(), from = source.getSourcePosition(), way = from == null ? Vec3.ZERO : from.subtract(middle);
			ChaosFx.show(level, ChaosFx.Kind.WARD, one, null, middle, middle.add(way.lengthSqr() < 1e-3 ? Vec3.ZERO : way.normalize().scale(1.3)), own ? 1 : 0.6);
			level.playSound(null, victim.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1f, 0.6f);
			return true;
		}
		return false;
	}

	/** Everybody around who is with them, themselves included. */
	static void give(ServerPlayer player, ServerLevel level) {
		int rank = HeroPowers.rank(player, ChaosPath.WIDE);
		double reach = ChaosRules.aegis(rank);
		ChaosFx.show(level, ChaosFx.Kind.AEGIS, player, reach);
		for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach), e -> e.isAlive() && !e.isSpectator() && e.distanceTo(player) <= reach && (e == player || Combat.isFriend(player, e)))) {
			one.heal(ChaosRules.heals(rank));
			one.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ChaosRules.WARDED, 1, false, true), player);
			one.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, ChaosRules.WARDED / 2, 0, false, true), player);
			if (one != player) ChaosFx.show(level, ChaosFx.Kind.WARD, null, null, one.getBoundingBox().getCenter(), one.getBoundingBox().getCenter(), 1);
		}
	}
}
