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
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.phases.loki.Vanish;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.ability.PantherTactics;
import com.mcumod.phases.story.item.Illusion;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** S.H.I.E.L.D. agent: infiltration and gadgets. No super power, only training and equipment. */
public final class AgentAbilities {

	public static final String PATH = "agent";
	public static final AbilityId STEALTH = AbilityId.mcu("stealth");
	public static final AbilityId BITE = AbilityId.mcu("widow_bite");
	public static final AbilityId GRAPPLE = AbilityId.mcu("grapple");
	public static final String AMBUSH = "ambush";

	private static final float STEALTH_PER_TICK = 0.85f;
	public static final double GRAPPLE_RANGE = 40;

	private AgentAbilities() {
	}

	public static void register(AbilityRegistry registry) {
		registry.register(new Stealth());
		registry.register(new Bite());
		registry.register(new Grapple());
		AgentTactics.register(registry);
		// Being hit or striking breaks the cover; the first blow from the shadows hurts more.
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (victim instanceof ServerPlayer player && isHidden(player)) reveal(player);
			if (!(source.getEntity() instanceof ServerPlayer player) || !isHidden(player) || victim == player || PantherTactics.isBleeding()) return;
			int rank = HeroPowers.rank(player, AgentTactics.TACTICIAN) > 0 ? 0 : HeroPowers.rank(player, AMBUSH);
			reveal(player); // before the extra damage, or it would trigger itself
			if (rank > 0 && victim.isAlive()) {
				Combat.burn(victim, player.level(), player.damageSources().playerAttack(player), 4f * rank);
			}
		});
	}

	public static boolean isHidden(Player player) {
		return player.getAttachedOrElse(McuAttachments.STEALTH, false);
	}

	static void hide(ServerPlayer player, ServerLevel level) {
		player.setAttached(McuAttachments.STEALTH, true);
		for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48), m -> m.getTarget() == player)) mob.setTarget(null);
	}

	public static void reveal(ServerPlayer player) {
		player.setAttached(McuAttachments.STEALTH, false);
		player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.4f, 1.8f);
	}

	/** Batched upkeep. */
	public static void update(ServerPlayer player, int period) {
		if (!isHidden(player) || Illusion.hides(player) || Vanish.is(player) || com.mcumod.phases.winter.Smoke.is(player)) return;
		float saving = 1f - Math.min(0.6f, HeroPowers.bonus(player, PATH, Passive.COST));
		if (HeroPowers.rank(player, AgentTactics.BLACK_WIDOW) > 0) saving /= 2;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES)
				.add(ResourceType.STAMINA, -STEALTH_PER_TICK * saving * period);
		if (!player.isCreative()) player.setAttached(McuAttachments.RESOURCES, pool);
		if (pool.get(ResourceType.STAMINA) <= 0f || !HeroPowers.has(player, PATH)) reveal(player);
	}

	static AbilityCost stamina(float amount, int cooldown) {
		return new AbilityCost(ResourceType.STAMINA, amount, 0f, cooldown);
	}

	/** Toggle. Retro-reflective panels: neither mobs nor players see the agent. */
	private static final class Stealth extends PlayerAbility {
		Stealth() {
			super(STEALTH, PATH, stamina(10f, 30));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, PATH) && !HeroPowers.profile(player).transformed();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (isHidden(player)) {
				reveal(player);
				return true;
			}
			hide(player, level);
			return true;
		}
	}

	/** Widow's Bite: an electric discharge that stuns the closest enemy ahead, and a few more once that is learnt. */
	private static final class Bite extends PlayerAbility {
		Bite() {
			super(BITE, PATH, stamina(20f, 30));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, PATH) && MysticAbilities.carries(player, Phase2Items.WIDOW_BITE);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			List<LivingEntity> targets = Combat.inCone(player, 9, 25);
			if (targets.isEmpty()) return false;
			for (LivingEntity target : targets.subList(0, Math.min(targets.size(), 1 + HeroPowers.rank(player, AgentTactics.CHAIN)))) {
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 6, false, false));
				target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 2, false, false));
				target.hurtServer(level, player.damageSources().playerAttack(player), HeroPowers.damage(player, PATH, 6f));
			}
			return true;
		}
	}

	/** Off the ground and towards that point, without getting hurt on landing. */
	public static void reel(ServerPlayer player, Vec3 to) {
		Vec3 pull = to.subtract(player.position());
		player.setDeltaMovement(pull.normalize().scale(Math.min(2.6, 0.6 + pull.length() * 0.1)).add(0, 0.35, 0));
		player.syncVelocity = true;
		FallGuard.protect(player, 80);
	}

	private static final class Grapple extends PlayerAbility {
		Grapple() {
			super(GRAPPLE, PATH, stamina(15f, 25));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, PATH) && MysticAbilities.carries(player, Phase2Items.GRAPPLE_GUN);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vec3 end = Combat.lookEnd(player, GRAPPLE_RANGE);
			if (level.noCollision(AABB.ofSize(end, 0.3, 0.3, 0.3))) return false; // nothing to hold on to
			reel(player, end);
			return true;
		}
	}
}
