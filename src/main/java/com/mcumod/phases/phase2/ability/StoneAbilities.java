package com.mcumod.phases.phase2.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase2.item.Phase2Items;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

/**
 * First Infinity Stones. No mortal body can contain them: a bare stone fills the OVERLOAD gauge just by being
 * carried, a contained one only when used. A full gauge bursts, and its bearer is the first victim.
 */
public final class StoneAbilities {

	/** Energy the bearer's body cannot evacuate. Hidden while empty. */
	public static final ResourceType OVERLOAD = ResourceType.register(new ResourceType("infinity_overload", 100f, -0.35f, false, true));

	public static final AbilityId POWER_BLAST = AbilityId.mcu("power_blast");
	public static final AbilityId REALITY_WARP = AbilityId.mcu("reality_warp");

	/** From empty to the burst in 5 s with a bare stone. */
	private static final float BARE_PER_TICK = 1.35f;
	private static final double BURST_RADIUS = 7;

	private StoneAbilities() {
	}

	public static void register(AbilityRegistry registry) {
		registry.register(new PowerBlast());
		registry.register(new RealityWarp());
	}

	public static void update(ServerPlayer player, int period) {
		if (player.isCreative() || player.isSpectator()) return;
		if (MysticAbilities.carries(player, Phase2Items.POWER_STONE) || MysticAbilities.carries(player, Phase2Items.REALITY_STONE)) {
			overload(player, BARE_PER_TICK * period);
			player.sendOverlayMessage(Component.translatable("message.mcu.stone_burns"));
		}
	}

	private static void overload(ServerPlayer player, float amount) {
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES).add(OVERLOAD, amount);
		if (pool.isSaturated(OVERLOAD)) {
			pool = pool.add(OVERLOAD, -OVERLOAD.max());
			burst(player);
		}
		player.setAttached(McuAttachments.RESOURCES, pool);
	}

	private static void burst(ServerPlayer player) {
		ServerLevel level = player.level();
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, player.getX(), player.getY() + 1, player.getZ(), 1, 0, 0, 0, 0);
		level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.5f, 0.6f);
		Combat.shockwave(player, player.damageSources().indirectMagic(player, player), player.position(), BURST_RADIUS, 14f, 1.5, e -> { });
		player.hurtServer(level, player.damageSources().magic(), 10f);
	}

	private abstract static class Stone extends PlayerAbility {
		private final Item contained;
		private final Item bare;
		private final float strain;

		Stone(AbilityId id, Item contained, Item bare, float strain, int cooldown) {
			super(id, null, AbilityCost.free(cooldown));
			this.contained = contained;
			this.bare = bare;
			this.strain = strain;
		}

		@Override
		protected boolean canUse(Player player) {
			return SoldierAbilities.handHolding(player, contained) != null || SoldierAbilities.handHolding(player, bare) != null;
		}

		@Override
		protected final boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			unleash(player, level);
			if (!player.isCreative()) overload(player, strain);
			return true;
		}

		abstract void unleash(ServerPlayer player, ServerLevel level);
	}

	/** Power Stone: a purple wave that tears through everything ahead. */
	private static final class PowerBlast extends Stone {
		PowerBlast() {
			super(POWER_BLAST, Phase2Items.POWER_ORB, Phase2Items.POWER_STONE, 38f, 30);
		}

		@Override
		void unleash(ServerPlayer player, ServerLevel level) {
			for (LivingEntity e : Combat.inCone(player, 18, 28)) {
				e.hurtServer(level, player.damageSources().indirectMagic(player, player), 20f);
				Combat.knock(e, player.getLookAngle(), 1.8, 0.5);
			}
		}
	}

	/** Reality Stone (Aether): solid ground stops being a certainty for enemies around. */
	private static final class RealityWarp extends Stone {
		RealityWarp() {
			super(REALITY_WARP, Phase2Items.AETHER_VESSEL, Phase2Items.REALITY_STONE, 34f, 80);
		}

		@Override
		void unleash(ServerPlayer player, ServerLevel level) {
			for (LivingEntity e : Combat.inRadius(player, player.position(), 11)) {
				e.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 60, 1, false, true));
				e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 2, false, true));
				e.setDeltaMovement(Vec3.ZERO);
			}
		}
	}
}
