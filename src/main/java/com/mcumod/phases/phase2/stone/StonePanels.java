package com.mcumod.phases.phase2.stone;

import com.mcumod.phases.phase2.synth.Infinite;
import com.mcumod.McuMod;
import com.mcumod.core.Leaving;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.phases.combo.Blows;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.phases.phase2.synth.Synthezoid;
import com.mcumod.phases.phase3.ability.PymSize;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What the Mind, the Power and the Space do besides what they did bare. Nothing here breaks a block. */
public final class StonePanels {

	public static final AbilityId MIND_RAY = AbilityId.mcu("mind_ray"), LEGION = AbilityId.mcu("mind_legion"), WAVE = AbilityId.mcu("mind_wave");
	public static final AbilityId LANCE = AbilityId.mcu("power_lance"), IMPACT = AbilityId.mcu("power_impact"), GIANT = AbilityId.mcu("power_giant");
	public static final AbilityId PULL = AbilityId.mcu("space_pull"), EXILE = AbilityId.mcu("space_exile");

	public static final double RAY_RANGE = 40, WAVE_RADIUS = 12, IMPACT_RADIUS = 9, PULL_RADIUS = 12, LANCE_RANGE = 40;
	/** The lance gathers for a second. */
	public static final int LANCE_CHARGE = 20;
	private static final double PULL_RANGE = 16, LANCE_BURST = 5;
	private static final int LEGION_TICKS = 600, STUN = 60, PULL_TICKS = 40, GIANT_TICKS = 400;
	private static final Identifier SIZE = McuMod.id("stone_giant");

	/** One thrown, from that hand to that place. */
	private record Lance(ServerPlayer from, ServerLevel level, Vec3 hand, Vec3 end, int since) {
	}

	private record Pull(ServerPlayer from, ServerLevel level, Vec3 to, int until) {
	}

	/** Stunned: whom they were after does not come back to them before that. */
	private record Dazed(Mob mob, int until) {
	}

	/** The three each has called last. */
	private static final Map<ServerPlayer, List<Synthezoid>> LEGIONS = new java.util.WeakHashMap<>();
	private static final List<Dazed> DAZED = new ArrayList<>();
	private static final List<Lance> LANCES = new ArrayList<>();
	private static final List<Pull> PULLS = new ArrayList<>();
	/** Until which tick of the server they stay that large; those who shrink back are still in it. */
	private static final Map<ServerPlayer, Integer> GIANTS = new HashMap<>();

	private StonePanels() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new Ray());
		registry.register(new Once(LEGION, InfinityStone.MIND, 40f, StonePanels::legion));
		registry.register(new Once(WAVE, InfinityStone.MIND, 30f, StonePanels::wave));
		registry.register(new Throw());
		registry.register(new Once(IMPACT, InfinityStone.POWER, 32f, StonePanels::impact));
		registry.register(new Once(GIANT, InfinityStone.POWER, 45f, StonePanels::giant));
		registry.register(new Once(PULL, InfinityStone.SPACE, 28f, StonePanels::pull));
		registry.register(new Once(EXILE, InfinityStone.SPACE, 42f, StonePanels::exile));
		ServerTickEvents.END_SERVER_TICK.register(server -> tick(server.getTickCount()));
		Leaving.listen(StonePanels::forget);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			LANCES.clear();
			PULLS.clear();
			DAZED.clear();
			GIANTS.clear();
		});
	}

	interface Deed {
		/** False: nothing happened, nothing is paid. */
		boolean done(ServerPlayer player, ServerLevel level);
	}

	static final class Once extends PlayerAbility {
		private final InfinityStone stone;
		private final float strain;
		private final Deed deed;

		Once(AbilityId id, InfinityStone stone, float strain, Deed deed) {
			super(id, null, AbilityCost.FREE);
			this.stone = stone;
			this.strain = strain;
			this.deed = deed;
		}

		@Override
		protected boolean canUse(Player player) {
			return StoneBearer.bears(player, stone);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (!deed.done(player, level)) return false;
			StoneAbilities.strain(player, strain);
			return true;
		}
	}

	static void hurt(ServerPlayer player, ServerLevel level, LivingEntity target, float damage) {
		target.hurtServer(level, player.damageSources().indirectMagic(player, player), StoneRules.damage(damage * Infinite.strength(player), target instanceof Player));
	}

	/** But those a dome of energy stands between. */
	private static List<LivingEntity> around(ServerPlayer player, ServerLevel level, Vec3 from, double radius) {
		return Combat.inRadius(player, from, radius * Infinite.reach(player)).stream().filter(e -> !EnergyDomes.shelters(level, from, e.getBoundingBox().getCenter())).toList();
	}

	/** Too strong to be moved, or to be told what to do. */
	static boolean holdsOut(LivingEntity target) {
		return target.is(MindControl.STRONG_MINDS) || Blows.isFirm(target);
	}

	// ------------------------------------------------------------------------------------------------ the Mind

	/** Held: through everyone in the way, up to the first wall. */
	private static final class Ray extends PlayerAbility.Channeled {
		Ray() {
			super(MIND_RAY, null, AbilityCost.FREE, AbilityCost.FREE, 0, 100);
		}

		@Override
		protected boolean canUse(Player player) {
			return StoneBearer.bears(player, InfinityStone.MIND);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (!canUse(player) || !player.isAlive()) return false;
			for (LivingEntity e : Combat.alongBeam(player, Combat.lookEnd(player, RAY_RANGE), 0.4)) {
				Combat.burn(e, level, player.damageSources().indirectMagic(player, player), StoneRules.damage(1.2f * Infinite.strength(player), e instanceof Player));
			}
			StoneAbilities.strain(player, 0.75f);
			return true;
		}
	}

	private static boolean legion(ServerPlayer player, ServerLevel level) {
		// Called again, the former ones leave: three at a time.
		LEGIONS.getOrDefault(player, List.of()).forEach(Synthezoid::discard);
		List<Synthezoid> called = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			double a = Math.toRadians(player.getYRot() + 120 + i * 60);
			Vec3 at = player.position().add(-Math.sin(a) * 2, 1.5, Math.cos(a) * 2);
			called.add(Synthezoid.create(level, Synthezoid.DRONE, at, player.getYRot(), player).lasting(LEGION_TICKS));
			level.sendParticles(new DustParticleOptions(InfinityStone.MIND.color, 1.4f), at.x, at.y + 1, at.z, 30, 0.3, 0.6, 0.3, 0);
		}
		LEGIONS.put(player, called);
		return true;
	}

	/** They no longer know what they were doing, nor to whom. */
	private static boolean wave(ServerPlayer player, ServerLevel level) {
		for (LivingEntity e : around(player, level, player.position(), WAVE_RADIUS)) {
			hurt(player, level, e, 4f);
			if (holdsOut(e)) continue;
			Blows.stun(e, STUN);
			if (e instanceof Mob mob) DAZED.add(new Dazed(mob, level.getServer().getTickCount() + STUN));
		}
		return true;
	}

	// ------------------------------------------------------------------------------------------------ the Power

	private static final class Throw extends PlayerAbility.Channeled {
		Throw() {
			super(LANCE, null, AbilityCost.FREE, AbilityCost.FREE, LANCE_CHARGE, LANCE_CHARGE + 1);
		}

		@Override
		protected boolean canUse(Player player) {
			return StoneBearer.bears(player, InfinityStone.POWER);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (!canUse(player)) return false;
			List<LivingEntity> met = Combat.alongBeam(player, Combat.lookEnd(player, LANCE_RANGE), 0.4);
			Vec3 end = met.isEmpty() ? Combat.lookEnd(player, LANCE_RANGE) : met.getFirst().getBoundingBox().getCenter();
			LANCES.add(new Lance(player, level, player.getEyePosition().add(0, -0.3, 0), end, level.getServer().getTickCount()));
			StoneAbilities.strain(player, 36f);
			return false;
		}
	}

	/** @return whether it is back */
	private static boolean fly(Lance lance, int now) {
		double far = lance.hand.distanceTo(lance.end);
		int tick = now - lance.since, there = StoneRules.lanceReaches(far);
		Vec3 back = lance.from.level() == lance.level ? lance.from.getEyePosition().add(0, -0.3, 0) : lance.hand;
		Vec3 from = tick <= there ? lance.hand : back;
		double share = far < 1e-3 ? 1 : StoneRules.lance(tick, far) / far;
		Vec3 at = from.lerp(lance.end, share), way = lance.end.subtract(from).normalize();
		for (int i = 0; i < 8; i++) {
			Vec3 along = at.subtract(way.scale(i * 0.25));
			lance.level.sendParticles(new DustParticleOptions(InfinityStone.POWER.color, 1.6f), along.x, along.y, along.z, 1, 0.02, 0.02, 0.02, 0);
		}
		if (tick == there) burst(lance);
		return tick >= 2 * there;
	}

	private static void burst(Lance lance) {
		ServerLevel level = lance.level;
		Vec3 at = lance.end;
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(new DustParticleOptions(InfinityStone.POWER.color, 2f), at.x, at.y, at.z, 80, 1.6, 1.2, 1.6, 0);
		level.playSound(null, BlockPos.containing(at), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.6f, 0.7f);
		for (LivingEntity e : around(lance.from, level, at, LANCE_BURST)) strike(lance.from, level, e, at, LANCE_BURST, 24f, 1.1);
	}

	/** Less, the farther from there; and away from it. */
	private static void strike(ServerPlayer player, ServerLevel level, LivingEntity e, Vec3 from, double radius, float damage, double push) {
		double left = 1 - 0.5 * Math.min(1, e.position().distanceTo(from) / radius);
		hurt(player, level, e, (float) (damage * left));
		if (!Blows.isFirm(e)) Combat.knock(e, e.position().subtract(from), push * left, 0.25 + 0.35 * left);
	}

	private static boolean impact(ServerPlayer player, ServerLevel level) {
		for (LivingEntity e : around(player, level, player.position(), IMPACT_RADIUS)) strike(player, level, e, player.position(), IMPACT_RADIUS, 16f, 2.2);
		return true;
	}

	public static boolean isGiant(Player player) {
		var scale = player.getAttribute(Attributes.SCALE);
		return scale != null && scale.hasModifier(SIZE);
	}

	private static boolean giant(ServerPlayer player, ServerLevel level) {
		if (isGiant(player)) return false;
		Vec3 at = PymSize.of(player) == PymSize.NORMAL ? PymSize.room(player, StoneRules.GIANT) : null;
		if (at == null) {
			player.sendOverlayMessage(Component.translatable("message.mcu.no_room"));
			return false;
		}
		if (at.distanceToSqr(player.position()) > 1e-6) player.teleportTo(at.x, at.y, at.z);
		GIANTS.put(player, level.getServer().getTickCount() + GIANT_TICKS);
		return true;
	}

	private static double size(Player player) {
		var scale = player.getAttribute(Attributes.SCALE);
		var modifier = scale == null ? null : scale.getModifier(SIZE);
		return modifier == null ? 1 : 1 + modifier.amount();
	}

	/** @return whether they are as they were */
	private static boolean grow(ServerPlayer player, int until, int now) {
		boolean on = now < until && player.isAlive() && InfinityGauntletItem.wears(player, InfinityStone.POWER) && PymSize.of(player) == PymSize.NORMAL;
		double was = size(player), size = StoneRules.grown(was, on ? StoneRules.GIANT : 1);
		if (!on) GIANTS.put(player, now);
		if (size > was && PymSize.room(player, size / was) == null) size = was;
		become(player, size);
		return !on && size == 1;
	}

	private static void become(ServerPlayer player, double size) {
		boolean large = size > 1;
		HeroStats.set(player, Attributes.SCALE, SIZE, large, size - 1, Operation.ADD_MULTIPLIED_TOTAL);
		HeroStats.set(player, Attributes.ATTACK_DAMAGE, SIZE, large, 8, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.ATTACK_KNOCKBACK, SIZE, large, 1.5, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.KNOCKBACK_RESISTANCE, SIZE, large, 1, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.ENTITY_INTERACTION_RANGE, SIZE, large, 4, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.BLOCK_INTERACTION_RANGE, SIZE, large, 4, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.MOVEMENT_SPEED, SIZE, large, 0.3, Operation.ADD_MULTIPLIED_BASE);
		HeroStats.set(player, Attributes.STEP_HEIGHT, SIZE, large, 1, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.SAFE_FALL_DISTANCE, SIZE, large, 6, Operation.ADD_VALUE);
	}

	// ------------------------------------------------------------------------------------------------ the Space

	private static boolean pull(ServerPlayer player, ServerLevel level) {
		PULLS.add(new Pull(player, level, Combat.lookEnd(player, PULL_RANGE).subtract(player.getLookAngle()), level.getServer().getTickCount() + PULL_TICKS));
		return true;
	}

	/** @return whether it lets go */
	private static boolean draw(Pull pull, int now) {
		if (now >= pull.until || pull.from.level() != pull.level || !pull.from.isAlive()) return true;
		pull.level.sendParticles(ParticleTypes.REVERSE_PORTAL, pull.to.x, pull.to.y, pull.to.z, 12, 0.4, 0.4, 0.4, 0.08);
		for (LivingEntity e : around(pull.from, pull.level, pull.to, PULL_RADIUS)) {
			if (holdsOut(e)) continue;
			Vec3 way = pull.to.subtract(e.getBoundingBox().getCenter());
			double away = way.length();
			e.setDeltaMovement(away < 1e-3 ? Vec3.ZERO : way.scale(StoneRules.pull(away) / away));
			e.resetFallDistance();
			e.syncVelocity = true;
		}
		return false;
	}

	/** A hundred blocks away, on ground that is there and safe. Nowhere: nothing happens. Those too strong for it only suffer from it. */
	private static boolean exile(ServerPlayer player, ServerLevel level) {
		LivingEntity target = StoneAbilities.aimed(player, StoneAbilities.SWAY_RANGE);
		if (target == null) return false;
		if (holdsOut(target)) {
			hurt(player, level, target, 12f);
			return true;
		}
		Vec3 to = target instanceof Player && EnergyDomes.covering(level, target.position()) != null ? null : away(level, target, player.getRandom().nextDouble() * 2 * Math.PI);
		if (to == null) {
			player.sendOverlayMessage(Component.translatable("message.mcu.no_exile", target.getDisplayName()));
			return false;
		}
		Vec3 from = target.position();
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1, from.z, 80, 0.4, 0.8, 0.4, 0.2);
		level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1f, 0.5f);
		target.stopRiding();
		target.teleportTo(to.x, to.y, to.z);
		target.setDeltaMovement(Vec3.ZERO);
		target.resetFallDistance();
		if (target instanceof Mob mob) MindControl.forget(mob);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, to.x, to.y + 1, to.z, 60, 0.4, 0.8, 0.4, 0.2);
		return true;
	}

	private static Vec3 away(ServerLevel level, LivingEntity target, double first) {
		for (int way = 0; way < StoneRules.WAYS; way++) {
			double[] by = StoneRules.exile(way, first);
			BlockPos there = BlockPos.containing(target.getX() + by[0], target.getY(), target.getZ() + by[1]);
			if (!level.isLoaded(there) || !level.getWorldBorder().isWithinBounds(there)) continue;
			Vec3 safe = ground(level, target, there);
			if (safe != null && EnergyDomes.covering(level, safe) == null) return safe;
		}
		return null;
	}

	/** Under a ceiling the highest block is its top: there, near the height they are at. */
	private static Vec3 ground(ServerLevel level, LivingEntity target, BlockPos there) {
		if (!level.dimensionType().hasCeiling()) return stands(level, target, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, there));
		for (int off = 0; off <= 24; off++) for (int up : new int[] {off, -off}) {
			Vec3 safe = stands(level, target, there.above(up));
			if (safe != null) return safe;
		}
		return null;
	}

	private static Vec3 stands(ServerLevel level, LivingEntity target, BlockPos feet) {
		if (level.isOutsideBuildHeight(feet.below()) || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)) return null;
		if (level.getBlockState(feet.below()).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)) return null;
		Vec3 at = Vec3.atBottomCenterOf(feet);
		AABB box = target.getBoundingBox().move(at.subtract(target.position()));
		if (level.containsAnyLiquid(box) || !level.noCollision(target, box)) return null;
		return BlockPos.betweenClosedStream(box).anyMatch(pos -> level.getBlockState(pos).is(net.minecraft.tags.BlockTags.FIRE)) ? null : at;
	}

	// ------------------------------------------------------------------------------------------------ what lasts

	private static void tick(int now) {
		// Copies: whoever is struck may leave at that very moment, and takes theirs out.
		for (Lance lance : List.copyOf(LANCES)) if (LANCES.contains(lance) && fly(lance, now)) LANCES.remove(lance);
		if (!DAZED.isEmpty()) DAZED.removeIf(dazed -> {
			if (now >= dazed.until || dazed.mob.isRemoved()) return true;
			MindControl.forget(dazed.mob);
			return false;
		});
		if (!PULLS.isEmpty()) PULLS.removeIf(pull -> draw(pull, now));
		for (ServerPlayer player : List.copyOf(GIANTS.keySet())) if (player.isRemoved() || grow(player, GIANTS.get(player), now)) GIANTS.remove(player);
	}

	private static void forget(ServerPlayer player) {
		LANCES.removeIf(lance -> lance.from == player);
		PULLS.removeIf(pull -> pull.from == player);
		GIANTS.remove(player);
	}
}
