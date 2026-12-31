package com.mcumod.phases.phase3.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.combo.TeamCombos;
import com.mcumod.phases.phase3.entity.GrownPebble;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The two ways of whoever carries Pym particles: the one who grows, and the one who goes where nobody sees him. */
public final class AntTactics {

	public static final String COLOSSUS = "colossus", HEAVY = "heavy_blows", SUDDEN = "sudden_growth";
	public static final String TINY = "infinitesimal", QUICK = "quick_steps", FREE = "free_resize";
	public static final AbilityId PROJECTION = AbilityId.mcu("pym_projection");
	public static final AbilityId PASS = AbilityId.mcu("pass_through");

	/** What a giant of that way still feels of a blow, and how much of his strides he gives for it. */
	private static final float ENDURES = 0.7f;
	static final double HEAVY_STRIDES = 0.125, GIANT_STRIDES = 0.5;
	/** Thrown back that much further per rank. */
	static final double RECOIL = 0.6;
	static final double QUICK_RANK = 0.15;
	/** The first blow of somebody small, and how long before another one can be the first. */
	private static final float UNSEEN = 2f;
	private static final int UNSEEN_AGAIN = 60;
	/** How long after a blow one is still in the middle of it. */
	private static final int MID_BLOW = 20;
	private static final double GROWTH = 4, GROWTH_GIANT = 7;
	private static final float GROWTH_DAMAGE = 4f, GROWTH_DAMAGE_GIANT = 8f;
	public static final double THROW = 28;
	static final double PASS_RANGE = 8;
	private static final float PASS_DAMAGE = 7f, PLAYERS = 0.5f;
	/** What the stings of the Wasp are worth on that way: she has no giant to give up for it. */
	private static final float FAINT_STING = 0.85f;

	/** Small, and has not struck yet. */
	private static final Set<ServerPlayer> UNSEEN_YET = java.util.Collections.newSetFromMap(new WeakHashMap<>());
	private static final Map<ServerPlayer, Long> SURPRISED = new WeakHashMap<>(), STRUCK = new WeakHashMap<>();

	private record Passing(ServerLevel level, Vec3 from, Vec3 to, LivingEntity target, int since) {
	}

	/** Ticks to shrink, then to go through. */
	private static final int SHRINKS = 2, CROSSES = 4;
	private static final Map<ServerPlayer, Passing> PASSING = new WeakHashMap<>();

	private AntTactics() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new Projection());
		registry.register(new Pass());
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (!(source.getEntity() instanceof ServerPlayer player) || source.getDirectEntity() != player || player == victim) return;
			STRUCK.put(player, player.level().getGameTime());
			if (isUnseen(player)) SURPRISED.put(player, player.level().getGameTime());
			UNSEEN_YET.remove(player);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			UNSEEN_YET.clear();
			SURPRISED.clear();
			STRUCK.clear();
			PASSING.clear();
		});
	}

	private static boolean way(Player player, String id) {
		return AntAbilities.pym(player) && HeroPowers.rank(player, id) > 0;
	}

	// ------------------------------------------------------------------------------------------------ size

	/** The size has just been asked for: {@code from} is the one before. */
	static void resized(ServerPlayer player, int from, int to) {
		if (to == PymSize.SMALL && way(player, TINY)) UNSEEN_YET.add(player);
		else UNSEEN_YET.remove(player);
		if (to > from && way(player, SUDDEN)) burst(player, to == PymSize.GIANT);
	}

	/** Whoever stands where he grows is thrown out of there. */
	private static void burst(ServerPlayer player, boolean giant) {
		ServerLevel level = player.level();
		float damage = HeroPowers.damage(player, AntAbilities.PATH, giant ? GROWTH_DAMAGE_GIANT : GROWTH_DAMAGE);
		for (LivingEntity e : Combat.inRadius(player, player.position(), giant ? GROWTH_GIANT : GROWTH)) {
			if (isSheltered(e, player.getEyePosition())) continue;
			Combat.burn(e, level, player.damageSources().playerAttack(player), e instanceof Player ? damage * PLAYERS : damage);
			Combat.knock(e, e.position().subtract(player.position()), giant ? 1.9 : 1.3, giant ? 0.6 : 0.45);
		}
		double wide = giant ? 3 : 1.6;
		level.sendParticles(new DustParticleOptions(0xFF3B2E, giant ? 1.6f : 0.8f), player.getX(), player.getY() + 0.3, player.getZ(), giant ? 90 : 26, wide / 2, 0.2, wide / 2, 0.1);
		for (int i = 0; i < 24; i++) {
			double a = Math.PI * i / 12;
			level.sendParticles(ParticleTypes.CLOUD, player.getX() + Math.cos(a) * 0.6, player.getY() + 0.15, player.getZ() + Math.sin(a) * 0.6, 0, Math.cos(a), 0.05, Math.sin(a), wide / 5);
		}
		level.playSound(null, player.blockPosition(), SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, 1.2f, giant ? 0.6f : 0.9f);
	}

	/** By a dome of energy, from whoever is there. */
	public static boolean isSheltered(LivingEntity one, Vec3 from) {
		return EnergyDomes.shelters(one.level(), from, one.getBoundingBox().getCenter());
	}

	/** Changing size in the middle of a blow. */
	static float expense(Player player) {
		return player instanceof ServerPlayer one && way(player, FREE) && midBlow(STRUCK.get(one), one.level().getGameTime()) ? 0f : 1f;
	}

	static boolean midBlow(Long struck, long now) {
		return struck != null && now >= struck && now - struck <= MID_BLOW;
	}

	/** What a giant adds to his pace. */
	static double strides(ServerPlayer player) {
		return way(player, COLOSSUS) ? HEAVY_STRIDES : GIANT_STRIDES;
	}

	/** How long a giant lasts, as a share. */
	static double lasts(ServerPlayer player) {
		return way(player, TINY) ? 0.5 : 1;
	}

	static float sting(ServerPlayer player) {
		return sting(way(player, TINY));
	}

	static float sting(boolean tiny) {
		return tiny ? FAINT_STING : 1f;
	}

	static double recoil(ServerPlayer player) {
		return AntAbilities.pym(player) ? RECOIL * HeroPowers.rank(player, HEAVY) : 0;
	}

	static double quick(ServerPlayer player) {
		return QUICK_RANK * HeroPowers.rank(player, QUICK);
	}

	/** What the size changes in a blow, given or taken. */
	public static float blow(LivingEntity victim, DamageSource source, float damage) {
		if (victim instanceof ServerPlayer player && PymSize.isGiant(player) && way(player, COLOSSUS) && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) damage *= ENDURES;
		if (source.getEntity() instanceof ServerPlayer player && source.getDirectEntity() == player && player != victim && isUnseen(player)) damage *= UNSEEN;
		return damage;
	}

	/** Whether his next blow counts twice. */
	public static boolean isUnseen(ServerPlayer player) {
		Long last = SURPRISED.get(player);
		return PymSize.isSmall(player) && UNSEEN_YET.contains(player) && way(player, TINY) && (last == null || player.level().getGameTime() - last >= UNSEEN_AGAIN);
	}

	// ------------------------------------------------------------------------------------------------ through somebody

	/** Where he would come out, at the size he has: behind them first, then a little aside. Null if there is no room or no way. */
	static Vec3 behind(ServerPlayer player, LivingEntity target) {
		Vec3 way = target.position().subtract(player.position()).multiply(1, 0, 1);
		if (way.lengthSqr() < 1.0e-4) way = Vec3.directionFromRotation(0, player.getYRot());
		way = way.normalize();
		double away = target.getBbWidth() / 2 + player.getBbWidth() / 2 + 0.7;
		Vec3 middle = target.getBoundingBox().getCenter(), here = player.position();
		for (int degrees : new int[]{0, 25, -25, 50, -50}) {
			Vec3 to = target.position().add(way.yRot((float) Math.toRadians(degrees)).scale(away)).add(0, 0.05, 0);
			AABB there = player.getBoundingBox().move(to.subtract(here));
			Vec3 body = there.getCenter();
			if (!player.level().noCollision(player, there) || !player.level().getWorldBorder().isWithinBounds(there)) continue;
			// Behind them, not behind the wall they lean on; nor through the energy of a dome.
			if (player.level().clip(new ClipContext(middle, body, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
			if (EnergyDomes.shelters(player.level(), player.getBoundingBox().getCenter(), body)) continue;
			return to;
		}
		return null;
	}

	/** Small, on his way through somebody. */
	static boolean isPassing(ServerPlayer player) {
		return PASSING.containsKey(player);
	}

	/** Every tick. Whatever stops him, he grows back where he is as soon as this forgets him. */
	static void cross(ServerPlayer player) {
		Passing way = PASSING.get(player);
		if (way == null) return;
		int age = player.tickCount - way.since();
		if (player.isRemoved() || !player.isAlive() || player.level() != way.level() || !AntAbilities.able(player) || age < 0 || age > SHRINKS + CROSSES) {
			PASSING.remove(player);
			return;
		}
		if (age <= SHRINKS) return;
		ServerLevel level = way.level();
		double t = (age - SHRINKS) / (double) CROSSES;
		// In by the chest, out by the back.
		Vec3 now = player.position(), next = way.from().lerp(way.to(), t).add(0, Math.sin(Math.PI * t) * way.target().getBbHeight() * 0.55, 0);
		boolean arrives = age == SHRINKS + CROSSES;
		if (arrives) {
			PASSING.remove(player);
			Vec3 back = way.target().position().subtract(way.to());
			player.teleportTo(level, next.x, next.y, next.z, new HashSet<>(), (float) Math.toDegrees(Math.atan2(-back.x, back.z)), 8f, true);
		} else if (level.noCollision(player, player.getBoundingBox().move(next.subtract(now)))) {
			player.teleportTo(next.x, next.y, next.z);
		}
		player.setDeltaMovement(Vec3.ZERO);
		player.syncVelocity = true;
		for (int i = 0; i < 5; i++) {
			Vec3 at = now.lerp(next, i / 5.0);
			level.sendParticles(new DustParticleOptions(t <= 0.5 ? 0x3FA9FF : 0xFF3B2E, 0.7f), at.x, at.y + 0.12, at.z, 2, 0.03, 0.03, 0.03, 0);
		}
		if (age == SHRINKS + CROSSES / 2 && way.target().isAlive()) {
			Vec3 middle = way.target().getBoundingBox().getCenter();
			level.sendParticles(ParticleTypes.CRIT, middle.x, middle.y, middle.z, 14, 0.15, 0.3, 0.15, 0.35);
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1f, 1.5f);
			TeamCombos.later(player, PASS, () -> Combat.burn(way.target(), level, player.damageSources().playerAttack(player), HeroPowers.damage(player, AntAbilities.PATH, PASS_DAMAGE) * (way.target() instanceof Player ? PLAYERS : 1)));
		}
	}

	/** Down to nothing, through somebody, and back to one's size behind them. */
	private static final class Pass extends PlayerAbility {
		Pass() {
			super(PASS, AntAbilities.PATH, AntAbilities.stamina(22f, 120));
		}

		@Override
		protected boolean canUse(Player player) {
			return AntAbilities.free(player) && !player.isPassenger() && !PymSize.isGiant(player) && !(player instanceof ServerPlayer one && isPassing(one));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity target = Combat.alongBeam(player, Combat.lookEnd(player, PASS_RANGE), 0.6).stream().findFirst().orElse(null);
			if (target == null || Combat.isMassive(target)) return false;
			Vec3 to = behind(player, target);
			if (to == null) return false;
			PymSize.dip(player);
			PASSING.put(player, new Passing(level, player.position(), to, target, player.tickCount));
			FallGuard.protect(player, 80);
			return true;
		}
	}

	/** A pebble tossed up, a red disc on it, and it is a boulder that comes down. */
	private static final class Projection extends PlayerAbility {
		Projection() {
			super(PROJECTION, AntAbilities.PATH, AntAbilities.stamina(28f, 160));
		}

		@Override
		protected boolean canUse(Player player) {
			return AntAbilities.able(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			return GrownPebble.toss(level, player);
		}
	}
}
