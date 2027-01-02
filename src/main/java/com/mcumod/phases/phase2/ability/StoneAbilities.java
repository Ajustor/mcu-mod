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
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.loki.LokiPath;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Infinity Stones. No mortal body can contain them: a bare stone fills the OVERLOAD gauge just by being
 * carried, a contained one only when used. A full gauge bursts, and its bearer is the first victim.
 */
public final class StoneAbilities {

	/** Energy the bearer's body cannot evacuate. Hidden while empty. */
	public static final ResourceType OVERLOAD = ResourceType.register(new ResourceType("infinity_overload", 100f, -0.35f, false, true));

	public static final AbilityId POWER_BLAST = AbilityId.mcu("power_blast");
	public static final AbilityId REALITY_WARP = AbilityId.mcu("reality_warp");
	public static final AbilityId MIND_SWAY = AbilityId.mcu("mind_sway");
	public static final AbilityId TIME_FREEZE = AbilityId.mcu("time_freeze");
	public static final AbilityId SOUL_SIGHT = AbilityId.mcu("soul_sight");
	/** The scepter's own weapon: free, it is what it was made for. */
	public static final AbilityId SCEPTER_BOLT = AbilityId.mcu("scepter_bolt");

	public static final double BOLT_RANGE = 32, SWAY_RANGE = 24;

	/** From empty to the burst in 5 s with a bare stone. */
	private static final float BARE_PER_TICK = 1.35f;
	private static final double BURST_RADIUS = 7;

	private StoneAbilities() {
	}

	public static void register(AbilityRegistry registry) {
		registry.register(new PowerBlast());
		registry.register(new RealityWarp());
		registry.register(new MindSway());
		registry.register(new TimeFreeze());
		registry.register(new SoulSight());
		registry.register(new ScepterBolt());
	}

	public static void update(ServerPlayer player, int period) {
		if (player.isCreative() || player.isSpectator() || SyntheticBody.is(player)) return;
		if (InfinityStone.carriesBare(player)) {
			overload(player, BARE_PER_TICK * period);
			player.sendOverlayMessage(Component.translatable("message.mcu.stone_burns"));
		}
	}

	/** Gods and monsters of gamma bear twice as much. */
	private static boolean isMighty(Player player) {
		return HeroPowers.has(player, HulkAbilities.PATH) || HeroPowers.has(player, ThorAbilities.PATH);
	}

	/** What a power costs: the Mark 85 takes part of it. */
	public static void strain(ServerPlayer player, float amount) {
		if (!SyntheticBody.is(player)) overload(player, NanoGauntlet.absorb(player, amount));
	}

	/** Bodies of metal do not feel the stones at all. */
	public static void overload(ServerPlayer player, float amount) {
		if (player.isCreative() || SyntheticBody.is(player)) return;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES).add(OVERLOAD, isMighty(player) ? amount / 2 : amount);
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

	/** The first living thing one looks at. */
	public static LivingEntity aimed(LivingEntity from, double range) {
		var hit = Combat.alongBeam(from, Combat.lookEnd(from, range), 0.4);
		return hit.isEmpty() ? null : hit.getFirst();
	}

	/** A stone never has to rest: what it does to the body is the only limit. */
	private abstract static class Stone extends PlayerAbility {
		private final InfinityStone stone;
		private final float strain;

		Stone(AbilityId id, InfinityStone stone, float strain) {
			super(id, null, AbilityCost.FREE);
			this.stone = stone;
			this.strain = strain;
		}

		@Override
		protected boolean canUse(Player player) {
			return stone.inHand(player);
		}

		@Override
		protected final boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (!unleash(player, level)) return false;
			strain(player, strain);
			return true;
		}

		/** False: nothing happened, nothing is paid. */
		abstract boolean unleash(ServerPlayer player, ServerLevel level);
	}

	/** Power Stone: a purple wave that tears through everything ahead. */
	private static final class PowerBlast extends Stone {
		PowerBlast() {
			super(POWER_BLAST, InfinityStone.POWER, 38f);
		}

		@Override
		boolean unleash(ServerPlayer player, ServerLevel level) {
			for (LivingEntity e : Combat.inCone(player, 18, 40)) {
				e.hurtServer(level, player.damageSources().indirectMagic(player, player), e instanceof Player ? 10f : 20f);
				Combat.knock(e, player.getLookAngle(), 1.8, 0.5);
			}
			return true;
		}
	}

	/** Reality Stone (Aether): solid ground stops being a certainty for enemies around. */
	private static final class RealityWarp extends Stone {
		RealityWarp() {
			super(REALITY_WARP, InfinityStone.REALITY, 34f);
		}

		@Override
		boolean unleash(ServerPlayer player, ServerLevel level) {
			for (LivingEntity e : Combat.inRadius(player, player.position(), 11)) {
				e.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 60, 1, false, true));
				e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 2, false, true));
				e.setDeltaMovement(Vec3.ZERO);
			}
			return true;
		}
	}

	/** Mind Stone: whoever one looks at fights at one's side for a minute. */
	private static final class MindSway extends Stone {
		MindSway() {
			super(MIND_SWAY, InfinityStone.MIND, 26f);
		}

		@Override
		boolean unleash(ServerPlayer player, ServerLevel level) {
			LivingEntity target = aimed(player, SWAY_RANGE);
			if (target == null) return false;
			if (!(target instanceof Mob mob) || !MindControl.canSway(target)) {
				player.sendOverlayMessage(Component.translatable("message.mcu.strong_mind", target.getDisplayName()));
				return false;
			}
			MindControl.sway(mob, player, MindControl.LASTS);
			level.sendParticles(ParticleTypes.ENCHANT, mob.getX(), mob.getEyeY() + 0.4, mob.getZ(), 40, 0.3, 0.3, 0.3, 0.6);
			player.sendOverlayMessage(Component.translatable("message.mcu.swayed", mob.getDisplayName()));
			return true;
		}
	}

	/** Time Stone without the Eye: no spell to tame it, it costs what the others do. */
	private static final class TimeFreeze extends Stone {
		TimeFreeze() {
			super(TIME_FREEZE, InfinityStone.TIME, 42f);
		}

		@Override
		boolean unleash(ServerPlayer player, ServerLevel level) {
			MysticAbilities.stopTime(player, level);
			return true;
		}
	}

	/** Soul Stone: every living soul around shows through walls, on the screen of its bearer alone. */
	private static final class SoulSight extends Stone {
		SoulSight() {
			super(SOUL_SIGHT, InfinityStone.SOUL, 18f);
		}

		@Override
		boolean unleash(ServerPlayer player, ServerLevel level) {
			return true;
		}
	}

	private static final class ScepterBolt extends PlayerAbility {
		ScepterBolt() {
			super(SCEPTER_BOLT, null, AbilityCost.free(16));
		}

		@Override
		protected boolean canUse(Player player) {
			return SoldierAbilities.handHolding(player, Phase2Items.LOKI_SCEPTER) != null;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity target = aimed(player, BOLT_RANGE);
			if (target != null) {
				target.hurtServer(level, player.damageSources().indirectMagic(player, player), HeroPowers.damage(player, LokiPath.PATH, 8f));
				Combat.knock(target, player.getLookAngle(), 0.9, 0.25);
			}
			return true;
		}
	}
}
