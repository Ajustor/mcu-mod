package com.mcumod.phases.phase2.stone;

import com.mcumod.core.Leaving;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.phases.loki.WalkingDouble;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** What the Reality, the Time and the Soul do besides what they did bare. Nothing here breaks a block; the wall only takes the place of air. */
public final class LatterPanels {

	public static final AbilityId SHARDS = AbilityId.mcu("reality_shards"), WALL = AbilityId.mcu("reality_wall"), DOUBLES = AbilityId.mcu("reality_doubles");
	public static final AbilityId SLOW = AbilityId.mcu("time_slow"), UNDO = AbilityId.mcu("time_undo");
	public static final AbilityId BOND = AbilityId.mcu("soul_bond"), HARVEST = AbilityId.mcu("soul_harvest");

	private static final int SHARDS_THROWN = 5, SHARD_LASTS = 60, DOUBLES_LAST = 300, SLOWED = 160, BOUND = 200;
	private static final double SHARD_RANGE = 28, SHARD_SPEED = 0.9, BOND_REACH = 48;

	/** One of those that fly: it turns towards whom it was meant for. */
	private static final class Shard {
		private final ServerPlayer from;
		private final ServerLevel level;
		private final LivingEntity target;
		private final int until;
		private Vec3 at, way;

		private Shard(ServerPlayer from, ServerLevel level, LivingEntity target, int until, Vec3 at, Vec3 way) {
			this.from = from;
			this.level = level;
			this.target = target;
			this.until = until;
			this.at = at;
			this.way = way;
		}
	}

	private record Bond(LivingEntity target, int until) {
	}

	private record Blow(float taken, int when) {
	}

	private static final List<Shard> FLYING = new ArrayList<>();
	private static final Map<ServerPlayer, Bond> BONDS = new HashMap<>();
	private static final Map<ServerPlayer, Blow> LAST = new HashMap<>();
	/** When each of those they beat fell. */
	private static final Map<ServerPlayer, List<Integer>> BEATEN = new HashMap<>();
	/** What passes along one bond goes no further along another. */
	private static boolean passing;

	private LatterPanels() {
	}

	static void register(AbilityRegistry registry) {
		RealityWallBlock.bootstrap();
		registry.register(new StonePanels.Once(SHARDS, InfinityStone.REALITY, 26f, 50, LatterPanels::shards));
		registry.register(new StonePanels.Once(WALL, InfinityStone.REALITY, 28f, 240, LatterPanels::wall));
		registry.register(new StonePanels.Once(DOUBLES, InfinityStone.REALITY, 34f, 500, LatterPanels::doubles));
		registry.register(new StonePanels.Once(SLOW, InfinityStone.TIME, 20f, 80, LatterPanels::slow));
		registry.register(new StonePanels.Once(UNDO, InfinityStone.TIME, 40f, 300, LatterPanels::undo));
		registry.register(new StonePanels.Once(BOND, InfinityStone.SOUL, 32f, 400, LatterPanels::bond));
		registry.register(new StonePanels.Once(HARVEST, InfinityStone.SOUL, 30f, 300, LatterPanels::harvest));
		ServerTickEvents.END_SERVER_TICK.register(server -> tick(server.getTickCount()));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (victim instanceof ServerPlayer player && taken > 0 && StoneBearer.bears(player, InfinityStone.TIME)) LAST.put(player, new Blow(taken, now(player)));
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (victim instanceof ServerPlayer dead) forget(dead);
			if (!(source.getEntity() instanceof ServerPlayer player) || player == victim || !(victim instanceof Enemy || victim instanceof Player) || !StoneBearer.bears(player, InfinityStone.SOUL)) return;
			if (!victim.entityTags().contains(GauntletAbilities.TORN)) BEATEN.computeIfAbsent(player, p -> new ArrayList<>()).add(now(player));
		});
		Leaving.listen(LatterPanels::forget);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			FLYING.clear();
			BONDS.clear();
			LAST.clear();
			BEATEN.clear();
		});
	}

	private static int now(ServerPlayer player) {
		return player.level().getServer().getTickCount();
	}

	private static void forget(ServerPlayer player) {
		FLYING.removeIf(shard -> shard.from == player);
		BONDS.remove(player);
		LAST.remove(player);
		BEATEN.remove(player);
	}

	// ------------------------------------------------------------------------------------------------ the Reality

	/** At whoever one looks at; or shared out between those ahead. */
	private static boolean shards(ServerPlayer player, ServerLevel level) {
		LivingEntity aimed = StoneAbilities.aimed(player, SHARD_RANGE);
		List<LivingEntity> targets = aimed != null ? List.of(aimed) : Combat.inCone(player, SHARD_RANGE, 25);
		if (targets.isEmpty()) return false;
		Vec3 look = player.getLookAngle(), side = look.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
		for (int i = 0; i < SHARDS_THROWN; i++) {
			double a = Math.PI * i / (SHARDS_THROWN - 1);
			Vec3 out = side.scale(Math.cos(a)).add(0, Math.sin(a), 0);
			FLYING.add(new Shard(player, level, targets.get(i % targets.size()), now(player) + SHARD_LASTS, player.getEyePosition().add(out.scale(0.5)), look.add(out.scale(0.7)).normalize()));
		}
		return true;
	}

	/** @return whether it is no more */
	private static boolean fly(Shard shard, int now) {
		if (now > shard.until || shard.target.isRemoved() || !shard.target.isAlive() || shard.target.level() != shard.level || shard.from.level() != shard.level) return true;
		Vec3 goal = shard.target.getBoundingBox().getCenter(), left = goal.subtract(shard.at);
		shard.way = shard.way.scale(0.65).add(left.normalize().scale(0.35)).normalize();
		Vec3 next = left.length() <= SHARD_SPEED ? goal : shard.at.add(shard.way.scale(SHARD_SPEED));
		HitResult wall = shard.level.clip(new ClipContext(shard.at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shard.from));
		boolean stopped = wall.getType() != HitResult.Type.MISS || EnergyDomes.clip(shard.level, shard.at, next).distanceToSqr(next) > 1e-6;
		for (int i = 0; i < 4; i++) {
			Vec3 along = shard.at.lerp(next, i / 4.0);
			shard.level.sendParticles(new DustParticleOptions(InfinityStone.REALITY.color, 1.2f), along.x, along.y, along.z, 1, 0, 0, 0, 0);
		}
		shard.at = next;
		if (stopped) return true;
		if (!shard.target.getBoundingBox().inflate(0.3).contains(next)) return false;
		if (Combat.canHit(shard.from, shard.target)) {
			shard.target.damageCooldownTime = 0; // each of them counts
			StonePanels.hurt(shard.from, shard.level, shard.target, 5f);
		}
		shard.level.playSound(null, shard.target.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.8f, 1.2f);
		return true;
	}

	/** Only where there is air, nobody, and nothing that somebody guards. */
	private static boolean wall(ServerPlayer player, ServerLevel level) {
		if (!player.mayBuild()) return false;
		Direction way = player.getDirection();
		var state = RealityWallBlock.WALL.defaultBlockState();
		int placed = 0;
		for (int[] by : StoneRules.wall(way.getStepX(), way.getStepZ())) {
			BlockPos pos = player.blockPosition().offset(by[0], by[1], by[2]);
			if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos) || !level.getBlockState(pos).isAir() || !level.mayInteract(player, pos)) continue;
			if (!level.isUnobstructed(state, pos, CollisionContext.empty()) || EnergyDomes.shelters(level, player.getEyePosition(), Vec3.atCenterOf(pos))) continue;
			level.setBlock(pos, state, 3);
			placed++;
		}
		return placed > 0;
	}

	private static boolean doubles(ServerPlayer player, ServerLevel level) {
		return WalkingDouble.scatter(level, player, DOUBLES_LAST, 3);
	}

	// ------------------------------------------------------------------------------------------------ the Time

	/** Those too strong for it are only hindered. */
	private static boolean slow(ServerPlayer player, ServerLevel level) {
		LivingEntity target = StoneAbilities.aimed(player, StoneAbilities.SWAY_RANGE);
		if (target == null) return false;
		boolean strong = StonePanels.holdsOut(target);
		int ticks = target instanceof Player ? SLOWED / 2 : SLOWED;
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, strong ? 1 : 4, false, true), player);
		target.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, ticks, strong ? 0 : 2, false, true), player);
		target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, strong ? 0 : 1, false, true), player);
		level.sendParticles(ParticleTypes.COMPOSTER, target.getX(), target.getY() + 1, target.getZ(), 30, 0.4, 0.8, 0.4, 0);
		return true;
	}

	private static boolean undo(ServerPlayer player, ServerLevel level) {
		Blow blow = LAST.remove(player);
		if (blow == null || !StoneRules.isFresh(blow.when, now(player)) || player.getHealth() >= player.getMaxHealth()) {
			player.sendOverlayMessage(Component.translatable("message.mcu.no_blow"));
			return false;
		}
		player.heal(blow.taken);
		player.clearFire();
		level.sendParticles(ParticleTypes.COMPOSTER, player.getX(), player.getY() + 1, player.getZ(), 30, 0.4, 0.8, 0.4, 0);
		return true;
	}

	// ------------------------------------------------------------------------------------------------ the Soul

	private static boolean bond(ServerPlayer player, ServerLevel level) {
		LivingEntity target = StoneAbilities.aimed(player, StoneAbilities.SWAY_RANGE);
		if (target == null) return false;
		BONDS.put(player, new Bond(target, now(player) + BOUND));
		player.sendOverlayMessage(Component.translatable("message.mcu.soul_bond", target.getDisplayName()));
		return true;
	}

	private static boolean holds(ServerPlayer player, Bond bond, int now) {
		LivingEntity target = bond.target;
		return now < bond.until && player.isAlive() && !target.isRemoved() && target.isAlive() && target.level() == player.level() && target.distanceToSqr(player) < BOND_REACH * BOND_REACH
				&& StoneBearer.bears(player, InfinityStone.SOUL);
	}

	/** What is left of a blow for whoever takes it: half of it goes to the one they are bound to. */
	public static float blow(LivingEntity victim, DamageSource source, float damage) {
		if (passing || damage <= 0 || !(victim instanceof ServerPlayer player)) return damage;
		Bond bond = BONDS.get(player);
		if (bond == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || player.isCreative() || player.isInvulnerableTo(player.level(), source)) return damage;
		if (!holds(player, bond, now(player)) || !Combat.canHit(player, bond.target) || EnergyDomes.shelters(player.level(), player.getEyePosition(), bond.target.getBoundingBox().getCenter())) return damage;
		// A blow that does not count yet, right after another, passes nothing on.
		if (player.damageCooldownTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) return damage;
		float passed = StoneRules.passed(damage, bond.target instanceof Player, StonePanels.holdsOut(bond.target), bond.target.getHealth());
		passing = true;
		try {
			if (passed > 0) bond.target.hurtServer(player.level(), player.damageSources().indirectMagic(player, player), passed);
		} finally {
			passing = false;
		}
		return StoneRules.kept(damage);
	}

	private static boolean harvest(ServerPlayer player, ServerLevel level) {
		int now = now(player);
		List<Integer> beaten = BEATEN.getOrDefault(player, List.of()).stream().filter(when -> now - when <= StoneRules.MINUTE).toList();
		if (beaten.isEmpty() || player.getHealth() >= player.getMaxHealth()) {
			player.sendOverlayMessage(Component.translatable(beaten.isEmpty() ? "message.mcu.no_souls" : "message.mcu.not_hurt"));
			return false;
		}
		BEATEN.remove(player);
		player.heal(StoneRules.harvest(beaten.size()));
		level.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1, player.getZ(), 10 + 4 * Math.min(10, beaten.size()), 1.2, 0.8, 1.2, 0.05);
		return true;
	}

	// ------------------------------------------------------------------------------------------------ what lasts

	private static void tick(int now) {
		// Not while going through the list itself: what a shard strikes may die of it, and the dead take theirs out.
		for (Shard shard : List.copyOf(FLYING)) if (FLYING.contains(shard) && fly(shard, now)) FLYING.remove(shard);
		if (!BONDS.isEmpty()) BONDS.entrySet().removeIf(one -> {
			if (!holds(one.getKey(), one.getValue(), now)) return true;
			if (now % 4 == 0) thread(one.getKey(), one.getValue().target);
			return false;
		});
		if (now % 100 == 0 && !BEATEN.isEmpty()) BEATEN.values().removeIf(all -> {
			all.removeIf(when -> now - when > StoneRules.MINUTE);
			return all.isEmpty();
		});
	}

	private static void thread(ServerPlayer player, LivingEntity target) {
		Vec3 from = player.position().add(0, 1, 0), to = target.getBoundingBox().getCenter();
		int steps = (int) Math.min(24, 2 + from.distanceTo(to));
		for (int i = 1; i < steps; i++) {
			Vec3 at = from.lerp(to, i / (double) steps);
			player.level().sendParticles(new DustParticleOptions(InfinityStone.SOUL.color, 0.8f), at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0);
		}
	}
}
