package com.mcumod.phases.phase2.ability;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.EnergyShot;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.phase2.entity.ShieldTurret;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.story.entity.ShieldAgent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What an agent learns in the field: smoke, the Icer, and two ways to work, alone in the dark or with the whole of S.H.I.E.L.D. */
public final class AgentTactics {

	private static final String PATH = AgentAbilities.PATH;
	public static final AbilityId SMOKE = AbilityId.mcu("smoke_screen");
	public static final AbilityId ICER = AbilityId.mcu("icer_shot");
	/** The two ways: the first skill of each has its name. The rest are passives of theirs. */
	public static final String BLACK_WIDOW = "black_widow", TACTICIAN = "tactician";
	public static final AbilityId EXECUTION = AbilityId.mcu("execution");
	public static final AbilityId TURRET = AbilityId.mcu("turret");
	public static final String CHAIN = "widow_chain", SHADOW = "back_to_shadow", LONG_MARK = "long_mark", SUPPORT = "shield_support";

	public static final double ICER_RANGE = 28;
	private static final double SMOKE_REACH = 4.5, EXECUTION_REACH = 14;
	private static final int SMOKE_TICKS = 100, SUPPORT_TICKS = 600, MARK_TICKS = 120, MARK_MORE = 40;
	private static final float MARKED = 1.1f, WEAK = 0.3f;
	private static final Identifier FRAIL = McuMod.id("black_widow");

	private record Cloud(UUID owner, ServerLevel level, Vec3 at, long until) {
	}

	private record Mark(UUID by, long until) {
	}

	private static final List<Cloud> CLOUDS = new ArrayList<>();
	/** One target for each tactician, by the target. */
	private static final Map<UUID, Mark> MARKS = new HashMap<>();

	private AgentTactics() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new Smoke());
		registry.register(new Icer());
		registry.register(new Execution());
		registry.register(new Turret());
		Renunciation.ends(AgentAbilities.PATH, player -> {
			MARKS.values().removeIf(mark -> mark.by().equals(player.getUUID()));
			ShieldTurret.pack(player);
			if (AgentAbilities.isHidden(player)) AgentAbilities.reveal(player);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> CLOUDS.removeIf(AgentTactics::drift));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			CLOUDS.clear();
			MARKS.clear();
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (source.getDirectEntity() instanceof EnergyShot shot && shot.isVolley()) return; // the turret follows the mark, it does not move it
			if (source.getEntity() instanceof ServerPlayer player && victim != player && taken > 0 && HeroPowers.rank(player, TACTICIAN) > 0) mark(player, victim);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			MARKS.remove(victim.getUUID());
			if (!(source.getEntity() instanceof ServerPlayer player) || player == victim || !(victim instanceof Enemy || victim instanceof Player)) return;
			if (HeroPowers.rank(player, SHADOW) == 0 || AgentAbilities.isHidden(player) || HeroPowers.profile(player).transformed()) return;
			AgentAbilities.hide(player, player.level());
			player.level().sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 1, player.getZ(), 16, 0.3, 0.6, 0.3, 0.01);
		});
	}

	/** Batched, with the other changes to the body: the bar keeps its proportion. */
	public static void update(ServerPlayer player) {
		HeroStats.set(player, Attributes.MAX_HEALTH, FRAIL, HeroPowers.rank(player, BLACK_WIDOW) > 0, -4, Operation.ADD_VALUE);
	}

	// ------------------------------------------------------------------------------------------------ the mark

	/** Whoever a tactician hits is shown to everybody, and hurt more by them and their friends. One at a time. */
	private static void mark(ServerPlayer player, LivingEntity target) {
		int ticks = MARK_TICKS + MARK_MORE * HeroPowers.rank(player, LONG_MARK);
		long now = player.level().getGameTime();
		MARKS.values().removeIf(mark -> mark.by().equals(player.getUUID()) || mark.until() < now);
		MARKS.put(target.getUUID(), new Mark(player.getUUID(), now + ticks));
		target.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false), player);
	}

	/** Whether that player has marked them. */
	public static boolean isMarked(LivingEntity target, Player by) {
		Mark mark = MARKS.get(target.getUUID());
		return mark != null && mark.by().equals(by.getUUID()) && mark.until() >= target.level().getGameTime();
	}

	public static float marked(LivingEntity victim, DamageSource source, float damage) {
		if (MARKS.isEmpty() || !(source.getEntity() instanceof ServerPlayer player) || !(victim.level() instanceof ServerLevel level)) return damage;
		Mark mark = MARKS.get(victim.getUUID());
		if (mark == null || mark.until() < level.getGameTime()) return damage;
		boolean ours = mark.by().equals(player.getUUID()) || level.getEntity(mark.by()) instanceof Player by && Combat.isFriend(by, player);
		return ours ? damage * MARKED : damage;
	}

	// ------------------------------------------------------------------------------------------------ smoke

	/** One tick of a cloud; true once it is gone. Monsters forget whom they were after. */
	private static boolean drift(Cloud cloud) {
		ServerLevel level = cloud.level();
		long left = cloud.until() - level.getGameTime();
		if (left <= 0) return true;
		Vec3 at = cloud.at();
		if (left % 2 == 0) level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.8, at.z, 7, SMOKE_REACH * 0.4, 0.6, SMOKE_REACH * 0.4, 0.004);
		if (left % 5 != 0) return false;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(32), m -> m instanceof Enemy && m.getTarget() != null && !Combat.isMassive(m))) {
			if (mob.position().distanceTo(at) < SMOKE_REACH || mob.getTarget().position().distanceTo(at) < SMOKE_REACH) mob.setTarget(null);
		}
		return false;
	}

	private static final class Smoke extends PlayerAbility {
		Smoke() {
			super(SMOKE, PATH, AgentAbilities.stamina(20f, 240));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, SMOKE.path()) > 0;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			CLOUDS.add(new Cloud(player.getUUID(), level, player.position(), level.getGameTime() + SMOKE_TICKS));
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, player.getX(), player.getY() + 0.6, player.getZ(), 50, SMOKE_REACH * 0.35, 0.6, SMOKE_REACH * 0.35, 0.02);
			if (HeroPowers.rank(player, SUPPORT) > 0) ShieldAgent.called(level, player, SUPPORT_TICKS);
			return true;
		}
	}

	// ------------------------------------------------------------------------------------------------ what hurts

	/** The first one in the line of fire, or null. Also what the client draws. */
	public static LivingEntity aimed(Player player) {
		List<LivingEntity> hit = Combat.alongBeam(player, Combat.lookEnd(player, ICER_RANGE), 0.25);
		return hit.isEmpty() ? null : hit.getFirst();
	}

	private static final class Icer extends PlayerAbility {
		Icer() {
			super(ICER, PATH, AgentAbilities.stamina(8f, 16));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, ICER.path()) > 0 && MysticAbilities.carries(player, Phase2Items.ICER);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity target = aimed(player);
			if (target == null) return true; // a miss is a shot too
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, Combat.isMassive(target) ? 0 : 3, false, false), player);
			target.setTicksFrozen(Math.max(target.getTicksFrozen(), 100));
			target.hurtServer(level, player.damageSources().playerAttack(player), HeroPowers.damage(player, PATH, 4f) * (target instanceof Player ? 0.5f : 1f));
			Vec3 at = target.getBoundingBox().getCenter();
			level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 16, 0.3, 0.5, 0.3, 0.03);
			return true;
		}
	}

	/** The one ahead who has little life left. */
	private static LivingEntity dying(Player player) {
		return Combat.inCone(player, EXECUTION_REACH, 15).stream().filter(e -> (e instanceof Enemy || e instanceof Player) && e.getHealth() < e.getMaxHealth() * WEAK).findFirst().orElse(null);
	}

	/** Behind somebody who is almost beaten, before they can turn round. */
	private static final class Execution extends PlayerAbility {
		Execution() {
			super(EXECUTION, PATH, AgentAbilities.stamina(25f, 160));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, EXECUTION.path()) > 0;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity target = dying(player);
			if (target == null) return false;
			Vec3 facing = Vec3.directionFromRotation(0, target.getYRot()), before = player.position();
			double away = target.getBbWidth() / 2 + 0.9;
			for (Vec3 side : new Vec3[]{facing.scale(-1), new Vec3(facing.z, 0, -facing.x), new Vec3(-facing.z, 0, facing.x), facing}) {
				Vec3 to = target.position().add(side.scale(away)).add(0, 0.05, 0);
				if (!level.noCollision(player, player.getBoundingBox().move(to.subtract(before)))) continue;
				float yaw = (float) Math.toDegrees(Math.atan2(side.x, -side.z));
				player.teleportTo(level, to.x, to.y, to.z, Set.of(), yaw, 10f, true);
				break;
			}
			level.sendParticles(ParticleTypes.LARGE_SMOKE, before.x, before.y + 1, before.z, 14, 0.25, 0.6, 0.25, 0.01);
			float blow = target instanceof Player ? 10f : HeroPowers.damage(player, PATH, 14f);
			if (!(target instanceof Player) && !Combat.isMassive(target)) blow = Math.max(blow, target.getHealth() * 5 + 10); // whatever it wears
			Combat.burn(target, level, player.damageSources().playerAttack(player), blow);
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.2f, 0.7f);
			return true;
		}
	}

	private static final class Turret extends PlayerAbility {
		Turret() {
			super(TURRET, PATH, AgentAbilities.stamina(30f, 500));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, TURRET.path()) > 0;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			return ShieldTurret.set(level, player);
		}
	}
}
