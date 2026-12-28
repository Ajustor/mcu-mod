package com.mcumod.phases.phase1.ability;

import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.BlockPos;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import java.util.ArrayList;
import com.mcumod.phases.phase1.entity.HulkRock;
import com.mcumod.core.progression.HeroExperience;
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

	public static final AbilityId ROCK = AbilityId.mcu("rock_throw");
	public static final AbilityId ROAR = AbilityId.mcu("hulk_roar");
	public static final AbilityId RAMPAGE = AbilityId.mcu("rampage");
	public static final AbilityId GAMMA_WAVE = AbilityId.mcu("gamma_wave");
	/** The two ways to be the Hulk: the first skill of each has its name. The rest are passives of theirs. */
	public static final String RAVAGER = "ravager", PROFESSOR = "professor";
	public static final String FURY = "endless_fury", AFTERSHOCK = "aftershock", CLEAR_MIND = "clear_mind", SELF_CONTROL = "self_control";

	public static final float RAGE_TO_TRANSFORM = 50f, RAGE_IN_CONTROL = 20f;
	/** Of the ravager: more damage with a full gauge. Of the professor: less, always. */
	private static final float RAGING = 0.3f, REASONED = -0.2f;
	/** Of what is done to a player rather than to a monster. */
	public static final float PLAYERS = 0.5f;
	private static final int AFTER = 9;
	private static final double WAVE = 8, ROAR_REACH = 10;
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

	/** Second waves on their way. */
	private record Shock(ServerPlayer player, ServerLevel level, Vec3 centre, long at) {
	}

	private static final List<Shock> SHOCKS = new ArrayList<>();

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
		registry.register(new Rock());
		registry.register(new Roar());
		registry.register(new Rampage());
		registry.register(new GammaWave());
		FallGuard.always(HulkAbilities::isHulk);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			grow();
			aftershocks();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SHOCKS.clear());
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (victim instanceof ServerPlayer player && HeroPowers.has(player, PATH)) anger(player, taken * RAGE_PER_DAMAGE);
			if (source.getEntity() instanceof ServerPlayer player && isHulk(player) && victim != player) anger(player, 1.5f);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (victim instanceof ServerPlayer player && isHulk(player)) calm(player);
			if (source.getEntity() instanceof ServerPlayer player && isHulk(player) && victim != player) anger(player, 5f * HeroPowers.rank(player, FURY));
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
		float pace = HeroExperience.isFighting(player) ? 1f : HeroPowers.rank(player, PROFESSOR) > 0 ? 0f : HeroPowers.rank(player, RAVAGER) > 0 ? 2f : 1f;
		ResourcePool next = pool.add(RAGE, -RAGE_PER_TICK * control * pace * period);
		if (!player.isCreative()) player.setAttached(McuAttachments.RESOURCES, next);
		if (next.get(RAGE) <= 0f || wearsArmor(player)) calm(player);
	}

	/** What the way he chose adds to the strength of the Hulk, or takes from it: 0.3 = 30 % more. */
	static float temper(Player player) {
		if (!isHulk(player)) return 0f;
		if (HeroPowers.rank(player, PROFESSOR) > 0) return REASONED;
		return HeroPowers.rank(player, RAVAGER) > 0 ? RAGING * player.getAttachedOrCreate(McuAttachments.RESOURCES).get(RAGE) / RAGE.max() : 0f;
	}

	private static float damage(Player player, float base) {
		return HeroPowers.damage(player, PATH, base) * (1f + temper(player));
	}

	/** Rage one has to have before changing. */
	public static float toTransform(Player player) {
		return HeroPowers.rank(player, SELF_CONTROL) > 0 ? RAGE_IN_CONTROL : RAGE_TO_TRANSFORM;
	}

	private static void aftershocks() {
		if (SHOCKS.isEmpty()) return;
		List<Shock> due = SHOCKS.stream().filter(shock -> shock.level().getGameTime() >= shock.at()).toList();
		SHOCKS.removeAll(due);
		for (Shock shock : due) {
			ServerPlayer player = shock.player();
			if (player.isRemoved() || !player.isAlive() || player.level() != shock.level()) continue;
			Combat.shockwave(player, player.damageSources().playerAttack(player), shock.centre(), 11, damage(player, 8f), 0.9, e -> { });
			for (int i = 0; i < 36; i++) {
				double angle = Math.PI * i / 18;
				shock.level().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, shock.centre().x + Math.cos(angle) * 8, shock.centre().y + 0.2, shock.centre().z + Math.sin(angle) * 8, 1, 0.2, 0.1, 0.2, 0.01);
			}
			shock.level().playSound(null, BlockPos.containing(shock.centre()), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.6f, 0.45f);
		}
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

	/** Toggle. Turning into the Hulk needs {@link #toTransform} rage and no armour. */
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
			if (!player.isCreative() && ctx.caster().resources().get(RAGE) < toTransform(player)) {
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
				e.hurtServer(level, player.damageSources().playerAttack(player), damage(player, 6f));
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
					damage(player, 14f), 1.3, e -> { });
			level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y + 0.3, center.z, 12, 2.5, 0.2, 2.5, 0);
			if (HeroPowers.rank(player, AFTERSHOCK) > 0) SHOCKS.add(new Shock(player, level, center, level.getGameTime() + AFTER));
			return true;
		}
	}

	/** Something he knows how to do, and only as himself. */
	private static boolean can(Player player, AbilityId ability) {
		return isHulk(player) && HeroPowers.rank(player, ability.path()) > 0;
	}

	/** Tears a piece out of the ground, or so it looks, and throws it. */
	private static final class Rock extends PlayerAbility {
		Rock() {
			super(ROCK, PATH, rage(10f, 100));
		}

		@Override
		protected boolean canUse(Player player) {
			return can(player, ROCK);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			HulkRock rock = new HulkRock(level, player, damage(player, 13f));
			rock.shootFromRotation(player, player.getXRot() - 4f, player.getYRot(), 0f, 1.5f, 0f);
			level.addFreshEntity(rock);
			return true;
		}
	}

	/** Those around him step back, and strike less hard for a while. */
	private static final class Roar extends PlayerAbility {
		Roar() {
			super(ROAR, PATH, rage(8f, 240));
		}

		@Override
		protected boolean canUse(Player player) {
			return can(player, ROAR);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.inRadius(player, player.position(), ROAR_REACH)) {
				if (peaceful(player, e)) continue;
				e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1), player);
				Combat.knock(e, e.position().subtract(player.position()), 1.1, 0.25);
			}
			return true;
		}
	}

	/** Five blows, walking into them. */
	private static final class Rampage extends PlayerAbility.Channeled {
		private static final int BLOWS = 5, EVERY = 5;

		Rampage() {
			super(RAMPAGE, PATH, rage(15f, 180), rage(0f, 0), 0, BLOWS * EVERY);
		}

		@Override
		protected boolean canUse(Player player) {
			return can(player, RAMPAGE);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			Vec3 look = player.getLookAngle();
			Vec3 ahead = new Vec3(look.x, 0, look.z).normalize();
			player.setDeltaMovement(ahead.x * 0.32, player.getDeltaMovement().y, ahead.z * 0.32);
			player.syncVelocity = true; // also tells the player himself, who owns his own movement
			if (tick % EVERY != 1) return true;
			boolean last = tick > (BLOWS - 1) * EVERY;
			for (LivingEntity e : Combat.inCone(player, 4.5, 60)) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), damage(player, last ? 9f : 5f) * (e instanceof Player ? PLAYERS : 1f));
				Combat.knock(e, ahead, last ? 1.5 : 0.35, last ? 0.4 : 0.05);
			}
			level.playSound(null, player.blockPosition(), last ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.2f, 0.6f);
			return true;
		}
	}

	/** Gamma that mends his friends and burns the others. */
	private static final class GammaWave extends PlayerAbility {
		GammaWave() {
			super(GAMMA_WAVE, PATH, rage(20f, 240));
		}

		@Override
		protected boolean canUse(Player player) {
			return can(player, GAMMA_WAVE);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(WAVE), e -> e.isAlive() && !e.isSpectator() && e.distanceTo(player) <= WAVE)) {
				if (e == player || friend(player, e)) e.heal(8f);
				else if (Combat.canHit(player, e) && !peaceful(player, e)) {
					Combat.burn(e, level, player.damageSources().playerAttack(player), damage(player, 8f) * (e instanceof Player ? PLAYERS : 1f));
				}
			}
			return true;
		}
	}

	/** Another player, unless of another team; or their own pet. */
	private static boolean friend(ServerPlayer player, LivingEntity other) {
		if (other instanceof Player) return player.isAlliedTo(other) || player.getTeam() == null || other.getTeam() == null;
		return player.isAlliedTo(other) || other instanceof OwnableEntity pet && pet.getOwner() == player;
	}

	/** What spreads all around spares those who mean no harm: villagers, animals, golems. */
	private static boolean peaceful(ServerPlayer player, LivingEntity other) {
		return !(other instanceof Player) && !(other instanceof Enemy) && !(other instanceof Mob mob && mob.getTarget() == player);
	}
}
