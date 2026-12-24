package com.mcumod.phases.phase1.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode.Passive;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Hulk, driven by the RAGE gauge: it slowly simmers, jumps when hurt, and burns while transformed. At zero the
 * player turns back. No armour fits him.
 */
public final class HulkAbilities {

	public static final String PATH = "hulk";
	/** Anger. Hidden until the gamma serum is drunk. */
	public static final ResourceType RAGE = ResourceType.register(new ResourceType("rage", 100f, 0.1f, false, false));

	public static final AbilityId TRANSFORM = AbilityId.mcu("hulk_transform");
	public static final AbilityId CLAP = AbilityId.mcu("thunderclap");
	public static final AbilityId LEAP = AbilityId.mcu("hulk_leap");
	public static final AbilityId SMASH = AbilityId.mcu("ground_smash");

	public static final float RAGE_TO_TRANSFORM = 50f;
	/** Net of regeneration: about 25 s from a full gauge, more in a fight. */
	private static final float RAGE_PER_TICK = 0.3f;
	private static final float RAGE_PER_DAMAGE = 3f;

	/** Becoming the Hulk, in ticks: three surges, then the roar. Shrinking is one breath. */
	public static final int GROW = 34, SHRINK = 24;
	private static final int[] SURGES = {3, 13, 23};
	/** Added to an ordinary size of 1. */
	public static final float SIZE = 0.55f;
	/** When those who are changing size right now started to. Anybody else has their final size. */
	private static final Map<ServerPlayer, Integer> CHANGING = new WeakHashMap<>();

	private HulkAbilities() {
	}

	public static boolean isSurge(long age) {
		for (int surge : SURGES) if (surge == age) return true;
		return false;
	}

	/** 0 an ordinary body, 1 the Hulk; both sides follow the same curve. */
	public static float bulk(boolean growing, float age) {
		if (!growing) return 1f - (float) Mth.smoothstep(Mth.clamp(age / SHRINK, 0f, 1f));
		float grown = 0f;
		for (int surge : SURGES) grown += (float) Mth.smoothstep(Mth.clamp((age - surge) / 8f, 0f, 1f));
		return grown / SURGES.length;
	}

	/** What the change adds to the player's size at this instant. */
	static float size(ServerPlayer player) {
		Integer since = CHANGING.get(player);
		return SIZE * (since == null ? isHulk(player) ? 1f : 0f : bulk(isHulk(player), player.tickCount - since));
	}

	private static void turn(ServerPlayer player, boolean hulk) {
		if (isHulk(player) == hulk) return;
		player.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(player).withTransformed(hulk));
		if (player.isAlive()) CHANGING.put(player, player.tickCount);
		HeroStats.update(player);
	}

	private static void grow() {
		for (ServerPlayer player : List.copyOf(CHANGING.keySet())) {
			if (player.tickCount - CHANGING.get(player) > GROW) CHANGING.remove(player);
			HeroStats.size(player);
		}
	}

	public static void register(AbilityRegistry registry) {
		registry.register(new Transform());
		registry.register(new Clap());
		registry.register(new Leap());
		registry.register(new Smash());
		FallGuard.always(HulkAbilities::isHulk);
		ServerTickEvents.END_SERVER_TICK.register(server -> grow());
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (victim instanceof ServerPlayer player && HeroPowers.has(player, PATH)) anger(player, taken * RAGE_PER_DAMAGE);
			if (source.getEntity() instanceof ServerPlayer player && isHulk(player) && victim != player) anger(player, 1.5f);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (victim instanceof ServerPlayer player && isHulk(player)) calm(player);
		});
	}

	public static boolean isHulk(Player player) {
		HeroProfile profile = HeroPowers.profile(player);
		return profile.transformed() && profile.has(PATH);
	}

	/** Batched every {@code period} ticks. */
	public static void update(ServerPlayer player, int period) {
		if (!HeroPowers.has(player, PATH)) return;
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (!pool.isEnabled(RAGE)) player.setAttached(McuAttachments.RESOURCES, pool = pool.setEnabled(RAGE, true));
		if (!isHulk(player)) return;
		float control = 1f - Math.min(0.6f, HeroPowers.bonus(player, PATH, Passive.COST));
		ResourcePool next = pool.add(RAGE, -RAGE_PER_TICK * control * period);
		if (!player.isCreative()) player.setAttached(McuAttachments.RESOURCES, next);
		if (next.get(RAGE) <= 0f || wearsArmor(player)) calm(player);
	}

	private static void anger(ServerPlayer player, float amount) {
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (pool.isEnabled(RAGE)) player.setAttached(McuAttachments.RESOURCES, pool.add(RAGE, amount));
	}

	public static void calm(ServerPlayer player) {
		turn(player, false);
	}

	private static boolean wearsArmor(Player player) {
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			if (!player.getItemBySlot(slot).isEmpty()) return true;
		}
		return false;
	}

	private static AbilityCost rage(float amount, int cooldown) {
		return new AbilityCost(RAGE, amount, 0f, cooldown);
	}

	/** Toggle. Turning into the Hulk needs {@link #RAGE_TO_TRANSFORM} rage and no armour. */
	private static final class Transform extends PlayerAbility {
		Transform() {
			super(TRANSFORM, PATH, rage(0f, 40));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, PATH);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (isHulk(player)) {
				calm(player);
				return true;
			}
			if (wearsArmor(player)) {
				player.sendOverlayMessage(Component.translatable("message.mcu.hulk_armor"));
				return false;
			}
			if (!player.isCreative() && ctx.caster().resources().get(RAGE) < RAGE_TO_TRANSFORM) {
				player.sendOverlayMessage(Component.translatable("message.mcu.hulk_calm"));
				return false;
			}
			turn(player, true);
			player.heal(20f);
			return true;
		}
	}

	private static final class Clap extends PlayerAbility {
		Clap() {
			super(CLAP, PATH, rage(5f, 40));
		}

		@Override
		protected boolean canUse(Player player) {
			return isHulk(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.inCone(player, 10, 40)) {
				e.hurtServer(level, player.damageSources().playerAttack(player), HeroPowers.damage(player, PATH, 6f));
				Combat.knock(e, player.getLookAngle(), 1.8, 0.4);
			}
			return true;
		}
	}

	private static final class Leap extends PlayerAbility {
		Leap() {
			super(LEAP, PATH, rage(5f, 30));
		}

		@Override
		protected boolean canUse(Player player) {
			return isHulk(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vec3 look = player.getLookAngle();
			player.setDeltaMovement(look.x * 1.9, 1.2 + Math.max(0, look.y) * 0.6, look.z * 1.9);
			player.syncVelocity = true; // also tells the player himself, who owns his own movement
			return true;
		}
	}

	private static final class Smash extends PlayerAbility {
		Smash() {
			super(SMASH, PATH, rage(12f, 120));
		}

		@Override
		protected boolean canUse(Player player) {
			return isHulk(player) && player.onGround();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vec3 center = player.position().add(new Vec3(player.getLookAngle().x, 0, player.getLookAngle().z).normalize().scale(1.5));
			Combat.shockwave(player, player.damageSources().playerAttack(player), center, 7.5,
					HeroPowers.damage(player, PATH, 14f), 1.3, e -> { });
			level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y + 0.3, center.z, 12, 2.5, 0.2, 2.5, 0);
			return true;
		}
	}
}
